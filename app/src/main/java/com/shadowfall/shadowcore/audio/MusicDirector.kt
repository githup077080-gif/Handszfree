package com.shadowfall.shadowcore.audio

data class MusicRequest(
    val trackId: String,
    val channel: AudioChannel = AudioChannel.MUSIC,
    val fadeInSeconds: Float = 1f
)

data class MusicMix(val trackId: String?, val volume: Float, val previousTrackId: String?)

class MusicDirector(private val bus: AudioBus) {
    private var currentTrack: String? = null
    private var previousTrack: String? = null
    private var fadeDuration = 0f
    private var fadeElapsed = 0f
    private var fadeFrom = 0f
    private var fadeTo = 0f
    private var baseVolume = 1f

    fun play(request: MusicRequest) {
        if (request.trackId == currentTrack) return
        previousTrack = currentTrack
        currentTrack = request.trackId
        fadeDuration = request.fadeInSeconds.coerceAtLeast(0f)
        fadeElapsed = 0f
        fadeFrom = if (fadeDuration > 0f) 0f else 1f
        fadeTo = 1f
        baseVolume = 1f
        if (fadeDuration == 0f) fadeElapsed = fadeDuration
    }

    fun stop(fadeOutSeconds: Float = 0.5f) {
        previousTrack = currentTrack
        fadeDuration = fadeOutSeconds.coerceAtLeast(0f)
        fadeElapsed = 0f
        fadeFrom = 1f
        fadeTo = 0f
        if (fadeDuration == 0f) {
            currentTrack = null
            fadeElapsed = 0f
        }
    }

    fun setIntensity(intensity: Float) {
        baseVolume = intensity.coerceIn(0f, 1f)
    }

    fun update(deltaSeconds: Float): MusicMix {
        if (fadeDuration > 0f) {
            fadeElapsed = (fadeElapsed + deltaSeconds.coerceAtLeast(0f)).coerceAtMost(fadeDuration)
            val t = (fadeElapsed / fadeDuration).coerceIn(0f, 1f)
            val value = fadeFrom + (fadeTo - fadeFrom) * t
            if (t >= 1f && fadeTo == 0f) currentTrack = null
            return MusicMix(currentTrack, value * baseVolume * bus.volume(AudioChannel.MUSIC), previousTrack)
        }
        return MusicMix(currentTrack, (if (currentTrack == null) 0f else 1f) * baseVolume * bus.volume(AudioChannel.MUSIC), previousTrack)
    }

    fun currentTrackId(): String? = currentTrack
}
