package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.model.ComposerSheet
import com.example.model.ImageItem
import com.example.model.MeasurementUnit
import com.example.model.POINTS_PER_INCH
import com.example.model.POINTS_PER_MM
import com.example.model.PdfPageItem
import com.example.model.SheetItem
import com.example.model.TextItem
import com.example.model.WhiteoutItem
import com.example.model.formatPoints
import com.example.ui.theme.DeskMatColor
import com.example.ui.theme.HandleAccentVermilion
import com.example.ui.theme.MonoMeasurementStyle
import com.example.ui.theme.RulerStripColor
import com.example.ui.theme.RulerTickColor
import com.example.ui.theme.SelectionFrameCobalt
import com.example.ui.theme.SnapGuideCyan
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class DragHandleMode {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

@Composable
fun PdfSheetCanvas(
    sheet: ComposerSheet,
    selectedItemId: String?,
    bitmaps: Map<String, Bitmap>,
    unit: MeasurementUnit,
    showGridAndRulers: Boolean,
    snapToGrid: Boolean,
    onSelectItem: (String?) -> Unit,
    onBeginTransform: () -> Unit,
    onMoveItem: (itemId: String, dxPt: Float, dyPt: Float, applySnap: Boolean) -> Unit,
    onResizeItem: (itemId: String, xPt: Float, yPt: Float, wPt: Float, hPt: Float) -> Unit,
    onDoubleTapText: (TextItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestSheet by rememberUpdatedState(sheet)
    val latestSelectedId by rememberUpdatedState(selectedItemId)
    val latestSnap by rememberUpdatedState(snapToGrid)

    // Convert Android Bitmaps to Compose ImageBitmaps memoized per Bitmap reference
    val imageBitmaps = remember(bitmaps) {
        bitmaps.mapValues { (_, bmp) -> bmp.asImageBitmap() }
    }

    var activeDragMode by remember { mutableStateOf(DragHandleMode.NONE) }
    var draggingItemId by remember { mutableStateOf<String?>(null) }
    var dragStartItemBounds by remember { mutableStateOf<List<Float>>(emptyList()) }
    var dragAccumulatedPx by remember { mutableStateOf(Offset.Zero) }
    var showCenterSnapX by remember { mutableStateOf(false) }
    var showCenterSnapY by remember { mutableStateOf(false) }

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(DeskMatColor)
            .testTag("pdf_sheet_canvas"),
        contentAlignment = Alignment.Center
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val rulerThicknessPx = with(density) { if (showGridAndRulers) 22.dp.toPx() else 0f }
        val outerPadPx = with(density) { 14.dp.toPx() }

        val availW = (containerW - rulerThicknessPx - outerPadPx * 2f).coerceAtLeast(60f)
        val availH = (containerH - rulerThicknessPx - outerPadPx * 2f).coerceAtLeast(60f)

        val pageW = sheet.pageSpec.widthPt.coerceAtLeast(72f)
        val pageH = sheet.pageSpec.heightPt.coerceAtLeast(72f)

        val pxPerPt = min(availW / pageW, availH / pageH)
        val sheetDrawW = pageW * pxPerPt
        val sheetDrawH = pageH * pxPerPt
        val sheetOriginX = rulerThicknessPx + (containerW - rulerThicknessPx - sheetDrawW) / 2f
        val sheetOriginY = rulerThicknessPx + (containerH - rulerThicknessPx - sheetDrawH) / 2f

        val handleHitRadiusPx = with(density) { 26.dp.toPx() }
        val handleVisualRadiusPx = with(density) { 6.5.dp.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sheetOriginX, sheetOriginY, pxPerPt) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            val ptX = (tapOffset.x - sheetOriginX) / pxPerPt
                            val ptY = (tapOffset.y - sheetOriginY) / pxPerPt
                            val hit = latestSheet.items.lastOrNull { item ->
                                ptX in item.xPt..(item.xPt + item.widthPt) &&
                                    ptY in item.yPt..(item.yPt + item.heightPt)
                            }
                            onSelectItem(hit?.id)
                        },
                        onDoubleTap = { tapOffset ->
                            val ptX = (tapOffset.x - sheetOriginX) / pxPerPt
                            val ptY = (tapOffset.y - sheetOriginY) / pxPerPt
                            val hit = latestSheet.items.lastOrNull { item ->
                                ptX in item.xPt..(item.xPt + item.widthPt) &&
                                    ptY in item.yPt..(item.yPt + item.heightPt)
                            }
                            if (hit is TextItem) {
                                onSelectItem(hit.id)
                                onDoubleTapText(hit)
                            }
                        }
                    )
                }
                .pointerInput(sheetOriginX, sheetOriginY, pxPerPt) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val selected = latestSheet.items.firstOrNull { it.id == latestSelectedId }
                            if (selected != null && !selected.locked) {
                                val leftPx = sheetOriginX + selected.xPt * pxPerPt
                                val topPx = sheetOriginY + selected.yPt * pxPerPt
                                val rightPx = leftPx + selected.widthPt * pxPerPt
                                val bottomPx = topPx + selected.heightPt * pxPerPt

                                val mode = when {
                                    hypot(startOffset.x - leftPx, startOffset.y - topPx) <= handleHitRadiusPx ->
                                        DragHandleMode.TOP_LEFT
                                    hypot(startOffset.x - rightPx, startOffset.y - topPx) <= handleHitRadiusPx ->
                                        DragHandleMode.TOP_RIGHT
                                    hypot(startOffset.x - leftPx, startOffset.y - bottomPx) <= handleHitRadiusPx ->
                                        DragHandleMode.BOTTOM_LEFT
                                    hypot(startOffset.x - rightPx, startOffset.y - bottomPx) <= handleHitRadiusPx ->
                                        DragHandleMode.BOTTOM_RIGHT
                                    startOffset.x in leftPx..rightPx && startOffset.y in topPx..bottomPx ->
                                        DragHandleMode.MOVE
                                    else -> DragHandleMode.NONE
                                }

                                if (mode != DragHandleMode.NONE) {
                                    activeDragMode = mode
                                    draggingItemId = selected.id
                                    dragStartItemBounds = listOf(
                                        selected.xPt,
                                        selected.yPt,
                                        selected.widthPt,
                                        selected.heightPt
                                    )
                                    dragAccumulatedPx = Offset.Zero
                                    onBeginTransform()
                                    return@detectDragGestures
                                }
                            }

                            // Otherwise check if user started dragging another unlocked item directly
                            val ptX = (startOffset.x - sheetOriginX) / pxPerPt
                            val ptY = (startOffset.y - sheetOriginY) / pxPerPt
                            val hit = latestSheet.items.lastOrNull { item ->
                                !item.locked &&
                                    ptX in item.xPt..(item.xPt + item.widthPt) &&
                                    ptY in item.yPt..(item.yPt + item.heightPt)
                            }
                            if (hit != null) {
                                onSelectItem(hit.id)
                                activeDragMode = DragHandleMode.MOVE
                                draggingItemId = hit.id
                                dragStartItemBounds = listOf(hit.xPt, hit.yPt, hit.widthPt, hit.heightPt)
                                dragAccumulatedPx = Offset.Zero
                                onBeginTransform()
                            } else {
                                activeDragMode = DragHandleMode.NONE
                                draggingItemId = null
                            }
                        },
                        onDrag = { change, dragAmount ->
                            val itemId = draggingItemId ?: return@detectDragGestures
                            val item = latestSheet.items.firstOrNull { it.id == itemId }
                                ?: return@detectDragGestures
                            if (activeDragMode == DragHandleMode.NONE || item.locked) return@detectDragGestures

                            change.consume()
                            dragAccumulatedPx += dragAmount

                            if (activeDragMode == DragHandleMode.MOVE) {
                                val dxPt = dragAmount.x / pxPerPt
                                val dyPt = dragAmount.y / pxPerPt
                                onMoveItem(itemId, dxPt, dyPt, false)

                                // Update alignment snap indicators
                                val centerItemX = item.xPt + dxPt + item.widthPt / 2f
                                val centerItemY = item.yPt + dyPt + item.heightPt / 2f
                                showCenterSnapX = abs(centerItemX - latestSheet.pageSpec.widthPt / 2f) < 9f
                                showCenterSnapY = abs(centerItemY - latestSheet.pageSpec.heightPt / 2f) < 9f
                            } else if (dragStartItemBounds.size == 4) {
                                val startX = dragStartItemBounds[0]
                                val startY = dragStartItemBounds[1]
                                val startW = dragStartItemBounds[2]
                                val startH = dragStartItemBounds[3]
                                val dxPt = dragAccumulatedPx.x / pxPerPt
                                val dyPt = dragAccumulatedPx.y / pxPerPt
                                val ratio = when (item) {
                                    is PdfPageItem -> item.croppedNaturalAspectRatio
                                    is ImageItem -> item.croppedNaturalAspectRatio
                                    else -> (startW / startH.coerceAtLeast(1f))
                                }

                                var nx = startX
                                var ny = startY
                                var nw = startW
                                var nh = startH

                                when (activeDragMode) {
                                    DragHandleMode.BOTTOM_RIGHT -> {
                                        nw = (startW + dxPt).coerceAtLeast(28f)
                                        nh = if (item.aspectLocked) nw / ratio else (startH + dyPt).coerceAtLeast(28f)
                                    }
                                    DragHandleMode.TOP_RIGHT -> {
                                        nw = (startW + dxPt).coerceAtLeast(28f)
                                        nh = if (item.aspectLocked) nw / ratio else (startH - dyPt).coerceAtLeast(28f)
                                        ny = startY + (startH - nh)
                                    }
                                    DragHandleMode.BOTTOM_LEFT -> {
                                        nw = (startW - dxPt).coerceAtLeast(28f)
                                        nh = if (item.aspectLocked) nw / ratio else (startH + dyPt).coerceAtLeast(28f)
                                        nx = startX + (startW - nw)
                                    }
                                    DragHandleMode.TOP_LEFT -> {
                                        nw = (startW - dxPt).coerceAtLeast(28f)
                                        nh = if (item.aspectLocked) nw / ratio else (startH - dyPt).coerceAtLeast(28f)
                                        nx = startX + (startW - nw)
                                        ny = startY + (startH - nh)
                                    }
                                    else -> Unit
                                }
                                onResizeItem(itemId, nx, ny, nw, nh)
                            }
                        },
                        onDragEnd = {
                            val itemId = draggingItemId
                            if (activeDragMode == DragHandleMode.MOVE && itemId != null && latestSnap) {
                                onMoveItem(itemId, 0f, 0f, true)
                            }
                            activeDragMode = DragHandleMode.NONE
                            draggingItemId = null
                            showCenterSnapX = false
                            showCenterSnapY = false
                        },
                        onDragCancel = {
                            activeDragMode = DragHandleMode.NONE
                            draggingItemId = null
                            showCenterSnapX = false
                            showCenterSnapY = false
                        }
                    )
                }
        ) {
            // 1. Sheet shadow
            drawRect(
                color = Color.Black.copy(alpha = 0.36f),
                topLeft = Offset(sheetOriginX + 5f, sheetOriginY + 7f),
                size = Size(sheetDrawW, sheetDrawH)
            )

            // 2. Crisp white physical print sheet
            drawRect(
                color = Color.White,
                topLeft = Offset(sheetOriginX, sheetOriginY),
                size = Size(sheetDrawW, sheetDrawH)
            )

            // 3. Drafting Grid & Safe Margin Guides (underneath items)
            if (showGridAndRulers) {
                drawSheetGridAndMargins(
                    originX = sheetOriginX,
                    originY = sheetOriginY,
                    sheetW = sheetDrawW,
                    sheetH = sheetDrawH,
                    pageW = pageW,
                    pageH = pageH,
                    marginPt = sheet.pageSpec.marginPt,
                    pxPerPt = pxPerPt,
                    unit = unit
                )
            }

            // 4. Draw all sheet items in z-order
            sheet.items.forEach { item ->
                val left = sheetOriginX + item.xPt * pxPerPt
                val top = sheetOriginY + item.yPt * pxPerPt
                val w = item.widthPt * pxPerPt
                val h = item.heightPt * pxPerPt

                rotate(
                    degrees = item.rotationDeg,
                    pivot = Offset(left + w / 2f, top + h / 2f)
                ) {
                    when (item) {
                        is PdfPageItem -> {
                            val imgBmp = imageBitmaps[item.renderCacheKey]
                            if (imgBmp != null) {
                                val srcX = (item.crop.left * imgBmp.width).roundToInt().coerceIn(0, imgBmp.width - 1)
                                val srcY = (item.crop.top * imgBmp.height).roundToInt().coerceIn(0, imgBmp.height - 1)
                                val srcW = (item.crop.widthFraction * imgBmp.width).roundToInt()
                                    .coerceIn(1, imgBmp.width - srcX)
                                val srcH = (item.crop.heightFraction * imgBmp.height).roundToInt()
                                    .coerceIn(1, imgBmp.height - srcY)
                                drawImage(
                                    image = imgBmp,
                                    srcOffset = IntOffset(srcX, srcY),
                                    srcSize = IntSize(srcW, srcH),
                                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                    dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                                    alpha = item.opacity
                                )
                            } else {
                                drawRect(
                                    color = Color(0xFFE2E8F0),
                                    topLeft = Offset(left, top),
                                    size = Size(w, h)
                                )
                            }
                        }

                        is ImageItem -> {
                            val imgBmp = imageBitmaps[item.renderCacheKey]
                            if (imgBmp != null) {
                                val srcX = (item.crop.left * imgBmp.width).roundToInt().coerceIn(0, imgBmp.width - 1)
                                val srcY = (item.crop.top * imgBmp.height).roundToInt().coerceIn(0, imgBmp.height - 1)
                                val srcW = (item.crop.widthFraction * imgBmp.width).roundToInt()
                                    .coerceIn(1, imgBmp.width - srcX)
                                val srcH = (item.crop.heightFraction * imgBmp.height).roundToInt()
                                    .coerceIn(1, imgBmp.height - srcY)
                                drawImage(
                                    image = imgBmp,
                                    srcOffset = IntOffset(srcX, srcY),
                                    srcSize = IntSize(srcW, srcH),
                                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                    dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                                    alpha = item.opacity
                                )
                            }
                        }

                        is WhiteoutItem -> {
                            drawRect(
                                color = Color(item.fillColorArgb).copy(alpha = item.opacity),
                                topLeft = Offset(left, top),
                                size = Size(w, h)
                            )
                            // Subtle technical outline on screen so whiteout stays visible while editing
                            drawRect(
                                color = Color(0x5594A3B8),
                                topLeft = Offset(left, top),
                                size = Size(w, h),
                                style = Stroke(
                                    width = 1.2f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                                )
                            )
                        }

                        is TextItem -> {
                            if (((item.backgroundColorArgb ushr 24) and 0xFF) > 0) {
                                drawRect(
                                    color = Color(item.backgroundColorArgb),
                                    topLeft = Offset(left, top),
                                    size = Size(w, h)
                                )
                            }
                            drawContext.canvas.nativeCanvas.apply {
                                save()
                                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = item.textColorArgb.toInt()
                                    textSize = (item.fontSizePt * pxPerPt).coerceAtLeast(8f)
                                    typeface = if (item.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                    alpha = (item.opacity * 255f).roundToInt().coerceIn(0, 255)
                                }
                                val innerW = max(12, (w - 8f * pxPerPt).roundToInt())
                                val layout = StaticLayout.Builder
                                    .obtain(item.text, 0, item.text.length, tp, innerW)
                                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                                    .setIncludePad(false)
                                    .build()
                                clipRect(left, top, left + w, top + h)
                                translate(left + 4f * pxPerPt, top + 4f * pxPerPt)
                                layout.draw(this)
                                restore()
                            }
                        }
                    }

                    // Selection frame + corner resize handles
                    if (item.id == selectedItemId) {
                        val frameColor = if (item.locked) Color(0xFF64748B) else SelectionFrameCobalt
                        drawRect(
                            color = frameColor,
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            style = Stroke(width = 2.4f)
                        )
                        if (!item.locked) {
                            val corners = listOf(
                                Offset(left, top),
                                Offset(left + w, top),
                                Offset(left, top + h),
                                Offset(left + w, top + h)
                            )
                            corners.forEach { pt ->
                                drawCircle(
                                    color = Color.White,
                                    radius = handleVisualRadiusPx + 2.5f,
                                    center = pt
                                )
                                drawCircle(
                                    color = HandleAccentVermilion,
                                    radius = handleVisualRadiusPx,
                                    center = pt
                                )
                            }
                        }
                    }
                }
            }

            // 5. Magnetic center snap guides
            if (showCenterSnapX) {
                val cx = sheetOriginX + sheetDrawW / 2f
                drawLine(
                    color = SnapGuideCyan,
                    start = Offset(cx, sheetOriginY),
                    end = Offset(cx, sheetOriginY + sheetDrawH),
                    strokeWidth = 2f
                )
            }
            if (showCenterSnapY) {
                val cy = sheetOriginY + sheetDrawH / 2f
                drawLine(
                    color = SnapGuideCyan,
                    start = Offset(sheetOriginX, cy),
                    end = Offset(sheetOriginX + sheetDrawW, cy),
                    strokeWidth = 2f
                )
            }

            // 6. Top & Left physical rulers (inches or mm)
            if (showGridAndRulers) {
                drawRulerStrips(
                    rulerThicknessPx = rulerThicknessPx,
                    sheetOriginX = sheetOriginX,
                    sheetOriginY = sheetOriginY,
                    pageW = pageW,
                    pageH = pageH,
                    pxPerPt = pxPerPt,
                    unit = unit
                )
            }
        }

        // Empty sheet onboarding cue
        if (sheet.items.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.padding(32.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddCircleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Blank ${sheet.pageSpec.preset.shortLabel} Sheet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap '+ PDF' or '+ Image' below to place forms onto this sheet and size them accurately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Floating Live Dimension Readout Pill at bottom-right of desk mat
        val selected = sheet.items.firstOrNull { it.id == selectedItemId }
        Surface(
            color = Color(0xE610161E),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 8.dp)
        ) {
            val readout = if (selected != null) {
                val printableW = (sheet.pageSpec.widthPt - sheet.pageSpec.marginPt * 2f).coerceAtLeast(1f)
                val pctW = ((selected.widthPt / printableW) * 100f).roundToInt()
                "${formatPoints(selected.widthPt, unit)} × ${formatPoints(selected.heightPt, unit)}  •  ${pctW}% W"
            } else {
                "Sheet ${formatPoints(pageW, unit)} × ${formatPoints(pageH, unit)}"
            }
            Text(
                text = readout,
                style = MonoMeasurementStyle,
                color = Color(0xFFE2E8F0),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

private fun DrawScope.drawSheetGridAndMargins(
    originX: Float,
    originY: Float,
    sheetW: Float,
    sheetH: Float,
    pageW: Float,
    pageH: Float,
    marginPt: Float,
    pxPerPt: Float,
    unit: MeasurementUnit
) {
    val gridStepPt = if (unit == MeasurementUnit.INCHES) POINTS_PER_INCH * 0.5f else POINTS_PER_MM * 10f
    val gridColor = Color(0x161D5FD6)

    var xPt = gridStepPt
    while (xPt < pageW) {
        val x = originX + xPt * pxPerPt
        drawLine(gridColor, Offset(x, originY), Offset(x, originY + sheetH), strokeWidth = 1f)
        xPt += gridStepPt
    }
    var yPt = gridStepPt
    while (yPt < pageH) {
        val y = originY + yPt * pxPerPt
        drawLine(gridColor, Offset(originX, y), Offset(originX + sheetW, y), strokeWidth = 1f)
        yPt += gridStepPt
    }

    // Center half-page split guides (super helpful for 2-on-1 alignment!)
    val splitColor = Color(0x33EA580C)
    val midX = originX + sheetW / 2f
    val midY = originY + sheetH / 2f
    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
    drawLine(splitColor, Offset(originX, midY), Offset(originX + sheetW, midY), strokeWidth = 1.2f, pathEffect = dash)
    drawLine(splitColor, Offset(midX, originY), Offset(midX, originY + sheetH), strokeWidth = 1.2f, pathEffect = dash)

    // Safe print margin rectangle
    if (marginPt > 0f) {
        val mPx = marginPt * pxPerPt
        drawRect(
            color = Color(0x442563EB),
            topLeft = Offset(originX + mPx, originY + mPx),
            size = Size((sheetW - mPx * 2f).coerceAtLeast(1f), (sheetH - mPx * 2f).coerceAtLeast(1f)),
            style = Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        )
    }
}

private fun DrawScope.drawRulerStrips(
    rulerThicknessPx: Float,
    sheetOriginX: Float,
    sheetOriginY: Float,
    pageW: Float,
    pageH: Float,
    pxPerPt: Float,
    unit: MeasurementUnit
) {
    // Top bar
    drawRect(
        color = RulerStripColor,
        topLeft = Offset(0f, 0f),
        size = Size(size.width, rulerThicknessPx)
    )
    // Left bar
    drawRect(
        color = RulerStripColor,
        topLeft = Offset(0f, 0f),
        size = Size(rulerThicknessPx, size.height)
    )

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#94A3B8")
        textSize = rulerThicknessPx * 0.44f
        typeface = Typeface.MONOSPACE
    }

    val majorStepPt = if (unit == MeasurementUnit.INCHES) POINTS_PER_INCH else POINTS_PER_MM * 20f
    val minorDivisions = if (unit == MeasurementUnit.INCHES) 4 else 2
    val minorStepPt = majorStepPt / minorDivisions

    // Horizontal ticks
    var idx = 0
    while (idx * minorStepPt <= pageW + 0.5f) {
        val pt = idx * minorStepPt
        val x = sheetOriginX + pt * pxPerPt
        val isMajor = idx % minorDivisions == 0
        val tickH = if (isMajor) rulerThicknessPx * 0.48f else rulerThicknessPx * 0.24f
        drawLine(
            color = RulerTickColor,
            start = Offset(x, rulerThicknessPx - tickH),
            end = Offset(x, rulerThicknessPx),
            strokeWidth = if (isMajor) 1.5f else 1f
        )
        if (isMajor && idx > 0) {
            val num = if (unit == MeasurementUnit.INCHES) (idx / minorDivisions) else (idx / minorDivisions) * 20
            drawContext.canvas.nativeCanvas.drawText(
                "$num",
                x + 3f,
                rulerThicknessPx * 0.55f,
                labelPaint
            )
        }
        idx++
    }

    // Vertical ticks
    idx = 0
    while (idx * minorStepPt <= pageH + 0.5f) {
        val pt = idx * minorStepPt
        val y = sheetOriginY + pt * pxPerPt
        val isMajor = idx % minorDivisions == 0
        val tickW = if (isMajor) rulerThicknessPx * 0.48f else rulerThicknessPx * 0.24f
        drawLine(
            color = RulerTickColor,
            start = Offset(rulerThicknessPx - tickW, y),
            end = Offset(rulerThicknessPx, y),
            strokeWidth = if (isMajor) 1.5f else 1f
        )
        if (isMajor && idx > 0) {
            val num = if (unit == MeasurementUnit.INCHES) (idx / minorDivisions) else (idx / minorDivisions) * 20
            drawContext.canvas.nativeCanvas.drawText(
                "$num",
                3f,
                y + labelPaint.textSize,
                labelPaint
            )
        }
        idx++
    }

    // Corner unit label
    drawRect(
        color = RulerStripColor,
        topLeft = Offset.Zero,
        size = Size(rulerThicknessPx, rulerThicknessPx)
    )
    drawContext.canvas.nativeCanvas.drawText(
        unit.suffix,
        4f,
        rulerThicknessPx * 0.68f,
        labelPaint
    )
}
