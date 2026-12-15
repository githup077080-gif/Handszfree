package com.shadowfall.shadowcore.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.annotation.RawRes

/**
 * Android playback adapter. Supply actual raw resource IDs from the game asset pack.
 * Empty maps are valid: missing cues/tracks are safely ignored.
 */
class AndroidAudioEngine(
    context: Context,
    private val bus: AudioBus = AudioBus(),
    @RawRes soundResources: Map<AudioCue, Int> = emptyMap(),
    @RawRes musicResources: Map<String, Int> = emptyMap()
) {
    private val appContext = context.applicationContext
    private val soundPool: SoundPool
    private val soundIds = mutableMapOf<AudioCue, Int>()
    private val loadedSounds = mutableSetOf<Int>()
    private var musicPlayer: MediaPlayer? = null
    private var activeMusicId: String? = null
    private val musicResources = musicResources.toMap()
    private val director = MusicDirector(bus)

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(attributes)
            .build()
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedSounds.add(sampleId)
        }
        soundResources.forEach { (cue, resourceId) ->
            if (resourceId != 0) soundIds[cue] = soundPool.load(appContext, resourceId, 1)
        }
    }

    fun play(event: AudioEvent): Int {
        if (bus.isPaused(event.channel)) return 0
        val sampleId = soundIds[event.cue] ?: return 0
        if (sampleId !in loadedSounds) return 0
        val volume = bus.volume(event.channel)
        if (volume <= 0f) return 0
        return soundPool.play(sampleId, volume, volume, 1, 0, 1f)
    }

    fun playMusic(trackId: String, fadeInSeconds: Float = 1f) {
        val resourceId = musicResources[trackId] ?: return
        if (activeMusicId == trackId && musicPlayer?.isPlaying == true) return
        releaseMusic()
        val player = MediaPlayer.create(appContext, resourceId) ?: return
        musicPlayer = player
        activeMusicId = trackId
        player.isLooping = true
        player.setVolume(0f, 0f)
        player.start()
        director.play(MusicRequest(trackId, fadeInSeconds = fadeInSeconds))
    }

    fun stopMusic(fadeOutSeconds: Float = 0.5f) {
        director.stop(fadeOutSeconds)
        if (fadeOutSeconds <= 0f) releaseMusic()
    }

    /** Call from the game update loop to advance fades and apply bus volume. */
    fun update(deltaSeconds: Float) {
        val mix = director.update(deltaSeconds)
        val player = musicPlayer ?: return
        val volume = mix.volume.coerceIn(0f, 1f)
        player.setVolume(volume, volume)
        if (mix.trackId == null) releaseMusic()
    }

    fun pause(channel: AudioChannel) {
        bus.pause(channel)
        if (channel == AudioChannel.MUSIC) musicPlayer?.pause()
    }

    fun resume(channel: AudioChannel) {
        bus.resume(channel)
        if (channel == AudioChannel.MUSIC) {
            val player = musicPlayer
            if (player != null && !player.isPlaying) player.start()
        }
    }

    fun release() {
        releaseMusic()
        soundPool.release()
        soundIds.clear()
        loadedSounds.clear()
    }

    private fun releaseMusic() {
        musicPlayer?.run {
            try { if (isPlaying) stop() } catch (_: IllegalStateException) { }
            release()
        }
        musicPlayer = null
        activeMusicId = null
    }
}
