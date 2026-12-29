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
 * Real-time streaming procedural SoundScape, Adaptive Music & Haptics engine.
 *
 * Uses a single low-latency AudioTrack(MODE_STREAM) at 22,050 Hz with preallocated buffers:
 * 1. Continuous Zoom- & Climate-Reactive Ambience (orbital wind, river babble, soft rain).
 * 2. Generative Acoustic Music (warm plucked harp/lute + soft wooden flute with natural rests),
 *    harmonically adapting to Dawn, Lantern Dusk, Festival, and Border Conflict.
 * 3. Zero-allocation pooled SFX synthesizer (click, coin, build, era, invention, clash, meteor, etc.).
 * 4. Crisp tactile VibrationEffect haptics synchronized with interactions.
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

    // Environment telemetry updated smoothly from GameViewModel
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
        var kind = 0 // 0=sine/bell, 1=plucked, 2=noise
        var freq = 440f
        var freqEnd = 440f
        var ageSec = 0f
        var durationSec = 0.25f
        var decay = 10f
        var gain = 0.15f
        var lpCoeff = 0.15f
        var lpState = 0f
        var phase = 0.0
        var delaySec = 0f
        var isMusic = false
    }

    private val voicePool = Array(18) { Voice() }
    private val poolLock = Any()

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
                spawnVoice(kind = 2, freq = 0f, dur = 0.50f, decay = 4.0f, gain = 0.26f, lp = 0.055f)
                spawnVoice(kind = 1, freq = 110f, freqEnd = 52f, dur = 0.42f, decay = 5.5f, gain = 0.20f)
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
            val slot = voicePool.firstOrNull { !it.active } ?: voicePool.maxBy { it.ageSec }
            slot.kind = kind
            slot.freq = freq
            slot.freqEnd = freqEnd
            slot.ageSec = 0f
            slot.durationSec = dur
            slot.decay = decay
            slot.gain = gain
            slot.lpCoeff = lp
            slot.lpState = 0f
            slot.phase = 0.0
            slot.delaySec = delay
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
            val sr = 22050
            val chunkSamples = 1024
            val minBuf = AudioTrack.getMinBufferSize(
                sr,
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
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val pcm = ShortArray(chunkSamples)
            val dt = 1.0f / sr
            var lpWind = 0f
            var lpRiver = 0f
            var lpRain = 0f
            var timeSec = 0.0
            var nextMusicNoteAt = 1.4
            var noteStep = 0
            val rng = Random(4207L)

            val dawnScale = floatArrayOf(293.66f, 329.63f, 369.99f, 440.00f, 493.88f, 587.33f, 659.25f)
            val duskScale = floatArrayOf(293.66f, 349.23f, 392.00f, 440.00f, 523.25f, 587.33f)
            val festivalScale = floatArrayOf(392.00f, 493.88f, 587.33f, 659.25f, 783.99f, 880.00f)
            val warScale = floatArrayOf(146.83f, 220.00f, 261.63f, 293.66f, 349.23f)

            runCatching { track.play() }

            try {
                while (isActive) {
                    if (isPausedByLifecycle || !audioEnabled) {
                        delay(80L)
                        continue
                    }

                    val mVol = musicVolume.coerceIn(0f, 1f)
                    val aVol = ambienceVolume.coerceIn(0f, 1f)
                    val sVol = sfxVolume.coerceIn(0f, 1f)

                    // Schedule calm generative acoustic music notes with natural breathing rests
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
                            // Soft plucked harp/lute voice
                            spawnVoice(
                                kind = 1,
                                freq = noteFreq,
                                dur = if (envIsFestival) 0.85f else 1.45f,
                                decay = if (envIsWar) 2.2f else 2.8f,
                                gain = 0.095f,
                                isMusic = true
                            )
                            // Occasional warm fifth harmony or wooden flute shimmer
                            if (noteStep % 4 == 0) {
                                spawnVoice(
                                    kind = 0,
                                    freq = noteFreq * 0.5f,
                                    dur = 1.9f,
                                    decay = 1.8f,
                                    gain = 0.055f,
                                    isMusic = true
                                )
                            }
                        }
                        noteStep++
                        val pace = when {
                            envIsFestival -> 0.42 + rng.nextDouble(0.05, 0.35)
                            envIsWar -> 0.70 + rng.nextDouble(0.10, 0.45)
                            else -> 0.95 + rng.nextDouble(0.35, 1.45)
                        }
                        nextMusicNoteAt = timeSec + pace
                    }

                    // Zoom-reactive continuous ambience weights
                    val zoomNorm = ((envZoom - 0.55f) / 1.8f).coerceIn(0f, 1f)
                    val windWeight = (1f - zoomNorm * 0.65f) * 0.042f * aVol
                    val riverWeight = (0.25f + zoomNorm * 0.75f) * 0.036f * aVol
                    val rainWeight = (if (envHasRain || envSeason == Season.WATERS) 0.038f else 0.0f) * aVol

                    for (i in 0 until chunkSamples) {
                        val raw = rng.nextFloat() * 2f - 1f
                        lpWind += 0.018f * (raw - lpWind)
                        lpRiver += 0.095f * (raw - lpRiver)
                        lpRain += 0.24f * (raw - lpRain)

                        val windLfo = 0.65f + 0.35f * sin(timeSec * 0.38).toFloat()
                        val riverLfo = 0.75f + 0.25f * sin(timeSec * 1.95).toFloat()
                        var sample = lpWind * windWeight * windLfo +
                            (lpRiver - lpWind) * riverWeight * riverLfo +
                            lpRain * rainWeight

                        // Mix active SFX & Music voices
                        for (v in voicePool) {
                            if (!v.active) continue
                            if (v.delaySec > 0f) {
                                v.delaySec -= dt
                                continue
                            }
                            v.ageSec += dt
                            if (v.ageSec >= v.durationSec) {
                                v.active = false
                                continue
                            }
                            val p = (v.ageSec / v.durationSec).coerceIn(0f, 1f)
                            val env = exp((-v.ageSec * v.decay).toDouble()).toFloat() *
                                (if (v.ageSec < 0.008f) v.ageSec / 0.008f else 1f)
                            val busVol = if (v.isMusic) mVol else sVol
                            val out = when (v.kind) {
                                0 -> {
                                    val f = v.freq + (v.freqEnd - v.freq) * p
                                    v.phase += 2.0 * PI * f * dt
                                    (sin(v.phase) + 0.24 * sin(v.phase * 2.0)).toFloat()
                                }
                                1 -> {
                                    val f = v.freq + (v.freqEnd - v.freq) * p
                                    v.phase += 2.0 * PI * f * dt
                                    // Warm plucked string timbre (fundamental + decaying 2nd & 3rd harmonics)
                                    val bright = (1f - p * 0.7f)
                                    (sin(v.phase) + 0.38 * bright * sin(v.phase * 2.0) + 0.16 * bright * sin(v.phase * 3.0)).toFloat()
                                }
                                else -> {
                                    val nRaw = rng.nextFloat() * 2f - 1f
                                    v.lpState += v.lpCoeff * (nRaw - v.lpState)
                                    v.lpState
                                }
                            }
                            sample += out * env * v.gain * busVol
                        }

                        // Soft clipper to prevent digital distortion
                        val clamped = sample.coerceIn(-0.92f, 0.92f)
                        pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                        timeSec += dt
                    }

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
