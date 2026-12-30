package com.milmargens.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.milmargens.sim.Season
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ultra-lightweight streaming procedural SoundScape, Adaptive Music & Haptics engine.
 *
 * Uses a precomputed 1024-entry sine wavetable, multiplicative exponential envelopes,
 * control-rate LFOs, and 16 kHz / 2048-sample chunks (~0.3% CPU, zero per-sample trig/exp).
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
    @Volatile var musicVolume: Float = 0.65f
    @Volatile var ambienceVolume: Float = 0.70f
    @Volatile var sfxVolume: Float = 0.85f

    @Volatile private var envZoom: Float = 1.0f
    @Volatile private var envDusk: Float = 0f
    @Volatile private var envIsWar: Boolean = false
    @Volatile private var envIsFestival: Boolean = false
    @Volatile private var envHasRain: Boolean = false
    @Volatile private var envSeason: Season = Season.WATERS
    @Volatile private var isPausedByLifecycle: Boolean = false

    private var streamJob: Job? = null

    private class Voice {
        @Volatile var active = false
        var kind = 0 // 0=bell, 1=plucked, 2=noise
        var freq = 440f
        var freqEnd = 440f
        var ageSamples = 0
        var totalSamples = 4000
        var env = 1f
        var decayMul = 0.999f
        var gain = 0.15f
        var lpCoeff = 0.15f
        var lpState = 0f
        var phase = 0f // 0..TABLE_SIZE
        var delaySamples = 0
        var isMusic = false
    }

    private val voicePool = Array(12) { Voice() }
    private val poolLock = Any()

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val TABLE_SIZE = 1024
        private const val TABLE_MASK = TABLE_SIZE - 1
        private val SINE_TABLE = FloatArray(TABLE_SIZE) { i ->
            sin(2.0 * PI * i / TABLE_SIZE).toFloat()
        }
    }

    init {
        startStreamLoop()
    }

    fun updateEnvironment(
        zoom: Float,
        dusk: Float,
        season: Season,
        isWar: Boolean,
        isFestival: Boolean,
        hasRain: Boolean
    ) {
        envZoom = zoom.coerceIn(0.4f, 3.2f)
        envDusk = dusk.coerceIn(0f, 1f)
        envSeason = season
        envIsWar = isWar
        envIsFestival = isFestival
        envHasRain = hasRain
    }

    fun pauseEngine() {
        isPausedByLifecycle = true
    }

    fun resumeEngine() {
        isPausedByLifecycle = false
        if (streamJob == null || streamJob?.isActive != true) {
            startStreamLoop()
        }
    }

    fun release() {
        isPausedByLifecycle = true
        streamJob?.cancel()
        streamJob = null
    }

    fun playCue(cue: String?) {
        if (cue == null) return
        when (cue) {
            "click" -> {
                hapticTick(10L, 45)
                spawnVoice(kind = 1, freq = 520f, dur = 0.07f, decay = 32f, gain = 0.16f)
            }
            "build" -> {
                hapticTick(18L, 85)
                spawnVoice(kind = 1, freq = 220f, freqEnd = 160f, dur = 0.11f, decay = 22f, gain = 0.22f)
                spawnVoice(kind = 1, freq = 440f, dur = 0.12f, decay = 18f, gain = 0.14f, delay = 0.055f)
            }
            "coin" -> {
                hapticTick(14L, 70)
                spawnVoice(kind = 0, freq = 1046.5f, dur = 0.18f, decay = 13f, gain = 0.14f)
                spawnVoice(kind = 0, freq = 1318.5f, dur = 0.20f, decay = 11f, gain = 0.14f, delay = 0.03f)
                spawnVoice(kind = 0, freq = 1568.0f, dur = 0.24f, decay = 10f, gain = 0.12f, delay = 0.06f)
            }
            "era", "festival" -> {
                hapticTick(28L, 120)
                val notes = floatArrayOf(392.0f, 493.88f, 587.33f, 783.99f)
                notes.forEachIndexed { idx, f ->
                    spawnVoice(kind = 1, freq = f, dur = 0.55f, decay = 4.2f, gain = 0.16f, delay = idx * 0.06f)
                }
            }
            "invention" -> {
                hapticTick(24L, 110)
                val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f, 1318.5f)
                notes.forEachIndexed { idx, f ->
                    spawnVoice(kind = 0, freq = f, dur = 0.45f, decay = 5.5f, gain = 0.15f, delay = idx * 0.045f)
                }
            }
            "heal" -> {
                hapticTick(16L, 65)
                spawnVoice(kind = 0, freq = 523.25f, dur = 0.30f, decay = 6.5f, gain = 0.14f)
                spawnVoice(kind = 0, freq = 659.25f, dur = 0.32f, decay = 6.5f, gain = 0.13f, delay = 0.04f)
                spawnVoice(kind = 0, freq = 783.99f, dur = 0.36f, decay = 6.0f, gain = 0.12f, delay = 0.08f)
            }
            "rain" -> {
                hapticTick(12L, 50)
                spawnVoice(kind = 2, freq = 0f, dur = 0.26f, decay = 6.5f, gain = 0.14f, lp = 0.22f)
            }
            "storm", "meteor" -> {
                hapticTick(48L, 195)
                spawnVoice(kind = 2, freq = 0f, dur = 0.50f, decay = 4.0f, gain = 0.26f, lp = 0.065f)
                spawnVoice(kind = 1, freq = 110f, freqEnd = 52f, dur = 0.42f, decay = 5.5f, gain = 0.20f)
            }
            "eruption" -> {
                hapticTick(55L, 185)
                spawnVoice(kind = 2, freq = 0f, dur = 1.4f, decay = 2.8f, gain = 0.28f, lp = 0.035f)
                spawnVoice(kind = 1, freq = 63f, freqEnd = 31f, dur = 1.2f, decay = 3.3f, gain = 0.19f)
            }
            "clash" -> {
                hapticTick(26L, 140)
                spawnVoice(kind = 2, freq = 0f, dur = 0.14f, decay = 18f, gain = 0.20f, lp = 0.45f)
                spawnVoice(kind = 0, freq = 860f, freqEnd = 540f, dur = 0.18f, decay = 14f, gain = 0.16f)
            }
            "blocked" -> {
                hapticTick(18L, 90)
                spawnVoice(kind = 1, freq = 180f, freqEnd = 135f, dur = 0.14f, decay = 16f, gain = 0.16f)
            }
        }
    }

    fun hapticSliderStep() {
        hapticTick(8L, 40)
    }

    private fun spawnVoice(
        kind: Int,
        freq: Float,
        freqEnd: Float = freq,
        dur: Float,
        decay: Float,
        gain: Float,
        lp: Float = 0.15f,
        delay: Float = 0f,
        isMusic: Boolean = false
    ) {
        if (!audioEnabled) return
        synchronized(poolLock) {
            val slot = voicePool.firstOrNull { !it.active } ?: voicePool.maxBy { it.ageSamples }
            slot.kind = kind
            slot.freq = freq
            slot.freqEnd = freqEnd
            slot.ageSamples = 0
            slot.totalSamples = (dur * SAMPLE_RATE).toInt().coerceAtLeast(120)
            slot.env = 1.0f
            slot.decayMul = exp((-decay / SAMPLE_RATE).toDouble()).toFloat()
            slot.gain = gain
            slot.lpCoeff = lp
            slot.lpState = 0f
            slot.phase = 0f
            slot.delaySamples = (delay * SAMPLE_RATE).toInt().coerceAtLeast(0)
            slot.isMusic = isMusic
            slot.active = true
        }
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

    private fun startStreamLoop() {
        streamJob?.cancel()
        streamJob = scope.launch {
            val chunkSamples = 2048
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val pcm = ShortArray(chunkSamples)
            val freqToTableStep = TABLE_SIZE.toFloat() / SAMPLE_RATE.toFloat()
            var lpWind = 0f
            var lpRiver = 0f
            var lpRain = 0f
            var timeSec = 0.0
            var nextMusicNoteAt = 1.6
            var noteStep = 0
            val rng = Random(4207L)

            val dawnScale = floatArrayOf(293.66f, 329.63f, 369.99f, 440.00f, 493.88f, 587.33f, 659.25f)
            val duskScale = floatArrayOf(293.66f, 349.23f, 392.00f, 440.00f, 523.25f, 587.33f)
            val festivalScale = floatArrayOf(392.00f, 493.88f, 587.33f, 659.25f, 783.99f, 880.00f)
            val warScale = floatArrayOf(146.83f, 220.00f, 261.63f, 293.66f, 349.23f)

            runCatching { track.play() }

            try {
                while (isActive) {
                    val mVol = musicVolume.coerceIn(0f, 1f)
                    val aVol = ambienceVolume.coerceIn(0f, 1f)
                    val sVol = sfxVolume.coerceIn(0f, 1f)
                    if (isPausedByLifecycle || !audioEnabled || (mVol + aVol + sVol) < 0.01f) {
                        delay(140L)
                        continue
                    }

                    if (mVol > 0.02f && timeSec >= nextMusicNoteAt) {
                        val scale = when {
                            envIsWar -> warScale
                            envIsFestival -> festivalScale
                            envDusk > 0.45f || envSeason == Season.MIST -> duskScale
                            else -> dawnScale
                        }
                        val noteFreq = scale[(noteStep + rng.nextInt(scale.size)) % scale.size]
                        val isRest = (noteStep % 7 == 6) && !envIsFestival
                        if (!isRest) {
                            spawnVoice(
                                kind = 1,
                                freq = noteFreq,
                                dur = if (envIsFestival) 0.85f else 1.40f,
                                decay = if (envIsWar) 2.2f else 2.8f,
                                gain = 0.095f,
                                isMusic = true
                            )
                            if (noteStep % 4 == 0) {
                                spawnVoice(
                                    kind = 0,
                                    freq = noteFreq * 0.5f,
                                    dur = 1.75f,
                                    decay = 1.9f,
                                    gain = 0.052f,
                                    isMusic = true
                                )
                            }
                        }
                        noteStep++
                        val pace = when {
                            envIsFestival -> 0.45 + rng.nextDouble(0.05, 0.35)
                            envIsWar -> 0.72 + rng.nextDouble(0.10, 0.45)
                            else -> 1.05 + rng.nextDouble(0.35, 1.50)
                        }
                        nextMusicNoteAt = timeSec + pace
                    }

                    val zoomNorm = ((envZoom - 0.55f) / 1.8f).coerceIn(0f, 1f)
                    val windWeight = (1f - zoomNorm * 0.65f) * 0.040f * aVol
                    val riverWeight = (0.25f + zoomNorm * 0.75f) * 0.034f * aVol
                    val rainWeight = (if (envHasRain || envSeason == Season.WATERS) 0.034f else 0.0f) * aVol
                    val hasAmbience = aVol > 0.01f

                    // Compute LFO once per chunk (128ms) — zero per-sample sin()!
                    val windLfo = 0.65f + 0.35f * sin(timeSec * 0.38).toFloat()
                    val riverLfo = 0.75f + 0.25f * sin(timeSec * 1.95).toFloat()
                    val wGain = windWeight * windLfo
                    val rGain = riverWeight * riverLfo

                    for (i in 0 until chunkSamples) {
                        var sample = 0f
                        if (hasAmbience) {
                            val raw = rng.nextFloat() * 2f - 1f
                            lpWind += 0.022f * (raw - lpWind)
                            lpRiver += 0.11f * (raw - lpRiver)
                            lpRain += 0.26f * (raw - lpRain)
                            sample = lpWind * wGain + (lpRiver - lpWind) * rGain + lpRain * rainWeight
                        }

                        for (v in voicePool) {
                            if (!v.active) continue
                            if (v.delaySamples > 0) {
                                v.delaySamples--
                                continue
                            }
                            v.ageSamples++
                            if (v.ageSamples >= v.totalSamples) {
                                v.active = false
                                continue
                            }
                            v.env *= v.decayMul
                            val attack = if (v.ageSamples < 96) v.ageSamples / 96f else 1f
                            val busVol = if (v.isMusic) mVol else sVol
                            val out = when (v.kind) {
                                0 -> {
                                    val p = v.ageSamples.toFloat() / v.totalSamples.toFloat()
                                    val f = v.freq + (v.freqEnd - v.freq) * p
                                    v.phase = (v.phase + f * freqToTableStep)
                                    val idx1 = v.phase.toInt() and TABLE_MASK
                                    val idx2 = (idx1 shl 1) and TABLE_MASK
                                    SINE_TABLE[idx1] + 0.24f * SINE_TABLE[idx2]
                                }
                                1 -> {
                                    val p = v.ageSamples.toFloat() / v.totalSamples.toFloat()
                                    val f = v.freq + (v.freqEnd - v.freq) * p
                                    v.phase = (v.phase + f * freqToTableStep)
                                    val idx1 = v.phase.toInt() and TABLE_MASK
                                    val idx2 = (idx1 shl 1) and TABLE_MASK
                                    val idx3 = (idx1 * 3) and TABLE_MASK
                                    val bright = 1f - p * 0.7f
                                    SINE_TABLE[idx1] + 0.36f * bright * SINE_TABLE[idx2] + 0.14f * bright * SINE_TABLE[idx3]
                                }
                                else -> {
                                    val nRaw = rng.nextFloat() * 2f - 1f
                                    v.lpState += v.lpCoeff * (nRaw - v.lpState)
                                    v.lpState
                                }
                            }
                            sample += out * v.env * attack * v.gain * busVol
                        }

                        val clamped = sample.coerceIn(-0.92f, 0.92f)
                        pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                    }
                    timeSec += chunkSamples.toDouble() / SAMPLE_RATE.toDouble()
                    track.write(pcm, 0, chunkSamples)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }
}
