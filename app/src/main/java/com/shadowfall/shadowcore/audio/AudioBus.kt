package com.shadowfall.shadowcore.audio

enum class AudioChannel { MUSIC, AMBIENCE, SFX, UI }
data class AudioSettings(var masterVolume: Float = 1f, var musicVolume: Float = 0.75f, var ambienceVolume: Float = 0.7f, var sfxVolume: Float = 1f, var muted: Boolean = false) {
    fun effective(channel: AudioChannel): Float {
        if (muted) return 0f
        val volume = when (channel) {
            AudioChannel.MUSIC -> musicVolume
            AudioChannel.AMBIENCE -> ambienceVolume
            AudioChannel.SFX, AudioChannel.UI -> sfxVolume
        }
        return (masterVolume * volume).coerceIn(0f, 1f)
    }
}
