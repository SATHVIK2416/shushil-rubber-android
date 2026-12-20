package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.*
import com.example.ui.components.FullScreenDrawingViewerDialog
import com.example.ui.theme.*
import com.google.firebase.firestore.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

enum class Desk(val title: String) {
    PLAN("Plan & buy"), REPORT("Performance"), TEAM("Team access")
}

private fun number(n: Double) = String.format(Locale.US, "%.3f", n).trimEnd('0').trimEnd('.')
private fun price(n: Double) = String.format(Locale.US, "₹%,.2f", n)
private fun validDay(s: String) = s.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) &&
    runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(s) }.isSuccess

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun Heading(label: String) = Text(label, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Metric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun Field(label: String, text: String, type: KeyboardType = KeyboardType.Text, change: (String) -> Unit) {
    OutlinedTextField(text, change, Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = type))
}

@Composable
private fun Summary(title: String, totals: Output) {
    Surface(shape = MaterialTheme.shapes.large, color = BlueprintNavy, contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title.uppercase(Locale.ROOT), color = PolymerAmberBright, style = MaterialTheme.typography.labelLarge)
            Text("${totals.good} good pcs", style = MaterialTheme.typography.headlineMedium)
            LinearProgressIndicator(progress = {
                if (totals.pieces > 0) (totals.good.toFloat() / totals.pieces).coerceIn(0f, 1f) else 0f
            }, modifier = Modifier.fillMaxWidth(), color = Color(0xff5eead4), trackColor = BlueprintSlate)
            Metric("Gross output", "${totals.pieces} pcs")
            Metric("Rejected", "${totals.rejected} · ${number(totals.rejectRate)}%")
            Metric("Plastic used", "${number(totals.used)} kg")
            Metric("Estimated reject mass", "${number(totals.scrap)} kg")
        }
    }
}

@Composable
fun OperationsScreen(
    initial: Desk, uid: String, parts: List<ComponentEntity>, stock: List<PlasticMaterialEntity>,
    orders: List<SupplierOrderEntity>, runs: List<ProductionEntryEntity>,
    onOrder: (MaterialNeed) -> Unit, onClose: () -> Unit
) {
    var tab by remember { mutableStateOf(initial) }
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)) }
    val root = remember(uid) { db.collection("users").document(uid) }
    BackHandler { onClose() }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Heading("Shushil Rubber")
                TextButton(onClick = onClose) { Text("Back to overview") }
            }
            ScrollableTabRow(tab.ordinal, edgePadding = 8.dp) {
                Desk.entries.forEach { page ->
                    Tab(tab == page, onClick = { tab = page }, text = { Text(page.title) })
                }
            }
            key(tab) {
                when (tab) {
                    Desk.PLAN -> Planner(root, parts, stock, orders, runs, onOrder)
                    Desk.REPORT -> Reports(runs)
                    Desk.TEAM -> Team(db, root)
                }
            }
        }
    }
}

