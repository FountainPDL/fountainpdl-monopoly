package com.fountainpdl.monopoly.engine

import kotlinx.serialization.Serializable

@Serializable
data class TradeOffer(
    val fromId: Int,
    val toId: Int,
    val giveCash: Int = 0,
    val giveProperties: List<Int> = emptyList(),
    val giveJailCards: Int = 0,
    val takeCash: Int = 0,
    val takeProperties: List<Int> = emptyList(),
    val takeJailCards: Int = 0,
)

/** Everything a player (human, AI or remote) can ask the engine to do. */
@Serializable
sealed interface Action {
    @Serializable data object RollDice : Action
    @Serializable data object BuyProperty : Action
    @Serializable data object DeclineProperty : Action
    @Serializable data class Bid(val playerId: Int, val amount: Int) : Action
    @Serializable data class PassAuction(val playerId: Int) : Action
    @Serializable data class Build(val spaceIndex: Int) : Action
    @Serializable data class SellBuilding(val spaceIndex: Int) : Action
    @Serializable data class Mortgage(val spaceIndex: Int) : Action
    @Serializable data class Unmortgage(val spaceIndex: Int) : Action
    @Serializable data object PayJailFine : Action
    @Serializable data object UseJailCard : Action
    @Serializable data class ProposeTrade(val offer: TradeOffer) : Action
    @Serializable data object AcceptTrade : Action
    @Serializable data object RejectTrade : Action
    @Serializable data object PayDebt : Action
    @Serializable data object EndTurn : Action
    @Serializable data class DeclareBankruptcy(val playerId: Int) : Action
}
