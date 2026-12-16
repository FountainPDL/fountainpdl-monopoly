package com.fountainpdl.monopoly.ui

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.engine.Action
import com.fountainpdl.monopoly.engine.Board
import com.fountainpdl.monopoly.engine.ColorGroup
import com.fountainpdl.monopoly.engine.Economy
import com.fountainpdl.monopoly.engine.Engine
import com.fountainpdl.monopoly.engine.GameState
import com.fountainpdl.monopoly.engine.Railroad
import com.fountainpdl.monopoly.engine.Rules
import com.fountainpdl.monopoly.engine.Space
import com.fountainpdl.monopoly.engine.Street
import com.fountainpdl.monopoly.engine.TradeOffer
import com.fountainpdl.monopoly.engine.Utility
import com.fountainpdl.monopoly.engine.purchasePrice

// ------------------------------------------------------------------ shared pieces

/** A full-screen dimmed layer with a sheet that slides up from the bottom. */
@Composable
fun ModalSheet(onClose: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val close by rememberUpdatedState(onClose)
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .pointerInput(Unit) { detectTapGestures { close?.invoke() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .clip(shape)
                .background(FP.Panel)
                .border(1.dp, FP.Violet.copy(alpha = 0.3f), shape)
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            content = content,
        )
    }
}

private fun groupColorOf(sp: Space): Color = when (sp) {
    is Street -> GroupColors.getValue(sp.group)
    is Railroad -> Color(0xFF3A2A7A)
    is Utility -> Color(0xFF2A3A7A)
    else -> FP.Purple
}

private fun textOnGroup(sp: Space): Color =
    if (sp is Street && (sp.group == ColorGroup.LIGHT_BLUE || sp.group == ColorGroup.YELLOW)) Color(0xFF14102B) else Color.White

private fun groupLabel(g: ColorGroup): String = when (g) {
    ColorGroup.BROWN -> "Brown"
    ColorGroup.LIGHT_BLUE -> "Light blue"
    ColorGroup.PINK -> "Pink"
    ColorGroup.ORANGE -> "Orange"
    ColorGroup.RED -> "Red"
    ColorGroup.YELLOW -> "Yellow"
    ColorGroup.GREEN -> "Green"
    ColorGroup.DARK_BLUE -> "Dark blue"
}

