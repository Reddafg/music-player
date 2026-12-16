package com.example.playback

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sqrt

@OptIn(UnstableApi::class)
class SpectrumAudioSink : TeeAudioProcessor.AudioBufferSink {

    companion object {
        const val BAR_COUNT = 28
        private const val SAMPLE_WINDOW = 256
        private val FREQUENCIES = DoubleArray(BAR_COUNT) { idx ->
            val ratio = idx.toDouble() / (BAR_COUNT - 1)
            55.0 * Math.pow(11500.0 / 55.0, ratio)
        }
        private val HANN_WINDOW = DoubleArray(SAMPLE_WINDOW) { i ->
            0.5 * (1.0 - cos(2.0 * PI * i / (SAMPLE_WINDOW - 1)))
        }
        private val TILT_WEIGHTS = FloatArray(BAR_COUNT) { bandIdx ->
            0.85f + 0.35f * (bandIdx.toFloat() / BAR_COUNT)
        }
        private val LN_15 = ln(15.0)
        private val ZERO_BARS: List<Float> = List(BAR_COUNT) { 0f }

        @Volatile
        private var isVisualizerActive: Boolean = false

        private val _spectrum = MutableStateFlow(ZERO_BARS)
        val spectrum: StateFlow<List<Float>> = _spectrum.asStateFlow()

        fun setActive(active: Boolean) {
            isVisualizerActive = active
            if (!active) {
                _spectrum.value = ZERO_BARS
            }
        }

        fun reset() {
            _spectrum.value = ZERO_BARS
        }

        fun buildCoefficients(sampleRateHz: Int): DoubleArray {
            val safeRate = if (sampleRateHz > 0) sampleRateHz else 44100
            return DoubleArray(BAR_COUNT) { bandIdx ->
                val targetFreq = FREQUENCIES[bandIdx].coerceAtMost(safeRate * 0.45)
                val omega = 2.0 * PI * targetFreq / safeRate
                2.0 * cos(omega)
            }
        }

        fun computeSpectrumBars(
            windowedSamples: DoubleArray,
            count: Int,
            coeffs: DoubleArray
        ): List<Float> {
            val denom = count * 0.35
            val result = ArrayList<Float>(BAR_COUNT)
            for (bandIdx in 0 until BAR_COUNT) {
                val coeff = coeffs[bandIdx]
                var sPrev = 0.0
                var sPrev2 = 0.0
                for (i in 0 until count) {
                    val s = windowedSamples[i] + coeff * sPrev - sPrev2
                    sPrev2 = sPrev
                    sPrev = s
                }
                val power = (sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2).coerceAtLeast(0.0)
                val magnitude = sqrt(power) / denom
                val dbScaled = (ln(1.0 + magnitude * 14.0) / LN_15).toFloat()
                result.add((dbScaled * TILT_WEIGHTS[bandIdx]).coerceIn(0.04f, 1f))
            }
            return result
        }
    }

    private var sampleRateHz: Int = 44100
    private var channelCount: Int = 2
    private var encoding: Int = C.ENCODING_PCM_16BIT
    private var lastEmitMs: Long = 0L
    private var cachedCoeffsSampleRate: Int = 44100
    private var cachedCoeffs: DoubleArray = buildCoefficients(44100)
    private val windowedSamples = DoubleArray(SAMPLE_WINDOW)

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        val safeRate = if (sampleRateHz > 0) sampleRateHz else 44100
        this.sampleRateHz = safeRate
        this.channelCount = if (channelCount > 0) channelCount else 2
        this.encoding = encoding
        if (safeRate != cachedCoeffsSampleRate) {
            cachedCoeffsSampleRate = safeRate
            cachedCoeffs = buildCoefficients(safeRate)
        }
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        // Skip all buffer parsing & FFT work when Now Playing visualizer is off-screen or paused
        if (!isVisualizerActive) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastEmitMs < 33L) return

        val dup = buffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
        val available = dup.remaining()
        if (available < 64) return

        var filled = 0
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val stepBytes = 2 * channelCount
                while (dup.remaining() >= stepBytes && filled < SAMPLE_WINDOW) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        sum += dup.short.toFloat() / 32768f
                    }
                    windowedSamples[filled] = (sum / channelCount) * HANN_WINDOW[filled]
                    filled++
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                val stepBytes = 4 * channelCount
                while (dup.remaining() >= stepBytes && filled < SAMPLE_WINDOW) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        sum += dup.float
                    }
                    windowedSamples[filled] = (sum / channelCount).coerceIn(-1f, 1f) * HANN_WINDOW[filled]
                    filled++
                }
            }
            else -> return
        }

        if (filled < 64) return
        lastEmitMs = now
        _spectrum.value = computeSpectrumBars(windowedSamples, filled, cachedCoeffs)
    }
}
