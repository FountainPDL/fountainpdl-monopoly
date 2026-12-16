package com.fountainpdl.monopoly.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Naira economy: the classic board values multiplied by 1,000. */
object Economy {
    const val UNIT = 1000

    /** Smallest allowed raise in an auction (N10,000). */
    const val AUCTION_STEP = 10_000
}

enum class ColorGroup(val size: Int, val houseCost: Int) {
    BROWN(2, 50_000),
    LIGHT_BLUE(3, 50_000),
    PINK(3, 100_000),
    ORANGE(3, 100_000),
    RED(3, 150_000),
    YELLOW(3, 150_000),
    GREEN(3, 200_000),
    DARK_BLUE(2, 200_000),
}

enum class CornerKind { GO, JAIL, FREE_PARKING, GO_TO_JAIL }

enum class DeckType { CHANCE, COMMUNITY }

sealed interface Space {
    val index: Int
    val name: String
}

data class Corner(override val index: Int, override val name: String, val kind: CornerKind) : Space

/** rents = base, 1, 2, 3, 4 houses, hotel. */
data class Street(
    override val index: Int,
    override val name: String,
    val group: ColorGroup,
    val price: Int,
    val rents: List<Int>,
) : Space {
    init { require(rents.size == 6) { "Street $name needs 6 rent values" } }
    val mortgageValue: Int get() = price / 2
    val houseCost: Int get() = group.houseCost
}

data class Railroad(override val index: Int, override val name: String, val price: Int = 200_000) : Space {
    val mortgageValue: Int get() = price / 2
}

data class Utility(override val index: Int, override val name: String, val price: Int = 150_000) : Space {
    val mortgageValue: Int get() = price / 2
}

data class CardSpace(override val index: Int, override val name: String, val deck: DeckType) : Space

data class Tax(override val index: Int, override val name: String, val amount: Int) : Space

fun Space.purchasePrice(): Int? = when (this) {
    is Street -> price
    is Railroad -> price
    is Utility -> price
    else -> null
}

@Serializable
data class SpaceDef(
    val type: String,
    val name: String,
    val group: String? = null,
    val price: Int = 0,
    val rents: List<Int> = emptyList(),
    val amount: Int = 0,
    val kind: String? = null,
    val deck: String? = null,
)

@Serializable
data class BoardDef(val name: String, val spaces: List<SpaceDef>)

/** Builds the 40 spaces from board JSON, so boards are data rather than code. */
object BoardLoader {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(text: String): List<Space> {
        val def = json.decodeFromString(BoardDef.serializer(), text)
        require(def.spaces.size == Board.SIZE) { "A board needs ${Board.SIZE} spaces, got ${def.spaces.size}" }
        return def.spaces.mapIndexed { i, d ->
            when (d.type) {
                "corner" -> Corner(i, d.name, CornerKind.valueOf(requireNotNull(d.kind) { "corner needs kind" }))
                "street" -> Street(
                    i, d.name,
                    ColorGroup.valueOf(requireNotNull(d.group) { "street needs group" }),
                    d.price, d.rents,
                )
                "railroad" -> Railroad(i, d.name, d.price)
                "utility" -> Utility(i, d.name, d.price)
                "card" -> CardSpace(i, d.name, DeckType.valueOf(requireNotNull(d.deck) { "card needs deck" }))
                "tax" -> Tax(i, d.name, d.amount)
                else -> error("Unknown space type ${d.type}")
            }
        }
    }
}

object Board {
    const val SIZE = 40
    const val GO_INDEX = 0
    const val JAIL_INDEX = 10
    const val GO_TO_JAIL_INDEX = 30

    /** Railroad rent by number owned (1..4). */
    val RAILROAD_RENT = listOf(25_000, 50_000, 100_000, 200_000)

    /** Utility rent is this multiplier x the dice total x Economy.UNIT, by number owned (1..2). */
    val UTILITY_MULTIPLIER = listOf(4, 10)

    val spaces: List<Space> = BoardLoader.load(BoardData.NIGERIA)

    fun streetsIn(group: ColorGroup): List<Street> =
        spaces.filterIsInstance<Street>().filter { it.group == group }
}
