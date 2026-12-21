package com.fountainpdl.monopoly.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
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
import kotlin.math.abs

/** A short-lived "+N200K" or "-N50K" bubble on a player chip. */
private data class MoneyPopup(val id: Int, val playerId: Int, val amount: Int)

private sealed interface Sheet {
    data object None : Sheet
    data object Portfolio : Sheet
    data object Trade : Sheet
    data class Deed(val index: Int) : Sheet
}

@Composable
fun BoardScreen(state: GameState, onAction: (Action) -> Unit, onExit: () -> Unit) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    DisposableEffect(Settings.keepAwake) {
        view.keepScreenOn = Settings.keepAwake
        onDispose { view.keepScreenOn = false }
    }
    val anim = remember { BoardAnim(state.players.map { it.position }, state.rollCounter) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var sheet by remember { mutableStateOf<Sheet>(Sheet.None) }
    var prevProps by remember { mutableStateOf(state.properties) }
    val displayCash = remember { mutableStateMapOf<Int, Int>().also { m -> state.players.forEach { m[it.id] = it.cash } } }
    val popups = remember { mutableStateListOf<MoneyPopup>() }
    var popupSeq by remember { mutableIntStateOf(0) }

    val acting = state.players[state.actingId]
    val actingIsAi = Ai.isAi(acting.kind)
    // The human whose screen this is. In vs-AI games it stays the same person while computers play.
    val viewerId = if (!actingIsAi) {
        acting.id
    } else {
        state.players.firstOrNull { !Ai.isAi(it.kind) && !it.bankrupt }?.id ?: acting.id
    }
    val canAct = !actingIsAi && !anim.busy && state.phase != Phase.GAME_OVER
    val act: (Action) -> Unit = { a ->
        if (Settings.haptics && !actingIsAi) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onAction(a)
    }

    // Plays dice, hops and cards whenever a new roll arrives from the engine.
    LaunchedEffect(state.rollCounter) { anim.play(state) }

    // A golden ring pulses on any tile that was bought, built on or mortgaged.
    LaunchedEffect(state.properties) {
        val changed = state.properties.filter { (k, v) -> prevProps[k] != v }.keys.toList()
        val builtMore = changed.any { (state.properties[it]?.houses ?: 0) > (prevProps[it]?.houses ?: 0) }
        prevProps = state.properties
        if (changed.isNotEmpty()) {
            if (builtMore) SoundFx.play(Sfx.BUILD)
            anim.flash(changed)
        }
    }

    // Cash counters and +/- bubbles update once the turn's animation has finished.
    LaunchedEffect(state.players.map { it.cash }, anim.busy) {
        if (anim.busy) return@LaunchedEffect
        var up = false
        var down = false
        for (p in state.players) {
            val old = displayCash[p.id] ?: p.cash
            val delta = p.cash - old
            if (delta != 0) {
                popups.add(MoneyPopup(popupSeq++, p.id, delta))
                if (delta > 0) up = true else down = true
            }
            displayCash[p.id] = p.cash
        }
        if (up) SoundFx.play(Sfx.COIN) else if (down) SoundFx.play(Sfx.PAY)
    }

    // A tick for every auction bid, and a fanfare at the end.
    LaunchedEffect(state.auction?.currentBid) {
        if ((state.auction?.currentBid ?: 0) > 0) SoundFx.play(Sfx.BID)
    }

    // Auctions, trades and the end of the game take over the screen.
    LaunchedEffect(state.phase) {
        if (state.phase == Phase.AUCTION || state.phase == Phase.TRADE || state.phase == Phase.GAME_OVER) {
            sheet = Sheet.None
        }
        if (state.phase == Phase.GAME_OVER) SoundFx.play(Sfx.WIN)
    }

    // Computer players act on their own once the animations have finished.
    LaunchedEffect(state, anim.busy) {
        val p = state.players[state.actingId]
        if (!anim.busy && Ai.isAi(p.kind) && state.phase != Phase.GAME_OVER) {
            delay(Settings.compDelay())
            if (!anim.busy) Ai.choose(state)?.let { onAction(it) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        FountainBackground {
            Column(Modifier.fillMaxSize()) {
                TopBar(state, displayCash, popups, { popups.remove(it) }, onExit)

                BoardArea(
                    state = state,
                    anim = anim,
                    scale = scale,
                    offset = offset,
                    onTransform = { pan, zoom ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        offset = if (scale <= 1f) Offset.Zero else offset + pan
                    },
                    onTapTile = { idx ->
                        if (Board.spaces[idx].purchasePrice() != null) sheet = Sheet.Deed(idx)
                    },
                )

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActionPanel(
                        state = state,
                        anim = anim,
                        onAction = act,
                        onOpenProperties = { sheet = Sheet.Portfolio },
                        onOpenTrade = { sheet = Sheet.Trade },
                    )
                    LogPanel(state)
                }
            }
        }

        if (state.phase == Phase.AUCTION && !anim.busy) {
            AuctionOverlay(state, canAct, act)
        }
        if (state.phase == Phase.TRADE && !anim.busy) {
            TradeOfferOverlay(state, canAct, act)
        }

        when (val sh = sheet) {
            Sheet.None -> {}
            Sheet.Portfolio -> PortfolioSheet(
                state = state,
                viewerId = viewerId,
                canAct = canAct,
                onOpenDeed = { sheet = Sheet.Deed(it) },
                onTrade = if (state.phase == Phase.AWAIT_ROLL || state.phase == Phase.AWAIT_END_TURN) {
                    { sheet = Sheet.Trade }
                } else {
                    null
                },
                onClose = { sheet = Sheet.None },
            )
            Sheet.Trade -> TradeComposer(
                state = state,
                viewerId = viewerId,
                onPropose = { offer ->
                    sheet = Sheet.None
                    act(Action.ProposeTrade(offer))
                },
                onClose = { sheet = Sheet.None },
            )
            is Sheet.Deed -> DeedSheet(
                state = state,
                idx = sh.index,
                canAct = canAct,
                onAction = act,
                onClose = { sheet = Sheet.None },
            )
        }
    }
}

@Composable
private fun TopBar(
    state: GameState,
    displayCash: Map<Int, Int>,
    popups: List<MoneyPopup>,
    onPopupDone: (MoneyPopup) -> Unit,
    onExit: () -> Unit,
) {
    var soundOn by remember { mutableStateOf(SoundFx.enabled) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GhostButton("Menu", onExit, Modifier.width(64.dp).height(40.dp))
        Spacer(Modifier.width(4.dp))
        GhostButton(
            if (soundOn) "Sound" else "Muted",
            {
                soundOn = !soundOn
                SoundFx.setSound(soundOn)
            },
            Modifier.width(70.dp).height(40.dp),
        )
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.players.forEach { pl ->
                PlayerChip(
                    p = pl,
                    state = state,
                    shownCash = displayCash[pl.id] ?: pl.cash,
                    popup = popups.lastOrNull { q -> q.playerId == pl.id },
                    isActing = pl.id == state.actingId,
                    onPopupDone = onPopupDone,
                )
            }
        }
    }
}

