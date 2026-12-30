package com.tqd.tinyasrmeeting.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqd.tinyasrmeeting.data.db.DocumentStatus
import com.tqd.tinyasrmeeting.data.db.MeetingDocumentEntity
import com.tqd.tinyasrmeeting.data.db.MeetingEntity
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.data.update.UpdateManifest
import com.tqd.tinyasrmeeting.data.update.UpdateUiState
import com.tqd.tinyasrmeeting.service.RecordingForegroundService
import com.tqd.tinyasrmeeting.service.RecordingState
import com.tqd.tinyasrmeeting.ui.components.AcousticWaveformCanvas
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassCapsuleButton
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassDock
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassIconButton
import com.tqd.tinyasrmeeting.ui.components.MicroBarSignature
import com.tqd.tinyasrmeeting.ui.components.PulsingBeacon
import com.tqd.tinyasrmeeting.ui.components.SpecularCard
import com.tqd.tinyasrmeeting.ui.components.StudioBackdrop
import com.tqd.tinyasrmeeting.ui.components.StudioBrandEmblem
import com.tqd.tinyasrmeeting.ui.components.StudioSectionHeader
import com.tqd.tinyasrmeeting.ui.components.StudioTextField
import com.tqd.tinyasrmeeting.ui.components.TelemetryChip
import com.tqd.tinyasrmeeting.ui.components.VerticalHairline
import com.tqd.tinyasrmeeting.ui.components.ViewfinderStageCard
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10

