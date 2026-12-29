package com.tqd.tinyasrmeeting

import android.app.Application
import com.tqd.tinyasrmeeting.data.audio.PcmWavWriter
import com.tqd.tinyasrmeeting.data.db.MeetingDatabase
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.data.llm.DocumentRewriter
import com.tqd.tinyasrmeeting.data.llm.OpenAiCompatibleRewriter
import com.tqd.tinyasrmeeting.data.stt.TinyAsrEngine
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
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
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
                if (!src.extension.equals("pcm", ignoreCase = true)) continue
                val wav = File(src.parentFile, "${m.id}.wav")
                val durationMs = runCatching {
                    PcmWavWriter.recoverOrphanPcmIfNeeded(src, wav)
                }.getOrNull()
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
