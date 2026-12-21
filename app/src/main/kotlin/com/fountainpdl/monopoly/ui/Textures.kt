package com.fountainpdl.monopoly.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random
import android.graphics.Color as AColor

/**
 * Procedural materials: polished walnut and tooled leather, painted in code.
 * Each is painted once, kept in memory, and also saved to the app's cache folder so the next
 * launch loads it instead of painting it again.
 */

/** Wood with long grain lines. `vertical` runs the grain top to bottom. `planks` adds board seams. */
private fun woodBitmap(w: Int, h: Int, vertical: Boolean, seed: Int, base: Int, planks: Boolean = false): Bitmap {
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

    p.shader = RadialGradient(
        w / 2f, h / 2f, max(w, h) * 0.78f,
        intArrayOf(AColor.argb(0, 0, 0, 0), AColor.argb(95, 0, 0, 0)),
        floatArrayOf(0.5f, 1f),
        Shader.TileMode.CLAMP,
    )
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    return bmp
}

/** Pebbled leather. `grain` scales how strong the speckle is (low for the tiles so text stays crisp). */
private fun leatherBitmap(w: Int, h: Int, base: Int, seed: Int, grain: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val rnd = Random(seed)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    c.drawColor(base)
    val n = w * h / 14
    val dark = (30 * grain).toInt()
    val light = (24 * grain).toInt()
    repeat(n) {
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        val r = 0.6f + rnd.nextFloat() * 1.3f
        p.color = if (rnd.nextBoolean()) AColor.argb(dark, 0, 0, 0) else AColor.argb(light, 255, 232, 190)
        c.drawCircle(x, y, r, p)
    }
    p.shader = RadialGradient(
        w / 2f, h / 2f, max(w, h) * 0.72f,
        intArrayOf(AColor.argb(0, 0, 0, 0), AColor.argb((80 * grain).toInt(), 0, 0, 0)),
        floatArrayOf(0.5f, 1f),
        Shader.TileMode.CLAMP,
    )
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    return bmp
}

class BoardTextures(
    val woodAcross: ImageBitmap,
    val woodDown: ImageBitmap,
    val leather: ImageBitmap,
    val tray: ImageBitmap,
)

object TextureCache {
    /** Bump when the look of a material changes, so old cached files are not reused. */
    private const val VERSION = 3
    private val memory = HashMap<String, ImageBitmap>()
    private var dir: File? = null

    fun init(context: Context) {
        dir = File(context.cacheDir, "textures").apply { mkdirs() }
    }

    private fun get(key: String, make: () -> Bitmap): ImageBitmap {
        memory[key]?.let { return it }
        val f = dir?.let { File(it, "$key.jpg") }
        val loaded: Bitmap? = if (f != null && f.exists()) {
            try {
                BitmapFactory.decodeFile(f.path)
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
        val bmp: Bitmap = loaded ?: make().also { made ->
            if (f != null) {
                try {
                    FileOutputStream(f).use { out -> made.compress(Bitmap.CompressFormat.JPEG, 92, out) }
                } catch (e: Exception) {
                    // cache is optional
                }
            }
        }
        val img = bmp.asImageBitmap()
        memory[key] = img
        return img
    }

    /** The walnut frame, the leather surface and the tray floor for a board of this size. */
    fun board(sidePx: Int, highContrast: Boolean): BoardTextures {
        val s = (sidePx / 2).coerceIn(160, 720)
        val walnut = 0xFF6B3A1E.toInt()
        val tile = if (highContrast) 0xFFF1E3C8.toInt() else 0xFFC9A06E.toInt()
        val tag = if (highContrast) "hc" else "n"
        return BoardTextures(
            woodAcross = get("wood_a_${s}_v$VERSION") { woodBitmap(s, s, false, 11, walnut) },
            woodDown = get("wood_d_${s}_v$VERSION") { woodBitmap(s, s, true, 12, walnut) },
            leather = get("leather_${s}_${tag}_v$VERSION") { leatherBitmap(s, s, tile, 21, 0.5f) },
            tray = get("tray_${s}_v$VERSION") { leatherBitmap(s, s, 0xFF4F3222.toInt(), 22, 1f) },
        )
    }

    /** The planked table that every screen sits on. */
    fun table(w: Int, h: Int): ImageBitmap =
        get("table_${w}x${h}_v$VERSION") { woodBitmap(w, h, true, 5, 0xFF3A2314.toInt(), true) }
}
