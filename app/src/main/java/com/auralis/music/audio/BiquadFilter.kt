package com.auralis.music.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Robert Bristow-Johnson (RBJ) Audio EQ Cookbook biquad filter using
 * double-precision coefficients and Direct Form II Transposed topology.
 * Supports smooth per-channel processing and exact frequency magnitude evaluation.
 */
class BiquadFilter {

    enum class Type {
        PEAKING,
        LOW_SHELF,
        HIGH_SHELF,
        HIGH_PASS,
        LOW_PASS
    }

    @Volatile private var b0 = 1.0
    @Volatile private var b1 = 0.0
    @Volatile private var b2 = 0.0
    @Volatile private var a1 = 0.0
    @Volatile private var a2 = 0.0

    // Per-channel filter state (up to 8 channels; stereo uses indices 0 and 1)
    private var z1 = DoubleArray(8)
    private var z2 = DoubleArray(8)

    fun configure(
        type: Type,
        sampleRate: Float,
        centerFreqHz: Float,
        q: Float,
        gainDb: Float
    ) {
        val sr = sampleRate.coerceAtLeast(8000f).toDouble()
        val nyquist = sr * 0.495
        val f0 = centerFreqHz.toDouble().coerceIn(10.0, nyquist)
        val qVal = q.toDouble().coerceIn(0.1, 18.0)
        val omega = 2.0 * PI * f0 / sr
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * qVal)
        val amp = 10.0.pow(gainDb.toDouble() / 40.0)

        var rawB0 = 1.0
        var rawB1 = 0.0
        var rawB2 = 0.0
        var rawA0 = 1.0
        var rawA1 = 0.0
        var rawA2 = 0.0

        when (type) {
            Type.PEAKING -> {
                rawB0 = 1.0 + alpha * amp
                rawB1 = -2.0 * cosW
                rawB2 = 1.0 - alpha * amp
                rawA0 = 1.0 + alpha / amp
                rawA1 = -2.0 * cosW
                rawA2 = 1.0 - alpha / amp
            }
            Type.LOW_SHELF -> {
                val sqrtA2Alpha = 2.0 * sqrt(amp) * alpha
                rawB0 = amp * ((amp + 1.0) - (amp - 1.0) * cosW + sqrtA2Alpha)
                rawB1 = 2.0 * amp * ((amp - 1.0) - (amp + 1.0) * cosW)
                rawB2 = amp * ((amp + 1.0) - (amp - 1.0) * cosW - sqrtA2Alpha)
                rawA0 = (amp + 1.0) + (amp - 1.0) * cosW + sqrtA2Alpha
                rawA1 = -2.0 * ((amp - 1.0) + (amp + 1.0) * cosW)
                rawA2 = (amp + 1.0) + (amp - 1.0) * cosW - sqrtA2Alpha
            }
            Type.HIGH_SHELF -> {
                val sqrtA2Alpha = 2.0 * sqrt(amp) * alpha
                rawB0 = amp * ((amp + 1.0) + (amp - 1.0) * cosW + sqrtA2Alpha)
                rawB1 = -2.0 * amp * ((amp - 1.0) + (amp + 1.0) * cosW)
                rawB2 = amp * ((amp + 1.0) + (amp - 1.0) * cosW - sqrtA2Alpha)
                rawA0 = (amp + 1.0) - (amp - 1.0) * cosW + sqrtA2Alpha
                rawA1 = 2.0 * ((amp - 1.0) - (amp + 1.0) * cosW)
                rawA2 = (amp + 1.0) - (amp - 1.0) * cosW - sqrtA2Alpha
            }
            Type.HIGH_PASS -> {
                rawB0 = (1.0 + cosW) * 0.5
                rawB1 = -(1.0 + cosW)
                rawB2 = (1.0 + cosW) * 0.5
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW
                rawA2 = 1.0 - alpha
            }
            Type.LOW_PASS -> {
                rawB0 = (1.0 - cosW) * 0.5
                rawB1 = 1.0 - cosW
                rawB2 = (1.0 - cosW) * 0.5
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW
                rawA2 = 1.0 - alpha
            }
        }

