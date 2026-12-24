package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Square
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ComposerSheet
import com.example.model.CropRectNormalized
import com.example.model.EditorInspectorTab
import com.example.model.ImageItem
import com.example.model.MeasurementUnit
import com.example.model.MergeLayoutPreset
import com.example.model.PdfPageItem
import com.example.model.SheetItem
import com.example.model.TextItem
import com.example.model.WhiteoutItem
import com.example.model.formatPoints
import com.example.ui.theme.MonoMeasurementStyle
import com.example.viewmodel.AlignmentAction
import kotlin.math.roundToInt

@Composable
fun EditorInspectorPanel(
    sheet: ComposerSheet,
    selectedItem: SheetItem?,
    activeTab: EditorInspectorTab,
    unit: MeasurementUnit,
    onSelectTab: (EditorInspectorTab) -> Unit,
    onScalePercentChange: (Float) -> Unit,
    onBeginTransform: () -> Unit,
    onStepWidth: (Float) -> Unit,
    onStepHeight: (Float) -> Unit,
    onToggleAspectLock: () -> Unit,
    onRotate90: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onAlign: (AlignmentAction) -> Unit,
    onDuplicate: () -> Unit,
    onDeleteItem: (String) -> Unit,
    onEditText: () -> Unit,
    onCropChange: (CropRectNormalized) -> Unit,
    onAutoTrimSelected: () -> Unit,
    onResetCrop: () -> Unit,
    onApplyPreset: (MergeLayoutPreset, Boolean) -> Unit,
    onSelectItem: (String) -> Unit,
    onMoveLayerOrder: (String, Boolean) -> Unit,
    onToggleLock: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TabRow(
                selectedTabIndex = EditorInspectorTab.entries.indexOf(activeTab),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                EditorInspectorTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("inspector_tab_${tab.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    EditorInspectorTab.SIZE -> SizeInspectorContent(
                        sheet = sheet,
                        selectedItem = selectedItem,
                        unit = unit,
                        onBeginTransform = onBeginTransform,
                        onScalePercentChange = onScalePercentChange,
                        onStepWidth = onStepWidth,
                        onStepHeight = onStepHeight,
                        onToggleAspectLock = onToggleAspectLock,
                        onRotate90 = onRotate90,
                        onOpacityChange = onOpacityChange,
                        onAlign = onAlign,
                        onDuplicate = onDuplicate,
                        onDeleteItem = onDeleteItem,
                        onEditText = onEditText
                    )

                    EditorInspectorTab.CROP -> CropInspectorContent(
                        selectedItem = selectedItem,
                        onBeginTransform = onBeginTransform,
                        onCropChange = onCropChange,
                        onAutoTrimSelected = onAutoTrimSelected,
                        onResetCrop = onResetCrop
                    )

                    EditorInspectorTab.LAYOUT -> LayoutPresetsContent(
                        itemCount = sheet.items.count { it is PdfPageItem || it is ImageItem },
                        onApplyPreset = onApplyPreset
                    )

                    EditorInspectorTab.LAYERS -> LayersInspectorContent(
                        items = sheet.items,
                        selectedItemId = selectedItem?.id,
                        unit = unit,
                        onSelectItem = onSelectItem,
                        onMoveLayerOrder = onMoveLayerOrder,
                        onToggleLock = onToggleLock,
                        onDeleteItem = onDeleteItem
                    )
                }
            }
        }
    }
}

