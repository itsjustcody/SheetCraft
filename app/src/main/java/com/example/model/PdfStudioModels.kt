package com.example.model

import java.util.UUID

const val POINTS_PER_INCH = 72f
const val POINTS_PER_MM = 72f / 25.4f

enum class MeasurementUnit(val suffix: String, val pointsPerUnit: Float) {
    INCHES("in", POINTS_PER_INCH),
    MILLIMETERS("mm", POINTS_PER_MM)
}

enum class PageOrientation {
    PORTRAIT,
    LANDSCAPE
}

enum class PaperPreset(
    val label: String,
    val shortLabel: String,
    val widthPt: Float,
    val heightPt: Float
) {
    LETTER("US Letter (8.5 × 11 in)", "Letter", 612f, 792f),
    A4("A4 (210 × 297 mm)", "A4", 595.28f, 841.89f),
    LEGAL("US Legal (8.5 × 14 in)", "Legal", 612f, 1008f),
    HALF_LETTER("Statement (5.5 × 8.5 in)", "Half", 396f, 612f),
    LABEL_4X6("Label (4 × 6 in)", "4×6\"", 288f, 432f),
    CUSTOM("Custom Size", "Custom", 612f, 792f)
}

data class PageSpec(
    val preset: PaperPreset = PaperPreset.LETTER,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val customWidthPt: Float = 612f,
    val customHeightPt: Float = 792f,
    val marginPt: Float = 24f // ~0.33 in safe print margin
) {
    val baseWidthPt: Float
        get() = if (preset == PaperPreset.CUSTOM) customWidthPt else preset.widthPt

    val baseHeightPt: Float
        get() = if (preset == PaperPreset.CUSTOM) customHeightPt else preset.heightPt

    val widthPt: Float
        get() = if (orientation == PageOrientation.PORTRAIT) {
            minOf(baseWidthPt, baseHeightPt)
        } else {
            maxOf(baseWidthPt, baseHeightPt)
        }

    val heightPt: Float
        get() = if (orientation == PageOrientation.PORTRAIT) {
            maxOf(baseWidthPt, baseHeightPt)
        } else {
            minOf(baseWidthPt, baseHeightPt)
        }
}

data class CropRectNormalized(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val widthFraction: Float get() = (right - left).coerceAtLeast(0.05f)
    val heightFraction: Float get() = (bottom - top).coerceAtLeast(0.05f)
    val isCropped: Boolean
        get() = left > 0.005f || top > 0.005f || right < 0.995f || bottom < 0.995f
}

sealed interface SheetItem {
    val id: String
    val label: String
    val xPt: Float
    val yPt: Float
    val widthPt: Float
    val heightPt: Float
    val rotationDeg: Float
    val opacity: Float
    val aspectLocked: Boolean
    val locked: Boolean

    fun withTransform(
        xPt: Float = this.xPt,
        yPt: Float = this.yPt,
        widthPt: Float = this.widthPt,
        heightPt: Float = this.heightPt,
        rotationDeg: Float = this.rotationDeg,
        opacity: Float = this.opacity,
        aspectLocked: Boolean = this.aspectLocked,
        locked: Boolean = this.locked
    ): SheetItem

    fun duplicate(offsetPt: Float = 18f): SheetItem
}

data class PdfPageItem(
    override val id: String = UUID.randomUUID().toString(),
    override val label: String,
    val sourceFilePath: String,
    val pageIndex: Int,
    val sourcePageWidthPt: Float,
    val sourcePageHeightPt: Float,
    val crop: CropRectNormalized = CropRectNormalized(),
    override val xPt: Float,
    override val yPt: Float,
    override val widthPt: Float,
    override val heightPt: Float,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val aspectLocked: Boolean = true,
    override val locked: Boolean = false
) : SheetItem {
    val croppedNaturalAspectRatio: Float
        get() {
            val w = sourcePageWidthPt * crop.widthFraction
            val h = sourcePageHeightPt * crop.heightFraction
            return if (h > 0.01f) w / h else 1f
        }

    val renderCacheKey: String
        get() = "pdf:${sourceFilePath}#${pageIndex}"

    override fun withTransform(
        xPt: Float,
        yPt: Float,
        widthPt: Float,
        heightPt: Float,
        rotationDeg: Float,
        opacity: Float,
        aspectLocked: Boolean,
        locked: Boolean
    ): PdfPageItem = copy(
        xPt = xPt,
        yPt = yPt,
        widthPt = widthPt,
        heightPt = heightPt,
        rotationDeg = rotationDeg,
        opacity = opacity,
        aspectLocked = aspectLocked,
        locked = locked
    )

    override fun duplicate(offsetPt: Float): PdfPageItem = copy(
        id = UUID.randomUUID().toString(),
        label = "$label Copy",
        xPt = xPt + offsetPt,
        yPt = yPt + offsetPt,
        locked = false
    )
}

