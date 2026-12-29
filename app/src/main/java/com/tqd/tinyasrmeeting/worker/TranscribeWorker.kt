package com.tqd.tinyasrmeeting.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.tqd.tinyasrmeeting.R
import com.tqd.tinyasrmeeting.SoHopApp
import com.tqd.tinyasrmeeting.data.db.MeetingDatabase
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Background worker running `tinyasr_file` (`beam=4`) offline in foreground DATA_SYNC mode.
 * Reports progress from `tinyasr_file_progress` and preserves raw audio on any failure.
 */
class TranscribeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun doWork(): Result {
        val meetingId = inputData.getString(KEY_MEETING_ID) ?: return Result.failure()
        val app = applicationContext as SoHopApp
        val dao = MeetingDatabase.getInstance(applicationContext).meetingDao()
        val meeting = dao.getMeeting(meetingId) ?: return Result.failure()
        val audioFile = File(meeting.audioPath)
        if (!audioFile.exists()) {
            dao.updateMeetingStatus(
                meetingId,
                MeetingStatus.FAILED,
                0f,
                "Không tìm thấy tệp âm thanh gốc."
            )
            return Result.failure()
        }

        ensureChannel()
        try {
            setForeground(createForegroundInfo(meeting.title, 0))
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // WorkManager on Android 12+ may disallow foreground promotion from background; continue safely.
        }
        dao.updateMeetingStatus(meetingId, MeetingStatus.TRANSCRIBING, 0.02f, null)

        val progressScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return try {
            var lastDbProgress = 0f
            val res = app.tinyAsrEngine.transcribeAudioFile(
                audioFile = audioFile,
                title = meeting.title,
                participants = meeting.participants,
                terms = meeting.terms,
                beam = 4,
                onProgress = { p ->
                    val pct = (p * 100).toInt().coerceIn(0, 99)
                    runCatching { setForegroundAsync(createForegroundInfo(meeting.title, pct)) }
                    if (p - lastDbProgress >= 0.05f) {
                        lastDbProgress = p
                        progressScope.launch {
                            runCatching {
                                dao.updateTranscribingProgress(meetingId, p)
                            }
                        }
                    }
                }
            )
            val segmentsJson = json.encodeToString(res.segments)
            dao.saveTranscript(
                id = meetingId,
                text = res.fullText,
                segmentsJson = segmentsJson,
                durationMs = maxOf(meeting.durationMs, res.durationMs)
            )
            if (app.settingsStore.load().deleteAudioAfterTranscribe && res.fullText.isNotBlank()) {
                runCatching { audioFile.delete() }
            }
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            dao.updateMeetingStatus(
                meetingId,
                MeetingStatus.FAILED,
                0f,
                "Lỗi gỡ băng: ${t.message ?: t.javaClass.simpleName}"
            )
            Result.failure()
        } finally {
            progressScope.cancel()
        }
    }

    private fun ensureChannel() {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    applicationContext.getString(R.string.notif_channel_transcribe),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun createForegroundInfo(title: String, percent: Int): ForegroundInfo {
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_sohop)
            .setContentTitle("Đang gỡ băng ngoại tuyến")
            .setContentText("$title ($percent%)")
            .setProgress(100, percent, percent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIF_ID, notif)
        }
    }

    companion object {
        const val KEY_MEETING_ID = "meeting_id"
        private const val CHANNEL_ID = "sohop_transcribe"
        private const val NOTIF_ID = 1002

        fun enqueue(context: Context, meetingId: String) {
            val req = OneTimeWorkRequestBuilder<TranscribeWorker>()
                .setInputData(workDataOf(KEY_MEETING_ID to meetingId))
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("transcribe_$meetingId", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