@Composable
private fun SizeInspectorContent(
    sheet: ComposerSheet,
    selectedItem: SheetItem?,
    unit: MeasurementUnit,
    onBeginTransform: () -> Unit,
    onScalePercentChange: (Float) -> Unit,
    onStepWidth: (Float) -> Unit,
    onStepHeight: (Float) -> Unit,
    onToggleAspectLock: () -> Unit,
    onRotate90: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onAlign: (AlignmentAction) -> Unit,
    onDuplicate: () -> Unit,
    onDeleteItem: (String) -> Unit,
    onEditText: () -> Unit
) {
    if (selectedItem == null) {
        Text(
            text = "Tap any PDF form, image, or annotation on the sheet to resize it to exact ${unit.suffix} dimensions or snap it into half-page slots.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val printableW = (sheet.pageSpec.widthPt - sheet.pageSpec.marginPt * 2f).coerceAtLeast(72f)
    val currentPct = ((selectedItem.widthPt / printableW) * 100f).coerceIn(10f, 130f)
    val stepPt = if (unit == MeasurementUnit.INCHES) 7.2f else 5.669f // 0.1" or 2mm

    // Selected Item Title + Quick Action Icons
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = selectedItem.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatPoints(selectedItem.widthPt, unit)} × ${formatPoints(selectedItem.heightPt, unit)} (${currentPct.roundToInt()}% W)",
                style = MonoMeasurementStyle,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (selectedItem is TextItem) {
            IconButton(
                onClick = onEditText,
                modifier = Modifier.testTag("edit_text_button")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit text content", modifier = Modifier.size(20.dp))
            }
        }
        IconButton(onClick = onToggleAspectLock) {
            Icon(
                imageVector = if (selectedItem.aspectLocked) Icons.Filled.Link else Icons.Filled.LinkOff,
                contentDescription = if (selectedItem.aspectLocked) "Aspect ratio locked" else "Aspect ratio unlocked",
                tint = if (selectedItem.aspectLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onRotate90) {
            Icon(Icons.Filled.RotateRight, contentDescription = "Rotate 90 degrees", modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onDuplicate) {
            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.cd_duplicate_item), modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = { onDeleteItem(selectedItem.id) }) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = stringResource(R.string.cd_delete_item),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    // Scale % Slider (directly fixes too big / too small!)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Scale (% of Printable Width)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${currentPct.roundToInt()}%",
                style = MonoMeasurementStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = currentPct,
            onValueChange = { onScalePercentChange(it) },
            onValueChangeFinished = { onBeginTransform() },
            valueRange = 15f..120f,
            enabled = !selectedItem.locked,
            modifier = Modifier.testTag("scale_percent_slider")
        )
    }

    // Exact Width & Height Steppers
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DimensionStepperCard(
            label = "WIDTH",
            valueText = formatPoints(selectedItem.widthPt, unit),
            enabled = !selectedItem.locked,
            onDecrement = { onStepWidth(-stepPt) },
            onIncrement = { onStepWidth(stepPt) },
            modifier = Modifier.weight(1f)
        )
        DimensionStepperCard(
            label = "HEIGHT",
            valueText = formatPoints(selectedItem.heightPt, unit),
            enabled = !selectedItem.locked,
            onDecrement = { onStepHeight(-stepPt) },
            onIncrement = { onStepHeight(stepPt) },
            modifier = Modifier.weight(1f)
        )
    }

    // Quick Fit & Alignment Chips
    Text(
        text = "Quick Slot Fit & Alignment",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickActionChip("Top Half") { onAlign(AlignmentAction.FIT_HALF_TOP) }
        QuickActionChip("Bottom Half") { onAlign(AlignmentAction.FIT_HALF_BOTTOM) }
        QuickActionChip("Left Half") { onAlign(AlignmentAction.FIT_HALF_LEFT) }
        QuickActionChip("Right Half") { onAlign(AlignmentAction.FIT_HALF_RIGHT) }
        QuickActionChip("Full Width") { onAlign(AlignmentAction.FIT_WIDTH) }
        QuickActionChip("Center H") { onAlign(AlignmentAction.CENTER_H) }
        QuickActionChip("Center V") { onAlign(AlignmentAction.CENTER_V) }
    }

    // Opacity Slider
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Opacity",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = selectedItem.opacity,
            onValueChange = onOpacityChange,
            valueRange = 0.2f..1f,
            enabled = !selectedItem.locked,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${(selectedItem.opacity * 100).roundToInt()}%",
            style = MonoMeasurementStyle
        )
    }
}

@Composable
private fun DimensionStepperCard(
    label: String,
    valueText: String,
    enabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onDecrement, enabled = enabled) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(18.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = valueText,
                    style = MonoMeasurementStyle,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onIncrement, enabled = enabled) {
                Icon(Icons.Filled.Add, contentDescription = "Increase $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun QuickActionChip(label: String, onClick: () -> Unit) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
    )
}