@Composable
private fun Reports(runs: List<ProductionEntryEntity>) {
    val today = ShushilRepository.todayIso().take(7)
    val months = remember(runs) { (runs.map { it.dateIso.take(7) } + today).distinct().sortedDescending() }
    var month by remember { mutableStateOf(today) }
    var machines by remember { mutableStateOf(true) }
    val rows = remember(month, runs) { runs.filter { it.dateIso.take(7) == month } }
    val groups = remember(rows, machines) { Operations.grouped(rows, machines) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                months.forEach { m -> FilterChip(month == m, { month = m }, label = { Text(m) }) }
            }
        }
        item { Summary("Monthly production · $month", Operations.output(rows)) }
        item {
            Text("Reject mass uses each run’s rejection rate and logged kg. It excludes unrecorded scrap.",
                style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(machines, { machines = true }, label = { Text("Machines") })
                FilterChip(!machines, { machines = false }, label = { Text("Operators") })
            }
        }
        if (groups.isEmpty()) item { Text("No production logged for this month.") }
        items(groups) { (name, result) ->
            Panel {
                Heading(name)
                Metric("Good / total pieces", "${result.good} / ${result.pieces}")
                Metric("Rejected", "${result.rejected} · ${number(result.rejectRate)}%")
                Metric("Used / est. waste", "${number(result.used)} / ${number(result.scrap)} kg")
                LinearProgressIndicator(progress = { result.good.toFloat().coerceAtLeast(0f) /
                    groups.first().second.good.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Planner(root: DocumentReference, parts: List<ComponentEntity>, stock: List<PlasticMaterialEntity>,
                    orders: List<SupplierOrderEntity>, runs: List<ProductionEntryEntity>, onOrder: (MaterialNeed) -> Unit) {
    val ref = remember(root) { root.collection("plans") }
    var plans by remember { mutableStateOf<List<WorkPlan>?>(null) }
    var message by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(ShushilRepository.todayIso()) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var conversion by remember { mutableStateOf("0") }
    val part = parts.find { it.id == selected }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun save(plan: WorkPlan, remove: Boolean) {
        busy = true
        scope.launch {
            try {
                val doc = ref.document(plan.key())
                if (remove) doc.delete().await() else doc.set(plan).await()
                message = if (remove) "Target removed." else "Target saved for ${plan.date}."
            } catch (e: FirebaseFirestoreException) {
                message = "Plan not saved. Check access and connection."
            } finally { busy = false }
        }
    }
    DisposableEffect(ref) {
        val listener = ref.addSnapshotListener { snapshot, error ->
            plans = snapshot?.toObjects(WorkPlan::class.java)?.sortedBy { it.date }
            if (error != null) message = "Plans unavailable. Check the deployed Firestore rules."
        }
        onDispose { listener.remove() }
    }
    val valid = validDay(date)
    val forecast = remember(date, plans, parts, stock, orders, runs) {
        if (valid && plans != null) Operations.forecast(date, plans.orEmpty(), parts, stock, orders, runs) else null
    }
    val matches = parts.filter { it.name.contains(query, true) || it.drgNumber.contains(query, true) }
    val count = qty.toIntOrNull() ?: 0
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel {
                Heading("Daily production target")
                Field("Target date · YYYY-MM-DD", date) { date = it }
                if (!valid) Text("Enter a valid date.", color = MaterialTheme.colorScheme.error)
                Field("Find a part or DRG", query) { query = it; selected = "" }
                if (part == null) {
                    matches.take(5).forEach { candidate ->
                        TextButton(onClick = {
                            selected = candidate.id
                            qty = plans?.find { it.date == date && it.componentId == selected }?.quantity?.toString()
                                ?: candidate.targetDailyQty.takeIf { it > 0 }?.toString().orEmpty()
                        }) { Text("${candidate.drgNumber} · ${candidate.name}") }
                    }
                    if (matches.size > 5) Text("Showing 5 of ${matches.size}. Type to narrow results.")
                    if (matches.isEmpty()) Text("No matching parts.")
                } else {
                    Heading("${part.drgNumber} · ${part.name}")
                    TextButton(onClick = { selected = "" }) { Text("Change part") }
                    Field("Target good pieces", qty, KeyboardType.Number) { qty = it }
                    Field("Labour, machine & overhead ₹ / pc", conversion, KeyboardType.Decimal) { conversion = it }
                    val cost = Operations.unitCost(part, stock, conversion.toDoubleOrNull() ?: Double.NaN)
                    Operations.mix(part, stock)?.forEach { (mat, kg) ->
                        Metric(mat.name, "${number(kg * 1000)} g/pc")
                    }
                    if (cost == null) Text("Check weight, material mix, ₹/kg in Plastics and overhead to see a cost.")
                    else {
                        Metric("Estimated cost per piece", price(cost))
                        if (count > 0) Metric("Estimated batch cost", price(cost * count))
                    }
                    Text("Cost assumes no rejects. Overhead is for this estimate only.", style = MaterialTheme.typography.bodySmall)
                    val existing = plans?.find { it.date == date && it.componentId == selected }
                    if (existing != null) Text("Current target: ${existing.quantity} pcs")
                    Button(onClick = { save(WorkPlan(date, part.id, count), false) },
                        enabled = valid && count in 1..10000000 && !busy && plans != null) {
                        Text(if (existing == null) "Save target" else "Replace target")
                    }
                }
                if (message.isNotEmpty()) Text(message)
            }
        }
        if (forecast != null) {
            item {
                Heading("Materials through $date")
                Text("Includes unfinished earlier targets and reserve stock. Pending and in-transit deliveries due by this date reduce purchases. Delayed orders are excluded.")
                if (forecast.incomplete.isNotEmpty()) Text("Incomplete forecast. Check weight or materials for " +
                    forecast.incomplete.joinToString(), color = MaterialTheme.colorScheme.error)
                if (forecast.needs.isEmpty()) Text("No known demand or reserve shortage.")
            }
            items(forecast.needs, key = { it.material.id }) { need ->
                Panel {
                    Heading(need.material.name)
                    Metric("Required / on hand", "${number(need.kg)} / ${number(need.material.stockKg)} kg")
                    Metric("Incoming / reserve", "${number(need.incoming)} / ${number(need.material.minThresholdKg)} kg")
                    if (need.purchase > 0) {
                        Button(onClick = { onOrder(need) }) { Text("Draft order · ${number(need.purchase)} kg") }
                    } else Text("Covered", color = IndustrialTeal)
                }
            }
        }
        item { Heading("Saved targets") }
        if (plans?.isEmpty() == true) item { Text("Save a daily target to include its material demand.") }
        items(plans.orEmpty()) { plan ->
            Panel {
                Heading("${plan.date} · " + (parts.find { it.id == plan.componentId }?.drgNumber ?: "Missing part"))
                Metric("Remaining / target", "${Operations.remaining(plan, runs)} / ${plan.quantity} pcs")
                Row {
                    TextButton(onClick = {
                        date = plan.date; selected = plan.componentId; qty = plan.quantity.toString(); query = ""
                        scope.launch { listState.scrollToItem(0) }
                    }) { Text("Edit") }
                    TextButton(onClick = { save(plan, true) }, enabled = !busy) { Text("Remove") }
                }
            }
        }
    }
}

@Composable
private fun Team(db: FirebaseFirestore, root: DocumentReference) {
    var input by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }
    var employees by remember { mutableStateOf(emptyList<String>()) }
    var info by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val members = remember(root) { root.collection("employees") }
    DisposableEffect(root) {
        val reg = members.addSnapshotListener { snap, e ->
            employees = snap?.documents?.map { it.id }.orEmpty()
            if (e != null) info = "Team access unavailable. Check Firestore rules."
        }
        onDispose { reg.remove() }
    }
    fun change(id: String, grant: Boolean) {
        scope.launch {
            try {
                val doc = members.document(id)
                if (grant) doc.set(mapOf("role" to "viewer")).await() else doc.delete().await()
                info = if (grant) "Read access granted." else "Access revoked."
                input = ""
            } catch (e: FirebaseFirestoreException) {
                info = "Could not update access. Check the deployed rules and your connection."
            }
        }
    }
    if (owner.isNotEmpty()) {
        BackHandler { owner = "" }
        EmployeeView(db.collection("users").document(owner), root.id) { owner = "" }
        return
    }
    val valid = input.matches(Regex("[a-zA-Z0-9_-]{1,128}")) && input != root.id
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel {
                Heading("My account ID")
                SelectionContainer { Text(root.id) }
                Text("Share this ID with your admin to request access. To view their workspace, enter their ID below.")
                Field("Account ID", input) { input = it.trim(); info = "" }
                OutlinedButton(onClick = { owner = input }, enabled = valid) { Text("View admin’s workspace") }
                HorizontalDivider()
                Heading("Admin · my workspace")
                Text("Grant this account read-only access to all parts, drawings, targets and production records, including operator names. Prices and supplier records stay private.")
                Button(onClick = { change(input, true) }, enabled = valid) { Text("Grant employee access") }
                if (info.isNotEmpty()) Text(info)
            }
        }
        items(employees) { id ->
            Panel {
                Text(id)
                TextButton(onClick = { change(id, false) }) { Text("Revoke access") }
            }
        }
    }
}

