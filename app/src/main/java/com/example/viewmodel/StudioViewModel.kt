package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.PdfEngine
import com.example.engine.SamplePdfFactory
import com.example.model.ComposerSheet
import com.example.model.CropRectNormalized
import com.example.model.EditorInspectorTab
import com.example.model.ExportedPdfRecord
import com.example.model.ImageItem
import com.example.model.ImportedPdfDocument
import com.example.model.MeasurementUnit
import com.example.model.MergeLayoutPreset
import com.example.model.PageSpec
import com.example.model.PdfPageItem
import com.example.model.SheetItem
import com.example.model.TextItem
import com.example.model.WhiteoutItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

enum class StudioScreen {
    HUB,
    EDITOR
}

enum class AlignmentAction {
    LEFT,
    CENTER_H,
    RIGHT,
    TOP,
    CENTER_V,
    BOTTOM,
    FIT_WIDTH,
    FIT_HALF_TOP,
    FIT_HALF_BOTTOM,
    FIT_HALF_LEFT,
    FIT_HALF_RIGHT
}

data class StudioUiState(
    val screen: StudioScreen = StudioScreen.HUB,
    val projectName: String = "Merged_Sheet",
    val sheets: List<ComposerSheet> = listOf(ComposerSheet()),
    val activeSheetIndex: Int = 0,
    val selectedItemId: String? = null,
    val activeInspectorTab: EditorInspectorTab = EditorInspectorTab.SIZE,
    val unit: MeasurementUnit = MeasurementUnit.INCHES,
    val showGridAndRulers: Boolean = true,
    val snapToGrid: Boolean = true,
    val bitmaps: Map<String, Bitmap> = emptyMap(),
    val pendingPdfPagePicker: ImportedPdfDocument? = null,
    val pendingTextEditItem: TextItem? = null,
    val showPageSetupDialog: Boolean = false,
    val showExportDialog: Boolean = false,
    val recentExports: List<ExportedPdfRecord> = emptyList(),
    val lastExportedRecord: ExportedPdfRecord? = null,
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val snackbarMessage: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
) {
    val activeSheet: ComposerSheet
        get() = sheets.getOrElse(activeSheetIndex) { sheets.first() }

    val selectedItem: SheetItem?
        get() = activeSheet.items.firstOrNull { it.id == selectedItemId }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val pdfEngine = PdfEngine(application.applicationContext)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<List<ComposerSheet>>()
    private val redoStack = ArrayDeque<List<ComposerSheet>>()

    init {
        refreshRecentExports()
    }

    fun refreshRecentExports() {
        viewModelScope.launch {
            val exports = pdfEngine.listRecentExports()
            _uiState.update { it.copy(recentExports = exports) }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun dismissLastExportBanner() {
        _uiState.update { it.copy(lastExportedRecord = null) }
    }

    fun navigateToHub() {
        _uiState.update { it.copy(screen = StudioScreen.HUB, selectedItemId = null) }
        refreshRecentExports()
    }

    fun startBlankSheet(pageSpec: PageSpec = PageSpec()) {
        clearHistory()
        _uiState.update {
            it.copy(
                screen = StudioScreen.EDITOR,
                projectName = "Custom_Sheet",
                sheets = listOf(ComposerSheet(pageSpec = pageSpec)),
                activeSheetIndex = 0,
                selectedItemId = null,
                activeInspectorTab = EditorInspectorTab.LAYOUT
            )
        }
    }

    /**
     * Generates and loads two real sample PDFs with realistic wide margins onto one US Letter sheet
     * so users can test Auto-Trim, 2-on-1 layouts, drag/resize handles, and real PDF export immediately.
     */
    fun loadSampleTwoOnOneProject() {
        viewModelScope.launch {
            setBusy(true, "Preparing sample PDF forms…")
            try {
                val (formA, formB) = SamplePdfFactory.createSampleForms(getApplication())
                val docA = pdfEngine.inspectPdfFile(formA, "Inspection_Form.pdf")
                val docB = pdfEngine.inspectPdfFile(formB, "Shipping_Label.pdf")

                val bmpA = pdfEngine.renderPdfPagePreview(docA.sourceFilePath, 0)
                val bmpB = pdfEngine.renderPdfPagePreview(docB.sourceFilePath, 0)

                // Automatically trim margins on the sample forms so they fit generously 2-on-1!
                val cropA = pdfEngine.computeAutoTrimCrop(bmpA)
                val cropB = pdfEngine.computeAutoTrimCrop(bmpB)

                val sheetSpec = PageSpec()
                val rawItemA = PdfPageItem(
                    label = "Inspection Form",
                    sourceFilePath = docA.sourceFilePath,
                    pageIndex = 0,
                    sourcePageWidthPt = docA.pageDimensionsPt[0].first,
                    sourcePageHeightPt = docA.pageDimensionsPt[0].second,
                    crop = cropA,
                    xPt = 24f,
                    yPt = 24f,
                    widthPt = 400f,
                    heightPt = 280f
                )
                val rawItemB = PdfPageItem(
                    label = "Shipping Label",
                    sourceFilePath = docB.sourceFilePath,
                    pageIndex = 0,
                    sourcePageWidthPt = docB.pageDimensionsPt[0].first,
                    sourcePageHeightPt = docB.pageDimensionsPt[0].second,
                    crop = cropB,
                    xPt = 24f,
                    yPt = 400f,
                    widthPt = 400f,
                    heightPt = 280f
                )

                val arranged = arrangeItemsForPreset(
                    items = listOf(rawItemA, rawItemB),
                    pageSpec = sheetSpec,
                    preset = MergeLayoutPreset.STACK_TOP_BOTTOM,
                    selectedId = null
                )

                clearHistory()
                _uiState.update { state ->
                    state.copy(
                        screen = StudioScreen.EDITOR,
                        projectName = "Merged_Forms_2on1",
                        sheets = listOf(ComposerSheet(pageSpec = sheetSpec, items = arranged)),
                        activeSheetIndex = 0,
                        selectedItemId = arranged.firstOrNull()?.id,
                        activeInspectorTab = EditorInspectorTab.SIZE,
                        bitmaps = state.bitmaps + mapOf(
                            rawItemA.renderCacheKey to bmpA,
                            rawItemB.renderCacheKey to bmpB
                        ),
                        snackbarMessage = "Loaded 2 sample PDFs with Auto-Trim applied. Drag handles or adjust exact size!"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = "Could not load sample PDFs: ${e.message}") }
            } finally {
                setBusy(false)
            }
        }
    }

    /**
     * Handles importing 1 or more PDFs from the Android file picker.
     * - If 2+ PDFs are selected together (e.g., from "Merge 2 PDFs onto 1 Sheet"), auto-imports page 1
     *   of each, auto-trims whitespace margins, and arranges them cleanly 2-on-1 on the current sheet!
     * - If 1 PDF with multiple pages is picked, opens the Page Picker dialog so the user chooses which
     *   pages to insert (onto the same sheet or separate sheets).
     */
    fun importPdfUris(
        uris: List<Uri>,
        startFreshProject: Boolean,
        autoTrimAndStackTwoOnOne: Boolean = false
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            setBusy(true, "Importing PDF…")
            try {
                if (uris.size == 1 && !autoTrimAndStackTwoOnOne) {
                    val doc = pdfEngine.importPdfFromUri(uris.first())
                    if (doc.pageCount == 1) {
                        val bmp = pdfEngine.renderPdfPagePreview(doc.sourceFilePath, 0)
                        val dims = doc.pageDimensionsPt[0]
                        if (startFreshProject) {
                            clearHistory()
                            val spec = PageSpec()
                            val item = createFittedPdfItem(doc, 0, dims, spec)
                            _uiState.update { state ->
                                state.copy(
                                    screen = StudioScreen.EDITOR,
                                    projectName = doc.displayName.removeSuffix(".pdf") + "_Edited",
                                    sheets = listOf(ComposerSheet(pageSpec = spec, items = listOf(item))),
                                    activeSheetIndex = 0,
                                    selectedItemId = item.id,
                                    bitmaps = state.bitmaps + (item.renderCacheKey to bmp),
                                    snackbarMessage = "Imported ${doc.displayName}"
                                )
                            }
                        } else {
                            commitHistorySnapshot()
                            val spec = _uiState.value.activeSheet.pageSpec
                            val item = createFittedPdfItem(doc, 0, dims, spec)
                            _uiState.update { state ->
                                val updatedSheets = state.sheets.toMutableList()
                                val current = updatedSheets[state.activeSheetIndex]
                                updatedSheets[state.activeSheetIndex] = current.copy(items = current.items + item)
                                state.copy(
                                    sheets = updatedSheets,
                                    selectedItemId = item.id,
                                    bitmaps = state.bitmaps + (item.renderCacheKey to bmp),
                                    snackbarMessage = "Added ${doc.displayName} to sheet"
                                )
                            }
                        }
                    } else {
                        // Multi-page PDF -> let user pick pages
                        if (startFreshProject) {
                            clearHistory()
                            _uiState.update {
                                it.copy(
                                    screen = StudioScreen.EDITOR,
                                    projectName = doc.displayName.removeSuffix(".pdf") + "_Edited",
                                    sheets = listOf(ComposerSheet()),
                                    activeSheetIndex = 0,
                                    selectedItemId = null,
                                    pendingPdfPagePicker = doc
                                )
                            }
                        } else {
                            _uiState.update { it.copy(pendingPdfPagePicker = doc) }
                        }
                    }
                } else {
                    // Multi-PDF merge workflow (or auto 2-on-1 workflow)
                    val importedDocs = uris.map { pdfEngine.importPdfFromUri(it) }
                    val newBitmaps = mutableMapOf<String, Bitmap>()
                    val newItems = mutableListOf<SheetItem>()
                    val baseSpec = if (startFreshProject) PageSpec() else _uiState.value.activeSheet.pageSpec

                    importedDocs.forEach { doc ->
                        val bmp = pdfEngine.renderPdfPagePreview(doc.sourceFilePath, 0)
                        val crop = pdfEngine.computeAutoTrimCrop(bmp)
                        val dims = doc.pageDimensionsPt[0]
                        val item = PdfPageItem(
                            label = doc.displayName.removeSuffix(".pdf"),
                            sourceFilePath = doc.sourceFilePath,
                            pageIndex = 0,
                            sourcePageWidthPt = dims.first,
                            sourcePageHeightPt = dims.second,
                            crop = crop,
                            xPt = baseSpec.marginPt,
                            yPt = baseSpec.marginPt,
                            widthPt = dims.first * crop.widthFraction,
                            heightPt = dims.second * crop.heightFraction
                        )
                        newBitmaps[item.renderCacheKey] = bmp
                        newItems.add(item)
                    }

                    val existingItems = if (startFreshProject) emptyList() else _uiState.value.activeSheet.items
                    val combined = existingItems + newItems
                    val preset = when {
                        combined.size <= 2 -> MergeLayoutPreset.STACK_TOP_BOTTOM
                        else -> MergeLayoutPreset.QUAD_GRID
                    }
                    val arranged = arrangeItemsForPreset(combined, baseSpec, preset, null)

                    if (startFreshProject) {
                        clearHistory()
                        _uiState.update { state ->
                            state.copy(
                                screen = StudioScreen.EDITOR,
                                projectName = "Merged_${importedDocs.size}_PDFs",
                                sheets = listOf(ComposerSheet(pageSpec = baseSpec, items = arranged)),
                                activeSheetIndex = 0,
                                selectedItemId = arranged.lastOrNull()?.id,
                                activeInspectorTab = EditorInspectorTab.LAYOUT,
                                bitmaps = state.bitmaps + newBitmaps,
                                snackbarMessage = if (importedDocs.size == 1) {
                                    "Added 1st PDF (Auto-Trimmed). Tap '+ PDF' to add your 2nd PDF onto this sheet!"
                                } else {
                                    "Merged ${importedDocs.size} PDFs onto 1 sheet with Auto-Trim!"
                                }
                            )
                        }
                    } else {
                        commitHistorySnapshot()
                        _uiState.update { state ->
                            val updatedSheets = state.sheets.toMutableList()
                            val current = updatedSheets[state.activeSheetIndex]
                            updatedSheets[state.activeSheetIndex] = current.copy(items = arranged)
                            state.copy(
                                sheets = updatedSheets,
                                selectedItemId = arranged.lastOrNull()?.id,
                                bitmaps = state.bitmaps + newBitmaps,
                                snackbarMessage = "Added ${importedDocs.size} PDF(s) onto sheet"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = "PDF import failed: ${e.message}") }
            } finally {
                setBusy(false)
            }
        }
    }

    fun openRecentExportInEditor(record: ExportedPdfRecord) {
        viewModelScope.launch {
            setBusy(true, "Opening ${record.fileName}…")
            try {
                val doc = pdfEngine.inspectPdfFile(File(record.filePath), record.fileName)
                val newSheets = mutableListOf<ComposerSheet>()
                val newBitmaps = mutableMapOf<String, Bitmap>()
                for (i in 0 until doc.pageCount) {
                    val dims = doc.pageDimensionsPt[i]
                    val bmp = pdfEngine.renderPdfPagePreview(doc.sourceFilePath, i)
                    val spec = PageSpec(
                        preset = com.example.model.PaperPreset.CUSTOM,
                        orientation = if (dims.first > dims.second) {
                            com.example.model.PageOrientation.LANDSCAPE
                        } else {
                            com.example.model.PageOrientation.PORTRAIT
                        },
                        customWidthPt = min(dims.first, dims.second),
                        customHeightPt = max(dims.first, dims.second),
                        marginPt = 24f
                    )
                    val item = PdfPageItem(
                        label = "${record.fileName.removeSuffix(".pdf")} p.${i + 1}",
                        sourceFilePath = doc.sourceFilePath,
                        pageIndex = i,
                        sourcePageWidthPt = dims.first,
                        sourcePageHeightPt = dims.second,
                        xPt = 0f,
                        yPt = 0f,
                        widthPt = dims.first,
                        heightPt = dims.second
                    )
                    newBitmaps[item.renderCacheKey] = bmp
                    newSheets.add(ComposerSheet(pageSpec = spec, items = listOf(item)))
                }
                clearHistory()
                _uiState.update { state ->
                    state.copy(
                        screen = StudioScreen.EDITOR,
                        projectName = record.fileName.removeSuffix(".pdf"),
                        sheets = newSheets,
                        activeSheetIndex = 0,
                        selectedItemId = newSheets.firstOrNull()?.items?.firstOrNull()?.id,
                        bitmaps = state.bitmaps + newBitmaps
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = "Could not open PDF: ${e.message}") }
            } finally {
                setBusy(false)
            }
        }
    }

    fun dismissPdfPagePicker() {
        _uiState.update { it.copy(pendingPdfPagePicker = null) }
    }

    fun confirmImportPdfPages(
        doc: ImportedPdfDocument,
        pageIndices: List<Int>,
        placeOnSameSheet: Boolean,
        autoTrim: Boolean
    ) {
        if (pageIndices.isEmpty()) {
            dismissPdfPagePicker()
            return
        }
        viewModelScope.launch {
            dismissPdfPagePicker()
            setBusy(true, "Rendering ${pageIndices.size} page(s)…")
            try {
                commitHistorySnapshot()
                val newBitmaps = mutableMapOf<String, Bitmap>()
                val currentSheet = _uiState.value.activeSheet
                val spec = currentSheet.pageSpec

                if (placeOnSameSheet) {
                    val created = pageIndices.map { pageIdx ->
                        val bmp = pdfEngine.renderPdfPagePreview(doc.sourceFilePath, pageIdx)
                        val crop = if (autoTrim) pdfEngine.computeAutoTrimCrop(bmp) else CropRectNormalized()
                        val dims = doc.pageDimensionsPt[pageIdx]
                        val item = PdfPageItem(
                            label = "${doc.displayName.removeSuffix(".pdf")} p.${pageIdx + 1}",
                            sourceFilePath = doc.sourceFilePath,
                            pageIndex = pageIdx,
                            sourcePageWidthPt = dims.first,
                            sourcePageHeightPt = dims.second,
                            crop = crop,
                            xPt = spec.marginPt,
                            yPt = spec.marginPt,
                            widthPt = dims.first * crop.widthFraction,
                            heightPt = dims.second * crop.heightFraction
                        )
                        newBitmaps[item.renderCacheKey] = bmp
                        item
                    }
                    val combined = currentSheet.items + created
                    val preset = when {
                        combined.size == 1 -> MergeLayoutPreset.FULL_FIT
                        combined.size == 2 -> MergeLayoutPreset.STACK_TOP_BOTTOM
                        else -> MergeLayoutPreset.QUAD_GRID
                    }
                    val arranged = arrangeItemsForPreset(combined, spec, preset, null)
                    _uiState.update { state ->
                        val updatedSheets = state.sheets.toMutableList()
                        updatedSheets[state.activeSheetIndex] = currentSheet.copy(items = arranged)
                        state.copy(
                            sheets = updatedSheets,
                            selectedItemId = arranged.lastOrNull()?.id,
                            bitmaps = state.bitmaps + newBitmaps,
                            snackbarMessage = "Placed ${pageIndices.size} page(s) on sheet"
                        )
                    }
                } else {
                    // Add each selected page as its own sheet
                    val addedSheets = pageIndices.map { pageIdx ->
                        val bmp = pdfEngine.renderPdfPagePreview(doc.sourceFilePath, pageIdx)
                        val crop = if (autoTrim) pdfEngine.computeAutoTrimCrop(bmp) else CropRectNormalized()
                        val dims = doc.pageDimensionsPt[pageIdx]
                        val item = createFittedPdfItem(doc, pageIdx, dims, spec, crop)
                        newBitmaps[item.renderCacheKey] = bmp
                        ComposerSheet(pageSpec = spec, items = listOf(item))
                    }
                    _uiState.update { state ->
                        val baseSheets = if (state.sheets.size == 1 && state.sheets.first().items.isEmpty()) {
                            emptyList()
                        } else {
                            state.sheets
                        }
                        val combinedSheets = baseSheets + addedSheets
                        state.copy(
                            sheets = combinedSheets,
                            activeSheetIndex = baseSheets.size,
                            selectedItemId = addedSheets.firstOrNull()?.items?.firstOrNull()?.id,
                            bitmaps = state.bitmaps + newBitmaps,
                            snackbarMessage = "Added ${addedSheets.size} sheet(s)"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = "Page import failed: ${e.message}") }
            } finally {
                setBusy(false)
            }
        }
    }

    suspend fun loadThumbnailForPicker(sourceFilePath: String, pageIndex: Int): Bitmap {
        return pdfEngine.renderPdfThumbnail(sourceFilePath, pageIndex)
    }

    fun importImageUri(uri: Uri) {
        viewModelScope.launch {
            setBusy(true, "Importing image…")
            try {
                val (file, name, dims) = pdfEngine.importImageFromUri(uri)
                val bmp = pdfEngine.loadImagePreview(file.absolutePath)
                val spec = _uiState.value.activeSheet.pageSpec
                val maxW = (spec.widthPt - spec.marginPt * 2f) * 0.65f
                val maxH = (spec.heightPt - spec.marginPt * 2f) * 0.45f
                val ratio = dims.first.toFloat() / dims.second.toFloat().coerceAtLeast(1f)
                val (w, h) = fitWithin(ratio, maxW, maxH)

                val item = ImageItem(
                    label = name.substringBeforeLast('.').ifBlank { "Image" },
                    sourceFilePath = file.absolutePath,
                    naturalWidthPx = dims.first,
                    naturalHeightPx = dims.second,
                    xPt = (spec.widthPt - w) / 2f,
                    yPt = (spec.heightPt - h) / 2f,
                    widthPt = w,
                    heightPt = h
                )
                commitHistorySnapshot()
                _uiState.update { state ->
                    val updatedSheets = state.sheets.toMutableList()
                    val current = updatedSheets[state.activeSheetIndex]
                    updatedSheets[state.activeSheetIndex] = current.copy(items = current.items + item)
                    state.copy(
                        sheets = updatedSheets,
                        selectedItemId = item.id,
                        activeInspectorTab = EditorInspectorTab.SIZE,
                        bitmaps = state.bitmaps + (item.renderCacheKey to bmp),
                        snackbarMessage = "Image added to sheet"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = "Could not import image: ${e.message}") }
            } finally {
                setBusy(false)
            }
        }
    }

    fun addTextOverlay() {
        val spec = _uiState.value.activeSheet.pageSpec
        val newItem = TextItem(
            label = "Text Note",
            text = "Tap to edit text",
            fontSizePt = 14f,
            xPt = spec.widthPt * 0.25f,
            yPt = spec.heightPt * 0.25f,
            widthPt = 210f,
            heightPt = 40f,
            backgroundColorArgb = 0xFFFFFFFFL
        )
        commitHistorySnapshot()
        updateActiveSheet { sheet -> sheet.copy(items = sheet.items + newItem) }
        _uiState.update {
            it.copy(
                selectedItemId = newItem.id,
                pendingTextEditItem = newItem
            )
        }
    }

    fun openTextEditorForSelected() {
        val selected = _uiState.value.selectedItem as? TextItem ?: return
        _uiState.update { it.copy(pendingTextEditItem = selected) }
    }

    fun dismissTextEditor() {
        _uiState.update { it.copy(pendingTextEditItem = null) }
    }

    fun saveTextItemEdit(updated: TextItem) {
        commitHistorySnapshot()
        updateActiveSheet { sheet ->
            sheet.copy(items = sheet.items.map { if (it.id == updated.id) updated else it })
        }
        _uiState.update { it.copy(pendingTextEditItem = null, selectedItemId = updated.id) }
    }

    fun addWhiteoutPatch() {
        val spec = _uiState.value.activeSheet.pageSpec
        val patch = WhiteoutItem(
            label = "Whiteout Cover",
            fillColorArgb = 0xFFFFFFFFL,
            xPt = spec.widthPt * 0.30f,
            yPt = spec.heightPt * 0.35f,
            widthPt = 160f,
            heightPt = 36f
        )
        commitHistorySnapshot()
        updateActiveSheet { sheet -> sheet.copy(items = sheet.items + patch) }
        _uiState.update {
            it.copy(
                selectedItemId = patch.id,
                activeInspectorTab = EditorInspectorTab.SIZE,
                snackbarMessage = "Whiteout patch placed — drag over any text to mask it"
            )
        }
    }

    fun selectItem(itemId: String?) {
        _uiState.update { it.copy(selectedItemId = itemId) }
    }

    fun setInspectorTab(tab: EditorInspectorTab) {
        _uiState.update { it.copy(activeInspectorTab = tab) }
    }

    fun toggleUnit() {
        _uiState.update {
            it.copy(
                unit = if (it.unit == MeasurementUnit.INCHES) {
                    MeasurementUnit.MILLIMETERS
                } else {
                    MeasurementUnit.INCHES
                }
            )
        }
    }

    fun toggleGridAndRulers() {
        _uiState.update { it.copy(showGridAndRulers = !it.showGridAndRulers) }
    }

    fun toggleSnapToGrid() {
        _uiState.update { it.copy(snapToGrid = !it.snapToGrid) }
    }

    fun setShowPageSetupDialog(show: Boolean) {
        _uiState.update { it.copy(showPageSetupDialog = show) }
    }

    fun setShowExportDialog(show: Boolean) {
        _uiState.update { it.copy(showExportDialog = show) }
    }

    fun updatePageSpec(newSpec: PageSpec) {
        commitHistorySnapshot()
        updateActiveSheet { it.copy(pageSpec = newSpec) }
        _uiState.update { it.copy(showPageSetupDialog = false) }
    }

    fun addBlankSheetToProject() {
        commitHistorySnapshot()
        val spec = _uiState.value.activeSheet.pageSpec
        _uiState.update { state ->
            val updated = state.sheets + ComposerSheet(pageSpec = spec)
            state.copy(
                sheets = updated,
                activeSheetIndex = updated.lastIndex,
                selectedItemId = null
            )
        }
    }

    fun selectSheet(index: Int) {
        _uiState.update { state ->
            val safe = index.coerceIn(0, state.sheets.lastIndex)
            state.copy(activeSheetIndex = safe, selectedItemId = null)
        }
    }

    fun deleteActiveSheet() {
        if (_uiState.value.sheets.size <= 1) {
            commitHistorySnapshot()
            updateActiveSheet { it.copy(items = emptyList()) }
            _uiState.update { it.copy(selectedItemId = null, snackbarMessage = "Cleared sheet") }
            return
        }
        commitHistorySnapshot()
        _uiState.update { state ->
            val updated = state.sheets.toMutableList().apply { removeAt(state.activeSheetIndex) }
            val nextIdx = state.activeSheetIndex.coerceAtMost(updated.lastIndex)
            state.copy(sheets = updated, activeSheetIndex = nextIdx, selectedItemId = null)
        }
    }

    // --- Direct Canvas Manipulation & Exact Sizing ---

    fun beginGestureTransform() {
        commitHistorySnapshot()
    }

    fun moveItemBy(itemId: String, dxPt: Float, dyPt: Float, applySnap: Boolean = false) {
        val snapStep = if (applySnap && _uiState.value.snapToGrid) {
            if (_uiState.value.unit == MeasurementUnit.INCHES) 18f else 14.173f // 0.25" or 5mm
        } else 0f

        updateActiveSheet { sheet ->
            sheet.copy(items = sheet.items.map { item ->
                if (item.id != itemId || item.locked) item
                else {
                    var nx = (item.xPt + dxPt).coerceIn(-item.widthPt * 0.5f, sheet.pageSpec.widthPt - 16f)
                    var ny = (item.yPt + dyPt).coerceIn(-item.heightPt * 0.5f, sheet.pageSpec.heightPt - 16f)
                    if (snapStep > 0f) {
                        // Magnetic center snap
                        val centerTargetX = (sheet.pageSpec.widthPt - item.widthPt) / 2f
                        val centerTargetY = (sheet.pageSpec.heightPt - item.heightPt) / 2f
                        nx = if (kotlin.math.abs(nx - centerTargetX) < 10f) centerTargetX
                        else round(nx / snapStep) * snapStep
                        ny = if (kotlin.math.abs(ny - centerTargetY) < 10f) centerTargetY
                        else round(ny / snapStep) * snapStep
                    }
                    item.withTransform(xPt = nx, yPt = ny)
                }
            })
        }
    }

    fun resizeItemDirect(
        itemId: String,
        newXPt: Float,
        newYPt: Float,
        newWidthPt: Float,
        newHeightPt: Float
    ) {
        val minSize = 24f
        updateActiveSheet { sheet ->
            sheet.copy(items = sheet.items.map { item ->
                if (item.id != itemId || item.locked) item
                else {
                    val w = newWidthPt.coerceIn(minSize, sheet.pageSpec.widthPt * 2f)
                    val h = newHeightPt.coerceIn(minSize, sheet.pageSpec.heightPt * 2f)
                    item.withTransform(
                        xPt = newXPt,
                        yPt = newYPt,
                        widthPt = w,
                        heightPt = h
                    )
                }
            })
        }
    }

    fun setSelectedDimensions(widthPt: Float?, heightPt: Float?, recordHistory: Boolean = false) {
        val item = _uiState.value.selectedItem ?: return
        if (item.locked) return
        if (recordHistory) commitHistorySnapshot()

        val ratio = naturalAspectRatioOf(item)
        var newW = (widthPt ?: item.widthPt).coerceIn(20f, 1600f)
        var newH = (heightPt ?: item.heightPt).coerceIn(20f, 1600f)

        if (item.aspectLocked) {
            if (widthPt != null && heightPt == null) {
                newH = (newW / ratio).coerceIn(20f, 1600f)
            } else if (heightPt != null && widthPt == null) {
                newW = (newH * ratio).coerceIn(20f, 1600f)
            }
        }
        // Keep center anchored when resizing via sliders/steppers
        val cx = item.xPt + item.widthPt / 2f
        val cy = item.yPt + item.heightPt / 2f
        updateItem(item.id) {
            it.withTransform(
                xPt = cx - newW / 2f,
                yPt = cy - newH / 2f,
                widthPt = newW,
                heightPt = newH
            )
        }
    }

    fun scaleSelectedByPercent(percentOfPageWidth: Float) {
        val item = _uiState.value.selectedItem ?: return
        if (item.locked) return
        val spec = _uiState.value.activeSheet.pageSpec
        val printableW = (spec.widthPt - spec.marginPt * 2f).coerceAtLeast(72f)
        val targetW = printableW * (percentOfPageWidth / 100f)
        setSelectedDimensions(widthPt = targetW, heightPt = null, recordHistory = false)
    }

    fun rotateSelectedBy(deltaDeg: Float) {
        val item = _uiState.value.selectedItem ?: return
        if (item.locked) return
        commitHistorySnapshot()
        val next = ((item.rotationDeg + deltaDeg) % 360f + 360f) % 360f
        updateItem(item.id) { it.withTransform(rotationDeg = next) }
    }

    fun setSelectedOpacity(opacity: Float) {
        val item = _uiState.value.selectedItem ?: return
        updateItem(item.id) { it.withTransform(opacity = opacity.coerceIn(0.1f, 1f)) }
    }

    fun toggleSelectedAspectLock() {
        val item = _uiState.value.selectedItem ?: return
        commitHistorySnapshot()
        updateItem(item.id) { it.withTransform(aspectLocked = !it.aspectLocked) }
    }

    fun toggleItemLock(itemId: String) {
        commitHistorySnapshot()
        updateItem(itemId) { it.withTransform(locked = !it.locked) }
    }

    fun applyAlignment(action: AlignmentAction) {
        val item = _uiState.value.selectedItem ?: return
        if (item.locked) return
        commitHistorySnapshot()
        val spec = _uiState.value.activeSheet.pageSpec
        val m = spec.marginPt
        val availW = (spec.widthPt - m * 2f).coerceAtLeast(72f)
        val availH = (spec.heightPt - m * 2f).coerceAtLeast(72f)
        val ratio = naturalAspectRatioOf(item)
        val gap = 14f

        val updated = when (action) {
            AlignmentAction.LEFT -> item.withTransform(xPt = m)
            AlignmentAction.CENTER_H -> item.withTransform(xPt = (spec.widthPt - item.widthPt) / 2f)
            AlignmentAction.RIGHT -> item.withTransform(xPt = spec.widthPt - m - item.widthPt)
            AlignmentAction.TOP -> item.withTransform(yPt = m)
            AlignmentAction.CENTER_V -> item.withTransform(yPt = (spec.heightPt - item.heightPt) / 2f)
            AlignmentAction.BOTTOM -> item.withTransform(yPt = spec.heightPt - m - item.heightPt)
            AlignmentAction.FIT_WIDTH -> {
                val h = if (item.aspectLocked) availW / ratio else item.heightPt
                item.withTransform(xPt = m, widthPt = availW, heightPt = h)
            }
            AlignmentAction.FIT_HALF_TOP -> {
                val slotH = (availH - gap) / 2f
                val (w, h) = fitWithin(ratio, availW, slotH)
                item.withTransform(
                    xPt = m + (availW - w) / 2f,
                    yPt = m + (slotH - h) / 2f,
                    widthPt = w,
                    heightPt = h
                )
            }
            AlignmentAction.FIT_HALF_BOTTOM -> {
                val slotH = (availH - gap) / 2f
                val (w, h) = fitWithin(ratio, availW, slotH)
                item.withTransform(
                    xPt = m + (availW - w) / 2f,
                    yPt = m + slotH + gap + (slotH - h) / 2f,
                    widthPt = w,
                    heightPt = h
                )
            }
            AlignmentAction.FIT_HALF_LEFT -> {
                val slotW = (availW - gap) / 2f
                val (w, h) = fitWithin(ratio, slotW, availH)
                item.withTransform(
                    xPt = m + (slotW - w) / 2f,
                    yPt = m + (availH - h) / 2f,
                    widthPt = w,
                    heightPt = h
                )
            }
            AlignmentAction.FIT_HALF_RIGHT -> {
                val slotW = (availW - gap) / 2f
                val (w, h) = fitWithin(ratio, slotW, availH)
                item.withTransform(
                    xPt = m + slotW + gap + (slotW - w) / 2f,
                    yPt = m + (availH - h) / 2f,
                    widthPt = w,
                    heightPt = h
                )
            }
        }
        updateItem(item.id) { updated }
    }

    // --- Crop & Magic Auto-Trim ---

    fun updateSelectedCrop(newCrop: CropRectNormalized) {
        val item = _uiState.value.selectedItem ?: return
        if (item.locked) return
        val safeCrop = CropRectNormalized(
            left = newCrop.left.coerceIn(0f, 0.85f),
            top = newCrop.top.coerceIn(0f, 0.85f),
            right = newCrop.right.coerceIn((newCrop.left + 0.1f).coerceAtMost(1f), 1f),
            bottom = newCrop.bottom.coerceIn((newCrop.top + 0.1f).coerceAtMost(1f), 1f)
        )
        updateItem(item.id) { current ->
            when (current) {
                is PdfPageItem -> {
                    val next = current.copy(crop = safeCrop)
                    val nextRatio = next.croppedNaturalAspectRatio
                    val nextH = (current.widthPt / nextRatio).coerceIn(24f, 1200f)
                    next.copy(heightPt = nextH)
                }
                is ImageItem -> {
                    val next = current.copy(crop = safeCrop)
                    val nextRatio = next.croppedNaturalAspectRatio
                    val nextH = (current.widthPt / nextRatio).coerceIn(24f, 1200f)
                    next.copy(heightPt = nextH)
                }
                else -> current
            }
        }
    }

    fun autoTrimSelectedItem() {
        val item = _uiState.value.selectedItem ?: return
        val key = when (item) {
            is PdfPageItem -> item.renderCacheKey
            is ImageItem -> item.renderCacheKey
            else -> return
        }
        val bitmap = _uiState.value.bitmaps[key] ?: return
        viewModelScope.launch {
            commitHistorySnapshot()
            val tightCrop = pdfEngine.computeAutoTrimCrop(bitmap)
            updateSelectedCrop(tightCrop)
            _uiState.update {
                it.copy(snackbarMessage = "Auto-trimmed blank margins around content!")
            }
        }
    }

    fun resetSelectedCrop() {
        commitHistorySnapshot()
        updateSelectedCrop(CropRectNormalized())
    }

    // --- 2-on-1 & Grid Presets ---

    fun applyLayoutPreset(preset: MergeLayoutPreset, autoTrimAllFirst: Boolean = false) {
        viewModelScope.launch {
            commitHistorySnapshot()
            val sheet = _uiState.value.activeSheet
            val preparedItems = if (autoTrimAllFirst) {
                sheet.items.map { item ->
                    when (item) {
                        is PdfPageItem -> {
                            val bmp = _uiState.value.bitmaps[item.renderCacheKey]
                            if (bmp != null) item.copy(crop = pdfEngine.computeAutoTrimCrop(bmp)) else item
                        }
                        is ImageItem -> {
                            val bmp = _uiState.value.bitmaps[item.renderCacheKey]
                            if (bmp != null) item.copy(crop = pdfEngine.computeAutoTrimCrop(bmp)) else item
                        }
                        else -> item
                    }
                }
            } else {
                sheet.items
            }

            val arranged = arrangeItemsForPreset(
                items = preparedItems,
                pageSpec = sheet.pageSpec,
                preset = preset,
                selectedId = _uiState.value.selectedItemId
            )
            updateActiveSheet { it.copy(items = arranged) }
            _uiState.update {
                it.copy(snackbarMessage = "Applied ${preset.title} layout")
            }
        }
    }

    // --- Layer Ordering & Actions ---

    fun duplicateSelectedItem() {
        val item = _uiState.value.selectedItem ?: return
        commitHistorySnapshot()
        val copy = item.duplicate(20f)
        updateActiveSheet { it.copy(items = it.items + copy) }
        _uiState.update { it.copy(selectedItemId = copy.id) }
    }

    fun deleteItem(itemId: String) {
        commitHistorySnapshot()
        updateActiveSheet { it.copy(items = it.items.filterNot { i -> i.id == itemId }) }
        _uiState.update {
            if (it.selectedItemId == itemId) it.copy(selectedItemId = null) else it
        }
    }

    fun moveLayerOrder(itemId: String, bringForward: Boolean) {
        commitHistorySnapshot()
        updateActiveSheet { sheet ->
            val list = sheet.items.toMutableList()
            val idx = list.indexOfFirst { it.id == itemId }
            if (idx < 0) return@updateActiveSheet sheet
            val targetIdx = if (bringForward) idx + 1 else idx - 1
            if (targetIdx !in list.indices) return@updateActiveSheet sheet
            val moved = list.removeAt(idx)
            list.add(targetIdx, moved)
            sheet.copy(items = list)
        }
    }

    // --- Undo / Redo ---

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.sheets
        redoStack.addLast(current)
        val previous = undoStack.removeLast()
        _uiState.update {
            it.copy(
                sheets = previous,
                activeSheetIndex = it.activeSheetIndex.coerceAtMost(previous.lastIndex),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.sheets
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        _uiState.update {
            it.copy(
                sheets = next,
                activeSheetIndex = it.activeSheetIndex.coerceAtMost(next.lastIndex),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    // --- Export & Save ---

    fun exportCurrentProject(fileName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(showExportDialog = false, projectName = fileName.removeSuffix(".pdf")) }
            setBusy(true, "Rendering print-resolution PDF…")
            try {
                val record = pdfEngine.exportProjectToPdf(_uiState.value.sheets, fileName)
                val exports = pdfEngine.listRecentExports()
                _uiState.update {
                    it.copy(
                        recentExports = exports,
                        lastExportedRecord = record,
                        snackbarMessage = "Exported ${record.fileName} (${record.pageCount} page${if (record.pageCount == 1) "" else "s"})"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = "Export failed: ${e.message}") }
            } finally {
                setBusy(false)
            }
        }
    }

    fun saveExportToUserUri(sourceFilePath: String, destinationUri: Uri) {
        viewModelScope.launch {
            setBusy(true, "Saving copy to device…")
            try {
                pdfEngine.copyFileToUri(sourceFilePath, destinationUri)
                _uiState.update { it.copy(snackbarMessage = "Saved PDF to your device!") }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = "Save failed: ${e.message}") }
            } finally {
                setBusy(false)
            }
        }
    }

    fun deleteRecentExport(record: ExportedPdfRecord) {
        viewModelScope.launch {
            pdfEngine.deleteExport(record.filePath)
            refreshRecentExports()
        }
    }

    // --- Helpers ---

    private fun commitHistorySnapshot() {
        undoStack.addLast(_uiState.value.sheets)
        if (undoStack.size > 30) undoStack.removeFirst()
        redoStack.clear()
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    private fun clearHistory() {
        undoStack.clear()
        redoStack.clear()
        _uiState.update { it.copy(canUndo = false, canRedo = false) }
    }

    private fun setBusy(busy: Boolean, message: String = "") {
        _uiState.update { it.copy(isBusy = busy, busyMessage = message) }
    }

    private fun updateActiveSheet(transform: (ComposerSheet) -> ComposerSheet) {
        _uiState.update { state ->
            val updated = state.sheets.toMutableList()
            val idx = state.activeSheetIndex.coerceIn(0, updated.lastIndex)
            updated[idx] = transform(updated[idx])
            state.copy(sheets = updated)
        }
    }

    private fun updateItem(itemId: String, transform: (SheetItem) -> SheetItem) {
        updateActiveSheet { sheet ->
            sheet.copy(items = sheet.items.map { if (it.id == itemId) transform(it) else it })
        }
    }

    private fun createFittedPdfItem(
        doc: ImportedPdfDocument,
        pageIndex: Int,
        dims: Pair<Float, Float>,
        spec: PageSpec,
        crop: CropRectNormalized = CropRectNormalized()
    ): PdfPageItem {
        val availW = (spec.widthPt - spec.marginPt * 2f).coerceAtLeast(72f)
        val availH = (spec.heightPt - spec.marginPt * 2f).coerceAtLeast(72f)
        val croppedW = dims.first * crop.widthFraction
        val croppedH = dims.second * crop.heightFraction
        val ratio = if (croppedH > 0.01f) croppedW / croppedH else 1f
        val (w, h) = fitWithin(ratio, availW, availH)
        return PdfPageItem(
            label = if (doc.pageCount > 1) {
                "${doc.displayName.removeSuffix(".pdf")} p.${pageIndex + 1}"
            } else {
                doc.displayName.removeSuffix(".pdf")
            },
            sourceFilePath = doc.sourceFilePath,
            pageIndex = pageIndex,
            sourcePageWidthPt = dims.first,
            sourcePageHeightPt = dims.second,
            crop = crop,
            xPt = spec.marginPt + (availW - w) / 2f,
            yPt = spec.marginPt + (availH - h) / 2f,
            widthPt = w,
            heightPt = h
        )
    }

    private fun arrangeItemsForPreset(
        items: List<SheetItem>,
        pageSpec: PageSpec,
        preset: MergeLayoutPreset,
        selectedId: String?
    ): List<SheetItem> {
        if (items.isEmpty()) return items
        val m = pageSpec.marginPt
        val availW = (pageSpec.widthPt - m * 2f).coerceAtLeast(72f)
        val availH = (pageSpec.heightPt - m * 2f).coerceAtLeast(72f)
        val gap = 14f

        // Separate visual media/PDF pages from annotations so text/whiteout stays untouched on layout
        val mediaItems = items.filter { it is PdfPageItem || it is ImageItem }
        val overlayItems = items.filter { it !is PdfPageItem && it !is ImageItem }
        if (mediaItems.isEmpty()) return items

        val arrangedMedia = when (preset) {
            MergeLayoutPreset.FULL_FIT -> {
                val targetId = selectedId ?: mediaItems.first().id
                mediaItems.map { item ->
                    if (item.id != targetId) item
                    else {
                        val (w, h) = fitWithin(naturalAspectRatioOf(item), availW, availH)
                        item.withTransform(
                            xPt = m + (availW - w) / 2f,
                            yPt = m + (availH - h) / 2f,
                            widthPt = w,
                            heightPt = h,
                            rotationDeg = 0f
                        )
                    }
                }
            }

            MergeLayoutPreset.STACK_TOP_BOTTOM -> {
                val slots = max(2, mediaItems.size)
                val slotH = (availH - gap * (slots - 1)) / slots.toFloat()
                mediaItems.mapIndexed { idx, item ->
                    val (w, h) = fitWithin(naturalAspectRatioOf(item), availW, slotH)
                    val slotTop = m + idx * (slotH + gap)
                    item.withTransform(
                        xPt = m + (availW - w) / 2f,
                        yPt = slotTop + (slotH - h) / 2f,
                        widthPt = w,
                        heightPt = h,
                        rotationDeg = 0f
                    )
                }
            }

            MergeLayoutPreset.SIDE_BY_SIDE -> {
                val slots = max(2, mediaItems.size)
                val slotW = (availW - gap * (slots - 1)) / slots.toFloat()
                mediaItems.mapIndexed { idx, item ->
                    val (w, h) = fitWithin(naturalAspectRatioOf(item), slotW, availH)
                    val slotLeft = m + idx * (slotW + gap)
                    item.withTransform(
                        xPt = slotLeft + (slotW - w) / 2f,
                        yPt = m + (availH - h) / 2f,
                        widthPt = w,
                        heightPt = h,
                        rotationDeg = 0f
                    )
                }
            }

            MergeLayoutPreset.QUAD_GRID -> {
                val cols = 2
                val rows = max(2, (mediaItems.size + 1) / 2)
                val cellW = (availW - gap * (cols - 1)) / cols.toFloat()
                val cellH = (availH - gap * (rows - 1)) / rows.toFloat()
                mediaItems.mapIndexed { idx, item ->
                    val col = idx % cols
                    val row = idx / cols
                    val (w, h) = fitWithin(naturalAspectRatioOf(item), cellW, cellH)
                    val left = m + col * (cellW + gap)
                    val top = m + row * (cellH + gap)
                    item.withTransform(
                        xPt = left + (cellW - w) / 2f,
                        yPt = top + (cellH - h) / 2f,
                        widthPt = w,
                        heightPt = h,
                        rotationDeg = 0f
                    )
                }
            }
        }
        return arrangedMedia + overlayItems
    }

    private fun naturalAspectRatioOf(item: SheetItem): Float = when (item) {
        is PdfPageItem -> item.croppedNaturalAspectRatio
        is ImageItem -> item.croppedNaturalAspectRatio
        else -> if (item.heightPt > 0.01f) item.widthPt / item.heightPt else 1f
    }

    private fun fitWithin(aspectRatio: Float, maxW: Float, maxH: Float): Pair<Float, Float> {
        val safeRatio = aspectRatio.coerceIn(0.1f, 10f)
        return if (maxW / maxH > safeRatio) {
            val h = maxH
            val w = h * safeRatio
            w to h
        } else {
            val w = maxW
            val h = w / safeRatio
            w to h
        }
    }
}
