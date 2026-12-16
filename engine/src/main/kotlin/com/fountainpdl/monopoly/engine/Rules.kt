package com.fountainpdl.monopoly.engine

/** Read-only helpers shared by the engine, the computer players and the UI. */
object Rules {
    fun mortgageValue(idx: Int): Int = when (val sp = Board.spaces[idx]) {
        is Street -> sp.mortgageValue
        is Railroad -> sp.mortgageValue
        is Utility -> sp.mortgageValue
        else -> 0
    }

    /** Lifting a mortgage costs the mortgage value plus 10%. */
    fun unmortgageCost(idx: Int): Int = mortgageValue(idx) + mortgageValue(idx) / 10

    fun owner(state: GameState, idx: Int): Int? = state.properties[idx]?.ownerId

    fun ownsFullSet(state: GameState, playerId: Int, group: ColorGroup): Boolean =
        Board.streetsIn(group).all { owner(state, it.index) == playerId }

    /** Cash the player would get from selling every building back to the bank. */
    fun buildingSaleValue(state: GameState, playerId: Int): Int {
        var total = 0
        for ((idx, st) in state.properties) {
            if (st.ownerId == playerId && st.houses > 0) {
                val sp = Board.spaces[idx]
                if (sp is Street) total += st.houses * sp.houseCost / 2
            }
        }
        return total
    }

    fun netWorth(state: GameState, playerId: Int): Int {
        var total = state.players[playerId].cash
        for ((idx, st) in state.properties) {
            if (st.ownerId == playerId) {
                total += (Board.spaces[idx].purchasePrice() ?: 0)
                val sp = Board.spaces[idx]
                if (sp is Street) total += st.houses * sp.houseCost
            }
        }
        return total
    }

    fun ownedBy(state: GameState, playerId: Int): List<Int> =
        state.properties.filter { it.value.ownerId == playerId }.keys.sorted()
}
