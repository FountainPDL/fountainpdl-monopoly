package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val FPI = 3.1415927f

/**
 * A casino-style die rendered as a real 3D cube: rounded edges, lit faces with a soft gradient and
 * a specular glint, recessed glossy pips, a soft contact shadow, and a tumble that bounces across the
 * table and settles at a slight angle with `value` facing up.
 * progress 0 -> 1 plays the roll.
 */
@Composable
fun Dice3D(value: Int, progress: Float, seed: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawDice(value.coerceIn(1, 6), progress.coerceIn(0f, 1f), seed) }
}

private fun rotX(a: Float): FloatArray {
    val c = cos(a); val s = sin(a)
    return floatArrayOf(1f, 0f, 0f, 0f, c, -s, 0f, s, c)
}

private fun rotY(a: Float): FloatArray {
    val c = cos(a); val s = sin(a)
    return floatArrayOf(c, 0f, s, 0f, 1f, 0f, -s, 0f, c)
}

private fun rotZ(a: Float): FloatArray {
    val c = cos(a); val s = sin(a)
    return floatArrayOf(c, -s, 0f, s, c, 0f, 0f, 0f, 1f)
}

private fun mul(a: FloatArray, b: FloatArray): FloatArray {
    val r = FloatArray(9)
    for (i in 0 until 3) {
        for (j in 0 until 3) {
            var sum = 0f
            for (k in 0 until 3) sum += a[i * 3 + k] * b[k * 3 + j]
            r[i * 3 + j] = sum
        }
    }
    return r
}

private fun applyM(m: FloatArray, x: Float, y: Float, z: Float): FloatArray = floatArrayOf(
    m[0] * x + m[1] * y + m[2] * z,
    m[3] * x + m[4] * y + m[5] * z,
    m[6] * x + m[7] * y + m[8] * z,
)

/** Rotation that turns the face showing `v` towards the viewer (+Z). */
private fun targetFor(v: Int): FloatArray = when (v) {
    1 -> floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    2 -> rotY(-FPI / 2f)
    3 -> rotX(FPI / 2f)
    4 -> rotX(-FPI / 2f)
    5 -> rotY(FPI / 2f)
    else -> rotY(FPI)
}

// Each face: normal (3), tangent 1 (3), tangent 2 (3). Opposite faces add up to 7.
private val FACES: List<FloatArray> = listOf(
    floatArrayOf(0f, 0f, 1f, 1f, 0f, 0f, 0f, 1f, 0f),     // 1: +Z
    floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f),    // 2: +X
    floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, -1f),    // 3: +Y
    floatArrayOf(0f, -1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f),    // 4: -Y
    floatArrayOf(-1f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f),    // 5: -X
    floatArrayOf(0f, 0f, -1f, -1f, 0f, 0f, 0f, 1f, 0f),   // 6: -Z
)

private fun pips(v: Int): List<Pair<Float, Float>> = when (v) {
    1 -> listOf(0f to 0f)
    2 -> listOf(-0.5f to 0.5f, 0.5f to -0.5f)
    3 -> listOf(-0.5f to 0.5f, 0f to 0f, 0.5f to -0.5f)
    4 -> listOf(-0.5f to -0.5f, 0.5f to -0.5f, -0.5f to 0.5f, 0.5f to 0.5f)
    5 -> listOf(-0.5f to -0.5f, 0.5f to -0.5f, 0f to 0f, -0.5f to 0.5f, 0.5f to 0.5f)
    else -> listOf(-0.5f to -0.5f, 0.5f to -0.5f, -0.5f to 0f, 0.5f to 0f, -0.5f to 0.5f, 0.5f to 0.5f)
}

/** A quad with softly rounded corners, built from its four projected corner points. */
private fun roundedQuad(pts: List<Offset>, r: Float): Path {
    val path = Path()
    val n = pts.size
    for (i in 0 until n) {
        val prev = pts[(i + n - 1) % n]
        val cur = pts[i]
        val next = pts[(i + 1) % n]
        val a = cur + (prev - cur) * r
        val b = cur + (next - cur) * r
        if (i == 0) path.moveTo(a.x, a.y) else path.lineTo(a.x, a.y)
        path.quadraticBezierTo(cur.x, cur.y, b.x, b.y)
    }
    path.close()
    return path
}

