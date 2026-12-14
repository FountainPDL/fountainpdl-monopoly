package com.fountainpdl.monopoly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val FPI = 3.1415927f

/**
 * A real 3D die: a cube rotated with matrices and projected to the screen.
 * progress 0 -> 1 tumbles and bounces, then settles with `value` facing the player.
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

private fun DrawScope.drawDice(value: Int, p: Float, seed: Int) {
    val e = 1f - (1f - p) * (1f - p) * (1f - p)
    val spin = (1f - e) * (5f + (seed % 3)) * FPI
    val rSpin = mul(
        rotX(spin),
        mul(rotY(spin * (0.75f + (seed % 4) * 0.1f)), rotZ(spin * (0.5f + ((seed / 3) % 3) * 0.15f))),
    )
    val rTilt = mul(rotX(-0.55f), rotY(0.6f))
    val r = mul(rTilt, mul(targetFor(value), rSpin))

    val dim = size.minDimension
    val k = dim * 0.26f
    val bounce = abs(sin(p * FPI * 3f)) * (1f - p) * dim * 0.22f
    val dx = (1f - e) * (if (seed % 2 == 0) -1f else 1f) * dim * 0.12f
    val cx = size.width / 2f + dx
    val cy = size.height / 2f - bounce

    // soft shadow on the table
    val shadowA = (0.32f - bounce / dim).coerceIn(0.08f, 0.32f)
    drawOval(
        Color.Black.copy(alpha = shadowA),
        Offset(size.width / 2f - dim * 0.28f + dx, size.height / 2f + dim * 0.30f),
        Size(dim * 0.56f, dim * 0.14f),
    )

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

        val lit = (n[0] * -0.35f + n[1] * 0.75f + n[2] * 0.55f).coerceIn(0f, 1f)
        val shade = 0.55f + 0.45f * lit
        val base = Color(0.95f * shade, 0.91f * shade, 0.80f * shade)
        val edge = Color(0.62f * shade, 0.56f * shade, 0.42f * shade)

        val outer = Path().apply {
            moveTo(pt(1f, 1f, 1f).x, pt(1f, 1f, 1f).y)
            lineTo(pt(-1f, 1f, 1f).x, pt(-1f, 1f, 1f).y)
            lineTo(pt(-1f, -1f, 1f).x, pt(-1f, -1f, 1f).y)
            lineTo(pt(1f, -1f, 1f).x, pt(1f, -1f, 1f).y)
            close()
        }
        drawPath(outer, edge)
        val inner = Path().apply {
            val t = 0.84f
            moveTo(pt(t, t, 1f).x, pt(t, t, 1f).y)
            lineTo(pt(-t, t, 1f).x, pt(-t, t, 1f).y)
            lineTo(pt(-t, -t, 1f).x, pt(-t, -t, 1f).y)
            lineTo(pt(t, -t, 1f).x, pt(t, -t, 1f).y)
            close()
        }
        drawPath(inner, base)
        drawPath(outer, Color.Black.copy(alpha = 0.25f), style = Stroke(width = dim * 0.008f))

        val pipColor = Color(0.04f * shade + 0.03f, 0.03f * shade + 0.02f, 0.07f * shade + 0.05f)
        for ((a0, b0) in pips(v)) {
            val pa = a0 * 1.35f
            val pb = b0 * 1.35f
            val rad = 0.17f
            val circle = Path()
            for (i in 0 until 14) {
                val ang = i * 2f * FPI / 14f
                val o = pt(pa + cos(ang) * rad, pb + sin(ang) * rad, 1.01f)
                if (i == 0) circle.moveTo(o.x, o.y) else circle.lineTo(o.x, o.y)
            }
            circle.close()
            drawPath(circle, pipColor)
        }
    }
}
