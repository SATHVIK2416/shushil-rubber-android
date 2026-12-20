package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.StockMath
import com.example.data.ProductionEntryEntity
import com.example.data.ShiftOptions
import com.example.data.ShushilRepository
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.MonoBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusHealthy
import com.example.ui.theme.StatusHealthyBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ProductionScreen(
    entries: List<ProductionEntryEntity>,
    components: List<ComponentEntity>,
    onRecordProduction: (
        component: ComponentEntity,
        dateIso: String,
        shift: String,
        machineId: String,
        operatorName: String,
        quantityProduced: Int,
        quantityRejected: Int,
        plasticUsedKg: Double,
        deductFromStock: Boolean,
        notes: String
    ) -> Unit,
    onDeleteEntry: (ProductionEntryEntity) -> Unit,
    onInspectDrawing: (ComponentEntity) -> Unit,
    onSaveReport: (asExcel: Boolean, entries: List<ProductionEntryEntity>) -> Unit,
    onShareReport: (asExcel: Boolean, entries: List<ProductionEntryEntity>) -> Unit,
    onGoToComponents: () -> Unit,
    openLogTrigger: Int,
    openExportTrigger: Int
) {
    var dateScope by remember { mutableStateOf("All") }
    var shiftFilter by remember { mutableStateOf("All") }
    var showLogDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var deletingEntry by remember { mutableStateOf<ProductionEntryEntity?>(null) }

    var lastLogTrigger by remember { mutableStateOf(openLogTrigger) }
    if (openLogTrigger != lastLogTrigger) {
        lastLogTrigger = openLogTrigger
        showLogDialog = true
    }

    var lastExportTrigger by remember { mutableStateOf(openExportTrigger) }
    if (openExportTrigger != lastExportTrigger) {
        lastExportTrigger = openExportTrigger
        showExportDialog = true
    }

    val todayIso = remember { ShushilRepository.todayIso() }
    val sevenDaysAgoIso = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    val filtered = remember(entries, dateScope, shiftFilter) {
        entries.filter { e ->
            val matchesDate = when (dateScope) {
                "Today" -> e.dateIso == todayIso
                "7 Days" -> e.dateIso >= sevenDaysAgoIso
                else -> true
            }
            val matchesShift = shiftFilter == "All" || e.shift == shiftFilter
            matchesDate && matchesShift
        }
    }

    val totalProduced = remember(filtered) { filtered.sumOf { it.quantityProduced } }
    val totalRejected = remember(filtered) { filtered.sumOf { it.quantityRejected } }
    val totalKg = remember(filtered) { filtered.sumOf { it.plasticUsedKg } }
    val rejRate = remember(totalProduced, totalRejected) {
        if (totalProduced > 0) (totalRejected * 100.0) / totalProduced else 0.0
    }

    val componentLookup = remember(components) {
        components.associateBy { it.drgNumber }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Daily KPI Summary Bar
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 8.dp)
            ) {
                ProdSummaryCell("Output", "$totalProduced pcs")
                ProdSummaryCell("Plastic Used", "${String.format(Locale.US, "%.1f", totalKg)} kg")
                ProdSummaryCell(
                    "Rejection",
                    "${String.format(Locale.US, "%.1f", rejRate)}%",
                    isAlert = rejRate > 5.0
                )
            }
        }

        // Filter & Export Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .horizontalScroll(rememberScrollState())
        ) {
            listOf("All", "Today", "7 Days").forEach { scope ->
                FilterChip(
                    selected = dateScope == scope,
                    onClick = { dateScope = scope },
                    label = { Text(scope) }
                )
            }
            ShiftOptions.all.forEach { shift ->
                FilterChip(
                    selected = shiftFilter == shift,
                    onClick = { shiftFilter = if (shiftFilter == shift) "All" else shift },
                    label = { Text(shift) }
                )
            }
            OutlinedButton(
                onClick = { showExportDialog = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("production_export_button")
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = "Export production report", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Export")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyModuleState(
                    icon = Icons.Default.PrecisionManufacturing,
                    title = if (entries.isEmpty()) "No Production Logged" else "No Runs in This Filter",
                    description = if (components.isEmpty()) {
                        "First add components (or import your Excel parts list), then record daily production runs here."
                    } else {
                        "Log daily runs against component DRGs to track molded units, rejections, and automatic plastic deductions."
                    },
                    primaryActionLabel = if (components.isEmpty()) "Go to Components" else "Log Production Run",
                    onPrimaryAction = {
                        if (components.isEmpty()) onGoToComponents() else showLogDialog = true
                    }
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { entry ->
                    val linkedComponent = componentLookup[entry.drgNumber]
                    ProductionRunCard(
                        entry = entry,
                        onInspectDrawing = linkedComponent?.let { comp -> { onInspectDrawing(comp) } },
                        onDelete = { deletingEntry = entry }
                    )
                }
            }
        }
    }

    if (showLogDialog) {
        if (components.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showLogDialog = false },
                title = { Text("Add a Component First") },
                text = { Text("Production runs are logged against a component's DRG number and drawing. Add a component or import your Excel list first.") },
                confirmButton = {
                    Button(
                        onClick = {
                            showLogDialog = false
                            onGoToComponents()
                        }
                    ) { Text("Open Parts Catalog") }
                },
                dismissButton = {
                    TextButton(onClick = { showLogDialog = false }) { Text("Cancel") }
                }
            )
        } else {
            LogProductionDialog(
                components = components,
                onInspectDrawing = onInspectDrawing,
                onSave = { comp, date, shift, machine, op, qty, rej, kg, deduct, notes ->
                    onRecordProduction(comp, date, shift, machine, op, qty, rej, kg, deduct, notes)
                    showLogDialog = false
                },
                onDismiss = { showLogDialog = false }
            )
        }
    }

    if (showExportDialog) {
        ExportProductionDialog(
            entryCount = filtered.size,
            scopeLabel = "$dateScope / $shiftFilter shift",
            onSaveXlsx = {
                showExportDialog = false
                onSaveReport(true, filtered)
            },
            onSaveCsv = {
                showExportDialog = false
                onSaveReport(false, filtered)
            },
            onShareXlsx = {
                showExportDialog = false
                onShareReport(true, filtered)
            },
            onShareCsv = {
                showExportDialog = false
                onShareReport(false, filtered)
            },
            onDismiss = { showExportDialog = false }
        )
    }

    deletingEntry?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Production Run?",
            message = "Delete ${target.quantityProduced} pcs logged for ${target.componentName} (${target.drgNumber}) on ${target.dateIso}?" +
                if (target.deductedFromStock) " This will leave inventory unchanged." else "",
            onConfirm = {
                onDeleteEntry(target)
                deletingEntry = null
            },
            onDismiss = { deletingEntry = null }
        )
    }
}

