package com.fountainpdl.monopoly.engine

sealed interface CardEffect {
    data class Collect(val amount: Int) : CardEffect
    data class Pay(val amount: Int) : CardEffect
    /** Move forward to this space; the engine pays the GO salary if you pass GO. */
    data class MoveTo(val index: Int) : CardEffect
    data class MoveBack(val spaces: Int) : CardEffect
    /** Pay double rent if owned. */
    data object NearestRailroad : CardEffect
    /** Pay 10x the dice if owned. */
    data object NearestUtility : CardEffect
    data object GoToJail : CardEffect
    data object GetOutOfJailFree : CardEffect
    data class PayEachPlayer(val amount: Int) : CardEffect
    data class CollectFromEachPlayer(val amount: Int) : CardEffect
    data class Repairs(val perHouse: Int, val perHotel: Int) : CardEffect
}

data class Card(val id: Int, val deck: DeckType, val title: String, val effect: CardEffect) {
    fun describe(c: Currency): String = "$title. " + when (val e = effect) {
        is CardEffect.Collect -> "Collect ${c.format(e.amount)}."
        is CardEffect.Pay -> "Pay ${c.format(e.amount)}."
        is CardEffect.MoveTo -> "Advance to ${Board.spaces[e.index].name}. Collect your GO salary if you pass GO."
        is CardEffect.MoveBack -> "Go back ${e.spaces} spaces."
        CardEffect.NearestRailroad -> "Advance to the nearest railroad. Pay the owner double rent."
        CardEffect.NearestUtility -> "Advance to the nearest utility. Pay the owner 10 times the dice."
        CardEffect.GoToJail -> "Go directly to Jail. Do not pass GO."
        CardEffect.GetOutOfJailFree -> "Keep this card until needed or sold."
        is CardEffect.PayEachPlayer -> "Pay each player ${c.format(e.amount)}."
        is CardEffect.CollectFromEachPlayer -> "Collect ${c.format(e.amount)} from each player."
        is CardEffect.Repairs ->
            "Pay ${c.format(e.perHouse)} per house and ${c.format(e.perHotel)} per hotel you own."
    }
}

object Cards {
    val chance: List<Card> = listOf(
        Card(1, DeckType.CHANCE, "Start again", CardEffect.MoveTo(0)),
        Card(2, DeckType.CHANCE, "Business trip", CardEffect.MoveTo(24)),
        Card(3, DeckType.CHANCE, "Visit family", CardEffect.MoveTo(11)),
        Card(4, DeckType.CHANCE, "Big move", CardEffect.MoveTo(39)),
        Card(5, DeckType.CHANCE, "Train ride", CardEffect.NearestRailroad),
        Card(6, DeckType.CHANCE, "Another train ride", CardEffect.NearestRailroad),
        Card(7, DeckType.CHANCE, "Utility inspection", CardEffect.NearestUtility),
        Card(8, DeckType.CHANCE, "Bank dividend", CardEffect.Collect(50_000)),
        Card(9, DeckType.CHANCE, "Get Out of Jail Free", CardEffect.GetOutOfJailFree),
        Card(10, DeckType.CHANCE, "Wrong turn", CardEffect.MoveBack(3)),
        Card(11, DeckType.CHANCE, "Caught out", CardEffect.GoToJail),
        Card(12, DeckType.CHANCE, "Property repairs", CardEffect.Repairs(25_000, 100_000)),
        Card(13, DeckType.CHANCE, "Speeding fine", CardEffect.Pay(15_000)),
        Card(14, DeckType.CHANCE, "Take the first train", CardEffect.MoveTo(5)),
        Card(15, DeckType.CHANCE, "Chairman's dinner", CardEffect.PayEachPlayer(50_000)),
        Card(16, DeckType.CHANCE, "Loan matures", CardEffect.Collect(150_000)),
    )

    val community: List<Card> = listOf(
        Card(101, DeckType.COMMUNITY, "Start again", CardEffect.MoveTo(0)),
        Card(102, DeckType.COMMUNITY, "Bank error in your favour", CardEffect.Collect(200_000)),
        Card(103, DeckType.COMMUNITY, "Doctor's fees", CardEffect.Pay(50_000)),
        Card(104, DeckType.COMMUNITY, "Sale of shares", CardEffect.Collect(50_000)),
        Card(105, DeckType.COMMUNITY, "Get Out of Jail Free", CardEffect.GetOutOfJailFree),
        Card(106, DeckType.COMMUNITY, "Caught out", CardEffect.GoToJail),
        Card(107, DeckType.COMMUNITY, "Holiday fund matures", CardEffect.Collect(100_000)),
        Card(108, DeckType.COMMUNITY, "Tax refund", CardEffect.Collect(20_000)),
        Card(109, DeckType.COMMUNITY, "Birthday party", CardEffect.CollectFromEachPlayer(10_000)),
        Card(110, DeckType.COMMUNITY, "Life insurance matures", CardEffect.Collect(100_000)),
        Card(111, DeckType.COMMUNITY, "Hospital fees", CardEffect.Pay(100_000)),
        Card(112, DeckType.COMMUNITY, "School fees", CardEffect.Pay(50_000)),
        Card(113, DeckType.COMMUNITY, "Consultancy fee", CardEffect.Collect(25_000)),
        Card(114, DeckType.COMMUNITY, "Street repairs", CardEffect.Repairs(40_000, 115_000)),
        Card(115, DeckType.COMMUNITY, "Beauty contest prize", CardEffect.Collect(10_000)),
        Card(116, DeckType.COMMUNITY, "You inherit", CardEffect.Collect(100_000)),
    )

    val byId: Map<Int, Card> = (chance + community).associateBy { it.id }
}
