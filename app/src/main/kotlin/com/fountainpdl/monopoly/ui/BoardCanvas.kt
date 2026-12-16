package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.fountainpdl.monopoly.engine.Board
import com.fountainpdl.monopoly.engine.CardSpace
import com.fountainpdl.monopoly.engine.ColorGroup
import com.fountainpdl.monopoly.engine.Corner
import com.fountainpdl.monopoly.engine.CornerKind
import com.fountainpdl.monopoly.engine.Currency
import com.fountainpdl.monopoly.engine.DeckType
import com.fountainpdl.monopoly.engine.GameState
import com.fountainpdl.monopoly.engine.PropertyState
import com.fountainpdl.monopoly.engine.Railroad
import com.fountainpdl.monopoly.engine.Space
import com.fountainpdl.monopoly.engine.Street
import com.fountainpdl.monopoly.engine.Tax
import com.fountainpdl.monopoly.engine.Utility
import kotlin.math.PI
import kotlin.math.sin

val GroupColors = mapOf(
    ColorGroup.BROWN to Color(0xFF8B5A2B),
    ColorGroup.LIGHT_BLUE to Color(0xFF7FD3F7),
    ColorGroup.PINK to Color(0xFFE05AA0),
    ColorGroup.ORANGE to Color(0xFFF28C28),
    ColorGroup.RED to Color(0xFFE34453),
    ColorGroup.YELLOW to Color(0xFFF2D335),
    ColorGroup.GREEN to Color(0xFF2E9E57),
    ColorGroup.DARK_BLUE to Color(0xFF3B5BDB),
)

/** Grid (col, row) on an 11x11 board. GO is bottom-right; play runs clockwise. */
internal fun cellFor(i: Int): Pair<Int, Int> = when {
    i <= 10 -> (10 - i) to 10
    i <= 20 -> 0 to (20 - i)
    i <= 30 -> (i - 20) to 0
    else -> 10 to (i - 30)
}

private fun tileCenter(i: Int, cell: Float): Offset {
    val (cx, cy) = cellFor(i)
    return Offset(cx * cell + cell / 2f, cy * cell + cell / 2f)
}

private val TileBg = Color(0xFF1C1338)
private val TileText = Color(0xFFEDE6FF)

@Composable
fun BoardCanvas(state: GameState, anim: BoardAnim, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    val currency = state.config.currency
    Canvas(modifier) {
        val side = size.minDimension
        val cell = side / 11f

        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF241552), Color(0xFF0E0824))),
            Offset.Zero,
            Size(side, side),
        )
        val inner = side - 2 * cell
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF2A1A66), Color(0xFF0B0720)),
                center = Offset(side / 2f, side / 2f),
                radius = side * 0.5f,
            ),
            Offset(cell, cell),
            Size(inner, inner),
        )
        drawRect(FP.Gold.copy(alpha = 0.5f), Offset(cell, cell), Size(inner, inner), style = Stroke(2f))

        drawPile(tm, cell * 1.5f, side - cell * 3.4f, cell * 2.6f, cell * 1.7f, true, cell, -8f)
        drawPile(tm, side - cell * 1.5f - cell * 2.6f, side - cell * 3.4f, cell * 2.6f, cell * 1.7f, false, cell, 8f)

        for (sp in Board.spaces) {
            val ps = state.properties[sp.index]
            val ownerColor = ps?.ownerId?.let { TokenColors[state.players[it].tokenId % TokenColors.size] }
            val flash = if (sp.index in anim.flashTiles) anim.flashT else -1f
            drawSpace(sp, cell, tm, currency, ownerColor, ps, flash)
        }
        drawBoardTokens(state, anim, cell)
    }
}

// ---------------------------------------------------------------- tokens

private fun DrawScope.drawBoardTokens(state: GameState, anim: BoardAnim, cell: Float) {
    val live = state.players.filter { !it.bankrupt }
    val ordered = live.sortedBy { if (it.id == anim.movingId) 1 else 0 }
    for (p in ordered) {
        val idx = anim.shown.getOrElse(p.id) { p.position }
        val sharing = live.count { q -> anim.shown.getOrElse(q.id) { q.position } == idx } > 1
        val slot = if (sharing) {
            Offset(((p.id % 3) - 1) * cell * 0.22f, ((p.id / 3) - 1) * cell * 0.20f)
        } else {
            Offset.Zero
        }
        var c = tileCenter(idx, cell) + slot
        var lift = 0f
        if (p.id == anim.movingId) {
            val a = tileCenter(anim.hopFrom, cell)
            val b = tileCenter(anim.hopTo, cell)
            val t = anim.hopT
            c = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t) + slot
            if (anim.hopArc) lift = sin(t * PI.toFloat()) * cell * 0.5f
        }
        drawToken(p.tokenId, c, cell * 0.66f, TokenColors[p.tokenId % TokenColors.size], lift)
    }
}

