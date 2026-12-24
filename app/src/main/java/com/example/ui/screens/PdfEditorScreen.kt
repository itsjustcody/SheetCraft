package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Square
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CropRectNormalized
import com.example.model.EditorInspectorTab
import com.example.model.ExportedPdfRecord
import com.example.model.ImportedPdfDocument
import com.example.model.MergeLayoutPreset
import com.example.model.PageSpec
import com.example.model.TextItem
import com.example.model.formatPoints
import com.example.ui.components.EditorInspectorPanel
import com.example.ui.components.ExportCompleteDialog
import com.example.ui.components.ExportPdfDialog
import com.example.ui.components.PageSetupDialog
import com.example.ui.components.PdfPagePickerDialog
import com.example.ui.components.PdfSheetCanvas
import com.example.ui.components.TextOverlayEditorDialog
import com.example.ui.theme.MonoMeasurementStyle
import com.example.viewmodel.AlignmentAction
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorScreen(
    uiState: StudioUiState,
    loadThumbnail: suspend (String, Int) -> Bitmap,
    onNavigateBack: () -> Unit,
    onAddPdfClick: () -> Unit,
    onAddImageClick: () -> Unit,
    onAddTextClick: () -> Unit,
    onAddWhiteoutClick: () -> Unit,
    onSelectItem: (String?) -> Unit,
    onSelectInspectorTab: (EditorInspectorTab) -> Unit,
    onToggleUnit: () -> Unit,
    onToggleGrid: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenPageSetup: () -> Unit,
    onDismissPageSetup: () -> Unit,
    onApplyPageSetup: (PageSpec) -> Unit,
    onAddSheet: () -> Unit,
    onSelectSheet: (Int) -> Unit,
    onBeginTransform: () -> Unit,
    onMoveItem: (String, Float, Float, Boolean) -> Unit,
    onResizeItem: (String, Float, Float, Float, Float) -> Unit,
    onScalePercentChange: (Float) -> Unit,
    onStepWidth: (Float) -> Unit,
    onStepHeight: (Float) -> Unit,
    onToggleAspectLock: () -> Unit,
    onRotate90: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onAlign: (AlignmentAction) -> Unit,
    onDuplicate: () -> Unit,
    onDeleteItem: (String) -> Unit,
    onOpenTextEditor: () -> Unit,
    onDismissTextEditor: () -> Unit,
    onSaveTextEdit: (TextItem) -> Unit,
    onCropChange: (CropRectNormalized) -> Unit,
    onAutoTrimSelected: () -> Unit,
    onResetCrop: () -> Unit,
    onApplyPreset: (MergeLayoutPreset, Boolean) -> Unit,
    onMoveLayerOrder: (String, Boolean) -> Unit,
    onToggleLock: (String) -> Unit,
    onConfirmPdfPages: (ImportedPdfDocument, List<Int>, Boolean, Boolean) -> Unit,
    onDismissPdfPagePicker: () -> Unit,
    onOpenExportDialog: () -> Unit,
    onDismissExportDialog: () -> Unit,
    onConfirmExport: (String) -> Unit,
    onDismissExportComplete: () -> Unit,
    onShareExport: (ExportedPdfRecord) -> Unit,
    onSaveCopyExport: (ExportedPdfRecord) -> Unit,
    onConsumeSnackbar: () -> Unit
) {
    BackHandler { onNavigateBack() }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onConsumeSnackbar()
        }
    }

    val activeSheet = uiState.activeSheet

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = uiState.projectName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeSheet.pageSpec.preset.shortLabel} • ${formatPoints(activeSheet.pageSpec.widthPt, uiState.unit)} × ${formatPoints(activeSheet.pageSpec.heightPt, uiState.unit)}",
                            style = MonoMeasurementStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onUndo,
                        enabled = uiState.canUndo,
                        modifier = Modifier.testTag("undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.cd_undo)
                        )
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = uiState.canRedo,
                        modifier = Modifier.testTag("redo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = stringResource(R.string.cd_redo)
                        )
                    }
                    IconButton(
                        onClick = onToggleGrid,
                        modifier = Modifier.testTag("toggle_grid_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.showGridAndRulers) Icons.Filled.GridOn else Icons.Filled.GridOff,
                            contentDescription = stringResource(R.string.cd_toggle_grid),
                            tint = if (uiState.showGridAndRulers) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenExportDialog,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Insert & Sheet Control Strip
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = onAddPdfClick,
                            label = { Text("+ PDF") },
                            leadingIcon = {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("toolbar_add_pdf")
                        )
                        AssistChip(
                            onClick = onAddImageClick,
                            label = { Text("+ Image") },
                            leadingIcon = {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("toolbar_add_image")
                        )
                        AssistChip(
                            onClick = onAddTextClick,
                            label = { Text("+ Text") },
                            leadingIcon = {
                                Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("toolbar_add_text")
                        )
                        AssistChip(
                            onClick = onAddWhiteoutClick,
                            label = { Text("+ Whiteout") },
                            leadingIcon = {
                                Icon(Icons.Filled.Square, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("toolbar_add_whiteout")
                        )
                        AssistChip(
                            onClick = onOpenPageSetup,
                            label = { Text("Sheet Size") },
                            leadingIcon = {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("toolbar_page_setup")
                        )
                        FilterChip(
                            selected = true,
                            onClick = onToggleUnit,
                            label = { Text(uiState.unit.suffix.uppercase(), style = MonoMeasurementStyle) },
                            modifier = Modifier.testTag("toolbar_unit_toggle")
                        )

                        // Multi-sheet tabs
                        uiState.sheets.forEachIndexed { idx, _ ->
                            FilterChip(
                                selected = idx == uiState.activeSheetIndex,
                                onClick = { onSelectSheet(idx) },
                                label = { Text("Sheet ${idx + 1}") }
                            )
                        }
                        AssistChip(
                            onClick = onAddSheet,
                            label = { Text("New Sheet") },
                            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Adaptive Workspace: Side-by-side on wide/tablet screens, stacked on compact portrait screens
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val isWideLayout = maxWidth >= 680.dp

                    if (isWideLayout) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            PdfSheetCanvas(
                                sheet = activeSheet,
                                selectedItemId = uiState.selectedItemId,
                                bitmaps = uiState.bitmaps,
                                unit = uiState.unit,
                                showGridAndRulers = uiState.showGridAndRulers,
                                snapToGrid = uiState.snapToGrid,
                                onSelectItem = onSelectItem,
                                onBeginTransform = onBeginTransform,
                                onMoveItem = onMoveItem,
                                onResizeItem = onResizeItem,
                                onDoubleTapText = { onOpenTextEditor() },
                                modifier = Modifier
                                    .weight(1.35f)
                                    .fillMaxHeight()
                            )
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            EditorInspectorPanel(
                                sheet = activeSheet,
                                selectedItem = uiState.selectedItem,
                                activeTab = uiState.activeInspectorTab,
                                unit = uiState.unit,
                                onSelectTab = onSelectInspectorTab,
                                onScalePercentChange = onScalePercentChange,
                                onBeginTransform = onBeginTransform,
                                onStepWidth = onStepWidth,
                                onStepHeight = onStepHeight,
                                onToggleAspectLock = onToggleAspectLock,
                                onRotate90 = onRotate90,
                                onOpacityChange = onOpacityChange,
                                onAlign = onAlign,
                                onDuplicate = onDuplicate,
                                onDeleteItem = onDeleteItem,
                                onEditText = onOpenTextEditor,
                                onCropChange = onCropChange,
                                onAutoTrimSelected = onAutoTrimSelected,
                                onResetCrop = onResetCrop,
                                onApplyPreset = onApplyPreset,
                                onSelectItem = onSelectItem,
                                onMoveLayerOrder = onMoveLayerOrder,
                                onToggleLock = onToggleLock,
                                modifier = Modifier
                                    .width(340.dp)
                                    .fillMaxHeight()
                                    .navigationBarsPadding()
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            PdfSheetCanvas(
                                sheet = activeSheet,
                                selectedItemId = uiState.selectedItemId,
                                bitmaps = uiState.bitmaps,
                                unit = uiState.unit,
                                showGridAndRulers = uiState.showGridAndRulers,
                                snapToGrid = uiState.snapToGrid,
                                onSelectItem = onSelectItem,
                                onBeginTransform = onBeginTransform,
                                onMoveItem = onMoveItem,
                                onResizeItem = onResizeItem,
                                onDoubleTapText = { onOpenTextEditor() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1.15f)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            EditorInspectorPanel(
                                sheet = activeSheet,
                                selectedItem = uiState.selectedItem,
                                activeTab = uiState.activeInspectorTab,
                                unit = uiState.unit,
                                onSelectTab = onSelectInspectorTab,
                                onScalePercentChange = onScalePercentChange,
                                onBeginTransform = onBeginTransform,
                                onStepWidth = onStepWidth,
                                onStepHeight = onStepHeight,
                                onToggleAspectLock = onToggleAspectLock,
                                onRotate90 = onRotate90,
                                onOpacityChange = onOpacityChange,
                                onAlign = onAlign,
                                onDuplicate = onDuplicate,
                                onDeleteItem = onDeleteItem,
                                onEditText = onOpenTextEditor,
                                onCropChange = onCropChange,
                                onAutoTrimSelected = onAutoTrimSelected,
                                onResetCrop = onResetCrop,
                                onApplyPreset = onApplyPreset,
                                onSelectItem = onSelectItem,
                                onMoveLayerOrder = onMoveLayerOrder,
                                onToggleLock = onToggleLock,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.92f)
                            )
                        }
                    }
                }
            }

            // Busy Loading Overlay
            if (uiState.isBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x8810161E)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = uiState.busyMessage.ifBlank { "Working…" },
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    uiState.pendingPdfPagePicker?.let { doc ->
        PdfPagePickerDialog(
            document = doc,
            loadThumbnail = loadThumbnail,
            onDismiss = onDismissPdfPagePicker,
            onConfirm = { pages, sameSheet, trim ->
                onConfirmPdfPages(doc, pages, sameSheet, trim)
            }
        )
    }

    if (uiState.showPageSetupDialog) {
        PageSetupDialog(
            currentSpec = activeSheet.pageSpec,
            unit = uiState.unit,
            onDismiss = onDismissPageSetup,
            onSave = onApplyPageSetup
        )
    }

    uiState.pendingTextEditItem?.let { textItem ->
        TextOverlayEditorDialog(
            item = textItem,
            onDismiss = onDismissTextEditor,
            onSave = onSaveTextEdit
        )
    }

    if (uiState.showExportDialog) {
        val summary = "${activeSheet.pageSpec.preset.shortLabel} ${formatPoints(activeSheet.pageSpec.widthPt, uiState.unit)} × ${formatPoints(activeSheet.pageSpec.heightPt, uiState.unit)}"
        ExportPdfDialog(
            initialFileName = uiState.projectName,
            pageCount = uiState.sheets.size,
            sheetSummary = summary,
            onDismiss = onDismissExportDialog,
            onExport = onConfirmExport
        )
    }

    uiState.lastExportedRecord?.let { record ->
        ExportCompleteDialog(
            record = record,
            onDismiss = onDismissExportComplete,
            onShare = { onShareExport(record) },
            onSaveToDevice = { onSaveCopyExport(record) }
        )
    }
}
