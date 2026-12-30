package com.tqd.tinyasrmeeting.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqd.tinyasrmeeting.data.db.DocumentStatus
import com.tqd.tinyasrmeeting.data.db.MeetingDocumentEntity
import com.tqd.tinyasrmeeting.data.db.MeetingEntity
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.service.RecordingForegroundService
import com.tqd.tinyasrmeeting.service.RecordingState
import com.tqd.tinyasrmeeting.ui.components.AcousticWaveformCanvas
import com.tqd.tinyasrmeeting.ui.components.HairlineIconButton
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
    onStartRecording: (title: String, participants: String, terms: String) -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: (title: String, participants: String, terms: String) -> Unit,
    onOpenMeeting: (String) -> Unit,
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
    val compactProviderTag = remember(apiSettings.providerId) {
        shortProviderTag(apiSettings.providerId)
    }
    val modelShortLabel = remember(apiSettings.model) {
        ApiSettingsStore.friendlyModelLabel(apiSettings.model)
    }
    val totalReadyDocs = remember(docsByMeeting) {
        docsByMeeting.values.flatten().count { it.status == DocumentStatus.READY }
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
            // Compact 360dp-safe floating header
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.Grid2, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                text = "TINYASR · OFFLINE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TelemetryChip(
                            text = if (hasApiKey) compactProviderTag else "Gắn Key",
                            dotColor = if (hasApiKey) palette.successText else palette.champagne,
                            bgColor = if (hasApiKey) palette.successContainer else palette.champagneContainer,
                            textColor = if (hasApiKey) palette.successText else palette.champagne,
                            borderColor = if (hasApiKey) {
                                palette.successText.copy(alpha = 0.35f)
                            } else {
                                palette.champagne.copy(alpha = 0.40f)
                            },
                            pulsing = hasApiKey,
                            onClick = onOpenSettings
                        )
                        HairlineIconButton(
                            icon = Icons.Outlined.Settings,
                            contentDescription = "Cài đặt",
                            onClick = onOpenSettings
                        )
                    }
                }
                HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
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
                    top = DesignTokens.Grid2,
                    bottom = 112.dp + navBarBottom
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
            ) {
                // Hero Acoustic Console (`Vaultic` viewfinder + `Windlass` waveform + `Overdrive` HUD)
                item {
                    HeroAcousticConsole(
                        recordingState = recordingState,
                        meetingsCount = meetings.size,
                        readyDocsCount = totalReadyDocs,
                        modelLabel = if (hasApiKey) modelShortLabel else "Chưa gắn"
                    )
                }

                // Zero-friction AI setup callout (shown only before API key is configured)
                if (!hasApiKey) {
                    item {
                        SpecularCard(
                            accentBorderColor = palette.champagne.copy(alpha = 0.55f),
                            containerTopColor = palette.champagneContainer.copy(alpha = 0.90f),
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
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = null,
                                        tint = palette.champagne,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Sẵn sàng kết nối AI trong 10 giây",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.ink
                                    )
                                }
                                Text(
                                    text = "Đã cấu hình sẵn 6 hãng AI (OpenCode Go, Gemini, DeepSeek, OpenAI, OpenRouter, Groq). Chỉ cần chọn hãng và dán API Key.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary
                                )
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = DesignTokens.MinTouchTarget)
                                        .widthIn(min = DesignTokens.MinTouchTarget)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                                        .background(palette.ctaPrimary)
                                        .clickable(onClick = onOpenSettings)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Gắn API Key",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onCtaPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsible Pre-meeting Context Card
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
                                        "Chạm nút Ghi âm bên dưới để thu trực tiếp qua micro 16 kHz, hoặc Nhập tệp .m4a / .mp3 / .wav để gỡ băng ngoại tuyến."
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
                            onDelete = { deleteTarget = meeting }
                        )
                    }
                }
            }
        }

        // Kestrel-inspired floating studio bottom dock with warm ambient under-glow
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
                    "\"${target.title}\" cùng bản gỡ băng và các văn bản AI đã tạo sẽ bị xóa khỏi máy.",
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
    readyDocsCount: Int,
    modelLabel: String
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
            // Top HUD telemetry row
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
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "VI · BEAM-4",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Center acoustic waveform stage
            AcousticWaveformCanvas(
                isRecording = recordingState.isRecording,
                level = recordingState.level,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            )

            // Tabular chrono readout + dynamic subline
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
                    color = if (recordingState.isRecording) palette.ink else palette.ink.copy(alpha = 0.65f)
                )
                Text(
                    text = if (recordingState.isRecording) {
                        val dbPart = estimatedDb?.let { " · $it dB" }.orEmpty()
                        "${recordingState.title.ifBlank { "Đang thu âm cuộc họp" }}$dbPart"
                    } else if (recordingState.isFinalizing) {
                        "Đang hoàn tất tệp WAV và khởi chạy gỡ băng..."
                    } else {
                        "Âm thanh giữ kín trên máy · Gỡ băng ngoại tuyến"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)

            // Compact 3-cell telemetry strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryMetricCell(
                    label = "CUỘC HỌP",
                    value = meetingsCount.toString(),
                    valueColor = palette.ink,
                    modifier = Modifier.weight(0.8f)
                )
                VerticalHairline()
                TelemetryMetricCell(
                    label = "VĂN BẢN AI",
                    value = readyDocsCount.toString(),
                    valueColor = palette.brandText,
                    modifier = Modifier.weight(0.85f)
                )
                VerticalHairline()
                TelemetryMetricCell(
                    label = "MODEL AI",
                    value = modelLabel,
                    valueColor = palette.ink,
                    isMono = false,
                    modifier = Modifier.weight(1.35f)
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
    isMono: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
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
            style = if (isMono) {
                MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.labelLarge
            },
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
    onDelete: () -> Unit
) {
    val palette = SoHopTheme.palette
    val readyCount = documents.count { it.status == DocumentStatus.READY }
    val pendingNetwork = documents.any { it.status == DocumentStatus.PENDING_NETWORK }

    val signatureColor = when (meeting.status) {
        MeetingStatus.RECORDING -> palette.accentRecord
        MeetingStatus.TRANSCRIBING -> palette.champagne
        MeetingStatus.FAILED -> palette.accentText
        MeetingStatus.TRANSCRIBED -> if (readyCount > 0) palette.brand else palette.inkSecondary
    }

    SpecularCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(DesignTokens.Grid2),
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

            if (meeting.recoveredFromCrash) {
                Text(
                    text = "Đã tự phục hồi sau khi tiến trình bị ngắt giữa chừng",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.warningText
                )
            }

            if (meeting.status == MeetingStatus.TRANSCRIBING) {
                LinearProgressIndicator(
                    progress = { meeting.progress.coerceIn(0.02f, 1f) },
                    color = palette.brand,
                    trackColor = palette.brandContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                )
            }

            Row(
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
                                text = "ĐÃ GỠ BĂNG",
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
    val dockShape = RoundedCornerShape(DesignTokens.RadiusDock)
    val glowColor = if (recordingState.isRecording) {
        palette.accentRecord.copy(alpha = if (palette.isDark) 0.28f else 0.16f)
    } else {
        palette.glowWarm
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.92f),
                        radius = size.width * 0.65f
                    )
                )
            }
    ) {
        SpecularCard(
            shape = dockShape,
            containerTopColor = palette.surfaceTop.copy(alpha = 0.96f),
            containerBottomColor = palette.surfaceDock.copy(alpha = 0.98f),
            accentBorderColor = if (recordingState.isRecording) {
                palette.accentRecord.copy(alpha = 0.55f)
            } else {
                palette.specularBorder
            },
            modifier = Modifier.fillMaxWidth()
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

                    // Kestrel signature luminous ivory/obsidian Stop pill
                    Box(
                        modifier = Modifier
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .widthIn(min = DesignTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                            .background(palette.ctaPrimary)
                            .clickable(onClick = onStopRecording)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Stop,
                                contentDescription = "Dừng ghi âm",
                                tint = palette.accentRecord,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Dừng",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onCtaPrimary
                            )
                        }
                    }
                }
            } else if (recordingState.isFinalizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Secondary Import Pill
                    Box(
                        modifier = Modifier
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .widthIn(min = DesignTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                            .background(palette.surfaceSubtle)
                            .border(
                                DesignTokens.Hairline,
                                palette.hairlineStrong,
                                RoundedCornerShape(DesignTokens.RadiusPill)
                            )
                            .clickable(onClick = onImportAudio)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AudioFile,
                                contentDescription = "Nhập tệp âm thanh",
                                tint = palette.ink,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Nhập tệp",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Primary Coral-Glowing Precision Capture CTA
                    Box(
                        modifier = Modifier
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .widthIn(min = DesignTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                            .background(palette.accentRecord)
                            .border(
                                DesignTokens.Hairline,
                                Color.White.copy(alpha = 0.22f),
                                RoundedCornerShape(DesignTokens.RadiusPill)
                            )
                            .clickable(onClick = onStartRecording)
                            .padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .background(Color.White.copy(alpha = 0.16f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = "Bắt đầu ghi âm",
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "Ghi âm",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun shortProviderTag(providerId: String): String = when (providerId) {
    "opencode-go" -> "Go"
    "gemini" -> "Gemini"
    "deepseek" -> "DeepSeek"
    "openai" -> "OpenAI"
    "openrouter" -> "Router"
    "groq" -> "Groq"
    else -> "Riêng"
}

private fun formatDate(epochMs: Long): String {
    return SimpleDateFormat("dd/MM · HH:mm", Locale("vi", "VN")).format(Date(epochMs))
}
