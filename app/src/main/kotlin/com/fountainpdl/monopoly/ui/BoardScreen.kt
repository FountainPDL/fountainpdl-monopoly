package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.engine.Action
import com.fountainpdl.monopoly.engine.Ai
import com.fountainpdl.monopoly.engine.Board
import com.fountainpdl.monopoly.engine.DiceRoll
import com.fountainpdl.monopoly.engine.GameState
import com.fountainpdl.monopoly.engine.Phase
import com.fountainpdl.monopoly.engine.Player
import com.fountainpdl.monopoly.engine.purchasePrice
import kotlinx.coroutines.delay

@Composable
fun BoardScreen(state: GameState, onAction: (Action) -> Unit, onExit: () -> Unit) {
    val anim = remember { BoardAnim(state.players.map { it.position }) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // Plays dice, hops and cards whenever a new roll arrives from the engine.
    LaunchedEffect(state.rollCounter) { anim.play(state) }

    // Computer players act on their own once the animations have finished.
    LaunchedEffect(state, anim.busy) {
        val p = state.players[state.currentPlayerId]
        if (!anim.busy && Ai.isAi(p.kind) && state.phase != Phase.GAME_OVER) {
            delay(800)
            if (!anim.busy) Ai.choose(state)?.let { onAction(it) }
        }
    }

    FountainBackground {
        Column(Modifier.fillMaxSize()) {
            TopBar(state, onExit)

            BoardArea(
                state = state,
                anim = anim,
                scale = scale,
                offset = offset,
                onTransform = { pan, zoom ->
                    scale = (scale * zoom).coerceIn(1f, 4f)
                    offset = if (scale <= 1f) Offset.Zero else offset + pan
                },
            )

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionPanel(state, anim, onAction)
                LogPanel(state)
            }
        }
    }
}

@Composable
private fun TopBar(state: GameState, onExit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GhostButton("Menu", onExit, Modifier.width(72.dp).height(40.dp))
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.players.forEach { PlayerChip(it, state, it.id == state.currentPlayerId) }
        }
    }
}

@Composable
private fun PlayerChip(p: Player, state: GameState, isCurrent: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    val color = TokenColors[p.tokenId % TokenColors.size]
    Row(
        Modifier
            .clip(shape)
            .background(if (isCurrent) FP.Card else FP.Panel.copy(alpha = 0.7f))
            .border(if (isCurrent) 2.dp else 1.dp, if (isCurrent) FP.Gold else FP.Violet.copy(alpha = 0.25f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(30.dp)) {
            drawToken(p.tokenId, Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.95f, color)
        }
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                if (p.bankrupt) "${p.name} (out)" else p.name,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (p.bankrupt) Color(0xFF8A82A8) else Color.White,
            )
            Text(
                state.config.currency.formatCompact(p.cash),
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = FP.Gold,
            )
        }
    }
}

@Composable
private fun BoardArea(
    state: GameState,
    anim: BoardAnim,
    scale: Float,
    offset: Offset,
    onTransform: (Offset, Float) -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ -> onTransform(pan, zoom) }
            },
    ) {
        val cellDp = maxWidth / 11
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        ) {
            BoardCanvas(state, anim, Modifier.fillMaxSize())
            BoardCenter(state, anim, cellDp)
        }
        anim.card?.let { c ->
            CardReveal(c, anim.cardWho, state.config.currency, anim.cardAuto) { anim.cardDismissed = true }
        }
    }
}

