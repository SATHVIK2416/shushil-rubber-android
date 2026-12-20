package com.example

import com.example.data.StockMath
import org.junit.Assert.*
import org.junit.Test

class StockMathTest {
    @Test fun smallRunsKeepFractionalGrams() {
        assertEquals("0.000125", StockMath.usageText(0.125, 1))
        assertEquals("50", StockMath.usageText(50.0, 1000))
        assertEquals("", StockMath.usageText(0.0, 10))
        assertEquals("", StockMath.usageText(10.0, 0))
    }

    @Test fun blendUsesRelativeShares() {
        assertEquals(listOf(30.0, 20.0), StockMath.split(50.0, listOf(60.0, 40.0)))
        val shares = StockMath.split(1.7, listOf(33.33, 33.33, 33.33))
        assertEquals(1.7, shares.sum(), 1e-12)
    }

    @Test fun invalidDeductionsAreRejected() {
        for (ratios in listOf(emptyList(), listOf(0.0), listOf(-1.0, 2.0), listOf(Double.NaN))) {
            assertThrows(IllegalArgumentException::class.java) { StockMath.split(1.0, ratios) }
        }
        assertThrows(IllegalArgumentException::class.java) { StockMath.split(0.0, listOf(100.0)) }
    }

    @Test fun receiptsAndConsumptionUseSeparateTotals() {
        val after = StockMath.adjust(10.0, 4.0, 3.0, -2.0)
        assertEquals(StockMath.Balance(4.0, 5.0, 9.0), after)
        assertEquals(StockMath.Balance(10.0, 5.0, 15.0),
            StockMath.adjust(10.0, after.purchased, after.consumed, 6.0))
    }

    @Test fun onlyTheFirstReceiptCreditsInventory() {
        assertEquals(0.0, StockMath.receiptKg(false, false, 32.5), 0.0)
        assertEquals(32.5, StockMath.receiptKg(true, false, 32.5), 0.0)
        assertEquals(0.0, StockMath.receiptKg(true, true, 32.5), 0.0)
        assertThrows(IllegalArgumentException::class.java) { StockMath.receiptKg(true, false, -5.0) }
    }

    @Test fun noSilentTruncationOfLedgerTotals() {
        assertThrows(IllegalArgumentException::class.java) {
            StockMath.adjust(0.0, StockMath.LIMIT, 10.0, 1.0)
        }
    }
}
