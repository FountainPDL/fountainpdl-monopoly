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
            var houses = 0
            var hotels = 0
            for ((_, st) in s.properties) {
                val o = st.ownerId
                assertTrue(o == null || (o in s.players.indices && !s.players[o].bankrupt))
                assertTrue(!st.mortgaged || st.houses == 0, "mortgaged property with buildings")
                if (st.houses == 5) hotels++ else houses += st.houses
            }
            assertEquals(32, houses + s.housesLeft, "house supply")
            assertEquals(12, hotels + s.hotelsLeft, "hotel supply")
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

    private fun ownAll(base: GameState, pid: Int, vararg idx: Int): GameState =
        base.copy(properties = base.properties.mapValues { (k, v) -> if (k in idx) PropertyState(ownerId = pid) else v })

    private fun withCash(base: GameState, pid: Int, cash: Int): GameState =
        base.copy(players = base.players.mapIndexed { i, p -> if (i == pid) p.copy(cash = cash) else p })

    @Test fun decliningStartsAnAuctionWonByTheHighBidder() {
        var done = false
        for (seed in 0L..300L) {
            val s = Engine.apply(twoPlayers(seed), Action.RollDice)
            if (s.phase != Phase.AWAIT_BUY_DECISION) continue
            val idx = s.players[0].position
            val a = Engine.apply(s, Action.DeclineProperty)
            assertEquals(Phase.AUCTION, a.phase)
            assertEquals(1, a.actingId)
            assertTrue(Engine.apply(a, Action.Bid(0, 10_000)) === a, "only the player whose turn it is can bid")
            assertTrue(Engine.apply(a, Action.Bid(1, 5_000)) === a, "below the minimum")
            val b = Engine.apply(a, Action.Bid(1, 10_000))
            assertEquals(0, b.actingId)
            val c = Engine.apply(b, Action.PassAuction(0))
            assertEquals(1, c.properties.getValue(idx).ownerId)
            assertEquals(1_500_000 - 10_000, c.players[1].cash)
            assertTrue(c.phase == Phase.AWAIT_END_TURN || c.phase == Phase.AWAIT_ROLL)
            done = true
            break
        }
        assertTrue(done)
    }

    @Test fun auctionWithNoBidsLeavesThePropertyWithTheBank() {
        for (seed in 0L..300L) {
            val s = Engine.apply(twoPlayers(seed), Action.RollDice)
            if (s.phase != Phase.AWAIT_BUY_DECISION) continue
            val idx = s.players[0].position
            val a = Engine.apply(s, Action.DeclineProperty)
            val b = Engine.apply(a, Action.PassAuction(1))
            assertEquals(Phase.AUCTION, b.phase)
            val c = Engine.apply(b, Action.PassAuction(0))
            assertEquals(null, c.properties.getValue(idx).ownerId)
            assertTrue(c.phase != Phase.AUCTION)
            return
        }
        assertTrue(false, "no seed landed on a property")
    }

    @Test fun buildingEvenlyHotelsAndSellingBack() {
        val base = ownAll(twoPlayers(), 0, 1, 3)
        val a = Engine.apply(base, Action.Build(1))
        assertEquals(1, a.properties.getValue(1).houses)
        assertEquals(1_500_000 - 50_000, a.players[0].cash)
        assertEquals(31, a.housesLeft)
        assertTrue(Engine.apply(a, Action.Build(1)) === a, "must build evenly")
        var s = Engine.apply(a, Action.Build(3))
        repeat(3) {
            s = Engine.apply(s, Action.Build(1))
            s = Engine.apply(s, Action.Build(3))
        }
        assertEquals(4, s.properties.getValue(1).houses)
        assertEquals(4, s.properties.getValue(3).houses)
        s = Engine.apply(s, Action.Build(1))
        assertEquals(5, s.properties.getValue(1).houses)
        assertEquals(11, s.hotelsLeft)
        assertEquals(28, s.housesLeft)
        assertTrue(Engine.apply(s, Action.SellBuilding(3)) === s, "must sell evenly")
        val cash = s.players[0].cash
        val t = Engine.apply(s, Action.SellBuilding(1))
        assertEquals(4, t.properties.getValue(1).houses)
        assertEquals(cash + 25_000, t.players[0].cash)
        assertEquals(12, t.hotelsLeft)
    }

    @Test fun cannotBuildWithoutTheFullSet() {
        val base = ownAll(twoPlayers(), 0, 1)
        assertTrue(Engine.apply(base, Action.Build(1)) === base)
    }

    @Test fun mortgagingAndLiftingAMortgage() {
        val base = ownAll(twoPlayers(), 0, 6)
        val m = Engine.apply(base, Action.Mortgage(6))
        assertTrue(m.properties.getValue(6).mortgaged)
        assertEquals(1_500_000 + 50_000, m.players[0].cash)
        assertTrue(Engine.apply(m, Action.Mortgage(6)) === m)
        val u = Engine.apply(m, Action.Unmortgage(6))
        assertFalse(u.properties.getValue(6).mortgaged)
        assertEquals(1_500_000 + 50_000 - 55_000, u.players[0].cash)

        val set = ownAll(twoPlayers(), 0, 1, 3)
        val built = Engine.apply(set, Action.Build(1))
        assertTrue(Engine.apply(built, Action.Mortgage(3)) === built, "group has buildings")
    }

    @Test fun tradesSwapPropertiesAndCash() {
        val s = ownAll(ownAll(twoPlayers(), 0, 1), 1, 6)
        val offer = TradeOffer(fromId = 0, toId = 1, giveCash = 20_000, giveProperties = listOf(1), takeProperties = listOf(6))
        val p = Engine.apply(s, Action.ProposeTrade(offer))
        assertEquals(Phase.TRADE, p.phase)
        assertEquals(1, p.actingId)
        val a = Engine.apply(p, Action.AcceptTrade)
        assertEquals(1, a.properties.getValue(1).ownerId)
        assertEquals(0, a.properties.getValue(6).ownerId)
        assertEquals(1_500_000 - 20_000, a.players[0].cash)
        assertEquals(1_500_000 + 20_000, a.players[1].cash)
        assertEquals(Phase.AWAIT_ROLL, a.phase)
        val r = Engine.apply(p, Action.RejectTrade)
        assertEquals(0, r.properties.getValue(1).ownerId)
        assertEquals(Phase.AWAIT_ROLL, r.phase)
    }

    @Test fun cannotTradePropertiesWithBuildingsOrInvalidOffers() {
        val built = Engine.apply(ownAll(twoPlayers(), 0, 1, 3), Action.Build(1))
        val bad = TradeOffer(fromId = 0, toId = 1, giveProperties = listOf(3))
        assertTrue(Engine.apply(built, Action.ProposeTrade(bad)) === built)
        val empty = TradeOffer(fromId = 0, toId = 1)
        assertTrue(Engine.apply(twoPlayers(), Action.ProposeTrade(empty)).phase == Phase.AWAIT_ROLL)
        val tooRich = TradeOffer(fromId = 0, toId = 1, giveCash = 9_000_000)
        val s = twoPlayers()
        assertTrue(Engine.apply(s, Action.ProposeTrade(tooRich)) === s)
    }

    @Test fun debtCanBePaidByMortgaging() {
        var found = false
        for (seed in 0L..600L) {
            val base = withCash(ownAll(twoPlayers(seed), 0, 1, 3, 6, 8, 9), 0, 100_000)
            val s = Engine.apply(base, Action.RollDice)
            if (s.lastRoll!!.total != 4) continue
            assertEquals(Phase.DEBT, s.phase)
            assertEquals(1, s.debts.size)
            assertEquals(0, s.actingId)
            assertTrue(Engine.apply(s, Action.PayDebt) === s, "not enough cash yet")
            var t = Engine.apply(s, Action.Mortgage(6))
            t = Engine.apply(t, Action.Mortgage(8))
            assertEquals(200_000, t.players[0].cash)
            t = Engine.apply(t, Action.PayDebt)
            assertTrue(t.phase != Phase.DEBT)
            assertEquals(0, t.players[0].cash)
            found = true
            break
        }
        assertTrue(found)
    }

    @Test fun unpayableDebtOrDeclaredBankruptcyEndsTheGame() {
        var found = 0
        for (seed in 0L..600L) {
            val broke = withCash(twoPlayers(seed), 0, 0)
            val s = Engine.apply(broke, Action.RollDice)
            if (s.lastRoll!!.total != 4) continue
            assertEquals(Phase.GAME_OVER, s.phase)
            assertEquals(1, s.winnerId)
            assertTrue(s.players[0].bankrupt)
            found++

            val rich = withCash(ownAll(twoPlayers(seed), 0, 1, 3, 6, 8, 9), 0, 100_000)
            val d = Engine.apply(rich, Action.RollDice)
            assertEquals(Phase.DEBT, d.phase)
            val b = Engine.apply(d, Action.DeclareBankruptcy(0))
            assertEquals(Phase.GAME_OVER, b.phase)
            assertTrue(b.properties.values.all { it.ownerId == null })
            break
        }
        assertEquals(1, found)
    }

    @Test fun bankruptcyToTheBankAuctionsItsProperties() {
        for (seed in 0L..600L) {
            val three = GameState.create(List(3) { Seat("P$it", PlayerKind.HUMAN) }, GameConfig(seed = seed))
            val base = withCash(ownAll(three, 0, 1, 3, 6, 8, 9), 0, 100_000)
            val s = Engine.apply(base, Action.RollDice)
            if (s.lastRoll!!.total != 4) continue
            assertEquals(Phase.DEBT, s.phase)
            var t = Engine.apply(s, Action.DeclareBankruptcy(0))
            assertEquals(Phase.AUCTION, t.phase)
            assertEquals(1, t.auction!!.spaceIndex)
            assertEquals(4, t.pendingAuctions.size)
            var guard = 0
            while (t.phase == Phase.AUCTION && guard < 40) {
                guard++
                t = Engine.apply(t, Action.PassAuction(t.actingId))
            }
            assertEquals(Phase.AWAIT_ROLL, t.phase)
            assertEquals(1, t.currentPlayerId)
            assertTrue(t.players[0].bankrupt)
            return
        }
        assertTrue(false, "no seed produced a debt")
    }

    @Test fun freeParkingJackpotCollectsTaxes() {
        for (seed in 0L..600L) {
            val base = GameState.create(
                listOf(Seat("A", PlayerKind.HUMAN), Seat("B", PlayerKind.HUMAN)),
                GameConfig(seed = seed, freeParkingJackpot = true),
            )
            val s = Engine.apply(base, Action.RollDice)
            if (s.lastRoll!!.total != 4) continue
            assertEquals(200_000, s.freeParkingPot)
            return
        }
        assertTrue(false, "no seed rolled a 4")
    }

    @Test fun doubleGoPaysTwiceWhenLandingExactlyOnGo() {
        for (seed in 0L..600L) {
            val base = GameState.create(
                listOf(Seat("A", PlayerKind.HUMAN), Seat("B", PlayerKind.HUMAN)),
                GameConfig(seed = seed, doubleGoOnLanding = true),
            )
            val at38 = base.copy(players = base.players.mapIndexed { i, p -> if (i == 0) p.copy(position = 38) else p })
            val s = Engine.apply(at38, Action.RollDice)
            if (s.lastRoll!!.total != 2) continue
            assertEquals(1_500_000 + 400_000, s.players[0].cash)
            return
        }
        assertTrue(false, "no seed rolled a 2")
    }

    @Test fun decliningWithAuctionsOffSkipsTheAuction() {
        for (seed in 0L..300L) {
            val base = GameState.create(
                listOf(Seat("A", PlayerKind.HUMAN), Seat("B", PlayerKind.HUMAN)),
                GameConfig(seed = seed, auctionsEnabled = false),
            )
            val s = Engine.apply(base, Action.RollDice)
            if (s.phase != Phase.AWAIT_BUY_DECISION) continue
            val d = Engine.apply(s, Action.DeclineProperty)
            assertTrue(d.phase != Phase.AUCTION)
            return
        }
        assertTrue(false, "no seed landed on a property")
    }

    @Test fun computerPlayersCanProposeTrades() {
        val st = GameState.create(listOf(Seat("H", PlayerKind.HUMAN), Seat("Bot", PlayerKind.AI_NORMAL)))
        val s = ownAll(ownAll(st, 1, 1), 0, 3).copy(currentPlayerId = 1, phase = Phase.AWAIT_END_TURN, turnNumber = 4)
        val a = Ai.choose(s)
        assertTrue(a is Action.ProposeTrade)
        assertEquals(listOf(3), (a as Action.ProposeTrade).offer.takeProperties)
        val after = Engine.apply(s, a)
        assertEquals(Phase.TRADE, after.phase)
        assertEquals(0, after.actingId)
        val done = Engine.apply(after, Action.RejectTrade)
        assertTrue(Ai.choose(done) == Action.EndTurn, "only one proposal per turn")
    }
}
