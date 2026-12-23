package com.auralis.music

import com.auralis.music.audio.BiquadFilter
import com.auralis.music.audio.EqBands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BiquadFilterTest {

    @Test
    fun peakingFilterZeroGainIsUnityAcrossSpectrum() {
        val filter = BiquadFilter()
        filter.configure(BiquadFilter.Type.PEAKING, 48000f, 1000f, 1.41f, 0f)
        for (freq in listOf(40.0, 250.0, 1000.0, 4000.0, 16000.0)) {
            assertEquals("Expected ~0 dB at $freq Hz", 0.0, filter.magnitudeDbAt(freq, 48000.0), 0.01)
        }
    }

    @Test
    fun peakingFilterBoostsTargetFrequencyAccurately() {
        val filter = BiquadFilter()
        filter.configure(BiquadFilter.Type.PEAKING, 48000f, 1000f, 1.41f, 6.0f)
        assertEquals(6.0, filter.magnitudeDbAt(1000.0, 48000.0), 0.15)
        assertTrue(abs(filter.magnitudeDbAt(100.0, 48000.0)) < 0.5)
        assertTrue(abs(filter.magnitudeDbAt(12000.0, 48000.0)) < 0.5)
    }

    @Test
    fun lowShelfBoostsBassAndLeavesHighsFlat() {
        val filter = BiquadFilter()
        filter.configure(BiquadFilter.Type.LOW_SHELF, 48000f, 62f, 0.707f, 8.0f)
        assertTrue("Expected significant boost at 20 Hz", filter.magnitudeDbAt(20.0, 48000.0) > 6.5)
        assertTrue("Expected near-flat response at 8 kHz", abs(filter.magnitudeDbAt(8000.0, 48000.0)) < 0.25)
    }

    @Test
    fun highShelfBoostsAirAndLeavesBassFlat() {
        val filter = BiquadFilter()
        filter.configure(BiquadFilter.Type.HIGH_SHELF, 48000f, 12000f, 0.707f, 6.0f)
        assertTrue("Expected significant boost at 18 kHz", filter.magnitudeDbAt(18000.0, 48000.0) > 4.0)
        assertTrue("Expected flat response at 100 Hz", abs(filter.magnitudeDbAt(100.0, 48000.0)) < 0.25)
    }

    @Test
    fun combinedCurveHasNoNaNsAndRespectsFlatPreset() {
        val flat = FloatArray(EqBands.BAND_COUNT) { 0f }
        val curve = BiquadFilter.computeCombinedCurveDb(flat, bassPunch = 0f, vocalClarity = 0f)
        assertEquals(72, curve.size)
        for (v in curve) {
            assertTrue(v.isFinite())
            assertEquals(0f, v, 0.02f)
        }
    }
}
