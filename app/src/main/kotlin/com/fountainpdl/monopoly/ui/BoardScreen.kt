package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fountainpdl.monopoly.engine.Board
import com.fountainpdl.monopoly.engine.ColorGroup
import com.fountainpdl.monopoly.engine.Corner
import com.fountainpdl.monopoly.engine.CornerKind
import com.fountainpdl.monopoly.engine.CardSpace
import com.fountainpdl.monopoly.engine.Currency
import com.fountainpdl.monopoly.engine.DeckType
import com.fountainpdl.monopoly.engine.GameState
import com.fountainpdl.monopoly.engine.Player
import com.fountainpdl.monopoly.engine.Railroad
import com.fountainpdl.monopoly.engine.Space
import com.fountainpdl.monopoly.engine.Street
import com.fountainpdl.monopoly.engine.Tax
import com.fountainpdl.monopoly.engine.Utility

private val groupColors = mapOf(
    ColorGroup.BROWN to Color(0xFF8B5A2B),
    ColorGroup.LIGHT_BLUE to Color(0xFF9FD8F0),
    ColorGroup.PINK to Color(0xFFE05AA0),
    ColorGroup.ORANGE to Color(0xFFF28C28),
    ColorGroup.RED to Color(0xFFD62F2F),
    ColorGroup.YELLOW to Color(0xFFF2D335),
    ColorGroup.GREEN to Color(0xFF2E9E57),
    ColorGroup.DARK_BLUE to Color(0xFF1B3FA0),
)

private val tokenColors = listOf(
    Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFDD835),
    Color(0xFF8E24AA), Color(0xFFFB8C00), Color(0xFF00ACC1), Color(0xFFEC407A),
)

/** Grid (col, row) on an 11x11 board. GO is bottom-right; play runs clockwise. */
private fun cellFor(i: Int): Pair<Int, Int> = when {
    i <= 10 -> (10 - i) to 10
    i <= 20 -> 0 to (20 - i)
    i <= 30 -> (i - 20) to 0
    else -> 10 to (i - 30)
}

@Composable
fun BoardScreen(state: GameState, onExit: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        offset = if (scale <= 1f) Offset.Zero else offset + pan
                    }
                },
        ) {
            BoardCanvas(
                state,
                Modifier.fillMaxSize().graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp)) {
            state.players.forEach { PlayerRow(it, state.config.currency) }
            TextButton(onClick = onExit) { Text("Leave game") }
        }
    }
}

@Composable
private fun BoardCanvas(state: GameState, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    val currency = state.config.currency
    Canvas(modifier) {
        val side = size.minDimension
        val cell = side / 11f

        drawRect(FP.Deep, Offset.Zero, Size(side, side))
        drawRect(FP.Deeper, Offset(cell, cell), Size(side - 2 * cell, side - 2 * cell))
        for (sp in Board.spaces) drawSpace(sp, cell, tm, currency)
        drawCenter(side, cell, tm)

        for (p in state.players) {
            if (p.bankrupt) continue
            val (cx, cy) = cellFor(p.position)
            val ox = (p.id % 3 - 1) * cell * 0.24f
            val oy = (p.id / 3 - 1) * cell * 0.24f
            val c = Offset(cx * cell + cell / 2f + ox, cy * cell + cell / 2f + oy)
            drawCircle(Color.White, cell * 0.12f, c)
            drawCircle(tokenColors[p.tokenId % tokenColors.size], cell * 0.09f, c)
        }
    }
}

