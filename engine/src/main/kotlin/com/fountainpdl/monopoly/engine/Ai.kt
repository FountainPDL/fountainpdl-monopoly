package com.fountainpdl.monopoly.engine

/** Simple heuristic computer player. Always returns a legal action (or null if none). */
object Ai {
    fun isAi(k: PlayerKind): Boolean =
        k == PlayerKind.AI_EASY || k == PlayerKind.AI_NORMAL || k == PlayerKind.AI_HARD

    private fun reserve(k: PlayerKind): Int = when (k) {
        PlayerKind.AI_EASY -> 0
        PlayerKind.AI_HARD -> 250
        else -> 150
    }

    fun choose(s: GameState): Action? {
        if (s.phase == Phase.GAME_OVER) return null
        val p = s.players[s.currentPlayerId]
        return when (s.phase) {
            Phase.AWAIT_ROLL -> when {
                p.inJail && p.jailCards > 0 -> Action.UseJailCard
                p.inJail && p.cash >= s.config.jailFine + reserve(p.kind) + 200 -> Action.PayJailFine
                else -> Action.RollDice
            }
            Phase.AWAIT_BUY_DECISION -> {
                val price = Board.spaces[p.position].purchasePrice() ?: 0
                if (p.cash - price >= reserve(p.kind)) Action.BuyProperty else Action.DeclineProperty
            }
            Phase.AWAIT_END_TURN -> Action.EndTurn
            else -> null
        }
    }
}
