package com.milmargens.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, zero-asset procedural SoundScape & Haptics engine (docs/07-arte.md).
 * Generates warm acoustic plucked chords, crystalline coin clinks, soft wood clicks,
 * rain drops, and thunder rumbles on a background coroutine without blocking UI frames.
 */
class SoundScape(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    @Volatile var audioEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true

    fun playCue(cue: String?) {
        if (cue == null) return
        when (cue) {
            "click" -> {
                hapticTick(10L, 45)
                playTone(520.0, 55, decay = 28.0, gain = 0.14f)
            }
            "coin" -> {
                hapticTick(14L, 70)
                playChord(listOf(1046.5, 1318.5, 1568.0), 180, staggerMs = 28, decay = 11.0, gain = 0.15f)
            }
            "era", "festival" -> {
                hapticTick(28L, 120)
                playChord(listOf(392.0, 493.88, 587.33, 783.99), 480, staggerMs = 55, decay = 4.5, gain = 0.16f)
            }
            "heal" -> {
                hapticTick(16L, 65)
                playChord(listOf(523.25, 659.25, 783.99), 300, staggerMs = 40, decay = 6.5, gain = 0.15f)
            }
            "rain" -> {
                hapticTick(12L, 50)
                playNoiseBurst(220, lowPass = 0.18f, gain = 0.12f)
            }
            "storm" -> {
                hapticTick(45L, 180)
                playNoiseBurst(380, lowPass = 0.06f, gain = 0.22f)
            }
        }
    }

    fun hapticSliderStep() {
        hapticTick(8L, 40)
    }

    private fun hapticTick(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, decay: Double, gain: Float) {
        if (!audioEnabled) return
        scope.launch {
            val sr = 22050
            val count = (sr * durationMs) / 1000
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sr
                val env = exp(-t * decay)
                val wave = sin(2.0 * PI * freqHz * t) + 0.3 * sin(4.0 * PI * freqHz * t)
                pcm[i] = (wave * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writePcm(pcm, sr)
        }
    }

    private fun playChord(freqs: List<Double>, durationMs: Int, staggerMs: Int, decay: Double, gain: Float) {
        if (!audioEnabled) return
        scope.launch {
            val sr = 22050
            val totalMs = durationMs + staggerMs * freqs.size
            val count = (sr * totalMs) / 1000
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / sr
                var sum = 0.0
                for (n in freqs.indices) {
                    val startT = (n * staggerMs) / 1000.0
                    val dt = t - startT
                    if (dt >= 0.0) {
                        val env = exp(-dt * decay)
                        sum += (sin(2.0 * PI * freqs[n] * dt) + 0.22 * sin(4.0 * PI * freqs[n] * dt)) * env
                    }
                }
                val sample = (sum / freqs.size.coerceAtLeast(1)) * gain * Short.MAX_VALUE
                pcm[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writePcm(pcm, sr)
        }
    }

    private fun playNoiseBurst(durationMs: Int, lowPass: Float, gain: Float) {
        if (!audioEnabled) return
        scope.launch {
            val sr = 22050
            val count = (sr * durationMs) / 1000
            val pcm = ShortArray(count)
            var prev = 0f
            for (i in 0 until count) {
                val t = i.toDouble() / sr
                val env = exp(-t * 6.0).toFloat()
                val raw = Random.nextFloat() * 2f - 1f
                prev += lowPass * (raw - prev)
                pcm[i] = (prev * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writePcm(pcm, sr)
        }
    }

    private fun writePcm(pcm: ShortArray, sampleRate: Int) {
        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pcm.size * 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L) / sampleRate + 60L)
            track.stop()
            track.release()
        }
    }
}
