package com.tqd.tinyasrmeeting.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tqd.tinyasrmeeting.data.db.DocumentStatus
import com.tqd.tinyasrmeeting.data.db.MeetingDocumentEntity
import com.tqd.tinyasrmeeting.data.db.MeetingEntity
import com.tqd.tinyasrmeeting.data.db.MeetingStatus
import com.tqd.tinyasrmeeting.data.db.RewriteTemplate
import com.tqd.tinyasrmeeting.data.db.TranscriptSegment
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.service.RecordingForegroundService
import com.tqd.tinyasrmeeting.ui.components.MarkdownReader
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import kotlinx.serialization.json.Json

@Composable
fun MeetingDetailScreen(
    meeting: MeetingEntity,
    documents: List<MeetingDocumentEntity>,
    apiSettings: ApiSettings,
    isRewriting: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateContext: (title: String, participants: String, terms: String) -> Unit,
    onRetranscribe: () -> Unit,
    onRewrite: (RewriteTemplate) -> Unit,
    onCopy: (label: String, text: String) -> Unit,
    onShareText: (title: String, text: String) -> Unit,
    onExportMarkdown: (title: String, fileSuffix: String, markdown: String) -> Unit,
    onExportDocx: (title: String, fileSuffix: String, markdown: String) -> Unit
) {
    val palette = SoHopTheme.palette
    val json = remember { Json { ignoreUnknownKeys = true } }
    val segments = remember(meeting.transcriptSegmentsJson) {
        runCatching {
            json.decodeFromString<List<TranscriptSegment>>(meeting.transcriptSegmentsJson)
        }.getOrDefault(emptyList())
    }
    val activePreset = remember(apiSettings.providerId) {
        ApiSettingsStore.presetById(apiSettings.providerId) ?: ApiSettingsStore.PRESETS.first()
    }
    val hasApiKey = remember(apiSettings) { ApiSettingsStore.isConfigured(apiSettings) }
    val modelLabel = remember(apiSettings.model) { ApiSettingsStore.friendlyModelLabel(apiSettings.model) }

    var activeTab by remember { mutableIntStateOf(if (documents.any { it.status == DocumentStatus.READY }) 1 else 0) }
    var selectedTemplate by remember { mutableStateOf(RewriteTemplate.MEETING_MINUTES) }
    var showEditDialog by remember { mutableStateOf(false) }

    val docsMap = remember(documents) { documents.associateBy { it.template } }
    val activeDoc = docsMap[selectedTemplate]

    LaunchedEffect(documents.size) {
        val newest = documents.maxByOrNull { it.updatedAtMs }
        if (newest != null && newest.status != DocumentStatus.READY && activeTab == 1) {
            selectedTemplate = newest.template
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // SaaS Top Header + Segmented Pill Toggle Group
            Surface(
                color = palette.surface,
                shadowElevation = DesignTokens.ElevationCard
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DesignTokens.Grid1, vertical = DesignTokens.Grid1),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(DesignTokens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Quay lại",
                                tint = palette.ink
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = meeting.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = RecordingForegroundService.formatElapsed(meeting.durationMs) +
                                    if (meeting.participants.isNotBlank()) " · ${meeting.participants}" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.size(DesignTokens.MinTouchTarget)
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Sửa ngữ cảnh", tint = palette.ink)
                        }
                        if (meeting.status == MeetingStatus.TRANSCRIBED || meeting.status == MeetingStatus.FAILED) {
                            IconButton(
                                onClick = onRetranscribe,
                                modifier = Modifier.size(DesignTokens.MinTouchTarget)
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Gỡ băng lại", tint = palette.ink)
                            }
                        }
                    }

                    // Qiaomu Toggle Group / Segmented Control inside pill track
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid1)
                            .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusControl))
                            .padding(4.dp)
                    ) {
                        val tabLabels = listOf(
                            "Gỡ băng gốc",
                            "Văn bản AI (${documents.count { it.status == DocumentStatus.READY }})"
                        )
                        tabLabels.forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Surface(
                                color = if (selected) palette.surface else androidx.compose.ui.graphics.Color.Transparent,
                                shape = RoundedCornerShape(DesignTokens.RadiusChip),
                                shadowElevation = if (selected) DesignTokens.ElevationCard else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = DesignTokens.MinTouchTarget)
                                    .clip(RoundedCornerShape(DesignTokens.RadiusChip))
                                    .clickable { activeTab = idx }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.brandText else palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(DesignTokens.GridHalf))
                    HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
                }
            }

            if (activeTab == 0) {
                TranscriptTabContent(
                    meeting = meeting,
                    segments = segments,
                    selectedTemplate = selectedTemplate,
                    readyTemplates = docsMap.filterValues { it.status == DocumentStatus.READY }.keys,
                    hasApiKey = hasApiKey,
                    modelLabel = modelLabel,
                    isRewriting = isRewriting,
                    onSelectTemplate = { selectedTemplate = it },
                    onCopyRaw = { onCopy(meeting.title, meeting.transcriptText) },
                    onOpenSettings = onOpenSettings,
                    onRewriteClick = {
                        if (!hasApiKey) {
                            onOpenSettings()
                        } else {
                            activeTab = 1
                            onRewrite(selectedTemplate)
                        }
                    },
                    onRetryTranscribe = onRetranscribe,
                    modifier = Modifier.weight(1f)
                )
            } else {
                DocumentTabContent(
                    meeting = meeting,
                    selectedTemplate = selectedTemplate,
                    activeDoc = activeDoc,
                    docsMap = docsMap,
                    hasApiKey = hasApiKey,
                    modelLabel = modelLabel,
                    isRewriting = isRewriting,
                    onSelectTemplate = { selectedTemplate = it },
                    onOpenSettings = onOpenSettings,
                    onRewrite = {
                        if (!hasApiKey) onOpenSettings() else onRewrite(selectedTemplate)
                    },
                    onCopy = onCopy,
                    onShareText = onShareText,
                    onExportMarkdown = onExportMarkdown,
                    onExportDocx = onExportDocx,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showEditDialog) {
        EditContextDialog(
            initialTitle = meeting.title,
            initialParticipants = meeting.participants,
            initialTerms = meeting.terms,
            onDismiss = { showEditDialog = false },
            onSave = { t, p, k ->
                onUpdateContext(t, p, k)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun TranscriptTabContent(
    meeting: MeetingEntity,
    segments: List<TranscriptSegment>,
    selectedTemplate: RewriteTemplate,
    readyTemplates: Set<RewriteTemplate>,
    hasApiKey: Boolean,
    modelLabel: String,
    isRewriting: Boolean,
    onSelectTemplate: (RewriteTemplate) -> Unit,
    onCopyRaw: () -> Unit,
    onOpenSettings: () -> Unit,
    onRewriteClick: () -> Unit,
    onRetryTranscribe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(DesignTokens.Grid2),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
        ) {
            if (meeting.status == MeetingStatus.TRANSCRIBING) {
                item {
                    val pct = (meeting.progress * 100).toInt().coerceIn(0, 99)
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(DesignTokens.RadiusCard),
                        border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                        shadowElevation = DesignTokens.ElevationCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(DesignTokens.Grid2),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                        ) {
                            Text(
                                text = "Đang gỡ băng ngoại tuyến ($pct%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink
                            )
                            Text(
                                text = "Đang xử lý bằng tinyasr (vi.tzf, beam=4). Âm thanh luôn ở lại trên điện thoại.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                            LinearProgressIndicator(
                                progress = { meeting.progress.coerceIn(0.02f, 1f) },
                                color = palette.brand,
                                trackColor = palette.brandContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                            )
                        }
                    }
                }
            } else if (meeting.status == MeetingStatus.FAILED) {
                item {
                    Surface(
                        color = palette.accentContainer,
                        shape = RoundedCornerShape(DesignTokens.RadiusCard),
                        border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(DesignTokens.Grid2),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                        ) {
                            Text(
                                text = "Gỡ băng chưa hoàn tất",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.accentText
                            )
                            Text(
                                text = meeting.errorMessage ?: "Đã xảy ra lỗi không xác định.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink
                            )
                            TextButton(
                                onClick = onRetryTranscribe,
                                modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
                            ) {
                                Text("Thử gỡ băng lại", color = palette.accentText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else if (meeting.transcriptText.isBlank()) {
                item {
                    Text(
                        text = "Không nhận diện được lời nói trong bản ghi âm này.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.inkSecondary
                    )
                }
            } else {
                item {
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(DesignTokens.RadiusCard),
                        border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                        shadowElevation = DesignTokens.ElevationCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(DesignTokens.Grid2),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "NỘI DUNG (${meeting.transcriptText.split(Regex("\\s+")).size} từ)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary
                                )
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = DesignTokens.MinTouchTarget)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusChip))
                                        .clickable(onClick = onCopyRaw)
                                        .padding(horizontal = DesignTokens.Grid1_5),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = palette.brandText, modifier = Modifier.size(16.dp))
                                    Text("Chép gốc", style = MaterialTheme.typography.labelMedium, color = palette.brandText)
                                }
                            }
                            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)

                            if (segments.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)) {
                                    for (seg in segments) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusChip))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = formatTs(seg.startSec),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                    color = palette.inkSecondary
                                                )
                                            }
                                            Text(
                                                text = seg.text,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.ink,
                                                textAlign = TextAlign.Start,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = meeting.transcriptText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.ink,
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }
                }
            }
        }

        // Elevated Bottom Bento Template Picker + Primary Indigo CTA
        if (meeting.status == MeetingStatus.TRANSCRIBED && meeting.transcriptText.isNotBlank()) {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                shadowElevation = DesignTokens.ElevationDock,
                border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier.padding(DesignTokens.Grid2),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CHỌN MẪU VĂN BẢN",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                        Box(
                            modifier = Modifier
                                .heightIn(min = DesignTokens.MinTouchTarget)
                                .clip(RoundedCornerShape(DesignTokens.RadiusChip))
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = DesignTokens.Grid1),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hasApiKey) modelLabel else "Chưa gắn Key",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasApiKey) palette.brandText else palette.warningText
                            )
                        }
                    }

                    TemplateBentoGrid(
                        selected = selectedTemplate,
                        readyTemplates = readyTemplates,
                        onSelect = onSelectTemplate
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                            .background(palette.brand)
                            .clickable(enabled = !isRewriting, onClick = onRewriteClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                        ) {
                            Icon(
                                imageVector = if (hasApiKey) Icons.Outlined.AutoAwesome else Icons.Outlined.Key,
                                contentDescription = null,
                                tint = palette.onBrand,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    !hasApiKey -> "Gắn API Key để viết lại"
                                    isRewriting -> "Đang viết lại..."
                                    else -> "Viết lại · ${selectedTemplate.label}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onBrand
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentTabContent(
    meeting: MeetingEntity,
    selectedTemplate: RewriteTemplate,
    activeDoc: MeetingDocumentEntity?,
    docsMap: Map<RewriteTemplate, MeetingDocumentEntity>,
    hasApiKey: Boolean,
    modelLabel: String,
    isRewriting: Boolean,
    onSelectTemplate: (RewriteTemplate) -> Unit,
    onOpenSettings: () -> Unit,
    onRewrite: () -> Unit,
    onCopy: (String, String) -> Unit,
    onShareText: (String, String) -> Unit,
    onExportMarkdown: (String, String, String) -> Unit,
    onExportDocx: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    val readySet = docsMap.filterValues { it.status == DocumentStatus.READY }.keys

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid1_5)
        ) {
            TemplateBentoGrid(
                selected = selectedTemplate,
                readyTemplates = readySet,
                onSelect = onSelectTemplate
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = DesignTokens.Grid2, end = DesignTokens.Grid2, bottom = DesignTokens.Grid2),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
        ) {
            if (isRewriting) {
                item {
                    Surface(
                        color = palette.brandContainer,
                        shape = RoundedCornerShape(DesignTokens.RadiusCard),
                        border = BorderStroke(DesignTokens.Hairline, palette.brand.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(DesignTokens.Grid2),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
                        ) {
                            CircularProgressIndicator(
                                color = palette.brand,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Đang viết \"${selectedTemplate.label}\" bằng $modelLabel...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.brandText
                            )
                        }
                    }
                }
            }

            when {
                activeDoc == null -> {
                    item {
                        Surface(
                            color = palette.surface,
                            shape = RoundedCornerShape(DesignTokens.RadiusCard),
                            border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                            shadowElevation = DesignTokens.ElevationCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Grid3),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
                            ) {
                                Text(
                                    text = selectedTemplate.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink
                                )
                                Text(
                                    text = selectedTemplate.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary
                                )
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = DesignTokens.MinTouchTarget)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                        .background(palette.brand)
                                        .clickable(enabled = !isRewriting && meeting.transcriptText.isNotBlank(), onClick = onRewrite)
                                        .padding(horizontal = DesignTokens.Grid2),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (hasApiKey) "Tạo bằng $modelLabel" else "Gắn API Key để tạo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onBrand
                                    )
                                }
                            }
                        }
                    }
                }
                activeDoc.status == DocumentStatus.PENDING_NETWORK -> {
                    item {
                        Surface(
                            color = palette.warningContainer,
                            shape = RoundedCornerShape(DesignTokens.RadiusCard),
                            border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Grid2),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
                            ) {
                                Text(
                                    text = "Đang chờ kết nối mạng",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.warningText
                                )
                                Text(
                                    text = activeDoc.errorMessage
                                        ?: "Không thể gửi yêu cầu viết lại. Bản gỡ băng gốc vẫn an toàn trên máy.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.ink
                                )
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = DesignTokens.MinTouchTarget)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                        .background(palette.brand)
                                        .clickable(enabled = !isRewriting, onClick = onRewrite)
                                        .padding(horizontal = DesignTokens.Grid2),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Thử viết lại ngay", style = MaterialTheme.typography.labelLarge, color = palette.onBrand)
                                }
                            }
                        }
                    }
                }
                activeDoc.status == DocumentStatus.ERROR -> {
                    item {
                        Surface(
                            color = palette.accentContainer,
                            shape = RoundedCornerShape(DesignTokens.RadiusCard),
                            border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Grid2),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
                            ) {
                                Text(
                                    text = "Lỗi gọi AI API",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.accentText
                                )
                                Text(
                                    text = activeDoc.errorMessage ?: "Vui lòng kiểm tra lại API Key trong Cài đặt.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.ink
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = DesignTokens.MinTouchTarget)
                                            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                            .background(palette.brand)
                                            .clickable(enabled = !isRewriting, onClick = onRewrite)
                                            .padding(horizontal = DesignTokens.Grid2),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Thử lại", style = MaterialTheme.typography.labelLarge, color = palette.onBrand)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = DesignTokens.MinTouchTarget)
                                            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                            .background(palette.surface)
                                            .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusControl))
                                            .clickable(onClick = onOpenSettings)
                                            .padding(horizontal = DesignTokens.Grid2),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Mở Cài đặt", style = MaterialTheme.typography.labelLarge, color = palette.ink)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        Surface(
                            color = palette.surface,
                            shape = RoundedCornerShape(DesignTokens.RadiusCard),
                            border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                            shadowElevation = DesignTokens.ElevationCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Grid2),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selectedTemplate.label} · ${ApiSettingsStore.friendlyModelLabel(activeDoc.modelUsed)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onRewrite,
                                        enabled = !isRewriting,
                                        modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
                                    ) {
                                        Text("Tạo lại", color = palette.brandText, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
                                MarkdownReader(markdown = activeDoc.contentMarkdown)
                            }
                        }
                    }
                }
            }
        }

        if (activeDoc != null && activeDoc.status == DocumentStatus.READY) {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                shadowElevation = DesignTokens.ElevationDock,
                border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.Grid2, vertical = DesignTokens.Grid1_5),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExportActionButton(
                        label = "Chép",
                        icon = Icons.Outlined.ContentCopy,
                        onClick = { onCopy(meeting.title, activeDoc.contentMarkdown) },
                        modifier = Modifier.weight(1f)
                    )
                    ExportActionButton(
                        label = "Chia sẻ",
                        icon = Icons.Outlined.Share,
                        onClick = { onShareText(meeting.title, activeDoc.contentMarkdown) },
                        modifier = Modifier.weight(1f)
                    )
                    ExportActionButton(
                        label = ".md",
                        icon = Icons.Outlined.Description,
                        onClick = { onExportMarkdown(meeting.title, selectedTemplate.fileSuffix, activeDoc.contentMarkdown) },
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                            .background(palette.brand)
                            .clickable {
                                onExportDocx(meeting.title, selectedTemplate.fileSuffix, activeDoc.contentMarkdown)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Xuất .docx",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onBrand
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateBentoGrid(
    selected: RewriteTemplate,
    readyTemplates: Set<RewriteTemplate>,
    onSelect: (RewriteTemplate) -> Unit
) {
    val rows = RewriteTemplate.entries.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)) {
        for (row in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
            ) {
                for (tpl in row) {
                    TemplateBentoTile(
                        template = tpl,
                        isSelected = tpl == selected,
                        isReady = readyTemplates.contains(tpl),
                        onClick = { onSelect(tpl) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateBentoTile(
    template: RewriteTemplate,
    isSelected: Boolean,
    isReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    val icon: ImageVector = when (template) {
        RewriteTemplate.MEETING_MINUTES -> Icons.Outlined.Description
        RewriteTemplate.EXECUTIVE_SUMMARY -> Icons.Outlined.Summarize
        RewriteTemplate.ACTION_ITEMS -> Icons.Outlined.Checklist
        RewriteTemplate.QUICK_REPORT -> Icons.Outlined.Bolt
    }
    Surface(
        color = if (isSelected) palette.brandContainer else palette.surface,
        shape = RoundedCornerShape(DesignTokens.RadiusControl),
        border = BorderStroke(
            if (isSelected) 1.5.dp else DesignTokens.Hairline,
            if (isSelected) palette.brand else palette.hairline
        ),
        modifier = modifier
            .heightIn(min = DesignTokens.MinTouchTarget)
            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = DesignTokens.Grid1_5, vertical = DesignTokens.Grid1),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) palette.brandText else palette.inkSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = template.shortLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) palette.brandText else palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isReady) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Đã tạo",
                    tint = palette.successText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ExportActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Box(
        modifier = modifier
            .heightIn(min = DesignTokens.MinTouchTarget)
            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
            .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusControl))
            .background(palette.surfaceSubtle)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = palette.ink, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.ink)
        }
    }
}

@Composable
private fun EditContextDialog(
    initialTitle: String,
    initialParticipants: String,
    initialTerms: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val palette = SoHopTheme.palette
    var title by remember { mutableStateOf(initialTitle) }
    var participants by remember { mutableStateOf(initialParticipants) }
    var terms by remember { mutableStateOf(initialTerms) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("Ngữ cảnh cuộc họp", color = palette.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tiêu đề") },
                    singleLine = true,
                    shape = RoundedCornerShape(DesignTokens.RadiusControl),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = participants,
                    onValueChange = { participants = it },
                    label = { Text("Người tham dự") },
                    singleLine = true,
                    shape = RoundedCornerShape(DesignTokens.RadiusControl),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = terms,
                    onValueChange = { terms = it },
                    label = { Text("Thuật ngữ riêng") },
                    singleLine = true,
                    shape = RoundedCornerShape(DesignTokens.RadiusControl),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), participants.trim(), terms.trim()) },
                modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
            ) {
                Text("Lưu", color = palette.brandText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = DesignTokens.MinTouchTarget)
            ) {
                Text("Hủy", color = palette.inkSecondary)
            }
        }
    )
}

private fun formatTs(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%02d:%02d".format(m, s)
}
