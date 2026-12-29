package com.tqd.tinyasrmeeting.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tqd.tinyasrmeeting.data.db.DocumentStatus
import com.tqd.tinyasrmeeting.data.db.MeetingDocumentEntity
import com.tqd.tinyasrmeeting.data.db.MeetingEntity
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.service.RecordingForegroundService
import com.tqd.tinyasrmeeting.service.RecordingState
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeMeetingsScreen(
    meetings: List<MeetingEntity>,
    docsByMeeting: Map<String, List<MeetingDocumentEntity>>,
    recordingState: RecordingState,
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
    var deleteTarget by remember { mutableStateOf<MeetingEntity?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Swiss editorial top bar (flush-left title + single settings action)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(palette.accentRecord, RoundedCornerShape(1.dp))
                    )
                    Spacer(Modifier.width(DesignTokens.Grid1))
                    Column {
                        Text(
                            text = "Sổ Họp",
                            style = MaterialTheme.typography.displaySmall,
                            color = palette.ink
                        )
                        Text(
                            text = "GỠ BĂNG NGOẠI TUYẾN · VIẾT LẠI AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(DesignTokens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Cài đặt",
                        tint = palette.ink
                    )
                }
            }
            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = DesignTokens.Grid2,
                    end = DesignTokens.Grid2,
                    top = DesignTokens.Grid2,
                    bottom = 128.dp
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
            ) {
                // Pre-meeting context card (collapsible, calm Fieldnote layout)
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
                        Surface(
                            color = palette.warningContainer,
                            shape = RoundedCornerShape(DesignTokens.RadiusCard),
                            border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Grid2),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                            ) {
                                Text(
                                    text = "Giữ ghi âm bền bỉ khi tắt màn hình",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.warningText
                                )
                                Text(
                                    text = "Trên máy Samsung, Xiaomi hoặc Oppo, hãy chọn Không hạn chế pin cho Sổ Họp để hệ điều hành không đóng tiến trình khi họp dài.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.ink
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)) {
                                    TextButton(onClick = onOpenBatterySettings) {
                                        Text("Mở cài đặt pin", color = palette.warningText, fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(onClick = onDismissBatteryNotice) {
                                        Text("Để sau", color = palette.inkSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                if (recordingState.error != null) {
                    item {
                        Surface(
                            color = palette.accentContainer,
                            shape = RoundedCornerShape(DesignTokens.RadiusCard),
                            border = BorderStroke(DesignTokens.Hairline, palette.hairline),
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

                // Section header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = DesignTokens.Grid1),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CUỘC HỌP GẦN ĐÂY",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = "${meetings.size} phiên",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                if (meetings.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusCard))
                                .background(palette.surface, RoundedCornerShape(DesignTokens.RadiusCard))
                                .padding(DesignTokens.Grid3)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)) {
                                Text(
                                    text = "Chưa có cuộc họp nào",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink
                                )
                                Text(
                                    text = "Chạm nút đỏ bên dưới để ghi âm trực tiếp qua micro, hoặc nhập một tệp .m4a / .mp3 / .wav có sẵn để gỡ băng ngoại tuyến bằng tinyasr.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }
                } else {
                    items(meetings, key = { it.id }) { meeting ->
                        val docs = docsByMeeting[meeting.id].orEmpty()
                        MeetingCard(
                            meeting = meeting,
                            documents = docs,
                            onClick = { onOpenMeeting(meeting.id) },
                            onDelete = { deleteTarget = meeting }
                        )
                    }
                }
            }
        }

        // Sticky thumb-reachable bottom recording bar (Swiss architectural chrome)
        BottomCaptureBar(
            recordingState = recordingState,
            onStartRecording = {
                onStartRecording(draftTitle, draftParticipants, draftTerms)
            },
            onStopRecording = onStopRecording,
            onImportAudio = {
                onImportAudio(draftTitle, draftParticipants, draftTerms)
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.surface,
            title = { Text("Xóa cuộc họp?", color = palette.ink) },
            text = {
                Text(
                    "\"${target.title}\" cùng bản gỡ băng và các văn bản đã viết lại sẽ bị xóa khỏi máy.",
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMeeting(target)
                        deleteTarget = null
                    }
                ) {
                    Text("Xóa", color = palette.accentText, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Hủy", color = palette.ink)
                }
            }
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
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.ink,
        unfocusedBorderColor = palette.hairline,
        focusedTextColor = palette.ink,
        unfocusedTextColor = palette.ink,
        focusedLabelColor = palette.ink,
        unfocusedLabelColor = palette.inkSecondary,
        cursorColor = palette.ink
    )

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(DesignTokens.RadiusCard),
        border = BorderStroke(DesignTokens.Hairline, palette.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = DesignTokens.MinTouchTarget)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid1),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ngữ cảnh cuộc họp (tùy chọn)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    val summary = listOf(title, participants, terms).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(
                        text = summary.ifBlank { "Thêm tiêu đề, tên người và thuật ngữ để nhận dạng chuẩn hơn" },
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
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                ) {
                    HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
                    OutlinedTextField(
                        value = title,
                        onValueChange = onTitleChange,
                        label = { Text("Tiêu đề cuộc họp") },
                        placeholder = { Text("Ví dụ: Họp chốt tiến độ CRM Q2") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = participants,
                        onValueChange = onParticipantsChange,
                        label = { Text("Người tham dự") },
                        placeholder = { Text("Ví dụ: Minh, Lan, Hùng") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = terms,
                        onValueChange = onTermsChange,
                        label = { Text("Thuật ngữ / từ khóa riêng") },
                        placeholder = { Text("Ví dụ: KPI, OKR, CRM, API") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MeetingCard(
    meeting: MeetingEntity,
    documents: List<MeetingDocumentEntity>,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = SoHopTheme.palette
    val readyCount = documents.count { it.status == DocumentStatus.READY }
    val pendingNetwork = documents.any { it.status == DocumentStatus.PENDING_NETWORK }

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(DesignTokens.RadiusCard),
        border = BorderStroke(DesignTokens.Hairline, palette.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(DesignTokens.Grid2),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meeting.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(DesignTokens.GridHalf))
                    val dateStr = formatDate(meeting.createdAtMs)
                    val durStr = if (meeting.durationMs > 0L) {
                        RecordingForegroundService.formatElapsed(meeting.durationMs)
                    } else "--:--"
                    Text(
                        text = "$dateStr  ·  $durStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(DesignTokens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Xóa",
                        tint = palette.inkSecondary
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
                    color = palette.ink,
                    trackColor = palette.surfaceSubtle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (meeting.status) {
                    MeetingStatus.RECORDING -> StatusBadge("ĐANG GHI", palette.accentText, palette.accentContainer)
                    MeetingStatus.TRANSCRIBING -> {
                        val pct = (meeting.progress * 100).toInt().coerceIn(0, 99)
                        StatusBadge("GỠ BĂNG $pct%", palette.warningText, palette.warningContainer)
                    }
                    MeetingStatus.TRANSCRIBED -> {
                        if (pendingNetwork) {
                            StatusBadge("CHỜ MẠNG", palette.warningText, palette.warningContainer)
                        } else if (readyCount > 0) {
                            StatusBadge("VĂN BẢN ($readyCount)", palette.successText, palette.successContainer)
                        } else {
                            StatusBadge("ĐÃ GỠ BĂNG", palette.ink, palette.surfaceSubtle)
                        }
                    }
                    MeetingStatus.FAILED -> StatusBadge("LỖI GỠ BĂNG", palette.accentText, palette.accentContainer)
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
fun StatusBadge(
    label: String,
    textColor: androidx.compose.ui.graphics.Color,
    bgColor: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .background(bgColor, RoundedCornerShape(DesignTokens.RadiusChip))
            .padding(horizontal = DesignTokens.Grid1, vertical = DesignTokens.GridHalf)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor
        )
    }
}

@Composable
private fun BottomCaptureBar(
    recordingState: RecordingState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Surface(
        color = palette.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(DesignTokens.Hairline, palette.hairline)
            .navigationBarsPadding()
    ) {
        if (recordingState.isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FiberManualRecord,
                        contentDescription = null,
                        tint = palette.accentRecord,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = RecordingForegroundService.formatElapsed(recordingState.elapsedMs),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
                            color = palette.ink
                        )
                        Text(
                            text = recordingState.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(DesignTokens.Grid1))
                    LevelMeter(level = recordingState.level)
                }

                Box(
                    modifier = Modifier
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                        .background(palette.accentRecord)
                        .clickable(onClick = onStopRecording)
                        .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid1),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.GridHalf)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Stop,
                            contentDescription = "Dừng ghi âm",
                            tint = palette.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Dừng",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onAccent
                        )
                    }
                }
            }
        } else if (recordingState.isFinalizing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(palette.warningText, RoundedCornerShape(2.dp))
                )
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
                    .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
            ) {
                // Iconic Swiss Red circular record control
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(palette.accentRecord)
                        .clickable(onClick = onStartRecording),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = "Bắt đầu ghi âm",
                        tint = palette.onAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bắt đầu ghi âm",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    Text(
                        text = "Thu micro 16 kHz · Gỡ băng khi dừng",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                        .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusControl))
                        .background(palette.surfaceSubtle)
                        .clickable(onClick = onImportAudio)
                        .padding(horizontal = DesignTokens.Grid2),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.GridHalf)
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
                            color = palette.ink
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelMeter(level: Float) {
    val palette = SoHopTheme.palette
    val bars = listOf(0.45f, 0.85f, 0.65f, 1.0f, 0.55f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (scale in bars) {
            val h = (6f + (level * scale * 20f)).coerceIn(6f, 26f).dp
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .background(palette.accentRecord, RoundedCornerShape(1.dp))
            )
        }
    }
}

private fun formatDate(epochMs: Long): String {
    return SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("vi", "VN")).format(Date(epochMs))
}
