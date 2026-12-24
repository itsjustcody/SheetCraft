package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ExportedPdfRecord
import com.example.model.ImportedPdfDocument
import com.example.model.MeasurementUnit
import com.example.model.PageOrientation
import com.example.model.PageSpec
import com.example.model.PaperPreset
import com.example.model.TextItem
import com.example.model.formatPoints
import com.example.ui.theme.MonoMeasurementStyle
import kotlin.math.roundToInt

@Composable
fun PdfPagePickerDialog(
    document: ImportedPdfDocument,
    loadThumbnail: suspend (String, Int) -> Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (selectedIndices: List<Int>, placeOnSameSheet: Boolean, autoTrim: Boolean) -> Unit
) {
    var selectedPages by remember(document) {
        mutableStateOf(if (document.pageCount >= 2) setOf(0, 1) else setOf(0))
    }
    var placeOnSameSheet by remember { mutableStateOf(true) }
    var autoTrim by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Select PDF Pages", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${document.displayName} (${document.pageCount} pages)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedPages.size} selected",
                        style = MonoMeasurementStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = {
                            selectedPages = if (selectedPages.size == document.pageCount) {
                                setOf(0)
                            } else {
                                (0 until document.pageCount).toSet()
                            }
                        }
                    ) {
                        Text(if (selectedPages.size == document.pageCount) "Select 1st Only" else "Select All")
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(document.pageCount) { idx ->
                        val isSelected = idx in selectedPages
                        var thumb by remember(document.sourceFilePath, idx) {
                            mutableStateOf<Bitmap?>(null)
                        }
                        LaunchedEffect(document.sourceFilePath, idx) {
                            thumb = runCatching { loadThumbnail(document.sourceFilePath, idx) }.getOrNull()
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .aspectRatio(0.75f)
                                .clickable {
                                    selectedPages = if (isSelected && selectedPages.size > 1) {
                                        selectedPages - idx
                                    } else {
                                        selectedPages + idx
                                    }
                                }
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                val bmp = thumb
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Page ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                }
                                Surface(
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xAA131A22),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = "P.${idx + 1}",
                                        style = MonoMeasurementStyle,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = placeOnSameSheet, onCheckedChange = { placeOnSameSheet = it })
                    Text(
                        text = "Merge selected onto 1 sheet (2-on-1)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = autoTrim, onCheckedChange = { autoTrim = it })
                    Text(
                        text = "Auto-trim blank margins",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedPages.sorted(), placeOnSameSheet, autoTrim) },
                modifier = Modifier.testTag("confirm_pdf_pages_button")
            ) {
                Text("Insert ${selectedPages.size} Page${if (selectedPages.size == 1) "" else "s"}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PageSetupDialog(
    currentSpec: PageSpec,
    unit: MeasurementUnit,
    onDismiss: () -> Unit,
    onSave: (PageSpec) -> Unit
) {
    var preset by remember { mutableStateOf(currentSpec.preset) }
    var orientation by remember { mutableStateOf(currentSpec.orientation) }
    var marginPt by remember { mutableFloatStateOf(currentSpec.marginPt) }
    var customWText by remember {
        mutableStateOf(
            String.format(java.util.Locale.US, "%.2f", currentSpec.customWidthPt / unit.pointsPerUnit)
        )
    }
    var customHText by remember {
        mutableStateOf(
            String.format(java.util.Locale.US, "%.2f", currentSpec.customHeightPt / unit.pointsPerUnit)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Output Sheet Size & Margins", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Paper Format", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaperPreset.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { p ->
                                FilterChip(
                                    selected = preset == p,
                                    onClick = { preset = p },
                                    label = { Text(p.shortLabel) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (preset == PaperPreset.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customWText,
                            onValueChange = { customWText = it },
                            label = { Text("Width (${unit.suffix})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customHText,
                            onValueChange = { customHText = it },
                            label = { Text("Height (${unit.suffix})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Orientation", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = orientation == PageOrientation.PORTRAIT,
                        onClick = { orientation = PageOrientation.PORTRAIT },
                        label = { Text("Portrait") }
                    )
                    FilterChip(
                        selected = orientation == PageOrientation.LANDSCAPE,
                        onClick = { orientation = PageOrientation.LANDSCAPE },
                        label = { Text("Landscape") }
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Safe Print Margin", style = MaterialTheme.typography.labelLarge)
                        Text(formatPoints(marginPt, unit), style = MonoMeasurementStyle)
                    }
                    Slider(
                        value = marginPt,
                        onValueChange = { marginPt = it },
                        valueRange = 0f..72f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cw = (customWText.toFloatOrNull() ?: 8.5f).coerceIn(1f, 36f) * unit.pointsPerUnit
                    val ch = (customHText.toFloatOrNull() ?: 11f).coerceIn(1f, 48f) * unit.pointsPerUnit
                    onSave(
                        PageSpec(
                            preset = preset,
                            orientation = orientation,
                            customWidthPt = cw,
                            customHeightPt = ch,
                            marginPt = marginPt
                        )
                    )
                },
                modifier = Modifier.testTag("apply_page_setup_button")
            ) {
                Text("Apply Sheet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun TextOverlayEditorDialog(
    item: TextItem,
    onDismiss: () -> Unit,
    onSave: (TextItem) -> Unit
) {
    var text by remember(item) { mutableStateOf(item.text) }
    var fontSize by remember(item) { mutableFloatStateOf(item.fontSizePt) }
    var isBold by remember(item) { mutableStateOf(item.isBold) }
    var opaqueWhiteBg by remember(item) { mutableStateOf(((item.backgroundColorArgb ushr 24) and 0xFF) > 0) }
    var textColor by remember(item) { mutableLongStateOf(item.textColorArgb) }

    val colorChoices = listOf(
        0xFF131A22L, // Ink Black
        0xFF1D4ED8L, // Cobalt
        0xFFDC2626L, // Red Stamp
        0xFF15803DL  // Green
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit PDF Text Overlay", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Text content") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_overlay_input")
                )
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Font Size", style = MaterialTheme.typography.labelLarge)
                        Text("${fontSize.roundToInt()} pt", style = MonoMeasurementStyle)
                    }
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 8f..42f
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Bold text", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isBold, onCheckedChange = { isBold = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("White background (covers old text)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = opaqueWhiteBg, onCheckedChange = { opaqueWhiteBg = it })
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ink:", style = MaterialTheme.typography.labelMedium)
                    colorChoices.forEach { argb ->
                        val selected = textColor == argb
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { textColor = argb }
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(argb),
                                border = BorderStroke(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.size(32.dp)
                            ) {}
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        item.copy(
                            text = text.ifBlank { "Text" },
                            label = text.take(22).ifBlank { "Text Note" },
                            fontSizePt = fontSize,
                            isBold = isBold,
                            textColorArgb = textColor,
                            backgroundColorArgb = if (opaqueWhiteBg) 0xFFFFFFFFL else 0x00FFFFFFL
                        )
                    )
                },
                modifier = Modifier.testTag("save_text_overlay_button")
            ) {
                Text("Save Text")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ExportPdfDialog(
    initialFileName: String,
    pageCount: Int,
    sheetSummary: String,
    onDismiss: () -> Unit,
    onExport: (String) -> Unit
) {
    var fileName by remember(initialFileName) { mutableStateOf(initialFileName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Print-Ready PDF", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Exports $pageCount sheet${if (pageCount == 1) "" else "s"} ($sheetSummary) at high print DPI with exact PostScript point scaling.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("PDF file name") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_filename_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onExport(fileName) },
                modifier = Modifier.testTag("confirm_export_pdf_button")
            ) {
                Text("Generate PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ExportCompleteDialog(
    record: ExportedPdfRecord,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onSaveToDevice: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = { Text("PDF Ready!", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = record.fileName,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${record.pageCount} page${if (record.pageCount == 1) "" else "s"} • ${(record.fileSizeBytes / 1024).coerceAtLeast(1)} KB",
                    style = MonoMeasurementStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSaveToDevice,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_exported_pdf_button")
                    ) {
                        Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save File")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_exported_pdf_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