@Composable
private fun ProdSummaryCell(label: String, value: String, isAlert: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = JetBrainsMonoFontFamily,
            color = if (isAlert) StatusDanger else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProductionRunCard(
    entry: ProductionEntryEntity,
    onInspectDrawing: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val good = (entry.quantityProduced - entry.quantityRejected).coerceAtLeast(0)
    val rejPct = if (entry.quantityProduced > 0) {
        (entry.quantityRejected * 100.0) / entry.quantityProduced
    } else 0.0

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("production_card_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonoBadge(text = entry.drgNumber)
                    Text(
                        text = "${entry.dateIso} • ${entry.shift}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (onInspectDrawing != null) {
                        IconButton(onClick = onInspectDrawing, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "Inspect drawing",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete log",
                            tint = StatusDanger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.componentName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Size: ${entry.sizeSpec}  •  ${entry.plasticComboSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "$good good / ${entry.quantityProduced} total",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = buildString {
                            append("Rej: ${entry.quantityRejected} (${String.format(Locale.US, "%.1f", rejPct)}%)")
                            if (entry.machineId.isNotBlank()) append("  •  ${entry.machineId}")
                            if (entry.operatorName.isNotBlank()) append("  •  ${entry.operatorName}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${String.format(Locale.US, "%.2f", entry.plasticUsedKg)} kg",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    StatusPill(
                        label = if (entry.deductedFromStock) "STOCK DEDUCTED" else "LOG ONLY",
                        containerColor = if (entry.deductedFromStock) StatusHealthyBg else StatusWarningBg,
                        contentColor = if (entry.deductedFromStock) StatusHealthy else StatusWarning
                    )
                }
            }

            if (entry.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Notes: ${entry.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LogProductionDialog(
    components: List<ComponentEntity>,
    onInspectDrawing: (ComponentEntity) -> Unit,
    onSave: (
        component: ComponentEntity,
        dateIso: String,
        shift: String,
        machineId: String,
        operatorName: String,
        quantityProduced: Int,
        quantityRejected: Int,
        plasticUsedKg: Double,
        deductFromStock: Boolean,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedComponent by remember { mutableStateOf(components.first()) }
    var dateIso by remember { mutableStateOf(ShushilRepository.todayIso()) }
    var shift by remember { mutableStateOf(ShiftOptions.all.first()) }
    var machineId by remember { mutableStateOf("PRESS-01") }
    var operatorName by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var rejText by remember { mutableStateOf("0") }
    var kgText by remember { mutableStateOf("") }
    var manualKgOverride by remember { mutableStateOf(false) }
    var deductStock by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun recomputeAutoKg(comp: ComponentEntity, qtyVal: String) {
        if (manualKgOverride) return
        kgText = StockMath.usageText(comp.unitWeightGrams, qtyVal.toIntOrNull() ?: 0)
    }

    val materials = selectedComponent.plasticComboItems
    val usage = kgText.toDoubleOrNull() ?: if (kgText.isBlank()) 0.0 else Double.NaN
    val shares = if (deductStock && usage > 0) {
        runCatching { StockMath.split(usage, materials.map { it.ratioPercent }) }.getOrNull()
    } else null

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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Log Daily Production", style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Text("Select Component (DRG & Size)", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    components.forEach { comp ->
                        FilterChip(
                            selected = selectedComponent.id == comp.id,
                            onClick = {
                                selectedComponent = comp
                                manualKgOverride = false
                                recomputeAutoKg(comp, qtyText)
                            },
                            label = { Text("${comp.drgNumber} • ${comp.name}") }
                        )
                    }
                }

                // Selected component spec + inspect drawing link
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedComponent.name} (${selectedComponent.sizeSpec})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Plastic: ${selectedComponent.plasticComboSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onInspectDrawing(selectedComponent) }) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Drawing")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateIso,
                        onValueChange = { dateIso = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = machineId,
                        onValueChange = { machineId = it },
                        label = { Text("Machine / Press") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShiftOptions.all.forEach { s ->
                        FilterChip(
                            selected = shift == s,
                            onClick = { shift = s },
                            label = { Text(s) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = {
                            qtyText = it
                            error = null
                            recomputeAutoKg(selectedComponent, it)
                        },
                        label = { Text("Produced Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("production_qty_input")
                    )
                    OutlinedTextField(
                        value = rejText,
                        onValueChange = { rejText = it },
                        label = { Text("Rejected Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kgText,
                        onValueChange = {
                            kgText = it
                            manualKgOverride = it.isNotBlank()
                            error = null
                        },
                        label = { Text("Plastic Used (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = operatorName,
                        onValueChange = { operatorName = it },
                        label = { Text("Operator") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-deduct from Plastic Stock", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Splits proportionally across 2+ plastic combos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = deductStock, onCheckedChange = { deductStock = it; error = null })
                }

                if (shares != null) {
                    Text("Stock to deduct", style = MaterialTheme.typography.labelLarge)
                    materials.zip(shares).forEach { (item, share) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(item.plasticName, modifier = Modifier.weight(1f))
                            Text(String.format(Locale.US, "%.6f", share).trimEnd('0').trimEnd('.') + " kg")
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Shift / QA Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Text(error!!, color = StatusDanger, style = MaterialTheme.typography.bodySmall)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val qty = qtyText.toIntOrNull() ?: 0
                            val rejected = rejText.ifBlank { "0" }.toIntOrNull()
                            if (qty !in 1..10_000_000 || rejected == null || rejected !in 0..qty) {
                                error = "Enter 1–10,000,000 produced units. Rejects must be between zero and output."
                                return@Button
                            }
                            if (usage !in 0.0..StockMath.LIMIT || (deductStock && usage == 0.0)) {
                                error = "Enter a valid weight in kg. Stock deductions require a positive weight."
                                return@Button
                            }
                            if (deductStock && shares == null) {
                                error = "Set the material mix in Parts or turn off auto-deduction."
                                return@Button
                            }
                            onSave(
                                selectedComponent,
                                dateIso.trim().ifBlank { ShushilRepository.todayIso() },
                                shift,
                                machineId.trim(),
                                operatorName.trim(),
                                qty,
                                rejected,
                                usage,
                                deductStock,
                                notes.trim()
                            )
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("save_production_button")
                    ) {
                        Text("Save Run")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportProductionDialog(
    entryCount: Int,
    scopeLabel: String,
    onSaveXlsx: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareXlsx: () -> Unit,
    onShareCsv: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Production Report") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Export $entryCount production record(s) ($scopeLabel) with DRG numbers, sizes, plastic combos, rejection rates, and totals.",
                    style = MaterialTheme.typography.bodyMedium
                )
                ExportOptionRow(
                    icon = Icons.Default.TableView,
                    title = "Save Excel Workbook (.xlsx)",
                    subtitle = "Formatted spreadsheet with totals row",
                    onClick = onSaveXlsx
                )
                ExportOptionRow(
                    icon = Icons.Default.FileDownload,
                    title = "Save CSV Report (.csv)",
                    subtitle = "Universal UTF-8 spreadsheet file",
                    onClick = onSaveCsv
                )
                ExportOptionRow(
                    icon = Icons.Default.Share,
                    title = "Share Excel (.xlsx)",
                    subtitle = "Send directly via WhatsApp, Email, or Drive",
                    onClick = onShareXlsx
                )
                ExportOptionRow(
                    icon = Icons.Default.Share,
                    title = "Share CSV (.csv)",
                    subtitle = "Quick share as CSV attachment",
                    onClick = onShareCsv
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun ExportOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
