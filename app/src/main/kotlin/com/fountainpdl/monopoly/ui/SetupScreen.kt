package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.engine.GameConfig
import com.fountainpdl.monopoly.engine.GameState
import com.fountainpdl.monopoly.engine.PlayerKind
import com.fountainpdl.monopoly.engine.Seat
import com.fountainpdl.monopoly.engine.Setup

private enum class Mode { VS_AI, PASS_AND_PLAY }

@Composable
fun SetupScreen(onBack: () -> Unit, onStart: (GameState) -> Unit) {
    var mode by remember { mutableStateOf(Mode.VS_AI) }
    var name by remember { mutableStateOf("") }
    var aiCount by remember { mutableIntStateOf(3) }
    var humans by remember { mutableIntStateOf(2) }
    var kind by remember { mutableStateOf(PlayerKind.AI_NORMAL) }
    val total = if (mode == Mode.VS_AI) aiCount + 1 else humans
    val config = GameConfig()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("New game", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Vs AI", mode == Mode.VS_AI, Modifier.weight(1f)) { mode = Mode.VS_AI }
            Choice("Pass and play", mode == Mode.PASS_AND_PLAY, Modifier.weight(1f)) {
                mode = Mode.PASS_AND_PLAY
            }
        }
        Spacer(Modifier.height(20.dp))

        if (mode == Mode.VS_AI) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(16) },
                label = { Text("Your name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            Label("Computer opponents")
            Stepper(aiCount, 1, Setup.MAX_AI) { aiCount = it }
            Spacer(Modifier.height(20.dp))
            Label("Difficulty")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Easy", kind == PlayerKind.AI_EASY, Modifier.weight(1f)) { kind = PlayerKind.AI_EASY }
                Choice("Normal", kind == PlayerKind.AI_NORMAL, Modifier.weight(1f)) { kind = PlayerKind.AI_NORMAL }
                Choice("Hard", kind == PlayerKind.AI_HARD, Modifier.weight(1f)) { kind = PlayerKind.AI_HARD }
            }
        } else {
            Label("Players")
            Stepper(humans, GameState.MIN_PLAYERS, GameState.MAX_PLAYERS) { humans = it }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Total players: $total   Starting cash: ${config.currency.format(config.startingCash)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                val seats = if (mode == Mode.VS_AI) {
                    Setup.vsAi(name.trim().ifBlank { "You" }, aiCount, kind)
                } else {
                    List(humans) { Seat("Player ${it + 1}", PlayerKind.HUMAN) }
                }
                onStart(GameState.create(seats, GameConfig(seed = System.currentTimeMillis())))
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Start game", fontSize = 18.sp) }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = FP.Violet, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(label) }
    }
}

@Composable
private fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { onChange(value - 1) }, enabled = value > min) { Text("-") }
        Text(
            "$value",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        OutlinedButton(onClick = { onChange(value + 1) }, enabled = value < max) { Text("+") }
    }
}
