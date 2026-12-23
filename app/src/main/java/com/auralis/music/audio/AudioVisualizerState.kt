package com.auralis.music.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class VisualizerSnapshot(
    val spectrum: FloatArray = FloatArray(BAND_COUNT),
    val peakLeft: Float = 0f,
    val peakRight: Float = 0f,
    val rmsLeft: Float = 0f,
    val rmsRight: Float = 0f,
    val limiterGainReductionDb: Float = 0f
) {
    companion object {
        const val BAND_COUNT = 28
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VisualizerSnapshot) return false
        return peakLeft == other.peakLeft &&
            peakRight == other.peakRight &&
            rmsLeft == other.rmsLeft &&
            rmsRight == other.rmsRight &&
            limiterGainReductionDb == other.limiterGainReductionDb &&
            spectrum.contentEquals(other.spectrum)
    }

    override fun hashCode(): Int {
        var result = spectrum.contentHashCode()
        result = 31 * result + peakLeft.hashCode()
        result = 31 * result + peakRight.hashCode()
        result = 31 * result + rmsLeft.hashCode()
        result = 31 * result + rmsRight.hashCode()
        result = 31 * result + limiterGainReductionDb.hashCode()
        return result
    }
}

/**
 * Real-time lock-free-friendly FFT spectrum analyzer & stereo VU peak meter.
 * Processes live PCM frames directly from ExoPlayer's AudioProcessor without
 * requiring the RECORD_AUDIO permission.
 */
object AudioVisualizerState {
    private const val FFT_SIZE = 512
    private const val BANDS = VisualizerSnapshot.BAND_COUNT

    private val _snapshot = MutableStateFlow(VisualizerSnapshot())
    val snapshot: StateFlow<VisualizerSnapshot> = _snapshot.asStateFlow()

    private val sampleRing = FloatArray(FFT_SIZE)
    private var ringWritePos = 0
    private var samplesSinceUpdate = 0
    private val updateIntervalSamples = 1024 // ~46 Hz at 48 kHz