@Composable
private fun PlayerChip(
    p: Player,
    state: GameState,
    shownCash: Int,
    popup: MoneyPopup?,
    isActing: Boolean,
    onPopupDone: (MoneyPopup) -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val color = TokenColors[p.tokenId % TokenColors.size]
    val cur = state.config.currency
    val cashCount by animateIntAsState(shownCash, tween(700), label = "cash")
    Row(
        Modifier
            .clip(shape)
            .background(if (isActing) FP.Card else FP.Panel.copy(alpha = 0.7f))
            .border(if (isActing) 2.dp else 1.dp, if (isActing) FP.Gold else FP.Violet.copy(alpha = 0.25f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(30.dp)) {
            drawToken(p.tokenId, Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.95f, color)
        }
        Spacer(Modifier.width(6.dp))
        Column {
            if (popup != null) {
                val pop = remember(popup.id) { Animatable(1.6f) }
                LaunchedEffect(popup.id) {
                    pop.animateTo(1f, tween(350))
                    delay(1100)
                    onPopupDone(popup)
                }
                Text(
                    (if (popup.amount > 0) "+" else "-") + cur.formatCompact(abs(popup.amount)),
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    color = if (popup.amount > 0) Color(0xFF6BFF9E) else FP.Red,
                    modifier = Modifier.graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    },
                )
            } else {
                Text(
                    if (p.bankrupt) "${p.name} (out)" else p.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (p.bankrupt) Color(0xFF8A82A8) else Color.White,
                )
            }
            Text(
                cur.formatCompact(cashCount),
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
    onTapTile: (Int) -> Unit,
) {
    val curScale by rememberUpdatedState(scale)
    val curOffset by rememberUpdatedState(offset)
    val tapHandler by rememberUpdatedState(onTapTile)

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ -> onTransform(pan, zoom) }
            }
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val w = size.width.toFloat()
                    val mid = Offset(w / 2f, w / 2f)
                    // undo the zoom and pan so the tap lands on the right tile
                    val local = (pos - mid - curOffset) / curScale + mid
                    val frame = w * BOARD_FRAME
                    val cell = (w - 2f * frame) / 11f
                    val lx = local.x - frame
                    val ly = local.y - frame
                    val col = (lx / cell).toInt()
                    val row = (ly / cell).toInt()
                    if (lx >= 0f && ly >= 0f && col in 0..10 && row in 0..10) {
                        val idx = (0 until Board.SIZE).firstOrNull { cellFor(it) == (col to row) }
                        if (idx != null) tapHandler(idx)
                    }
                }
            },
    ) {
        val frameDp = maxWidth * BOARD_FRAME
        val cellDp = (maxWidth - frameDp * 2f) / 11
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
            BoardCenter(state, anim, cellDp, frameDp)
        }
        anim.card?.let { c ->
            CardReveal(c, anim.cardWho, state.config.currency, anim.cardAuto) { anim.cardDismissed = true }
        }
    }
}

