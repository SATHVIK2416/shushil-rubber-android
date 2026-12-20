package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlasticCategories
import com.example.data.PlasticMaterialEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.MonoBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusHealthy
import com.example.ui.theme.StatusHealthyBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import java.util.Locale

@Composable
fun InventoryScreen(
    plastics: List<PlasticMaterialEntity>,
    onSavePlastic: (PlasticMaterialEntity) -> Unit,
    onAdjustStock: (PlasticMaterialEntity, Double) -> Unit,
    onDeletePlastic: (PlasticMaterialEntity) -> Unit,
    openEditorTrigger: Int
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var lowStockOnly by remember { mutableStateOf(false) }

    var editingPlastic by remember { mutableStateOf<PlasticMaterialEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingPlastic by remember { mutableStateOf<PlasticMaterialEntity?>(null) }
    var customAdjustPlastic by remember { mutableStateOf<PlasticMaterialEntity?>(null) }

    var lastTrigger by remember { mutableStateOf(openEditorTrigger) }
    if (openEditorTrigger != lastTrigger) {
        lastTrigger = openEditorTrigger
        editingPlastic = null
        showEditor = true
    }

    val totalKg = remember(plastics) { plastics.sumOf { it.stockKg } }
    val lowCount = remember(plastics) { plastics.count { it.stockKg <= it.minThresholdKg } }

    val filtered = remember(plastics, searchQuery, selectedCategory, lowStockOnly) {
        plastics.filter { p ->
            val matchesQuery = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.code.contains(searchQuery, ignoreCase = true) ||
                p.preferredSupplier.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "All" || p.category == selectedCategory
            val matchesLow = !lowStockOnly || p.stockKg <= p.minThresholdKg
            matchesQuery && matchesCat && matchesLow
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Summary Ribbon
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = MaterialTheme.shapes.medium,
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
                InventoryStatCell("Total Stock", "${String.format(Locale.US, "%.1f", totalKg)} kg")
                InventoryStatCell("Saved Grades", "${plastics.size}")
                InventoryStatCell(
                    "Low Stock",
                    "$lowCount",
                    highlightDanger = lowCount > 0
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search plastic grade, code, or supplier...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search plastics") },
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
                    .testTag("plastics_search_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = lowStockOnly,
                    onClick = { lowStockOnly = !lowStockOnly },
                    label = { Text("Low Stock ($lowCount)") }
                )
                FilterChip(
                    selected = selectedCategory == "All",
                    onClick = { selectedCategory = "All" },
                    label = { Text("All") }
                )
                PlasticCategories.all.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyModuleState(
                    icon = Icons.Default.Inventory2,
                    title = if (plastics.isEmpty()) "No Plastic Types Saved" else "No Matching Plastics",
                    description = if (plastics.isEmpty()) {
                        "Add your plastic resins and rubber compounds here. Every type added stays saved for component recipes and stock deductions."
                    } else {
                        "Adjust your search or category filter."
                    },
                    primaryActionLabel = "Add Plastic Type",
                    onPrimaryAction = {
                        editingPlastic = null
                        showEditor = true
                    }
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { plastic ->
                    PlasticInventoryCard(
                        plastic = plastic,
                        onQuickDelta = { delta -> onAdjustStock(plastic, delta) },
                        onCustomAdjust = { customAdjustPlastic = plastic },
                        onEdit = {
                            editingPlastic = plastic
                            showEditor = true
                        },
                        onDelete = { deletingPlastic = plastic }
                    )
                }
            }
        }
    }

    if (showEditor) {
        PlasticEditorDialog(
            initial = editingPlastic,
            onSave = { entity ->
                onSavePlastic(entity)
                showEditor = false
                editingPlastic = null
            },
            onDismiss = {
                showEditor = false
                editingPlastic = null
            }
        )
    }

    customAdjustPlastic?.let { target ->
        StockAdjustDialog(
            plastic = target,
            onConfirmDelta = { delta ->
                onAdjustStock(target, delta)
                customAdjustPlastic = null
            },
            onDismiss = { customAdjustPlastic = null }
        )
    }

    deletingPlastic?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Plastic Type?",
            message = "Remove \"${target.name}\" (${String.format(Locale.US, "%.1f", target.stockKg)} kg) from saved plastics?",
            onConfirm = {
                onDeletePlastic(target)
                deletingPlastic = null
            },
            onDismiss = { deletingPlastic = null }
        )
    }
}

