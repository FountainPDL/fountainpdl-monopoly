package com.fountainpdl.monopoly.engine

import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class DiceRoll(val a: Int, val b: Int) {
    val total: Int get() = a + b
    val isDouble: Boolean get() = a == b
}

class Dice(seed: Long) {
    private val rng = Random(seed)
    fun roll(): DiceRoll = DiceRoll(rng.nextInt(1, 7), rng.nextInt(1, 7))
}
