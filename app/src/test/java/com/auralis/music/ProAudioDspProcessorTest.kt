package com.auralis.music

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.auralis.music.audio.DspConfig
import com.auralis.music.audio.EqBands
import com.auralis.music.audio.ProAudioDspProcessor
import com.auralis.music.audio.SpatialMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class ProAudioDspProcessorTest {

    @Test
    fun stereoWidenerExpandsStereoDifference() {
        val processor = ProAudioDspProcessor(publishVisualizer = false)
        processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()
        processor.updateConfig(
            DspConfig(
                enabled = true,
                bandsDb = List(EqBands.BAND_COUNT) { 0f },
                preampDb = 0f,
                spatialMode = SpatialMode.OFF,
                bassPunch = 0f,
                stereoWidth = 1.8f,
                surroundDepth = 0f,
                vocalClarity = 0f,
                volumeLeveler = false,
                limiterEnabled = true,
                autoHeadroom = false,
                bassMonoCoherence = false
            )
        )

        val frames = 1024
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
        var inputSideEnergy = 0.0
        for (i in 0 until frames) {
            val l = (0.30 * sin(2.0 * PI * 1000.0 * i / 48000.0)).toFloat()
            val r = (0.10 * sin(2.0 * PI * 1000.0 * i / 48000.0)).toFloat()
            input.putFloat(l)
            input.putFloat(r)
            val s = 0.5 * (l - r)
            inputSideEnergy += s * s
        }
        input.flip()

        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        var outputSideEnergy = 0.0
        while (output.remaining() >= 8) {
            val l = output.float
            val r = output.float
            val s = 0.5 * (l - r)
            outputSideEnergy += s * s
        }

        assertTrue(
            "Expected widened side energy > input side energy ($outputSideEnergy vs $inputSideEnergy)",
            outputSideEnergy > inputSideEnergy * 2.2
        )
    }

    @Test
    fun extremeBoostsStayStrictlyLimitedWithoutClippingOrNaN() {
        val processor = ProAudioDspProcessor(publishVisualizer = false)
        processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()
        processor.updateConfig(
            DspConfig(
                enabled = true,
                bandsDb = List(EqBands.BAND_COUNT) { 15f },
                preampDb = 12f,
                spatialMode = SpatialMode.CINEMA,
                bassPunch = 1.0f,
                stereoWidth = 2.0f,
                surroundDepth = 1.0f,
                vocalClarity = 1.0f,
                volumeLeveler = true,
                limiterEnabled = true,
                autoHeadroom = false,
                bassMonoCoherence = true
            )
        )

        val frames = 2048
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val sample = (0.98 * sin(2.0 * PI * 90.0 * i / 48000.0)).toFloat()
            input.putFloat(sample)
            input.putFloat(-sample * 0.8f)
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(frames * 2 * 4, out.remaining())

        var maxAbs = 0f
        while (out.hasRemaining()) {
            val v = out.float
            assertTrue("Output sample must be finite", v.isFinite())
            val a = abs(v)
            if (a > maxAbs) maxAbs = a
        }
        assertTrue("Limiter must keep peak <= 0.97, got $maxAbs", maxAbs <= 0.97f)
    }
}
