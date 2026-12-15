package com.shadowfall.shadowcore.audio

enum class AudioChannel { MUSIC, AMBIENCE, SFX, UI }

data class AudioSettings(
    var masterVolume: Float = 1f,
    var musicVolume: Float = 0.75f,
    var ambienceVolume: Float = 0.7f,
    var sfxVolume: Float = 1f,
    var muted: Boolean = false
) {
    fun normalize() {
        masterVolume = masterVolume.coerceIn(0f, 1f)
        musicVolume = musicVolume.coerceIn(0f, 1f)
        ambienceVolume = ambienceVolume.coerceIn(0f, 1f)
        sfxVolume = sfxVolume.coerceIn(0f, 1f)
    }

    fun effective(channel: AudioChannel): Float {
        if (muted) return 0f
        val volume = when (channel) {
            AudioChannel.MUSIC -> musicVolume
            AudioChannel.AMBIENCE -> ambienceVolume
            AudioChannel.SFX, AudioChannel.UI -> sfxVolume
        }
        return (masterVolume.coerceIn(0f, 1f) * volume.coerceIn(0f, 1f)).coerceIn(0f, 1f)
    }
}

enum class AudioCue {
    JUMP, LAND, ATTACK, HIT, DEATH, CHECKPOINT, COLLECT, TRAP,
    ENEMY_ALERT, BOSS_TELEGRAPH, BOSS_DEATH, UI_CONFIRM, UI_BACK
}

data class AudioEvent(val cue: AudioCue, val channel: AudioChannel = AudioChannel.SFX)

class AudioBus(val settings: AudioSettings = AudioSettings()) {
    private val paused = mutableSetOf<AudioChannel>()
    private var duckFactor = 1f

    fun setVolume(channel: AudioChannel, volume: Float) {
        val value = volume.coerceIn(0f, 1f)
        when (channel) {
            AudioChannel.MUSIC -> settings.musicVolume = value
            AudioChannel.AMBIENCE -> settings.ambienceVolume = value
            AudioChannel.SFX, AudioChannel.UI -> settings.sfxVolume = value
        }
    }

    fun volume(channel: AudioChannel): Float {
        if (channel in paused) return 0f
        val base = settings.effective(channel)
        return if (channel == AudioChannel.MUSIC || channel == AudioChannel.AMBIENCE) base * duckFactor else base
    }

    fun pause(channel: AudioChannel) { paused.add(channel) }
    fun resume(channel: AudioChannel) { paused.remove(channel) }
    fun isPaused(channel: AudioChannel): Boolean = channel in paused

    fun setDucking(factor: Float) {
        duckFactor = factor.coerceIn(0f, 1f)
    }

    fun resetDucking() { duckFactor = 1f }
}
