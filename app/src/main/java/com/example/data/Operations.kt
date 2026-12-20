package com.example.data

import java.util.Locale
import kotlin.math.ceil

data class WorkPlan(val date: String = "", val componentId: String = "", val quantity: Int = 0) {
    fun key() = "${date}_$componentId"
}

data class MaterialNeed(val material: PlasticMaterialEntity, val kg: Double, val incoming: Double) {
    val purchase: Double get() {
        val balance = material.openingKg + material.purchasedKg - material.consumedKg
        val short = kg + material.minThresholdKg - minOf(balance, material.stockKg) - incoming
        return ceil((short - 1e-9).coerceAtLeast(0.0) * 1000) / 1000
    }
}

data class Forecast(val needs: List<MaterialNeed>, val incomplete: List<String>)
data class Output(val pieces: Long, val rejected: Long, val used: Double, val scrap: Double) {
    val good get() = pieces - rejected
    val rejectRate get() = if (pieces == 0L) 0.0 else rejected * 100.0 / pieces
}

object Operations {
    fun output(rows: List<ProductionEntryEntity>) = Output(
        rows.sumOf { it.quantityProduced.toLong() },
        rows.sumOf { it.quantityRejected.toLong() },
        rows.sumOf { it.plasticUsedKg },
        rows.sumOf { if (it.quantityProduced > 0) it.plasticUsedKg * it.quantityRejected / it.quantityProduced else 0.0 }
    )

    fun grouped(rows: List<ProductionEntryEntity>, byMachine: Boolean) =
        rows.groupBy {
            (if (byMachine) it.machineId else it.operatorName).trim()
                .uppercase(Locale.ROOT).ifEmpty { "UNASSIGNED" }
        }.mapValues { output(it.value) }.toList().sortedByDescending { it.second.good }

    fun remaining(plan: WorkPlan, runs: List<ProductionEntryEntity>): Int {
        val good = output(runs.filter { it.componentId == plan.componentId && it.dateIso == plan.date }).good
        return (plan.quantity - good.coerceAtLeast(0)).coerceAtLeast(0).toInt()
    }

    private fun resolve(id: String, name: String, stock: List<PlasticMaterialEntity>) =
        stock.singleOrNull { if (id.isBlank()) it.name.equals(name.trim(), true) else it.id == id }

    fun mix(part: ComponentEntity, stock: List<PlasticMaterialEntity>): List<Pair<PlasticMaterialEntity, Double>>? {
        val items = part.plasticComboItems
        val weights = runCatching { StockMath.split(part.weightKgPerPiece, items.map { it.ratioPercent }) }
            .getOrNull() ?: return null
        return items.zip(weights).map { (item, kg) ->
            val material = resolve(item.plasticId, item.plasticName, stock) ?: return null
            material to kg
        }
    }

    fun unitCost(part: ComponentEntity, stock: List<PlasticMaterialEntity>, conversion: Double): Double? {
        val mix = mix(part, stock) ?: return null
        if (mix.any { it.first.unitCostPerKg <= 0.0 } || !conversion.isFinite() || conversion < 0) return null
        return mix.sumOf { (material, kg) -> kg * material.unitCostPerKg } + conversion
    }

    fun forecast(through: String, plans: List<WorkPlan>, parts: List<ComponentEntity>,
                 stock: List<PlasticMaterialEntity>, orders: List<SupplierOrderEntity>,
                 runs: List<ProductionEntryEntity>): Forecast {
        val demand = mutableMapOf<String, Double>()
        val missing = mutableListOf<String>()
        for (plan in plans.filter { it.date <= through }) {
            val qty = remaining(plan, runs)
            if (qty == 0) continue
            val part = parts.find { it.id == plan.componentId }
            val materials = part?.let { mix(it, stock) }
            if (materials == null) {
                missing += part?.drgNumber ?: plan.componentId
                continue
            }
            for ((material, kg) in materials) {
                demand[material.id] = (demand[material.id] ?: 0.0) + qty * kg
            }
        }
        val incoming = orders.filter {
            !it.stockCredited && it.status in listOf(OrderStatus.PENDING, OrderStatus.IN_TRANSIT) &&
                it.expectedDateIso.isNotBlank() && it.expectedDateIso <= through
        }.groupBy { resolve(it.plasticId, it.plasticName, stock)?.id }
        return Forecast(stock.map { material ->
            MaterialNeed(material, demand[material.id] ?: 0.0,
                incoming[material.id]?.sumOf { it.quantityKg } ?: 0.0)
        }.filter { it.kg > 0 || it.purchase > 0 }.sortedByDescending { it.purchase }, missing.distinct())
    }
}
