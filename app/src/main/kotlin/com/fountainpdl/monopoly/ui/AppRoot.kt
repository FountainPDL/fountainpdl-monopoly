package com.fountainpdl.monopoly.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fountainpdl.monopoly.engine.Engine
import com.fountainpdl.monopoly.engine.GameState

private sealed interface Screen {
    data object Home : Screen
    data object Setup : Screen
    data class InGame(val state: GameState) : Screen
}

@Composable
fun AppRoot() {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    when (val s = screen) {
        Screen.Home -> HomeScreen(onNewGame = { screen = Screen.Setup })
        Screen.Setup -> {
            BackHandler { screen = Screen.Home }
            SetupScreen(onBack = { screen = Screen.Home }, onStart = { screen = Screen.InGame(it) })
        }
        is Screen.InGame -> {
            BackHandler { screen = Screen.Home }
            BoardScreen(
                state = s.state,
                onAction = { a -> screen = Screen.InGame(Engine.apply(s.state, a)) },
                onExit = { screen = Screen.Home },
            )
        }
    }
}
