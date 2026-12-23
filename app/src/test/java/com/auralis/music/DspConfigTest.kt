package com.auralis.music

import com.auralis.music.audio.BuiltInPresets
import com.auralis.music.audio.DspConfig
import com.auralis.music.audio.EqBands
import com.auralis.music.audio.SpatialMode
import com.auralis.music.data.UserPrefsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DspConfigTest {

    @Test
    fun clampingBoundsInvalidValuesSafely() {
        val dirty = DspConfig(
            bandsDb = listOf(-40f, 50f, 0f, 3f),
            preampDb = 99f,
            bassPunch = 5f,
            stereoWidth = 9f,
            surroundDepth = -2f,
            vocalClarity = 3f
        ).sanitized()

        assertEquals(EqBands.BAND_COUNT, dirty.bandsDb.size)
        assertEquals(-15f, dirty.bandsDb[0], 0.001f)
        assertEquals(15f, dirty.bandsDb[1], 0.001f)
        assertEquals(12f, dirty.preampDb, 0.001f)
        assertEquals(1f, dirty.bassPunch, 0.001f)
        assertEquals(2f, dirty.stereoWidth, 0.001f)
        assertEquals(0f, dirty.surroundDepth, 0.001f)
        assertEquals(1f, dirty.vocalClarity, 0.001f)
    }

    @Test
    fun autoHeadroomCompensatesPositiveBoosts() {
        val boosted = DspConfig(
            bandsDb = List(EqBands.BAND_COUNT) { 10f },
            preampDb = 0f,
            bassPunch = 0.8f,
            vocalClarity = 0.5f,
            autoHeadroom = true
        )
        assertTrue("Expected negative auto headroom gain, got ${boosted.effectivePreampDb()}", boosted.effectivePreampDb() < -5f)

        val disabled = boosted.copy(autoHeadroom = false)
        assertEquals(0f, disabled.effectivePreampDb(), 0.001f)
    }

    @Test
    fun allBuiltInPresetsHaveTenBandsAndValidRanges() {
        for (preset in BuiltInPresets.ALL) {
            assertEquals("Preset ${preset.name} must have 10 bands", EqBands.BAND_COUNT, preset.bandsDb.size)
            for (g in preset.bandsDb) {
                assertTrue("Band out of range in ${preset.name}: $g", g in -15f..15f)
            }
        }
    }

    @Test
    fun dspConfigJsonRoundTripPreservesAllFields() {
        val original = DspConfig(
            enabled = true,
            activePresetId = "cinema_3d",
            bandsDb = BuiltInPresets.CINEMA_3D.bandsDb,
            preampDb = -1.5f,
            spatialMode = SpatialMode.CINEMA,
            bassPunch = 0.62f,
            stereoWidth = 1.58f,
            surroundDepth = 0.72f,
            vocalClarity = 0.34f,
            volumeLeveler = false,
            limiterEnabled = true,
            autoHeadroom = true,
            bassMonoCoherence = false
        )
        val encoded = UserPrefsRepository.encodeDspConfig(original)
        val decoded = UserPrefsRepository.decodeDspConfig(encoded)

        assertEquals(original.enabled, decoded.enabled)
        assertEquals(original.activePresetId, decoded.activePresetId)
        assertEquals(original.spatialMode, decoded.spatialMode)
        assertEquals(original.preampDb, decoded.preampDb, 0.01f)
        assertEquals(original.bassPunch, decoded.bassPunch, 0.01f)
        assertEquals(original.stereoWidth, decoded.stereoWidth, 0.01f)
        assertEquals(original.surroundDepth, decoded.surroundDepth, 0.01f)
        assertEquals(original.vocalClarity, decoded.vocalClarity, 0.01f)
        assertEquals(original.volumeLeveler, decoded.volumeLeveler)
        assertEquals(original.limiterEnabled, decoded.limiterEnabled)
        assertEquals(original.autoHeadroom, decoded.autoHeadroom)
        assertEquals(original.bassMonoCoherence, decoded.bassMonoCoherence)
    }
}
