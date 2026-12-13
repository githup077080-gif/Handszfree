package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.heis.HeisAiEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "MicrophoneLabEngine"
private const val MIC_SAMPLE_RATE = 44100

data class MicLabState(
    val isCapturing: Boolean = false,
    val isPlayingLoopback: Boolean = false,
    val rmsDbfs: Float = -90f,
    val peakDbfs: Float = -90f,
    val hasRecordedSample: Boolean = false,
    val errorMessage: String? = null
)

class MicrophoneLabEngine(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var capturedSamples: ShortArray = ShortArray(0)

    private val _state = MutableStateFlow(MicLabState())
    val state: StateFlow<MicLabState> = _state.asStateFlow()

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun startMicCapture(maxSeconds: Int = 4) {
        if (!hasRecordPermission()) {
            _state.update { it.copy(errorMessage = "Microphone permission not granted.") }
            return
        }
        stopMicCapture()
        _state.update { it.copy(isCapturing = true, errorMessage = null, hasRecordedSample = false) }

        captureJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                MIC_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    MIC_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    _state.update {
                        it.copy(
                            isCapturing = false,
                            errorMessage = "Microphone hardware unavailable on this device."
                        )
                    }
                    return@launch
                }

                val targetTotal = MIC_SAMPLE_RATE * maxSeconds
                val fullCapture = ShortArray(targetTotal)
                var offset = 0
                val chunk = ShortArray(2048)
                recorder.startRecording()

                while (isActive && offset < targetTotal) {
                    val read = recorder.read(chunk, 0, minOf(chunk.size, targetTotal - offset))
                    if (read > 0) {
                        System.arraycopy(chunk, 0, fullCapture, offset, read)
                        offset += read
                        val (rms, peak) = HeisAiEngine.analyzePcmFrame(chunk, read)
                        _state.update { it.copy(rmsDbfs = rms, peakDbfs = peak) }
                    } else if (read < 0) {
                        break
                    }
                }
                capturedSamples = fullCapture.copyOf(offset)
                _state.update {
                    it.copy(
                        isCapturing = false,
                        hasRecordedSample = offset > 0
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Mic capture failed", e)
                _state.update {
                    it.copy(
                        isCapturing = false,
                        errorMessage = e.localizedMessage ?: "Microphone capture failed."
                    )
                }
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopMicCapture() {
        captureJob?.cancel()
        captureJob = null
        _state.update { it.copy(isCapturing = false) }
    }

    fun playLoopback() {
        val samples = capturedSamples
        if (samples.isEmpty()) return
        playbackJob?.cancel()
        _state.update { it.copy(isPlayingLoopback = true) }

        playbackJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    MIC_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(MIC_SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / MIC_SAMPLE_RATE
                kotlinx.coroutines.delay(durationMs + 80L)
            } catch (e: Exception) {
                Log.w(TAG, "Loopback playback failed: ${e.message}")
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
                _state.update { it.copy(isPlayingLoopback = false) }
            }
        }
    }

    fun release() {
        stopMicCapture()
        playbackJob?.cancel()
    }
}
