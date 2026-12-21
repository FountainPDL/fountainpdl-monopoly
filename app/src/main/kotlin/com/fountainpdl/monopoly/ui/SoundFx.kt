package com.fountainpdl.monopoly.ui

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { DICE, HOP, LAND, COIN, PAY, CARD, BUILD, BID, WIN, JAIL, CLICK }

/**
 * Sound effects made entirely in code (no audio files): each effect is synthesized once from
 * sine tones and noise, then played through a short-lived AudioTrack.
 */
object SoundFx {
    private const val RATE = 22050
    private var prefs: SharedPreferences? = null
    private val cache = HashMap<Sfx, ShortArray>()
    private val handler = Handler(Looper.getMainLooper())

    var enabled: Boolean = true
        private set

    /** 0..1, set from the settings screen. */
    var volume: Float = 0.8f

    fun init(context: Context) {
        val p = context.getSharedPreferences("rts_settings", Context.MODE_PRIVATE)
        prefs = p
        enabled = p.getBoolean("sound", true)
    }

    fun setSound(on: Boolean) {
        enabled = on
        prefs?.edit()?.putBoolean("sound", on)?.apply()
    }

    fun play(s: Sfx) {
        if (!enabled) return
        try {
            val data = cache.getOrPut(s) { synth(s) }
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val fmt = AudioFormat.Builder()
                .setSampleRate(RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(fmt)
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.setVolume(volume.coerceIn(0f, 1f))
            track.write(data, 0, data.size)
            track.play()
            handler.postDelayed({
                try {
                    track.release()
                } catch (e: Exception) {
                    // already released
                }
            }, data.size * 1000L / RATE + 250L)
        } catch (e: Exception) {
            // sound is optional: never let it crash the game
        }
    }

    // ---------------------------------------------------------------- synthesis

    private fun buf(ms: Int) = FloatArray(RATE * ms / 1000)

    private fun addTone(b: FloatArray, startMs: Int, ms: Int, f0: Float, f1: Float, vol: Float, decay: Float) {
        val start = RATE * startMs / 1000
        val n = RATE * ms / 1000
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val f = f0 + (f1 - f0) * t
            phase += 2.0 * PI * f / RATE
            val env = exp(-decay * t) * (if (i < 80) i / 80f else 1f)
            val idx = start + i
            if (idx < b.size) b[idx] += (sin(phase) * env * vol).toFloat()
        }
    }

    private fun addNoise(b: FloatArray, startMs: Int, ms: Int, vol: Float, decay: Float, seed: Int) {
        val rnd = Random(seed)
        val start = RATE * startMs / 1000
        val n = RATE * ms / 1000
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = exp(-decay * t) * (if (i < 40) i / 40f else 1f)
            val idx = start + i
            if (idx < b.size) b[idx] += (rnd.nextFloat() * 2f - 1f) * env * vol
        }
    }

    private fun pcm(b: FloatArray): ShortArray =
        ShortArray(b.size) { (b[it].coerceIn(-1f, 1f) * 30000f).toInt().toShort() }

    private fun synth(s: Sfx): ShortArray {
        val b: FloatArray
        when (s) {
            Sfx.DICE -> {
                b = buf(900)
                for (k in 0 until 9) addNoise(b, k * 95, 70, 0.55f, 5f, k + 1)
                addTone(b, 0, 900, 90f, 70f, 0.15f, 3f)
            }
            Sfx.HOP -> {
                b = buf(90)
                addTone(b, 0, 90, 520f, 780f, 0.5f, 4f)
            }
            Sfx.LAND -> {
                b = buf(160)
                addTone(b, 0, 160, 140f, 70f, 0.9f, 5f)
            }
            Sfx.COIN -> {
                b = buf(320)
                addTone(b, 0, 120, 1318f, 1318f, 0.5f, 3f)
                addTone(b, 90, 230, 1760f, 1760f, 0.5f, 4f)
            }
            Sfx.PAY -> {
                b = buf(320)
                addTone(b, 0, 140, 660f, 660f, 0.5f, 3f)
                addTone(b, 120, 200, 440f, 440f, 0.5f, 4f)
            }
            Sfx.CARD -> {
                b = buf(280)
                addNoise(b, 0, 260, 0.4f, 3.5f, 77)
                addTone(b, 0, 260, 300f, 900f, 0.15f, 3f)
            }
            Sfx.BUILD -> {
                b = buf(380)
                addNoise(b, 0, 60, 0.8f, 6f, 5)
                addTone(b, 0, 120, 200f, 120f, 0.7f, 6f)
                addNoise(b, 170, 60, 0.8f, 6f, 6)
                addTone(b, 170, 140, 220f, 130f, 0.7f, 6f)
            }
            Sfx.BID -> {
                b = buf(110)
                addTone(b, 0, 110, 880f, 880f, 0.45f, 4f)
            }
            Sfx.WIN -> {
                b = buf(900)
                val notes = listOf(523f, 659f, 784f, 1046f)
                for (i in notes.indices) addTone(b, i * 170, 300, notes[i], notes[i], 0.45f, 3f)
            }
            Sfx.JAIL -> {
                b = buf(450)
                addTone(b, 0, 450, 120f, 90f, 0.6f, 2f)
                addTone(b, 0, 450, 126f, 95f, 0.4f, 2f)
            }
            Sfx.CLICK -> {
                b = buf(40)
                addTone(b, 0, 40, 1000f, 1000f, 0.4f, 6f)
            }
        }
        return pcm(b)
    }
}
