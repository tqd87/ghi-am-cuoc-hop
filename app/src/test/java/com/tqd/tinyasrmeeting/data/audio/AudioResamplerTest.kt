package com.tqd.tinyasrmeeting.data.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class AudioResamplerTest {

    @Test
    fun resamples48kStereoTo16kMonoWithPhaseContinuity() {
        val inputRate = 48_000
        val channels = 2
        val totalFrames = inputRate // 1 second
        val bb = ByteBuffer.allocate(totalFrames * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalFrames) {
            val left = 16384.toShort()
            val right = 0.toShort()
            bb.putShort(left)
            bb.putShort(right)
        }
        val bytes = bb.array()
        val resampler = AudioResampler(inputRate, channels, 16_000)

        // Feed in uneven chunks to verify fractional phase continuity.
        val half = bytes.size / 2
        val c1 = resampler.processPcm16(bytes.copyOfRange(0, half), half)
        val c2 = resampler.processPcm16(bytes.copyOfRange(half, bytes.size), bytes.size - half)
        val combinedLen = c1.size + c2.size

        assertTrue("Expected ~16000 output samples, got $combinedLen", combinedLen in 15995..16005)
        // Average of 0.5 and 0.0 should be ~0.25.
        assertEquals(0.25f, c1[c1.size / 2], 0.01f)
        assertEquals(0.25f, c2[c2.size / 2], 0.01f)
        assertTrue(c1.all { abs(it) <= 1f })
        assertTrue(c2.all { abs(it) <= 1f })
    }

    @Test
    fun passthrough16kMonoPreservesLength() {
        val bytes = ByteArray(3200) // 1600 samples = 0.1s
        val resampler = AudioResampler(16_000, 1, 16_000)
        val out = resampler.processPcm16(bytes)
        assertEquals(1600, out.size)
    }
}