private fun DrawScope.drawSpace(sp: Space, cell: Float, tm: TextMeasurer, currency: Currency) {
    val (cx, cy) = cellFor(sp.index)
    val x = cx * cell
    val y = cy * cell
    drawRect(Color(0xFFE9F2EC), Offset(x, y), Size(cell, cell))

    var rx = x
    var ry = y
    var rw = cell
    var rh = cell
    if (sp is Street) {
        val t = cell * 0.24f
        val band: List<Float>
        when (sp.index) {
            in 1..9 -> { band = listOf(x, y, cell, t); ry = y + t; rh = cell - t }
            in 11..19 -> { band = listOf(x + cell - t, y, t, cell); rw = cell - t }
            in 21..29 -> { band = listOf(x, y + cell - t, cell, t); rh = cell - t }
            else -> { band = listOf(x, y, t, cell); rx = x + t; rw = cell - t }
        }
        drawRect(groupColors.getValue(sp.group), Offset(band[0], band[1]), Size(band[2], band[3]))
    }
    drawRect(Color(0xFF51606B), Offset(x, y), Size(cell, cell), style = Stroke(1f))

    val label: String
    val sub: String?
    when (sp) {
        is Street -> { label = sp.name; sub = currency.format(sp.price) }
        is Railroad -> { label = sp.name; sub = currency.format(sp.price) }
        is Utility -> { label = sp.name; sub = currency.format(sp.price) }
        is CardSpace -> {
            label = if (sp.deck == DeckType.CHANCE) "Chance ?" else "Community"
            sub = null
        }
        is Tax -> { label = sp.name; sub = currency.format(sp.amount) }
        is Corner -> {
            label = when (sp.kind) {
                CornerKind.GO -> "GO"
                CornerKind.JAIL -> "Jail"
                CornerKind.FREE_PARKING -> "Free Parking"
                CornerKind.GO_TO_JAIL -> "Go To Jail"
            }
            sub = null
        }
    }
    val text = if (sub == null) label else "$label\n$sub"
    drawText(
        tm,
        text,
        Offset(rx + 2f, ry + 2f),
        style = TextStyle(
            fontSize = if (sp is Corner) 8.sp else 6.sp,
            lineHeight = if (sp is Corner) 9.sp else 7.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF14212B),
            textAlign = TextAlign.Center,
        ),
        overflow = TextOverflow.Ellipsis,
        maxLines = 4,
        size = Size(rw - 4f, rh - 4f),
    )
}

private fun DrawScope.drawCenter(side: Float, cell: Float, tm: TextMeasurer) {
    val mid = Offset(side / 2f, side / 2f)

    val title = tm.measure("FountainPDL's", TextStyle(fontSize = 15.sp, color = FP.Gold, fontWeight = FontWeight.Medium))
    drawText(title, topLeft = Offset(mid.x - title.size.width / 2f, mid.y - cell * 3.4f))
    val sub = tm.measure("MONOPOLY", TextStyle(fontSize = 26.sp, color = Color.White, fontWeight = FontWeight.Black))
    drawText(sub, topLeft = Offset(mid.x - sub.size.width / 2f, mid.y - cell * 3.4f + title.size.height))

    // fountain: basin, stem, water jets
    drawOval(FP.Gold, Offset(mid.x - cell * 1.7f, mid.y + cell * 0.5f), Size(cell * 3.4f, cell * 1.1f))
    drawOval(FP.Water.copy(alpha = 0.85f), Offset(mid.x - cell * 1.4f, mid.y + cell * 0.62f), Size(cell * 2.8f, cell * 0.7f))
    drawRect(FP.Gold, Offset(mid.x - cell * 0.12f, mid.y - cell * 0.7f), Size(cell * 0.24f, cell * 1.4f))
    for (dx in listOf(-1.3f, -0.65f, 0f, 0.65f, 1.3f)) {
        val p = Path().apply {
            moveTo(mid.x, mid.y - cell * 0.7f)
            quadraticBezierTo(mid.x + dx * cell * 0.5f, mid.y - cell * 1.9f, mid.x + dx * cell, mid.y + cell * 0.7f)
        }
        drawPath(p, FP.Water, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}

@Composable
private fun PlayerRow(p: Player, currency: Currency) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp).background(tokenColors[p.tokenId % tokenColors.size], CircleShape))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, fontWeight = FontWeight.Bold)
            Text(kindLabel(p.kind), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(currency.format(p.cash), fontWeight = FontWeight.Bold, color = FP.Gold)
    }
}
