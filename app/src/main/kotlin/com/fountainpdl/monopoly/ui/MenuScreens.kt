package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.R
import com.fountainpdl.monopoly.engine.SaveMeta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun ScreenFrame(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    FountainBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("Back", onBack, Modifier.width(80.dp).height(40.dp))
                Spacer(Modifier.width(12.dp))
                Text(title, fontSize = 26.sp, fontWeight = FontWeight.Black, color = FP.GoldLight)
            }
            content()
        }
    }
}

// ------------------------------------------------------------------ main menu

@Composable
fun HomeScreen(
    latest: SaveMeta?,
    onContinue: () -> Unit,
    onNewGame: () -> Unit,
    onSaved: () -> Unit,
    onHowTo: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    FountainBackground {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.crest),
                contentDescription = "Road to Supremacy crest",
                modifier = Modifier.size(170.dp).clip(RoundedCornerShape(28.dp)),
            )
            Spacer(Modifier.height(12.dp))
            Text("ROAD TO", color = FP.Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp)
            Text("SUPREMACY", fontSize = 36.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = FP.GoldLight)
            Text(
                "Build your empire. Control the market. Claim the crown.",
                color = FP.Violet,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 22.dp),
            )
            if (latest != null) {
                GoldButton("CONTINUE", onContinue, Modifier.fillMaxWidth(), big = true)
                Text(
                    "${latest.title} - ${latest.subtitle}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
                GhostButton("New game", onNewGame, Modifier.fillMaxWidth())
            } else {
                GoldButton("NEW GAME", onNewGame, Modifier.fillMaxWidth(), big = true)
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("Saved games", onSaved, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            GhostButton("How to play", onHowTo, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Statistics", onStats, Modifier.weight(1f))
                GhostButton("Settings", onSettings, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("About", onAbout, Modifier.fillMaxWidth())
        }
    }
}

// ------------------------------------------------------------------ saved games

private fun formatTime(ms: Long): String =
    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(ms))

@Composable
fun SavedGamesScreen(onBack: () -> Unit, onResume: (SaveMeta) -> Unit) {
    var saves by remember { mutableStateOf(GameSaves.list()) }
    var pending by remember { mutableStateOf<String?>(null) }
    ScreenFrame("Saved games", onBack) {
        if (saves.isEmpty()) {
            Panel(Modifier.fillMaxWidth()) {
                Text("No saved games yet.", fontWeight = FontWeight.Bold)
                Text(
                    "Games save themselves after every move, so you can leave at any time and pick up where you stopped.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        saves.forEach { m ->
            Panel(Modifier.fillMaxWidth()) {
                Text(m.title, fontWeight = FontWeight.Black, fontSize = 18.sp, color = FP.GoldLight)
                Text(m.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Text(formatTime(m.updatedAt), color = FP.Violet, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton("Resume", { onResume(m) }, Modifier.weight(1f))
                    GhostButton(
                        if (pending == m.id) "Tap to confirm" else "Delete",
                        {
                            if (pending == m.id) {
                                GameSaves.delete(m.id)
                                saves = GameSaves.list()
                                pending = null
                            } else {
                                pending = m.id
                            }
                        },
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ settings

@Composable
private fun OptionRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            if (i == selected) GoldButton(label, { onSelect(i) }, Modifier.weight(1f))
            else GhostButton(label, { onSelect(i) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SettingToggle(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var sound by remember { mutableStateOf(SoundFx.enabled) }
    var confirmSaves by remember { mutableStateOf(false) }
    var confirmStats by remember { mutableStateOf(false) }
    ScreenFrame("Settings", onBack) {
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("Sound")
            SettingToggle("Sound effects", "Dice, coins, cards and more.", sound) {
                sound = it
                SoundFx.setSound(it)
            }
            Text("Volume", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            Slider(
                value = Settings.volume,
                onValueChange = { Settings.updateVolume(it) },
                onValueChangeFinished = { SoundFx.play(Sfx.COIN) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = FP.Gold,
                    activeTrackColor = FP.Gold,
                    inactiveTrackColor = FP.Card,
                ),
            )
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("Game speed")
            Text("Animations", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
            OptionRow(listOf("Normal", "Fast", "Instant"), Settings.animSpeed) { Settings.updateAnim(it) }
            Text("Computer players", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
            OptionRow(listOf("Relaxed", "Normal", "Quick"), Settings.compSpeed) { Settings.updateComp(it) }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("Board")
            Text("Text size on the board", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
            OptionRow(listOf("Normal", "Large", "Extra large"), Settings.boardText) { Settings.updateText(it) }
            Spacer(Modifier.height(8.dp))
            SettingToggle("High contrast board", "Paler tiles with black lettering.", Settings.highContrast) { Settings.updateContrast(it) }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("Device")
            SettingToggle("Keep screen on", "Stops the screen sleeping during a game.", Settings.keepAwake) { Settings.updateAwake(it) }
            SettingToggle("Vibration", "A small tap when you act.", Settings.haptics) { Settings.updateHaptics(it) }
        }
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("Data")
            GhostButton(
                if (confirmSaves) "Tap again to delete every saved game" else "Delete all saved games",
                {
                    if (confirmSaves) {
                        GameSaves.deleteAll()
                        GameSaves.inGame = false
                        confirmSaves = false
                    } else {
                        confirmSaves = true
                    }
                },
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            GhostButton(
                if (confirmStats) "Tap again to clear statistics" else "Reset statistics",
                {
                    if (confirmStats) {
                        Stats.reset()
                        confirmStats = false
                    } else {
                        confirmStats = true
                    }
                },
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            GhostButton("Reset settings", { Settings.resetAll(); sound = true }, Modifier.fillMaxWidth())
        }
    }
}

// ------------------------------------------------------------------ how to play

@Composable
private fun Rule(title: String, vararg lines: String) {
    Panel(Modifier.fillMaxWidth()) {
        SectionLabel(title)
        lines.forEach {
            Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 6.dp))
        }
    }
}

@Composable
fun HowToPlayScreen(onBack: () -> Unit) {
    ScreenFrame("How to play", onBack) {
        Rule(
            "The goal",
            "Be the last player with money. Buy properties, collect rent, build, trade, and drive everyone else into bankruptcy.",
            "Everyone starts with \u20A61,500,000 and collects \u20A6200,000 each time they pass GO.",
        )
        Rule(
            "Your turn",
            "Roll the dice and your token hops that many tiles. Doubles give you another roll, but three doubles in a row sends you to jail.",
            "Tap any property tile to see its deed, rents and owner.",
        )
        Rule(
            "Buying and auctions",
            "Land on an unowned property and you may buy it. If you decline, or cannot afford it, it goes to auction. Bidding goes around the table and every raise is at least \u20A610,000.",
        )
        Rule(
            "Rent and sets",
            "Land on someone's property and you pay rent. Own every street of one colour and the rent on unbuilt streets doubles.",
            "Railways pay more for each one the owner has. Utilities pay a multiple of your dice roll.",
        )
        Rule(
            "Building",
            "With a full colour set you can add houses, one at a time, building evenly across the set. Four houses become a hotel. Rent rises sharply with every building. There are only 32 houses and 12 hotels in the bank.",
        )
        Rule(
            "Mortgages",
            "Short of cash? Mortgage an unbuilt property for half its price. It earns no rent until you lift the mortgage by paying the loan plus 10%.",
        )
        Rule(
            "Trading",
            "Offer cash, properties and jail cards to another player at any time between rolls. Properties with buildings cannot be traded.",
        )
        Rule(
            "Jail",
            "You go to jail for landing on Go To Jail, drawing a jail card, or rolling three doubles. Get out by paying \u20A650,000, using a Get Out of Jail Free card, or rolling doubles. After three turns you pay and move.",
        )
        Rule(
            "Cards",
            "Chance and Community Chest cards can pay you, fine you, move you, or send you to jail. The card is shown in the middle of the board.",
        )
        Rule(
            "Debt and bankruptcy",
            "If you owe more than you have, sell buildings and mortgage properties to raise the money. If you still cannot pay, you are bankrupt. Your assets go to the player you owed, or are auctioned if you owed the bank.",
        )
    }
}

// ------------------------------------------------------------------ statistics and about

@Composable
fun StatsScreen(onBack: () -> Unit) {
    ScreenFrame("Statistics", onBack) {
        Panel(Modifier.fillMaxWidth()) {
            StatRow("Games started", Stats.started.toString())
            StatRow("Games finished", Stats.finished.toString())
            StatRow("Games won against the computer", Stats.wins.toString())
            val rate = if (Stats.finished > 0) Stats.wins * 100 / Stats.finished else 0
            StatRow("Win rate", "$rate%")
        }
        Text(
            "Only finished games count. A game you leave unfinished stays in Saved games.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Black, color = FP.GoldLight, fontSize = 18.sp)
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val version = remember {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    ScreenFrame("About", onBack) {
        Panel(Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(R.drawable.crest),
                contentDescription = null,
                modifier = Modifier.size(120.dp).clip(RoundedCornerShape(22.dp)).align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(10.dp))
            Text("Road to Supremacy", fontWeight = FontWeight.Black, fontSize = 22.sp, color = FP.GoldLight, modifier = Modifier.align(Alignment.CenterHorizontally))
            if (version.isNotEmpty()) {
                Text("Version $version", color = FP.Violet, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            Text(
                "A property trading game played in naira. Buy the city, build your empire and claim the crown.",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
            )
            Text(
                "\u00A9 2026 FountainPDL. All rights reserved.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
            )
        }
    }
}
