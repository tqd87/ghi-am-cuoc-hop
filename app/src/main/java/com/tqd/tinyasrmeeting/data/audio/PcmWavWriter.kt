package com.tqd.tinyasrmeeting.data.audio

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Crash-safe 16 kHz mono 16-bit PCM writer that writes raw audio sequentially to a `.pcm` file
 * and converts it into a valid 44-byte RIFF/WAV file on stop or crash recovery.
 */
object PcmWavWriter {
    const val SAMPLE_RATE = 16_000
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16
    const val BYTES_PER_SAMPLE = BITS_PER_SAMPLE / 8
    const val BYTES_PER_SECOND = SAMPLE_RATE * CHANNELS * BYTES_PER_SAMPLE

    fun createWavHeader(dataSizeBytes: Long): ByteArray {
        val totalDataLen = dataSizeBytes + 36L
        val byteRate = BYTES_PER_SECOND.toLong()
        val blockAlign = (CHANNELS * BYTES_PER_SAMPLE).toShort()
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.coerceAtMost(0xFFFF_FFFFL).toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1) // AudioFormat = PCM
            putShort(CHANNELS.toShort())
            putInt(SAMPLE_RATE)
            putInt(byteRate.toInt())
            putShort(blockAlign)
            putShort(BITS_PER_SAMPLE.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSizeBytes.coerceAtMost(0xFFFF_FFFFL).toInt())
        }.array()
    }

    /**
     * Converts raw 16 kHz mono PCM16 file into a RIFF/WAV file atomically (via `.tmp` rename).
     * Odd trailing byte (if killed mid-sample) is safely truncated so samples stay aligned.
     */
    fun finalizePcmToWav(pcmFile: File, wavFile: File, deleteSourcePcm: Boolean = true): Long {
        require(pcmFile.exists()) { "PCM file not found: ${pcmFile.absolutePath}" }
        val alignedSize = (pcmFile.length() / BYTES_PER_SAMPLE) * BYTES_PER_SAMPLE
        wavFile.parentFile?.mkdirs()
        val tmpFile = File(wavFile.parentFile, "${wavFile.name}.tmp")
        BufferedOutputStream(FileOutputStream(tmpFile), 64 * 1024).use { out ->
            out.write(createWavHeader(alignedSize))
            FileInputStream(pcmFile).use { input ->
                val buf = ByteArray(64 * 1024)
                var remaining = alignedSize
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val n = input.read(buf, 0, toRead)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    remaining -= n
                }
            }
            out.flush()
        }
        if (wavFile.exists()) {
            wavFile.delete()
        }
        if (!tmpFile.renameTo(wavFile)) {
            tmpFile.copyTo(wavFile, overwrite = true)
            tmpFile.delete()
        }
        if (deleteSourcePcm && pcmFile.absolutePath != wavFile.absolutePath) {
            pcmFile.delete()
        }
        return durationMsForPcmBytes(alignedSize)
    }

    /**
     * If a previous recording process was killed before finalizing `.pcm` -> `.wav`,
     * recovers the flushed PCM payload into a valid `.wav` file.
     * Returns duration in ms, or null if no usable PCM exists.
     */
    fun recoverOrphanPcmIfNeeded(pcmFile: File, wavFile: File): Long? {
        if (!pcmFile.exists()) return null
        val alignedSize = (pcmFile.length() / BYTES_PER_SAMPLE) * BYTES_PER_SAMPLE
        if (alignedSize < BYTES_PER_SECOND / 2) {
            // Less than 0.5 s of audio; discard empty fragment.
            pcmFile.delete()
            return null
        }
        return finalizePcmToWav(pcmFile, wavFile, deleteSourcePcm = true)
    }

    fun durationMsForPcmBytes(pcmBytes: Long): Long {
        if (pcmBytes <= 0L) return 0L
        return (pcmBytes * 1000L) / BYTES_PER_SECOND
    }

    /**
     * Finds the PCM `data` chunk offset, size, sample rate, channels, and bits per sample
     * from a standard RIFF/WAV header. Returns null if not a valid PCM WAV.
     */
    data class WavInfo(
        val sampleRate: Int,
        val channels: Int,
        val bitsPerSample: Int,
        val dataOffset: Long,
        val dataSize: Long
    )

    fun parseWavInfo(wavFile: File): WavInfo? {
        if (!wavFile.exists() || wavFile.length() < 44L) return null
        FileInputStream(wavFile).use { input ->
            val header = ByteArray(12)
            if (input.read(header) != 12) return null
            val riff = String(header, 0, 4, Charsets.US_ASCII)
            val wave = String(header, 8, 4, Charsets.US_ASCII)
            if (riff != "RIFF" || wave != "WAVE") return null

            var offset = 12L
            var sampleRate = 0
            var channels = 0
            var bitsPerSample = 0
            var audioFormat = 0
            var dataOffset = -1L
            var dataSize = 0L

            val chunkHdr = ByteArray(8)
            while (offset + 8L <= wavFile.length()) {
                val read = input.read(chunkHdr)
                if (read != 8) break
                val id = String(chunkHdr, 0, 4, Charsets.US_ASCII)
                val size = ByteBuffer.wrap(chunkHdr, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFF_FFFFL
                offset += 8L

                if (id == "fmt " && size >= 16L) {
                    val fmt = ByteArray(16)
                    if (input.read(fmt) != 16) break
                    val bb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                    audioFormat = bb.short.toInt() and 0xFFFF
                    channels = bb.short.toInt() and 0xFFFF
                    sampleRate = bb.int
                    bb.int // byteRate
                    bb.short // blockAlign
                    bitsPerSample = bb.short.toInt() and 0xFFFF
                    val skip = size - 16L
                    if (skip > 0L) input.skip(skip)
                } else if (id == "data") {
                    dataOffset = offset
                    dataSize = minOf(size, wavFile.length() - offset)
                    break
                } else {
                    if (size > 0L) input.skip(size)
                }
                if (size % 2L == 1L) {
                    input.skip(1L)
                    offset += 1L
                }
                offset += size
            }

            if (audioFormat != 1 || channels <= 0 || sampleRate <= 0 || bitsPerSample != 16 || dataOffset < 0L) {
                return null
            }
            return WavInfo(sampleRate, channels, bitsPerSample, dataOffset, dataSize)
        }
    }
}
