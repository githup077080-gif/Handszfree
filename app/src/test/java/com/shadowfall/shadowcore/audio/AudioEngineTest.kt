package com.shadowfall.shadowcore.audio

import org.junit.Assert.*
import org.junit.Test

class AudioEngineTest {
    @Test fun channelVolumesAreClampedAndScaledByMaster() {
        val bus = AudioBus(AudioSettings(masterVolume = 0.5f, musicVolume = 2f))
        assertEquals(0.5f, bus.volume(AudioChannel.MUSIC), 0.001f)
        bus.setVolume(AudioChannel.MUSIC, -1f)
        assertEquals(0f, bus.volume(AudioChannel.MUSIC), 0.001f)
    }

    @Test fun muteAndPauseSilenceChannel() {
        val bus = AudioBus()
        bus.pause(AudioChannel.SFX)
        assertEquals(0f, bus.volume(AudioChannel.SFX), 0.001f)
        bus.resume(AudioChannel.SFX)
        assertEquals(1f, bus.volume(AudioChannel.SFX), 0.001f)
        bus.settings.muted = true
        assertEquals(0f, bus.volume(AudioChannel.MUSIC), 0.001f)
    }

    @Test fun duckingOnlyAffectsMusicAndAmbience() {
        val bus = AudioBus()
        bus.setDucking(0.25f)
        assertEquals(0.1875f, bus.volume(AudioChannel.MUSIC), 0.001f)
        assertEquals(1f, bus.volume(AudioChannel.SFX), 0.001f)
        bus.resetDucking()
        assertEquals(0.75f, bus.volume(AudioChannel.MUSIC), 0.001f)
    }

    @Test fun musicDirectorFadesInAndStops() {
        val director = MusicDirector(AudioBus(AudioSettings(musicVolume = 1f)))
        director.play(MusicRequest("world_01", fadeInSeconds = 2f))
        assertEquals(0f, director.update(0f).volume, 0.001f)
        assertEquals(0.5f, director.update(1f).volume, 0.001f)
        assertEquals(1f, director.update(1f).volume, 0.001f)
        director.stop(1f)
        assertEquals(0.5f, director.update(0.5f).volume, 0.001f)
        assertNull(director.update(0.5f).trackId)
    }

    @Test fun repeatedTrackRequestDoesNotRestartTransition() {
        val director = MusicDirector(AudioBus(AudioSettings(musicVolume = 1f)))
        director.play(MusicRequest("boss", fadeInSeconds = 2f))
        director.update(1f)
        director.play(MusicRequest("boss", fadeInSeconds = 2f))
        assertEquals(0.5f, director.update(0f).volume, 0.001f)
    }
}