@Composable
private fun EmployeeView(root: DocumentReference, viewer: String, close: () -> Unit) {
    var allowed by remember { mutableStateOf<Boolean?>(null) }
    DisposableEffect(root, viewer) {
        val reg = root.collection("employees").document(viewer).addSnapshotListener(MetadataChanges.INCLUDE) { doc, _ ->
            allowed = doc != null && !doc.metadata.isFromCache && doc.getString("role") == "viewer"
        }
        onDispose { reg.remove() }
    }
    Column(Modifier.padding(16.dp)) {
        TextButton(onClick = close) { Text("Back to my workspace") }
        if (allowed != true) {
            Text(if (allowed == null) "Checking access…" else "Access unavailable. Check your connection, the admin ID and your invitation.")
        } else {
            Floor(root)
        }
    }
}

@Composable
private fun Floor(root: DocumentReference) {
    var parts by remember { mutableStateOf(emptyList<ComponentEntity>()) }
    var plans by remember { mutableStateOf(emptyList<WorkPlan>()) }
    var runs by remember { mutableStateOf(emptyList<ProductionEntryEntity>()) }
    var drawing by remember { mutableStateOf<ComponentEntity?>(null) }
    var error by remember { mutableStateOf(false) }
    DisposableEffect(root) {
        fun <T : Any> observe(name: String, type: Class<T>, update: (List<T>) -> Unit) =
            root.collection(name).addSnapshotListener(MetadataChanges.INCLUDE) { snap, failure ->
                if (failure != null) error = true
                if (snap != null && !snap.metadata.isFromCache) update(snap.toObjects(type))
            }
        val listeners = listOf(
            observe("components", ComponentEntity::class.java) { parts = it },
            observe("production_entries", ProductionEntryEntity::class.java) { runs = it },
            observe("plans", WorkPlan::class.java) { plans = it.sortedBy { plan -> plan.date } }
        )
        onDispose { listeners.forEach { it.remove() } }
    }
    if (error) { Text("Workspace unavailable. Reopen to retry."); return }
    val today = ShushilRepository.todayIso()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Summary("Read only · $today", Operations.output(runs.filter { it.dateIso == today })) }
        item { Heading("Production targets") }
        items(plans) { plan ->
            val name = parts.find { it.id == plan.componentId }?.drgNumber ?: "Unknown part"
            Metric("${plan.date} · $name", "${Operations.remaining(plan, runs)} pcs left")
        }
        item { Heading("Drawings") }
        items(parts.filter { it.drawingUri?.startsWith("cloud:") == true }) { part ->
            OutlinedButton(onClick = { drawing = part }) { Text("${part.drgNumber} · ${part.name}") }
        }
        item { Heading("Run history") }
        items(runs.sortedByDescending { it.dateIso }) { run ->
            Panel {
                Heading("${run.dateIso} · ${run.drgNumber}")
                Text("${run.machineId} · ${run.operatorName} · ${run.shift}")
                Metric("Produced / rejected", "${run.quantityProduced} / ${run.quantityRejected}")
            }
        }
    }
    drawing?.let { FullScreenDrawingViewerDialog(it, onDismiss = { drawing = null }, owner = root.id) }
}
