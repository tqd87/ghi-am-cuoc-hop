package com.tqd.tinyasrmeeting.data.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.floor

/**
 * Pure-Kotlin PCM16 converter: mixes multi-channel audio down to mono float [-1, 1]
 * and resamples to 16 kHz via linear interpolation with fractional phase continuity across chunks.
 */
class AudioResampler(
    private val inputSampleRate: Int,
    private val inputChannels: Int,
    private val outputSampleRate: Int = PcmWavWriter.SAMPLE_RATE
) {
    private val ratio: Double = inputSampleRate.toDouble() / outputSampleRate.toDouble()
    private var prevSample: Float = 0f
    private var hasPrev: Boolean = false
    private var phase: Double = 0.0

    init {
        require(inputSampleRate > 0) { "inputSampleRate must be > 0" }
        require(inputChannels > 0) { "inputChannels must be > 0" }
        require(outputSampleRate > 0) { "outputSampleRate must be > 0" }
    }

    fun pcm16BytesToMonoFloat(bytes: ByteArray, length: Int = bytes.size): FloatArray {
        val frameBytes = inputChannels * 2
        val frames = length / frameBytes
        if (frames == 0) return FloatArray(0)
        val out = FloatArray(frames)
        val bb = ByteBuffer.wrap(bytes, 0, frames * frameBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            var sum = 0f
            for (c in 0 until inputChannels) {
                sum += bb.short.toFloat() / 32768f
            }
            out[i] = (sum / inputChannels).coerceIn(-1f, 1f)
        }
        return out
    }

    fun processPcm16(bytes: ByteArray, length: Int = bytes.size): FloatArray {
        val mono = pcm16BytesToMonoFloat(bytes, length)
        return resampleMono(mono)
    }

    fun resampleMono(mono: FloatArray): FloatArray {
        if (mono.isEmpty()) return FloatArray(0)
        if (inputSampleRate == outputSampleRate) return mono

        val estimated = ((mono.size / ratio) + 4).toInt().coerceAtLeast(1)
        val out = FloatArray(estimated)
        var outCount = 0
        var pos = phase
        val maxPos = mono.size.toDouble()

        while (pos < maxPos) {
            val idx = floor(pos).toInt()
            val frac = (pos - idx).toFloat()
            val s0: Float
            val s1: Float
            if (idx == 0) {
                s0 = if (hasPrev) prevSample else mono[0]
                s1 = mono[0]
            } else {
                s0 = mono[idx - 1]
                s1 = mono[idx]
            }
            val sample = (s0 + (s1 - s0) * frac).coerceIn(-1f, 1f)
            if (outCount == out.size) {
                // Grow conservatively only if rounding exceeds estimate.
                val grown = out.copyOf(out.size * 2)
                grown[outCount++] = sample
                return finishGrowing(grown, outCount, pos + ratio, mono)
            }
            out[outCount++] = sample
            pos += ratio
        }

        phase = pos - maxPos
        prevSample = mono.last()
        hasPrev = true
        return out.copyOf(outCount)
    }

    private fun finishGrowing(initial: FloatArray, startOut: Int, startPos: Double, mono: FloatArray): FloatArray {
        var out = initial
        var outCount = startOut
        var pos = startPos
        val maxPos = mono.size.toDouble()
        while (pos < maxPos) {
            val idx = floor(pos).toInt()
            val frac = (pos - idx).toFloat()
            val s0 = if (idx == 0) (if (hasPrev) prevSample else mono[0]) else mono[idx - 1]
            val s1 = mono[idx]
            val sample = (s0 + (s1 - s0) * frac).coerceIn(-1f, 1f)
            if (outCount == out.size) {
                out = out.copyOf(out.size * 2)
            }
            out[outCount++] = sample
            pos += ratio
        }
        phase = pos - maxPos
        prevSample = mono.last()
        hasPrev = true
        return out.copyOf(outCount)
    }

    fun reset() {
        prevSample = 0f
        hasPrev = false
        phase = 0.0
    }
}
