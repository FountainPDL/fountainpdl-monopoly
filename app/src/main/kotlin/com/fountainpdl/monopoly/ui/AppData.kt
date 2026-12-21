package com.fountainpdl.monopoly.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fountainpdl.monopoly.engine.Ai
import com.fountainpdl.monopoly.engine.GameState
import com.fountainpdl.monopoly.engine.SaveMeta
import com.fountainpdl.monopoly.engine.SaveStore
import java.io.File

/** Player preferences. Every value is saved the moment it changes and restored on the next launch. */
object Settings {
    private var prefs: SharedPreferences? = null

    var animSpeed by mutableIntStateOf(0)       // 0 normal, 1 fast, 2 instant
        private set
    var compSpeed by mutableIntStateOf(1)       // 0 relaxed, 1 normal, 2 quick
        private set
    var boardText by mutableIntStateOf(0)       // 0 normal, 1 large, 2 extra large
        private set
    var highContrast by mutableStateOf(false)
        private set
    var keepAwake by mutableStateOf(true)
        private set
    var haptics by mutableStateOf(true)
        private set
    var volume by mutableFloatStateOf(0.8f)
        private set

    fun init(context: Context) {
        val p = context.getSharedPreferences("rts_settings", Context.MODE_PRIVATE)
        prefs = p
        animSpeed = p.getInt("anim", 0)
        compSpeed = p.getInt("comp", 1)
        boardText = p.getInt("text", 0)
        highContrast = p.getBoolean("contrast", false)
        keepAwake = p.getBoolean("awake", true)
        haptics = p.getBoolean("haptics", true)
        volume = p.getFloat("volume", 0.8f)
        SoundFx.volume = volume
    }

    fun updateAnim(v: Int) { animSpeed = v; prefs?.edit()?.putInt("anim", v)?.apply() }
    fun updateComp(v: Int) { compSpeed = v; prefs?.edit()?.putInt("comp", v)?.apply() }
    fun updateText(v: Int) { boardText = v; prefs?.edit()?.putInt("text", v)?.apply() }
    fun updateContrast(v: Boolean) { highContrast = v; prefs?.edit()?.putBoolean("contrast", v)?.apply() }
    fun updateAwake(v: Boolean) { keepAwake = v; prefs?.edit()?.putBoolean("awake", v)?.apply() }
    fun updateHaptics(v: Boolean) { haptics = v; prefs?.edit()?.putBoolean("haptics", v)?.apply() }
    fun updateVolume(v: Float) {
        volume = v
        SoundFx.volume = v
        prefs?.edit()?.putFloat("volume", v)?.apply()
    }

    fun resetAll() {
        updateAnim(0); updateComp(1); updateText(0); updateContrast(false)
        updateAwake(true); updateHaptics(true); updateVolume(0.8f); SoundFx.setSound(true)
    }

    /** How long each animation lasts compared with normal. */
    fun animScale(): Float = when (animSpeed) {
        0 -> 1f
        1 -> 0.55f
        else -> 0.15f
    }

    /** Pause before a computer player moves. */
    fun compDelay(): Long = when (compSpeed) {
        0 -> 1300L
        1 -> 800L
        else -> 300L
    }

    fun textScale(): Float = when (boardText) {
        0 -> 1f
        1 -> 1.2f
        else -> 1.4f
    }
}

/** Win/loss record. */
object Stats {
    private var prefs: SharedPreferences? = null
    var started by mutableIntStateOf(0)
        private set
    var finished by mutableIntStateOf(0)
        private set
    var wins by mutableIntStateOf(0)
        private set

    fun init(context: Context) {
        val p = context.getSharedPreferences("rts_settings", Context.MODE_PRIVATE)
        prefs = p
        started = p.getInt("st_started", 0)
        finished = p.getInt("st_finished", 0)
        wins = p.getInt("st_wins", 0)
    }

    fun recordStart() {
        started++
        prefs?.edit()?.putInt("st_started", started)?.apply()
    }

    fun recordFinish(won: Boolean) {
        finished++
        if (won) wins++
        prefs?.edit()?.putInt("st_finished", finished)?.putInt("st_wins", wins)?.apply()
    }

    fun reset() {
        started = 0; finished = 0; wins = 0
        prefs?.edit()?.putInt("st_started", 0)?.putInt("st_finished", 0)?.putInt("st_wins", 0)?.apply()
    }
}

/** Saved games and which one is open, so the app comes back exactly where it was. */
object GameSaves {
    private var store: SaveStore? = null
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        store = SaveStore(File(context.filesDir, "saves"))
        prefs = context.getSharedPreferences("rts_settings", Context.MODE_PRIVATE)
    }

    var activeId: String?
        get() = prefs?.getString("active_game", null)
        set(v) { prefs?.edit()?.putString("active_game", v)?.apply() }

    /** True while a game screen is open; lets a relaunch go straight back into it. */
    var inGame: Boolean
        get() = prefs?.getBoolean("in_game", false) ?: false
        set(v) { prefs?.edit()?.putBoolean("in_game", v)?.apply() }

    fun newId(): String = "g" + java.lang.Long.toString(System.currentTimeMillis(), 36)

    fun list(): List<SaveMeta> = store?.list() ?: emptyList()
    fun load(id: String): GameState? = store?.load(id)
    fun delete(id: String) { store?.delete(id) }
    fun deleteAll() { store?.deleteAll() }

    fun save(id: String, state: GameState) {
        val (title, subtitle) = describe(state)
        store?.save(id, state, title, subtitle)
    }

    fun describe(state: GameState): Pair<String, String> {
        val comps = state.players.count { Ai.isAi(it.kind) }
        val humans = state.players.filter { !Ai.isAi(it.kind) }
        val title = when {
            comps > 0 && humans.size == 1 ->
                "${humans[0].name} vs $comps computer${if (comps > 1) "s" else ""}"
            else -> "${state.players.size} players"
        }
        val alive = state.players.count { !it.bankrupt }
        return title to "Turn ${state.turnNumber} - $alive still in"
    }
}
