package com.fountainpdl.monopoly.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiceTest {
    @Test fun sameSeedSameRolls() {
        val a = Dice(42); val b = Dice(42)
        repeat(100) { assertEquals(a.roll(), b.roll()) }
    }
    @Test fun rollsStayInRange() {
        val d = Dice(7)
        repeat(1000) { val r = d.roll(); assertTrue(r.a in 1..6 && r.b in 1..6) }
    }
}
