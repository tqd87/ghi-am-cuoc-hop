package com.tqd.tinyasrmeeting.data.stt

import android.content.Context
import com.tqd.tinyasrmeeting.data.audio.AudioPcmDecoder
import com.tqd.tinyasrmeeting.data.db.TranscriptSegment
import com.tqd.tinyasrmeeting.stt.TinyAsrNative
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

@Serializable
data class NativeWord(
    val text: String,
    val start: Float,
    val end: Float,
    val join: Boolean = false
)

data class TranscriptionResult(
    val fullText: String,
    val segments: List<TranscriptSegment>,
    val durationMs: Long
)

/**
 * Concrete wrapper around `dkaraush/tinyasr` (`tinyasr_file`, `beam=4`, `tinypar.tpar`).
 * Keeps loaded models in native heap and streams chunks so RAM remains bounded for hour-long meetings.
 */
class TinyAsrEngine(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val modelStore = ModelStore(context)
    // Dedicated single thread so `sched_setaffinity` never pins a shared Dispatchers.Default thread.
    private val sttDispatcher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "tinyasr-worker").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    @Volatile
    private var modelsHandle: Long = 0L

    private fun ensureLoaded(): Long {
        val current = modelsHandle
        if (current != 0L) return current
        val bigCores = TinyAsrNative.nativePinBigCores().coerceIn(1, 4)
        val paths = modelStore.ensureExtracted()
        val handle = TinyAsrNative.nativeLoadModels(
            asrPath = paths.asrPath.absolutePath,
            vadPath = paths.vadPath.absolutePath,
            paraPath = paths.paraPath.absolutePath,
            threads = bigCores
        )
        modelsHandle = handle
        return handle
    }

    suspend fun transcribeAudioFile(
        audioFile: File,
        title: String,
        participants: String,
        terms: String,
        beam: Int = 4,
        onProgress: (Float) -> Unit = {}
    ): TranscriptionResult = withContext(sttDispatcher) {
        mutex.withLock {
            val corCtx = currentCoroutineContext()
            corCtx.ensureActive()
            // Pin our dedicated STT thread to Android big cores for faster decoding.
            TinyAsrNative.nativePinBigCores()
            val mHandle = ensureLoaded()
            val fHandle = TinyAsrNative.nativeFileNew(
                modelsHandle = mHandle,
                lang = "vi",
                beam = beam,
                title = title.takeIf { it.isNotBlank() },
                participants = participants.takeIf { it.isNotBlank() },
                terms = terms.takeIf { it.isNotBlank() }
            )
            if (fHandle == 0L) {
                throw IllegalStateException("Không thể khởi tạo phiên gỡ băng tinyasr")
            }

            val allWords = mutableListOf<NativeWord>()
            var lastReported = -1f
            fun report(p: Float) {
                val clamped = p.coerceIn(0f, 0.99f)
                if (clamped - lastReported >= 0.02f) {
                    lastReported = clamped
                    onProgress(clamped)
                }
            }

            fun drainReady() {
                while (true) {
                    corCtx.ensureActive()
                    val pieceJson = TinyAsrNative.nativeFileNextJson(fHandle) ?: break
                    val words = runCatching {
                        json.decodeFromString<List<NativeWord>>(pieceJson)
                    }.getOrDefault(emptyList())
                    if (words.isNotEmpty()) {
                        allWords.addAll(words)
                    }
                }
            }

            try {
                val durationMs = AudioPcmDecoder.decodeTo16kMono(audioFile) { chunk, hint ->
                    corCtx.ensureActive()
                    TinyAsrNative.nativeFilePush(fHandle, chunk, chunk.size)
                    drainReady()
                    val nativeProgress = TinyAsrNative.nativeFileProgress(fHandle)
                    report(maxOf(nativeProgress * 0.95f, hint * 0.4f))
                }

                corCtx.ensureActive()
                TinyAsrNative.nativeFileFinish(fHandle)
                drainReady()
                onProgress(1f)

                val segments = buildSegments(allWords)
                val fullText = segments.joinToString("\n\n") { it.text }
                val finalDuration = if (durationMs > 0L) durationMs else {
                    ((allWords.lastOrNull()?.end ?: 0f) * 1000f).toLong()
                }
                TranscriptionResult(
                    fullText = fullText,
                    segments = segments,
                    durationMs = finalDuration
                )
            } finally {
                TinyAsrNative.nativeFileFree(fHandle)
            }
        }
    }

    suspend fun release() = withContext(sttDispatcher) {
        mutex.withLock {
            val h = modelsHandle
            if (h != 0L) {
                modelsHandle = 0L
                TinyAsrNative.nativeFreeModels(h)
            }
        }
    }

    companion object {
        /**
         * Groups tinyasr word tokens (including `tinypar` `\n` / `\n\n` breaks) into readable
         * left-aligned paragraphs with start/end timestamps.
         */
        fun buildSegments(words: List<NativeWord>): List<TranscriptSegment> {
            if (words.isEmpty()) return emptyList()
            val segments = mutableListOf<TranscriptSegment>()
            val sb = StringBuilder()
            var segStart = words.first().start
            var segEnd = words.first().end

            fun flush() {
                val txt = sb.toString().trim()
                if (txt.isNotEmpty()) {
                    segments.add(
                        TranscriptSegment(
                            startSec = segStart.coerceAtLeast(0f),
                            endSec = maxOf(segStart, segEnd),
                            text = txt
                        )
                    )
                }
                sb.clear()
            }

            for (w in words) {
                val t = w.text
                if (t.contains("\n\n")) {
                    val parts = t.split("\n\n")
                    if (parts.first().isNotEmpty()) {
                        if (sb.isNotEmpty() && !w.join && !sb.endsWith("\n")) sb.append(' ')
                        sb.append(parts.first())
                        segEnd = w.end
                    }
                    flush()
                    val tail = parts.drop(1).joinToString("\n\n").trimStart('\n')
                    if (tail.isNotEmpty()) {
                        segStart = w.start
                        segEnd = w.end
                        sb.append(tail)
                    } else {
                        segStart = w.end
                        segEnd = w.end
                    }
                    continue
                }
                if (t == "\n") {
                    if (sb.isNotEmpty() && !sb.endsWith("\n")) {
                        sb.append('\n')
                    }
                    segEnd = w.end
                    continue
                }
                if (sb.isEmpty()) {
                    segStart = w.start
                } else if (!w.join && !sb.endsWith('\n') && !t.startsWith('\n')) {
                    sb.append(' ')
                }
                sb.append(t)
                segEnd = w.end
            }
            flush()
            return segments
        }
    }
}
