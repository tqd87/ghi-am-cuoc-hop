package com.tqd.tinyasrmeeting

import android.app.Application
import com.tqd.tinyasrmeeting.data.audio.PcmWavWriter
import com.tqd.tinyasrmeeting.data.db.MeetingDatabase
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.data.llm.DocumentRewriter
import com.tqd.tinyasrmeeting.data.llm.OpenAiCompatibleRewriter
import com.tqd.tinyasrmeeting.data.stt.TinyAsrEngine
import com.tqd.tinyasrmeeting.data.update.AppUpdateManager
import com.tqd.tinyasrmeeting.worker.TranscribeWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class SoHopApp : Application() {
    val database: MeetingDatabase by lazy { MeetingDatabase.getInstance(this) }
    val settingsStore: ApiSettingsStore by lazy { ApiSettingsStore(this) }
    val tinyAsrEngine: TinyAsrEngine by lazy { TinyAsrEngine(this) }
    val documentRewriter: DocumentRewriter by lazy { OpenAiCompatibleRewriter() }
    val updateManager: AppUpdateManager by lazy { AppUpdateManager() }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { updateManager.cleanupStaleApks(cacheDir) }
        recoverInterruptedRecordings()
    }

    /**
     * Checks for meetings left in `RECORDING` state after an unexpected process kill
     * and recovers any flushed PCM audio into a valid WAV before queueing transcription.
     */
    private fun recoverInterruptedRecordings() {
        appScope.launch {
            val dao = database.meetingDao()
            val orphans = dao.getRecordingMeetings()
            for (m in orphans) {
                val src = File(m.audioPath)
                val wav = File(src.parentFile, "${m.id}.wav")
                val existingWavInfo = PcmWavWriter.parseWavInfo(wav)
                val durationMs = when {
                    existingWavInfo != null && existingWavInfo.dataSize >= PcmWavWriter.BYTES_PER_SECOND / 2 -> {
                        // Already finalized to WAV before process died; adopt WAV and clean leftover PCM.
                        runCatching { if (src.exists() && src.absolutePath != wav.absolutePath) src.delete() }
                        val byteRate = existingWavInfo.sampleRate.toLong() * existingWavInfo.channels * (existingWavInfo.bitsPerSample / 8)
                        if (byteRate > 0) (existingWavInfo.dataSize * 1000L) / byteRate else 0L
                    }
                    src.extension.equals("pcm", ignoreCase = true) -> {
                        runCatching { PcmWavWriter.recoverOrphanPcmIfNeeded(src, wav) }.getOrNull()
                    }
                    else -> null
                }
                if (durationMs != null && durationMs > 0L) {
                    dao.upsertMeeting(
                        m.copy(
                            audioPath = wav.absolutePath,
                            durationMs = durationMs,
                            status = MeetingStatus.TRANSCRIBING,
                            progress = 0.01f,
                            recoveredFromCrash = true,
                            errorMessage = null
                        )
                    )
                    TranscribeWorker.enqueue(this@SoHopApp, m.id)
                } else {
                    dao.updateMeetingStatus(
                        m.id,
                        MeetingStatus.FAILED,
                        0f,
                        "Phiên ghi âm trước bị gián đoạn trước khi kịp lưu dữ liệu."
                    )
                }
            }
        }
    }
}
