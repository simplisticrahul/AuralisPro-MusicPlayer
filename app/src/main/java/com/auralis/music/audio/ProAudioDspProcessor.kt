package com.auralis.music.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Audiophile-grade 32-bit/64-bit internal PCM DSP processor for Media3 ExoPlayer.
 *
 * Signal Chain:
 *  1. Pre-Amp + Automatic Headroom Compensation
 *  2. 10-Band Precision RBJ Biquad Graphic EQ (31 Hz - 16 kHz)
 *  3. Sub-Bass Punch resonant low-shelf (75 Hz) + warm harmonic saturation
 *  4. Vocal Clarity presence filter (2.6 kHz)
 *  5. Mid/Side Stereo Soundstage Widener with Bass Mono Coherence (140 Hz HPF on Side)
 *  6. 3D Spatial Surround Engine (decorrelated early reflections + binaural crossfeed)
 *  7. Dynamic Volume Leveler (RMS soft-knee compressor + makeup gain)
 *  8. True-Peak Soft Limiter (-0.3 dBFS asymptotic tanh ceiling)
 *  9. Real-time FFT Spectrum & Stereo VU Metering
 */
@OptIn(UnstableApi::class)
class ProAudioDspProcessor(
    private val publishVisualizer: Boolean = true
) : BaseAudioProcessor() {

    @Volatile
    private var config: DspConfig = DspConfig()

    @Volatile
    private var configDirty: Boolean = true

    private var sampleRate: Float = 48000f
    private var channelCount: Int = 2
    private var inputEncoding: Int = C.ENCODING_PCM_16BIT

    // Filter bank
    private val eqFilters = Array(EqBands.BAND_COUNT) { BiquadFilter() }
    private val bassShelfFilter = BiquadFilter()
    private val vocalClarityFilter = BiquadFilter()
    private val sideHighPassFilter = BiquadFilter()
    private val surroundToneFilterL = BiquadFilter()
    private val surroundToneFilterR = BiquadFilter()

    // Cached linear parameters (updated on audio thread when configDirty)
    private var enabled = true
    private var preampGain = 1.0
    private var stereoWidth = 1.0
    private var bassPunch = 0.0
    private var surroundDepth = 0.0
    private var spatialMode = SpatialMode.MUSIC
    private var vocalClarity = 0.0
    private var volumeLeveler = true
    private var limiterEnabled = true
    private var bassMonoCoherence = true

    // Stereo early-reflection delay network (supports up to 192 kHz, 90 ms buffer)
    private var delayBufL = FloatArray(16384)
    private var delayBufR = FloatArray(16384)
    private var delayWritePos = 0
    private var tapSamplesL = IntArray(3)
    private var tapSamplesR = IntArray(3)

    // Dynamic compressor / volume leveler envelope state
    private var envRmsSq = 0.0
    private var compGainSmooth = 1.0
    private var compAttackCoeff = 0.0
    private var compReleaseCoeff = 0.0

    // True-peak limiter envelope
    private var limiterGainSmooth = 1.0
    private var limiterReleaseCoeff = 0.0
    private var lastLimiterGrDb = 0f

    // Block meters for VU
    private var blockPeakL = 0f
    private var blockPeakR = 0f
    private var blockSqSumL = 0.0
    private var blockSqSumR = 0.0
    private var blockSamples = 0

    // Current snapshot for tests / inspection
    @Volatile
    private var currentEffectivePreampDb: Float = 0f

    fun updateConfig(newConfig: DspConfig) {
        config = newConfig.sanitized()
        configDirty = true
    }

    fun getEffectivePreampDb(): Float = currentEffectivePreampDb

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            return AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            return AudioFormat.NOT_SET
        }

        sampleRate = inputAudioFormat.sampleRate.toFloat()
        channelCount = inputAudioFormat.channelCount
        inputEncoding = encoding

        val maxDelaySamples = ((sampleRate * 0.090f).toInt() + 16).coerceAtLeast(4096)
        if (delayBufL.size < maxDelaySamples) {
            delayBufL = FloatArray(maxDelaySamples)
            delayBufR = FloatArray(maxDelaySamples)
        } else {
            delayBufL.fill(0f)
            delayBufR.fill(0f)
        }
        delayWritePos = 0

        compAttackCoeff = exp(-1.0 / (sampleRate * 0.018))   // 18 ms smooth attack
        compReleaseCoeff = exp(-1.0 / (sampleRate * 0.180))  // 180 ms lush release
        limiterReleaseCoeff = exp(-1.0 / (sampleRate * 0.085)) // 85 ms transparent release

        configDirty = true
        reconfigureFiltersIfNeeded()

        return inputAudioFormat
    }

    override fun onFlush() {
        for (f in eqFilters) f.reset()
        bassShelfFilter.reset()
        vocalClarityFilter.reset()
        sideHighPassFilter.reset()
        surroundToneFilterL.reset()
        surroundToneFilterR.reset()
        delayBufL.fill(0f)
        delayBufR.fill(0f)
        delayWritePos = 0
        envRmsSq = 0.0
        compGainSmooth = 1.0
        limiterGainSmooth = 1.0
        lastLimiterGrDb = 0f
        blockPeakL = 0f
        blockPeakR = 0f
        blockSqSumL = 0.0
        blockSqSumR = 0.0
        blockSamples = 0
        configDirty = true
    }

    override fun onReset() {
        onFlush()
        configDirty = true
    }

    private fun reconfigureFiltersIfNeeded() {
        if (!configDirty) return
        configDirty = false

        val cfg = config
        enabled = cfg.enabled
        val effectiveDb = cfg.effectivePreampDb()
        currentEffectivePreampDb = effectiveDb
        preampGain = 10.0.pow(effectiveDb / 20.0)
        stereoWidth = cfg.stereoWidth.toDouble()
        bassPunch = cfg.bassPunch.toDouble()
        surroundDepth = cfg.surroundDepth.toDouble()
        spatialMode = cfg.spatialMode
        vocalClarity = cfg.vocalClarity.toDouble()
        volumeLeveler = cfg.volumeLeveler
        limiterEnabled = cfg.limiterEnabled
        bassMonoCoherence = cfg.bassMonoCoherence

        val bands = cfg.clampedBands()
        for (i in 0 until EqBands.BAND_COUNT) {
            val type = when (i) {
                0 -> BiquadFilter.Type.LOW_SHELF
                EqBands.BAND_COUNT - 1 -> BiquadFilter.Type.HIGH_SHELF
                else -> BiquadFilter.Type.PEAKING
            }
            val q = if (i == 0 || i == EqBands.BAND_COUNT - 1) 0.707f else 1.41f
            eqFilters[i].configure(type, sampleRate, EqBands.FREQUENCIES[i], q, bands[i])
        }

        // Dedicated sub-bass punch shelf + vocal clarity peaking boost
        bassShelfFilter.configure(
            BiquadFilter.Type.LOW_SHELF,
            sampleRate,
            75f,
            0.78f,
            (bassPunch * 5.0).toFloat()
        )
        vocalClarityFilter.configure(
            BiquadFilter.Type.PEAKING,
            sampleRate,
            2600f,
            1.15f,
            (vocalClarity * 3.8).toFloat()
        )

        // Keep bass tight and centered when widening stereo image
        sideHighPassFilter.configure(BiquadFilter.Type.HIGH_PASS, sampleRate, 140f, 0.707f, 0f)

        // Damp reflections slightly above 5.8 kHz so surround feels warm & natural like real acoustics
        surroundToneFilterL.configure(BiquadFilter.Type.LOW_PASS, sampleRate, 5800f, 0.68f, 0f)
        surroundToneFilterR.configure(BiquadFilter.Type.LOW_PASS, sampleRate, 5400f, 0.68f, 0f)

        val maxIdx = delayBufL.size - 2
        for (t in 0 until 3) {
            tapSamplesL[t] = (sampleRate * spatialMode.delayMsLeft[t] / 1000f).toInt().coerceIn(8, maxIdx)
            tapSamplesR[t] = (sampleRate * spatialMode.delayMsRight[t] / 1000f).toInt().coerceIn(8, maxIdx)
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        reconfigureFiltersIfNeeded()

        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.order(ByteOrder.nativeOrder())
        inputBuffer.order(ByteOrder.nativeOrder())

        val bytesPerSample = if (inputEncoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameSize = bytesPerSample * channelCount
        val frameCount = remaining / frameSize

        for (f in 0 until frameCount) {
            if (channelCount == 2) {
                var l = readSample(inputBuffer)
                var r = readSample(inputBuffer)

                if (enabled) {
                    val processed = processStereoFrame(l, r)
                    l = processed.first
                    r = processed.second
                }

                writeSample(outputBuffer, l)
                writeSample(outputBuffer, r)

                if (publishVisualizer) {
                    meterAndVisualize(l.toFloat(), r.toFloat())
                }
            } else {
                var monoSum = 0.0
                for (ch in 0 until channelCount) {
                    var s = readSample(inputBuffer)
                    if (enabled) {
                        s = processSingleChannel(ch, s)
                    }
                    writeSample(outputBuffer, s)
                    monoSum += s
                }
                if (publishVisualizer) {
                    val avg = (monoSum / channelCount).toFloat()
                    meterAndVisualize(avg, avg)
                }
            }
        }

        // Copy any trailing bytes unchanged if buffer wasn't frame-aligned
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }

        outputBuffer.flip()
    }

    private fun processSingleChannel(ch: Int, input: Double): Double {
        var s = input * preampGain
        for (i in 0 until EqBands.BAND_COUNT) {
            s = eqFilters[i].processSample(ch, s)
        }
        if (bassPunch > 0.005) {
            s = bassShelfFilter.processSample(ch, s)
            s = applySubBassWarmth(s, bassPunch)
        }
        if (vocalClarity > 0.005) {
            s = vocalClarityFilter.processSample(ch, s)
        }
        if (volumeLeveler) {
            val g = stepVolumeLeveler(s * s)
            s *= g
        }
        if (limiterEnabled) {
            val g = stepPeakLimiter(abs(s))
            s = softLimit(s * g)
        }
        return sanitize(s)
    }

    private fun processStereoFrame(inL: Double, inR: Double): Pair<Double, Double> {
        var l = inL * preampGain
        var r = inR * preampGain

        // 1. 10-band precision biquad EQ
        for (i in 0 until EqBands.BAND_COUNT) {
            val f = eqFilters[i]
            l = f.processSample(0, l)
            r = f.processSample(1, r)
        }

        // 2. Sub-bass punch shelf + subtle harmonic warmth exciter
        if (bassPunch > 0.005) {
            l = bassShelfFilter.processSample(0, l)
            r = bassShelfFilter.processSample(1, r)
            l = applySubBassWarmth(l, bassPunch)
            r = applySubBassWarmth(r, bassPunch)
        }

        // 3. Vocal / dialogue clarity presence lift
        if (vocalClarity > 0.005) {
            l = vocalClarityFilter.processSample(0, l)
            r = vocalClarityFilter.processSample(1, r)
        }

        // 4. Mid/Side Stereo Soundstage Widener + Bass Mono Coherence
        if (abs(stereoWidth - 1.0) > 0.01 || bassMonoCoherence) {
            val mid = 0.5 * (l + r)
            var side = 0.5 * (l - r)
            if (bassMonoCoherence && stereoWidth > 1.01) {
                // Keep frequencies below ~140 Hz focused tightly in center while widening mids/highs
                side = sideHighPassFilter.processSample(0, side)
            }
            val scaledSide = side * stereoWidth
            l = mid + scaledSide
            r = mid - scaledSide
        }

        // 5. Dolby-Inspired 3D Spatial Surround Engine (decorrelated early reflections + crossfeed)
        if (spatialMode != SpatialMode.OFF && surroundDepth > 0.005) {
            val bufSize = delayBufL.size
            val pos = delayWritePos

            val rTapL0 = delayBufL[(pos - tapSamplesL[0] + bufSize) % bufSize].toDouble()
            val rTapL1 = delayBufL[(pos - tapSamplesL[1] + bufSize) % bufSize].toDouble()
            val rTapL2 = delayBufL[(pos - tapSamplesL[2] + bufSize) % bufSize].toDouble()

            val rTapR0 = delayBufR[(pos - tapSamplesR[0] + bufSize) % bufSize].toDouble()
            val rTapR1 = delayBufR[(pos - tapSamplesR[1] + bufSize) % bufSize].toDouble()
            val rTapR2 = delayBufR[(pos - tapSamplesR[2] + bufSize) % bufSize].toDouble()

            val wetL = surroundToneFilterL.processSample(
                0,
                rTapL0 * 0.45 + rTapR1 * 0.33 - rTapL2 * 0.22
            )
            val wetR = surroundToneFilterR.processSample(
                1,
                rTapR0 * 0.45 + rTapL1 * 0.33 - rTapR2 * 0.22
            )

            // Write damped cross-inverted reflection energy into delay network
            val fb = spatialMode.feedback * surroundDepth
            delayBufL[pos] = sanitize(l + wetR * fb).toFloat()
            delayBufR[pos] = sanitize(r + wetL * fb).toFloat()
            delayWritePos = (pos + 1) % bufSize

            // Gentle binaural crossfeed creates cohesive out-of-head headphone stereo imaging
            val cf = spatialMode.crossfeed * surroundDepth * 0.28
            val wetMix = surroundDepth * 0.24
            val outL = l * (1.0 - cf * 0.5) + r * cf * 0.5 + wetL * wetMix
            val outR = r * (1.0 - cf * 0.5) + l * cf * 0.5 + wetR * wetMix
            l = outL
            r = outR
        }

        // 6. Dynamic Volume Leveler (RMS soft-knee compressor)
        if (volumeLeveler) {
            val energy = 0.5 * (l * l + r * r)
            val compGain = stepVolumeLeveler(energy)
            l *= compGain
            r *= compGain
        }

        // 7. True-Peak Soft Limiter (guarantees zero harsh digital clipping)
        if (limiterEnabled) {
            val peak = max(abs(l), abs(r))
            val limGain = stepPeakLimiter(peak)
            l = softLimit(l * limGain)
            r = softLimit(r * limGain)
        } else {
            lastLimiterGrDb = 0f
            l = l.coerceIn(-1.0, 1.0)
            r = r.coerceIn(-1.0, 1.0)
        }

        return sanitize(l) to sanitize(r)
    }

    private fun applySubBassWarmth(sample: Double, amount: Double): Double {
        val drive = 1.0 + amount * 0.32
        val blended = tanh(sample * drive) / drive
        return sample * (1.0 - amount * 0.22) + blended * (amount * 0.22)
    }

    private fun stepVolumeLeveler(energy: Double): Double {
        val envCoeff = if (energy > envRmsSq) compAttackCoeff else compReleaseCoeff
        envRmsSq = envCoeff * envRmsSq + (1.0 - envCoeff) * energy
        val rms = sqrt(envRmsSq).coerceAtLeast(1e-6)

        // Target RMS around -14 dBFS (0.20) with gentle 2.2:1 soft compression ratio
        val threshold = 0.19
        var targetGain = 1.0
        if (rms > threshold) {
            val overRatio = rms / threshold
            targetGain = overRatio.pow(-0.55) // smooth ~2.2:1 downward compression
        } else if (rms > 0.015) {
            // Subtle upward leveling for quiet passages (capped at +3.5 dB to avoid noise pumping)
            val boost = (threshold / rms).pow(0.28).coerceAtMost(1.50)
            targetGain = boost
        }
        val smoothCoeff = if (targetGain < compGainSmooth) compAttackCoeff else compReleaseCoeff
        compGainSmooth = smoothCoeff * compGainSmooth + (1.0 - smoothCoeff) * targetGain
        return compGainSmooth
    }

    private fun stepPeakLimiter(peak: Double): Double {
        val ceiling = 0.966 // -0.3 dBFS true-peak headroom
        val neededGain = if (peak > ceiling) ceiling / peak else 1.0
        limiterGainSmooth = if (neededGain < limiterGainSmooth) {
            neededGain // Instant peak catch
        } else {
            limiterReleaseCoeff * limiterGainSmooth + (1.0 - limiterReleaseCoeff) * neededGain
        }
        lastLimiterGrDb = if (limiterGainSmooth < 0.999) {
            (20.0 * log10(limiterGainSmooth)).toFloat().coerceAtMost(0f)
        } else {
            0f
        }
        return limiterGainSmooth
    }

    private fun softLimit(x: Double): Double {
        // Linear below 0.88, silky asymptotic tanh ceiling above to -0.3 dBFS (0.966)
        val knee = 0.88
        val absX = abs(x)
        if (absX <= knee) return x
        val sign = if (x >= 0.0) 1.0 else -1.0
        val excess = (absX - knee) / (0.966 - knee)
        return sign * (knee + (0.966 - knee) * tanh(excess))
    }

    private fun meterAndVisualize(l: Float, r: Float) {
        val absL = abs(l)
        val absR = abs(r)
        if (absL > blockPeakL) blockPeakL = absL
        if (absR > blockPeakR) blockPeakR = absR
        blockSqSumL += (l * l).toDouble()
        blockSqSumR += (r * r).toDouble()
        blockSamples++

        val rmsL = if (blockSamples > 0) sqrt(blockSqSumL / blockSamples).toFloat() else 0f
        val rmsR = if (blockSamples > 0) sqrt(blockSqSumR / blockSamples).toFloat() else 0f

        AudioVisualizerState.pushFrame(
            monoSample = 0.5f * (l + r),
            leftAbs = absL,
            rightAbs = absR,
            blockPeakL = blockPeakL,
            blockPeakR = blockPeakR,
            blockRmsL = rmsL,
            blockRmsR = rmsR,
            limiterGrDb = lastLimiterGrDb,
            sampleRate = sampleRate
        )

        if (blockSamples >= 1024) {
            blockPeakL = 0f
            blockPeakR = 0f
            blockSqSumL = 0.0
            blockSqSumR = 0.0
            blockSamples = 0
        }
    }

    private fun readSample(buffer: ByteBuffer): Double {
        return if (inputEncoding == C.ENCODING_PCM_FLOAT) {
            buffer.float.toDouble()
        } else {
            buffer.short.toDouble() / 32768.0
        }
    }

    private fun writeSample(buffer: ByteBuffer, sample: Double) {
        if (inputEncoding == C.ENCODING_PCM_FLOAT) {
            buffer.putFloat(sample.coerceIn(-1.0, 1.0).toFloat())
        } else {
            val scaled = (sample * 32767.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buffer.putShort(scaled.toShort())
        }
    }

    private fun sanitize(v: Double): Double {
        return if (v.isNaN() || v.isInfinite()) 0.0 else v
    }

    companion object {
        // Expose dB conversion helper for unit tests
        fun dbToLinear(db: Double): Double = 10.0.pow(db / 20.0)
        fun linearToDb(lin: Double): Double = 20.0 * log10(lin.coerceAtLeast(1e-9))
        fun softClipValue(x: Double): Double = if (abs(x) <= 0.88) x else (if (x >= 0) 1.0 else -1.0) * (0.88 + 0.086 * tanh((abs(x) - 0.88) / 0.086))
        @Suppress("unused")
        private val LN_10 = ln(10.0)
    }
}
