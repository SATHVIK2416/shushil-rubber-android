package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ComponentEntity
import com.example.data.PlasticComboItem
import com.example.data.PlasticMaterialEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.MonoBadge
import com.example.ui.components.TechnicalDrawingThumbnail
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusDanger
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComponentsScreen(
    components: List<ComponentEntity>,
    savedPlastics: List<PlasticMaterialEntity>,
    onAddOrEditComponent: (
        id: String,
        name: String,
        drgNumber: String,
        revision: String,
        sizeSpec: String,
        toleranceSpec: String,
        unitWeightGrams: Double,
        comboItems: List<PlasticComboItem>,
        drawingUri: String?,
        drawingNotes: String,
        targetDailyQty: Int
    ) -> Unit,
    onDeleteComponent: (ComponentEntity) -> Unit,
    onQuickSavePlastic: (String, (PlasticMaterialEntity) -> Unit) -> Unit,
    onRequestPickDrawing: ((String?) -> Unit) -> Unit,
    onInspectDrawing: (ComponentEntity) -> Unit,
    onImportExcel: () -> Unit,
    onExportTemplate: () -> Unit,
    openEditorTrigger: Int
) {
    var searchQuery by remember { mutableStateOf("") }
    var groupByName by remember { mutableStateOf(false) }
    var multiPlasticOnly by remember { mutableStateOf(false) }
    var editingComponent by remember { mutableStateOf<ComponentEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingComponent by remember { mutableStateOf<ComponentEntity?>(null) }

    // Allow Overview quick action to open the Add Component editor
    var lastHandledTrigger by remember { mutableStateOf(openEditorTrigger) }
    if (openEditorTrigger != lastHandledTrigger) {
        lastHandledTrigger = openEditorTrigger
        editingComponent = null
        showEditor = true
    }

    val filtered = remember(components, searchQuery, multiPlasticOnly) {
        components.filter { c ->
            val matchesQuery = searchQuery.isBlank() ||
                c.name.contains(searchQuery, ignoreCase = true) ||
                c.drgNumber.contains(searchQuery, ignoreCase = true) ||
                c.sizeSpec.contains(searchQuery, ignoreCase = true) ||
                c.plasticComboSummary.contains(searchQuery, ignoreCase = true)
            val matchesCombo = !multiPlasticOnly || c.plasticComboItems.size >= 2
            matchesQuery && matchesCombo
        }
    }

    val groupedByName = remember(filtered) {
        filtered.groupBy { it.name.trim() }
            .toList()
            .sortedBy { it.first.lowercase(Locale.US) }
    }

    val existingComponentNames = remember(components) {
        components.map { it.name.trim() }.distinct().sorted()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header search & Excel toolbar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, DRG no., size, or plastic...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search components") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("components_search_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = groupByName,
                    onClick = { groupByName = !groupByName },
                    label = { Text("Group by Name") }
                )
                FilterChip(
                    selected = multiPlasticOnly,
                    onClick = { multiPlasticOnly = !multiPlasticOnly },
                    label = { Text("2+ Plastics") }
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onImportExcel,
                    modifier = Modifier.testTag("components_import_excel_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = "Import Excel or CSV",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onExportTemplate,
                    modifier = Modifier.testTag("components_export_template_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Save Excel template or catalog",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyModuleState(
                    icon = Icons.Default.Architecture,
                    title = if (components.isEmpty()) "No Components Added Yet" else "No Matching DRG Parts",
                    description = if (components.isEmpty()) {
                        "Add a component with its unique DRG number, size, drawing, and single or multi-plastic combo — or import your Excel spreadsheet."
                    } else {
                        "Try clearing your search or filter chips."
                    },
                    primaryActionLabel = "Add Component",
                    onPrimaryAction = {
                        editingComponent = null
                        showEditor = true
                    },
                    secondaryActionLabel = "Import Excel",
                    onSecondaryAction = onImportExcel
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (groupByName) {
                    items(groupedByName, key = { it.first }) { (familyName, variants) ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = familyName,
                                        style = MaterialTheme.typography.titleLarge,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MonoBadge(text = "${variants.size} DRG SIZES")
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                variants.forEachIndexed { idx, variant ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                    ComponentVariantRow(
                                        component = variant,
                                        onInspect = { onInspectDrawing(variant) },
                                        onEdit = {
                                            editingComponent = variant
                                            showEditor = true
                                        },
                                        onDelete = { deletingComponent = variant }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { component ->
                        ComponentCatalogCard(
                            component = component,
                            onInspectDrawing = { onInspectDrawing(component) },
                            onEdit = {
                                editingComponent = component
                                showEditor = true
                            },
                            onDelete = { deletingComponent = component }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        ComponentEditorDialog(
            initial = editingComponent,
            existingComponentNames = existingComponentNames,
            savedPlastics = savedPlastics,
            onQuickSavePlastic = onQuickSavePlastic,
            onRequestPickDrawing = onRequestPickDrawing,
            onSave = { id, name, drg, rev, size, tol, wt, combo, uri, notes, target ->
                onAddOrEditComponent(id, name, drg, rev, size, tol, wt, combo, uri, notes, target)
                showEditor = false
                editingComponent = null
            },
            onDismiss = {
                showEditor = false
                editingComponent = null
            }
        )
    }

    deletingComponent?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Component?",
            message = "Remove \"${target.name}\" (${target.drgNumber} • ${target.sizeSpec}) from your catalog? Historical production logs remain intact.",
            onConfirm = {
                onDeleteComponent(target)
                deletingComponent = null
            },
            onDismiss = { deletingComponent = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComponentCatalogCard(
    component: ComponentEntity,
    onInspectDrawing: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val combo = component.plasticComboItems
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("component_card_${component.drgNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TechnicalDrawingThumbnail(
                component = component,
                onClick = onInspectDrawing,
                modifier = Modifier
                    .width(96.dp)
                    .height(110.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MonoBadge(text = component.drgNumber)
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit ${component.drgNumber}",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete ${component.drgNumber}",
                                modifier = Modifier.size(18.dp),
                                tint = StatusDanger
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = component.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Size: ${component.sizeSpec}  •  ${component.toleranceSpec}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (combo.size >= 2) {
                        MonoBadge(
                            text = "${combo.size}-PLASTIC COMBO",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    combo.forEach { item ->
                        val matKg = component.kgPerPieceFor(item)
                        val label = when {
                            combo.size > 1 && matKg > 0.0 ->
                                "${item.plasticName} (${String.format(Locale.US, "%.4f", matKg)} kg)"
                            combo.size > 1 ->
                                "${item.ratioPercent.toInt()}% ${item.plasticName}"
                            else -> item.plasticName
                        }
                        MonoBadge(
                            text = label,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (component.unitWeightGrams > 0.0) {
                        MonoBadge(
                            text = "${String.format(Locale.US, "%.4f", component.weightKgPerPiece)} kg/pc",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComponentVariantRow(
    component: ComponentEntity,
    onInspect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        TechnicalDrawingThumbnail(
            component = component,
            onClick = onInspect,
            modifier = Modifier.size(64.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MonoBadge(text = component.drgNumber)
                Text(
                    text = component.revision,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = component.sizeSpec,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = component.plasticComboSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = StatusDanger, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComponentEditorDialog(
    initial: ComponentEntity?,
    existingComponentNames: List<String>,
    savedPlastics: List<PlasticMaterialEntity>,
    onQuickSavePlastic: (String, (PlasticMaterialEntity) -> Unit) -> Unit,
    onRequestPickDrawing: ((String?) -> Unit) -> Unit,
    onSave: (
        id: String,
        name: String,
        drgNumber: String,
        revision: String,
        sizeSpec: String,
        toleranceSpec: String,
        unitWeightGrams: Double,
        comboItems: List<PlasticComboItem>,
        drawingUri: String?,
        drawingNotes: String,
        targetDailyQty: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var drgNumber by remember { mutableStateOf(initial?.drgNumber ?: "") }
    var revision by remember { mutableStateOf(initial?.revision ?: "Rev 01") }
    var sizeSpec by remember { mutableStateOf(initial?.sizeSpec ?: "") }
    var toleranceSpec by remember { mutableStateOf(initial?.toleranceSpec ?: "±0.10 mm") }
    var weightKgText by remember {
        mutableStateOf(
            if (initial != null && initial.unitWeightGrams > 0) {
                String.format(Locale.US, "%.6f", initial.weightKgPerPiece).trimEnd('0').trimEnd('.')
            } else ""
        )
    }
    var targetText by remember {
        mutableStateOf(
            if (initial != null && initial.targetDailyQty > 0) initial.targetDailyQty.toString() else ""
        )
    }
    var drawingUri by remember { mutableStateOf(initial?.drawingUri) }
    var drawingNotes by remember { mutableStateOf(initial?.drawingNotes ?: "") }

    val selectedCombo = remember {
        mutableStateListOf<PlasticComboItem>().apply {
            if (initial != null) addAll(initial.plasticComboItems)
        }
    }

    var showNewPlasticInline by remember { mutableStateOf(false) }
    var inlinePlasticName by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun rebalanceRatios() {
        val count = selectedCombo.size
        if (count == 0) return
        val equal = 100.0 / count
        for (i in 0 until count) {
            selectedCombo[i] = selectedCombo[i].copy(ratioPercent = equal)
        }
    }

    fun togglePlastic(plastic: PlasticMaterialEntity) {
        val existingIdx = selectedCombo.indexOfFirst {
            it.plasticId == plastic.id || it.plasticName.equals(plastic.name, ignoreCase = true)
        }
        if (existingIdx >= 0) {
            selectedCombo.removeAt(existingIdx)
        } else {
            selectedCombo.add(PlasticComboItem(plastic.id, plastic.name, 100.0))
        }
        rebalanceRatios()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (initial == null) "Add Component & Drawing" else "Edit Component",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Component Name *") },
                    placeholder = { Text("e.g. Hydraulic O-Ring Seal") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("component_name_input")
                )

                // Quick reuse existing name for a new DRG/Size variant
                if (existingComponentNames.isNotEmpty() && initial == null) {
                    Text(
                        text = "Same name, different DRG/size? Tap to reuse:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        existingComponentNames.take(6).forEach { existingName ->
                            FilterChip(
                                selected = name.equals(existingName, ignoreCase = true),
                                onClick = { name = existingName },
                                label = { Text(existingName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = drgNumber,
                        onValueChange = { drgNumber = it; validationError = null },
                        label = { Text("DRG Number *") },
                        placeholder = { Text("DRG-SR-104-A") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("component_drg_input")
                    )
                    OutlinedTextField(
                        value = revision,
                        onValueChange = { revision = it },
                        label = { Text("Rev") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sizeSpec,
                        onValueChange = { sizeSpec = it; validationError = null },
                        label = { Text("Size / Dimensions *") },
                        placeholder = { Text("OD 42 × ID 32 × 5 mm") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("component_size_input")
                    )
                    OutlinedTextField(
                        value = toleranceSpec,
                        onValueChange = { toleranceSpec = it },
                        label = { Text("Tolerance") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = weightKgText,
                        onValueChange = { weightKgText = it },
                        label = { Text("Weight (kg/pc)") },
                        placeholder = { Text("0.047000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("Daily Target (pcs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Multi-Plastic Combo Selector
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Plastic Material / Combo",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            TextButton(
                                onClick = { showNewPlasticInline = !showNewPlasticInline },
                                modifier = Modifier.testTag("inline_add_plastic_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Plastic")
                            }
                        }

                        if (showNewPlasticInline) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = inlinePlasticName,
                                    onValueChange = { inlinePlasticName = it },
                                    placeholder = { Text("e.g. EPDM 70 or Nylon 66") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("inline_plastic_name_input")
                                )
                                Button(
                                    onClick = {
                                        val trimmed = inlinePlasticName.trim()
                                        if (trimmed.isNotEmpty()) {
                                            onQuickSavePlastic(trimmed) { saved ->
                                                if (selectedCombo.none { it.plasticName.equals(saved.name, ignoreCase = true) }) {
                                                    selectedCombo.add(PlasticComboItem(saved.id, saved.name, 100.0))
                                                    rebalanceRatios()
                                                }
                                            }
                                            inlinePlasticName = ""
                                            showNewPlasticInline = false
                                        }
                                    }
                                ) {
                                    Text("Save")
                                }
                            }
                        }

                        if (savedPlastics.isEmpty()) {
                            Text(
                                text = "Tap \"+ New Plastic\" above to add your first plastic type. Once added, it stays saved for all components.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Select 1 plastic or tap multiple to create a 2+ plastic combo:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                savedPlastics.forEach { plastic ->
                                    val isSelected = selectedCombo.any {
                                        it.plasticId == plastic.id || it.plasticName.equals(plastic.name, ignoreCase = true)
                                    }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { togglePlastic(plastic) },
                                        label = { Text(plastic.name) }
                                    )
                                }
                            }
                        }

                        if (selectedCombo.size >= 2) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Text(
                                text = "Combo Mix Ratios (%)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            selectedCombo.forEachIndexed { idx, item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = item.plasticName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = if (item.ratioPercent % 1.0 == 0.0) {
                                            item.ratioPercent.toInt().toString()
                                        } else {
                                            String.format(Locale.US, "%.1f", item.ratioPercent)
                                        },
                                        onValueChange = { raw ->
                                            val parsed = raw.toDoubleOrNull()
                                            if (parsed != null) {
                                                selectedCombo[idx] = item.copy(ratioPercent = parsed.coerceIn(0.0, 100.0))
                                            }
                                        },
                                        suffix = { Text("%") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.width(104.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Drawing Upload & Notes
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            onRequestPickDrawing { copiedPath ->
                                if (copiedPath != null) drawingUri = copiedPath
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_drawing_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (drawingUri != null) "Drawing selected · replace" else "Attach image · max 900 KB")
                    }
                    if (drawingUri != null) {
                        TextButton(onClick = { drawingUri = null }) {
                            Text("Remove", color = StatusDanger)
                        }
                    }
                }

                OutlinedTextField(
                    value = drawingNotes,
                    onValueChange = { drawingNotes = it },
                    label = { Text("Production Notes (Per Drawing)") },
                    placeholder = { Text("Molding temp, cure time, inspection callouts...") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusDanger
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (name.isBlank() || drgNumber.isBlank() || sizeSpec.isBlank()) {
                                validationError = "Component Name, DRG Number, and Size are required."
                                return@Button
                            }
                            onSave(
                                initial?.id ?: "",
                                name.trim(),
                                drgNumber.trim(),
                                revision.trim().ifBlank { "Rev 01" },
                                sizeSpec.trim(),
                                toleranceSpec.trim().ifBlank { "±0.10 mm" },
                                (weightKgText.toDoubleOrNull() ?: 0.0) * 1000.0,
                                selectedCombo.toList(),
                                drawingUri,
                                drawingNotes.trim(),
                                targetText.toIntOrNull() ?: 0
                            )
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("save_component_button")
                    ) {
                        Text(if (initial == null) "Save Component" else "Update Component")
                    }
                }
            }
        }
    }
}
