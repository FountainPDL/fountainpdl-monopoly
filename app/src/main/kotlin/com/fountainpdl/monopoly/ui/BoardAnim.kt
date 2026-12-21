package com.fountainpdl.monopoly.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fountainpdl.monopoly.engine.Ai
import com.fountainpdl.monopoly.engine.Board
import com.fountainpdl.monopoly.engine.Card
import com.fountainpdl.monopoly.engine.Cards
import com.fountainpdl.monopoly.engine.DiceRoll
import com.fountainpdl.monopoly.engine.GameState
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What the player SEES, which lags a moment behind the engine state: the engine finishes a
 * whole turn instantly, and this plays it back as dice, hops and cards.
 */
@Stable
class BoardAnim(initial: List<Int>, processedStart: Int = 0) {
    val shown = mutableStateListOf<Int>().also { it.addAll(initial) }
    var movingId by mutableIntStateOf(-1)
    var hopFrom by mutableIntStateOf(0)
    var hopTo by mutableIntStateOf(0)
    var hopT by mutableFloatStateOf(0f)
    var hopArc by mutableStateOf(true)
    var busy by mutableStateOf(false)
    var diceProgress by mutableFloatStateOf(1f)
    var diceSeed by mutableIntStateOf(0)
    var shownRoll by mutableStateOf<DiceRoll?>(null)
    var card by mutableStateOf<Card?>(null)
    var cardWho by mutableStateOf("")
    var cardAuto by mutableStateOf(false)
    var cardDismissed by mutableStateOf(false)
    var flashTiles by mutableStateOf<List<Int>>(emptyList())
    var flashT by mutableFloatStateOf(0f)
    private var processedRoll = processedStart

    private fun scaled(ms: Int): Int = (ms * Settings.animScale()).toInt().coerceAtLeast(1)

    /** A golden ring that expands from tiles whose ownership, buildings or mortgage just changed. */
    suspend fun flash(tiles: List<Int>) {
        flashTiles = tiles
        flashT = 0f
        animate(0f, 1f, animationSpec = tween(scaled(700), easing = LinearEasing)) { v, _ -> flashT = v }
        flashTiles = emptyList()
        flashT = 0f
    }

    private suspend fun hop(id: Int, from: Int, to: Int, ms: Int, arc: Boolean) {
        movingId = id
        hopFrom = from
        hopTo = to
        hopArc = arc
        hopT = 0f
        SoundFx.play(if (arc) Sfx.HOP else Sfx.JAIL)
        animate(0f, 1f, animationSpec = tween(scaled(ms), easing = LinearEasing)) { v, _ -> hopT = v }
        shown[id] = to
        movingId = -1
        hopT = 0f
    }

    suspend fun play(state: GameState) {
        if (state.rollCounter == processedRoll) return
        busy = true

        // 1. dice tumble
        val roll = state.lastRoll
        if (roll != null) {
            shownRoll = roll
            SoundFx.play(Sfx.DICE)
            diceSeed = state.rollCounter * 7 + 3
            diceProgress = 0f
            animate(0f, 1f, animationSpec = tween(scaled(1300), easing = LinearEasing)) { v, _ -> diceProgress = v }
            delay(scaled(250).toLong())
        }

        // 2. the token hops tile by tile
        val who = state.moveWho
        if (who in state.players.indices && state.moveSteps > 0) {
            var pos = state.moveFrom
            for (i in 0 until state.moveSteps) {
                val next = (pos + 1) % Board.SIZE
                hop(who, pos, next, 210, true)
                pos = next
            }
            SoundFx.play(Sfx.LAND)
        }

        // 3. cards are revealed in the middle of the board
        for (cid in state.cardIds) {
            val c = Cards.byId[cid] ?: continue
            card = c
            SoundFx.play(Sfx.CARD)
            cardWho = state.players.getOrNull(who)?.name ?: ""
            cardAuto = who in state.players.indices && Ai.isAi(state.players[who].kind)
            cardDismissed = false
            delay(scaled(200).toLong())
            if (cardAuto) {
                withTimeoutOrNull(3200L) { while (!cardDismissed) delay(50) }
            } else {
                while (!cardDismissed) delay(50)
            }
            card = null
            delay(scaled(150).toLong())
        }

        // 4. cards, jail and other jumps: bring every token to where the engine put it
        for (p in state.players) {
            var guard = 0
            while (shown[p.id] != p.position && guard < 45) {
                guard++
                val cur = shown[p.id]
                if (p.inJail && p.position == Board.JAIL_INDEX) {
                    hop(p.id, cur, p.position, 450, false)
                    break
                }
                val fwd = (p.position - cur + Board.SIZE) % Board.SIZE
                val next = if (fwd <= 20) (cur + 1) % Board.SIZE else (cur - 1 + Board.SIZE) % Board.SIZE
                hop(p.id, cur, next, 150, true)
            }
            shown[p.id] = p.position
        }

        processedRoll = state.rollCounter
        busy = false
    }
}