@Composable
fun HomeMeetingsScreen(
    meetings: List<MeetingEntity>,
    docsByMeeting: Map<String, List<MeetingDocumentEntity>>,
    recordingState: RecordingState,
    apiSettings: ApiSettings,
    updateState: UpdateUiState,
    onStartUpdate: (UpdateManifest) -> Unit,
    onInstallReadyUpdate: (UpdateManifest, File) -> Unit,
    onRequestInstallPermission: () -> Unit,
    onDismissUpdate: () -> Unit,
    onStartRecording: (title: String, participants: String, terms: String) -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: (title: String, participants: String, terms: String) -> Unit,
    onOpenMeeting: (String) -> Unit,
    onQuickExportMarkdown: (MeetingEntity) -> Unit,
    onDeleteMeeting: (MeetingEntity) -> Unit,
    onOpenSettings: () -> Unit,
    batteryNoticeVisible: Boolean,
    onDismissBatteryNotice: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val palette = SoHopTheme.palette
    var contextExpanded by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftParticipants by remember { mutableStateOf("") }
    var draftTerms by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<MeetingEntity?>(null) }

    val hasApiKey = remember(apiSettings) { ApiSettingsStore.isConfigured(apiSettings) }
    val transcribedCount = remember(meetings) {
        meetings.count { it.status == MeetingStatus.TRANSCRIBED }
    }
    val totalDurationMs = remember(meetings) {
        meetings.sumOf { it.durationMs.coerceAtLeast(0L) }
    }
    val filteredMeetings = remember(meetings, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) meetings else {
            meetings.filter {
                it.title.lowercase().contains(q) ||
                    it.participants.lowercase().contains(q) ||
                    it.transcriptText.lowercase().contains(q)
            }
        }
    }

    StudioBackdrop(isRecording = recordingState.isRecording) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Unified Liquid Glass floating header (zero API-key nagging)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DesignTokens.Grid2, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StudioBrandEmblem()
                    Column {
                        Text(
                            text = "Sổ Họp",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "GHI ÂM & .MD NGOẠI TUYẾN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.7.sp
                            ),
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LiquidGlassIconButton(
                    icon = Icons.Outlined.Settings,
                    contentDescription = "Cài đặt",
                    badgeDotColor = if (hasApiKey) palette.successText else null,
                    onClick = onOpenSettings
                )
            }

            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = DesignTokens.Grid2,
                    end = DesignTokens.Grid2,
                    top = 6.dp,
                    bottom = 112.dp + navBarBottom
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
            ) {
                // Auto-update card (ONLY visible when a newer Cloudflare release or active update exists)
                val showHomeUpdateCard = updateState is UpdateUiState.Available ||
                    updateState is UpdateUiState.Downloading ||
                    updateState is UpdateUiState.Verifying ||
                    updateState is UpdateUiState.NeedsInstallPermission ||
                    updateState is UpdateUiState.ReadyToInstall ||
                    (updateState is UpdateUiState.Error && updateState.manifest != null)
                if (showHomeUpdateCard) {
                    item {
                        UpdateStatusCard(
                            updateState = updateState,
                            onStartUpdate = onStartUpdate,
                            onInstallReadyUpdate = onInstallReadyUpdate,
                            onRequestInstallPermission = onRequestInstallPermission,
                            onDismissUpdate = onDismissUpdate
                        )
                    }
                }

                // Hero Acoustic Console — pure offline-first telemetry
                item {
                    HeroAcousticConsole(
                        recordingState = recordingState,
                        meetingsCount = meetings.size,
                        transcribedCount = transcribedCount,
                        totalDurationLabel = formatCompactDuration(totalDurationMs)
                    )
                }

                // Collapsible Pre-meeting Context Card (calm editorial panel)
                item {
                    ContextInputCard(
                        expanded = contextExpanded,
                        onToggle = { contextExpanded = !contextExpanded },
                        title = draftTitle,
                        onTitleChange = { draftTitle = it },
                        participants = draftParticipants,
                        onParticipantsChange = { draftParticipants = it },
                        terms = draftTerms,
                        onTermsChange = { draftTerms = it }
                    )
                }

                if (batteryNoticeVisible) {
                    item {
                        SpecularCard(
                            accentBorderColor = palette.warningText.copy(alpha = 0.45f),
                            containerTopColor = palette.warningContainer,
                            containerBottomColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Grid2),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Giữ ghi âm bền bỉ khi tắt màn hình",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.warningText
                                )
                                Text(
                                    text = "Trên máy Tecno, Samsung, Xiaomi hoặc Oppo, hãy chọn Không hạn chế pin để hệ thống không đóng tiến trình khi họp dài.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.ink
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)) {
                                    TextButton(
                                        onClick = onOpenBatterySettings,
                                        modifier = Modifier
                                            .heightIn(min = DesignTokens.MinTouchTarget)
                                            .widthIn(min = DesignTokens.MinTouchTarget)
                                    ) {
                                        Text(
                                            "Mở cài đặt pin",
                                            color = palette.warningText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    TextButton(
                                        onClick = onDismissBatteryNotice,
                                        modifier = Modifier
                                            .heightIn(min = DesignTokens.MinTouchTarget)
                                            .widthIn(min = DesignTokens.MinTouchTarget)
                                    ) {
                                        Text("Để sau", color = palette.inkSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                if (recordingState.error != null) {
                    item {
                        SpecularCard(
                            accentBorderColor = palette.accentRecord.copy(alpha = 0.55f),
                            containerTopColor = palette.accentContainer,
                            containerBottomColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = recordingState.error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.accentText,
                                modifier = Modifier.padding(DesignTokens.Grid2)
                            )
                        }
                    }
                }

                if (meetings.isNotEmpty()) {
                    item {
                        StudioTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Tìm cuộc họp, người tham dự, nội dung...",
                            asGlassPill = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(DesignTokens.MinTouchTarget)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Xóa tìm kiếm",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else null
                        )
                    }
                }

                item {
                    StudioSectionHeader(
                        title = "PHIÊN HỌP GẦN ĐÂY",
                        trailing = "${filteredMeetings.size} PHIÊN",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (filteredMeetings.isEmpty()) {
                    item {
                        SpecularCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Grid3),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (meetings.isEmpty()) "Chưa có phiên họp nào" else "Không tìm thấy kết quả",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink
                                )
                                Text(
                                    text = if (meetings.isEmpty()) {
                                        "Chạm nút Ghi âm bên dưới để thu trực tiếp qua micro 16 kHz, hoặc Nhập tệp .m4a / .mp3 / .wav để gỡ băng và xuất tệp .md ngoại tuyến."
                                    } else {
                                        "Thử từ khóa khác hoặc xóa bộ lọc tìm kiếm."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(filteredMeetings, key = { it.id }) { meeting ->
                        val docs = docsByMeeting[meeting.id].orEmpty()
                        MeetingStudioCard(
                            meeting = meeting,
                            documents = docs,
                            onClick = { onOpenMeeting(meeting.id) },
                            onQuickExportMarkdown = { onQuickExportMarkdown(meeting) },
                            onDelete = { deleteTarget = meeting }
                        )
                    }
                }
            }
        }

        // Concentric Liquid Glass bottom capture dock
        FloatingStudioDock(
            recordingState = recordingState,
            onStartRecording = { onStartRecording(draftTitle, draftParticipants, draftTerms) },
            onStopRecording = onStopRecording,
            onImportAudio = { onImportAudio(draftTitle, draftParticipants, draftTerms) },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.surfaceTop,
            title = { Text("Xóa cuộc họp?", color = palette.ink) },
            text = {
                Text(
                    "\"${target.title}\" cùng bản gỡ băng và các văn bản đã tạo sẽ bị xóa khỏi máy.",
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMeeting(target)
                        deleteTarget = null
                    },
                    modifier = Modifier
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .widthIn(min = DesignTokens.MinTouchTarget)
                ) {
                    Text("Xóa", color = palette.accentText, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    modifier = Modifier
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .widthIn(min = DesignTokens.MinTouchTarget)
                ) {
                    Text("Hủy", color = palette.ink)
                }
            }
        )
    }
}

@Composable
private fun HeroAcousticConsole(
    recordingState: RecordingState,
    meetingsCount: Int,
    transcribedCount: Int,
    totalDurationLabel: String
) {
    val palette = SoHopTheme.palette
    val statusText = when {
        recordingState.isRecording -> "REC · PCM 16KHZ"
        recordingState.isFinalizing -> "ĐANG ĐÓNG GÓI"
        else -> "SẴN SÀNG · 16KHZ"
    }
    val statusColor = when {
        recordingState.isRecording -> palette.accentText
        recordingState.isFinalizing -> palette.champagne
        else -> palette.brandText
    }
    val dotColor = when {
        recordingState.isRecording -> palette.accentRecord
        recordingState.isFinalizing -> palette.champagne
        else -> palette.brand
    }
    val estimatedDb = remember(recordingState.level, recordingState.isRecording) {
        if (!recordingState.isRecording) null
        else (20.0 * log10(recordingState.level.coerceIn(0.002f, 1f).toDouble())).toInt().coerceIn(-54, 0)
    }

    ViewfinderStageCard(
        isRecording = recordingState.isRecording,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PulsingBeacon(
                        color = dotColor,
                        active = recordingState.isRecording || recordingState.isFinalizing,
                        size = 7.dp
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp
                        ),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.widthIn(min = 8.dp))
                Text(
                    text = "VI · BEAM-4",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            AcousticWaveformCanvas(
                isRecording = recordingState.isRecording,
                level = recordingState.level,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (recordingState.isRecording) {
                        RecordingForegroundService.formatElapsed(recordingState.elapsedMs)
                    } else {
                        "00:00"
                    },
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (recordingState.isRecording) palette.ink else palette.ink.copy(alpha = 0.68f)
                )
                Text(
                    text = if (recordingState.isRecording) {
                        val dbPart = estimatedDb?.let { " · $it dB" }.orEmpty()
                        "${recordingState.title.ifBlank { "Đang thu âm cuộc họp" }}$dbPart"
                    } else if (recordingState.isFinalizing) {
                        "Đang hoàn tất tệp WAV và khởi chạy gỡ băng..."
                    } else {
                        "Âm thanh giữ kín trên máy · Xuất .md ngoại tuyến"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryMetricCell(
                    label = "PHIÊN HỌP",
                    value = meetingsCount.toString(),
                    valueColor = palette.ink,
                    modifier = Modifier.weight(1f)
                )
                VerticalHairline()
                TelemetryMetricCell(
                    label = "ĐÃ GỠ BĂNG",
                    value = transcribedCount.toString(),
                    valueColor = palette.brandText,
                    modifier = Modifier.weight(1f)
                )
                VerticalHairline()
                TelemetryMetricCell(
                    label = "THỜI LƯỢNG",
                    value = totalDurationLabel,
                    valueColor = palette.ink,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TelemetryMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.2.sp),
            color = palette.inkTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ContextInputCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    title: String,
    onTitleChange: (String) -> Unit,
    participants: String,
    onParticipantsChange: (String) -> Unit,
    terms: String,
    onTermsChange: (String) -> Unit
) {
    val palette = SoHopTheme.palette
    val summary = listOf(title, participants, terms).filter { it.isNotBlank() }.joinToString(" · ")

    SpecularCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = DesignTokens.MinTouchTarget)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = DesignTokens.Grid2, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ngữ cảnh trước họp",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    Text(
                        text = summary.ifBlank { "Tiêu đề, tên người và thuật ngữ giúp nhận dạng chuẩn hơn" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Thu gọn" else "Mở rộng",
                    tint = palette.inkSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = DesignTokens.Grid2, end = DesignTokens.Grid2, bottom = DesignTokens.Grid2),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)
                    StudioTextField(
                        value = title,
                        onValueChange = onTitleChange,
                        label = "Tiêu đề cuộc họp",
                        placeholder = "Ví dụ: Họp chốt tiến độ CRM Q2"
                    )
                    StudioTextField(
                        value = participants,
                        onValueChange = onParticipantsChange,
                        label = "Người tham dự",
                        placeholder = "Ví dụ: Minh, Lan, Hùng"
                    )
                    StudioTextField(
                        value = terms,
                        onValueChange = onTermsChange,
                        label = "Thuật ngữ / từ khóa riêng",
                        placeholder = "Ví dụ: KPI, OKR, CRM, API"
                    )
                }
            }
        }
    }
}

