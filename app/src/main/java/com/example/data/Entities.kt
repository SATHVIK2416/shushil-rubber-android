package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

data class PlasticComboItem(
    val plasticId: String = "",
    val plasticName: String = "",
    val ratioPercent: Double = 100.0
)

object PlasticComboCodec {
    fun encode(items: List<PlasticComboItem>): String {
        return items.joinToString(separator = ";") { item ->
            val safeId = item.plasticId.replace("|", "_").replace(";", "_")
            val safeName = item.plasticName.replace("|", "/").replace(";", ",")
            "$safeId|$safeName|${String.format(Locale.US, "%.2f", item.ratioPercent)}"
        }
    }

    fun decode(raw: String): List<PlasticComboItem> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { token ->
            val parts = token.split("|")
            if (parts.size >= 3) {
                val id = parts[0].trim()
                val name = parts[1].trim()
                val pct = parts[2].toDoubleOrNull() ?: 100.0
                if (name.isNotEmpty()) PlasticComboItem(id, name, pct) else null
            } else if (parts.size == 1 && parts[0].isNotBlank()) {
                PlasticComboItem("", parts[0].trim(), 100.0)
            } else null
        }
    }

    fun formatSummary(raw: String): String {
        val items = decode(raw)
        if (items.isEmpty()) return "Unassigned"
        if (items.size == 1) return items.first().plasticName
        return items.joinToString(" + ") { item ->
            val pctText = if (item.ratioPercent % 1.0 == 0.0) {
                "${item.ratioPercent.toInt()}%"
            } else {
                String.format(Locale.US, "%.1f%%", item.ratioPercent)
            }
            "$pctText ${item.plasticName}"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PlasticMaterialEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val code: String = "",
    val category: String = "Thermoplastic",
    val colorName: String = "Natural",
    val openingKg: Double = 0.0,
    val purchasedKg: Double = 0.0,
    val consumedKg: Double = 0.0,
    val stockKg: Double = 0.0, // Remaining (kg) = max(0, opening + purchased - consumed)
    val minThresholdKg: Double = 25.0,
    val unitCostPerKg: Double = 0.0,
    val preferredSupplier: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ComponentEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val drgNumber: String = "",
    val revision: String = "Rev 01",
    val sizeSpec: String = "",
    val toleranceSpec: String = "±0.10 mm",
    val unitWeightGrams: Double = 0.0, // Stored in grams; kg/pc = unitWeightGrams / 1000.0
    val plasticComboSpec: String = "",
    val drawingUri: String? = null,
    val drawingNotes: String = "",
    val targetDailyQty: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val weightKgPerPiece: Double
        get() = unitWeightGrams / 1000.0

    @get:Exclude
    val plasticComboItems: List<PlasticComboItem>
        get() = PlasticComboCodec.decode(plasticComboSpec)

    @get:Exclude
    val plasticComboSummary: String
        get() = PlasticComboCodec.formatSummary(plasticComboSpec)

    fun kgPerPieceFor(item: PlasticComboItem): Double {
        if (unitWeightGrams <= 0.0) return 0.0
        val totalRatio = plasticComboItems.sumOf { it.ratioPercent }.takeIf { it > 0.0 } ?: 100.0
        return weightKgPerPiece * (item.ratioPercent / totalRatio)
    }
}

@Keep
@IgnoreExtraProperties
data class ProductionEntryEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val shift: String = "Morning",
    val machineId: String = "",
    val operatorName: String = "",
    val componentId: String = "",
    val componentName: String = "",
    val drgNumber: String = "",
    val sizeSpec: String = "",
    val plasticComboSummary: String = "",
    val quantityProduced: Int = 0,
    val quantityRejected: Int = 0,
    val plasticUsedKg: Double = 0.0,
    val deductedFromStock: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupplierEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val gstNumber: String = "",
    val address: String = "",
    val suppliedPlastics: String = "",
    val leadTimeDays: Int = 3,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupplierOrderEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val poNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val plasticId: String = "",
    val plasticName: String = "",
    val quantityKg: Double = 0.0,
    val unitPricePerKg: Double = 0.0,
    val totalAmount: Double = 0.0,
    val orderDateIso: String = "",
    val expectedDateIso: String = "",
    val status: String = OrderStatus.PENDING,
    val stockCredited: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object OrderStatus {
    const val PENDING = "Pending"
    const val IN_TRANSIT = "In Transit"
    const val RECEIVED = "Received"
    const val DELAYED = "Delayed"
    const val CANCELLED = "Cancelled"

    val all = listOf(PENDING, IN_TRANSIT, RECEIVED, DELAYED, CANCELLED)
}

object ShiftOptions {
    val all = listOf("Morning", "Evening", "Night")
}

object PlasticCategories {
    val all = listOf(
        "Polypropylene (PP)",
        "Nylon / Polyamide",
        "ABS / GPPS",
        "Delrin / POM",
        "HDPE / LDPE",
        "PU / PTFE / Elastomer",
        "Thermoplastic"
    )
}
