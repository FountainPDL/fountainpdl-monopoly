package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.isSpecified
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

/** The walnut frame takes this share of the board's side on each edge. */
internal const val BOARD_FRAME = 0.045f

/** Glossy enamel inlays, as on a luxury edition. */
val GroupColors = mapOf(
    ColorGroup.BROWN to Color(0xFF7A4A28),
    ColorGroup.LIGHT_BLUE to Color(0xFF7FC8EE),
    ColorGroup.PINK to Color(0xFFD94E96),
    ColorGroup.ORANGE to Color(0xFFE8801E),
    ColorGroup.RED to Color(0xFFD02F2F),
    ColorGroup.YELLOW to Color(0xFFEFCB2A),
    ColorGroup.GREEN to Color(0xFF239A55),
    ColorGroup.DARK_BLUE to Color(0xFF2A4BC0),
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

private val LeatherInk = Color(0xFF3A2410)

private fun foil(y0: Float, y1: Float): Brush =
    Brush.verticalGradient(listOf(FP.GoldLight, FP.Gold, FP.GoldDark), y0, y1)

@Composable
fun BoardCanvas(state: GameState, anim: BoardAnim, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    val currency = state.config.currency
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val sidePx = with(density) { maxWidth.roundToPx() }
        val contrast = Settings.highContrast
        val tex = remember(sidePx, contrast) { TextureCache.board(sidePx, contrast) }
        Canvas(Modifier.fillMaxSize()) {
            val side = size.minDimension
            val f = side * BOARD_FRAME
            val inner = side - 2f * f
            val cell = inner / 11f
            val ink = if (contrast) {
                TileInk(Color.Black, Color(0xFF4A1F00), Color(0x99FFFFFF), Settings.textScale())
            } else {
                TileInk(Color(0xFF2B1608), Color(0xFF5A2E0C), Color(0x77FFE9C0), Settings.textScale())
            }

            drawFrame(tex, side, f)
            translate(f, f) {
                drawSurface(tex, inner, cell, tm)
                for (sp in Board.spaces) {
                    val ps = state.properties[sp.index]
                    val ownerColor = ps?.ownerId?.let { TokenColors[state.players[it].tokenId % TokenColors.size] }
                    val flash = if (sp.index in anim.flashTiles) anim.flashT else -1f
                    drawSpace(sp, cell, tm, currency, ownerColor, ps, flash, ink)
                }
                drawBoardTokens(state, anim, cell)
            }
        }
    }
}

// ---------------------------------------------------------------- frame and surface

private fun DrawScope.drawFrame(tex: BoardTextures, side: Float, f: Float) {
    val full = IntSize(side.toInt(), side.toInt())
    val outer = Path().apply { addRoundRect(RoundRect(0f, 0f, side, side, CornerRadius(f * 1.1f))) }
    clipPath(outer) {
        drawImage(tex.woodAcross, dstSize = full)
        clipRect(0f, 0f, f, side) { drawImage(tex.woodDown, dstSize = full) }
        clipRect(side - f, 0f, side, side) { drawImage(tex.woodDown, dstSize = full) }
        val dark = Color.Black.copy(alpha = 0.4f)
        drawLine(dark, Offset(0f, 0f), Offset(f, f), strokeWidth = 2f)
        drawLine(dark, Offset(side, 0f), Offset(side - f, f), strokeWidth = 2f)
        drawLine(dark, Offset(0f, side), Offset(f, side - f), strokeWidth = 2f)
        drawLine(dark, Offset(side, side), Offset(side - f, side - f), strokeWidth = 2f)
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.18f), Color.Transparent, Color.Black.copy(alpha = 0.18f)),
                start = Offset.Zero,
                end = Offset(side, side),
            ),
            Offset.Zero,
            Size(side, side),
        )
    }
    // polished rim, dark outer edge, brass pinstripe, and the shadow where the board sinks in
    drawRoundRect(Color(0xFFFFD9A0).copy(alpha = 0.55f), Offset(1.5f, 1.5f), Size(side - 3f, side - 3f), CornerRadius(f * 1.1f), style = Stroke(2.5f))
    drawRoundRect(Color.Black.copy(alpha = 0.65f), Offset.Zero, Size(side, side), CornerRadius(f * 1.1f), style = Stroke(2f))
    drawRect(FP.Gold.copy(alpha = 0.75f), Offset(f * 0.5f, f * 0.5f), Size(side - f, side - f), style = Stroke(f * 0.05f))
    drawRect(Color.Black.copy(alpha = 0.55f), Offset(f - 3f, f - 3f), Size(side - 2f * f + 6f, side - 2f * f + 6f), style = Stroke(6f))
}

