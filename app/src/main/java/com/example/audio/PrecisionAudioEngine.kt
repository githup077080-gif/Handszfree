package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "PrecisionAudioEngine"
private const val SAMPLE_RATE = 44100

enum class SignalWaveform(val labelEn: String, val labelFa: String) {
    SINE("Sine", "سینوسی"),
    SQUARE("Square", "مربعی"),
    TRIANGLE("Triangle", "مثلثی"),
    SAWTOOTH("Sawtooth", "اره‌ای"),
    PINK_NOISE("Pink Noise", "نویز صورتی"),
    WHITE_NOISE("White Noise", "نویز سفید")
}

enum class StereoRoute(val labelEn: String, val labelFa: String) {
    LEFT("Left", "چپ"),
    BOTH("Stereo", "استریو"),
    RIGHT("Right", "راست")
}

data class StudioAudioState(
    val isPlaying: Boolean = false,
    val isSweeping: Boolean = false,
    val isWaterEjecting: Boolean = false,
    val waterEjectSecondsLeft: Int = 0,
    val frequencyHz: Float = 440f,
    val waveform: SignalWaveform = SignalWaveform.SINE,
    val stereoRoute: StereoRoute = StereoRoute.BOTH,
    val balance: Float = 0f, // -1f (L) .. +1f (R)
    val gain: Float = 0.45f, // 0f .. 1f
    val volumeSafetyLock: Boolean = true,
    val phaseInverted: Boolean = false,
    val sweepProgress: Float = 0f,
    val eqBandsDb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0, // 0..1000
    val voiceEnhanceMb: Int = 0,    // 0..1500
    val effectsSupported: Boolean = true,
    val effectsStatusMessage: String = "Hardware DSP ready",
    val activeProfileId: String? = null,
    val oscilloscopeSamples: FloatArray = FloatArray(96)
)

class PrecisionAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    private var sweepJob: Job? = null
    private var waterEjectJob: Job? = null
    private var oneShotJob: Job? = null

    private val _state = MutableStateFlow(StudioAudioState())
    val state: StateFlow<StudioAudioState> = _state.asStateFlow()

    @Volatile
    private var equalizer: Equalizer? = null
    @Volatile
    private var bassBoost: BassBoost? = null
    @Volatile
    private var loudnessEnhancer: LoudnessEnhancer? = null

    fun setFrequency(hz: Float) {
        _state.update { it.copy(frequencyHz = hz.coerceIn(20f, 20000f)) }
    }

    fun setWaveform(waveform: SignalWaveform) {
        _state.update { it.copy(waveform = waveform) }
    }

    fun setStereoRoute(route: StereoRoute) {
        val bal = when (route) {
            StereoRoute.LEFT -> -1f
            StereoRoute.RIGHT -> 1f
            StereoRoute.BOTH -> 0f
        }
        _state.update { it.copy(stereoRoute = route, balance = bal) }
    }

    fun setBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f)
        val route = when {
            clamped <= -0.85f -> StereoRoute.LEFT
            clamped >= 0.85f -> StereoRoute.RIGHT
            else -> StereoRoute.BOTH
        }
        _state.update { it.copy(balance = clamped, stereoRoute = route) }
    }

    fun setGain(gain: Float) {
        val maxAllowed = if (_state.value.volumeSafetyLock) 0.75f else 1.0f
        _state.update { it.copy(gain = gain.coerceIn(0f, maxAllowed)) }
    }

    fun setVolumeSafetyLock(locked: Boolean) {
        _state.update { current ->
            val cappedGain = if (locked) current.gain.coerceAtMost(0.75f) else current.gain
            current.copy(volumeSafetyLock = locked, gain = cappedGain)
        }
    }

    fun setPhaseInverted(inverted: Boolean) {
        _state.update { it.copy(phaseInverted = inverted) }
    }

    fun setEqBand(bandIndex: Int, dbValue: Int) {
        val clamped = dbValue.coerceIn(-6, 6)
        _state.update { current ->
            val updated = current.eqBandsDb.toMutableList()
            if (bandIndex in updated.indices) updated[bandIndex] = clamped
            current.copy(eqBandsDb = updated, activeProfileId = null)
        }
        applyEffectsToSession()
    }

    fun setBassBoost(strength: Int) {
        _state.update { it.copy(bassBoostStrength = strength.coerceIn(0, 1000), activeProfileId = null) }
        applyEffectsToSession()
    }

    fun setVoiceEnhancement(gainMb: Int) {
        _state.update { it.copy(voiceEnhanceMb = gainMb.coerceIn(0, 1500), activeProfileId = null) }
        applyEffectsToSession()
    }

    fun applyGamingProfile(
        profileId: String,
        eqBandsDb: List<Int>,
        bassStrength: Int,
        voiceMb: Int
    ) {
        _state.update {
            it.copy(
                eqBandsDb = eqBandsDb.take(5).let { list ->
                    if (list.size == 5) list else listOf(0, 0, 0, 0, 0)
                },
                bassBoostStrength = bassStrength.coerceIn(0, 1000),
                voiceEnhanceMb = voiceMb.coerceIn(0, 1500),
                activeProfileId = profileId
            )
        }
        applyEffectsToSession()
    }

    fun startSignal() {
        if (_state.value.isPlaying) return
        stopAllTimedModes()
        startStreamLoop()
    }

    fun stopSignal() {
        stopAllTimedModes()
        playbackJob?.cancel()
        playbackJob = null
        releaseEffects()
        _state.update {
            it.copy(
                isPlaying = false,
                isSweeping = false,
                isWaterEjecting = false,
                waterEjectSecondsLeft = 0,
                sweepProgress = 0f,
                oscilloscopeSamples = FloatArray(96)
            )
        }
    }

    fun startSweep(startHz: Float = 20f, endHz: Float = 18000f, durationMs: Long = 12_000L) {
        stopAllTimedModes()
        _state.update {
            it.copy(
                waveform = SignalWaveform.SINE,
                frequencyHz = startHz,
                isSweeping = true,
                sweepProgress = 0f
            )
        }
        if (!_state.value.isPlaying) {
            startStreamLoop()
        }
        sweepJob = scope.launch {
            val steps = 120
            val stepDelay = durationMs / steps
            val logStart = ln(startHz.toDouble())
            val logEnd = ln(endHz.toDouble())
            for (i in 0..steps) {
                if (!isActive) break
                val t = i.toFloat() / steps
                val freq = exp(logStart + (logEnd - logStart) * t).toFloat()
                _state.update { it.copy(frequencyHz = freq, sweepProgress = t) }
                delay(stepDelay)
            }
            _state.update { it.copy(isSweeping = false, sweepProgress = 0f) }
            stopSignal()
        }
    }

    fun startWaterEjectionPulse() {
        stopAllTimedModes()
        _state.update {
            it.copy(
                waveform = SignalWaveform.SINE,
                frequencyHz = 165f,
                stereoRoute = StereoRoute.BOTH,
                balance = 0f,
                phaseInverted = false,
                gain = it.gain.coerceAtMost(0.65f),
                isWaterEjecting = true,
                waterEjectSecondsLeft = 15
            )
        }
        if (!_state.value.isPlaying) {
            startStreamLoop()
        }
        waterEjectJob = scope.launch {
            for (sec in 15 downTo 1) {
                if (!isActive) break
                _state.update { it.copy(waterEjectSecondsLeft = sec) }
                delay(1000L)
            }
            stopSignal()
        }
    }

    /**
     * Plays a calibrated short diagnostic tone for Left / Right / Phase / Latency tests.
     */
    fun playDiagnosticTone(
        freqHz: Float,
        route: StereoRoute,
        phaseInverted: Boolean = false,
        durationMs: Long = 650L
    ) {
        oneShotJob?.cancel()
        oneShotJob = scope.launch(Dispatchers.IO) {
            val numSamples = ((SAMPLE_RATE * durationMs) / 1000L).toInt().coerceAtLeast(1)
            val buffer = ShortArray(numSamples * 2)
            val fadeSamples = (SAMPLE_RATE * 0.015).toInt().coerceAtMost(numSamples / 3)
            val leftGain = if (route == StereoRoute.RIGHT) 0f else 0.65f
            val rightGain = if (route == StereoRoute.LEFT) 0f else 0.65f
            val rightSign = if (phaseInverted) -1f else 1f

            for (i in 0 until numSamples) {
                val env = when {
                    i < fadeSamples -> i.toFloat() / fadeSamples
                    i > numSamples - fadeSamples -> (numSamples - i).toFloat() / fadeSamples
                    else -> 1f
                }
                val sample = sin(2.0 * PI * freqHz * i / SAMPLE_RATE).toFloat() * env
                buffer[i * 2] = (sample * leftGain * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                buffer[i * 2 + 1] = (sample * rightGain * rightSign * 32767f).toInt().coerceIn(-32767, 32767).toShort()
            }

            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, buffer.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buffer, 0, buffer.size)
                track.play()
                delay(durationMs + 40L)
            } catch (e: Exception) {
                Log.w(TAG, "Diagnostic tone error: ${e.message}")
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun stopAllTimedModes() {
        sweepJob?.cancel()
        sweepJob = null
        waterEjectJob?.cancel()
        waterEjectJob = null
    }

    private fun startStreamLoop() {
        playbackJob?.cancel()
        _state.update { it.copy(isPlaying = true) }

        playbackJob = scope.launch(Dispatchers.IO) {
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val framesPerChunk = 1024
            val pcmBuffer = ShortArray(framesPerChunk * 2)
            val previewScope = FloatArray(96)
            var track: AudioTrack? = null

            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBufBytes, framesPerChunk * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                attachEffects(track.audioSessionId)
                track.play()

                var phase = 0.0
                // Paul Kellet pink noise state
                var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
                var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0

                while (isActive && _state.value.isPlaying) {
                    val s = _state.value
                    val freq = s.frequencyHz.toDouble()
                    val phaseInc = (2.0 * PI * freq) / SAMPLE_RATE
                    val masterGain = s.gain.toDouble()
                    val bal = s.balance.toDouble()
                    val leftAmp = ((1.0 - bal).coerceIn(0.0, 1.0)) * masterGain
                    val rightAmp = ((1.0 + bal).coerceIn(0.0, 1.0)) * masterGain * (if (s.phaseInverted) -1.0 else 1.0)

                    for (i in 0 until framesPerChunk) {
                        val rawSample = when (s.waveform) {
                            SignalWaveform.SINE -> sin(phase)
                            SignalWaveform.SQUARE -> if (sin(phase) >= 0.0) 0.7 else -0.7
                            SignalWaveform.TRIANGLE -> (2.0 / PI) * kotlin.math.asin(sin(phase))
                            SignalWaveform.SAWTOOTH -> ((phase / PI) - 1.0) * 0.75
                            SignalWaveform.WHITE_NOISE -> (Random.nextDouble() * 2.0 - 1.0) * 0.45
                            SignalWaveform.PINK_NOISE -> {
                                val white = Random.nextDouble() * 2.0 - 1.0
                                b0 = 0.99886 * b0 + white * 0.0555179
                                b1 = 0.99332 * b1 + white * 0.0750759
                                b2 = 0.96900 * b2 + white * 0.1538520
                                b3 = 0.86650 * b3 + white * 0.3104856
                                b4 = 0.55000 * b4 + white * 0.5329522
                                b5 = -0.7616 * b5 - white * 0.0168980
                                val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11
                                b6 = white * 0.115926
                                pink.coerceIn(-1.0, 1.0)
                            }
                        }

                        phase += phaseInc
                        if (phase >= 2.0 * PI) phase -= 2.0 * PI

                        val lVal = (rawSample * leftAmp * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        val rVal = (rawSample * rightAmp * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        pcmBuffer[i * 2] = lVal
                        pcmBuffer[i * 2 + 1] = rVal

                        if (i < previewScope.size) {
                            previewScope[i] = (rawSample * masterGain).toFloat().coerceIn(-1f, 1f)
                        }
                    }

                    _state.update { it.copy(oscilloscopeSamples = previewScope.copyOf()) }
                    track.write(pcmBuffer, 0, pcmBuffer.size)
                }
            } catch (e: Exception) {
                Log.e(TAG, "AudioTrack stream error", e)
            } finally {
                releaseEffects()
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun attachEffects(sessionId: Int) {
        if (sessionId == AudioManager.ERROR) return
        try {
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
            bassBoost = BassBoost(0, sessionId).apply { enabled = true }
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply { enabled = true }
            _state.update { it.copy(effectsSupported = true, effectsStatusMessage = "Hardware DSP active") }
            applyEffectsToSession()
        } catch (e: Exception) {
            Log.w(TAG, "Hardware AudioEffects unsupported on this audio session: ${e.message}")
            _state.update {
                it.copy(
                    effectsSupported = false,
                    effectsStatusMessage = "OS AudioEffects unavailable on this output HAL"
                )
            }
        }
    }

    private fun applyEffectsToSession() {
        val current = _state.value
        try {
            equalizer?.let { eq ->
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (band in 0 until minOf(numBands, current.eqBandsDb.size)) {
                    val mb = (current.eqBandsDb[band] * 100).coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(band.toShort(), mb)
                }
            }
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.setStrength(current.bassBoostStrength.toShort())
                }
            }
            loudnessEnhancer?.setTargetGain(current.voiceEnhanceMb)
        } catch (e: Exception) {
            Log.w(TAG, "Failed updating DSP params: ${e.message}")
        }
    }

    private fun releaseEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        try { loudnessEnhancer?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }

    fun release() {
        stopSignal()
        oneShotJob?.cancel()
    }
}
