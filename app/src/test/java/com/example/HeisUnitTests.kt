package com.example

import com.example.audio.PrecisionAudioEngine
import com.example.audio.SignalWaveform
import com.example.audio.StereoRoute
import com.example.data.local.BatterySampleEntity
import com.example.heis.HeisAiEngine
import com.example.heis.ProductKnowledgeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class HeisUnitTests {

    @Test
    fun `catalog matches known earbuds by model token and bluetooth name`() {
        val sony = ProductKnowledgeEngine.findBestMatch(query = "WF-1000XM5")
        assertNotNull(sony)
        assertEquals("Sony", sony?.manufacturer)
        assertTrue(sony?.officialIpRating?.contains("IPX4") == true)

        val appleByModelNumber = ProductKnowledgeEngine.findBestMatch(
            query = "",
            bluetoothDeviceName = "Ali's A2931"
        )
        assertNotNull(appleByModelNumber)
        assertEquals("Apple", appleByModelNumber?.manufacturer)
        assertEquals("AirPods Pro (2nd Gen, USB-C)", appleByModelNumber?.model)
    }

    @Test
    fun `catalog returns null for unknown generic earbuds instead of inventing specs`() {
        val unknown = ProductKnowledgeEngine.findBestMatch(query = "Generic TWS-99 Ultra")
        assertNull(unknown)
    }

    @Test
    fun `battery intelligence refuses estimation with single or flat samples`() {
        val empty = HeisAiEngine.evaluateBatteryHistory(emptyList())
        assertNull(empty.estimatedRemainingHours)
        assertEquals(0, empty.sampleCount)

        val one = HeisAiEngine.evaluateBatteryHistory(
            listOf(BatterySampleEntity("1", "Buds", "00:11", 80, 1_000_000L))
        )
        assertNull(one.estimatedRemainingHours)
        assertEquals(80, one.latestPercent)

        val chargingOrFlat = HeisAiEngine.evaluateBatteryHistory(
            listOf(
                BatterySampleEntity("1", "Buds", "00:11", 60, 0L),
                BatterySampleEntity("2", "Buds", "00:11", 75, 3_600_000L)
            )
        )
        assertNull(chargingOrFlat.estimatedRemainingHours)
    }

    @Test
    fun `battery intelligence computes real drain rate and runtime from valid history`() {
        val t0 = 1_700_000_000_000L
        val twoHoursLater = t0 + 2 * 3_600_000L
        val assessment = HeisAiEngine.evaluateBatteryHistory(
            listOf(
                BatterySampleEntity("1", "Buds3 Pro", "AA:BB", 90, t0),
                BatterySampleEntity("2", "Buds3 Pro", "AA:BB", 70, twoHoursLater)
            )
        )
        assertNotNull(assessment.drainRatePercentPerHour)
        assertEquals(10.0, assessment.drainRatePercentPerHour!!, 0.05)
        assertEquals(7.0, assessment.estimatedRemainingHours!!, 0.05)
    }

    @Test
    fun `frequency analyzer computes accurate dbfs for silence and sine frames`() {
        val silence = ShortArray(1024) { 0 }
        val (rmsSilent, peakSilent) = HeisAiEngine.analyzePcmFrame(silence, silence.size)
        assertEquals(-90f, rmsSilent, 0.01f)
        assertEquals(-90f, peakSilent, 0.01f)

        val fullSine = ShortArray(4096) { i ->
            (32767.0 * sin(2.0 * Math.PI * i / 64.0)).toInt().toShort()
        }
        val (rmsFull, peakFull) = HeisAiEngine.analyzePcmFrame(fullSine, fullSine.size)
        // Full-scale sine wave RMS is ~ -3.01 dBFS, peak ~ 0 dBFS
        assertTrue(rmsFull in -3.5f..-2.5f)
        assertTrue(peakFull in -0.5f..0.0f)
    }

    @Test
    fun `gaming profiles include all 4 required titles with safe EQ offsets`() {
        val names = HeisAiEngine.gamingProfiles.map { it.gameName }
        assertTrue(names.contains("PUBG Mobile"))
        assertTrue(names.contains("Call of Duty Mobile"))
        assertTrue(names.contains("Minecraft"))
        assertTrue(names.contains("General Gaming"))
        HeisAiEngine.gamingProfiles.forEach { profile ->
            assertEquals(5, profile.eqBandOffsetsDb.size)
            assertTrue(profile.eqBandOffsetsDb.all { it in -6..6 })
            assertTrue(profile.descriptionFa.isNotBlank())
        }
    }

    @Test
    fun `precision audio engine enforces frequency limits and volume safety cap`() {
        val engine = PrecisionAudioEngine()
        engine.setFrequency(5f)
        assertEquals(20f, engine.state.value.frequencyHz, 0.01f)

        engine.setFrequency(45000f)
        assertEquals(20000f, engine.state.value.frequencyHz, 0.01f)

        engine.setVolumeSafetyLock(true)
        engine.setGain(0.95f)
        assertEquals(0.75f, engine.state.value.gain, 0.01f)

        engine.setVolumeSafetyLock(false)
        engine.setGain(0.95f)
        assertEquals(0.95f, engine.state.value.gain, 0.01f)

        engine.setWaveform(SignalWaveform.PINK_NOISE)
        engine.setStereoRoute(StereoRoute.LEFT)
        assertEquals(-1f, engine.state.value.balance, 0.01f)
        engine.release()
    }
}