@Composable
private fun CropInspectorContent(
    selectedItem: SheetItem?,
    onBeginTransform: () -> Unit,
    onCropChange: (CropRectNormalized) -> Unit,
    onAutoTrimSelected: () -> Unit,
    onResetCrop: () -> Unit
) {
    val crop = when (selectedItem) {
        is PdfPageItem -> selectedItem.crop
        is ImageItem -> selectedItem.crop
        else -> null
    }

    if (crop == null || selectedItem == null) {
        Text(
            text = "Select a PDF page or image layer to trim empty white borders or isolate a single form.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onAutoTrimSelected,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
            modifier = Modifier
                .weight(1f)
                .testTag("auto_trim_button")
        ) {
            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Auto-Trim Margins")
        }
        OutlinedButton(
            onClick = onResetCrop,
            enabled = crop.isCropped,
            modifier = Modifier.testTag("reset_crop_button")
        ) {
            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Reset")
        }
    }

    Text(
        text = "Fine-tune crop edges (% trimmed from each side):",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    CropEdgeSlider(
        label = "Top",
        value = crop.top,
        onValueChange = { onCropChange(crop.copy(top = it)) },
        onFinished = onBeginTransform
    )
    CropEdgeSlider(
        label = "Bottom",
        value = 1f - crop.bottom,
        onValueChange = { onCropChange(crop.copy(bottom = 1f - it)) },
        onFinished = onBeginTransform
    )
    CropEdgeSlider(
        label = "Left",
        value = crop.left,
        onValueChange = { onCropChange(crop.copy(left = it)) },
        onFinished = onBeginTransform
    )
    CropEdgeSlider(
        label = "Right",
        value = 1f - crop.right,
        onValueChange = { onCropChange(crop.copy(right = 1f - it)) },
        onFinished = onBeginTransform
    )
}

@Composable
private fun CropEdgeSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onFinished: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(52.dp)
        )
        Slider(
            value = value.coerceIn(0f, 0.75f),
            onValueChange = onValueChange,
            onValueChangeFinished = onFinished,
            valueRange = 0f..0.75f,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${(value * 100).roundToInt()}%",
            style = MonoMeasurementStyle,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun LayoutPresetsContent(
    itemCount: Int,
    onApplyPreset: (MergeLayoutPreset, Boolean) -> Unit
) {
    var autoTrimBeforeArrange by remember { mutableStateOf(true) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Auto-trim whitespace before arranging",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Removes blank PDF margins so merged forms stay large and legible.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = autoTrimBeforeArrange,
            onCheckedChange = { autoTrimBeforeArrange = it },
            modifier = Modifier.testTag("auto_trim_before_arrange_switch")
        )
    }

    val presets = listOf(
        Triple(MergeLayoutPreset.STACK_TOP_BOTTOM, Icons.Filled.ViewAgenda, "preset_stack_top_bottom"),
        Triple(MergeLayoutPreset.SIDE_BY_SIDE, Icons.Filled.ViewColumn, "preset_side_by_side"),
        Triple(MergeLayoutPreset.QUAD_GRID, Icons.Filled.GridView, "preset_quad_grid"),
        Triple(MergeLayoutPreset.FULL_FIT, Icons.Filled.CropFree, "preset_full_fit")
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.chunked(2).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowPresets.forEach { (preset, icon, tag) ->
                    Card(
                        onClick = { onApplyPreset(preset, autoTrimBeforeArrange) },
                        enabled = itemCount > 0,
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tag)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LayersInspectorContent(
    items: List<SheetItem>,
    selectedItemId: String?,
    unit: MeasurementUnit,
    onSelectItem: (String) -> Unit,
    onMoveLayerOrder: (String, Boolean) -> Unit,
    onToggleLock: (String) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    if (items.isEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "No layers on this sheet yet. Use '+ PDF', '+ Image', '+ Text', or '+ Whiteout' above.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    // Show top-most layer first
    items.reversed().forEach { item ->
        val isSelected = item.id == selectedItemId
        val icon = when (item) {
            is PdfPageItem -> Icons.Filled.PictureAsPdf
            is ImageItem -> Icons.Filled.Image
            is TextItem -> Icons.Filled.TextFields
            is WhiteoutItem -> Icons.Filled.Square
        }
        Card(
            onClick = { onSelectItem(item.id) },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                }
            ),
            border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatPoints(item.widthPt, unit)} × ${formatPoints(item.heightPt, unit)}",
                        style = MonoMeasurementStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onMoveLayerOrder(item.id, true) }) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Bring forward", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onMoveLayerOrder(item.id, false) }) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Send backward", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onToggleLock(item.id) }) {
                    Icon(
                        imageVector = if (item.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = if (item.locked) "Unlock layer" else "Lock layer",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { onDeleteItem(item.id) }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete layer",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
