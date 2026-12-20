package com.fountainpdl.monopoly.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random
import android.graphics.Color as AColor

/**
 * Procedural materials, painted once and reused: polished walnut and tooled leather.
 * Nothing is loaded from a file, so the app stays small.
 */

/** Wood with long grain lines. `vertical` runs the grain top to bottom. `planks` adds board seams. */
fun woodTexture(w: Int, h: Int, vertical: Boolean, seed: Int, base: Int, planks: Boolean = false): ImageBitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val rnd = Random(seed)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    c.drawColor(base)

    val across = if (vertical) w else h      // number of grain lines
    val along = if (vertical) h else w       // length of each line
    for (i in 0 until across) {
        val light = rnd.nextBoolean()
        val a = 10 + rnd.nextInt(32)
        p.color = if (light) AColor.argb(a, 255, 205, 150) else AColor.argb(a + 10, 28, 12, 3)
        p.strokeWidth = 1f + rnd.nextFloat() * 2.2f
        val phase = rnd.nextFloat() * 6.28f
        val amp = 0.8f + rnd.nextFloat() * 3.5f
        val freq = 0.004f + rnd.nextFloat() * 0.012f
        var t = 0
        var prev = amp * sin(phase)
        while (t < along) {
            val nt = t + 14
            val next = amp * sin(phase + nt * freq)
            if (vertical) {
                c.drawLine(i + prev, t.toFloat(), i + next, nt.toFloat(), p)
            } else {
                c.drawLine(t.toFloat(), i + prev, nt.toFloat(), i + next, p)
            }
            prev = next
            t = nt
        }
    }

    // a few darker figure streaks, like heartwood
    repeat(6) {
        val pos = rnd.nextInt(across)
        p.color = AColor.argb(26, 40, 16, 4)
        p.strokeWidth = 6f + rnd.nextFloat() * 14f
        if (vertical) c.drawLine(pos.toFloat(), 0f, pos + 8f, along.toFloat(), p)
        else c.drawLine(0f, pos.toFloat(), along.toFloat(), pos + 8f, p)
    }

    if (planks) {
        val plankW = max(60, (if (vertical) w else h) / 5)
        var x = plankW
        while (x < across) {
            val shade = if (rnd.nextBoolean()) AColor.argb(22, 255, 220, 170) else AColor.argb(30, 0, 0, 0)
            p.color = shade
            p.strokeWidth = plankW.toFloat()
            if (vertical) c.drawLine(x - plankW / 2f, 0f, x - plankW / 2f, along.toFloat(), p)
            else c.drawLine(0f, x - plankW / 2f, along.toFloat(), x - plankW / 2f, p)
            p.color = AColor.argb(150, 8, 3, 0)
            p.strokeWidth = 2f
            if (vertical) c.drawLine(x.toFloat(), 0f, x.toFloat(), along.toFloat(), p)
            else c.drawLine(0f, x.toFloat(), along.toFloat(), x.toFloat(), p)
            p.color = AColor.argb(60, 255, 215, 160)
            p.strokeWidth = 1f
            if (vertical) c.drawLine(x + 2f, 0f, x + 2f, along.toFloat(), p)
            else c.drawLine(0f, x + 2f, along.toFloat(), x + 2f, p)
            x += plankW
        }
    }

    // gentle darkening toward the edges
    p.shader = RadialGradient(
        w / 2f, h / 2f, max(w, h) * 0.78f,
        intArrayOf(AColor.argb(0, 0, 0, 0), AColor.argb(95, 0, 0, 0)),
        floatArrayOf(0.5f, 1f),
        Shader.TileMode.CLAMP,
    )
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    return bmp.asImageBitmap()
}

/** Pebbled leather: a flat colour with fine light and dark grain and a soft vignette. */
fun leatherTexture(w: Int, h: Int, base: Int, seed: Int): ImageBitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val rnd = Random(seed)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    c.drawColor(base)
    val n = w * h / 14
    repeat(n) {
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        val r = 0.6f + rnd.nextFloat() * 1.3f
        p.color = if (rnd.nextBoolean()) AColor.argb(30, 0, 0, 0) else AColor.argb(24, 255, 232, 190)
        c.drawCircle(x, y, r, p)
    }
    p.shader = RadialGradient(
        w / 2f, h / 2f, max(w, h) * 0.72f,
        intArrayOf(AColor.argb(0, 0, 0, 0), AColor.argb(80, 0, 0, 0)),
        floatArrayOf(0.5f, 1f),
        Shader.TileMode.CLAMP,
    )
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    return bmp.asImageBitmap()
}

/** Everything the board needs, painted at half resolution for speed and drawn scaled up. */
class BoardTextures(
    val woodAcross: ImageBitmap,
    val woodDown: ImageBitmap,
    val leather: ImageBitmap,
    val tray: ImageBitmap,
)

fun makeBoardTextures(sidePx: Int): BoardTextures {
    val s = (sidePx / 2).coerceIn(160, 720)
    return BoardTextures(
        woodAcross = woodTexture(s, s, vertical = false, seed = 11, base = 0xFF6B3A1E.toInt()),
        woodDown = woodTexture(s, s, vertical = true, seed = 12, base = 0xFF6B3A1E.toInt()),
        leather = leatherTexture(s, s, 0xFF8F6038.toInt(), 21),
        tray = leatherTexture(s, s, 0xFF4F3222.toInt(), 22),
    )
}
