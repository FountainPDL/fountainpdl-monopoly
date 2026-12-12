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

    companion object {
        /** Nigerian naira. U+20A6 is the naira sign. */
        val NAIRA = Currency(symbol = "\u20A6", code = "NGN")
    }
}
