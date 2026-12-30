package com.tqd.tinyasrmeeting

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tqd.tinyasrmeeting.data.db.DocumentStatus
import com.tqd.tinyasrmeeting.data.db.MeetingDocumentEntity
import com.tqd.tinyasrmeeting.data.db.MeetingEntity
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.data.db.RewriteTemplate
import com.tqd.tinyasrmeeting.data.db.TranscriptSegment
import com.tqd.tinyasrmeeting.data.export.DocumentShareHelper
import com.tqd.tinyasrmeeting.data.export.DocxExporter
import com.tqd.tinyasrmeeting.data.export.TranscriptMarkdownFormatter
import com.tqd.tinyasrmeeting.data.llm.MeetingRewriteInput
import com.tqd.tinyasrmeeting.data.llm.RewriteResult
import com.tqd.tinyasrmeeting.data.update.UpdateManifest
import com.tqd.tinyasrmeeting.data.update.UpdateUiState
import com.tqd.tinyasrmeeting.service.RecordingForegroundService
import com.tqd.tinyasrmeeting.ui.screens.HomeMeetingsScreen
import com.tqd.tinyasrmeeting.ui.screens.MeetingDetailScreen
import com.tqd.tinyasrmeeting.ui.screens.SettingsScreen
import com.tqd.tinyasrmeeting.ui.theme.SoHopAppTheme
import com.tqd.tinyasrmeeting.worker.TranscribeWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SoHopApp
        val dao = app.database.meetingDao()

        setContent {
            val settings by app.settingsStore.settings.collectAsState()
            val meetings by dao.observeMeetings().collectAsState(initial = emptyList())
            val allDocs by dao.observeAllDocuments().collectAsState(initial = emptyList())
            val docsByMeeting = remember(allDocs) { allDocs.groupBy { it.meetingId } }
            val recordingState by RecordingForegroundService.state.collectAsState()
            val updateState by app.updateManager.state.collectAsState()
            val navController = rememberNavController()
            val scope = rememberCoroutineScope()
            val segmentsJson = remember { Json { ignoreUnknownKeys = true } }
            var lastAutoLaunchedApkPath by rememberSaveable { mutableStateOf<String?>(null) }

            fun triggerApkInstall(manifest: UpdateManifest, apkFile: File) {
                if (!packageManager.canRequestPackageInstalls()) {
                    app.updateManager.markNeedsInstallPermission(manifest, apkFile)
                    runCatching {
                        startActivity(app.updateManager.buildUnknownSourcesSettingsIntent(this@MainActivity))
                    }.onFailure {
                        Toast.makeText(
                            this@MainActivity,
                            "Hãy bật quyền Cài đặt ứng dụng không xác định cho Sổ Họp trong Cài đặt hệ thống.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return
                }
                lastAutoLaunchedApkPath = apkFile.absolutePath
                runCatching {
                    startActivity(app.updateManager.buildInstallIntent(this@MainActivity, apkFile))
                }.onFailure { err ->
                    app.updateManager.markError(
                        err.message ?: "Không thể mở trình cài đặt APK.",
                        manifest
                    )
                }
            }

            LaunchedEffect(Unit) {
                app.updateManager.checkForUpdate(silent = true)
            }

            LaunchedEffect(updateState) {
                val ready = updateState as? UpdateUiState.ReadyToInstall ?: return@LaunchedEffect
                if (lastAutoLaunchedApkPath != ready.apkFile.absolutePath) {
                    triggerApkInstall(ready.manifest, ready.apkFile)
                }
            }

            var pendingRecordContext by remember { mutableStateOf<Triple<String, String, String>?>(null) }
            var pendingImportContext by remember { mutableStateOf<Triple<String, String, String>?>(null) }
            var pendingExportContent by remember { mutableStateOf<Pair<String, String>?>(null) }
            var batteryDismissed by remember { mutableStateOf(false) }

            val powerManager = remember { getSystemService(POWER_SERVICE) as PowerManager }
            val needsBatteryNotice = !batteryDismissed &&
                !powerManager.isIgnoringBatteryOptimizations(packageName) &&
                meetings.isNotEmpty()

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { grants ->
                val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val pending = pendingRecordContext
                pendingRecordContext = null
                if (micGranted && pending != null) {
                    val intent = RecordingForegroundService.startIntent(this, pending.first, pending.second, pending.third)
                    ContextCompat.startForegroundService(this, intent)
                } else if (!micGranted) {
                    Toast.makeText(this, "Cần cấp quyền Micro để ghi âm cuộc họp.", Toast.LENGTH_LONG).show()
                }
            }

            val importAudioLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                val ctx = pendingImportContext ?: Triple("", "", "")
                pendingImportContext = null
                if (uri != null) {
                    scope.launch {
                        val importedId = importAudioFile(uri, ctx.first, ctx.second, ctx.third, dao)
                        if (importedId != null) {
                            TranscribeWorker.enqueue(this@MainActivity, importedId)
                            navController.navigate("detail/$importedId")
                        } else {
                            Toast.makeText(this@MainActivity, "Không thể nhập tệp âm thanh này.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }

            val createMdLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument(DocumentShareHelper.MIME_MARKDOWN)
            ) { uri: Uri? ->
                val data = pendingExportContent
                pendingExportContent = null
                if (uri != null && data != null) {
                    scope.launch(Dispatchers.IO) {
                        val ok = runCatching {
                            val stream = contentResolver.openOutputStream(uri)
                                ?: throw java.io.IOException("Không mở được luồng ghi tệp")
                            stream.use { it.write(data.second.toByteArray(Charsets.UTF_8)) }
                        }.isSuccess
                        withContext(Dispatchers.Main) {
                            val msg = if (ok) "Đã xuất tệp .md" else "Không thể ghi tệp .md. Vui lòng thử lại."
                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            val createDocxLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument(DocumentShareHelper.MIME_DOCX)
            ) { uri: Uri? ->
                val data = pendingExportContent
                pendingExportContent = null
                if (uri != null && data != null) {
                    scope.launch(Dispatchers.IO) {
                        val ok = runCatching {
                            val stream = contentResolver.openOutputStream(uri)
                                ?: throw java.io.IOException("Không mở được luồng ghi tệp")
                            stream.use { out ->
                                DocxExporter.exportToStream(data.first, data.second, out)
                            }
                        }.isSuccess
                        withContext(Dispatchers.Main) {
                            val msg = if (ok) "Đã xuất tệp .docx" else "Không thể ghi tệp .docx. Vui lòng thử lại."
                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            SoHopAppTheme(
                themeMode = settings.themeMode,
                glassStyle = settings.glassStyle
            ) {
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeMeetingsScreen(
                            meetings = meetings,
                            docsByMeeting = docsByMeeting,
                            recordingState = recordingState,
                            apiSettings = settings,
                            updateState = updateState,
                            onStartUpdate = { manifest ->
                                lastAutoLaunchedApkPath = null
                                scope.launch { app.updateManager.downloadUpdate(manifest, cacheDir) }
                            },
                            onInstallReadyUpdate = { manifest, apkFile ->
                                triggerApkInstall(manifest, apkFile)
                            },
                            onRequestInstallPermission = {
                                val needs = updateState as? UpdateUiState.NeedsInstallPermission
                                if (needs != null) {
                                    triggerApkInstall(needs.manifest, needs.apkFile)
                                } else {
                                    runCatching {
                                        startActivity(app.updateManager.buildUnknownSourcesSettingsIntent(this@MainActivity))
                                    }
                                }
                            },
                            onDismissUpdate = { app.updateManager.dismiss() },
                            onStartRecording = { title, participants, terms ->
                                val perms = buildList {
                                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                        add(Manifest.permission.RECORD_AUDIO)
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                                if (perms.isEmpty()) {
                                    val intent = RecordingForegroundService.startIntent(this@MainActivity, title, participants, terms)
                                    ContextCompat.startForegroundService(this@MainActivity, intent)
                                } else {
                                    pendingRecordContext = Triple(title, participants, terms)
                                    permissionLauncher.launch(perms.toTypedArray())
                                }
                            },
                            onStopRecording = {
                                startService(RecordingForegroundService.stopIntent(this@MainActivity))
                            },
                            onImportAudio = { title, participants, terms ->
                                pendingImportContext = Triple(title, participants, terms)
                                importAudioLauncher.launch(arrayOf("audio/*"))
                            },
                            onOpenMeeting = { id -> navController.navigate("detail/$id") },
                            onQuickExportMarkdown = { meeting ->
                                val segments = runCatching {
                                    segmentsJson.decodeFromString<List<TranscriptSegment>>(meeting.transcriptSegmentsJson)
                                }.getOrDefault(emptyList())
                                val markdown = TranscriptMarkdownFormatter.format(meeting, segments)
                                pendingExportContent = meeting.title to markdown
                                createMdLauncher.launch("${DocumentShareHelper.safeFileBaseName(meeting.title, "go-bang")}.md")
                            },
                            onDeleteMeeting = { meeting ->
                                scope.launch(Dispatchers.IO) {
                                    runCatching { File(meeting.audioPath).delete() }
                                    dao.deleteDocumentsForMeeting(meeting.id)
                                    dao.deleteMeeting(meeting.id)
                                }
                            },
                            onOpenSettings = { navController.navigate("settings") },
                            batteryNoticeVisible = needsBatteryNotice,
                            onDismissBatteryNotice = { batteryDismissed = true },
                            onOpenBatterySettings = {
                                batteryDismissed = true
                                runCatching {
                                    startActivity(
                                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:$packageName")
                                        }
                                    )
                                }.onFailure {
                                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            }
                        )
                    }

                    composable("detail/{meetingId}") { entry ->
                        val meetingId = entry.arguments?.getString("meetingId") ?: return@composable
                        val meeting = meetings.find { it.id == meetingId }
                        val docs = docsByMeeting[meetingId].orEmpty()
                        var isRewriting by remember { mutableStateOf(false) }

                        LaunchedEffect(meeting) {
                            if (meeting == null) {
                                navController.popBackStack()
                            }
                        }

                        if (meeting != null) {
                            MeetingDetailScreen(
                                meeting = meeting,
                                documents = docs,
                                apiSettings = settings,
                                isRewriting = isRewriting,
                                onBack = { navController.popBackStack() },
                                onOpenSettings = { navController.navigate("settings") },
                                onUpdateContext = { t, p, k ->
                                    scope.launch(Dispatchers.IO) {
                                        dao.updateMeetingContext(meetingId, t, p, k)
                                    }
                                },
                                onRetranscribe = {
                                    if (!File(meeting.audioPath).exists()) {
                                        Toast.makeText(this@MainActivity, "Tệp âm thanh gốc đã được xóa.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        TranscribeWorker.enqueue(this@MainActivity, meetingId)
                                    }
                                },
                                onRewrite = { template: RewriteTemplate ->
                                    if (isRewriting) return@MeetingDetailScreen
                                    isRewriting = true
                                    scope.launch {
                                        try {
                                            val input = MeetingRewriteInput(
                                                title = meeting.title,
                                                participants = meeting.participants,
                                                terms = meeting.terms,
                                                meetingDateLabel = formatDate(meeting.createdAtMs),
                                                durationLabel = RecordingForegroundService.formatElapsed(meeting.durationMs),
                                                transcriptText = meeting.transcriptText,
                                                template = template,
                                                meetingId = meeting.id
                                            )
                                            val result = app.documentRewriter.rewrite(input, app.settingsStore.load())
                                            val docId = "${meeting.id}_${template.name}"
                                            val existing = dao.getDocument(meeting.id, template)
                                            val now = System.currentTimeMillis()
                                            val doc = when (result) {
                                                is RewriteResult.Success -> MeetingDocumentEntity(
                                                    id = docId,
                                                    meetingId = meeting.id,
                                                    template = template,
                                                    contentMarkdown = result.markdown,
                                                    status = DocumentStatus.READY,
                                                    modelUsed = result.modelUsed,
                                                    updatedAtMs = now
                                                )
                                                is RewriteResult.OfflineFailure -> {
                                                    if (existing != null && existing.status == DocumentStatus.READY) {
                                                        withContext(Dispatchers.Main) {
                                                            Toast.makeText(
                                                                this@MainActivity,
                                                                "Mất mạng — đang giữ nguyên bản văn bản trước đó.",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                        null
                                                    } else {
                                                        MeetingDocumentEntity(
                                                            id = docId,
                                                            meetingId = meeting.id,
                                                            template = template,
                                                            contentMarkdown = existing?.contentMarkdown.orEmpty(),
                                                            modelUsed = existing?.modelUsed.orEmpty(),
                                                            status = DocumentStatus.PENDING_NETWORK,
                                                            errorMessage = result.message,
                                                            updatedAtMs = now
                                                        )
                                                    }
                                                }
                                                is RewriteResult.ApiFailure -> {
                                                    if (existing != null && existing.status == DocumentStatus.READY) {
                                                        withContext(Dispatchers.Main) {
                                                            Toast.makeText(
                                                                this@MainActivity,
                                                                "${result.message} — đang giữ nguyên bản trước đó.",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                        null
                                                    } else {
                                                        MeetingDocumentEntity(
                                                            id = docId,
                                                            meetingId = meeting.id,
                                                            template = template,
                                                            contentMarkdown = existing?.contentMarkdown.orEmpty(),
                                                            modelUsed = existing?.modelUsed.orEmpty(),
                                                            status = DocumentStatus.ERROR,
                                                            errorMessage = result.message,
                                                            updatedAtMs = now
                                                        )
                                                    }
                                                }
                                            }
                                            if (doc != null) {
                                                dao.upsertDocument(doc)
                                            }
                                        } finally {
                                            isRewriting = false
                                        }
                                    }
                                },
                                onCopy = { label, text ->
                                    DocumentShareHelper.copyToClipboard(this@MainActivity, label, text)
                                    Toast.makeText(this@MainActivity, "Đã sao chép văn bản", Toast.LENGTH_SHORT).show()
                                },
                                onShareText = { title, text ->
                                    DocumentShareHelper.sharePlainText(this@MainActivity, title, text)
                                },
                                onExportMarkdown = { title, suffix, markdown ->
                                    pendingExportContent = title to markdown
                                    createMdLauncher.launch("${DocumentShareHelper.safeFileBaseName(title, suffix)}.md")
                                },
                                onExportDocx = { title, suffix, markdown ->
                                    pendingExportContent = title to markdown
                                    createDocxLauncher.launch("${DocumentShareHelper.safeFileBaseName(title, suffix)}.docx")
                                }
                            )
                        }
                    }

                    composable("settings") {
                        SettingsScreen(
                            initialSettings = settings,
                            loadKeyForProvider = { id -> app.settingsStore.loadKeyForProvider(id) },
                            onBack = { navController.popBackStack() },
                            onSave = { app.settingsStore.save(it) },
                            onSaveThemeMode = { app.settingsStore.saveThemeMode(it) },
                            onSaveGlassStyle = { app.settingsStore.saveGlassStyle(it) },
                            onSaveDeleteAudio = { app.settingsStore.saveDeleteAudio(it) },
                            onTestConnection = { draft -> app.documentRewriter.testConnection(draft) },
                            updateState = updateState,
                            onCheckUpdate = {
                                scope.launch { app.updateManager.checkForUpdate(silent = false) }
                            },
                            onStartUpdate = { manifest ->
                                lastAutoLaunchedApkPath = null
                                scope.launch { app.updateManager.downloadUpdate(manifest, cacheDir) }
                            },
                            onInstallReadyUpdate = { manifest, apkFile ->
                                triggerApkInstall(manifest, apkFile)
                            },
                            onRequestInstallPermission = {
                                val needs = updateState as? UpdateUiState.NeedsInstallPermission
                                if (needs != null) {
                                    triggerApkInstall(needs.manifest, needs.apkFile)
                                } else {
                                    runCatching {
                                        startActivity(app.updateManager.buildUnknownSourcesSettingsIntent(this@MainActivity))
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as SoHopApp
        val needs = app.updateManager.state.value as? UpdateUiState.NeedsInstallPermission ?: return
        if (packageManager.canRequestPackageInstalls()) {
            app.updateManager.markReadyToInstall(needs.manifest, needs.apkFile)
        }
    }

    private suspend fun importAudioFile(
        uri: Uri,
        rawTitle: String,
        participants: String,
        terms: String,
        dao: com.tqd.tinyasrmeeting.data.db.MeetingDao
    ): String? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri) ?: "imported_audio.m4a"
        val ext = displayName.substringAfterLast('.', "m4a").lowercase().takeIf { it.length in 2..5 } ?: "m4a"
        val id = UUID.randomUUID().toString()
        val meetingsDir = File(filesDir, "meetings").apply { mkdirs() }
        val dst = File(meetingsDir, "$id.$ext")

        val copied = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                dst.outputStream().use { output -> input.copyTo(output) }
            } ?: return@runCatching false
            dst.exists() && dst.length() > 0L
        }.getOrDefault(false)
        if (!copied) {
            dst.delete()
            return@withContext null
        }

        val title = rawTitle.trim().ifBlank { displayName.substringBeforeLast('.').ifBlank { "Tệp ghi âm nhập" } }
        dao.upsertMeeting(
            MeetingEntity(
                id = id,
                title = title,
                participants = participants.trim(),
                terms = terms.trim(),
                audioPath = dst.absolutePath,
                createdAtMs = System.currentTimeMillis(),
                status = MeetingStatus.TRANSCRIBING,
                progress = 0.01f
            )
        )
        id
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun formatDate(epochMs: Long): String {
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(epochMs))
    }
}
