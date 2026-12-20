package com.example.data

import java.math.BigDecimal

internal object StockMath {
    const val LIMIT = 10_000_000.0

    fun usageText(grams: Double, quantity: Int): String {
        if (quantity <= 0 || !grams.isFinite() || grams <= 0) return ""
        return BigDecimal.valueOf(grams).multiply(BigDecimal.valueOf(quantity.toLong()))
            .movePointLeft(3).stripTrailingZeros().toPlainString()
    }

    fun split(kg: Double, ratios: List<Double>): List<Double> {
        require(kg in 0.0..LIMIT && kg > 0) { "Enter the weight used in kg." }
        val total = ratios.sum()
        require(total.isFinite() && total > 0 && ratios.all { it > 0 }) {
            "Set a valid material mix for this part before deducting stock."
        }
        return ratios.map { kg * (it / total) }
    }

    // Use the flag read inside the transaction, never the one held by the editor.
    fun receiptKg(receiving: Boolean, alreadyCredited: Boolean, quantityKg: Double): Double {
        if (!receiving || alreadyCredited) return 0.0
        require(quantityKg in 0.001..LIMIT) { "Enter a valid order weight." }
        return quantityKg
    }

    data class Balance(val purchased: Double, val consumed: Double, val stock: Double)

    fun adjust(opening: Double, purchased: Double, consumed: Double, delta: Double): Balance {
        val received = purchased + delta.coerceAtLeast(0.0)
        val used = consumed + (-delta).coerceAtLeast(0.0)
        val remaining = (opening + received - used).coerceAtLeast(0.0)
        require(listOf(received, used, remaining).all { it in 0.0..LIMIT }) {
            "Stock adjustment exceeds the inventory limit."
        }
        return Balance(received, used, remaining)
    }
}
