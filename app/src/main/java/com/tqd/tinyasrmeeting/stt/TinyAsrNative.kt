package com.tqd.tinyasrmeeting.stt

/**
 * Direct JNI bridge to `rust/tinyasr-android` (`libtinyasr_android.so`).
 * Package and method names match the exported `Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_*` symbols.
 */
object TinyAsrNative {
    init {
        System.loadLibrary("tinyasr_android")
    }

    external fun nativeVersion(): Int
    external fun nativePinBigCores(): Int
    external fun nativeLoadModels(
        asrPath: String,
        vadPath: String,
        paraPath: String?,
        threads: Int
    ): Long
    external fun nativeFreeModels(modelsHandle: Long)

    external fun nativeFileNew(
        modelsHandle: Long,
        lang: String,
        beam: Int,
        title: String?,
        participants: String?,
        terms: String?
    ): Long
    external fun nativeFilePush(fileHandle: Long, pcm: FloatArray, count: Int)
    external fun nativeFileFinish(fileHandle: Long)
    external fun nativeFileNextJson(fileHandle: Long): String?
    external fun nativeFileProgress(fileHandle: Long): Float
    external fun nativeFilePosition(fileHandle: Long): Float
    external fun nativeFileFree(fileHandle: Long)
}
