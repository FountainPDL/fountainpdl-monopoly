package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.fountainpdl.monopoly.engine.PlayerKind

object FP {
    val Deep = Color(0xFF0B3C5D)
    val Deeper = Color(0xFF072A42)
    val Card = Color(0xFF123F5E)
    val Gold = Color(0xFFF2C14E)
    val Water = Color(0xFF8FD3F4)
}

private val fountainScheme = darkColorScheme(
    primary = FP.Gold,
    onPrimary = Color(0xFF1B1400),
    secondary = FP.Water,
    background = FP.Deeper,
    onBackground = Color.White,
    surface = FP.Deep,
    onSurface = Color.White,
    surfaceVariant = FP.Card,
    onSurfaceVariant = Color(0xFFD6E6F2),
)

@Composable
fun FountainTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = fountainScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content,
        )
    }
}

fun kindLabel(k: PlayerKind): String = when (k) {
    PlayerKind.HUMAN -> "Human"
    PlayerKind.AI_EASY -> "AI - Easy"
    PlayerKind.AI_NORMAL -> "AI - Normal"
    PlayerKind.AI_HARD -> "AI - Hard"
    PlayerKind.REMOTE -> "Remote"
}
