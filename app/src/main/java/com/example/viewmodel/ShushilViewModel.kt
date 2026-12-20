package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.ComponentEntity
import com.example.data.ExcelInterop
import com.example.data.FirestoreErrorHandler
import com.example.data.OperationType
import com.example.data.OrderStatus
import com.example.data.PlasticComboItem
import com.example.data.PlasticMaterialEntity
import com.example.data.ProductionEntryEntity
import com.example.data.ShushilRepository
import com.example.data.SupplierEntity
import com.example.data.SupplierOrderEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class DashboardStats(
    val totalPlasticTypes: Int = 0,
    val totalPlasticStockKg: Double = 0.0,
    val lowStockPlastics: List<PlasticMaterialEntity> = emptyList(),
    val totalComponents: Int = 0,
    val distinctComponentNames: Int = 0,
    val multiPlasticComponents: Int = 0,
    val todayProducedUnits: Int = 0,
    val todayRejectedUnits: Int = 0,
    val todayPlasticUsedKg: Double = 0.0,
    val openOrdersCount: Int = 0,
    val delayedOrdersCount: Int = 0,
    val totalSuppliers: Int = 0
)

class ShushilViewModel(
    private val appContext: Context,
    private val repository: ShushilRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    init {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedShushilCatalogIfEmpty().onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Could not initialize cloud catalog"
            }
            _isBusy.value = false
        }
    }

    private fun <T> Flow<List<T>>.safeObserve(path: String): StateFlow<List<T>> =
        this.catch { throwable ->
            val firestoreCause = unwrapFirestoreException(throwable)
            if (firestoreCause != null) {
                val msg = FirestoreErrorHandler.handleFirestoreError(
                    firestoreCause,
                    OperationType.LIST,
                    path
                )
                _syncError.value = msg
                emit(emptyList())
            } else if (throwable is CancellationException) {
                throw throwable
            } else {
                val msg = FirestoreErrorHandler.handleFirestoreError(
                    throwable,
                    OperationType.LIST,
                    path
                )
                _syncError.value = msg
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun unwrapFirestoreException(t: Throwable): FirebaseFirestoreException? {
        var cursor: Throwable? = t
        while (cursor != null) {
            if (cursor is FirebaseFirestoreException) return cursor
            cursor = cursor.cause
        }
        return null
    }

    val plastics: StateFlow<List<PlasticMaterialEntity>> =
        repository.observePlastics(currentUserId).safeObserve("users/$currentUserId/plastics")

    val components: StateFlow<List<ComponentEntity>> =
        repository.observeComponents(currentUserId).safeObserve("users/$currentUserId/components")

    val productionEntries: StateFlow<List<ProductionEntryEntity>> =
        repository.observeProductionEntries(currentUserId).safeObserve("users/$currentUserId/production_entries")

    val suppliers: StateFlow<List<SupplierEntity>> =
        repository.observeSuppliers(currentUserId).safeObserve("users/$currentUserId/suppliers")

    val supplierOrders: StateFlow<List<SupplierOrderEntity>> =
        repository.observeSupplierOrders(currentUserId).safeObserve("users/$currentUserId/supplier_orders")

    val dashboardStats: StateFlow<DashboardStats> = combine(
        plastics,
        components,
        productionEntries,
        suppliers,
        supplierOrders
    ) { plasticList, compList, prodList, supList, orderList ->
        val today = ShushilRepository.todayIso()
        val todayRuns = prodList.filter { it.dateIso == today }
        DashboardStats(
            totalPlasticTypes = plasticList.size,
            totalPlasticStockKg = plasticList.sumOf { it.stockKg },
            lowStockPlastics = plasticList.filter { it.stockKg <= it.minThresholdKg },
            totalComponents = compList.size,
            distinctComponentNames = compList.map { it.name.lowercase(Locale.US) }.distinct().size,
            multiPlasticComponents = compList.count { it.plasticComboItems.size >= 2 },
            todayProducedUnits = todayRuns.sumOf { it.quantityProduced },
            todayRejectedUnits = todayRuns.sumOf { it.quantityRejected },
            todayPlasticUsedKg = todayRuns.sumOf { it.plasticUsedKg },
            openOrdersCount = orderList.count {
                it.status == OrderStatus.PENDING ||
                    it.status == OrderStatus.IN_TRANSIT ||
                    it.status == OrderStatus.DELAYED
            },
            delayedOrdersCount = orderList.count { it.status == OrderStatus.DELAYED },
            totalSuppliers = supList.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    fun dismissSyncError() {
        _syncError.value = null
    }

    fun savePlastic(material: PlasticMaterialEntity) {
        viewModelScope.launch {
            repository.savePlastic(material).onSuccess {
                _events.tryEmit("Synced plastic type \"${material.name.trim()}\"")
            }.onFailure {
                _events.tryEmit("Could not save plastic: ${it.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun quickAddPlastic(
        name: String,
        category: String = "Thermoplastic",
        initialStockKg: Double = 0.0,
        onSaved: (PlasticMaterialEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ensurePlasticSaved(
                name = name,
                category = category,
                initialStockKg = initialStockKg
            ).onSuccess { (entity, created) ->
                if (created) {
                    _events.tryEmit("New plastic type \"${entity.name}\" synced to cloud")
                } else {
                    _events.tryEmit("Selected existing plastic \"${entity.name}\"")
                }
                onSaved(entity)
            }.onFailure {
                _events.tryEmit("Could not add plastic: ${it.localizedMessage ?: "Invalid name"}")
            }
        }
    }

    fun adjustPlasticStock(plastic: PlasticMaterialEntity, deltaKg: Double) {
        viewModelScope.launch {
            repository.adjustPlasticStock(plastic.id, deltaKg).onSuccess {
                val sign = if (deltaKg >= 0) "+" else ""
                _events.tryEmit("${plastic.name}: ${sign}${String.format(Locale.US, "%.1f", deltaKg)} kg synced")
            }.onFailure {
                _events.tryEmit("Could not update stock: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun deletePlastic(material: PlasticMaterialEntity) {
        viewModelScope.launch {
            repository.deletePlastic(material).onSuccess {
                _events.tryEmit("Deleted plastic \"${material.name}\"")
            }.onFailure {
                _events.tryEmit("Could not delete plastic: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun saveComponent(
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
    ) {
        viewModelScope.launch {
            repository.saveComponent(
                id = id,
                name = name,
                drgNumber = drgNumber,
                revision = revision,
                sizeSpec = sizeSpec,
                toleranceSpec = toleranceSpec,
                unitWeightGrams = unitWeightGrams,
                comboItems = comboItems,
                drawingUri = drawingUri,
                drawingNotes = drawingNotes,
                targetDailyQty = targetDailyQty
            ).onSuccess {
                _events.tryEmit("Component \"$name\" ($drgNumber) synced to cloud")
            }.onFailure {
                _events.tryEmit("Error saving component: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun deleteComponent(component: ComponentEntity) {
        viewModelScope.launch {
            repository.deleteComponent(component.id).onSuccess {
                _events.tryEmit("Deleted ${component.name} (${component.drgNumber})")
            }.onFailure {
                _events.tryEmit("Could not delete component: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun copyDrawingFile(sourceUri: Uri, onCopied: (String?) -> Unit) {
        viewModelScope.launch {
            val path = try {
                repository.stageDrawing(appContext, sourceUri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(e.message ?: "Choose a valid image up to 900 KB.")
                null
            }
            onCopied(path)
        }
    }

    fun recordProduction(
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
    ) {
        viewModelScope.launch {
            repository.recordProduction(
                component = component,
                dateIso = dateIso,
                shift = shift,
                machineId = machineId,
                operatorName = operatorName,
                quantityProduced = quantityProduced,
                quantityRejected = quantityRejected,
                plasticUsedKg = plasticUsedKg,
                deductFromStock = deductFromStock,
                notes = notes
            ).onSuccess {
                val stockNote = if (deductFromStock && plasticUsedKg > 0) " & deducted stock" else ""
                _events.tryEmit("Logged $quantityProduced pcs of ${component.drgNumber}$stockNote")
            }.onFailure {
                _events.tryEmit("Failed to log production: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun deleteProductionEntry(entry: ProductionEntryEntity) {
        viewModelScope.launch {
            repository.deleteProductionEntry(entry.id).onSuccess {
                _events.tryEmit("Removed production log for ${entry.drgNumber}")
            }.onFailure {
                _events.tryEmit("Could not delete entry: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun saveSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.saveSupplier(supplier).onSuccess {
                _events.tryEmit("Synced supplier \"${supplier.name.trim()}\"")
            }.onFailure {
                _events.tryEmit("Could not save supplier: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun deleteSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.deleteSupplier(supplier.id).onSuccess {
                _events.tryEmit("Deleted supplier \"${supplier.name}\"")
            }.onFailure {
                _events.tryEmit("Could not delete supplier: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun saveSupplierOrder(order: SupplierOrderEntity) {
        viewModelScope.launch {
            repository.saveSupplierOrder(order).onSuccess {
                _events.tryEmit("Synced order ${order.poNumber}")
            }.onFailure {
                _events.tryEmit("Could not save order: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun updateOrderStatus(order: SupplierOrderEntity, newStatus: String) {
        viewModelScope.launch {
            repository.updateOrderStatus(order, newStatus).onSuccess {
                val extra = if (newStatus == OrderStatus.RECEIVED && !order.stockCredited) {
                    " (+${String.format(Locale.US, "%.1f", order.quantityKg)} kg added to ${order.plasticName})"
                } else ""
                _events.tryEmit("${order.poNumber} marked $newStatus$extra")
            }.onFailure {
                _events.tryEmit("Could not update order: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun deleteSupplierOrder(order: SupplierOrderEntity) {
        viewModelScope.launch {
            repository.deleteSupplierOrder(order.id).onSuccess {
                _events.tryEmit("Deleted order ${order.poNumber}")
            }.onFailure {
                _events.tryEmit("Could not delete order: ${it.localizedMessage ?: "Sync error"}")
            }
        }
    }

    fun importExcelOrCsv(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val parsed = ExcelInterop.parseComponentsFromUri(appContext, uri)
            parsed.fold(
                onSuccess = { rows ->
                    if (rows.isEmpty()) {
                        _events.tryEmit("No valid component rows found in file")
                    } else {
                        repository.importParsedRows(rows).onSuccess { summary ->
                            _events.tryEmit(summary.message)
                        }.onFailure { err ->
                            _events.tryEmit("Cloud import failed: ${err.localizedMessage ?: "Sync error"}")
                        }
                    }
                },
                onFailure = { err ->
                    _events.tryEmit("Import failed: ${err.localizedMessage ?: "Unsupported file"}")
                }
            )
            _isBusy.value = false
        }
    }

    fun importPastedExcelText(rawText: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val parsed = ExcelInterop.parseComponentsFromText(rawText)
            parsed.fold(
                onSuccess = { rows ->
                    if (rows.isEmpty()) {
                        _events.tryEmit("No valid component rows found in pasted text")
                    } else {
                        repository.importParsedRows(rows).onSuccess { summary ->
                            _events.tryEmit(summary.message)
                            onSuccess()
                        }.onFailure { err ->
                            _events.tryEmit("Cloud import failed: ${err.localizedMessage ?: "Sync error"}")
                        }
                    }
                },
                onFailure = { err ->
                    _events.tryEmit("Paste import failed: ${err.localizedMessage ?: "Check format"}")
                }
            )
            _isBusy.value = false
        }
    }

    fun exportProductionToUri(uri: Uri, asExcel: Boolean, entries: List<ProductionEntryEntity>) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val out = appContext.contentResolver.openOutputStream(uri)
                    ?: error("Could not open export destination")
                out.use { stream ->
                    if (asExcel) {
                        ExcelInterop.writeProductionReportXlsx(stream, entries)
                    } else {
                        ExcelInterop.writeProductionReportCsv(stream, entries)
                    }
                }
            }.onSuccess {
                val fmt = if (asExcel) "Excel (.xlsx)" else "CSV"
                _events.tryEmit("Exported ${entries.size} production records as $fmt")
            }.onFailure {
                _events.tryEmit("Export failed: ${it.localizedMessage}")
            }
            _isBusy.value = false
        }
    }

    fun exportComponentsTemplateToUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val current = repository.getAllComponentsOnce().getOrElse { components.value }
                val out = appContext.contentResolver.openOutputStream(uri)
                    ?: error("Could not open destination")
                out.use { stream ->
                    ExcelInterop.writeComponentTemplateXlsx(stream, current)
                }
            }.onSuccess {
                _events.tryEmit("Saved Excel components sheet (.xlsx)")
            }.onFailure {
                _events.tryEmit("Template export failed: ${it.localizedMessage}")
            }
            _isBusy.value = false
        }
    }

    fun prepareShareableProductionReport(
        asExcel: Boolean,
        entries: List<ProductionEntryEntity>,
        onReady: (Uri, String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val ext = if (asExcel) "xlsx" else "csv"
                val mime = if (asExcel) {
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                } else {
                    "text/csv"
                }
                val fileName = "Shushil_Rubber_Production_${ShushilRepository.todayIso()}.$ext"
                val uri = ExcelInterop.createShareableFileUri(appContext, fileName) { out ->
                    if (asExcel) {
                        ExcelInterop.writeProductionReportXlsx(out, entries)
                    } else {
                        ExcelInterop.writeProductionReportCsv(out, entries)
                    }
                }
                uri to mime
            }.onSuccess { (uri, mime) ->
                onReady(uri, mime)
            }.onFailure {
                _events.tryEmit("Share failed: ${it.localizedMessage}")
            }
            _isBusy.value = false
        }
    }

    companion object {
        fun factory(applicationContext: Context, currentUserId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val dbId = applicationContext.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    val repo = ShushilRepository(db = db, auth = Firebase.auth)
                    ShushilViewModel(
                        appContext = applicationContext,
                        repository = repo,
                        currentUserId = currentUserId
                    )
                }
            }
    }
}
