package com.fountainpdl.monopoly.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val TOKEN_KINDS = 8

val TokenNames = listOf("Crown", "Tower", "Car", "Top hat", "Gem", "House", "Coin", "Star")

/** The metal each piece is cast in. Players are told apart by the enamel disc under the piece. */
val TokenMetals = listOf(
    Color(0xFFE6BC4C), // crown: gold
    Color(0xFFC9CFD8), // tower: silver
    Color(0xFFC38A52), // car: bronze
    Color(0xFF9AA2AE), // top hat: pewter
    Color(0xFF9ED2E6), // gem: crystal
    Color(0xFFC4733E), // house: copper
    Color(0xFFF0CB5A), // coin: bright gold
    Color(0xFFE6E9EE), // star: platinum
)

val TokenColors = listOf(
    Color(0xFFE0B040), // gold
    Color(0xFF9B6BFF), // violet
    Color(0xFFE34453), // red
    Color(0xFF2DD4BF), // teal
    Color(0xFF3B82F6), // blue
    Color(0xFF34D399), // green
    Color(0xFFFB923C), // orange
    Color(0xFFF472B6), // pink
)

/**
 * Draws a cast-metal game piece standing on an enamel disc in the player's colour.
 * `center` is where it stands on the tile, `s` its size, `lift` raises it for the hop
 * (the shadow and disc stay on the tile).
 */