data class ImageItem(
    override val id: String = UUID.randomUUID().toString(),
    override val label: String,
    val sourceFilePath: String,
    val naturalWidthPx: Int,
    val naturalHeightPx: Int,
    val crop: CropRectNormalized = CropRectNormalized(),
    override val xPt: Float,
    override val yPt: Float,
    override val widthPt: Float,
    override val heightPt: Float,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val aspectLocked: Boolean = true,
    override val locked: Boolean = false
) : SheetItem {
    val croppedNaturalAspectRatio: Float
        get() {
            val w = naturalWidthPx * crop.widthFraction
            val h = naturalHeightPx * crop.heightFraction
            return if (h > 0.01f) w / h else 1f
        }

    val renderCacheKey: String
        get() = "img:$sourceFilePath"

    override fun withTransform(
        xPt: Float,
        yPt: Float,
        widthPt: Float,
        heightPt: Float,
        rotationDeg: Float,
        opacity: Float,
        aspectLocked: Boolean,
        locked: Boolean
    ): ImageItem = copy(
        xPt = xPt,
        yPt = yPt,
        widthPt = widthPt,
        heightPt = heightPt,
        rotationDeg = rotationDeg,
        opacity = opacity,
        aspectLocked = aspectLocked,
        locked = locked
    )

    override fun duplicate(offsetPt: Float): ImageItem = copy(
        id = UUID.randomUUID().toString(),
        label = "$label Copy",
        xPt = xPt + offsetPt,
        yPt = yPt + offsetPt,
        locked = false
    )
}

data class TextItem(
    override val id: String = UUID.randomUUID().toString(),
    override val label: String = "Text",
    val text: String,
    val fontSizePt: Float = 14f,
    val isBold: Boolean = false,
    val textColorArgb: Long = 0xFF131A22L,
    val backgroundColorArgb: Long = 0x00FFFFFFL, // Transparent or whiteout backing
    override val xPt: Float,
    override val yPt: Float,
    override val widthPt: Float = 200f,
    override val heightPt: Float = 36f,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val aspectLocked: Boolean = false,
    override val locked: Boolean = false
) : SheetItem {
    override fun withTransform(
        xPt: Float,
        yPt: Float,
        widthPt: Float,
        heightPt: Float,
        rotationDeg: Float,
        opacity: Float,
        aspectLocked: Boolean,
        locked: Boolean
    ): TextItem = copy(
        xPt = xPt,
        yPt = yPt,
        widthPt = widthPt,
        heightPt = heightPt,
        rotationDeg = rotationDeg,
        opacity = opacity,
        aspectLocked = aspectLocked,
        locked = locked
    )

    override fun duplicate(offsetPt: Float): TextItem = copy(
        id = UUID.randomUUID().toString(),
        xPt = xPt + offsetPt,
        yPt = yPt + offsetPt,
        locked = false
    )
}

data class WhiteoutItem(
    override val id: String = UUID.randomUUID().toString(),
    override val label: String = "Whiteout Patch",
    val fillColorArgb: Long = 0xFFFFFFFFL,
    val strokeColorArgb: Long = 0x00000000L,
    override val xPt: Float,
    override val yPt: Float,
    override val widthPt: Float = 140f,
    override val heightPt: Float = 32f,
    override val rotationDeg: Float = 0f,
    override val opacity: Float = 1f,
    override val aspectLocked: Boolean = false,
    override val locked: Boolean = false
) : SheetItem {
    override fun withTransform(
        xPt: Float,
        yPt: Float,
        widthPt: Float,
        heightPt: Float,
        rotationDeg: Float,
        opacity: Float,
        aspectLocked: Boolean,
        locked: Boolean
    ): WhiteoutItem = copy(
        xPt = xPt,
        yPt = yPt,
        widthPt = widthPt,
        heightPt = heightPt,
        rotationDeg = rotationDeg,
        opacity = opacity,
        aspectLocked = aspectLocked,
        locked = locked
    )

    override fun duplicate(offsetPt: Float): WhiteoutItem = copy(
        id = UUID.randomUUID().toString(),
        xPt = xPt + offsetPt,
        yPt = yPt + offsetPt,
        locked = false
    )
}

data class ComposerSheet(
    val id: String = UUID.randomUUID().toString(),
    val pageSpec: PageSpec = PageSpec(),
    val items: List<SheetItem> = emptyList()
)

data class ImportedPdfDocument(
    val sourceFilePath: String,
    val displayName: String,
    val pageCount: Int,
    val pageDimensionsPt: List<Pair<Float, Float>>
)

data class ExportedPdfRecord(
    val filePath: String,
    val fileName: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val lastModifiedMillis: Long
)

enum class MergeLayoutPreset(val title: String, val subtitle: String) {
    STACK_TOP_BOTTOM("Top / Bottom", "2-on-1 stacked cleanly"),
    SIDE_BY_SIDE("Side by Side", "2-on-1 left & right"),
    QUAD_GRID("2×2 Grid", "Up to 4 forms per sheet"),
    FULL_FIT("Full Sheet", "Fit selected to margins")
}

enum class EditorInspectorTab(val label: String) {
    SIZE("Size"),
    CROP("Crop"),
    LAYOUT("2-on-1"),
    LAYERS("Layers")
}

fun formatPoints(points: Float, unit: MeasurementUnit): String {
    val value = points / unit.pointsPerUnit
    return when (unit) {
        MeasurementUnit.INCHES -> String.format(java.util.Locale.US, "%.2f\"", value)
        MeasurementUnit.MILLIMETERS -> String.format(java.util.Locale.US, "%.1f mm", value)
    }
}