@Composable
fun DeedHeader(sp: Space) {
    val kind = when (sp) {
        is Street -> "TITLE DEED"
        is Railroad -> "RAILWAY"
        is Utility -> "UTILITY"
        else -> ""
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(groupColorOf(sp))
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(kind, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = textOnGroup(sp).copy(alpha = 0.8f))
            Text(sp.name, fontSize = 22.sp, fontWeight = FontWeight.Black, color = textOnGroup(sp), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .then(if (highlight) Modifier.background(FP.Gold.copy(alpha = 0.16f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.Bold, color = if (highlight) FP.Gold else Color.White, fontSize = 14.sp)
    }
}

@Composable
private fun TokenDot(tokenId: Int, size: Int = 28) {
    Canvas(Modifier.size(size.dp)) {
        drawToken(tokenId, Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension * 0.95f, TokenColors[tokenId % TokenColors.size])
    }
}

@Composable
private fun BuildingsRow(houses: Int) {
    if (houses <= 0) return
    Canvas(Modifier.height(26.dp).width(if (houses >= 5) 40.dp else (28 * houses).dp)) {
        if (houses >= 5) {
            drawHotel(Offset(size.width / 2f, size.height / 2f), size.height * 0.9f)
        } else {
            for (i in 0 until houses) {
                drawHouse(Offset(size.height * (0.5f + i * 1.0f), size.height / 2f), size.height * 0.8f)
            }
        }
    }
}

private fun buildingText(houses: Int, mortgaged: Boolean): String = when {
    mortgaged -> "Mortgaged"
    houses >= 5 -> "Hotel"
    houses == 1 -> "1 house"
    houses > 1 -> "$houses houses"
    else -> ""
}

// ------------------------------------------------------------------ deed

@Composable
fun DeedSheet(state: GameState, idx: Int, canAct: Boolean, onAction: (Action) -> Unit, onClose: () -> Unit) {
    val sp = Board.spaces[idx]
    val ps = state.properties[idx]
    val cur = state.config.currency
    val owner = ps?.ownerId?.let { state.players[it] }
    ModalSheet(onClose) {
        DeedHeader(sp)
        Spacer(Modifier.height(10.dp))
        when (sp) {
            is Street -> {
                val h = ps?.houses ?: 0
                val full = owner != null && Rules.ownsFullSet(state, owner.id, sp.group)
                InfoRow("Rent", cur.format(sp.rents[0]), h == 0 && !full)
                InfoRow("Rent with full set", cur.format(sp.rents[0] * 2), h == 0 && full)
                InfoRow("With 1 house", cur.format(sp.rents[1]), h == 1)
                InfoRow("With 2 houses", cur.format(sp.rents[2]), h == 2)
                InfoRow("With 3 houses", cur.format(sp.rents[3]), h == 3)
                InfoRow("With 4 houses", cur.format(sp.rents[4]), h == 4)
                InfoRow("With hotel", cur.format(sp.rents[5]), h == 5)
                InfoRow("House or hotel costs", cur.format(sp.houseCost))
                InfoRow("Mortgage value", cur.format(sp.mortgageValue))
            }
            is Railroad -> {
                val n = Board.spaces.filterIsInstance<Railroad>().count { Rules.owner(state, it.index) == owner?.id && owner != null }
                for (i in 0..3) InfoRow("${i + 1} railway${if (i > 0) "s" else ""} owned", cur.format(Board.RAILROAD_RENT[i]), n == i + 1)
                InfoRow("Mortgage value", cur.format(sp.mortgageValue))
            }
            is Utility -> {
                val n = Board.spaces.filterIsInstance<Utility>().count { Rules.owner(state, it.index) == owner?.id && owner != null }
                InfoRow("1 utility owned", "${Board.UTILITY_MULTIPLIER[0]} x dice x ${cur.format(1000)}", n == 1)
                InfoRow("2 utilities owned", "${Board.UTILITY_MULTIPLIER[1]} x dice x ${cur.format(1000)}", n == 2)
                InfoRow("Mortgage value", cur.format(sp.mortgageValue))
            }
            else -> {}
        }
        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (owner != null) {
                TokenDot(owner.tokenId)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Owned by ${owner.name}", fontWeight = FontWeight.Bold)
                    val t = buildingText(ps?.houses ?: 0, ps?.mortgaged ?: false)
                    if (t.isNotEmpty()) Text(t, color = if (ps?.mortgaged == true) FP.Red else FP.Gold, fontSize = 13.sp)
                }
                BuildingsRow(ps?.houses ?: 0)
            } else {
                Text("Unowned - ${cur.format(sp.purchasePrice() ?: 0)}", fontWeight = FontWeight.Bold, color = FP.Gold)
            }
        }

        if (canAct && owner != null && owner.id == state.actingId) {
            Spacer(Modifier.height(12.dp))
            if (sp is Street) {
                if (!Rules.ownsFullSet(state, owner.id, sp.group)) {
                    Text("Own every ${groupLabel(sp.group).lowercase()} street to start building.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                }
                val build = Action.Build(idx)
                val sell = Action.SellBuilding(idx)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton("Build ${cur.formatCompact(sp.houseCost)}", { onAction(build) }, Modifier.weight(1f), enabled = Engine.isLegal(state, build))
                    GhostButton("Sell +${cur.formatCompact(sp.houseCost / 2)}", { onAction(sell) }, Modifier.weight(1f), enabled = Engine.isLegal(state, sell))
                }
                Spacer(Modifier.height(8.dp))
            }
            val mort = Action.Mortgage(idx)
            val unmort = Action.Unmortgage(idx)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("Mortgage +${cur.formatCompact(Rules.mortgageValue(idx))}", { onAction(mort) }, Modifier.weight(1f), enabled = Engine.isLegal(state, mort))
                GhostButton("Unmortgage -${cur.formatCompact(Rules.unmortgageCost(idx))}", { onAction(unmort) }, Modifier.weight(1f), enabled = Engine.isLegal(state, unmort))
            }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton("Close", onClose, Modifier.fillMaxWidth())
    }
}

// ------------------------------------------------------------------ properties

@Composable
private fun PropertyRow(state: GameState, idx: Int, onClick: () -> Unit) {
    val sp = Board.spaces[idx]
    val ps = state.properties.getValue(idx)
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(shape)
            .background(FP.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp).background(groupColorOf(sp), CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(sp.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        val t = buildingText(ps.houses, ps.mortgaged)
        if (t.isNotEmpty()) {
            Text(t, color = if (ps.mortgaged) FP.Red else FP.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
        }
        BuildingsRow(ps.houses)
    }
}

@Composable
fun PortfolioSheet(
    state: GameState,
    viewerId: Int,
    canAct: Boolean,
    onOpenDeed: (Int) -> Unit,
    onTrade: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val cur = state.config.currency
    val me = state.players[viewerId]
    val mine = Rules.ownedBy(state, viewerId)
    val debt = state.debts.firstOrNull()
    ModalSheet(onClose) {
        Text("${me.name}'s properties", fontSize = 20.sp, fontWeight = FontWeight.Black, color = FP.Gold)
        Spacer(Modifier.height(8.dp))
        InfoRow("Cash", cur.format(me.cash))
        InfoRow("Net worth", cur.format(Rules.netWorth(state, viewerId)))
        if (debt != null && debt.debtorId == viewerId) {
            Spacer(Modifier.height(6.dp))
            Text(
                "You owe ${cur.format(debt.amount)}. Sell buildings or mortgage properties until you have enough, then pay.",
                color = FP.Red,
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        if (mine.isEmpty()) {
            Text("You do not own any properties yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        for (g in ColorGroup.entries) {
            val inGroup = mine.filter { (Board.spaces[it] as? Street)?.group == g }
            if (inGroup.isEmpty()) continue
            val total = Board.streetsIn(g).size
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Box(Modifier.size(12.dp).background(GroupColors.getValue(g), CircleShape))
                Spacer(Modifier.width(8.dp))
                Text("${groupLabel(g)} ${inGroup.size}/$total", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = FP.Violet)
                if (inGroup.size == total) Text("  SET", fontWeight = FontWeight.Black, fontSize = 12.sp, color = FP.Gold)
            }
            inGroup.forEach { PropertyRow(state, it, { onOpenDeed(it) }) }
        }
        val rails = mine.filter { Board.spaces[it] is Railroad }
        if (rails.isNotEmpty()) {
            Text("Railways ${rails.size}/4", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = FP.Violet, modifier = Modifier.padding(top = 8.dp))
            rails.forEach { PropertyRow(state, it, { onOpenDeed(it) }) }
        }
        val utils = mine.filter { Board.spaces[it] is Utility }
        if (utils.isNotEmpty()) {
            Text("Utilities ${utils.size}/2", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = FP.Violet, modifier = Modifier.padding(top = 8.dp))
            utils.forEach { PropertyRow(state, it, { onOpenDeed(it) }) }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onTrade != null && canAct) GoldButton("Trade", onTrade, Modifier.weight(1f))
            GhostButton("Close", onClose, Modifier.weight(1f))
        }
    }
}

// ------------------------------------------------------------------ auction

@Composable
fun AuctionOverlay(state: GameState, canAct: Boolean, onAction: (Action) -> Unit) {
    val a = state.auction ?: return
    val sp = Board.spaces[a.spaceIndex]
    val cur = state.config.currency
    val shownBid by animateIntAsState(a.currentBid, tween(450), label = "bid")
    val actor = state.players[a.toAct]
    val high = a.highBidderId?.let { state.players[it] }

    ModalSheet(null) {
        Text("AUCTION", color = FP.Violet, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        DeedHeader(sp)
        Spacer(Modifier.height(10.dp))
        Text("Price ${cur.format(sp.purchasePrice() ?: 0)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(
            if (a.currentBid == 0) "No bids yet" else cur.format(shownBid),
            fontSize = 34.sp,
            fontWeight = FontWeight.Black,
            color = FP.Gold,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Text(
            if (high != null) "High bidder: ${high.name}" else "Bidding opens at ${cur.formatCompact(Economy.AUCTION_STEP)}",
            color = FP.Violet,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (p in state.players.filter { !it.bankrupt }) {
                val inIt = p.id in a.active
                val isHigh = p.id == a.highBidderId
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier
                        .clip(shape)
                        .background(if (p.id == a.toAct) FP.Card else FP.Panel)
                        .border(if (isHigh) 2.dp else 1.dp, if (isHigh) FP.Gold else FP.Violet.copy(alpha = 0.25f), shape)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TokenDot(p.tokenId, 24)
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(p.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (inIt) Color.White else Color(0xFF8A82A8))
                        Text(
                            if (!inIt) "out" else if (isHigh) "HIGH" else cur.formatCompact(p.cash),
                            fontSize = 11.sp,
                            color = if (isHigh) FP.Gold else FP.Violet,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (canAct && a.toAct == state.actingId) {
            Text("${actor.name}, your bid", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
            val steps = listOf(10_000, 50_000, 100_000)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (inc in steps) {
                    val amount = a.currentBid + inc
                    val act = Action.Bid(actor.id, amount)
                    GoldButton(cur.formatCompact(amount), { onAction(act) }, Modifier.weight(1f), enabled = Engine.isLegal(state, act))
                }
            }
            Spacer(Modifier.height(8.dp))
            GhostButton("Pass", { onAction(Action.PassAuction(actor.id)) }, Modifier.fillMaxWidth())
        } else {
            Text("${actor.name} is deciding...", color = FP.Violet, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}


// ------------------------------------------------------------------ trades

private fun tradableFor(state: GameState, pid: Int): List<Int> = Rules.ownedBy(state, pid).filter { idx ->
    val sp = Board.spaces[idx]
    !(sp is Street && Board.streetsIn(sp.group).any { (state.properties[it.index]?.houses ?: 0) > 0 })
}

private fun shortName(n: String): String = if (n.length > 13) n.take(12) + "." else n

@Composable
private fun PropChips(state: GameState, list: List<Int>, selected: Set<Int>, onToggle: (Int) -> Unit) {
    if (list.isEmpty()) {
        Text("No tradable properties", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        return
    }
    list.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (idx in row) {
                val on = idx in selected
                val shape = RoundedCornerShape(10.dp)
                Row(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(shape)
                        .background(if (on) FP.Gold.copy(alpha = 0.22f) else FP.Card)
                        .border(if (on) 2.dp else 1.dp, if (on) FP.Gold else FP.Violet.copy(alpha = 0.25f), shape)
                        .clickable { onToggle(idx) }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).background(groupColorOf(Board.spaces[idx]), CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(shortName(Board.spaces[idx].name), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun CashAdjuster(label: String, value: Int, max: Int, state: GameState, onChange: (Int) -> Unit) {
    val cur = state.config.currency
    Text(label, color = FP.Violet, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        GhostButton("-100K", { onChange((value - 100_000).coerceAtLeast(0)) }, Modifier.weight(1f), enabled = value > 0)
        GhostButton("-10K", { onChange((value - 10_000).coerceAtLeast(0)) }, Modifier.weight(1f), enabled = value > 0)
        Text(cur.formatCompact(value), Modifier.weight(1.2f), textAlign = TextAlign.Center, fontWeight = FontWeight.Black, color = FP.Gold)
        GhostButton("+10K", { onChange((value + 10_000).coerceAtMost(max)) }, Modifier.weight(1f), enabled = value < max)
        GhostButton("+100K", { onChange((value + 100_000).coerceAtMost(max)) }, Modifier.weight(1f), enabled = value < max)
    }
}

@Composable
fun TradeComposer(state: GameState, viewerId: Int, onPropose: (TradeOffer) -> Unit, onClose: () -> Unit) {
    val me = state.players[viewerId]
    val others = state.players.filter { it.id != viewerId && !it.bankrupt }
    var partner by remember { mutableIntStateOf(others.firstOrNull()?.id ?: viewerId) }
    var giveCash by remember { mutableIntStateOf(0) }
    var takeCash by remember { mutableIntStateOf(0) }
    var giveProps by remember { mutableStateOf(setOf<Int>()) }
    var takeProps by remember { mutableStateOf(setOf<Int>()) }
    val them = state.players[partner]

    val offer = TradeOffer(
        fromId = viewerId,
        toId = partner,
        giveCash = giveCash,
        giveProperties = giveProps.sorted(),
        takeCash = takeCash,
        takeProperties = takeProps.sorted(),
    )
    val valid = Engine.isLegal(state, Action.ProposeTrade(offer))

    ModalSheet(onClose) {
        Text("Propose a trade", fontSize = 20.sp, fontWeight = FontWeight.Black, color = FP.Gold)
        Spacer(Modifier.height(8.dp))
        Text("Trade with", color = FP.Violet, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (p in others) {
                val on = p.id == partner
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier
                        .clip(shape)
                        .background(if (on) FP.Gold.copy(alpha = 0.2f) else FP.Card)
                        .border(if (on) 2.dp else 1.dp, if (on) FP.Gold else FP.Violet.copy(alpha = 0.25f), shape)
                        .clickable {
                            partner = p.id
                            takeProps = setOf()
                            takeCash = 0
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TokenDot(p.tokenId, 24)
                    Spacer(Modifier.width(6.dp))
                    Text(p.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("You give")
            CashAdjuster("Cash (you have ${state.config.currency.formatCompact(me.cash)})", giveCash, me.cash, state) { giveCash = it }
            PropChips(state, tradableFor(state, viewerId), giveProps) { giveProps = if (it in giveProps) giveProps - it else giveProps + it }
        }
        Spacer(Modifier.height(10.dp))
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("You get from ${them.name}")
            CashAdjuster("Cash (${them.name} has ${state.config.currency.formatCompact(them.cash)})", takeCash, them.cash, state) { takeCash = it }
            PropChips(state, tradableFor(state, partner), takeProps) { takeProps = if (it in takeProps) takeProps - it else takeProps + it }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Properties with buildings cannot be traded. A mortgaged property costs its new owner 10% interest.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("SEND OFFER", { onPropose(offer) }, Modifier.weight(1f), enabled = valid, big = true)
            GhostButton("Cancel", onClose, Modifier.weight(0.6f))
        }
    }
}

private fun describeSide(state: GameState, cash: Int, props: List<Int>, jail: Int): List<String> {
    val out = ArrayList<String>()
    if (cash > 0) out.add(state.config.currency.format(cash))
    props.forEach { out.add(Board.spaces[it].name) }
    if (jail > 0) out.add("$jail Get Out of Jail card${if (jail > 1) "s" else ""}")
    if (out.isEmpty()) out.add("Nothing")
    return out
}

@Composable
fun TradeOfferOverlay(state: GameState, canRespond: Boolean, onAction: (Action) -> Unit) {
    val o = state.trade ?: return
    val from = state.players[o.fromId]
    val to = state.players[o.toId]
    ModalSheet(null) {
        Text("TRADE OFFER", color = FP.Violet, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("${from.name} gives")
            describeSide(state, o.giveCash, o.giveProperties, o.giveJailCards).forEach {
                Text(it, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 1.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Panel(Modifier.fillMaxWidth()) {
            SectionLabel("${to.name} gives")
            describeSide(state, o.takeCash, o.takeProperties, o.takeJailCards).forEach {
                Text(it, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 1.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        if (canRespond) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoldButton("ACCEPT", { onAction(Action.AcceptTrade) }, Modifier.weight(1f), enabled = Engine.isLegal(state, Action.AcceptTrade), big = true)
                GhostButton("Decline", { onAction(Action.RejectTrade) }, Modifier.weight(1f))
            }
        } else {
            Text("${to.name} is thinking...", color = FP.Violet, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}