@Composable
private fun InventoryStatCell(
    label: String,
    value: String,
    highlightDanger: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = JetBrainsMonoFontFamily,
            color = if (highlightDanger) StatusDanger else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlasticInventoryCard(
    plastic: PlasticMaterialEntity,
    onQuickDelta: (Double) -> Unit,
    onCustomAdjust: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isLow = plastic.stockKg <= plastic.minThresholdKg
    val isCritical = plastic.stockKg <= (plastic.minThresholdKg * 0.4)
    val ratio = if (plastic.minThresholdKg > 0.0) {
        (plastic.stockKg / (plastic.minThresholdKg * 2.5)).toFloat().coerceIn(0f, 1f)
    } else 1f

    val (pillBg, pillFg, pillLabel) = when {
        isCritical -> Triple(StatusDangerBg, StatusDanger, "CRITICAL")
        isLow -> Triple(StatusWarningBg, StatusWarning, "LOW STOCK")
        else -> Triple(StatusHealthyBg, StatusHealthy, "IN STOCK")
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isLow) pillFg.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plastic_card_${plastic.id}")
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
                    MonoBadge(text = plastic.code.ifBlank { "PL-${plastic.id}" })
                    StatusPill(label = pillLabel, containerColor = pillBg, contentColor = pillFg)
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit plastic", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete plastic", modifier = Modifier.size(18.dp), tint = StatusDanger)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plastic.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${plastic.category}  •  ${plastic.colorName}" +
                            if (plastic.preferredSupplier.isNotBlank()) "  •  ${plastic.preferredSupplier}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", plastic.stockKg)} kg",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = if (isLow) pillFg else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Min ${String.format(Locale.US, "%.0f", plastic.minThresholdKg)} kg",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { ratio },
                color = pillFg,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
            )

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    LedgerMiniCol("Opening", plastic.openingKg)
                    LedgerMiniCol("Purchased", plastic.purchasedKg)
                    LedgerMiniCol("Consumed", plastic.consumedKg)
                    LedgerMiniCol("Remaining", plastic.stockKg, emphasize = true)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onQuickDelta(-10.0) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("10 kg", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { onQuickDelta(25.0) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("25 kg", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onCustomAdjust,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Adjust", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PlasticEditorDialog(
    initial: PlasticMaterialEntity?,
    onSave: (PlasticMaterialEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: PlasticCategories.all.first()) }
    var colorName by remember { mutableStateOf(initial?.colorName ?: "Natural") }
    var openingText by remember { mutableStateOf(initial?.openingKg?.toString() ?: "0") }
    var purchasedText by remember { mutableStateOf(initial?.purchasedKg?.toString() ?: "0") }
    var consumedText by remember { mutableStateOf(initial?.consumedKg?.toString() ?: "0") }
    var minText by remember { mutableStateOf(initial?.minThresholdKg?.toString() ?: "25") }
    var costText by remember { mutableStateOf(initial?.unitCostPerKg?.takeIf { it > 0 }?.toString() ?: "") }
    var supplier by remember { mutableStateOf(initial?.preferredSupplier ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Save Plastic Type" else "Edit Plastic Type") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Plastic Grade / Name *") },
                    placeholder = { Text("e.g. EPDM 70, Nylon 66, ABS") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plastic_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Code") },
                        placeholder = { Text("PL-EPDM") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = colorName,
                        onValueChange = { colorName = it },
                        label = { Text("Color") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    PlasticCategories.all.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = { openingText = it },
                        label = { Text("Opening (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it },
                        label = { Text("Min Alert (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (initial != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = purchasedText,
                            onValueChange = { purchasedText = it },
                            label = { Text("Purchased (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = consumedText,
                            onValueChange = { consumedText = it },
                            label = { Text("Consumed (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Rate / kg") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = supplier,
                        onValueChange = { supplier = it },
                        label = { Text("Supplier") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Melt Temp") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = StatusDanger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = "Plastic name is required"
                        return@Button
                    }
                    val opKg = openingText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val purKg = purchasedText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val conKg = consumedText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(
                        PlasticMaterialEntity(
                            id = initial?.id ?: "",
                            updatedAt = initial?.updatedAt,
                            name = name.trim(),
                            code = code.trim(),
                            category = category,
                            colorName = colorName.trim().ifBlank { "Natural" },
                            openingKg = opKg,
                            purchasedKg = purKg,
                            consumedKg = conKg,
                            stockKg = (opKg + purKg - conKg).coerceAtLeast(0.0),
                            minThresholdKg = minText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 25.0,
                            unitCostPerKg = costText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            preferredSupplier = supplier.trim(),
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_plastic_button")
            ) {
                Text("Save Plastic")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StockAdjustDialog(
    plastic: PlasticMaterialEntity,
    onConfirmDelta: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var qtyText by remember { mutableStateOf("") }
    var isAdd by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust ${plastic.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current stock: ${String.format(Locale.US, "%.1f", plastic.stockKg)} kg",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isAdd,
                        onClick = { isAdd = true },
                        label = { Text("Stock In (+)") }
                    )
                    FilterChip(
                        selected = !isAdd,
                        onClick = { isAdd = false },
                        label = { Text("Stock Out (-)") }
                    )
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = qtyText.toDoubleOrNull() ?: 0.0
                    if (amount > 0.0) {
                        onConfirmDelta(if (isAdd) amount else -amount)
                    }
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LedgerMiniCol(
    label: String,
    kg: Double,
    emphasize: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = String.format(Locale.US, "%.1f", kg),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