@Composable
private fun MeetingStudioCard(
    meeting: MeetingEntity,
    documents: List<MeetingDocumentEntity>,
    onClick: () -> Unit,
    onQuickExportMarkdown: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = SoHopTheme.palette
    val readyCount = documents.count { it.status == DocumentStatus.READY }
    val pendingNetwork = documents.any { it.status == DocumentStatus.PENDING_NETWORK }
    val canExportRaw = meeting.status == MeetingStatus.TRANSCRIBED && meeting.transcriptText.isNotBlank()

    val signatureColor = when (meeting.status) {
        MeetingStatus.RECORDING -> palette.accentRecord
        MeetingStatus.TRANSCRIBING -> palette.champagne
        MeetingStatus.FAILED -> palette.accentText
        MeetingStatus.TRANSCRIBED -> palette.brand
    }

    SpecularCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = DesignTokens.Grid2, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MicroBarSignature(
                        seed = meeting.id.hashCode(),
                        barColor = signatureColor,
                        trackColor = palette.inkTertiary.copy(alpha = 0.55f)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = meeting.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val dateStr = formatDate(meeting.createdAtMs)
                        val durStr = if (meeting.durationMs > 0L) {
                            RecordingForegroundService.formatElapsed(meeting.durationMs)
                        } else "--:--"
                        Text(
                            text = "$dateStr · $durStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canExportRaw) {
                        IconButton(
                            onClick = onQuickExportMarkdown,
                            modifier = Modifier.size(DesignTokens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = "Tải tệp .md thô",
                                tint = palette.brandText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(DesignTokens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Xóa",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (meeting.recoveredFromCrash) {
                Text(
                    text = "Đã tự phục hồi sau khi tiến trình bị ngắt giữa chừng",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.warningText,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }

            if (meeting.status == MeetingStatus.TRANSCRIBING) {
                LinearProgressIndicator(
                    progress = { meeting.progress.coerceIn(0.02f, 1f) },
                    color = palette.brand,
                    trackColor = palette.brandContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                )
            }

            Row(
                modifier = Modifier.padding(end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (meeting.status) {
                    MeetingStatus.RECORDING -> TelemetryChip(
                        text = "ĐANG GHI",
                        bgColor = palette.accentContainer,
                        textColor = palette.accentText,
                        dotColor = palette.accentRecord,
                        pulsing = true
                    )
                    MeetingStatus.TRANSCRIBING -> {
                        val pct = (meeting.progress * 100).toInt().coerceIn(0, 99)
                        TelemetryChip(
                            text = "GỠ BĂNG $pct%",
                            bgColor = palette.warningContainer,
                            textColor = palette.warningText,
                            dotColor = palette.warningText,
                            pulsing = true
                        )
                    }
                    MeetingStatus.TRANSCRIBED -> {
                        if (pendingNetwork) {
                            TelemetryChip(
                                text = "CHỜ MẠNG",
                                bgColor = palette.warningContainer,
                                textColor = palette.warningText,
                                dotColor = palette.warningText
                            )
                        } else if (readyCount > 0) {
                            TelemetryChip(
                                text = "$readyCount VĂN BẢN AI",
                                bgColor = palette.successContainer,
                                textColor = palette.successText,
                                dotColor = palette.successText
                            )
                        } else {
                            TelemetryChip(
                                text = "SẴN SÀNG .MD",
                                bgColor = palette.brandContainer,
                                textColor = palette.brandText,
                                dotColor = palette.brand
                            )
                        }
                    }
                    MeetingStatus.FAILED -> TelemetryChip(
                        text = "LỖI GỠ BĂNG",
                        bgColor = palette.accentContainer,
                        textColor = palette.accentText,
                        dotColor = palette.accentRecord
                    )
                }
                if (meeting.participants.isNotBlank()) {
                    Text(
                        text = meeting.participants,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingStudioDock(
    recordingState: RecordingState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    val glowColor = if (recordingState.isRecording) {
        palette.accentRecord
    } else {
        palette.glowWarm
    }

    LiquidGlassDock(
        glowColor = glowColor,
        accentRim = if (recordingState.isRecording) palette.accentRecord else null,
        shape = RoundedCornerShape(DesignTokens.RadiusPill),
        modifier = modifier
    ) {
        if (recordingState.isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PulsingBeacon(color = palette.accentRecord, active = true, size = 9.dp)
                    Column {
                        Text(
                            text = RecordingForegroundService.formatElapsed(recordingState.elapsedMs),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.ink
                        )
                        Text(
                            text = recordingState.title.ifBlank { "Đang thu âm" },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LiquidGlassCapsuleButton(
                    label = "Dừng",
                    icon = Icons.Outlined.Stop,
                    luminousFillColor = palette.ctaPrimary,
                    contentColor = palette.onCtaPrimary,
                    onClick = onStopRecording
                )
            }
        } else if (recordingState.isFinalizing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulsingBeacon(color = palette.champagne, active = true, size = 9.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Đang đóng gói bản ghi âm...",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    Text(
                        text = "Vui lòng đợi giây lát trước khi bắt đầu phiên mới",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCapsuleButton(
                    label = "Nhập tệp",
                    icon = Icons.Outlined.AudioFile,
                    onClick = onImportAudio,
                    modifier = Modifier.weight(1f)
                )

                LiquidGlassCapsuleButton(
                    label = "Ghi âm",
                    icon = Icons.Outlined.Mic,
                    luminousFillColor = palette.accentRecord,
                    contentColor = palette.onAccent,
                    onClick = onStartRecording,
                    modifier = Modifier.weight(1.15f)
                )
            }
        }
    }
}

@Composable
private fun UpdateStatusCard(
    updateState: UpdateUiState,
    onStartUpdate: (UpdateManifest) -> Unit,
    onInstallReadyUpdate: (UpdateManifest, File) -> Unit,
    onRequestInstallPermission: () -> Unit,
    onDismissUpdate: () -> Unit
) {
    val palette = SoHopTheme.palette
    val accent = when (updateState) {
        is UpdateUiState.Error -> palette.accentRecord
        is UpdateUiState.NeedsInstallPermission -> palette.warningText
        else -> palette.brand
    }
    SpecularCard(
        accentBorderColor = accent.copy(alpha = 0.55f),
        containerTopColor = when (updateState) {
            is UpdateUiState.Error -> palette.accentContainer
            is UpdateUiState.NeedsInstallPermission -> palette.warningContainer
            else -> palette.brandContainer
        },
        containerBottomColor = palette.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(DesignTokens.Grid2),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = when (updateState) {
                        is UpdateUiState.Error -> palette.accentText
                        is UpdateUiState.NeedsInstallPermission -> palette.warningText
                        else -> palette.brandText
                    },
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = when (updateState) {
                        is UpdateUiState.Available -> "Có bản cập nhật mới v${updateState.manifest.versionName}"
                        is UpdateUiState.Downloading -> "Đang tải bản v${updateState.manifest.versionName}"
                        is UpdateUiState.Verifying -> "Đang xác thực SHA-256..."
                        is UpdateUiState.NeedsInstallPermission -> "Cần cấp quyền cài đặt"
                        is UpdateUiState.ReadyToInstall -> "Sẵn sàng cài bản v${updateState.manifest.versionName}"
                        is UpdateUiState.Error -> "Cập nhật chưa thành công"
                        else -> "Cập nhật ứng dụng"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            when (updateState) {
                is UpdateUiState.Available -> {
                    val m = updateState.manifest
                    if (m.releaseNotes.isNotBlank()) {
                        Text(
                            text = m.releaseNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (m.sizeBytes > 0L) {
                        Text(
                            text = "Dung lượng khoảng ${formatSizeMb(m.sizeBytes)} · Tải qua Cloudflare R2.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassCapsuleButton(
                            label = "Để sau",
                            onClick = onDismissUpdate,
                            modifier = Modifier.weight(0.85f)
                        )
                        LiquidGlassCapsuleButton(
                            label = "Cập nhật ngay",
                            icon = Icons.Outlined.Download,
                            luminousFillColor = palette.brand,
                            contentColor = palette.onBrand,
                            onClick = { onStartUpdate(m) },
                            modifier = Modifier.weight(1.25f)
                        )
                    }
                }
                is UpdateUiState.Downloading -> {
                    val total = updateState.totalBytes.coerceAtLeast(1L)
                    val ratio = if (updateState.totalBytes > 0L) {
                        (updateState.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0.02f, 1f)
                    } else {
                        0.05f
                    }
                    val pct = if (updateState.totalBytes > 0L) (ratio * 100).toInt().coerceIn(0, 100) else 0
                    val progressLabel = if (updateState.totalBytes > 0L) {
                        "${formatSizeMb(updateState.downloadedBytes)} / ${formatSizeMb(updateState.totalBytes)} · $pct%"
                    } else {
                        "Đã tải ${formatSizeMb(updateState.downloadedBytes)}"
                    }
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.brandText
                    )
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = palette.brand,
                        trackColor = palette.surfaceSubtle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                    )
                }
                is UpdateUiState.Verifying -> {
                    Text(
                        text = "Đang đối chiếu dung lượng và mã băm SHA-256 trước khi cài...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                    LinearProgressIndicator(
                        color = palette.brand,
                        trackColor = palette.surfaceSubtle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                    )
                }
                is UpdateUiState.NeedsInstallPermission -> {
                    Text(
                        text = "Bật \"Cho phép từ nguồn này\" cho Sổ Họp để cài bản cập nhật trực tiếp.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.ink
                    )
                    LiquidGlassCapsuleButton(
                        label = "Cấp quyền & Cài đặt",
                        luminousFillColor = palette.brand,
                        contentColor = palette.onBrand,
                        onClick = onRequestInstallPermission,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is UpdateUiState.ReadyToInstall -> {
                    Text(
                        text = "Đã tải và xác thực SHA-256 thành công. Nhấn để cập nhật không mất dữ liệu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                    LiquidGlassCapsuleButton(
                        label = "Cài đặt ngay",
                        luminousFillColor = palette.brand,
                        contentColor = palette.onBrand,
                        onClick = { onInstallReadyUpdate(updateState.manifest, updateState.apkFile) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is UpdateUiState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accentText
                    )
                    val m = updateState.manifest
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassCapsuleButton(
                            label = "Đóng",
                            onClick = onDismissUpdate,
                            modifier = Modifier.weight(0.85f)
                        )
                        if (m != null) {
                            LiquidGlassCapsuleButton(
                                label = "Thử lại",
                                luminousFillColor = palette.brand,
                                contentColor = palette.onBrand,
                                onClick = { onStartUpdate(m) },
                                modifier = Modifier.weight(1.15f)
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

private fun formatSizeMb(bytes: Long): String {
    val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
    return String.format(Locale("vi", "VN"), "%.1f MB", mb)
}

private fun formatCompactDuration(totalMs: Long): String {
    val totalMinutes = (totalMs / 60_000L).coerceAtLeast(0L)
    if (totalMinutes < 60L) return "${totalMinutes}p"
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return if (mins == 0L) "${hours}g" else "${hours}g${mins}p"
}

private fun formatDate(epochMs: Long): String {
    return SimpleDateFormat("dd/MM · HH:mm", Locale("vi", "VN")).format(Date(epochMs))
}
