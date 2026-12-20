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
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.OrderStatus
import com.example.data.PlasticMaterialEntity
import com.example.data.ShushilRepository
import com.example.data.SupplierEntity
import com.example.data.SupplierOrderEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.MonoBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusHealthy
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun SuppliersScreen(
    draft: SupplierOrderEntity?,
    onDraftOpened: () -> Unit,
    suppliers: List<SupplierEntity>,
    orders: List<SupplierOrderEntity>,
    savedPlastics: List<PlasticMaterialEntity>,
    onSaveSupplier: (SupplierEntity) -> Unit,
    onDeleteSupplier: (SupplierEntity) -> Unit,
    onSaveOrder: (SupplierOrderEntity) -> Unit,
    onUpdateOrderStatus: (SupplierOrderEntity, String) -> Unit,
    onDeleteOrder: (SupplierOrderEntity) -> Unit,
    openAddTrigger: Int,
    onSubTabChanged: (Int) -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Orders, 1 = Suppliers
    var orderStatusFilter by remember { mutableStateOf("All") }
    var supplierSearch by remember { mutableStateOf("") }

    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var deletingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    var editingOrder by remember { mutableStateOf<SupplierOrderEntity?>(null) }
    var showOrderDialog by remember { mutableStateOf(false) }
    var deletingOrder by remember { mutableStateOf<SupplierOrderEntity?>(null) }

    androidx.compose.runtime.LaunchedEffect(draft) {
        if (draft != null) {
            editingOrder = draft.copy(expectedDateIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(
                Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, suppliers.find { it.id == draft.supplierId }?.leadTimeDays ?: 4)
                }.time))
            showOrderDialog = true
            onDraftOpened()
        }
    }

    var lastTrigger by remember { mutableStateOf(openAddTrigger) }
    if (openAddTrigger != lastTrigger) {
        lastTrigger = openAddTrigger
        if (selectedSubTab == 0) {
            editingOrder = null
            showOrderDialog = true
        } else {
            editingSupplier = null
            showSupplierDialog = true
        }
    }

    val filteredOrders = remember(orders, orderStatusFilter) {
        if (orderStatusFilter == "All") orders else orders.filter { it.status == orderStatusFilter }
    }

    val filteredSuppliers = remember(suppliers, supplierSearch) {
        if (supplierSearch.isBlank()) suppliers
        else suppliers.filter { s ->
            s.name.contains(supplierSearch, ignoreCase = true) ||
                s.contactPerson.contains(supplierSearch, ignoreCase = true) ||
                s.suppliedPlastics.contains(supplierSearch, ignoreCase = true) ||
                s.phone.contains(supplierSearch, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented Toggle: Purchase Orders vs Editable Supplier Directory
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = selectedSubTab == 0,
                onClick = {
                    selectedSubTab = 0
                    onSubTabChanged(0)
                },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("tab_supplier_orders")
            ) {
                Text("Orders (${orders.size})")
            }
            SegmentedButton(
                selected = selectedSubTab == 1,
                onClick = {
                    selectedSubTab = 1
                    onSubTabChanged(1)
                },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("tab_supplier_directory")
            ) {
                Text("Suppliers (${suppliers.size})")
            }
        }

        if (selectedSubTab == 0) {
            // Purchase Orders View
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = orderStatusFilter == "All",
                    onClick = { orderStatusFilter = "All" },
                    label = { Text("All") }
                )
                OrderStatus.all.forEach { st ->
                    FilterChip(
                        selected = orderStatusFilter == st,
                        onClick = { orderStatusFilter = st },
                        label = { Text(st) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredOrders.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyModuleState(
                        icon = Icons.Default.LocalShipping,
                        title = if (orders.isEmpty()) "No Supplier Orders Yet" else "No $orderStatusFilter Orders",
                        description = "Track raw plastic purchase orders by supplier, quantity, and delivery ETA. Marking an order received automatically adds stock to Plastic Inventory.",
                        primaryActionLabel = "Create Order",
                        onPrimaryAction = {
                            editingOrder = null
                            showOrderDialog = true
                        },
                        secondaryActionLabel = if (suppliers.isEmpty()) "Add Supplier" else null,
                        onSecondaryAction = if (suppliers.isEmpty()) {
                            {
                                selectedSubTab = 1
                                onSubTabChanged(1)
                                editingSupplier = null
                                showSupplierDialog = true
                            }
                        } else null
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredOrders, key = { it.id }) { order ->
                        SupplierOrderCard(
                            order = order,
                            onMarkReceived = { onUpdateOrderStatus(order, OrderStatus.RECEIVED) },
                            onChangeStatus = { status -> onUpdateOrderStatus(order, status) },
                            onEdit = {
                                editingOrder = order
                                showOrderDialog = true
                            },
                            onDelete = { deletingOrder = order }
                        )
                    }
                }
            }
        } else {
            // Editable Supplier Directory View
            OutlinedTextField(
                value = supplierSearch,
                onValueChange = { supplierSearch = it },
                placeholder = { Text("Search supplier, contact, or plastic grade...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search suppliers") },
                trailingIcon = {
                    if (supplierSearch.isNotEmpty()) {
                        IconButton(onClick = { supplierSearch = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("suppliers_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredSuppliers.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyModuleState(
                        icon = Icons.Default.Business,
                        title = if (suppliers.isEmpty()) "No Suppliers Listed" else "No Matching Suppliers",
                        description = "Maintain your editable supplier list with contact details, GST IDs, lead times, and supplied polymer grades.",
                        primaryActionLabel = "Add Supplier",
                        onPrimaryAction = {
                            editingSupplier = null
                            showSupplierDialog = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredSuppliers, key = { it.id }) { supplier ->
                        SupplierDirectoryCard(
                            supplier = supplier,
                            onEdit = {
                                editingSupplier = supplier
                                showSupplierDialog = true
                            },
                            onDelete = { deletingSupplier = supplier }
                        )
                    }
                }
            }
        }
    }

    if (showSupplierDialog) {
        SupplierEditorDialog(
            initial = editingSupplier,
            onSave = { entity ->
                onSaveSupplier(entity)
                showSupplierDialog = false
                editingSupplier = null
            },
            onDismiss = {
                showSupplierDialog = false
                editingSupplier = null
            }
        )
    }

    if (showOrderDialog) {
        OrderEditorDialog(
            initial = editingOrder,
            suppliers = suppliers,
            savedPlastics = savedPlastics,
            onSave = { order ->
                onSaveOrder(order)
                showOrderDialog = false
                editingOrder = null
            },
            onDismiss = {
                showOrderDialog = false
                editingOrder = null
            }
        )
    }

    deletingSupplier?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Supplier?",
            message = "Remove \"${target.name}\" from your editable supplier list?",
            onConfirm = {
                onDeleteSupplier(target)
                deletingSupplier = null
            },
            onDismiss = { deletingSupplier = null }
        )
    }

    deletingOrder?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Purchase Order?",
            message = "Delete ${target.poNumber} (${target.plasticName} • ${target.quantityKg} kg)?" +
                if (target.stockCredited) " This will leave inventory unchanged." else "",
            onConfirm = {
                onDeleteOrder(target)
                deletingOrder = null
            },
            onDismiss = { deletingOrder = null }
        )
    }
}

