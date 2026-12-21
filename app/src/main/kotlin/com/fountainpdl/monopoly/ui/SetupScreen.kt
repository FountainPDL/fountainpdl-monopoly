package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
    var token by remember { mutableIntStateOf(0) }
    var jackpot by remember { mutableStateOf(false) }
    var doubleGo by remember { mutableStateOf(false) }
    var auctions by remember { mutableStateOf(true) }
    val total = if (mode == Mode.VS_AI) aiCount + 1 else humans
    val config = GameConfig()

    FountainBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("Back", onBack, Modifier.width(80.dp).height(40.dp))
                Spacer(Modifier.width(12.dp))
                Text("New game", fontSize = 26.sp, fontWeight = FontWeight.Black)
            }

            Panel(Modifier.fillMaxWidth()) {
                SectionLabel("Mode")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Vs computer", mode == Mode.VS_AI, Modifier.weight(1f)) { mode = Mode.VS_AI }
                    Choice("Pass and play", mode == Mode.PASS_AND_PLAY, Modifier.weight(1f)) {
                        mode = Mode.PASS_AND_PLAY
                    }
                }
            }

            if (mode == Mode.VS_AI) {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel("You")
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(16) },
                        label = { Text("Your name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(14.dp))
                    SectionLabel("Your token")
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (i in 0 until TOKEN_KINDS) {
                            val sel = i == token
                            val shape = RoundedCornerShape(14.dp)
                            Box(
                                Modifier
                                    .size(58.dp)
                                    .clip(shape)
                                    .background(if (sel) FP.Gold.copy(alpha = 0.22f) else FP.Card)
                                    .border(if (sel) 2.dp else 1.dp, if (sel) FP.Gold else FP.Violet.copy(alpha = 0.3f), shape)
                                    .clickable { token = i },
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(Modifier.size(42.dp)) {
                                    drawToken(i, Offset(size.width / 2f, size.height / 2f), size.minDimension, TokenColors[i])
                                }
                            }
                        }
                    }
                    Text(
                        TokenNames[token],
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel("Computer opponents")
                    Stepper(aiCount, 1, Setup.MAX_AI) { aiCount = it }
                    Spacer(Modifier.height(14.dp))
                    SectionLabel("Difficulty")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Easy", kind == PlayerKind.AI_EASY, Modifier.weight(1f)) { kind = PlayerKind.AI_EASY }
                        Choice("Normal", kind == PlayerKind.AI_NORMAL, Modifier.weight(1f)) { kind = PlayerKind.AI_NORMAL }
                        Choice("Hard", kind == PlayerKind.AI_HARD, Modifier.weight(1f)) { kind = PlayerKind.AI_HARD }
                    }
                }
            } else {
                Panel(Modifier.fillMaxWidth()) {
                    SectionLabel("Players")
                    Stepper(humans, GameState.MIN_PLAYERS, GameState.MAX_PLAYERS) { humans = it }
                }
            }

            Panel(Modifier.fillMaxWidth()) {
                SectionLabel("House rules")
                RuleToggle("Free Parking jackpot", "Taxes and fees collect in the middle. Land on Free Parking to win the pot.", jackpot) { jackpot = it }
                RuleToggle("Double GO", "Landing exactly on GO pays the salary twice.", doubleGo) { doubleGo = it }
                RuleToggle("Auctions", "Unbought properties go to auction.", auctions) { auctions = it }
            }

            Panel(Modifier.fillMaxWidth()) {
                SectionLabel("Game")
                Text("Players: $total", fontWeight = FontWeight.Bold)
                Text(
                    "Starting cash: ${config.currency.format(config.startingCash)}",
                    color = FP.Gold,
                    fontWeight = FontWeight.Bold,
                )
            }

            GoldButton(
                "START GAME",
                {
                    val seats = if (mode == Mode.VS_AI) {
                        Setup.vsAi(name.trim().ifBlank { "You" }, aiCount, kind, token)
                    } else {
                        List(humans) { Seat("Player ${it + 1}", PlayerKind.HUMAN) }
                    }
                    onStart(
                        GameState.create(
                            seats,
                            GameConfig(
                                seed = System.currentTimeMillis(),
                                freeParkingJackpot = jackpot,
                                doubleGoOnLanding = doubleGo,
                                auctionsEnabled = auctions,
                            ),
                        ),
                    )
                },
                Modifier.fillMaxWidth(),
                big = true,
            )
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (selected) GoldButton(label, onClick, modifier) else GhostButton(label, onClick, modifier)
}

@Composable
private fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GhostButton("-", { onChange(value - 1) }, Modifier.width(60.dp), enabled = value > min)
        Text(
            "$value",
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 28.dp),
        )
        GhostButton("+", { onChange(value + 1) }, Modifier.width(60.dp), enabled = value < max)
    }
}

@Composable
private fun RuleToggle(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
