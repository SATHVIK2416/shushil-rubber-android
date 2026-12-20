package com.example

import com.example.data.*
import org.junit.Assert.*
import org.junit.Test

class OperationsTest {
    private val day = "2026-09-18"
    private val stock = listOf(
        PlasticMaterialEntity(id = "a", name = "PP", openingKg = 10.0, stockKg = 10.0,
            minThresholdKg = 5.0, unitCostPerKg = 100.0),
        PlasticMaterialEntity(id = "b", name = "Nylon", openingKg = 50.0, stockKg = 50.0,
            minThresholdKg = 0.0, unitCostPerKg = 200.0))
    private val part = ComponentEntity(id = "p", drgNumber = "4401", unitWeightGrams = 50.0,
        plasticComboSpec = "a|PP|60;b|Nylon|40")
    private val plan = WorkPlan(day, part.id, 1000)
    private val run = ProductionEntryEntity(dateIso = day, componentId = part.id, machineId = "P1",
        operatorName = "Ana", quantityProduced = 210, quantityRejected = 10, plasticUsedKg = 10.5)

    @Test fun rejectsDoNotFulfilGoodPieceTargets() {
        assertEquals(800, Operations.remaining(plan, listOf(run, run.copy(dateIso = "2026-09-17"))))
        assertEquals(0, Operations.remaining(plan, List(6) { run }))
    }

    @Test fun forecastNetsOpenOrdersAndReserveOnce() {
        val order = SupplierOrderEntity(plasticId = "a", expectedDateIso = day, quantityKg = 4.0)
        val orders = listOf(order, order.copy(status = OrderStatus.RECEIVED), order.copy(stockCredited = true),
            order.copy(status = OrderStatus.DELAYED), order.copy(expectedDateIso = "2026-10-01"))
        val forecast = Operations.forecast(day, listOf(plan, plan.copy(date = "2026-09-19")),
            listOf(part), stock, orders, listOf(run))
        val need = forecast.needs.first()
        assertEquals(24.0, need.kg, 1e-8)
        assertEquals(15.0, need.purchase, 1e-8)
        assertEquals(0.0, forecast.needs.last().purchase, 1e-8)
    }

    @Test fun lowStockWithoutTargetsStillCreatesSuggestions() {
        val low = stock.first().copy(consumedKg = 9.0, stockKg = 1.0)
        val result = Operations.forecast(day, emptyList(), emptyList(), listOf(low), emptyList(), emptyList())
        assertEquals(4.0, result.needs.single().purchase, 0.0)
    }

    @Test fun pricesAreWeightedAndIncompleteMixIsFlagged() {
        assertEquals(8.5, Operations.unitCost(part, stock, 1.5)!!, 1e-8)
        assertNull(Operations.unitCost(part, stock.take(1), 1.5))
        assertEquals(listOf("4401"), Operations.forecast(day, listOf(plan), listOf(part),
            stock.take(1), emptyList(), emptyList()).incomplete)
    }

    @Test fun scrapEstimateUsesEachRunAndRateIsWeighted() {
        val rows = listOf(run, run.copy(machineId = "P2", operatorName = " ana ",
            quantityProduced = 290, quantityRejected = 0, plasticUsedKg = 50.0))
        val result = Operations.grouped(rows, false).single().second
        assertEquals(490L, result.good)
        assertEquals(0.5, result.scrap, 1e-9)
        assertEquals(2.0, result.rejectRate, 1e-9)
        assertEquals("P2", Operations.grouped(rows, true).first().first)
    }
}
