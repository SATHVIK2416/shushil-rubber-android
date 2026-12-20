package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PrecisionManufacturing
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ComponentEntity
import com.example.data.SupplierOrderEntity
import com.example.ui.screens.Desk
import com.example.ui.screens.OperationsScreen
import com.example.data.OrderStatus
import com.example.data.ProductionEntryEntity
import com.example.data.ShushilRepository
import com.example.ui.components.ExcelImportDialog
import com.example.ui.components.FullScreenDrawingViewerDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ComponentsScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ProductionScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.screens.performCloudSignOut
import com.example.ui.theme.ShushilRubberTheme
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusHealthy
import com.example.viewmodel.ShushilViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShushilRubberTheme {
                AuthGatedRoot()
            }
        }
    }
}

@Composable
private fun AuthGatedRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen()
    } else {
        key(user.uid) {
            val viewModel: ShushilViewModel = viewModel(
                key = user.uid,
                factory = ShushilViewModel.factory(
                    applicationContext = context.applicationContext,
                    currentUserId = user.uid
                )
            )
            ShushilRubberApp(
                viewModel = viewModel,
                user = user,
                onSignOut = {
                    scope.launch {
                        performCloudSignOut(context)
                    }
                }
            )
        }
    }
}

private data class NavTab(
    val title: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val AppTabs = listOf(
    NavTab("Shushil Rubber", "Overview", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTab("Component Drawings", "Parts", Icons.Filled.Architecture, Icons.Outlined.Architecture),
    NavTab("Plastic Inventory", "Plastics", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    NavTab("Daily Production", "Production", Icons.Filled.PrecisionManufacturing, Icons.Outlined.PrecisionManufacturing),
    NavTab("Suppliers & Orders", "Suppliers", Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShushilRubberApp(
    viewModel: ShushilViewModel,
    user: FirebaseUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val plastics by viewModel.plastics.collectAsStateWithLifecycle()
    val components by viewModel.components.collectAsStateWithLifecycle()
    val productionEntries by viewModel.productionEntries.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val supplierOrders by viewModel.supplierOrders.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var supplierSubTab by remember { mutableIntStateOf(0) }
    var showAccountMenu by remember { mutableStateOf(false) }

    // Triggers to open modal editors cleanly from FAB or Overview quick actions
    var openComponentEditorTrigger by remember { mutableIntStateOf(0) }
    var openPlasticEditorTrigger by remember { mutableIntStateOf(0) }
    var openProductionLogTrigger by remember { mutableIntStateOf(0) }
    var openProductionExportTrigger by remember { mutableIntStateOf(0) }
    var openSupplierAddTrigger by remember { mutableIntStateOf(0) }
    // Deliver overview shortcuts after the destination has entered composition.
    var shortcut by remember { mutableStateOf("") }
    LaunchedEffect(selectedTab, shortcut) {
        when (shortcut) {
            "part" -> openComponentEditorTrigger++
            "log" -> openProductionLogTrigger++
            "export" -> openProductionExportTrigger++
        }
        shortcut = ""
    }
    var showExcelImportDialog by remember { mutableStateOf(false) }

    // Full-screen zoomable drawing inspector state
    var inspectingDrawingComponent by remember { mutableStateOf<ComponentEntity?>(null) }
    var pendingDrawingCallback by remember { mutableStateOf<((String?) -> Unit)?>(null) }

    // Pending export payload for SAF CreateDocument callbacks
    var pendingExportEntries by remember { mutableStateOf<List<ProductionEntryEntity>>(emptyList()) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back gesture returns to Overview tab when on a secondary tab
    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    // Zero-permission Photo Picker for attaching component engineering drawings
    val drawingPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val callback = pendingDrawingCallback
        pendingDrawingCallback = null
        if (uri != null && callback != null) {
            viewModel.copyDrawingFile(uri) { copiedPath ->
                callback(copiedPath)
            }
        }
    }

    // Zero-permission SAF Document Picker for importing Excel (.xlsx) or CSV component lists
    val excelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importExcelOrCsv(uri)
        }
    }

    // Zero-permission SAF CreateDocument for saving Excel (.xlsx) production report
    val exportProdXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.exportProductionToUri(uri, asExcel = true, entries = pendingExportEntries)
        }
    }

    // Zero-permission SAF CreateDocument for saving CSV production report
    val exportProdCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportProductionToUri(uri, asExcel = false, entries = pendingExportEntries)
        }
    }

    // Zero-permission SAF CreateDocument for saving Excel components template / catalog
    val exportTemplateXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.exportComponentsTemplateToUri(uri)
        }
    }

    fun launchExcelImport() {
        excelImportLauncher.launch(
            arrayOf(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "text/csv",
                "text/comma-separated-values",
                "text/plain",
                "application/octet-stream"
            )
        )
    }

    fun launchDrawingPicker(onPicked: (String?) -> Unit) {
        pendingDrawingCallback = onPicked
        drawingPhotoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val activeOrders = remember(supplierOrders) {
        supplierOrders.filter {
            it.status == OrderStatus.PENDING ||
                it.status == OrderStatus.IN_TRANSIT ||
                it.status == OrderStatus.DELAYED
        }
    }

    var desk by remember { mutableStateOf<Desk?>(null) }
    var draft by remember { mutableStateOf<SupplierOrderEntity?>(null) }
    val page = desk
    if (page != null) {
        OperationsScreen(page, user.uid, components, plastics, supplierOrders, productionEntries,
            onOrder = { need ->
                val material = need.material
                val supplier = suppliers.firstOrNull { it.name.equals(material.preferredSupplier, true) }
                draft = SupplierOrderEntity(
                    plasticId = material.id, plasticName = material.name, quantityKg = need.purchase,
                    supplierName = material.preferredSupplier, supplierId = supplier?.id.orEmpty(),
                    unitPricePerKg = material.unitCostPerKg, poNumber = ShushilRepository.defaultPoNumber(),
                    orderDateIso = ShushilRepository.todayIso()
                )
                selectedTab = 4
                supplierSubTab = 0
                desk = null
            }, onClose = { desk = null })
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = AppTabs[selectedTab].title,
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { showAccountMenu = true },
                                modifier = Modifier.testTag("account_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = "Google account and cloud sync",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Text(
                                        text = user.displayName?.takeIf { it.isNotBlank() } ?: "Signed-In Account",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!user.email.isNullOrBlank()) {
                                        Text(
                                            text = user.email!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDone,
                                            contentDescription = null,
                                            tint = StatusHealthy,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Team access on Overview",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusHealthy
                                        )
                                    }
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Sign Out") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = "Sign out",
                                            tint = StatusDanger
                                        )
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        onSignOut()
                                    },
                                    modifier = Modifier.testTag("sign_out_menu_item")
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.label.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (selectedTab != 0) {
                    val fabLabel = when (selectedTab) {
                        1 -> "Add Part"
                        2 -> "Add Plastic"
                        3 -> "Log Run"
                        else -> if (supplierSubTab == 0) "New Order" else "Add Supplier"
                    }
                    ExtendedFloatingActionButton(
                        onClick = {
                            when (selectedTab) {
                                1 -> openComponentEditorTrigger++
                                2 -> openPlasticEditorTrigger++
                                3 -> openProductionLogTrigger++
                                4 -> openSupplierAddTrigger++
                            }
                        },
                        icon = { Icon(Icons.Default.Add, contentDescription = fabLabel) },
                        text = { Text(fabLabel) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("primary_fab")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    syncError?.let { errText ->
                        Surface(
                            color = StatusDangerBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = errText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusDanger,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.dismissSyncError() }) {
                                    Text("Dismiss", color = StatusDanger)
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            0 -> OverviewScreen(
                                stats = stats,
                                recentProduction = productionEntries,
                                activeOrders = activeOrders,
                                onNavigateTab = { selectedTab = it },
                                onQuickImportExcel = { showExcelImportDialog = true },
                                onQuickAddComponent = {
                                    selectedTab = 1
                                    shortcut = "part"
                                },
                                onQuickLogProduction = {
                                    selectedTab = 3
                                    shortcut = "log"
                                },
                                onQuickExportReport = {
                                    selectedTab = 3
                                    shortcut = "export"
                                },
                                onDesk = { desk = it }
                            )

                            1 -> ComponentsScreen(
                                components = components,
                                savedPlastics = plastics,
                                onAddOrEditComponent = { id, name, drg, rev, size, tol, wt, combo, uri, notes, target ->
                                    viewModel.saveComponent(id, name, drg, rev, size, tol, wt, combo, uri, notes, target)
                                },
                                onDeleteComponent = { viewModel.deleteComponent(it) },
                                onQuickSavePlastic = { name, onSaved ->
                                    viewModel.quickAddPlastic(name = name, onSaved = onSaved)
                                },
                                onRequestPickDrawing = { onPicked -> launchDrawingPicker(onPicked) },
                                onInspectDrawing = { inspectingDrawingComponent = it },
                                onImportExcel = { showExcelImportDialog = true },
                                onExportTemplate = {
                                    exportTemplateXlsxLauncher.launch(
                                        "Shushil_Rubber_Components_${ShushilRepository.todayIso()}.xlsx"
                                    )
                                },
                                openEditorTrigger = openComponentEditorTrigger
                            )

                            2 -> InventoryScreen(
                                plastics = plastics,
                                onSavePlastic = { viewModel.savePlastic(it) },
                                onAdjustStock = { plastic, delta -> viewModel.adjustPlasticStock(plastic, delta) },
                                onDeletePlastic = { viewModel.deletePlastic(it) },
                                openEditorTrigger = openPlasticEditorTrigger
                            )

                            3 -> ProductionScreen(
                                entries = productionEntries,
                                components = components,
                                onRecordProduction = { comp, date, shift, machine, op, qty, rej, kg, deduct, notes ->
                                    viewModel.recordProduction(comp, date, shift, machine, op, qty, rej, kg, deduct, notes)
                                },
                                onDeleteEntry = { viewModel.deleteProductionEntry(it) },
                                onInspectDrawing = { inspectingDrawingComponent = it },
                                onSaveReport = { asExcel, reportEntries ->
                                    pendingExportEntries = reportEntries
                                    val dateStamp = ShushilRepository.todayIso()
                                    if (asExcel) {
                                        exportProdXlsxLauncher.launch("Shushil_Rubber_Production_$dateStamp.xlsx")
                                    } else {
                                        exportProdCsvLauncher.launch("Shushil_Rubber_Production_$dateStamp.csv")
                                    }
                                },
                                onShareReport = { asExcel, reportEntries ->
                                    viewModel.prepareShareableProductionReport(asExcel, reportEntries) { uri, mime ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = mime
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "Shushil Rubber Production Report")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Production Report"))
                                    }
                                },
                                onGoToComponents = { selectedTab = 1 },
                                openLogTrigger = openProductionLogTrigger,
                                openExportTrigger = openProductionExportTrigger
                            )

                            4 -> SuppliersScreen(
                                draft = draft,
                                onDraftOpened = { draft = null },
                                suppliers = suppliers,
                                orders = supplierOrders,
                                savedPlastics = plastics,
                                onSaveSupplier = { viewModel.saveSupplier(it) },
                                onDeleteSupplier = { viewModel.deleteSupplier(it) },
                                onSaveOrder = { viewModel.saveSupplierOrder(it) },
                                onUpdateOrderStatus = { order, status -> viewModel.updateOrderStatus(order, status) },
                                onDeleteOrder = { viewModel.deleteSupplierOrder(it) },
                                openAddTrigger = openSupplierAddTrigger,
                                onSubTabChanged = { supplierSubTab = it }
                            )
                        }
                    }
                }
            }
        }
    }

    // Full-screen pinch-to-zoom engineering drawing viewer
    inspectingDrawingComponent?.let { currentComp ->
        val liveComp = components.find { it.id == currentComp.id } ?: currentComp
        FullScreenDrawingViewerDialog(
            component = liveComp,
            onDismiss = { inspectingDrawingComponent = null },
            onAttachNewDrawing = {
                launchDrawingPicker { newPath ->
                    if (newPath != null) {
                        viewModel.saveComponent(
                            id = liveComp.id,
                            name = liveComp.name,
                            drgNumber = liveComp.drgNumber,
                            revision = liveComp.revision,
                            sizeSpec = liveComp.sizeSpec,
                            toleranceSpec = liveComp.toleranceSpec,
                            unitWeightGrams = liveComp.unitWeightGrams,
                            comboItems = liveComp.plasticComboItems,
                            drawingUri = newPath,
                            drawingNotes = liveComp.drawingNotes,
                            targetDailyQty = liveComp.targetDailyQty
                        )
                    }
                }
            }
        )
    }

    if (showExcelImportDialog) {
        ExcelImportDialog(
            onPickFile = {
                showExcelImportDialog = false
                launchExcelImport()
            },
            onImportPastedText = { pasted ->
                viewModel.importPastedExcelText(pasted) {
                    showExcelImportDialog = false
                    selectedTab = 1
                }
            },
            onSaveTemplate = {
                showExcelImportDialog = false
                exportTemplateXlsxLauncher.launch(
                    "Shushil_Rubber_Components_${ShushilRepository.todayIso()}.xlsx"
                )
            },
            onDismiss = { showExcelImportDialog = false }
        )
    }
}
