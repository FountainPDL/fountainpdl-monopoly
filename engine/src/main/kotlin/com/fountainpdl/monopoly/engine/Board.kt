package com.fountainpdl.monopoly.engine

enum class ColorGroup(val size: Int, val houseCost: Int) {
    BROWN(2, 50),
    LIGHT_BLUE(3, 50),
    PINK(3, 100),
    ORANGE(3, 100),
    RED(3, 150),
    YELLOW(3, 150),
    GREEN(3, 200),
    DARK_BLUE(2, 200),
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

data class Railroad(override val index: Int, override val name: String, val price: Int = 200) : Space {
    val mortgageValue: Int get() = price / 2
}

data class Utility(override val index: Int, override val name: String, val price: Int = 150) : Space {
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

object Board {
    const val SIZE = 40
    const val GO_INDEX = 0
    const val JAIL_INDEX = 10
    const val GO_TO_JAIL_INDEX = 30

    /** Railroad rent by number owned (1..4). */
    val RAILROAD_RENT = listOf(25, 50, 100, 200)

    /** Utility rent multiplier of the dice total, by number owned (1..2). */
    val UTILITY_MULTIPLIER = listOf(4, 10)

    private fun street(i: Int, name: String, g: ColorGroup, price: Int, vararg rents: Int) =
        Street(i, name, g, price, rents.toList())

    /** Names are data only: change them here to reskin the board. */
    val spaces: List<Space> = listOf(
        Corner(0, "GO", CornerKind.GO),
        street(1, "Mushin", ColorGroup.BROWN, 60, 2, 10, 30, 90, 160, 250),
        CardSpace(2, "Community", DeckType.COMMUNITY),
        street(3, "Ajegunle", ColorGroup.BROWN, 60, 4, 20, 60, 180, 320, 450),
        Tax(4, "Income Tax", 200),
        Railroad(5, "Lagos-Ibadan Rail"),
        street(6, "Oshodi", ColorGroup.LIGHT_BLUE, 100, 6, 30, 90, 270, 400, 550),
        CardSpace(7, "Chance", DeckType.CHANCE),
        street(8, "Yaba", ColorGroup.LIGHT_BLUE, 100, 6, 30, 90, 270, 400, 550),
        street(9, "Surulere", ColorGroup.LIGHT_BLUE, 120, 8, 40, 100, 300, 450, 600),
        Corner(10, "Jail", CornerKind.JAIL),
        street(11, "Ikeja", ColorGroup.PINK, 140, 10, 50, 150, 450, 625, 750),
        Utility(12, "Electricity Company"),
        street(13, "Gbagada", ColorGroup.PINK, 140, 10, 50, 150, 450, 625, 750),
        street(14, "Ajah", ColorGroup.PINK, 160, 12, 60, 180, 500, 700, 900),
        Railroad(15, "Abuja-Kaduna Rail"),
        street(16, "Kano", ColorGroup.ORANGE, 180, 14, 70, 200, 550, 750, 950),
        CardSpace(17, "Community", DeckType.COMMUNITY),
        street(18, "Kaduna", ColorGroup.ORANGE, 180, 14, 70, 200, 550, 750, 950),
        street(19, "Ibadan", ColorGroup.ORANGE, 200, 16, 80, 220, 600, 800, 1000),
        Corner(20, "Free Parking", CornerKind.FREE_PARKING),
        street(21, "Enugu", ColorGroup.RED, 220, 18, 90, 250, 700, 875, 1050),
        CardSpace(22, "Chance", DeckType.CHANCE),
        street(23, "Benin City", ColorGroup.RED, 220, 18, 90, 250, 700, 875, 1050),
        street(24, "Port Harcourt", ColorGroup.RED, 240, 20, 100, 300, 750, 925, 1100),
        Railroad(25, "Warri-Itakpe Rail"),
        street(26, "Garki", ColorGroup.YELLOW, 260, 22, 110, 330, 800, 975, 1150),
        street(27, "Wuse", ColorGroup.YELLOW, 260, 22, 110, 330, 800, 975, 1150),
        Utility(28, "Water Board"),
        street(29, "Jabi", ColorGroup.YELLOW, 280, 24, 120, 360, 850, 1025, 1200),
        Corner(30, "Go To Jail", CornerKind.GO_TO_JAIL),
        street(31, "Asokoro", ColorGroup.GREEN, 300, 26, 130, 390, 900, 1100, 1275),
        street(32, "Lekki", ColorGroup.GREEN, 300, 26, 130, 390, 900, 1100, 1275),
        CardSpace(33, "Community", DeckType.COMMUNITY),
        street(34, "Ikoyi", ColorGroup.GREEN, 320, 28, 150, 450, 1000, 1200, 1400),
        Railroad(35, "Port Harcourt-Aba Rail"),
        CardSpace(36, "Chance", DeckType.CHANCE),
        street(37, "Victoria Island", ColorGroup.DARK_BLUE, 350, 35, 175, 500, 1100, 1300, 1500),
        Tax(38, "Luxury Tax", 100),
        street(39, "Banana Island", ColorGroup.DARK_BLUE, 400, 50, 200, 600, 1400, 1700, 2000),
    )

    fun streetsIn(group: ColorGroup): List<Street> =
        spaces.filterIsInstance<Street>().filter { it.group == group }
}