// ---------------------------------------------------------------- text helpers

private fun DrawScope.label(
    tm: TextMeasurer,
    text: String,
    style: TextStyle,
    x: Float,
    y: Float,
    w: Float,
    maxLines: Int,
): Float {
    val r = tm.measure(
        text,
        style,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        constraints = Constraints(maxWidth = w.toInt().coerceAtLeast(1)),
    )
    drawText(r, topLeft = Offset(x + (w - r.size.width) / 2f, y))
    return r.size.height.toFloat()
}

private fun DrawScope.centerText(tm: TextMeasurer, text: String, style: TextStyle, c: Offset) {
    val r = tm.measure(text, style)
    drawText(r, topLeft = Offset(c.x - r.size.width / 2f, c.y - r.size.height / 2f))
}

private fun shortName(n: String): String = n
    .replace("Independence", "Indep.")
    .replace(" Corporation", " Corp.")
    .replace(" Company", " Co.")
    .replace("Electricity", "Electric")
    .replace("Community Chest", "Chest")
    .replace("Harcourt", "Harc.")
    .replace(" Rail", "")

// ---------------------------------------------------------------- tiles

private fun DrawScope.drawSpace(
    sp: Space,
    cell: Float,
    tm: TextMeasurer,
    currency: Currency,
    ownerColor: Color?,
    ps: PropertyState?,
    flash: Float,
) {
    val (cx, cy) = cellFor(sp.index)
    val x = cx * cell
    val y = cy * cell
    val fs = (cell * 0.17f).toSp()
    val nameStyle = TextStyle(
        fontSize = fs, lineHeight = (cell * 0.19f).toSp(), fontWeight = FontWeight.SemiBold,
        color = TileText, textAlign = TextAlign.Center,
    )
    val priceStyle = TextStyle(
        fontSize = fs, fontWeight = FontWeight.Bold, color = FP.Gold, textAlign = TextAlign.Center,
    )

    if (sp is Corner) {
        drawRect(
            Brush.linearGradient(
                listOf(Color(0xFF4A3590), Color(0xFF1C1338)),
                start = Offset(x, y),
                end = Offset(x + cell, y + cell),
            ),
            Offset(x, y),
            Size(cell, cell),
        )
    } else {
        drawRect(TileBg, Offset(x, y), Size(cell, cell))
    }
    drawRect(FP.Gold.copy(alpha = 0.35f), Offset(x, y), Size(cell, cell), style = Stroke(1.2f))

    val pad = cell * 0.05f
    when (sp) {
        is Street -> {
            val t = cell * 0.24f
            val band: List<Float>
            var ry = y
            var rh = cell
            var rx = x
            var rw = cell
            when (sp.index) {
                in 1..9 -> { band = listOf(x, y, cell, t); ry = y + t; rh = cell - t }
                in 11..19 -> { band = listOf(x + cell - t, y, t, cell); rw = cell - t }
                in 21..29 -> { band = listOf(x, y + cell - t, cell, t); rh = cell - t }
                else -> { band = listOf(x, y, t, cell); rx = x + t; rw = cell - t }
            }
            drawRect(GroupColors.getValue(sp.group), Offset(band[0], band[1]), Size(band[2], band[3]))
            drawBuildings(ps?.houses ?: 0, band[0], band[1], band[2], band[3])
            label(tm, shortName(sp.name), nameStyle, rx + pad, ry + rh * 0.08f, rw - 2 * pad, 3)
            label(tm, currency.formatCompact(sp.price), priceStyle, rx + pad, ry + rh * 0.70f, rw - 2 * pad, 1)
        }
        is Railroad -> {
            drawTrain(Offset(x + cell / 2f, y + cell * 0.28f), cell * 0.40f)
            label(tm, shortName(sp.name), nameStyle, x + pad, y + cell * 0.48f, cell - 2 * pad, 2)
            label(tm, currency.formatCompact(sp.price), priceStyle, x + pad, y + cell * 0.80f, cell - 2 * pad, 1)
        }
        is Utility -> {
            if (sp.name.contains("Water", ignoreCase = true)) {
                drawDrop(Offset(x + cell / 2f, y + cell * 0.28f), cell * 0.40f)
            } else {
                drawBolt(Offset(x + cell / 2f, y + cell * 0.28f), cell * 0.40f)
            }
            label(tm, shortName(sp.name), nameStyle, x + pad, y + cell * 0.48f, cell - 2 * pad, 2)
            label(tm, currency.formatCompact(sp.price), priceStyle, x + pad, y + cell * 0.80f, cell - 2 * pad, 1)
        }
        is Tax -> {
            drawCoin(tm, Offset(x + cell / 2f, y + cell * 0.30f), cell * 0.36f, currency.symbol)
            label(tm, sp.name, nameStyle, x + pad, y + cell * 0.52f, cell - 2 * pad, 2)
            label(tm, currency.formatCompact(sp.amount), priceStyle, x + pad, y + cell * 0.82f, cell - 2 * pad, 1)
        }
        is CardSpace -> {
            if (sp.deck == DeckType.CHANCE) {
                drawChanceBadge(tm, Offset(x + cell / 2f, y + cell * 0.40f), cell * 0.62f)
                label(tm, "CHANCE", priceStyle, x + pad, y + cell * 0.76f, cell - 2 * pad, 1)
            } else {
                drawChest(Offset(x + cell / 2f, y + cell * 0.40f), cell * 0.62f)
                label(tm, "CHEST", priceStyle, x + pad, y + cell * 0.76f, cell - 2 * pad, 1)
            }
        }
        is Corner -> drawCorner(sp.kind, x, y, cell, tm)
    }

    if (ownerColor != null) {
        drawRect(
            ownerColor,
            Offset(x + cell * 0.03f, y + cell * 0.03f),
            Size(cell * 0.94f, cell * 0.94f),
            style = Stroke(cell * 0.055f),
        )
    }
    if (ps != null && ps.mortgaged) {
        drawRect(Color(0xFF0B0720).copy(alpha = 0.68f), Offset(x, y), Size(cell, cell))
        clipRect(x, y, x + cell, y + cell) {
            var k = -cell
            while (k < cell) {
                drawLine(
                    FP.Red.copy(alpha = 0.55f),
                    Offset(x + k, y + cell),
                    Offset(x + k + cell, y),
                    strokeWidth = cell * 0.05f,
                )
                k += cell * 0.25f
            }
        }
        centerText(
            tm,
            "M",
            TextStyle(fontSize = (cell * 0.45f).toSp(), fontWeight = FontWeight.Black, color = Color.White),
            Offset(x + cell / 2f, y + cell / 2f),
        )
    }
    if (flash >= 0f) {
        val grow = cell * 0.28f * flash
        drawRect(
            FP.GoldLight.copy(alpha = 1f - flash),
            Offset(x - grow, y - grow),
            Size(cell + 2 * grow, cell + 2 * grow),
            style = Stroke(cell * 0.08f),
        )
    }
}

