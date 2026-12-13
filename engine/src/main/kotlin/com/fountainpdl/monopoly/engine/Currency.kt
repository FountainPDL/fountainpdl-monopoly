package com.fountainpdl.monopoly.engine

import java.util.Locale
import kotlinx.serialization.Serializable

/** Game money is stored as plain Int units; Currency only controls display. */
@Serializable
data class Currency(val symbol: String, val code: String, val displayScale: Int = 1) {
    fun format(amount: Int): String {
        val value = amount.toLong() * displayScale
        val sign = if (value < 0) "-" else ""
        return sign + symbol + String.format(Locale.US, "%,d", kotlin.math.abs(value))
    }

    /** Short form for tight spaces such as board tiles: 60000 -> "N60K", 1500000 -> "N1.5M". */
    fun formatCompact(amount: Int): String {
        val value = kotlin.math.abs(amount.toLong() * displayScale)
        val sign = if (amount < 0) "-" else ""
        fun trim(x: Double): String = String.format(Locale.US, "%.1f", x).removeSuffix(".0")
        val body = when {
            value >= 1_000_000L -> trim(value / 1_000_000.0) + "M"
            value >= 1_000L -> trim(value / 1_000.0) + "K"
            else -> value.toString()
        }
        return sign + symbol + body
    }

    companion object {
        /** Nigerian naira. U+20A6 is the naira sign. */
        val NAIRA = Currency(symbol = "\u20A6", code = "NGN")
    }
}
