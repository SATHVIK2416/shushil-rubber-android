package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportSummary(
    val componentsImported: Int,
    val componentsUpdated: Int,
    val newPlasticsSaved: Int,
    val skippedRows: Int,
    val message: String
)

class ShushilRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in to access cloud data.")
        }
        return uid
    }

    private fun plasticsCol(uid: String) =
        db.collection("users").document(uid).collection("plastics")

    private fun componentsCol(uid: String) =
        db.collection("users").document(uid).collection("components")

    private fun productionCol(uid: String) =
        db.collection("users").document(uid).collection("production_entries")

    private fun suppliersCol(uid: String) =
        db.collection("users").document(uid).collection("suppliers")

    private fun ordersCol(uid: String) =
        db.collection("users").document(uid).collection("supplier_orders")

    fun observePlastics(userId: String): Flow<List<PlasticMaterialEntity>> =
        plasticsCol(userId).snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    PlasticMaterialEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.sortedBy { it.name.lowercase(Locale.US) }
        }

    fun observeComponents(userId: String): Flow<List<ComponentEntity>> =
        componentsCol(userId).snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    ComponentEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.sortedWith(
                compareBy<ComponentEntity> { it.name.lowercase(Locale.US) }
                    .thenBy { it.drgNumber.lowercase(Locale.US) }
            )
        }

    fun observeProductionEntries(userId: String): Flow<List<ProductionEntryEntity>> =
        productionCol(userId).snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    ProductionEntryEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.sortedWith(
                compareByDescending<ProductionEntryEntity> { it.dateIso }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
        }

    fun observeSuppliers(userId: String): Flow<List<SupplierEntity>> =
        suppliersCol(userId).snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    SupplierEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.sortedBy { it.name.lowercase(Locale.US) }
        }

    fun observeSupplierOrders(userId: String): Flow<List<SupplierOrderEntity>> =
        ordersCol(userId).snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    SupplierOrderEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.sortedWith(
                compareByDescending<SupplierOrderEntity> { it.orderDateIso }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
        }

    suspend fun getAllComponentsOnce(): Result<List<ComponentEntity>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/components"
        return try {
            val snap = componentsCol(uid).get().await()
            val list = snap.documents.mapNotNull {
                it.toObject(
                    ComponentEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.sortedWith(
                compareBy<ComponentEntity> { it.name.lowercase(Locale.US) }
                    .thenBy { it.drgNumber.lowercase(Locale.US) }
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    /**
     * Loads the Shushil Rubber Sheet 4401 Raw Material Stock (31 grades) & Material BOM (81 parts)
     * into the signed-in user's Firestore account if both collections are empty.
     */
    suspend fun seedShushilCatalogIfEmpty(): Result<Boolean> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val basePath = "users/$uid"
        return try {
            val existingPlastics = plasticsCol(uid).limit(1).get().await()
            val existingComponents = componentsCol(uid).limit(1).get().await()
            if (!existingPlastics.isEmpty || !existingComponents.isEmpty) {
                return Result.success(false)
            }

            val plasticIdByName = mutableMapOf<String, String>()
            val batch = db.batch()

            for (seed in ShushilInitialCatalog.rawMaterials) {
                val docId = safeDocId("mat", seed.name)
                plasticIdByName[seed.name.lowercase(Locale.US)] = docId
                val opening = seed.openingKg.coerceIn(0.0, MAX_NUMERIC)
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "name" to seed.name.trim().take(120),
                    "code" to seed.code.trim().take(40),
                    "category" to seed.category.trim().ifBlank { "Thermoplastic" }.take(60),
                    "colorName" to seed.colorName.trim().ifBlank { "Natural" }.take(60),
                    "openingKg" to opening,
                    "purchasedKg" to 0.0,
                    "consumedKg" to 0.0,
                    "stockKg" to opening,
                    "minThresholdKg" to seed.minThresholdKg.coerceIn(0.0, MAX_NUMERIC),
                    "unitCostPerKg" to 0.0,
                    "preferredSupplier" to "",
                    "notes" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(plasticsCol(uid).document(docId), payload)
            }

            for (comp in ShushilInitialCatalog.bomComponents) {
                val docId = safeDocId("drg", comp.drgNumber)
                val comboItems = comp.plastics.map { (matName, pct) ->
                    val matId = plasticIdByName[matName.lowercase(Locale.US)] ?: safeDocId("mat", matName)
                    PlasticComboItem(
                        plasticId = matId,
                        plasticName = matName,
                        ratioPercent = pct
                    )
                }
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "name" to comp.name.trim().take(160),
                    "drgNumber" to comp.drgNumber.trim().take(80),
                    "revision" to "Rev 01",
                    "sizeSpec" to comp.sizeSpec.trim().ifBlank { "Standard" }.take(160),
                    "toleranceSpec" to "±0.10 mm",
                    "unitWeightGrams" to (comp.weightKgPerPiece * 1000.0).coerceIn(0.0, MAX_NUMERIC),
                    "plasticComboSpec" to PlasticComboCodec.encode(comboItems).take(1000),
                    "drawingNotes" to comp.notes.trim().take(1000),
                    "targetDailyQty" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(componentsCol(uid).document(docId), payload)
            }

            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    private suspend fun findPlasticByName(uid: String, name: String): PlasticMaterialEntity? {
        val snap = plasticsCol(uid).get().await()
        return snap.documents.mapNotNull {
            it.toObject(PlasticMaterialEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    }

    private suspend fun findComponentByDrg(uid: String, drgNumber: String): ComponentEntity? {
        val snap = componentsCol(uid).get().await()
        return snap.documents.mapNotNull {
            it.toObject(ComponentEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.firstOrNull { it.drgNumber.equals(drgNumber.trim(), ignoreCase = true) }
    }

    /**
     * Ensures a plastic type is saved in cloud inventory; if it already exists by name, returns it.
     * Otherwise creates a new saved plastic record and returns it.
     */
    suspend fun ensurePlasticSaved(
        name: String,
        category: String = "Thermoplastic",
        code: String = "",
        colorName: String = "Natural",
        initialStockKg: Double = 0.0,
        minThresholdKg: Double = 25.0,
        unitCostPerKg: Double = 0.0,
        preferredSupplier: String = "",
        notes: String = ""
    ): Result<Pair<PlasticMaterialEntity, Boolean>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val cleanName = name.trim().take(120)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Plastic type name cannot be empty"))
        }
        val path = "users/$uid/plastics"
        return try {
            val existing = findPlasticByName(uid, cleanName)
            if (existing != null) return Result.success(existing to false)

            val generatedCode = code.trim().ifBlank {
                "PL-" + cleanName.uppercase(Locale.US)
                    .replace(Regex("[^A-Z0-9]"), "")
                    .take(6)
                    .ifEmpty { "MAT" }
            }.take(40)
            val opening = initialStockKg.coerceIn(0.0, MAX_NUMERIC)
            val docRef = plasticsCol(uid).document()
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "code" to generatedCode,
                "category" to category.trim().ifBlank { "Thermoplastic" }.take(60),
                "colorName" to colorName.trim().ifBlank { "Natural" }.take(60),
                "openingKg" to opening,
                "purchasedKg" to 0.0,
                "consumedKg" to 0.0,
                "stockKg" to opening,
                "minThresholdKg" to minThresholdKg.coerceIn(0.0, MAX_NUMERIC),
                "unitCostPerKg" to unitCostPerKg.coerceIn(0.0, MAX_NUMERIC),
                "preferredSupplier" to preferredSupplier.trim().take(120),
                "notes" to notes.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = PlasticMaterialEntity(
                id = docRef.id,
                userId = uid,
                name = cleanName,
                code = generatedCode,
                category = category.trim().ifBlank { "Thermoplastic" }.take(60),
                colorName = colorName.trim().ifBlank { "Natural" }.take(60),
                openingKg = opening,
                purchasedKg = 0.0,
                consumedKg = 0.0,
                stockKg = opening,
                minThresholdKg = minThresholdKg.coerceIn(0.0, MAX_NUMERIC),
                unitCostPerKg = unitCostPerKg.coerceIn(0.0, MAX_NUMERIC),
                preferredSupplier = preferredSupplier.trim().take(120),
                notes = notes.trim().take(500)
            )
            Result.success(created to true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun savePlastic(material: PlasticMaterialEntity): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val cleanName = material.name.trim().take(120)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Plastic name is required"))
        }
        val opening = material.openingKg.coerceIn(0.0, MAX_NUMERIC)
        val purchased = material.purchasedKg.coerceIn(0.0, MAX_NUMERIC)
        val consumed = material.consumedKg.coerceIn(0.0, MAX_NUMERIC)
        val remaining = (opening + purchased - consumed).coerceIn(0.0, MAX_NUMERIC)
        val cleanCode = material.code.trim().ifBlank {
            "PL-" + cleanName.uppercase(Locale.US)
                .replace(Regex("[^A-Z0-9]"), "")
                .take(6)
                .ifEmpty { "MAT" }
        }.take(40)

        val targetId = material.id.ifBlank {
            runCatching { findPlasticByName(uid, cleanName)?.id }.getOrNull().orEmpty()
        }
        val isUpdate = targetId.isNotBlank()
        val path = if (isUpdate) "users/$uid/plastics/$targetId" else "users/$uid/plastics"

        return try {
            if (isUpdate) {
                val updates = mapOf<String, Any>(
                    "name" to cleanName,
                    "code" to cleanCode,
                    "category" to material.category.trim().ifBlank { "Thermoplastic" }.take(60),
                    "colorName" to material.colorName.trim().ifBlank { "Natural" }.take(60),
                    "openingKg" to opening,
                    "purchasedKg" to purchased,
                    "consumedKg" to consumed,
                    "stockKg" to remaining,
                    "minThresholdKg" to material.minThresholdKg.coerceIn(0.0, MAX_NUMERIC),
                    "unitCostPerKg" to material.unitCostPerKg.coerceIn(0.0, MAX_NUMERIC),
                    "preferredSupplier" to material.preferredSupplier.trim().take(120),
                    "notes" to material.notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                require(material.id.isNotBlank()) { "Material already exists. Edit it in Plastics." }
                val ref = plasticsCol(uid).document(targetId)
                db.runTransaction { tx ->
                    val current = tx.get(ref)
                    require(current.exists() && current.getTimestamp("updatedAt") == material.updatedAt) {
                        "Inventory changed. Reopen the material and retry."
                    }
                    tx.update(ref, updates)
                    Unit
                }.await()
                Result.success(targetId)
            } else {
                val docRef = plasticsCol(uid).document()
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "name" to cleanName,
                    "code" to cleanCode,
                    "category" to material.category.trim().ifBlank { "Thermoplastic" }.take(60),
                    "colorName" to material.colorName.trim().ifBlank { "Natural" }.take(60),
                    "openingKg" to opening,
                    "purchasedKg" to purchased,
                    "consumedKg" to consumed,
                    "stockKg" to remaining,
                    "minThresholdKg" to material.minThresholdKg.coerceIn(0.0, MAX_NUMERIC),
                    "unitCostPerKg" to material.unitCostPerKg.coerceIn(0.0, MAX_NUMERIC),
                    "preferredSupplier" to material.preferredSupplier.trim().take(120),
                    "notes" to material.notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e,
                if (isUpdate) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    // Firestore requires all reads before the first write, including multi-resin runs.
    private fun Transaction.adjustMaterials(uid: String, changes: Map<String, Double>) {
        val balances = changes.map { (id, delta) ->
            val ref = plasticsCol(uid).document(id)
            val material = get(ref).toObject(PlasticMaterialEntity::class.java)
                ?: error("Material missing. Check the part or order and try again.")
            ref to StockMath.adjust(material.openingKg, material.purchasedKg, material.consumedKg, delta)
        }
        for ((ref, balance) in balances) {
            update(ref, mapOf(
                "purchasedKg" to balance.purchased,
                "consumedKg" to balance.consumed,
                "stockKg" to balance.stock,
                "updatedAt" to FieldValue.serverTimestamp()
            ))
        }
    }

    suspend fun adjustPlasticStock(plasticId: String, deltaKg: Double): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        if (plasticId.isBlank() || deltaKg == 0.0) return Result.success(Unit)
        val path = "users/$uid/plastics/$plasticId"
        return try {
            db.runTransaction { tx ->
                tx.adjustMaterials(uid, mapOf(plasticId to deltaKg))
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlastic(material: PlasticMaterialEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        if (material.id.isBlank()) return Result.success(Unit)
        val path = "users/$uid/plastics/${material.id}"
        return try {
            plasticsCol(uid).document(material.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveComponent(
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
    ): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val cleanName = name.trim().take(160)
        val cleanDrg = drgNumber.trim().take(80)
        val cleanSize = sizeSpec.trim().ifBlank { "Standard" }.take(160)
        if (cleanName.isEmpty() || cleanDrg.isEmpty()) {
            return Result.failure(IllegalArgumentException("Component name and DRG number are required"))
        }

        val resolvedCombo = comboItems.map { item ->
            if (item.plasticId.isNotBlank()) {
                item
            } else {
                val saved = ensurePlasticSaved(item.plasticName).getOrNull()?.first
                if (saved != null) item.copy(plasticId = saved.id, plasticName = saved.name) else item
            }
        }

        val existingByDrg = runCatching { findComponentByDrg(uid, cleanDrg) }.getOrNull()
        val targetId = when {
            id.isNotBlank() -> id
            existingByDrg != null -> existingByDrg.id
            else -> ""
        }
        val isUpdate = targetId.isNotBlank()
        val path = if (isUpdate) "users/$uid/components/$targetId" else "users/$uid/components"

        return try {
            val ref = if (isUpdate) componentsCol(uid).document(targetId) else componentsCol(uid).document()
            val batch = db.batch()
            val cleanDrawingUri = when {
                drawingUri == null -> {
                    if (isUpdate) {
                        batch.delete(drawingRef(uid, ref.id))
                    }
                    null
                }
                drawingUri.startsWith("pending:") -> {
                    val blob = com.google.firebase.firestore.Blob.fromBytes(drawings.image(drawingUri))
                    batch.set(drawingRef(uid, ref.id), mapOf("image" to blob))
                    "cloud:" + drawingUri.removePrefix("pending:")
                }
                else -> drawingUri.take(500)
            }
            if (isUpdate) {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "drgNumber" to cleanDrg,
                    "revision" to revision.trim().ifBlank { "Rev 01" }.take(30),
                    "sizeSpec" to cleanSize,
                    "toleranceSpec" to toleranceSpec.trim().ifBlank { "±0.10 mm" }.take(60),
                    "unitWeightGrams" to unitWeightGrams.coerceIn(0.0, MAX_NUMERIC),
                    "plasticComboSpec" to PlasticComboCodec.encode(resolvedCombo).take(1000),
                    "drawingNotes" to drawingNotes.trim().take(1000),
                    "targetDailyQty" to targetDailyQty.coerceIn(0, MAX_INT),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanDrawingUri != null) {
                    updates["drawingUri"] = cleanDrawingUri
                } else {
                    updates["drawingUri"] = FieldValue.delete()
                }
                batch.update(ref, updates).commit().await()
                Result.success(targetId)
            } else {
                val docRef = ref
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to cleanName,
                    "drgNumber" to cleanDrg,
                    "revision" to revision.trim().ifBlank { "Rev 01" }.take(30),
                    "sizeSpec" to cleanSize,
                    "toleranceSpec" to toleranceSpec.trim().ifBlank { "±0.10 mm" }.take(60),
                    "unitWeightGrams" to unitWeightGrams.coerceIn(0.0, MAX_NUMERIC),
                    "plasticComboSpec" to PlasticComboCodec.encode(resolvedCombo).take(1000),
                    "drawingNotes" to drawingNotes.trim().take(1000),
                    "targetDailyQty" to targetDailyQty.coerceIn(0, MAX_INT),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanDrawingUri != null) {
                    payload["drawingUri"] = cleanDrawingUri
                }
                batch.set(docRef, payload).commit().await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e,
                if (isUpdate) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun deleteComponent(componentId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        if (componentId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/components/$componentId"
        return try {
            db.batch().delete(componentsCol(uid).document(componentId))
                .delete(drawingRef(uid, componentId)).commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordProduction(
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
    ): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/production_entries"
        return try {
            val docRef = productionCol(uid).document()
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "dateIso" to dateIso.trim().ifBlank { todayIso() }.take(20),
                "shift" to shift.trim().ifBlank { "Morning" }.take(30),
                "machineId" to machineId.trim().take(60),
                "operatorName" to operatorName.trim().take(100),
                "componentId" to component.id.take(128),
                "componentName" to component.name.trim().ifBlank { "Component" }.take(160),
                "drgNumber" to component.drgNumber.trim().ifBlank { "DRG" }.take(80),
                "sizeSpec" to component.sizeSpec.trim().take(160),
                "plasticComboSummary" to component.plasticComboSummary.take(500),
                "quantityProduced" to quantityProduced.coerceIn(0, MAX_INT),
                "quantityRejected" to quantityRejected.coerceIn(0, MAX_INT),
                "plasticUsedKg" to plasticUsedKg.coerceIn(0.0, MAX_NUMERIC),
                "deductedFromStock" to deductFromStock,
                "notes" to notes.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            require(quantityProduced in 1..MAX_INT && quantityRejected in 0..quantityProduced)
            require(plasticUsedKg in 0.0..MAX_NUMERIC)
            if (deductFromStock) {
                val combo = component.plasticComboItems
                val shares = StockMath.split(plasticUsedKg, combo.map { it.ratioPercent })
                val changes = mutableMapOf<String, Double>()
                for ((item, share) in combo.zip(shares)) {
                    val id = item.plasticId.takeIf { it.isNotBlank() }
                        ?: findPlasticByName(uid, item.plasticName)?.id
                        ?: error("Missing material: ${item.plasticName}")
                    changes[id] = (changes[id] ?: 0.0) - share
                }
                db.runTransaction { tx ->
                    tx.adjustMaterials(uid, changes)
                    tx.set(docRef, payload)
                    Unit
                }.await()
            } else {
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProductionEntry(entryId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        if (entryId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/production_entries/$entryId"
        return try {
            productionCol(uid).document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSupplier(supplier: SupplierEntity): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val cleanName = supplier.name.trim().take(160)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Supplier name is required"))
        }
        val isUpdate = supplier.id.isNotBlank()
        val path = if (isUpdate) "users/$uid/suppliers/${supplier.id}" else "users/$uid/suppliers"
        return try {
            if (isUpdate) {
                val updates = mapOf<String, Any>(
                    "name" to cleanName,
                    "contactPerson" to supplier.contactPerson.trim().take(120),
                    "phone" to supplier.phone.trim().take(40),
                    "email" to supplier.email.trim().take(120),
                    "gstNumber" to supplier.gstNumber.trim().take(40),
                    "address" to supplier.address.trim().take(300),
                    "suppliedPlastics" to supplier.suppliedPlastics.trim().take(300),
                    "leadTimeDays" to supplier.leadTimeDays.coerceIn(0, 3650),
                    "notes" to supplier.notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                suppliersCol(uid).document(supplier.id).update(updates).await()
                Result.success(supplier.id)
            } else {
                val docRef = suppliersCol(uid).document()
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "name" to cleanName,
                    "contactPerson" to supplier.contactPerson.trim().take(120),
                    "phone" to supplier.phone.trim().take(40),
                    "email" to supplier.email.trim().take(120),
                    "gstNumber" to supplier.gstNumber.trim().take(40),
                    "address" to supplier.address.trim().take(300),
                    "suppliedPlastics" to supplier.suppliedPlastics.trim().take(300),
                    "leadTimeDays" to supplier.leadTimeDays.coerceIn(0, 3650),
                    "notes" to supplier.notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e,
                if (isUpdate) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        if (supplierId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/suppliers/$supplierId"
        return try {
            suppliersCol(uid).document(supplierId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSupplierOrder(order: SupplierOrderEntity): Result<String> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val safeQty = order.quantityKg.coerceIn(0.001, MAX_NUMERIC)
        val safeRate = order.unitPricePerKg.coerceIn(0.0, MAX_NUMERIC)
        val total = (if (order.totalAmount > 0.0) order.totalAmount else safeQty * safeRate)
            .coerceIn(0.0, 1_000_000_000.0)
        val safeStatus = if (order.status in OrderStatus.all) order.status else OrderStatus.PENDING
        val isUpdate = order.id.isNotBlank()
        val path = if (isUpdate) "users/$uid/supplier_orders/${order.id}" else "users/$uid/supplier_orders"

        return try {
            require(order.quantityKg in 0.001..MAX_NUMERIC) { "Enter a valid order weight." }
            val normalized = order.copy(
                userId = uid,
                poNumber = order.poNumber.trim().ifBlank { defaultPoNumber() }.take(60),
                supplierId = order.supplierId.take(128),
                supplierName = order.supplierName.trim().ifBlank { "Supplier" }.take(160),
                plasticName = order.plasticName.trim().take(120),
                quantityKg = safeQty, unitPricePerKg = safeRate, totalAmount = total,
                orderDateIso = order.orderDateIso.trim().ifBlank { todayIso() }.take(20),
                expectedDateIso = order.expectedDateIso.trim().ifBlank { todayIso() }.take(20),
                notes = order.notes.trim().take(500), status = safeStatus
            )
            Result.success(commitOrder(uid, normalized, statusOnly = false))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(
                e,
                if (isUpdate) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(order: SupplierOrderEntity, newStatus: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        if (order.id.isBlank()) return Result.success(Unit)
        val safeStatus = if (newStatus in OrderStatus.all) newStatus else OrderStatus.PENDING
        val path = "users/$uid/supplier_orders/${order.id}"
        return try {
            commitOrder(uid, order.copy(status = safeStatus), statusOnly = true)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun commitOrder(uid: String, requested: SupplierOrderEntity, statusOnly: Boolean): String {
        val creating = requested.id.isBlank()
        val ref = if (creating) ordersCol(uid).document() else ordersCol(uid).document(requested.id)
        val receiving = requested.status == OrderStatus.RECEIVED
        // Name-only orders are supported. Resolve the query outside the retryable transaction.
        val byName = if (receiving && requested.plasticId.isBlank()) {
            findPlasticByName(uid, requested.plasticName)
        } else null
        db.runTransaction { tx ->
            val previous = if (creating) null else
                tx.get(ref).toObject(SupplierOrderEntity::class.java) ?: error("Order no longer exists.")
            if (previous != null) {
                require(previous.updatedAt == requested.updatedAt) { "Order changed. Reopen it and retry." }
            }
            val order = if (statusOnly) requireNotNull(previous).copy(status = requested.status) else requested
            val credited = previous?.stockCredited == true
            if (previous != null && credited) {
                require(previous.quantityKg == order.quantityKg && previous.plasticId == order.plasticId &&
                    previous.plasticName == order.plasticName && previous.status == order.status) {
                    "Received stock is locked. Use a stock adjustment for corrections."
                }
            }
            var materialId = order.plasticId
            val receipt = StockMath.receiptKg(receiving, credited, order.quantityKg)
            if (receipt > 0.0) {
                require(order.plasticName.isNotBlank())
                if (materialId.isBlank()) {
                    require(order.plasticName == requested.plasticName)
                    materialId = byName?.id.orEmpty()
                }
                if (materialId.isBlank()) {
                    val material = plasticsCol(uid).document(safeDocId("mat", order.plasticName))
                    val existing = tx.get(material).toObject(PlasticMaterialEntity::class.java)
                    if (existing == null) {
                        tx.set(material, PlasticMaterialEntity(
                            userId = uid, name = order.plasticName, code = material.id.take(40),
                            purchasedKg = receipt, stockKg = receipt,
                            unitCostPerKg = order.unitPricePerKg, preferredSupplier = order.supplierName.take(120)
                        ))
                    } else {
                        require(existing.name.equals(order.plasticName, ignoreCase = true)) {
                            "Select an existing material or add it in Plastics first."
                        }
                        tx.adjustMaterials(uid, mapOf(material.id to receipt))
                    }
                    materialId = material.id
                } else {
                    tx.adjustMaterials(uid, mapOf(materialId to receipt))
                }
            }
            tx.set(ref, order.copy(
                userId = uid, plasticId = materialId, stockCredited = credited || receiving,
                createdAt = previous?.createdAt, updatedAt = null
            ))
            Unit
        }.await()
        return ref.id
    }

    suspend fun deleteSupplierOrder(orderId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        if (orderId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/supplier_orders/$orderId"
        return try {
            ordersCol(uid).document(orderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun importParsedRows(rows: List<ImportedComponentRow>): Result<ImportSummary> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val basePath = "users/$uid/components"
        return try {
            var imported = 0
            var updated = 0
            var newPlastics = 0
            var skipped = 0

            val existingPlastics = plasticsCol(uid).get().await().documents.mapNotNull {
                it.toObject(PlasticMaterialEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.associateBy { it.name.lowercase(Locale.US) }.toMutableMap()

            val existingComponents = componentsCol(uid).get().await().documents.mapNotNull {
                it.toObject(ComponentEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.associateBy { it.drgNumber.lowercase(Locale.US) }.toMutableMap()

            for (row in rows) {
                if (row.name.isBlank() && row.drgNumber.isBlank()) {
                    skipped++
                    continue
                }
                val effectiveDrg = row.drgNumber.ifBlank {
                    "DRG-${row.name.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(8)}-${imported + updated + 1}"
                }.take(80)
                val effectiveName = row.name.ifBlank { effectiveDrg }.take(160)

                val comboItems = mutableListOf<PlasticComboItem>()
                for (parsedPlastic in row.plastics) {
                    val key = parsedPlastic.name.trim().lowercase(Locale.US)
                    val existingMat = existingPlastics[key]
                    val resolvedMat = if (existingMat != null) {
                        existingMat
                    } else {
                        val createdPair = ensurePlasticSaved(parsedPlastic.name).getOrThrow()
                        if (createdPair.second) newPlastics++
                        existingPlastics[key] = createdPair.first
                        createdPair.first
                    }
                    comboItems.add(
                        PlasticComboItem(
                            plasticId = resolvedMat.id,
                            plasticName = resolvedMat.name,
                            ratioPercent = parsedPlastic.ratioPercent
                        )
                    )
                }

                val existing = existingComponents[effectiveDrg.lowercase(Locale.US)]
                val savedId = saveComponent(
                    id = existing?.id.orEmpty(),
                    name = effectiveName,
                    drgNumber = effectiveDrg,
                    revision = row.revision.ifBlank { existing?.revision ?: "Rev 01" },
                    sizeSpec = row.sizeSpec.ifBlank { existing?.sizeSpec ?: "Standard" },
                    toleranceSpec = row.toleranceSpec.ifBlank { existing?.toleranceSpec ?: "±0.10 mm" },
                    unitWeightGrams = if (row.unitWeightGrams > 0.0) row.unitWeightGrams else (existing?.unitWeightGrams ?: 0.0),
                    comboItems = if (comboItems.isNotEmpty()) comboItems else (existing?.plasticComboItems ?: emptyList()),
                    drawingUri = existing?.drawingUri,
                    drawingNotes = row.drawingNotes.ifBlank { existing?.drawingNotes ?: "" },
                    targetDailyQty = if (row.targetDailyQty > 0) row.targetDailyQty else (existing?.targetDailyQty ?: 0)
                ).getOrThrow()

                if (existing != null) {
                    updated++
                } else {
                    imported++
                    existingComponents[effectiveDrg.lowercase(Locale.US)] = ComponentEntity(
                        id = savedId,
                        userId = uid,
                        name = effectiveName,
                        drgNumber = effectiveDrg
                    )
                }
            }

            val summaryText = buildString {
                append("Synced $imported new")
                if (updated > 0) append(", updated $updated")
                if (newPlastics > 0) append(", saved $newPlastics plastic types")
                if (skipped > 0) append(" ($skipped skipped)")
            }
            Result.success(ImportSummary(imported, updated, newPlastics, skipped, summaryText))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    private val drawings = Drawings()

    suspend fun stageDrawing(context: Context, sourceUri: Uri) = drawings.stage(context, sourceUri)

    private fun drawingRef(uid: String, part: String) =
        db.collection("users").document(uid).collection("drawings").document(part)

    companion object {
        private const val MAX_NUMERIC = 10_000_000.0
        private const val MAX_INT = 10_000_000

        fun safeDocId(prefix: String, raw: String): String {
            val slug = raw.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "item" }
            return "${prefix}_$slug".take(120)
        }

        fun todayIso(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun defaultPoNumber(): String {
            val stamp = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
            val suffix = (System.currentTimeMillis() % 900 + 100).toInt()
            return "PO-SR-$stamp-$suffix"
        }
    }
}
