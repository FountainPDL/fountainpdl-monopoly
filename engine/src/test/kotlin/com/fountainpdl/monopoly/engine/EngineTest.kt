package com.fountainpdl.monopoly.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EngineTest {
    private fun twoPlayers(seed: Long = 1) = GameState.create(
        listOf(Seat("A", PlayerKind.HUMAN), Seat("B", PlayerKind.HUMAN)),
        GameConfig(seed = seed),
    )

    private fun jailed(base: GameState, turns: Int = 0): GameState = base.copy(
        players = base.players.mapIndexed { i, p ->
            if (i == 0) p.copy(inJail = true, position = 10, jailTurns = turns) else p
        },
    )

    @Test fun rollMovesPlayerOntoPropertySpaces() {
        var checked = 0
        for (seed in 0L..300L) {
            val s = Engine.apply(twoPlayers(seed), Action.RollDice)
            val r = s.lastRoll!!
            assertEquals(1, s.rollCounter)
            val target = r.total % Board.SIZE
            val sp = Board.spaces[target]
            if (sp is Street || sp is Railroad || sp is Utility) {
                assertEquals(target, s.players[0].position)
                assertEquals(Phase.AWAIT_BUY_DECISION, s.phase)
                checked++
            }
        }
        assertTrue(checked > 10)
    }

    @Test fun buyingTakesCashSetsOwnerAndPassesTurn() {
        var done = false
        for (seed in 0L..300L) {
            val s = Engine.apply(twoPlayers(seed), Action.RollDice)
            if (s.phase != Phase.AWAIT_BUY_DECISION) continue
            val pos = s.players[0].position
            val price = Board.spaces[pos].purchasePrice()!!
            val b = Engine.apply(s, Action.BuyProperty)
            assertEquals(0, b.properties.getValue(pos).ownerId)
            assertEquals(1_500_000 - price, b.players[0].cash)
            if (b.phase == Phase.AWAIT_END_TURN) {
                val n = Engine.apply(b, Action.EndTurn)
                assertEquals(1, n.currentPlayerId)
                assertEquals(Phase.AWAIT_ROLL, n.phase)
            }
            done = true
            break
        }
        assertTrue(done)
    }

    @Test fun illegalActionsReturnSameState() {
        val s = twoPlayers()
        assertTrue(Engine.apply(s, Action.EndTurn) === s)
        assertTrue(Engine.apply(s, Action.BuyProperty) === s)
        assertTrue(Engine.apply(s, Action.PayJailFine) === s)
    }

    @Test fun rentIsPaidToOwner() {
        var streets = 0
        for (seed in 0L..400L) {
            val base = twoPlayers(seed)
            val owned = base.copy(properties = base.properties.mapValues { PropertyState(ownerId = 1) })
            val s = Engine.apply(owned, Action.RollDice)
            val r = s.lastRoll!!
            val sp = Board.spaces[r.total % Board.SIZE]
            val rent = when (sp) {
                is Street -> sp.rents[0] * 2
                is Railroad -> 200_000
                is Utility -> 10 * r.total * Economy.UNIT
                else -> continue
            }
            if (sp is Street) streets++
            assertEquals(1_500_000 - rent, s.players[0].cash)
            assertEquals(1_500_000 + rent, s.players[1].cash)
        }
        assertTrue(streets > 10)
    }

    @Test fun passingGoPaysSalary() {
        val base = twoPlayers(3)
        val s0 = base.copy(players = base.players.mapIndexed { i, p -> if (i == 0) p.copy(position = 38) else p })
        val s = Engine.apply(s0, Action.RollDice)
        assertTrue(s.log.any { it.contains("passing GO") })
    }

    @Test fun threeDoublesSendsToJail() {
        var found = 0
        for (seed in 0L..500L) {
            val base = twoPlayers(seed).copy(doublesCount = 2)
            val s = Engine.apply(base, Action.RollDice)
            if (s.lastRoll!!.isDouble) {
                assertTrue(s.players[0].inJail)
                assertEquals(10, s.players[0].position)
                assertEquals(Phase.AWAIT_END_TURN, s.phase)
                found++
            }
        }
        assertTrue(found > 0)
    }

    @Test fun payingJailFineFreesPlayer() {
        val s = Engine.apply(jailed(twoPlayers()), Action.PayJailFine)
        assertFalse(s.players[0].inJail)
        assertEquals(1_450_000, s.players[0].cash)
        assertEquals(Phase.AWAIT_ROLL, s.phase)
    }

    @Test fun jailCardFreesPlayer() {
        val base = jailed(twoPlayers())
        val withCard = base.copy(players = base.players.mapIndexed { i, p -> if (i == 0) p.copy(jailCards = 1) else p })
        val s = Engine.apply(withCard, Action.UseJailCard)
        assertFalse(s.players[0].inJail)
        assertEquals(0, s.players[0].jailCards)
        assertEquals(16, s.chanceDeck.size)
        assertEquals(16, s.communityDeck.size)
    }

    @Test fun thirdFailedJailRollPaysFine() {
        var found = 0
        for (seed in 0L..200L) {
            val s = Engine.apply(jailed(twoPlayers(seed), turns = 2), Action.RollDice)
            if (!s.lastRoll!!.isDouble) {
                assertTrue(s.log.any { it.contains("fine") })
                found++
            }
        }
        assertTrue(found > 0)
    }

    private fun simulate(seed: Long, steps: Int): GameState {
        val seats = List(4) { Seat("AI$it", if (it % 2 == 0) PlayerKind.AI_NORMAL else PlayerKind.AI_HARD) }
        var s = GameState.create(seats, GameConfig(seed = seed))
        repeat(steps) {
            val a = Ai.choose(s) ?: return s
            val n = Engine.apply(s, a)
            assertTrue(n !== s, "stalled on $a in ${s.phase}")
            s = n
            for (p in s.players) {
                assertTrue(p.cash >= 0, "negative cash for ${p.name}")
                assertTrue(p.position in 0 until Board.SIZE)
            }
            for ((_, st) in s.properties) {
                val o = st.ownerId
                assertTrue(o == null || (o in s.players.indices && !s.players[o].bankrupt))
            }
        }
        return s
    }

    @Test fun aiOnlyGamesRunWithoutStallsOrBrokenState() {
        for (seed in 1L..6L) {
            val end = simulate(seed, 4000)
            assertTrue(end.rollCounter > 50, "seed $seed barely progressed")
        }
    }

    @Test fun simulationIsDeterministic() {
        assertEquals(simulate(7, 1500), simulate(7, 1500))
    }

    @Test fun moveAndCardInfoIsRecordedForAnimations() {
        var cardRolls = 0
        for (seed in 0L..400L) {
            val s = Engine.apply(twoPlayers(seed), Action.RollDice)
            val r = s.lastRoll!!
            assertEquals(0, s.moveWho)
            assertEquals(0, s.moveFrom)
            assertEquals(r.total, s.moveSteps)
            val sp = Board.spaces[r.total % Board.SIZE]
            if (sp is CardSpace) {
                assertTrue(s.cardIds.isNotEmpty())
                cardRolls++
            }
            if (sp is Street) assertTrue(s.cardIds.isEmpty())
        }
        assertTrue(cardRolls > 5)
    }
}
