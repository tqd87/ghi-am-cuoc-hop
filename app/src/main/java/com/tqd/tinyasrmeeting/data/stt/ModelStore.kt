package com.tqd.tinyasrmeeting.data.stt

import android.content.Context
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Copies bundled tinyasr models once from `assets/models/` into `filesDir/models/`
 * atomically via `.tmp` rename so `tinyasr_load_file` streams tensors straight from disk.
 *
 * Note: `aapt2` automatically decompresses source `*.gz` files placed in `app/src/main/assets/models/`
 * and strips the `.gz` extension inside the packaged APK, so runtime asset names are
 * `models/vi.tzf`, `models/silero_vad.onnx`, and `models/tinypar.tpar`.
 */
class ModelStore(private val context: Context) {
    data class ModelPaths(
        val asrPath: File,
        val vadPath: File,
        val paraPath: File
    )

    private val modelDir: File
        get() = File(context.filesDir, "models").apply { mkdirs() }

    fun ensureExtracted(onProgress: ((String) -> Unit)? = null): ModelPaths {
        val asr = copyIfMissing("models/vi.tzf", "vi.tzf", MIN_ASR_BYTES, onProgress)
        val vad = copyIfMissing("models/silero_vad.onnx", "silero_vad.onnx", MIN_VAD_BYTES, onProgress)
        val para = copyIfMissing("models/tinypar.tpar", "tinypar.tpar", MIN_PARA_BYTES, onProgress)
        return ModelPaths(asrPath = asr, vadPath = vad, paraPath = para)
    }

    private fun copyIfMissing(
        assetPath: String,
        targetName: String,
        minExpectedBytes: Long,
        onProgress: ((String) -> Unit)?
    ): File {
        val outFile = File(modelDir, targetName)
        if (outFile.exists() && outFile.length() >= minExpectedBytes) {
            return outFile
        }
        onProgress?.invoke("Đang chuẩn bị mô hình $targetName...")
        val tmpFile = File(modelDir, "$targetName.tmp")
        if (tmpFile.exists()) tmpFile.delete()

        context.assets.open(assetPath).use { input ->
            BufferedOutputStream(FileOutputStream(tmpFile), 64 * 1024).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
                out.flush()
            }
        }
        if (tmpFile.length() < minExpectedBytes) {
            tmpFile.delete()
            throw IllegalStateException("Tệp mô hình $targetName không đầy đủ.")
        }
        if (outFile.exists()) outFile.delete()
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
        }
        return outFile
    }

    companion object {
        private const val MIN_ASR_BYTES = 10_000_000L
        private const val MIN_VAD_BYTES = 500_000L
        private const val MIN_PARA_BYTES = 100_000L
    }
}