/** Everything that lives on top of the tray: the dice, the status line and the Free Parking pot. */
@Composable
private fun BoardCenter(state: GameState, anim: BoardAnim, cell: Dp, frame: Dp) {
    val roll = anim.shownRoll ?: DiceRoll(5, 2)
    val tray = cell * 9
    val status = when {
        state.phase == Phase.GAME_OVER -> state.log.lastOrNull() ?: ""
        anim.busy -> "Rolling..."
        else -> state.log.lastOrNull() ?: "Roll the dice to begin"
    }
    Box(Modifier.fillMaxSize().padding(frame + cell)) {
        Text(
            status,
            color = FP.GoldLight,
            fontFamily = Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (cell.value * 0.34f).sp,
            textAlign = TextAlign.End,
            maxLines = 2,
            lineHeight = (cell.value * 0.40f).sp,
            modifier = Modifier.align(Alignment.TopEnd).width(tray * 0.46f).padding(top = cell * 0.3f, end = cell * 0.3f),
        )
        Column(
            Modifier.align(Alignment.TopStart).offset(x = tray * 0.03f, y = tray * 0.46f),
            verticalArrangement = Arrangement.spacedBy(cell * 0.1f),
        ) {
            Dice3D(roll.a, anim.diceProgress, anim.diceSeed, Modifier.size(cell * 1.95f))
            Dice3D(roll.b, anim.diceProgress, anim.diceSeed + 5, Modifier.size(cell * 1.95f))
        }
        if (state.freeParkingPot > 0) {
            Text(
                "Free Parking: ${state.config.currency.formatCompact(state.freeParkingPot)}",
                color = FP.GoldLight,
                fontFamily = Serif,
                fontWeight = FontWeight.Bold,
                fontSize = (cell.value * 0.34f).sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = cell * 0.2f),
            )
        }
    }
}

