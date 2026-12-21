package com.fountainpdl.monopoly.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fountainpdl.monopoly.engine.Ai
import com.fountainpdl.monopoly.engine.Engine
import com.fountainpdl.monopoly.engine.GameState
import com.fountainpdl.monopoly.engine.Phase
import com.fountainpdl.monopoly.engine.SaveMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface Screen {
    data object Home : Screen
    data object Setup : Screen
    data object Saved : Screen
    data object HowTo : Screen
    data object StatsScreen : Screen
    data object SettingsScreen : Screen
    data object About : Screen
    data class InGame(val id: String, val state: GameState) : Screen
}

/** After the app was closed or killed in the middle of a game, go straight back into it. */
private fun startScreen(): Screen {
    if (!GameSaves.inGame) return Screen.Home
    val id = GameSaves.activeId ?: return Screen.Home
    val st = GameSaves.load(id) ?: return Screen.Home
    return if (st.phase == Phase.GAME_OVER) Screen.Home else Screen.InGame(id, st)
}

@Composable
fun AppRoot() {
    var screen by remember { mutableStateOf<Screen>(startScreen()) }
    var latest by remember { mutableStateOf<SaveMeta?>(GameSaves.list().firstOrNull()) }

    fun openGame(id: String, st: GameState) {
        GameSaves.activeId = id
        GameSaves.inGame = true
        screen = Screen.InGame(id, st)
    }

    fun goHome() {
        GameSaves.inGame = false
        latest = GameSaves.list().firstOrNull()
        screen = Screen.Home
    }

    when (val s = screen) {
        Screen.Home -> HomeScreen(
            latest = latest,
            onContinue = {
                val m = latest
                val st = if (m != null) GameSaves.load(m.id) else null
                if (m != null && st != null) openGame(m.id, st)
            },
            onNewGame = { screen = Screen.Setup },
            onSaved = { screen = Screen.Saved },
            onHowTo = { screen = Screen.HowTo },
            onStats = { screen = Screen.StatsScreen },
            onSettings = { screen = Screen.SettingsScreen },
            onAbout = { screen = Screen.About },
        )
        Screen.Setup -> {
            BackHandler { goHome() }
            SetupScreen(
                onBack = { goHome() },
                onStart = { st ->
                    Stats.recordStart()
                    val id = GameSaves.newId()
                    GameSaves.save(id, st)
                    openGame(id, st)
                },
            )
        }
        Screen.Saved -> {
            BackHandler { goHome() }
            SavedGamesScreen(
                onBack = { goHome() },
                onResume = { m ->
                    val st = GameSaves.load(m.id)
                    if (st != null) openGame(m.id, st)
                },
            )
        }
        Screen.HowTo -> {
            BackHandler { goHome() }
            HowToPlayScreen(onBack = { goHome() })
        }
        Screen.StatsScreen -> {
            BackHandler { goHome() }
            StatsScreen(onBack = { goHome() })
        }
        Screen.SettingsScreen -> {
            BackHandler { goHome() }
            SettingsScreen(onBack = { goHome() })
        }
        Screen.About -> {
            BackHandler { goHome() }
            AboutScreen(onBack = { goHome() })
        }
        is Screen.InGame -> {
            BackHandler { goHome() }
            // Save after every move; when the game ends, record the result and clear the save.
            LaunchedEffect(s.state) {
                val st = s.state
                if (st.phase == Phase.GAME_OVER) {
                    val winner = st.players.firstOrNull { it.id == st.winnerId }
                    val vsComputer = st.players.any { Ai.isAi(it.kind) }
                    Stats.recordFinish(vsComputer && winner != null && !Ai.isAi(winner.kind))
                    withContext(Dispatchers.IO) { GameSaves.delete(s.id) }
                    GameSaves.inGame = false
                } else {
                    withContext(Dispatchers.IO) { GameSaves.save(s.id, st) }
                }
            }
            BoardScreen(
                state = s.state,
                onAction = { a -> screen = Screen.InGame(s.id, Engine.apply(s.state, a)) },
                onExit = { goHome() },
            )
        }
    }
}