fun DrawScope.drawToken(kind: Int, center: Offset, s: Float, player: Color, lift: Float = 0f) {
    val k = ((kind % TOKEN_KINDS) + TOKEN_KINDS) % TOKEN_KINDS
    val color = TokenMetals[k]
    val cx = center.x
    val cy = center.y - lift - s * 0.06f
    val light = lerp(color, Color.White, 0.55f)
    val dark = lerp(color, Color.Black, 0.5f)
    val outline = Stroke(width = s * 0.04f)

    drawOval(Color.Black.copy(alpha = 0.40f), Offset(center.x - s * 0.44f, center.y + s * 0.30f), Size(s * 0.88f, s * 0.24f))
    drawOval(player, Offset(center.x - s * 0.40f, center.y + s * 0.22f), Size(s * 0.80f, s * 0.24f))
    drawOval(FP.GoldLight, Offset(center.x - s * 0.40f, center.y + s * 0.22f), Size(s * 0.80f, s * 0.24f), style = Stroke(s * 0.03f))

    fun fill(p: Path) {
        drawPath(
            p,
            Brush.linearGradient(
                listOf(light, color, dark, color),
                start = Offset(cx - s * 0.4f, cy - s * 0.4f),
                end = Offset(cx + s * 0.4f, cy + s * 0.4f),
            ),
        )
        drawPath(p, dark, style = outline)
        clipPath(p) {
            drawRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), cy - s * 0.4f, cy),
                Offset(cx - s * 0.5f, cy - s * 0.45f),
                Size(s, s * 0.5f),
            )
        }
    }

    when (k) {
        0 -> { // crown
            val p = Path().apply {
                moveTo(cx - s * 0.38f, cy + s * 0.22f)
                lineTo(cx - s * 0.38f, cy - s * 0.20f)
                lineTo(cx - s * 0.19f, cy)
                lineTo(cx, cy - s * 0.30f)
                lineTo(cx + s * 0.19f, cy)
                lineTo(cx + s * 0.38f, cy - s * 0.20f)
                lineTo(cx + s * 0.38f, cy + s * 0.22f)
                close()
            }
            fill(p)
            drawCircle(Color.White.copy(alpha = 0.9f), s * 0.05f, Offset(cx, cy + s * 0.10f))
        }
        1 -> { // tower
            val p = Path().apply {
                moveTo(cx - s * 0.20f, cy + s * 0.24f)
                lineTo(cx - s * 0.20f, cy - s * 0.22f)
                lineTo(cx - s * 0.08f, cy - s * 0.22f)
                lineTo(cx - s * 0.08f, cy - s * 0.34f)
                lineTo(cx + s * 0.08f, cy - s * 0.34f)
                lineTo(cx + s * 0.08f, cy - s * 0.22f)
                lineTo(cx + s * 0.20f, cy - s * 0.22f)
                lineTo(cx + s * 0.20f, cy + s * 0.24f)
                close()
            }
            fill(p)
            for (r in 0..2) {
                for (c in 0..1) {
                    drawRect(
                        Color.White.copy(alpha = 0.75f),
                        Offset(cx - s * 0.13f + c * s * 0.15f, cy - s * 0.14f + r * s * 0.13f),
                        Size(s * 0.08f, s * 0.07f),
                    )
                }
            }
        }
        2 -> { // car
            val p = Path().apply {
                moveTo(cx - s * 0.40f, cy + s * 0.16f)
                lineTo(cx - s * 0.40f, cy + s * 0.02f)
                lineTo(cx - s * 0.24f, cy - s * 0.04f)
                lineTo(cx - s * 0.14f, cy - s * 0.22f)
                lineTo(cx + s * 0.14f, cy - s * 0.22f)
                lineTo(cx + s * 0.26f, cy - s * 0.04f)
                lineTo(cx + s * 0.40f, cy + s * 0.02f)
                lineTo(cx + s * 0.40f, cy + s * 0.16f)
                close()
            }
            fill(p)
            drawCircle(Color(0xFF111111), s * 0.09f, Offset(cx - s * 0.22f, cy + s * 0.18f))
            drawCircle(Color(0xFF111111), s * 0.09f, Offset(cx + s * 0.22f, cy + s * 0.18f))
            drawCircle(light, s * 0.035f, Offset(cx - s * 0.22f, cy + s * 0.18f))
            drawCircle(light, s * 0.035f, Offset(cx + s * 0.22f, cy + s * 0.18f))
        }
        3 -> { // top hat
            drawOval(color, Offset(cx - s * 0.42f, cy + s * 0.08f), Size(s * 0.84f, s * 0.18f))
            drawOval(dark, Offset(cx - s * 0.42f, cy + s * 0.08f), Size(s * 0.84f, s * 0.18f), style = outline)
            val p = Path().apply {
                moveTo(cx - s * 0.24f, cy + s * 0.16f)
                lineTo(cx - s * 0.22f, cy - s * 0.28f)
                lineTo(cx + s * 0.22f, cy - s * 0.28f)
                lineTo(cx + s * 0.24f, cy + s * 0.16f)
                close()
            }
            fill(p)
            drawRect(dark, Offset(cx - s * 0.235f, cy - s * 0.04f), Size(s * 0.47f, s * 0.09f))
        }
        4 -> { // gem
            val p = Path().apply {
                moveTo(cx - s * 0.36f, cy - s * 0.06f)
                lineTo(cx - s * 0.20f, cy - s * 0.28f)
                lineTo(cx + s * 0.20f, cy - s * 0.28f)
                lineTo(cx + s * 0.36f, cy - s * 0.06f)
                lineTo(cx, cy + s * 0.30f)
                close()
            }
            fill(p)
            drawLine(dark, Offset(cx - s * 0.36f, cy - s * 0.06f), Offset(cx + s * 0.36f, cy - s * 0.06f), strokeWidth = s * 0.035f)
            drawLine(dark, Offset(cx - s * 0.10f, cy - s * 0.28f), Offset(cx - s * 0.04f, cy - s * 0.06f), strokeWidth = s * 0.03f)
            drawLine(dark, Offset(cx + s * 0.10f, cy - s * 0.28f), Offset(cx + s * 0.04f, cy - s * 0.06f), strokeWidth = s * 0.03f)
        }
        5 -> { // house
            val p = Path().apply {
                moveTo(cx - s * 0.34f, cy + s * 0.24f)
                lineTo(cx - s * 0.34f, cy - s * 0.04f)
                lineTo(cx, cy - s * 0.34f)
                lineTo(cx + s * 0.34f, cy - s * 0.04f)
                lineTo(cx + s * 0.34f, cy + s * 0.24f)
                close()
            }
            fill(p)
            drawRect(dark, Offset(cx - s * 0.07f, cy + s * 0.08f), Size(s * 0.14f, s * 0.16f))
        }
        6 -> { // coin with N
            drawCircle(Brush.verticalGradient(listOf(light, color), cy - s * 0.34f, cy + s * 0.34f), s * 0.34f, Offset(cx, cy))
            drawCircle(dark, s * 0.34f, Offset(cx, cy), style = outline)
            drawCircle(dark.copy(alpha = 0.6f), s * 0.26f, Offset(cx, cy), style = Stroke(s * 0.025f))
            val w = s * 0.055f
            drawLine(dark, Offset(cx - s * 0.11f, cy + s * 0.12f), Offset(cx - s * 0.11f, cy - s * 0.12f), strokeWidth = w)
            drawLine(dark, Offset(cx - s * 0.11f, cy - s * 0.12f), Offset(cx + s * 0.11f, cy + s * 0.12f), strokeWidth = w)
            drawLine(dark, Offset(cx + s * 0.11f, cy + s * 0.12f), Offset(cx + s * 0.11f, cy - s * 0.12f), strokeWidth = w)
            drawLine(dark, Offset(cx - s * 0.17f, cy - s * 0.03f), Offset(cx + s * 0.17f, cy - s * 0.03f), strokeWidth = w * 0.7f)
            drawLine(dark, Offset(cx - s * 0.17f, cy + s * 0.05f), Offset(cx + s * 0.17f, cy + s * 0.05f), strokeWidth = w * 0.7f)
        }
        else -> { // star
            val p = Path()
            for (i in 0 until 10) {
                val ang = -PI / 2 + i * PI / 5
                val r = if (i % 2 == 0) s * 0.36f else s * 0.15f
                val x = cx + (cos(ang) * r).toFloat()
                val y = cy + (sin(ang) * r).toFloat() + s * 0.02f
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            fill(p)
        }
    }
}