@Composable
private fun SupplierOrderCard(
    order: SupplierOrderEntity,
    onMarkReceived: () -> Unit,
    onChangeStatus: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (pillBg, pillFg) = orderStatusColors(order.status)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.poNumber}")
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
                    MonoBadge(text = order.poNumber)
                    StatusPill(label = order.status, containerColor = pillBg, contentColor = pillFg)
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit order", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete order", tint = StatusDanger, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.plasticName}  •  ${String.format(Locale.US, "%.1f", order.quantityKg)} kg",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = order.supplierName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (order.totalAmount > 0.0) {
                    Text(
                        text = "₹${String.format(Locale.US, "%,.0f", order.totalAmount)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Ordered: ${order.orderDateIso}   •   ETA: ${order.expectedDateIso}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (order.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = order.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (order.status != OrderStatus.RECEIVED && order.status != OrderStatus.CANCELLED) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onMarkReceived,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusHealthy),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mark Received (+Stock)")
                    }
                    if (order.status == OrderStatus.PENDING) {
                        OutlinedButton(
                            onClick = { onChangeStatus(OrderStatus.IN_TRANSIT) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("In Transit")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplierDirectoryCard(
    supplier: SupplierEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("supplier_card_${supplier.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = supplier.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (supplier.contactPerson.isNotBlank()) {
                        Text(
                            text = "Contact: ${supplier.contactPerson}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit supplier", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete supplier", tint = StatusDanger, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoBadge(text = "LEAD ${supplier.leadTimeDays}D")
                if (supplier.gstNumber.isNotBlank()) {
                    MonoBadge(
                        text = "GST: ${supplier.gstNumber}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (supplier.phone.isNotBlank() || supplier.email.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = listOf(supplier.phone, supplier.email).filter { it.isNotBlank() }.joinToString("  •  "),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (supplier.suppliedPlastics.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Plastics: ${supplier.suppliedPlastics}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (supplier.address.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = supplier.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SupplierEditorDialog(
    initial: SupplierEntity?,
    onSave: (SupplierEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var contactPerson by remember { mutableStateOf(initial?.contactPerson ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var gst by remember { mutableStateOf(initial?.gstNumber ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var suppliedPlastics by remember { mutableStateOf(initial?.suppliedPlastics ?: "") }
    var leadDays by remember { mutableStateOf((initial?.leadTimeDays ?: 3).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Supplier" else "Edit Supplier") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Supplier / Company Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplier_name_input")
                )
                OutlinedTextField(
                    value = contactPerson,
                    onValueChange = { contactPerson = it },
                    label = { Text("Contact Person") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = leadDays,
                        onValueChange = { leadDays = it },
                        label = { Text("Lead (Days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.75f)
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = suppliedPlastics,
                    onValueChange = { suppliedPlastics = it },
                    label = { Text("Supplied Plastic Grades") },
                    placeholder = { Text("EPDM, Nylon 66, ABS...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gst,
                    onValueChange = { gst = it },
                    label = { Text("GST / Tax ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address / Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Payment Terms / Notes") },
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
                        error = "Supplier name is required"
                        return@Button
                    }
                    onSave(
                        SupplierEntity(
                            id = initial?.id ?: "",
                            name = name.trim(),
                            contactPerson = contactPerson.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            gstNumber = gst.trim(),
                            address = address.trim(),
                            suppliedPlastics = suppliedPlastics.trim(),
                            leadTimeDays = leadDays.toIntOrNull()?.coerceAtLeast(0) ?: 3,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_supplier_button")
            ) { Text("Save Supplier") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun OrderEditorDialog(
    initial: SupplierOrderEntity?,
    suppliers: List<SupplierEntity>,
    savedPlastics: List<PlasticMaterialEntity>,
    onSave: (SupplierOrderEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultEta = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 4) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    var poNumber by remember { mutableStateOf(initial?.poNumber ?: ShushilRepository.defaultPoNumber()) }
    var supplierId by remember { mutableStateOf(initial?.supplierId ?: (suppliers.firstOrNull()?.id ?: "")) }
    var supplierName by remember { mutableStateOf(initial?.supplierName ?: (suppliers.firstOrNull()?.name ?: "")) }
    var plasticId by remember { mutableStateOf(initial?.plasticId ?: (savedPlastics.firstOrNull()?.id ?: "")) }
    var plasticName by remember { mutableStateOf(initial?.plasticName ?: (savedPlastics.firstOrNull()?.name ?: "")) }
    var qtyText by remember { mutableStateOf(initial?.quantityKg?.takeIf { it > 0 }?.toString() ?: "") }
    var rateText by remember { mutableStateOf(initial?.unitPricePerKg?.takeIf { it > 0 }?.toString() ?: "") }
    var orderDate by remember { mutableStateOf(initial?.orderDateIso ?: ShushilRepository.todayIso()) }
    var expectedDate by remember { mutableStateOf(initial?.expectedDateIso ?: defaultEta) }
    var status by remember { mutableStateOf(initial?.status ?: OrderStatus.PENDING) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial?.id.isNullOrBlank()) "New Supplier Order" else "Edit Supplier Order") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = poNumber,
                    onValueChange = { poNumber = it },
                    label = { Text("PO Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (suppliers.isNotEmpty()) {
                    Text("Select Supplier", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        suppliers.forEach { sup ->
                            FilterChip(
                                selected = supplierName.equals(sup.name, ignoreCase = true),
                                onClick = {
                                    supplierId = sup.id
                                    supplierName = sup.name
                                },
                                label = { Text(sup.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = supplierName,
                    onValueChange = { supplierName = it; supplierId = ""; error = null },
                    label = { Text("Supplier Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_supplier_input")
                )

                if (initial?.stockCredited == true) {
                    Text("Stock received. Use Plastics to adjust inventory.", style = MaterialTheme.typography.bodySmall)
                } else if (savedPlastics.isNotEmpty()) {
                    Text("Select Saved Plastic", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        savedPlastics.forEach { p ->
                            FilterChip(
                                selected = plasticName.equals(p.name, ignoreCase = true),
                                onClick = {
                                    plasticId = p.id
                                    plasticName = p.name
                                    if (rateText.isBlank() && p.unitCostPerKg > 0) {
                                        rateText = p.unitCostPerKg.toString()
                                    }
                                },
                                label = { Text(p.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = plasticName,
                    readOnly = initial?.stockCredited == true,
                    onValueChange = { plasticName = it; plasticId = ""; error = null },
                    label = { Text("Plastic Grade *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_plastic_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        readOnly = initial?.stockCredited == true,
                        onValueChange = { qtyText = it; error = null },
                        label = { Text("Qty (kg) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_qty_input")
                    )
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Rate / kg") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = orderDate,
                        onValueChange = { orderDate = it },
                        label = { Text("Order Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expectedDate,
                        onValueChange = { expectedDate = it },
                        label = { Text("Expected ETA") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Status", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    OrderStatus.all.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            enabled = initial?.stockCredited != true,
                            onClick = { status = st },
                            label = { Text(st) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Batch Ref") },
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
                    val qty = qtyText.toDoubleOrNull() ?: 0.0
                    if (supplierName.isBlank() || plasticName.isBlank() || qty !in 0.001..10_000_000.0) {
                        error = "Supplier, Plastic Grade, and Qty (0.001–10,000,000 kg) are required."
                        return@Button
                    }
                    val rate = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(
                        SupplierOrderEntity(
                            id = initial?.id ?: "",
                            poNumber = poNumber.trim().ifBlank { ShushilRepository.defaultPoNumber() },
                            supplierId = supplierId,
                            supplierName = supplierName.trim(),
                            plasticId = plasticId,
                            plasticName = plasticName.trim(),
                            quantityKg = qty,
                            unitPricePerKg = rate,
                            totalAmount = qty * rate,
                            orderDateIso = orderDate.trim().ifBlank { ShushilRepository.todayIso() },
                            expectedDateIso = expectedDate.trim().ifBlank { defaultEta },
                            status = status,
                            stockCredited = initial?.stockCredited ?: false,
                            updatedAt = initial?.updatedAt,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_order_button")
            ) { Text("Save Order") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
