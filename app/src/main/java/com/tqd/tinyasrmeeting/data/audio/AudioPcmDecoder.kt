package com.tqd.tinyasrmeeting.data.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer

/**
 * Streaming audio decoder producing bounded 16 kHz mono float chunks in [-1, 1].
 * - Fast path for PCM16 `.wav` and raw `.pcm`
 * - Native Android `MediaExtractor` + `MediaCodec` path for `.m4a`, `.mp3`, `.aac`, `.ogg`, etc.
 * Zero FFmpeg dependency.
 */
object AudioPcmDecoder {
    private const val TIMEOUT_US = 10_000L
    private const val WAV_READ_BUFFER_BYTES = 64 * 1024

    /**
     * Streams decoded 16 kHz mono float chunks to [onChunk].
     * Returns estimated total audio duration in milliseconds.
     */
    fun decodeTo16kMono(
        audioFile: File,
        onChunk: (samples: FloatArray, progressHint: Float) -> Unit
    ): Long {
        require(audioFile.exists()) { "Audio file not found: ${audioFile.absolutePath}" }

        val wavInfo = PcmWavWriter.parseWavInfo(audioFile)
        if (wavInfo != null) {
            return decodeWavFast(audioFile, wavInfo, onChunk)
        }
        if (audioFile.extension.equals("pcm", ignoreCase = true)) {
            val info = PcmWavWriter.WavInfo(
                sampleRate = PcmWavWriter.SAMPLE_RATE,
                channels = 1,
                bitsPerSample = 16,
                dataOffset = 0L,
                dataSize = audioFile.length()
            )
            return decodeWavFast(audioFile, info, onChunk)
        }
        return decodeWithMediaCodec(audioFile, onChunk)
    }

    private fun decodeWavFast(
        audioFile: File,
        info: PcmWavWriter.WavInfo,
        onChunk: (FloatArray, Float) -> Unit
    ): Long {
        val resampler = AudioResampler(info.sampleRate, info.channels)
        val byteRate = info.sampleRate.toLong() * info.channels * (info.bitsPerSample / 8)
        val durationMs = if (byteRate > 0) (info.dataSize * 1000L) / byteRate else 0L

        FileInputStream(audioFile).use { input ->
            var skipRemaining = info.dataOffset
            while (skipRemaining > 0L) {
                val skipped = input.skip(skipRemaining)
                if (skipped <= 0L) break
                skipRemaining -= skipped
            }
            val frameAlign = info.channels * 2
            val rawBuf = ByteArray((WAV_READ_BUFFER_BYTES / frameAlign) * frameAlign)
            var readTotal = 0L
            while (readTotal < info.dataSize) {
                val remaining = info.dataSize - readTotal
                val maxRead = minOf(rawBuf.size.toLong(), remaining).toInt()
                val alignedMax = (maxRead / frameAlign) * frameAlign
                if (alignedMax <= 0) break
                val n = input.read(rawBuf, 0, alignedMax)
                if (n <= 0) break
                val alignedN = (n / frameAlign) * frameAlign
                if (alignedN > 0) {
                    readTotal += alignedN
                    val floats = resampler.processPcm16(rawBuf, alignedN)
                    val progress = if (info.dataSize > 0L) {
                        (readTotal.toFloat() / info.dataSize.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    if (floats.isNotEmpty()) {
                        onChunk(floats, progress)
                    }
                }
            }
        }
        return durationMs
    }

    private fun decodeWithMediaCodec(
        audioFile: File,
        onChunk: (FloatArray, Float) -> Unit
    ): Long {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(audioFile.absolutePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            require(audioTrackIndex >= 0 && format != null) {
                "Không tìm thấy luồng âm thanh trong tệp ${audioFile.name}"
            }
            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalArgumentException("Thiếu MIME âm thanh")
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 0L

            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else PcmWavWriter.SAMPLE_RATE
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1
            var resampler = AudioResampler(sampleRate, channels)

            val created = MediaCodec.createDecoderByType(mime)
            codec = created
            created.configure(format, null, null, 0)
            created.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var scratch = ByteArray(16 * 1024)

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = created.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf: ByteBuffer? = created.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                created.queueInputBuffer(
                                    inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                created.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = created.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = created.outputFormat
                        sampleRate = if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        } else sampleRate
                        channels = if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        } else channels
                        resampler = AudioResampler(sampleRate, channels)
                    }
                    outIdx >= 0 -> {
                        val outBuf = created.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            if (scratch.size < info.size) {
                                scratch = ByteArray(info.size)
                            }
                            outBuf.get(scratch, 0, info.size)
                            val floats = resampler.processPcm16(scratch, info.size)
                            val hint = if (durationUs > 0L) {
                                (info.presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            if (floats.isNotEmpty()) {
                                onChunk(floats, hint)
                            }
                        }
                        created.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            return durationUs / 1000L
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