private fun DrawScope.drawSurface(tex: BoardTextures, inner: Float, cell: Float, tm: TextMeasurer) {
    val dst = IntSize(inner.toInt(), inner.toInt())
    drawImage(tex.leather, dstSize = dst)

    // the sunken tray: a walnut rim around a darker leather floor
    val rim = cell * 0.24f
    val t0 = cell
    val t1 = inner - cell
    clipRect(t0, t0, t1, t1) { drawImage(tex.woodAcross, dstSize = dst) }
    val fl = t0 + rim
    val fr = t1 - rim
    clipRect(fl, fl, fr, fr) { drawImage(tex.tray, dstSize = dst) }
    val fw = fr - fl
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), fl, fl + cell * 0.55f), Offset(fl, fl), Size(fw, cell * 0.55f))
    drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), fl, fl + cell * 0.55f), Offset(fl, fl), Size(cell * 0.55f, fw))
    drawRect(Color(0xFFFFD9A0).copy(alpha = 0.35f), Offset(fl, fl), Size(fw, fw), style = Stroke(1.2f))
    drawRect(Color.Black.copy(alpha = 0.6f), Offset(t0, t0), Size(t1 - t0, t1 - t0), style = Stroke(2f))

    drawTrayArt(tm, cell)
}

/** The embossed diagonal title and the two card boxes that sit in the tray. */
private fun DrawScope.drawTrayArt(tm: TextMeasurer, cell: Float) {
    val tray = 9f * cell
    val tc = Offset(cell + tray * 0.56f, cell + tray * 0.42f)

    rotate(-45f, pivot = tc) {
        val big = tm.measure("SUPREMACY", TextStyle(fontFamily = Serif, fontWeight = FontWeight.Black, fontSize = (cell * 0.98f).toSp(), letterSpacing = (cell * 0.05f).toSp()))
        val small = tm.measure("ROAD TO", TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = (cell * 0.42f).toSp(), letterSpacing = (cell * 0.24f).toSp()))
        val sub = tm.measure("Build your empire. Claim the crown.", TextStyle(fontFamily = Serif, fontSize = (cell * 0.24f).toSp(), letterSpacing = (cell * 0.03f).toSp()))
        val w = big.size.width.toFloat()
        val total = (small.size.height + big.size.height + sub.size.height).toFloat()
        val top = tc.y - total / 2f
        drawRoundRect(
            FP.Gold.copy(alpha = 0.75f),
            Offset(tc.x - w / 2f - cell * 0.4f, top - cell * 0.14f),
            Size(w + cell * 0.8f, total + cell * 0.28f),
            CornerRadius(cell * 0.12f),
            style = Stroke(cell * 0.04f),
        )
        fun emboss(r: TextLayoutResult, y: Float) {
            val x = tc.x - r.size.width / 2f
            drawText(r, Color.Black.copy(alpha = 0.6f), Offset(x + cell * 0.03f, y + cell * 0.035f))
            drawText(r, foil(y, y + r.size.height), Offset(x, y))
        }
        emboss(small, top)
        emboss(big, top + small.size.height)
        emboss(sub, top + small.size.height + big.size.height)
    }

    drawCardBox(tm, Offset(cell + tray * 0.25f, cell + tray * 0.25f), cell, -32f, "COMMUNITY", "CHEST")
    drawCardBox(tm, Offset(cell + tray * 0.77f, cell + tray * 0.75f), cell, -32f, "CHANCE", null)
}