// ---------------------------------------------------------------- houses and hotels

internal fun DrawScope.drawHouse(c: Offset, s: Float) {
    val roof = Path().apply {
        moveTo(c.x - s * 0.58f, c.y - s * 0.02f)
        lineTo(c.x, c.y - s * 0.52f)
        lineTo(c.x + s * 0.58f, c.y - s * 0.02f)
        close()
    }
    drawRect(Color(0xFF3DDC84), Offset(c.x - s * 0.42f, c.y - s * 0.02f), Size(s * 0.84f, s * 0.52f))
    drawRect(Color(0xFF14102B), Offset(c.x - s * 0.08f, c.y + s * 0.22f), Size(s * 0.16f, s * 0.28f))
    drawPath(roof, Color(0xFF1B7F4B))
    drawPath(roof, Color.White.copy(alpha = 0.8f), style = Stroke(s * 0.05f))
}

internal fun DrawScope.drawHotel(c: Offset, s: Float) {
    drawRoundRect(FP.Red, Offset(c.x - s * 0.62f, c.y - s * 0.42f), Size(s * 1.24f, s * 0.84f), CornerRadius(s * 0.12f))
    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(c.x - s * 0.62f, c.y - s * 0.42f), Size(s * 1.24f, s * 0.84f), CornerRadius(s * 0.12f), style = Stroke(s * 0.06f))
    for (i in 0..2) {
        drawRect(FP.GoldLight, Offset(c.x - s * 0.44f + i * s * 0.32f, c.y - s * 0.24f), Size(s * 0.18f, s * 0.2f))
        drawRect(FP.GoldLight, Offset(c.x - s * 0.44f + i * s * 0.32f, c.y + s * 0.06f), Size(s * 0.18f, s * 0.2f))
    }
}