@Composable
private fun ManageRow(
    state: GameState,
    onOpenProperties: () -> Unit,
    onOpenTrade: () -> Unit,
    canTrade: Boolean,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton("Properties", onOpenProperties, Modifier.weight(1f))
        if (canTrade) GhostButton("Trade", onOpenTrade, Modifier.weight(1f))
    }
}

@Composable
private fun ActionPanel(
    state: GameState,
    anim: BoardAnim,
    onAction: (Action) -> Unit,
    onOpenProperties: () -> Unit,
    onOpenTrade: () -> Unit,
) {
    val p = state.players[state.actingId]
    val cur = state.config.currency
    Panel(Modifier.fillMaxWidth()) {
        if (state.phase == Phase.GAME_OVER) {
            val w = state.players.firstOrNull { it.id == state.winnerId }
            Text("${w?.name ?: "Nobody"} wins!", fontSize = 24.sp, fontWeight = FontWeight.Black, color = FP.Gold)
            Text("Road to Supremacy complete.", color = FP.Violet)
            return@Panel
        }
        val title = when (state.phase) {
            Phase.AUCTION -> "${p.name} to bid"
            Phase.DEBT -> "${p.name} must pay"
            Phase.TRADE -> "${p.name} to respond"
            else -> if (p.name == "You") "Your turn" else "${p.name}'s turn"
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
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = FP.Gold)
                state.lastRoll?.let {
                    Text("Last roll: ${it.a} + ${it.b} = ${it.total}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (Ai.isAi(p.kind)) {
            Text(if (anim.busy) "Playing..." else "Thinking...", color = FP.Violet)
            Spacer(Modifier.height(8.dp))
            GhostButton("My properties", onOpenProperties, Modifier.fillMaxWidth())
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
                Spacer(Modifier.height(8.dp))
                ManageRow(state, onOpenProperties, onOpenTrade, true)
            }
            Phase.AWAIT_BUY_DECISION -> {
                val sp = Board.spaces[p.position]
                val price = sp.purchasePrice() ?: 0
                Text(sp.name, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text("For sale: ${cur.format(price)}", color = FP.Gold, fontWeight = FontWeight.Bold)
                Text("Skip it and the property goes to auction.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton("BUY", { onAction(Action.BuyProperty) }, Modifier.weight(1f), big = true)
                    GhostButton("Auction", { onAction(Action.DeclineProperty) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                GhostButton("Raise cash (properties)", onOpenProperties, Modifier.fillMaxWidth())
            }
            Phase.AWAIT_END_TURN -> {
                GoldButton("END TURN", { onAction(Action.EndTurn) }, Modifier.fillMaxWidth(), big = true)
                Spacer(Modifier.height(8.dp))
                ManageRow(state, onOpenProperties, onOpenTrade, true)
            }
            Phase.DEBT -> {
                val d = state.debts.firstOrNull()
                if (d != null) {
                    val to = d.creditorId?.let { state.players[it].name } ?: "the bank"
                    Text("You owe ${cur.format(d.amount)} to $to", fontWeight = FontWeight.Bold, color = FP.Red)
                    Text("Your cash: ${cur.format(p.cash)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    GoldButton("PAY ${cur.formatCompact(d.amount)}", { onAction(Action.PayDebt) }, Modifier.fillMaxWidth(), enabled = p.cash >= d.amount, big = true)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("Raise cash", onOpenProperties, Modifier.weight(1f))
                        GhostButton("Give up", { onAction(Action.DeclareBankruptcy(p.id)) }, Modifier.weight(1f))
                    }
                }
            }
            Phase.AUCTION -> Text("Auction in progress.", color = FP.Violet)
            Phase.TRADE -> Text("Trade offer waiting for an answer.", color = FP.Violet)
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