@Composable
private fun BoardCenter(state: GameState, anim: BoardAnim, cell: Dp) {
    val roll = anim.shownRoll ?: DiceRoll(5, 2)
    val status = when {
        state.phase == Phase.GAME_OVER -> state.log.lastOrNull() ?: ""
        anim.busy -> "Rolling..."
        else -> state.log.lastOrNull() ?: "Roll the dice to begin"
    }
    Column(
        Modifier.fillMaxSize().padding(cell),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ROAD TO", color = FP.Gold, fontWeight = FontWeight.Bold, fontSize = (cell.value * 0.40f).sp, letterSpacing = 4.sp)
        Text("SUPREMACY", color = Color.White, fontWeight = FontWeight.Black, fontSize = (cell.value * 0.72f).sp, letterSpacing = 2.sp)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(cell * 0.2f)) {
                Dice3D(roll.a, anim.diceProgress, anim.diceSeed, Modifier.size(cell * 2.3f))
                Dice3D(roll.b, anim.diceProgress, anim.diceSeed + 5, Modifier.size(cell * 2.3f))
            }
        }
        Text(
            status,
            color = FP.Violet,
            fontSize = (cell.value * 0.38f).sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = (cell.value * 0.44f).sp,
        )
        Spacer(Modifier.height(cell * 1.9f))
    }
}

@Composable
private fun ActionPanel(state: GameState, anim: BoardAnim, onAction: (Action) -> Unit) {
    val p = state.players[state.currentPlayerId]
    val cur = state.config.currency
    Panel(Modifier.fillMaxWidth()) {
        if (state.phase == Phase.GAME_OVER) {
            val w = state.players.firstOrNull { it.id == state.winnerId }
            Text("${w?.name ?: "Nobody"} wins!", fontSize = 24.sp, fontWeight = FontWeight.Black, color = FP.Gold)
            Text("Road to Supremacy complete.", color = FP.Violet)
            return@Panel
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(34.dp)) {
                drawToken(
                    p.tokenId,
                    Offset(size.width / 2f, size.height / 2f),
                    size.minDimension * 0.95f,
                    TokenColors[p.tokenId % TokenColors.size],
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("${p.name}'s turn", fontSize = 18.sp, fontWeight = FontWeight.Black, color = FP.Gold)
                state.lastRoll?.let {
                    Text("Last roll: ${it.a} + ${it.b} = ${it.total}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (Ai.isAi(p.kind)) {
            Text(if (anim.busy) "Playing..." else "Thinking...", color = FP.Violet)
            return@Panel
        }
        if (anim.busy) {
            Text("Playing...", color = FP.Violet)
            return@Panel
        }

        when (state.phase) {
            Phase.AWAIT_ROLL -> {
                if (p.inJail) {
                    Text("In jail (turn ${p.jailTurns + 1} of 3)", color = FP.Violet)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (p.cash >= state.config.jailFine) {
                            GhostButton("Pay ${cur.formatCompact(state.config.jailFine)}", { onAction(Action.PayJailFine) }, Modifier.weight(1f))
                        }
                        if (p.jailCards > 0) {
                            GhostButton("Use card", { onAction(Action.UseJailCard) }, Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                GoldButton(
                    if (p.inJail) "ROLL FOR DOUBLES" else "ROLL DICE",
                    { onAction(Action.RollDice) },
                    Modifier.fillMaxWidth(),
                    big = true,
                )
            }
            Phase.AWAIT_BUY_DECISION -> {
                val sp = Board.spaces[p.position]
                val price = sp.purchasePrice() ?: 0
                Text(sp.name, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text("For sale: ${cur.format(price)}", color = FP.Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton("BUY", { onAction(Action.BuyProperty) }, Modifier.weight(1f), big = true)
                    GhostButton("Skip", { onAction(Action.DeclineProperty) }, Modifier.weight(1f))
                }
            }
            Phase.AWAIT_END_TURN -> {
                GoldButton("END TURN", { onAction(Action.EndTurn) }, Modifier.fillMaxWidth(), big = true)
            }
            else -> {}
        }
    }
}

@Composable
private fun LogPanel(state: GameState) {
    Panel(Modifier.fillMaxWidth()) {
        SectionLabel("Recent")
        val lines = state.log.takeLast(5).reversed()
        if (lines.isEmpty()) {
            Text("Nothing yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        lines.forEachIndexed { i, line ->
            Text(
                line,
                fontSize = 12.sp,
                color = if (i == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 1.dp),
            )
        }
    }
}
