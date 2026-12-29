package com.tqd.tinyasrmeeting.data.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.io.path.createTempDirectory
import kotlin.math.sin

class PcmWavWriterTest {

    private fun makePcm16(seconds: Double, sampleRate: Int = 16_000): ByteArray {
        val frames = (seconds * sampleRate).toInt()
        val bb = ByteBuffer.allocate(frames * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0).toInt().toShort()
            bb.putShort(s)
        }
        return bb.array()
    }

    @Test
    fun finalizePcmToWav_createsValidHeaderAndMatchesDuration() {
        val dir = createTempDirectory("wav_test").toFile()
        try {
            val pcm = File(dir, "meeting.pcm")
            val wav = File(dir, "meeting.wav")
            val payload = makePcm16(2.0)
            pcm.writeBytes(payload)

            val durMs = PcmWavWriter.finalizePcmToWav(pcm, wav, deleteSourcePcm = true)
            assertEquals(2000L, durMs)
            assertTrue(wav.exists())
            assertTrue(!pcm.exists())
            assertEquals(44L + payload.size, wav.length())

            val info = PcmWavWriter.parseWavInfo(wav)
            assertNotNull(info)
            assertEquals(16_000, info!!.sampleRate)
            assertEquals(1, info.channels)
            assertEquals(16, info.bitsPerSample)
            assertEquals(44L, info.dataOffset)
            assertEquals(payload.size.toLong(), info.dataSize)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun recoverOrphanPcm_alignsOddTrailingByteAndRecovers() {
        val dir = createTempDirectory("wav_recover").toFile()
        try {
            val pcm = File(dir, "orphan.pcm")
            val wav = File(dir, "orphan.wav")
            // Append 1 stray byte simulating abrupt mid-sample kill.
            pcm.writeBytes(makePcm16(1.0) + byteArrayOf(0x7F))

            val durMs = PcmWavWriter.recoverOrphanPcmIfNeeded(pcm, wav)
            assertNotNull(durMs)
            assertEquals(1000L, durMs)
            assertTrue(wav.exists())
            assertEquals(44L + 32_000L, wav.length())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun recoverOrphanPcm_discardsTinyEmptyFragment() {
        val dir = createTempDirectory("wav_tiny").toFile()
        try {
            val pcm = File(dir, "tiny.pcm")
            val wav = File(dir, "tiny.wav")
            pcm.writeBytes(ByteArray(100))

            assertNull(PcmWavWriter.recoverOrphanPcmIfNeeded(pcm, wav))
            assertTrue(!wav.exists())
            assertTrue(!pcm.exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
