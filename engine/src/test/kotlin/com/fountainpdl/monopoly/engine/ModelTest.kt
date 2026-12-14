package com.fountainpdl.monopoly.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class ModelTest {
    private val naira = "\u20A6"

    @Test fun nairaFormatting() {
        assertEquals("${naira}1,500", Currency.NAIRA.format(1500))
        assertEquals("-${naira}50", Currency.NAIRA.format(-50))
        assertEquals("${naira}1,500,000", Currency.NAIRA.copy(displayScale = 1000).format(1500))
    }

    @Test fun defaultCurrencyIsNaira() {
        assertEquals(Currency.NAIRA, GameConfig().currency)
        assertEquals("NGN", GameConfig().currency.code)
    }

    @Test fun boardShape() {
        val s = Board.spaces
        assertEquals(40, s.size)
        s.forEachIndexed { i, sp -> assertEquals(i, sp.index) }
        assertEquals(22, s.count { it is Street })
        assertEquals(4, s.count { it is Railroad })
        assertEquals(2, s.count { it is Utility })
        assertEquals(2, s.count { it is Tax })
        assertEquals(3, s.count { it is CardSpace && it.deck == DeckType.CHANCE })
        assertEquals(3, s.count { it is CardSpace && it.deck == DeckType.COMMUNITY })
        assertEquals(4, s.count { it is Corner })
        assertEquals(CornerKind.JAIL, (s[Board.JAIL_INDEX] as Corner).kind)
        assertEquals(CornerKind.GO_TO_JAIL, (s[Board.GO_TO_JAIL_INDEX] as Corner).kind)
    }

    @Test fun colorGroupsAndRents() {
        for (g in ColorGroup.entries) assertEquals(g.size, Board.streetsIn(g).size, "group $g")
        for (st in Board.spaces.filterIsInstance<Street>()) {
            assertEquals(6, st.rents.size)
            for (i in 0 until 5) assertTrue(st.rents[i] < st.rents[i + 1], "${st.name} rents rise")
        }
    }

    @Test fun cardDecks() {
        assertEquals(16, Cards.chance.size)
        assertEquals(16, Cards.community.size)
        assertEquals(32, Cards.byId.size)
        for (c in Cards.chance + Cards.community) {
            assertTrue(c.describe(Currency.NAIRA).isNotBlank())
        }
        assertTrue(Cards.byId.getValue(8).describe(Currency.NAIRA).contains("${naira}50,000"))
    }

    @Test fun createGameForTwoToEightPlayers() {
        for (n in 2..8) {
            val seats = List(n) { Seat("P$it", PlayerKind.HUMAN) }
            val st = GameState.create(seats)
            assertEquals(n, st.players.size)
            assertTrue(st.players.all { it.cash == 1_500_000 })
            assertEquals(28, st.properties.size)
        }
        assertFailsWith<IllegalArgumentException> { GameState.create(listOf(Seat("A", PlayerKind.HUMAN))) }
        assertFailsWith<IllegalArgumentException> {
            GameState.create(List(9) { Seat("P$it", PlayerKind.HUMAN) })
        }
    }

    @Test fun decksAreShuffledPermutationsAndSeeded() {
        val seats = List(3) { Seat("P$it", PlayerKind.HUMAN) }
        val a = GameState.create(seats, GameConfig(seed = 5))
        val b = GameState.create(seats, GameConfig(seed = 5))
        assertEquals(a.chanceDeck, b.chanceDeck)
        assertEquals(Cards.chance.map { it.id }.sorted(), a.chanceDeck.sorted())
        assertEquals(Cards.community.map { it.id }.sorted(), a.communityDeck.sorted())
    }

    @Test fun vsAiSetup() {
        for (ai in 1..7) {
            val seats = Setup.vsAi("Me", ai, PlayerKind.AI_NORMAL)
            assertEquals(ai + 1, seats.size)
            assertEquals(PlayerKind.HUMAN, seats[0].kind)
        }
        assertFailsWith<IllegalArgumentException> { Setup.vsAi("Me", 0, PlayerKind.AI_EASY) }
        assertFailsWith<IllegalArgumentException> { Setup.vsAi("Me", 8, PlayerKind.AI_EASY) }
        assertFailsWith<IllegalArgumentException> { Setup.vsAi("Me", 2, PlayerKind.HUMAN) }
    }

    @Test fun jsonRoundTrip() {
        val st = GameState.create(Setup.vsAi("Me", 3, PlayerKind.AI_HARD), GameConfig(seed = 9))
        val json = Json.encodeToString(GameState.serializer(), st)
        assertEquals(st, Json.decodeFromString(GameState.serializer(), json))

        val actions = listOf<Action>(
            Action.RollDice, Action.Bid(1, 50), Action.ProposeTrade(TradeOffer(0, 1, giveCash = 100)),
        )
        val ser = ListSerializer(Action.serializer())
        assertEquals(actions, Json.decodeFromString(ser, Json.encodeToString(ser, actions)))
    }
    @Test fun naira1000xEconomy() {
        val c = GameConfig()
        assertEquals(1_500_000, c.startingCash)
        assertEquals(200_000, c.goSalary)
        assertEquals(50_000, c.jailFine)
        assertEquals("${naira}1,500,000", c.currency.format(c.startingCash))
        assertEquals(listOf(25_000, 50_000, 100_000, 200_000), Board.RAILROAD_RENT)
        val prices = Board.spaces.mapNotNull { it.purchasePrice() }
        assertEquals(28, prices.size)
        assertTrue(prices.all { it % Economy.UNIT == 0 })
        val last = Board.spaces[39] as Street
        assertEquals("Eko Atlantic", last.name)
        assertEquals(400_000, last.price)
        assertEquals(2_000_000, last.rents[5])
    }

    @Test fun compactMoney() {
        assertEquals("${naira}60K", Currency.NAIRA.formatCompact(60_000))
        assertEquals("${naira}1.5M", Currency.NAIRA.formatCompact(1_500_000))
        assertEquals("${naira}350K", Currency.NAIRA.formatCompact(350_000))
        assertEquals("-${naira}50K", Currency.NAIRA.formatCompact(-50_000))
        assertEquals("${naira}900", Currency.NAIRA.formatCompact(900))
    }

    @Test fun boardComesFromEditableData() {
        val names = Board.spaces.map { it.name }
        assertTrue("Lekki" in names && "Banana Island" in names && "Ikorodu" in names)
        assertFailsWith<IllegalArgumentException> {
            BoardLoader.load("""{"name":"x","spaces":[]}""")
        }
    }

    @Test fun playersGetTheirChosenTokenAndOthersGetFreeOnes() {
        val st = GameState.create(Setup.vsAi("Me", 3, PlayerKind.AI_NORMAL, humanToken = 5))
        assertEquals(5, st.players[0].tokenId)
        assertEquals(4, st.players.map { it.tokenId }.distinct().size)
        assertFailsWith<IllegalArgumentException> {
            GameState.create(listOf(Seat("A", PlayerKind.HUMAN, 2), Seat("B", PlayerKind.HUMAN, 2)))
        }
    }
}
