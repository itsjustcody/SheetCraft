package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ExportedPdfRecord
import com.example.ui.screens.PdfEditorScreen
import com.example.ui.screens.StudioHubScreen
import com.example.ui.theme.SheetCraftTheme
import com.example.viewmodel.StudioScreen
import com.example.viewmodel.StudioViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SheetCraftTheme {
                SheetCraftApp()
            }
        }
    }
}

@Composable
fun SheetCraftApp(viewModel: StudioViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Tracks which exported PDF is being saved via SAF CreateDocument
    var pendingSaveRecord by remember { mutableStateOf<ExportedPdfRecord?>(null) }

    // 1. Merge 2+ PDFs onto 1 Sheet (starts fresh project with Auto-Trim + 2-on-1)
    val mergeTwoPdfsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importPdfUris(
                uris = uris,
                startFreshProject = true,
                autoTrimAndStackTwoOnOne = true
            )
        }
    }

    // 2. Edit Single PDF from Hub (starts fresh project)
    val openSinglePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPdfUris(
                uris = listOf(uri),
                startFreshProject = true,
                autoTrimAndStackTwoOnOne = false
            )
        }
    }

    // 3. Add additional PDF(s) into the currently open editor sheet
    val addPdfToEditorLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importPdfUris(
                uris = uris,
                startFreshProject = false,
                autoTrimAndStackTwoOnOne = uris.size > 1
            )
        }
    }

    // 4. Zero-permission Android Photo Picker for inserting images/logos/signatures
    val addImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importImageUri(uri)
        }
    }

    // 5. Save copy of exported PDF anywhere on device via SAF CreateDocument
    val savePdfCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val record = pendingSaveRecord
        pendingSaveRecord = null
        if (destUri != null && record != null) {
            viewModel.saveExportToUserUri(record.filePath, destUri)
        }
    }

    fun sharePdfRecord(record: ExportedPdfRecord) {
        val file = File(record.filePath)
        if (!file.exists()) return
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, record.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share or Print PDF"))
    }

    fun triggerSaveCopy(record: ExportedPdfRecord) {
        pendingSaveRecord = record
        savePdfCopyLauncher.launch(record.fileName)
    }

    when (uiState.screen) {
        StudioScreen.HUB -> {
            StudioHubScreen(
                recentExports = uiState.recentExports,
                onMergeTwoPdfsClick = {
                    mergeTwoPdfsLauncher.launch(arrayOf("application/pdf"))
                },
                onEditSinglePdfClick = {
                    openSinglePdfLauncher.launch(arrayOf("application/pdf"))
                },
                onBlankSheetClick = {
                    viewModel.startBlankSheet()
                },
                onTrySampleFormsClick = {
                    viewModel.loadSampleTwoOnOneProject()
                },
                onOpenRecentExport = { record ->
                    viewModel.openRecentExportInEditor(record)
                },
                onShareExport = ::sharePdfRecord,
                onSaveCopyExport = ::triggerSaveCopy,
                onDeleteExport = { record ->
                    viewModel.deleteRecentExport(record)
                }
            )
        }

        StudioScreen.EDITOR -> {
            PdfEditorScreen(
                uiState = uiState,
                loadThumbnail = { path, idx -> viewModel.loadThumbnailForPicker(path, idx) },
                onNavigateBack = { viewModel.navigateToHub() },
                onAddPdfClick = { addPdfToEditorLauncher.launch(arrayOf("application/pdf")) },
                onAddImageClick = {
                    addImageLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onAddTextClick = { viewModel.addTextOverlay() },
                onAddWhiteoutClick = { viewModel.addWhiteoutPatch() },
                onSelectItem = { viewModel.selectItem(it) },
                onSelectInspectorTab = { viewModel.setInspectorTab(it) },
                onToggleUnit = { viewModel.toggleUnit() },
                onToggleGrid = { viewModel.toggleGridAndRulers() },
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                onOpenPageSetup = { viewModel.setShowPageSetupDialog(true) },
                onDismissPageSetup = { viewModel.setShowPageSetupDialog(false) },
                onApplyPageSetup = { viewModel.updatePageSpec(it) },
                onAddSheet = { viewModel.addBlankSheetToProject() },
                onSelectSheet = { viewModel.selectSheet(it) },
                onBeginTransform = { viewModel.beginGestureTransform() },
                onMoveItem = { id, dx, dy, snap -> viewModel.moveItemBy(id, dx, dy, snap) },
                onResizeItem = { id, x, y, w, h -> viewModel.resizeItemDirect(id, x, y, w, h) },
                onScalePercentChange = { viewModel.scaleSelectedByPercent(it) },
                onStepWidth = { delta ->
                    val cur = uiState.selectedItem ?: return@PdfEditorScreen
                    viewModel.setSelectedDimensions(widthPt = cur.widthPt + delta, heightPt = null, recordHistory = true)
                },
                onStepHeight = { delta ->
                    val cur = uiState.selectedItem ?: return@PdfEditorScreen
                    viewModel.setSelectedDimensions(widthPt = null, heightPt = cur.heightPt + delta, recordHistory = true)
                },
                onToggleAspectLock = { viewModel.toggleSelectedAspectLock() },
                onRotate90 = { viewModel.rotateSelectedBy(90f) },
                onOpacityChange = { viewModel.setSelectedOpacity(it) },
                onAlign = { viewModel.applyAlignment(it) },
                onDuplicate = { viewModel.duplicateSelectedItem() },
                onDeleteItem = { viewModel.deleteItem(it) },
                onOpenTextEditor = { viewModel.openTextEditorForSelected() },
                onDismissTextEditor = { viewModel.dismissTextEditor() },
                onSaveTextEdit = { viewModel.saveTextItemEdit(it) },
                onCropChange = { viewModel.updateSelectedCrop(it) },
                onAutoTrimSelected = { viewModel.autoTrimSelectedItem() },
                onResetCrop = { viewModel.resetSelectedCrop() },
                onApplyPreset = { preset, trim -> viewModel.applyLayoutPreset(preset, trim) },
                onMoveLayerOrder = { id, forward -> viewModel.moveLayerOrder(id, forward) },
                onToggleLock = { viewModel.toggleItemLock(it) },
                onConfirmPdfPages = { doc, pages, sameSheet, trim ->
                    viewModel.confirmImportPdfPages(doc, pages, sameSheet, trim)
                },
                onDismissPdfPagePicker = { viewModel.dismissPdfPagePicker() },
                onOpenExportDialog = { viewModel.setShowExportDialog(true) },
                onDismissExportDialog = { viewModel.setShowExportDialog(false) },
                onConfirmExport = { name -> viewModel.exportCurrentProject(name) },
                onDismissExportComplete = { viewModel.dismissLastExportBanner() },
                onShareExport = ::sharePdfRecord,
                onSaveCopyExport = ::triggerSaveCopy,
                onConsumeSnackbar = { viewModel.consumeSnackbar() }
            )
        }
    }
}