private fun DrawScope.drawBuildings(n: Int, bx: Float, by: Float, bw: Float, bh: Float) {
    if (n <= 0) return
    val horizontal = bw >= bh
    val thick = if (horizontal) bh else bw
    val long = if (horizontal) bw else bh
    if (n >= 5) {
        drawHotel(Offset(bx + bw / 2f, by + bh / 2f), thick * 0.95f)
        return
    }
    val s = thick * 0.82f
    for (i in 0 until n) {
        val t = (i + 0.5f) / 4f
        val c = if (horizontal) Offset(bx + long * t, by + bh / 2f) else Offset(bx + bw / 2f, by + long * t)
        drawHouse(c, s)
    }
}

private fun DrawScope.drawCorner(kind: CornerKind, x: Float, y: Float, cell: Float, tm: TextMeasurer) {
    val c = Offset(x + cell / 2f, y + cell * 0.36f)
    val big = TextStyle(fontSize = (cell * 0.26f).toSp(), fontWeight = FontWeight.Black, color = FP.GoldLight, textAlign = TextAlign.Center)
    when (kind) {
        CornerKind.GO -> {
            val s = cell * 0.5f
            val p = Path().apply {
                moveTo(c.x + s * 0.4f, c.y - s * 0.15f)
                lineTo(c.x - s * 0.05f, c.y - s * 0.15f)
                lineTo(c.x - s * 0.05f, c.y - s * 0.4f)
                lineTo(c.x - s * 0.5f, c.y)
                lineTo(c.x - s * 0.05f, c.y + s * 0.4f)
                lineTo(c.x - s * 0.05f, c.y + s * 0.15f)
                lineTo(c.x + s * 0.4f, c.y + s * 0.15f)
                close()
            }
            drawPath(p, FP.Red)
            label(tm, "GO", big, x, y + cell * 0.62f, cell, 1)
        }
        CornerKind.JAIL -> {
            val s = cell * 0.5f
            drawRect(Color(0xFF0B0720), Offset(c.x - s / 2f, c.y - s / 2f), Size(s, s))
            for (i in 0..3) {
                val bx = c.x - s / 2f + s * (i + 0.5f) / 4f
                drawLine(FP.Violet, Offset(bx, c.y - s / 2f), Offset(bx, c.y + s / 2f), strokeWidth = cell * 0.035f)
            }
            drawRect(FP.Violet, Offset(c.x - s / 2f, c.y - s / 2f), Size(s, s), style = Stroke(cell * 0.04f))
            label(tm, "JAIL", big, x, y + cell * 0.66f, cell, 1)
        }
        CornerKind.FREE_PARKING -> {
            drawCircle(FP.Purple, cell * 0.24f, c)
            centerText(tm, "P", TextStyle(fontSize = (cell * 0.30f).toSp(), fontWeight = FontWeight.Black, color = Color.White), c)
            label(tm, "FREE", big, x, y + cell * 0.62f, cell, 1)
        }
        CornerKind.GO_TO_JAIL -> {
            drawCircle(FP.Red, cell * 0.22f, c)
            drawCircle(Color(0xFFFFB4BA), cell * 0.11f, c)
            label(tm, "TO JAIL", big, x, y + cell * 0.62f, cell, 1)
        }
    }
}

// ---------------------------------------------------------------- little icons

private fun DrawScope.drawTrain(c: Offset, s: Float) {
    drawRoundRect(FP.Gold, Offset(c.x - s * 0.5f, c.y - s * 0.4f), Size(s, s * 0.7f), CornerRadius(s * 0.15f))
    drawRect(TileBg, Offset(c.x - s * 0.34f, c.y - s * 0.28f), Size(s * 0.68f, s * 0.26f))
    drawCircle(TileBg, s * 0.1f, Offset(c.x - s * 0.25f, c.y + s * 0.36f))
    drawCircle(TileBg, s * 0.1f, Offset(c.x + s * 0.25f, c.y + s * 0.36f))
    drawCircle(FP.Gold, s * 0.05f, Offset(c.x - s * 0.25f, c.y + s * 0.36f))
    drawCircle(FP.Gold, s * 0.05f, Offset(c.x + s * 0.25f, c.y + s * 0.36f))
}

