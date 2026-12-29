package com.tqd.tinyasrmeeting.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.tqd.tinyasrmeeting.MainActivity
import com.tqd.tinyasrmeeting.R
import com.tqd.tinyasrmeeting.data.audio.PcmWavWriter
import com.tqd.tinyasrmeeting.data.db.MeetingDatabase
import com.tqd.tinyasrmeeting.data.db.MeetingEntity
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.worker.TranscribeWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt

data class RecordingState(
    val isRecording: Boolean = false,
    val meetingId: String? = null,
    val title: String = "",
    val elapsedMs: Long = 0L,
    val level: Float = 0f,
    val error: String? = null
)

/**
 * Battery-light foreground recording service writing 16 kHz mono PCM16 directly to disk
 * inside a `microphone` ForegroundService with a `PARTIAL_WAKE_LOCK`.
 * Finalizes to `.wav` on stop and recovers cleanly on crash/kill via `PcmWavWriter`.
 */
class RecordingForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeMeetingId: String? = null
    private var activePcmFile: File? = null
    private var activeWavFile: File? = null
    private var startRealtimeMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (_state.value.isRecording) return START_STICKY
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().trim()
                val participants = intent.getStringExtra(EXTRA_PARTICIPANTS).orEmpty().trim()
                val terms = intent.getStringExtra(EXTRA_TERMS).orEmpty().trim()
                startRecording(title, participants, terms)
            }
            ACTION_STOP -> {
                stopAndFinalize()
            }
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startRecording(rawTitle: String, participants: String, terms: String) {
        val meetingId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val title = rawTitle.ifBlank { defaultMeetingTitle(now) }
        val meetingsDir = File(filesDir, "meetings").apply { mkdirs() }
        val pcmFile = File(meetingsDir, "$meetingId.pcm")
        val wavFile = File(meetingsDir, "$meetingId.wav")

        activeMeetingId = meetingId
        activePcmFile = pcmFile
        activeWavFile = wavFile
        startRealtimeMs = SystemClock.elapsedRealtime()

        val notif = buildNotification(title, 0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        acquireWakeLock()
        _state.value = RecordingState(
            isRecording = true,
            meetingId = meetingId,
            title = title,
            elapsedMs = 0L,
            level = 0f,
            error = null
        )

        captureJob = scope.launch {
            val dao = MeetingDatabase.getInstance(applicationContext).meetingDao()
            dao.upsertMeeting(
                MeetingEntity(
                    id = meetingId,
                    title = title,
                    participants = participants,
                    terms = terms,
                    audioPath = pcmFile.absolutePath,
                    createdAtMs = now,
                    status = MeetingStatus.RECORDING
                )
            )

            val minBuf = AudioRecord.getMinBufferSize(
                PcmWavWriter.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(PcmWavWriter.BYTES_PER_SECOND / 4)
            val bufferSize = maxOf(minBuf * 2, PcmWavWriter.BYTES_PER_SECOND / 2)

            val recorder = createAudioRecord(bufferSize)
            if (recorder == null) {
                dao.updateMeetingStatus(meetingId, MeetingStatus.FAILED, 0f, "Không thể mở micro trên thiết bị.")
                _state.value = RecordingState(error = "Không thể mở micro trên thiết bị.")
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            val readBuf = ByteArray(4096)
            var bytesWritten = 0L
            var lastFlushMs = 0L
            var lastNotifMs = 0L

            try {
                BufferedOutputStream(FileOutputStream(pcmFile), 32 * 1024).use { out ->
                    recorder.startRecording()
                    while (isActive && _state.value.isRecording) {
                        val n = recorder.read(readBuf, 0, readBuf.size)
                        if (n > 0) {
                            val aligned = (n / 2) * 2
                            if (aligned > 0) {
                                out.write(readBuf, 0, aligned)
                                bytesWritten += aligned
                                val elapsed = SystemClock.elapsedRealtime() - startRealtimeMs
                                val level = computeRmsLevel(readBuf, aligned)
                                _state.value = _state.value.copy(
                                    elapsedMs = elapsed,
                                    level = level
                                )
                                if (elapsed - lastFlushMs >= 1000L) {
                                    out.flush()
                                    lastFlushMs = elapsed
                                }
                                if (elapsed - lastNotifMs >= 1000L) {
                                    updateNotification(title, elapsed)
                                    lastNotifMs = elapsed
                                }
                            }
                        }
                    }
                    out.flush()
                }
            } catch (t: Throwable) {
                _state.value = _state.value.copy(error = "Lỗi ghi âm: ${t.message}")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                finalizeFileAndEnqueue(meetingId, pcmFile, wavFile, bytesWritten)
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferSize: Int): AudioRecord? {
        val sources = listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
        for (src in sources) {
            val candidate = runCatching {
                AudioRecord(
                    src,
                    PcmWavWriter.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }

    private fun stopAndFinalize() {
        if (!_state.value.isRecording) {
            stopSelf()
            return
        }
        _state.value = _state.value.copy(isRecording = false)
    }

    private suspend fun finalizeFileAndEnqueue(
        meetingId: String,
        pcmFile: File,
        wavFile: File,
        bytesWritten: Long
    ) {
        val dao = MeetingDatabase.getInstance(applicationContext).meetingDao()
        if (!pcmFile.exists() || pcmFile.length() < PcmWavWriter.BYTES_PER_SECOND / 2) {
            pcmFile.delete()
            dao.updateMeetingStatus(meetingId, MeetingStatus.FAILED, 0f, "Bản ghi âm quá ngắn (dưới 0,5 giây).")
            _state.value = RecordingState(error = "Bản ghi âm quá ngắn.")
            return
        }
        val durationMs = runCatching {
            PcmWavWriter.finalizePcmToWav(pcmFile, wavFile, deleteSourcePcm = true)
        }.getOrElse {
            dao.updateMeetingStatus(meetingId, MeetingStatus.FAILED, 0f, "Lỗi đóng gói tệp âm thanh: ${it.message}")
            _state.value = RecordingState(error = "Lỗi lưu tệp âm thanh.")
            return
        }

        val current = dao.getMeeting(meetingId)
        if (current != null) {
            dao.upsertMeeting(
                current.copy(
                    audioPath = wavFile.absolutePath,
                    durationMs = maxOf(durationMs, PcmWavWriter.durationMsForPcmBytes(bytesWritten)),
                    status = MeetingStatus.TRANSCRIBING,
                    progress = 0.01f,
                    errorMessage = null
                )
            )
        }
        TranscribeWorker.enqueue(applicationContext, meetingId)
        _state.value = RecordingState()
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sohop:recording")
        wl.setReferenceCounted(false)
        wl.acquire(4 * 60 * 60 * 1000L) // max 4 hours safety timeout
        wakeLock = wl
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_recording),
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(title: String, elapsedMs: Long): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPi = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, RecordingForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_sohop)
            .setContentTitle("Đang ghi âm: $title")
            .setContentText("Thời lượng ${formatElapsed(elapsedMs)}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi)
            .addAction(0, "Dừng & gỡ băng", stopPi)
            .build()
    }

    private fun updateNotification(title: String, elapsedMs: Long) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(title, elapsedMs))
    }

    override fun onDestroy() {
        _state.value = _state.value.copy(isRecording = false)
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "sohop_recording"
        const val NOTIF_ID = 1001
        const val ACTION_START = "com.tqd.tinyasrmeeting.action.START_RECORDING"
        const val ACTION_STOP = "com.tqd.tinyasrmeeting.action.STOP_RECORDING"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_PARTICIPANTS = "extra_participants"
        const val EXTRA_TERMS = "extra_terms"

        private val _state = MutableStateFlow(RecordingState())
        val state: StateFlow<RecordingState> = _state.asStateFlow()

        fun startIntent(context: Context, title: String, participants: String, terms: String): Intent {
            return Intent(context, RecordingForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PARTICIPANTS, participants)
                putExtra(EXTRA_TERMS, terms)
            }
        }

        fun stopIntent(context: Context): Intent {
            return Intent(context, RecordingForegroundService::class.java).apply {
                action = ACTION_STOP
            }
        }

        fun formatElapsed(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val h = totalSec / 3600L
            val m = (totalSec % 3600L) / 60L
            val s = totalSec % 60L
            return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
        }

        private fun defaultMeetingTitle(epochMs: Long): String {
            val fmt = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale("vi", "VN"))
            return "Cuộc họp ${fmt.format(java.util.Date(epochMs))}"
        }

        private fun computeRmsLevel(bytes: ByteArray, length: Int): Float {
            var sumSq = 0.0
            val samples = length / 2
            if (samples == 0) return 0f
            var i = 0
            while (i + 1 < length) {
                val lo = bytes[i].toInt() and 0xFF
                val hi = bytes[i + 1].toInt()
                val s = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
                sumSq += s * s
                i += 2
            }
            val rms = sqrt(sumSq / samples).toFloat()
            return abs(rms * 3.5f).coerceIn(0f, 1f)
        }
    }
}
