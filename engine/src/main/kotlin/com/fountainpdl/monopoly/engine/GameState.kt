package com.fountainpdl.monopoly.engine

import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
enum class PlayerKind { HUMAN, AI_EASY, AI_NORMAL, AI_HARD, REMOTE }

@Serializable
data class Seat(val name: String, val kind: PlayerKind, val tokenId: Int? = null)

@Serializable
data class GameConfig(
    val currency: Currency = Currency.NAIRA,
    val startingCash: Int = 1_500_000,
    val goSalary: Int = 200_000,
    val jailFine: Int = 50_000,
    val freeParkingJackpot: Boolean = false,
    val doubleGoOnLanding: Boolean = false,
    val auctionsEnabled: Boolean = true,
    val seed: Long = 0L,
)

@Serializable
data class Player(
    val id: Int,
    val name: String,
    val kind: PlayerKind,
    val tokenId: Int,
    val cash: Int,
    val position: Int = 0,
    val inJail: Boolean = false,
    val jailTurns: Int = 0,
    val jailCards: Int = 0,
    val bankrupt: Boolean = false,
)

/** houses: 0..4 houses, 5 = hotel. */
@Serializable
data class PropertyState(
    val ownerId: Int? = null,
    val mortgaged: Boolean = false,
    val houses: Int = 0,
)

@Serializable
enum class Phase { AWAIT_ROLL, AWAIT_BUY_DECISION, AUCTION, AWAIT_END_TURN, DEBT, TRADE, GAME_OVER }

/** An auction in progress. `active` is in turn order; `toAct` is whose move it is. */
@Serializable
data class AuctionState(
    val spaceIndex: Int,
    val currentBid: Int,
    val highBidderId: Int?,
    val active: List<Int>,
    val toAct: Int,
)

/** Money a player owes and must raise by selling buildings or mortgaging before they can pay. */
@Serializable
data class Debt(val debtorId: Int, val creditorId: Int?, val amount: Int)

@Serializable
data class GameState(
    val config: GameConfig,
    val players: List<Player>,
    val properties: Map<Int, PropertyState>,
    val chanceDeck: List<Int>,
    val communityDeck: List<Int>,
    val currentPlayerId: Int = 0,
    val phase: Phase = Phase.AWAIT_ROLL,
    val doublesCount: Int = 0,
    val housesLeft: Int = 32,
    val hotelsLeft: Int = 12,
    val freeParkingPot: Int = 0,
    val turnNumber: Int = 1,
    val lastRoll: DiceRoll? = null,
    val rollCounter: Int = 0,
    val rollAgain: Boolean = false,
    val winnerId: Int? = null,
    val log: List<String> = emptyList(),
    /** Info about the most recent roll, so the UI can animate it: who moved, from where, by how many steps. */
    val moveWho: Int = -1,
    val moveFrom: Int = 0,
    val moveSteps: Int = 0,
    /** Cards drawn during the most recent roll, in order. */
    val cardIds: List<Int> = emptyList(),
    val auction: AuctionState? = null,
    val debts: List<Debt> = emptyList(),
    val trade: TradeOffer? = null,
    val phaseBeforeTrade: Phase = Phase.AWAIT_ROLL,
    /** Properties released by a bankruptcy to the bank, waiting to be auctioned one by one. */
    val pendingAuctions: List<Int> = emptyList(),
    /** True once a trade was proposed this turn (stops the computer from asking again). */
    val tradeTried: Boolean = false,
) {
    /** The player who must act right now (differs from the current player in auctions, debts and trades). */
    val actingId: Int
        get() = when (phase) {
            Phase.AUCTION -> auction?.toAct ?: currentPlayerId
            Phase.DEBT -> debts.firstOrNull()?.debtorId ?: currentPlayerId
            Phase.TRADE -> trade?.toId ?: currentPlayerId
            else -> currentPlayerId
        }

    companion object {
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 8

        fun create(seats: List<Seat>, config: GameConfig = GameConfig()): GameState {
            require(seats.size in MIN_PLAYERS..MAX_PLAYERS) {
                "Players must be $MIN_PLAYERS to $MAX_PLAYERS, got ${seats.size}"
            }
            val rng = Random(config.seed)
            val chosen = seats.mapNotNull { it.tokenId }
            require(chosen.distinct().size == chosen.size) { "Each player needs a different token" }
            require(chosen.all { it in 0 until MAX_PLAYERS }) { "Token ids are 0..${MAX_PLAYERS - 1}" }
            val free = (0 until MAX_PLAYERS).filter { it !in chosen }.iterator()
            val players = seats.mapIndexed { i, s ->
                Player(id = i, name = s.name, kind = s.kind, tokenId = s.tokenId ?: free.next(), cash = config.startingCash)
            }
            val props = Board.spaces
                .filter { it.purchasePrice() != null }
                .associate { it.index to PropertyState() }
            return GameState(
                config = config,
                players = players,
                properties = props,
                chanceDeck = Cards.chance.map { it.id }.shuffled(rng),
                communityDeck = Cards.community.map { it.id }.shuffled(rng),
            )
        }
    }
}

/** Seat builders for the setup screen. */
object Setup {
    const val MAX_AI = 7
    private val aiNames = listOf("Ada", "Tunde", "Chidi", "Amina", "Emeka", "Zainab", "Femi")

    /** You versus aiCount computers (1..7), so 2..8 players in total. */
    fun vsAi(humanName: String, aiCount: Int, aiKind: PlayerKind, humanToken: Int? = null): List<Seat> {
        require(aiCount in 1..MAX_AI) { "AI count must be 1..$MAX_AI, got $aiCount" }
        require(aiKind in setOf(PlayerKind.AI_EASY, PlayerKind.AI_NORMAL, PlayerKind.AI_HARD)) {
            "aiKind must be an AI kind"
        }
        return listOf(Seat(humanName, PlayerKind.HUMAN, humanToken)) +
            aiNames.take(aiCount).map { Seat(it, aiKind) }
    }
}