private fun DrawScope.drawBolt(c: Offset, s: Float) {
    val p = Path().apply {
        moveTo(c.x + s * 0.12f, c.y - s * 0.55f)
        lineTo(c.x - s * 0.28f, c.y + s * 0.05f)
        lineTo(c.x - s * 0.02f, c.y + s * 0.05f)
        lineTo(c.x - s * 0.12f, c.y + s * 0.55f)
        lineTo(c.x + s * 0.30f, c.y - s * 0.12f)
        lineTo(c.x + s * 0.04f, c.y - s * 0.12f)
        close()
    }
    drawPath(p, FP.GoldLight)
}

private fun DrawScope.drawDrop(c: Offset, s: Float) {
    val water = Color(0xFF5BC8FF)
    drawCircle(water, s * 0.32f, Offset(c.x, c.y + s * 0.16f))
    val p = Path().apply {
        moveTo(c.x, c.y - s * 0.55f)
        lineTo(c.x - s * 0.30f, c.y + s * 0.08f)
        lineTo(c.x + s * 0.30f, c.y + s * 0.08f)
        close()
    }
    drawPath(p, water)
}

private fun DrawScope.drawCoin(tm: TextMeasurer, c: Offset, s: Float, symbol: String) {
    drawCircle(FP.Gold, s * 0.5f, c)
    drawCircle(FP.GoldDark, s * 0.5f, c, style = Stroke(s * 0.06f))
    centerText(tm, symbol, TextStyle(fontSize = (s * 0.7f).toSp(), fontWeight = FontWeight.Black, color = Color(0xFF3A2500)), c)
}

private fun DrawScope.drawChanceBadge(tm: TextMeasurer, c: Offset, s: Float) {
    drawCircle(FP.Purple, s * 0.5f, c)
    drawCircle(FP.Violet, s * 0.5f, c, style = Stroke(s * 0.05f))
    centerText(tm, "?", TextStyle(fontSize = (s * 0.7f).toSp(), fontWeight = FontWeight.Black, color = FP.GoldLight), c)
}

private fun DrawScope.drawChest(c: Offset, s: Float) {
    drawRoundRect(FP.GoldDark, Offset(c.x - s * 0.5f, c.y - s * 0.02f), Size(s, s * 0.46f), CornerRadius(s * 0.06f))
    drawRoundRect(FP.Gold, Offset(c.x - s * 0.5f, c.y - s * 0.40f), Size(s, s * 0.40f), CornerRadius(s * 0.18f))
    drawRect(FP.GoldDark, Offset(c.x - s * 0.5f, c.y - s * 0.06f), Size(s, s * 0.06f))
    drawCircle(Color(0xFF3A2500), s * 0.07f, Offset(c.x, c.y + s * 0.02f))
}

// ---------------------------------------------------------------- card piles in the centre

private fun DrawScope.drawPile(
    tm: TextMeasurer,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    chance: Boolean,
    cell: Float,
    angle: Float,
) {
    rotate(angle, pivot = Offset(x + w / 2f, y + h / 2f)) {
        for (i in 3 downTo 0) {
            val o = i * cell * 0.05f
            val brush = if (chance) {
                Brush.verticalGradient(listOf(Color(0xFF8C5BEA), Color(0xFF4B1FA8)), y - o, y - o + h)
            } else {
                Brush.verticalGradient(listOf(FP.GoldLight, FP.GoldDark), y - o, y - o + h)
            }
            drawRoundRect(Color.Black.copy(alpha = 0.5f), Offset(x + o, y - o + 2f), Size(w, h), CornerRadius(cell * 0.14f))
            drawRoundRect(brush, Offset(x + o, y - o), Size(w, h), CornerRadius(cell * 0.14f))
            drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(x + o, y - o), Size(w, h), CornerRadius(cell * 0.14f), style = Stroke(1.5f))
        }
        val c = Offset(x + w / 2f, y + h * 0.40f)
        if (chance) {
            centerText(tm, "?", TextStyle(fontSize = (cell * 0.8f).toSp(), fontWeight = FontWeight.Black, color = FP.GoldLight), c)
        } else {
            drawChest(c, cell * 0.9f)
        }
        val t = TextStyle(
            fontSize = (cell * 0.2f).toSp(),
            fontWeight = FontWeight.Black,
            color = if (chance) Color.White else Color(0xFF3A2500),
            letterSpacing = (cell * 0.02f).toSp(),
        )
        centerText(tm, if (chance) "CHANCE" else "COMMUNITY", t, Offset(x + w / 2f, y + h * 0.84f))
    }
}