        val invA0 = if (abs(rawA0) < 1e-12) 1.0 else 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    fun processSample(channel: Int, input: Double): Double {
        if (channel >= z1.size) {
            z1 = z1.copyOf(channel + 2)
            z2 = z2.copyOf(channel + 2)
        }
        val y = b0 * input + z1[channel]
        var nextZ1 = b1 * input - a1 * y + z2[channel]
        var nextZ2 = b2 * input - a2 * y

        // Flush tiny denormal values to zero for stable CPU performance
        if (abs(nextZ1) < 1e-15) nextZ1 = 0.0
        if (abs(nextZ2) < 1e-15) nextZ2 = 0.0

        z1[channel] = nextZ1
        z2[channel] = nextZ2
        return y
    }

    fun reset() {
        z1.fill(0.0)
        z2.fill(0.0)
    }

    /**
     * Exact magnitude response in decibels at frequency [freqHz].
     */
    fun magnitudeDbAt(freqHz: Double, sampleRate: Double): Double {
        val omega = 2.0 * PI * freqHz / sampleRate
        val cos1 = cos(omega)
        val sin1 = sin(omega)
        val cos2 = cos(2.0 * omega)
        val sin2 = sin(2.0 * omega)

        val numRe = b0 + b1 * cos1 + b2 * cos2
        val numIm = -(b1 * sin1 + b2 * sin2)
        val denRe = 1.0 + a1 * cos1 + a2 * cos2
        val denIm = -(a1 * sin1 + a2 * sin2)

        val numMagSq = numRe * numRe + numIm * numIm
        val denMagSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
        val mag = sqrt(numMagSq / denMagSq).coerceAtLeast(1e-9)
        return 20.0 * log10(mag)
    }

    companion object {
        /**
         * Computes combined magnitude response curve of a 10-band EQ plus bass punch and vocal clarity.
         */
        fun computeCombinedCurveDb(
            bandsDb: FloatArray,
            bassPunch: Float = 0f,
            vocalClarity: Float = 0f,
            sampleRate: Float = 48000f,
            samplePoints: Int = 72
        ): FloatArray {
            val filters = ArrayList<BiquadFilter>(EqBands.BAND_COUNT + 2)
            for (i in 0 until EqBands.BAND_COUNT) {
                val type = when (i) {
                    0 -> Type.LOW_SHELF
                    EqBands.BAND_COUNT - 1 -> Type.HIGH_SHELF
                    else -> Type.PEAKING
                }
                val q = if (i == 0 || i == EqBands.BAND_COUNT - 1) 0.707f else 1.41f
                val f = BiquadFilter()
                f.configure(type, sampleRate, EqBands.FREQUENCIES[i], q, bandsDb.getOrElse(i) { 0f })
                filters.add(f)
            }
            if (bassPunch > 0.01f) {
                val f = BiquadFilter()
                f.configure(Type.LOW_SHELF, sampleRate, 75f, 0.78f, bassPunch * 5.0f)
                filters.add(f)
            }
            if (vocalClarity > 0.01f) {
                val f = BiquadFilter()
                f.configure(Type.PEAKING, sampleRate, 2600f, 1.15f, vocalClarity * 3.8f)
                filters.add(f)
            }

            val curve = FloatArray(samplePoints)
            val minLog = log10(20.0)
            val maxLog = log10(20000.0)
            val sr = sampleRate.toDouble()
            for (i in 0 until samplePoints) {
                val t = i.toDouble() / (samplePoints - 1).coerceAtLeast(1)
                val freq = 10.0.pow(minLog + t * (maxLog - minLog))
                var totalDb = 0.0
                for (f in filters) {
                    totalDb += f.magnitudeDbAt(freq, sr)
                }
                curve[i] = totalDb.toFloat()
            }
            return curve
        }
    }
}