private fun DrawScope.drawDice(value: Int, p: Float, seed: Int) {
    // motion: a tumble that slows to a stop, three bounces that die away, a slide in from the side
    val e = 1f - (1f - p).pow(3)
    val spin = (1f - e) * (4.2f + (seed % 3) * 0.9f) * FPI
    val rSpin = mul(
        rotX(spin * (1.0f + (seed % 2) * 0.25f)),
        mul(rotY(spin * (0.7f + (seed % 4) * 0.12f)), rotZ(spin * (0.45f + ((seed / 3) % 3) * 0.14f))),
    )
    val yaw = ((seed * 37) % 31 - 15) * FPI / 180f * e          // comes to rest slightly turned
    val rTilt = mul(rotX(-0.62f), rotY(0.5f))                  // the viewing angle
    val r = mul(rotZ(yaw), mul(rTilt, mul(targetFor(value), rSpin)))

    val dim = size.minDimension
    val k = dim * 0.245f
    val air = abs(sin(p * FPI * 3.2f)) * (1f - p).pow(1.5f)    // 0 on the table, 1 at the top of a bounce
    val lift = air * dim * 0.32f
    val slide = (1f - e) * (if (seed % 2 == 0) -1f else 1f) * dim * 0.55f
    val cx = size.width / 2f + slide
    val cy = size.height / 2f - lift

    // contact shadow on the table: softer and lighter the higher the die is
    val floorY = size.height / 2f + dim * 0.30f
    val shadowA = (0.34f * (1f - air * 0.85f)).coerceIn(0.06f, 0.34f)
    val spread = 1f + air * 0.5f
    for (i in 0..3) {
        val g = 1f + i * 0.28f
        drawOval(
            Color.Black.copy(alpha = shadowA * (0.34f - i * 0.07f)),
            Offset(size.width / 2f + slide * 0.9f - dim * 0.30f * g * spread, floorY - dim * 0.08f * g),
            Size(dim * 0.60f * g * spread, dim * 0.16f * g),
        )
    }

    val light = floatArrayOf(-0.4f, 0.8f, 0.45f)
    val ll = sqrt(light[0] * light[0] + light[1] * light[1] + light[2] * light[2])

    for (v in 1..6) {
        val f = FACES[v - 1]
        val n = applyM(r, f[0], f[1], f[2])
        if (n[2] <= 0.02f) continue

        fun pt(a: Float, b: Float, h: Float): Offset {
            val x = f[0] * h + f[3] * a + f[6] * b
            val y = f[1] * h + f[4] * a + f[7] * b
            val z = f[2] * h + f[5] * a + f[8] * b
            val w = applyM(r, x, y, z)
            return Offset(cx + w[0] * k, cy - w[1] * k)
        }

        val lit = ((n[0] * light[0] + n[1] * light[1] + n[2] * light[2]) / ll).coerceIn(0f, 1f)
        val shade = 0.50f + 0.50f * lit.pow(0.8f)
        val base = Color(0.97f * shade, 0.94f * shade, 0.85f * shade)
        val hi = Color((0.97f * shade * 1.07f).coerceAtMost(1f), (0.94f * shade * 1.07f).coerceAtMost(1f), (0.85f * shade * 1.07f).coerceAtMost(1f))
        val lo = Color(0.97f * shade * 0.80f, 0.94f * shade * 0.80f, 0.85f * shade * 0.80f)

        val corners = listOf(pt(1f, 1f, 1f), pt(-1f, 1f, 1f), pt(-1f, -1f, 1f), pt(1f, -1f, 1f))
        val face = roundedQuad(corners, 0.26f)

        // ivory body with a soft gradient across the face
        drawPath(face, Brush.linearGradient(listOf(hi, base, lo), start = pt(-1f, 1f, 1f), end = pt(1f, -1f, 1f)))
        // edge definition: a dark outline and a bright rim on the lit side
        drawPath(face, Color.Black.copy(alpha = 0.30f), style = Stroke(dim * 0.012f))
        val inner = roundedQuad(
            listOf(pt(0.9f, 0.9f, 1f), pt(-0.9f, 0.9f, 1f), pt(-0.9f, -0.9f, 1f), pt(0.9f, -0.9f, 1f)),
            0.28f,
        )
        drawPath(inner, Color.White.copy(alpha = 0.22f * lit), style = Stroke(dim * 0.010f))
        // specular glint toward the light
        val glint = roundedQuad(
            listOf(pt(0.7f, 0.9f, 1f), pt(-0.2f, 0.9f, 1f), pt(-0.2f, 0.45f, 1f), pt(0.7f, 0.45f, 1f)),
            0.4f,
        )
        drawPath(glint, Color.White.copy(alpha = 0.20f * lit * lit))

        // recessed, glossy pips
        for ((a0, b0) in pips(v)) {
            val pa = a0 * 1.32f
            val pb = b0 * 1.32f
            val centre = pt(pa, pb, 1f)
            val radius = 0.17f
            fun ring(rad: Float, h: Float, da: Float = 0f, db: Float = 0f): Path {
                val path = Path()
                for (i in 0 until 16) {
                    val ang = i * 2f * FPI / 16f
                    val o = pt(pa + da + cos(ang) * rad, pb + db + sin(ang) * rad, h)
                    if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                }
                path.close()
                return path
            }
            val edge = ring(radius * 1.16f, 1f)
            val hole = ring(radius, 1f)
            val rpx = (pt(pa + radius, pb, 1f) - centre).getDistance()
            drawPath(edge, Color.Black.copy(alpha = 0.18f))                        // shadow rim around the pip
            drawPath(
                hole,
                Brush.radialGradient(
                    listOf(Color(0xFF050505), Color(0xFF26211D)),
                    center = centre + Offset(rpx * 0.12f, rpx * 0.18f),
                    radius = rpx * 1.25f,
                ),
            )
            drawCircle(Color.White.copy(alpha = 0.30f * (0.4f + lit)), rpx * 0.20f, centre + Offset(-rpx * 0.32f, -rpx * 0.34f))
        }
    }
}