private fun DrawScope.drawCardBox(tm: TextMeasurer, c: Offset, cell: Float, angle: Float, l1: String, l2: String?) {
    val w = cell * 3.1f
    val h = cell * 1.95f
    val tl = Offset(c.x - w / 2f, c.y - h / 2f)
    val r = CornerRadius(cell * 0.12f)
    rotate(angle, pivot = c) {
        drawRoundRect(Color.Black.copy(alpha = 0.5f), tl + Offset(cell * 0.12f, cell * 0.18f), Size(w, h), r)
        drawRoundRect(Color(0xFF1D0E07), tl + Offset(0f, cell * 0.09f), Size(w, h), r)
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF6A3A22), Color(0xFF2E170C)), start = tl, end = tl + Offset(w, h)),
            tl, Size(w, h), r,
        )
        drawRoundRect(FP.Gold.copy(alpha = 0.9f), tl + Offset(cell * 0.1f, cell * 0.1f), Size(w - cell * 0.2f, h - cell * 0.2f), CornerRadius(cell * 0.08f), style = Stroke(cell * 0.032f))
        drawRoundRect(FP.Gold.copy(alpha = 0.5f), tl + Offset(cell * 0.18f, cell * 0.18f), Size(w - cell * 0.36f, h - cell * 0.36f), CornerRadius(cell * 0.06f), style = Stroke(cell * 0.014f))
        val st = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Black, fontSize = (cell * 0.30f).toSp(), letterSpacing = (cell * 0.05f).toSp())
        val r1 = tm.measure(l1, st)
        val r2 = if (l2 != null) tm.measure(l2, st) else null
        val total = (r1.size.height + (r2?.size?.height ?: 0)).toFloat()
        var y = c.y - total / 2f
        drawText(r1, foil(y, y + r1.size.height), Offset(c.x - r1.size.width / 2f, y))
        y += r1.size.height
        if (r2 != null) drawText(r2, foil(y, y + r2.size.height), Offset(c.x - r2.size.width / 2f, y))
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
        drawToken(p.tokenId, c, cell * 0.70f, TokenColors[p.tokenId % TokenColors.size], lift)
    }
}

// ---------------------------------------------------------------- text helpers

private class TileInk(val name: Color, val price: Color, val glow: Color, val scale: Float)

/**
 * Dark lettering with a pale emboss line under it. The text is shrunk just enough that its longest
 * word fits the tile, so names never break mid-word. Returns the height used.
 */
private fun DrawScope.label(
    tm: TextMeasurer,
    text: String,
    style: TextStyle,
    x: Float,
    y: Float,
    w: Float,
    maxLines: Int,
    color: Color,
    glow: Color,
    anchorBottom: Boolean = false,
): Float {
    val longest = text.split(' ', '-', '\n').maxByOrNull { it.length } ?: text
    val lw = tm.measure(longest, style).size.width.toFloat()
    val k = if (lw > w && lw > 0f) (w / lw).coerceIn(0.62f, 1f) else 1f
    val st = if (k >= 0.999f) {
        style
    } else {
        style.copy(
            fontSize = style.fontSize * k,
            lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * k else style.lineHeight,
        )
    }
    val r = tm.measure(
        text,
        st,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        constraints = Constraints(maxWidth = w.toInt().coerceAtLeast(1)),
    )
    val tx = x + (w - r.size.width) / 2f
    val ty = if (anchorBottom) y - r.size.height else y
    drawText(r, glow, Offset(tx + 1f, ty + 1f))
    drawText(r, color, Offset(tx, ty))
    return r.size.height.toFloat()
}

private fun DrawScope.centerText(tm: TextMeasurer, text: String, style: TextStyle, c: Offset, color: Color) {
    val r = tm.measure(text, style)
    drawText(r, color, Offset(c.x - r.size.width / 2f, c.y - r.size.height / 2f))
}

