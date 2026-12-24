package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import com.example.model.ComposerSheet
import com.example.model.CropRectNormalized
import com.example.model.ExportedPdfRecord
import com.example.model.ImageItem
import com.example.model.ImportedPdfDocument
import com.example.model.PdfPageItem
import com.example.model.TextItem
import com.example.model.WhiteoutItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PdfEngine(private val context: Context) {

    private val importsDir: File by lazy {
        File(context.cacheDir, "imports").apply { mkdirs() }
    }

    private val exportsDir: File by lazy {
        File(context.filesDir, "exports").apply { mkdirs() }
    }

    private val renderMutex = Mutex()

    // Memory cache for preview bitmaps (~32 MB cap)
    private val previewCache = object : LruCache<String, Bitmap>(32 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getCachedPreview(key: String): Bitmap? = previewCache.get(key)

    suspend fun importPdfFromUri(uri: Uri): ImportedPdfDocument = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "Document.pdf"
        val destFile = File(importsDir, "${UUID.randomUUID()}.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Could not read the selected PDF file.")

        inspectPdfFile(destFile, displayName)
    }

    suspend fun inspectPdfFile(file: File, displayName: String = file.name): ImportedPdfDocument =
        withContext(Dispatchers.IO) {
            renderMutex.withLock {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount
                        if (count <= 0) {
                            throw IllegalStateException("This PDF has no readable pages.")
                        }
                        val dims = ArrayList<Pair<Float, Float>>(count)
                        for (i in 0 until count) {
                            renderer.openPage(i).use { page ->
                                dims.add(page.width.toFloat() to page.height.toFloat())
                            }
                        }
                        ImportedPdfDocument(
                            sourceFilePath = file.absolutePath,
                            displayName = displayName,
                            pageCount = count,
                            pageDimensionsPt = dims
                        )
                    }
                }
            }
        }

    suspend fun importImageFromUri(uri: Uri): Triple<File, String, Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            val displayName = resolveDisplayName(uri) ?: "Image"
            val destFile = File(importsDir, "${UUID.randomUUID()}.img")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Could not read the selected image.")

            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(destFile.absolutePath, opts)
            val width = opts.outWidth.coerceAtLeast(1)
            val height = opts.outHeight.coerceAtLeast(1)
            Triple(destFile, displayName, width to height)
        }

    suspend fun renderPdfPagePreview(
        sourceFilePath: String,
        pageIndex: Int,
        maxDimensionPx: Int = 1350
    ): Bitmap = withContext(Dispatchers.IO) {
        val key = "pdf:${sourceFilePath}#${pageIndex}"
        previewCache.get(key)?.let { return@withContext it }

        val bitmap = renderPdfPageInternal(sourceFilePath, pageIndex, maxDimensionPx)
        previewCache.put(key, bitmap)
        bitmap
    }

    suspend fun renderPdfThumbnail(
        sourceFilePath: String,
        pageIndex: Int,
        maxDimensionPx: Int = 360
    ): Bitmap = withContext(Dispatchers.IO) {
        val key = "thumb:${sourceFilePath}#${pageIndex}"
        previewCache.get(key)?.let { return@withContext it }
        val bitmap = renderPdfPageInternal(sourceFilePath, pageIndex, maxDimensionPx)
        previewCache.put(key, bitmap)
        bitmap
    }

    suspend fun loadImagePreview(
        sourceFilePath: String,
        maxDimensionPx: Int = 1350
    ): Bitmap = withContext(Dispatchers.IO) {
        val key = "img:$sourceFilePath"
        previewCache.get(key)?.let { return@withContext it }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFilePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDimensionPx * 2 ||
            bounds.outHeight / sample > maxDimensionPx * 2
        ) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(sourceFilePath, decodeOpts)
            ?: throw IllegalStateException("Unable to decode image.")
        previewCache.put(key, decoded)
        decoded
    }

    private suspend fun renderPdfPageInternal(
        sourceFilePath: String,
        pageIndex: Int,
        maxDimensionPx: Int
    ): Bitmap = renderMutex.withLock {
        val file = File(sourceFilePath)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val longest = max(page.width, page.height).coerceAtLeast(1)
                    val scale = (maxDimensionPx.toFloat() / longest.toFloat()).coerceIn(0.5f, 4.0f)
                    val bmpW = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val bmpH = (page.height * scale).roundToInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }
    }

    /**
     * Scans a rendered bitmap for non-white ink pixels to automatically detect and crop out
     * empty page margins—eliminating the #1 reason forms shrink too small when merged.
     */
    suspend fun computeAutoTrimCrop(bitmap: Bitmap): CropRectNormalized =
        withContext(Dispatchers.Default) {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 4 || h <= 4) return@withContext CropRectNormalized()

            val step = max(1, min(w, h) / 260)
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

            var minX = w
            var minY = h
            var maxX = 0
            var maxY = 0
            var foundInk = false

            var y = 0
            while (y < h) {
                val rowOffset = y * w
                var x = 0
                while (x < w) {
                    val px = pixels[rowOffset + x]
                    val a = (px ushr 24) and 0xFF
                    if (a > 24) {
                        val r = (px ushr 16) and 0xFF
                        val g = (px ushr 8) and 0xFF
                        val b = px and 0xFF
                        // Any pixel darker than near-pure white counts as form/image content
                        if (r < 244 || g < 244 || b < 244) {
                            foundInk = true
                            if (x < minX) minX = x
                            if (x > maxX) maxX = x
                            if (y < minY) minY = y
                            if (y > maxY) maxY = y
                        }
                    }
                    x += step
                }
                y += step
            }

            if (!foundInk || maxX <= minX || maxY <= minY) {
                return@withContext CropRectNormalized()
            }

            // Add a tidy 1.2% breathing margin around detected ink so borders never clip
            val padX = (w * 0.012f).roundToInt()
            val padY = (h * 0.012f).roundToInt()

            val left = ((minX - padX).coerceAtLeast(0)).toFloat() / w.toFloat()
            val top = ((minY - padY).coerceAtLeast(0)).toFloat() / h.toFloat()
            val right = ((maxX + padX).coerceAtMost(w)).toFloat() / w.toFloat()
            val bottom = ((maxY + padY).coerceAtMost(h)).toFloat() / h.toFloat()

            if ((right - left) < 0.06f || (bottom - top) < 0.06f) {
                CropRectNormalized()
            } else {
                CropRectNormalized(left, top, right, bottom)
            }
        }

    /**
     * Generates a genuine, print-accurate multi-page PDF file using Android's native PdfDocument.
     * Page sizes are written in exact PostScript points (72 pt = 1 in) while source PDFs are
     * supersampled at ~216 DPI (3x) so text, forms, and images print crisp at exact dimensions.
     */
    suspend fun exportProjectToPdf(
        sheets: List<ComposerSheet>,
        outputFileName: String
    ): ExportedPdfRecord = withContext(Dispatchers.IO) {
        val sanitized = outputFileName
            .trim()
            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            .ifBlank { "SheetCraft_Merged" }
            .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }

        val outFile = File(exportsDir, sanitized)
        val document = PdfDocument()

        try {
            sheets.forEachIndexed { sheetIdx, sheet ->
                val pageW = sheet.pageSpec.widthPt.roundToInt().coerceAtLeast(72)
                val pageH = sheet.pageSpec.heightPt.roundToInt().coerceAtLeast(72)
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, sheetIdx + 1).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas

                // Pure white sheet background
                canvas.drawColor(Color.WHITE)

                for (item in sheet.items) {
                    canvas.save()
                    val cx = item.xPt + item.widthPt / 2f
                    val cy = item.yPt + item.heightPt / 2f
                    if (item.rotationDeg != 0f) {
                        canvas.rotate(item.rotationDeg, cx, cy)
                    }
                    val destRect = RectF(
                        item.xPt,
                        item.yPt,
                        item.xPt + item.widthPt,
                        item.yPt + item.heightPt
                    )

                    when (item) {
                        is PdfPageItem -> {
                            val highResBmp = renderPdfPageForPrint(
                                sourceFilePath = item.sourceFilePath,
                                pageIndex = item.pageIndex,
                                targetWidthPt = item.widthPt / item.crop.widthFraction,
                                targetHeightPt = item.heightPt / item.crop.heightFraction
                            )
                            val srcRect = Rect(
                                (item.crop.left * highResBmp.width).roundToInt().coerceIn(0, highResBmp.width - 1),
                                (item.crop.top * highResBmp.height).roundToInt().coerceIn(0, highResBmp.height - 1),
                                (item.crop.right * highResBmp.width).roundToInt().coerceIn(1, highResBmp.width),
                                (item.crop.bottom * highResBmp.height).roundToInt().coerceIn(1, highResBmp.height)
                            )
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                alpha = (item.opacity * 255f).roundToInt().coerceIn(0, 255)
                            }
                            canvas.drawBitmap(highResBmp, srcRect, destRect, paint)
                            highResBmp.recycle()
                        }

                        is ImageItem -> {
                            val bmp = BitmapFactory.decodeFile(item.sourceFilePath)
                            if (bmp != null) {
                                val srcRect = Rect(
                                    (item.crop.left * bmp.width).roundToInt().coerceIn(0, bmp.width - 1),
                                    (item.crop.top * bmp.height).roundToInt().coerceIn(0, bmp.height - 1),
                                    (item.crop.right * bmp.width).roundToInt().coerceIn(1, bmp.width),
                                    (item.crop.bottom * bmp.height).roundToInt().coerceIn(1, bmp.height)
                                )
                                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                    alpha = (item.opacity * 255f).roundToInt().coerceIn(0, 255)
                                }
                                canvas.drawBitmap(bmp, srcRect, destRect, paint)
                                bmp.recycle()
                            }
                        }

                        is WhiteoutItem -> {
                            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = item.fillColorArgb.toInt()
                                alpha = (((item.fillColorArgb ushr 24) and 0xFF).toFloat() * item.opacity)
                                    .roundToInt().coerceIn(0, 255)
                            }
                            canvas.drawRect(destRect, fillPaint)
                            if (((item.strokeColorArgb ushr 24) and 0xFF) > 0) {
                                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    style = Paint.Style.STROKE
                                    strokeWidth = 1f
                                    color = item.strokeColorArgb.toInt()
                                }
                                canvas.drawRect(destRect, strokePaint)
                            }
                        }

                        is TextItem -> {
                            if (((item.backgroundColorArgb ushr 24) and 0xFF) > 0) {
                                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    style = Paint.Style.FILL
                                    color = item.backgroundColorArgb.toInt()
                                }
                                canvas.drawRect(destRect, bgPaint)
                            }
                            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = item.textColorArgb.toInt()
                                textSize = item.fontSizePt
                                typeface = if (item.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                alpha = (item.opacity * 255f).roundToInt().coerceIn(0, 255)
                            }
                            val innerWidth = max(16, (item.widthPt - 8f).roundToInt())
                            val layout = StaticLayout.Builder
                                .obtain(item.text, 0, item.text.length, textPaint, innerWidth)
                                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                                .setIncludePad(false)
                                .build()
                            canvas.translate(item.xPt + 4f, item.yPt + 4f)
                            layout.draw(canvas)
                        }
                    }

                    canvas.restore()
                }

                document.finishPage(page)
            }

            FileOutputStream(outFile).use { output ->
                document.writeTo(output)
            }
        } finally {
            document.close()
        }

        ExportedPdfRecord(
            filePath = outFile.absolutePath,
            fileName = outFile.name,
            pageCount = sheets.size,
            fileSizeBytes = outFile.length(),
            lastModifiedMillis = outFile.lastModified()
        )
    }

    suspend fun copyFileToUri(sourceFilePath: String, destinationUri: Uri) =
        withContext(Dispatchers.IO) {
            val src = File(sourceFilePath)
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                src.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: throw IllegalStateException("Could not save to selected destination.")
        }

    suspend fun listRecentExports(): List<ExportedPdfRecord> = withContext(Dispatchers.IO) {
        exportsDir.listFiles { f -> f.isFile && f.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val pageCount = runCatching {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { it.pageCount }
                    }
                }.getOrDefault(1)
                ExportedPdfRecord(
                    filePath = file.absolutePath,
                    fileName = file.name,
                    pageCount = pageCount,
                    fileSizeBytes = file.length(),
                    lastModifiedMillis = file.lastModified()
                )
            }
            ?: emptyList()
    }

    suspend fun deleteExport(filePath: String) = withContext(Dispatchers.IO) {
        File(filePath).delete()
    }

    private suspend fun renderPdfPageForPrint(
        sourceFilePath: String,
        pageIndex: Int,
        targetWidthPt: Float,
        targetHeightPt: Float
    ): Bitmap = renderMutex.withLock {
        val file = File(sourceFilePath)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    // 3x supersampling (~216 DPI) capped at 2600px longest side to stay memory-safe
                    val desiredW = ceil(targetWidthPt * 3f).toInt().coerceAtLeast(page.width * 2)
                    val desiredH = ceil(targetHeightPt * 3f).toInt().coerceAtLeast(page.height * 2)
                    val maxSide = 2600
                    val scaleDown = min(1f, maxSide.toFloat() / max(desiredW, desiredH).coerceAtLeast(1))
                    val bmpW = (desiredW * scaleDown).roundToInt().coerceAtLeast(1)
                    val bmpH = (desiredH * scaleDown).roundToInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    bitmap
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
