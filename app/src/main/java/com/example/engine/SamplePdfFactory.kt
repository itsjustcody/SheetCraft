package com.example.engine

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Creates two genuine PDF files on disk with realistic wide blank margins so users can immediately
 * test merging 2 PDFs onto 1 sheet, Auto-Trim whitespace removal, exact inch/mm sizing, and export.
 */
object SamplePdfFactory {

    suspend fun createSampleForms(context: Context): Pair<File, File> = withContext(Dispatchers.IO) {
        val sampleDir = File(context.cacheDir, "samples").apply { mkdirs() }
        val formA = File(sampleDir, "Sample_Inspection_Form.pdf")
        val formB = File(sampleDir, "Sample_Shipping_Label.pdf")

        if (!formA.exists() || formA.length() == 0L) {
            generateInspectionFormPdf(formA)
        }
        if (!formB.exists() || formB.length() == 0L) {
            generateShippingLabelPdf(formB)
        }
        formA to formB
    }

    private fun generateInspectionFormPdf(outFile: File) {
        val doc = PdfDocument()
        // Full US Letter page, but the actual form only uses the upper portion (wide whitespace below!)
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B2A4A")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            style = Paint.Style.FILL
        }
        val lightBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEF2FF")
            style = Paint.Style.FILL
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            strokeWidth = 1f
        }

        // Form box positioned inside wide margins: x=68..544, y=72..410
        val box = RectF(68f, 72f, 544f, 410f)
        c.drawRect(box, borderPaint)
        c.drawRect(RectF(box.left, box.top, box.right, box.top + 44f), headerBg)
        c.drawText("FORM A-104  |  EQUIPMENT CHECK-IN SLIP", box.left + 16f, box.top + 28f, titlePaint)

        // Metadata row
        c.drawRect(RectF(box.left + 12f, box.top + 56f, box.right - 12f, box.top + 96f), lightBg)
        c.drawText("ASSET TAG", box.left + 22f, box.top + 72f, labelPaint)
        c.drawText("EQ-2026-8841", box.left + 22f, box.top + 88f, bodyPaint)
        c.drawText("DEPARTMENT", box.left + 185f, box.top + 72f, labelPaint)
        c.drawText("Field Operations", box.left + 185f, box.top + 88f, bodyPaint)
        c.drawText("DATE", box.left + 350f, box.top + 72f, labelPaint)
        c.drawText("12 / 23 / 2026", box.left + 350f, box.top + 88f, bodyPaint)

        // Checklist lines
        val items = listOf(
            "[ X ]  Power adapter & battery verified",
            "[ X ]  Calibration seal intact",
            "[   ]  Accessories returned to bay",
            "[ X ]  Ready for dispatch"
        )
        var y = box.top + 126f
        items.forEach { line ->
            c.drawText(line, box.left + 22f, y, bodyPaint)
            c.drawLine(box.left + 18f, y + 10f, box.right - 18f, y + 10f, linePaint)
            y += 32f
        }

        // Signature block
        c.drawText("INSPECTOR SIGNATURE:", box.left + 22f, box.bottom - 52f, labelPaint)
        c.drawLine(box.left + 165f, box.bottom - 50f, box.left + 345f, box.bottom - 50f, borderPaint)
        c.drawText("NOTES: Trim bottom blank space before merging 2-on-1.", box.left + 22f, box.bottom - 20f, labelPaint)

        doc.finishPage(page)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
    }

    private fun generateShippingLabelPdf(outFile: File) {
        val doc = PdfDocument()
        // A4 page with a centered shipping label surrounded by big margins
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val accentBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EA580C")
            style = Paint.Style.FILL
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        val bigCode = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 24f
            typeface = Typeface.MONOSPACE
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 12f
        }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            style = Paint.Style.FILL
        }

        val box = RectF(74f, 180f, 521f, 520f)
        c.drawRect(box, borderPaint)
        c.drawRect(RectF(box.left, box.top, box.right, box.top + 46f), accentBg)
        c.drawText("PRIORITY PARCEL  |  ROUTING SLIP #09", box.left + 16f, box.top + 30f, whiteBold)

        c.drawText("SHIP TO:", box.left + 18f, box.top + 74f, bodyPaint)
        c.drawText("NORTHWEST FIELD DEPOT - BAY 4", box.left + 18f, box.top + 96f, Paint(bodyPaint).apply {
            typeface = Typeface.DEFAULT_BOLD
            textSize = 15f
        })
        c.drawText("742 INDUSTRIAL PKWY, PORTLAND OR 97209", box.left + 18f, box.top + 116f, bodyPaint)

        c.drawLine(box.left, box.top + 136f, box.right, box.top + 136f, borderPaint)
        c.drawText("ZONE: NW-04    WEIGHT: 4.2 LB    BOX 1 OF 2", box.left + 18f, box.top + 162f, Paint(bodyPaint).apply {
            typeface = Typeface.DEFAULT_BOLD
        })
        c.drawLine(box.left, box.top + 178f, box.right, box.top + 178f, borderPaint)

        // Crisp vector barcode bars
        val barPattern = intArrayOf(3, 1, 2, 4, 1, 2, 1, 3, 2, 1, 4, 2, 1, 2, 3, 1, 2, 3, 1, 4, 1, 2, 2, 3, 1, 2, 4, 1)
        var bx = box.left + 32f
        barPattern.forEachIndexed { idx, units ->
            val w = units * 3.8f
            if (idx % 2 == 0) {
                c.drawRect(bx, box.top + 196f, bx + w, box.top + 278f, barPaint)
            }
            bx += w + 2.5f
        }

        c.drawText("SC-9402-8814-2201", box.left + 72f, box.bottom - 20f, bigCode)

        doc.finishPage(page)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
    }
}