private fun DrawScope.centerFoil(tm: TextMeasurer, text: String, style: TextStyle, c: Offset) {
    val r = tm.measure(text, style)
    val x = c.x - r.size.width / 2f
    val y = c.y - r.size.height / 2f
    drawText(r, Color.Black.copy(alpha = 0.55f), Offset(x + 1f, y + 1f))
    drawText(r, foil(y, y + r.size.height), Offset(x, y))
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

private fun DrawScope.drawEnamelBar(color: Color, x: Float, y: Float, w: Float, h: Float) {
    drawRect(color, Offset(x, y), Size(w, h))
    drawRect(Color.White.copy(alpha = 0.26f), Offset(x, y), Size(w, h * 0.38f))
    drawRect(Color.Black.copy(alpha = 0.22f), Offset(x, y + h * 0.78f), Size(w, h * 0.22f))
    drawRect(Color.Black.copy(alpha = 0.7f), Offset(x, y), Size(w, h), style = Stroke(1.4f))
}

private fun DrawScope.drawSpace(
    sp: Space,
    cell: Float,
    tm: TextMeasurer,
    currency: Currency,
    ownerColor: Color?,
    ps: PropertyState?,
    flash: Float,
    ink: TileInk,
) {
    val (cx, cy) = cellFor(sp.index)
    val x = cx * cell
    val y = cy * cell
    val fs = (cell * 0.20f * ink.scale).toSp()
    val nameStyle = TextStyle(
        fontFamily = Serif, fontSize = fs, lineHeight = (cell * 0.215f * ink.scale).toSp(),
        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
    )
    val priceStyle = TextStyle(
        fontFamily = Serif, fontSize = fs, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
    )

    // gold-foil rule around every tile
    drawRect(FP.GoldDark.copy(alpha = 0.95f), Offset(x, y), Size(cell, cell), style = Stroke(1.4f))
    drawRect(FP.GoldLight.copy(alpha = 0.30f), Offset(x + 1.4f, y + 1.4f), Size(cell - 2.8f, cell - 2.8f), style = Stroke(1f))

    val pad = cell * 0.05f
    val tw = cell - 2 * pad
    when (sp) {
        is Street -> {
            val t = cell * 0.26f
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
            drawEnamelBar(GroupColors.getValue(sp.group), band[0], band[1], band[2], band[3])
            drawBuildings(ps?.houses ?: 0, band[0], band[1], band[2], band[3])
            label(tm, shortName(sp.name), nameStyle, rx + pad, ry + rh * 0.06f, rw - 2 * pad, 2, ink.name, ink.glow)
            label(tm, currency.formatCompact(sp.price), priceStyle, rx + pad, ry + rh - rh * 0.05f, rw - 2 * pad, 1, ink.price, ink.glow, anchorBottom = true)
        }
        is Railroad -> {
            drawTrain(Offset(x + cell / 2f, y + cell * 0.24f), cell * 0.36f)
            label(tm, shortName(sp.name), nameStyle, x + pad, y + cell * 0.46f, tw, 1, ink.name, ink.glow)
            label(tm, currency.formatCompact(sp.price), priceStyle, x + pad, y + cell - cell * 0.05f, tw, 1, ink.price, ink.glow, anchorBottom = true)
        }
        is Utility -> {
            if (sp.name.contains("Water", ignoreCase = true)) {
                drawDrop(Offset(x + cell / 2f, y + cell * 0.26f), cell * 0.36f)
            } else {
                drawBolt(Offset(x + cell / 2f, y + cell * 0.26f), cell * 0.36f)
            }
            label(tm, shortName(sp.name), nameStyle, x + pad, y + cell * 0.46f, tw, 1, ink.name, ink.glow)
            label(tm, currency.formatCompact(sp.price), priceStyle, x + pad, y + cell - cell * 0.05f, tw, 1, ink.price, ink.glow, anchorBottom = true)
        }
        is Tax -> {
            drawCoin(tm, Offset(x + cell / 2f, y + cell * 0.26f), cell * 0.34f, currency.symbol)
            label(tm, sp.name, nameStyle, x + pad, y + cell * 0.46f, tw, 1, ink.name, ink.glow)
            label(tm, currency.formatCompact(sp.amount), priceStyle, x + pad, y + cell - cell * 0.05f, tw, 1, ink.price, ink.glow, anchorBottom = true)
        }
        is CardSpace -> {
            if (sp.deck == DeckType.CHANCE) {
                drawChanceBadge(tm, Offset(x + cell / 2f, y + cell * 0.38f), cell * 0.56f)
                label(tm, "CHANCE", priceStyle, x + pad, y + cell - cell * 0.05f, tw, 1, ink.name, ink.glow, anchorBottom = true)
            } else {
                drawChest(Offset(x + cell / 2f, y + cell * 0.40f), cell * 0.58f)
                label(tm, "CHEST", priceStyle, x + pad, y + cell - cell * 0.05f, tw, 1, ink.name, ink.glow, anchorBottom = true)
            }
        }
        is Corner -> drawCorner(sp.kind, x, y, cell, tm, ink)
    }

    if (ownerColor != null) {
        drawRect(
            ownerColor,
            Offset(x + cell * 0.04f, y + cell * 0.04f),
            Size(cell * 0.92f, cell * 0.92f),
            style = Stroke(cell * 0.05f),
        )
        drawRect(Color.White.copy(alpha = 0.25f), Offset(x + cell * 0.07f, y + cell * 0.07f), Size(cell * 0.86f, cell * 0.86f), style = Stroke(cell * 0.012f))
    }
    if (ps != null && ps.mortgaged) {
        drawRect(Color(0xFF1A0E06).copy(alpha = 0.74f), Offset(x, y), Size(cell, cell))
        clipRect(x, y, x + cell, y + cell) {
            var k = -cell
            while (k < cell) {
                drawLine(
                    FP.Red.copy(alpha = 0.65f),
                    Offset(x + k, y + cell),
                    Offset(x + k + cell, y),
                    strokeWidth = cell * 0.05f,
                )
                k += cell * 0.25f
            }
        }
        centerFoil(
            tm,
            "M",
            TextStyle(fontFamily = Serif, fontSize = (cell * 0.45f).toSp(), fontWeight = FontWeight.Black),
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

private fun DrawScope.drawCorner(kind: CornerKind, x: Float, y: Float, cell: Float, tm: TextMeasurer, ink: TileInk) {
    val c = Offset(x + cell / 2f, y + cell * 0.34f)
    val big = TextStyle(
        fontFamily = Serif, fontSize = (cell * 0.25f * ink.scale).toSp(),
        fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
    )
    val s = cell * 0.5f
    val gold = foil(c.y - s, c.y + s)
    val by = y + cell - cell * 0.06f
    when (kind) {
        CornerKind.GO -> {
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
            drawPath(p, LeatherInk, style = Stroke(cell * 0.07f))
            drawPath(p, gold)
            label(tm, "GO", big, x, by, cell, 1, ink.name, ink.glow, anchorBottom = true)
        }
        CornerKind.JAIL -> {
            drawRect(LeatherInk, Offset(c.x - s / 2f, c.y - s / 2f), Size(s, s))
            for (i in 0..3) {
                val bx = c.x - s / 2f + s * (i + 0.5f) / 4f
                drawLine(gold, Offset(bx, c.y - s / 2f), Offset(bx, c.y + s / 2f), strokeWidth = cell * 0.04f)
            }
            drawRect(gold, Offset(c.x - s / 2f, c.y - s / 2f), Size(s, s), style = Stroke(cell * 0.04f))
            label(tm, "JAIL", big, x, by, cell, 1, ink.name, ink.glow, anchorBottom = true)
        }
        CornerKind.FREE_PARKING -> {
            drawCircle(LeatherInk, cell * 0.27f, c)
            drawCircle(gold, cell * 0.23f, c, style = Stroke(cell * 0.035f))
            centerFoil(tm, "P", TextStyle(fontFamily = Serif, fontSize = (cell * 0.32f).toSp(), fontWeight = FontWeight.Black), c)
            label(tm, "FREE", big, x, by, cell, 1, ink.name, ink.glow, anchorBottom = true)
        }
        CornerKind.GO_TO_JAIL -> {
            drawCircle(LeatherInk, cell * 0.27f, c)
            drawCircle(gold, cell * 0.23f, c, style = Stroke(cell * 0.035f))
            centerFoil(tm, "!", TextStyle(fontFamily = Serif, fontSize = (cell * 0.34f).toSp(), fontWeight = FontWeight.Black), c)
            label(tm, "TO JAIL", big, x, by, cell, 1, ink.name, ink.glow, anchorBottom = true)
        }
    }
}

// ---------------------------------------------------------------- little icons (gold foil, dark outline)

private fun DrawScope.drawTrain(c: Offset, s: Float) {
    val tl = Offset(c.x - s * 0.5f, c.y - s * 0.4f)
    val sz = Size(s, s * 0.7f)
    drawRoundRect(LeatherInk, tl - Offset(s * 0.05f, s * 0.05f), Size(sz.width + s * 0.1f, sz.height + s * 0.1f), CornerRadius(s * 0.2f))
    drawRoundRect(foil(c.y - s * 0.4f, c.y + s * 0.3f), tl, sz, CornerRadius(s * 0.15f))
    drawRect(LeatherInk, Offset(c.x - s * 0.34f, c.y - s * 0.28f), Size(s * 0.68f, s * 0.26f))
    drawCircle(LeatherInk, s * 0.13f, Offset(c.x - s * 0.25f, c.y + s * 0.36f))
    drawCircle(LeatherInk, s * 0.13f, Offset(c.x + s * 0.25f, c.y + s * 0.36f))
    drawCircle(FP.Gold, s * 0.06f, Offset(c.x - s * 0.25f, c.y + s * 0.36f))
    drawCircle(FP.Gold, s * 0.06f, Offset(c.x + s * 0.25f, c.y + s * 0.36f))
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
    drawPath(p, LeatherInk, style = Stroke(s * 0.14f))
    drawPath(p, foil(c.y - s * 0.55f, c.y + s * 0.55f))
}

private fun DrawScope.drawDrop(c: Offset, s: Float) {
    val g = foil(c.y - s * 0.55f, c.y + s * 0.5f)
    val p = Path().apply {
        moveTo(c.x, c.y - s * 0.55f)
        lineTo(c.x - s * 0.30f, c.y + s * 0.08f)
        lineTo(c.x + s * 0.30f, c.y + s * 0.08f)
        close()
    }
    drawCircle(LeatherInk, s * 0.38f, Offset(c.x, c.y + s * 0.16f))
    drawPath(p, LeatherInk, style = Stroke(s * 0.12f))
    drawCircle(g, s * 0.32f, Offset(c.x, c.y + s * 0.16f))
    drawPath(p, g)
}

private fun DrawScope.drawCoin(tm: TextMeasurer, c: Offset, s: Float, symbol: String) {
    drawCircle(LeatherInk, s * 0.58f, c)
    drawCircle(foil(c.y - s * 0.5f, c.y + s * 0.5f), s * 0.5f, c)
    drawCircle(FP.GoldDark, s * 0.5f, c, style = Stroke(s * 0.05f))
    centerText(tm, symbol, TextStyle(fontFamily = Serif, fontSize = (s * 0.72f).toSp(), fontWeight = FontWeight.Black), c, LeatherInk)
}

private fun DrawScope.drawChanceBadge(tm: TextMeasurer, c: Offset, s: Float) {
    drawCircle(LeatherInk, s * 0.5f, c)
    drawCircle(foil(c.y - s * 0.5f, c.y + s * 0.5f), s * 0.46f, c, style = Stroke(s * 0.05f))
    centerFoil(tm, "?", TextStyle(fontFamily = Serif, fontSize = (s * 0.8f).toSp(), fontWeight = FontWeight.Black), c)
}

private fun DrawScope.drawChest(c: Offset, s: Float) {
    drawRoundRect(LeatherInk, Offset(c.x - s * 0.56f, c.y - s * 0.46f), Size(s * 1.12f, s * 0.98f), CornerRadius(s * 0.22f))
    drawRoundRect(FP.GoldDark, Offset(c.x - s * 0.5f, c.y - s * 0.02f), Size(s, s * 0.46f), CornerRadius(s * 0.06f))
    drawRoundRect(foil(c.y - s * 0.4f, c.y), Offset(c.x - s * 0.5f, c.y - s * 0.40f), Size(s, s * 0.40f), CornerRadius(s * 0.18f))
    drawRect(LeatherInk.copy(alpha = 0.7f), Offset(c.x - s * 0.5f, c.y - s * 0.06f), Size(s, s * 0.06f))
    drawCircle(LeatherInk, s * 0.07f, Offset(c.x, c.y + s * 0.02f))
}

// ---------------------------------------------------------------- brass houses and hotels

internal fun DrawScope.drawHouse(c: Offset, s: Float) {
    val roof = Path().apply {
        moveTo(c.x - s * 0.58f, c.y - s * 0.02f)
        lineTo(c.x, c.y - s * 0.55f)
        lineTo(c.x + s * 0.58f, c.y - s * 0.02f)
        close()
    }
    val body = Offset(c.x - s * 0.42f, c.y - s * 0.02f)
    drawRect(foil(c.y - s * 0.02f, c.y + s * 0.5f), body, Size(s * 0.84f, s * 0.52f))
    drawRect(Color(0xFF3A2500).copy(alpha = 0.85f), Offset(c.x - s * 0.08f, c.y + s * 0.2f), Size(s * 0.16f, s * 0.30f))
    drawPath(roof, foil(c.y - s * 0.55f, c.y))
    drawPath(roof, FP.GoldDark, style = Stroke(s * 0.06f))
    drawRect(Color.Black.copy(alpha = 0.5f), body, Size(s * 0.84f, s * 0.52f), style = Stroke(s * 0.04f))
}

internal fun DrawScope.drawHotel(c: Offset, s: Float) {
    val tl = Offset(c.x - s * 0.62f, c.y - s * 0.42f)
    drawRoundRect(foil(c.y - s * 0.42f, c.y + s * 0.42f), tl, Size(s * 1.24f, s * 0.84f), CornerRadius(s * 0.12f))
    drawRoundRect(FP.Red, tl, Size(s * 1.24f, s * 0.26f), CornerRadius(s * 0.12f))
    drawRoundRect(FP.GoldDark, tl, Size(s * 1.24f, s * 0.84f), CornerRadius(s * 0.12f), style = Stroke(s * 0.06f))
    for (i in 0..2) {
        drawRect(Color(0xFF3A2500), Offset(c.x - s * 0.44f + i * s * 0.32f, c.y - s * 0.08f), Size(s * 0.18f, s * 0.26f))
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