    private val real = DoubleArray(FFT_SIZE)
    private val imag = DoubleArray(FFT_SIZE)
    private val hannWindow = DoubleArray(FFT_SIZE) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))
    }
    private val smoothedBands = FloatArray(BANDS)
    private var smoothPeakL = 0f
    private var smoothPeakR = 0f
    private var smoothRmsL = 0f
    private var smoothRmsR = 0f

    // Precompute logarithmic bin ranges for 28 visually balanced spectrum bands
    private val bandStartBins = IntArray(BANDS)
    private val bandEndBins = IntArray(BANDS)
    private var lastSampleRate = 48000f

    init {
        recomputeBins(48000f)
    }

    private fun recomputeBins(sampleRate: Float) {
        lastSampleRate = sampleRate
        val nyquist = sampleRate * 0.5f
        val minFreq = 32f
        val maxFreq = minOf(18000f, nyquist * 0.95f)
        val minLog = log10(minFreq.toDouble())
        val maxLog = log10(maxFreq.toDouble())
        val halfFft = FFT_SIZE / 2

        for (b in 0 until BANDS) {
            val fLo = 10.0.pow(minLog + (b.toDouble() / BANDS) * (maxLog - minLog))
            val fHi = 10.0.pow(minLog + ((b + 1).toDouble() / BANDS) * (maxLog - minLog))
            val binLo = (fLo / sampleRate * FFT_SIZE).toInt().coerceIn(1, halfFft - 1)
            val binHi = (fHi / sampleRate * FFT_SIZE).toInt().coerceIn(binLo, halfFft - 1)
            bandStartBins[b] = binLo
            bandEndBins[b] = binHi
        }
    }

    fun pushFrame(
        monoSample: Float,
        leftAbs: Float,
        rightAbs: Float,
        blockPeakL: Float,
        blockPeakR: Float,
        blockRmsL: Float,
        blockRmsR: Float,
        limiterGrDb: Float,
        sampleRate: Float
    ) {
        if (kotlin.math.abs(sampleRate - lastSampleRate) > 100f) {
            recomputeBins(sampleRate)
        }
        sampleRing[ringWritePos] = monoSample
        ringWritePos = (ringWritePos + 1) and (FFT_SIZE - 1)
        samplesSinceUpdate++

        if (samplesSinceUpdate >= updateIntervalSamples) {
            samplesSinceUpdate = 0
            computeAndEmit(blockPeakL, blockPeakR, blockRmsL, blockRmsR, limiterGrDb)
        }
    }

    fun decayToIdle() {
        var anyNonZero = false
        for (i in 0 until BANDS) {
            smoothedBands[i] *= 0.86f
            if (smoothedBands[i] < 0.005f) smoothedBands[i] = 0f else anyNonZero = true
        }
        smoothPeakL *= 0.84f
        smoothPeakR *= 0.84f
        smoothRmsL *= 0.84f
        smoothRmsR *= 0.84f
        if (anyNonZero || smoothPeakL > 0.005f || smoothPeakR > 0.005f) {
            _snapshot.value = VisualizerSnapshot(
                spectrum = smoothedBands.copyOf(),
                peakLeft = smoothPeakL,
                peakRight = smoothPeakR,
                rmsLeft = smoothRmsL,
                rmsRight = smoothRmsR,
                limiterGainReductionDb = 0f
            )
        } else if (_snapshot.value.peakLeft != 0f || _snapshot.value.peakRight != 0f) {
            _snapshot.value = VisualizerSnapshot()
        }
    }

    private fun computeAndEmit(
        peakL: Float,
        peakR: Float,
        rmsL: Float,
        rmsR: Float,
        limiterGrDb: Float
    ) {
        for (i in 0 until FFT_SIZE) {
            val idx = (ringWritePos + i) and (FFT_SIZE - 1)
            real[i] = sampleRing[idx] * hannWindow[i]
            imag[i] = 0.0
        }

        fftInPlace(real, imag)

        val out = FloatArray(BANDS)
        val normFactor = 2.0 / (FFT_SIZE * 0.5)
        for (b in 0 until BANDS) {
            var maxMag = 0.0
            val lo = bandStartBins[b]
            val hi = bandEndBins[b]
            for (k in lo..hi) {
                val m = sqrt(real[k] * real[k] + imag[k] * imag[k]) * normFactor
                if (m > maxMag) maxMag = m
            }
            // Slight perceptual tilt so high harmonics look balanced and alive
            val tilt = 1.0 + (b.toDouble() / BANDS) * 1.4
            val db = 20.0 * log10((maxMag * tilt).coerceAtLeast(1e-5))
            val normalized = ((db + 52.0) / 48.0).toFloat().coerceIn(0f, 1f)
            val prev = smoothedBands[b]
            val next = if (normalized > prev) {
                prev * 0.25f + normalized * 0.75f // snappy attack
            } else {
                prev * 0.80f + normalized * 0.20f // silky falloff
            }
            smoothedBands[b] = next
            out[b] = next
        }

        smoothPeakL = max(peakL.coerceIn(0f, 1.2f), smoothPeakL * 0.82f)
        smoothPeakR = max(peakR.coerceIn(0f, 1.2f), smoothPeakR * 0.82f)
        smoothRmsL = smoothRmsL * 0.65f + rmsL.coerceIn(0f, 1f) * 0.35f
        smoothRmsR = smoothRmsR * 0.65f + rmsR.coerceIn(0f, 1f) * 0.35f

        _snapshot.value = VisualizerSnapshot(
            spectrum = out,
            peakLeft = smoothPeakL,
            peakRight = smoothPeakR,
            rmsLeft = smoothRmsL,
            rmsRight = smoothRmsR,
            limiterGainReductionDb = limiterGrDb
        )
    }

    /**
     * Iterative Cooley-Tukey radix-2 FFT (zero heap allocations).
     */
    private fun fftInPlace(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vIdx = i + k + len / 2
                    val vRe = re[vIdx] * wRe - im[vIdx] * wIm
                    val vIm = re[vIdx] * wIm + im[vIdx] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[vIdx] = uRe - vRe
                    im[vIdx] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
