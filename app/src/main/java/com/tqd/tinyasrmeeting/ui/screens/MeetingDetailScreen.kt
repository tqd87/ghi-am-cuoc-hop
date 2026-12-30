package com.tqd.tinyasrmeeting.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.tqd.tinyasrmeeting.data.export.TranscriptMarkdownFormatter
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.service.RecordingForegroundService
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassActionGroup
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassActionGroupItem
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassCapsuleButton
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassDock
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassIconButton
import com.tqd.tinyasrmeeting.ui.components.MarkdownReader
import com.tqd.tinyasrmeeting.ui.components.SpecularCard
import com.tqd.tinyasrmeeting.ui.components.StudioBackdrop
import com.tqd.tinyasrmeeting.ui.components.StudioSectionHeader
import com.tqd.tinyasrmeeting.ui.components.StudioSegmentedControl
import com.tqd.tinyasrmeeting.ui.components.StudioTextField
import com.tqd.tinyasrmeeting.ui.components.VerticalHairline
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
    val hasApiKey = remember(apiSettings) { ApiSettingsStore.isConfigured(apiSettings) }
    val showAiWorkspace = hasApiKey || documents.isNotEmpty()
    val modelLabel = remember(apiSettings.model) { ApiSettingsStore.friendlyModelLabel(apiSettings.model) }

    // Raw .md-first: always open directly on the calm reading transcript view.
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedTemplate by remember { mutableStateOf(RewriteTemplate.MEETING_MINUTES) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showOptionalAiDialog by remember { mutableStateOf(false) }

    val docsMap = remember(documents) { documents.associateBy { it.template } }
    val activeDoc = docsMap[selectedTemplate]

    LaunchedEffect(showAiWorkspace) {
        if (!showAiWorkspace) {
            activeTab = 0
        }
    }

    LaunchedEffect(documents.size) {
        val newest = documents.maxByOrNull { it.updatedAtMs }
        if (newest != null && newest.status != DocumentStatus.READY && activeTab == 1) {
            selectedTemplate = newest.template
        }
    }

    StudioBackdrop(isRecording = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            // Unified Liquid Glass Top Toolbar
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Quay lại",
                        onClick = onBack
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = meeting.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val durPart = RecordingForegroundService.formatElapsed(meeting.durationMs)
                        Text(
                            text = durPart + if (meeting.participants.isNotBlank()) " · ${meeting.participants}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    LiquidGlassActionGroup {
                        LiquidGlassActionGroupItem(
                            icon = Icons.Outlined.Edit,
                            contentDescription = "Sửa ngữ cảnh",
                            onClick = { showEditDialog = true }
                        )
                        if (meeting.status == MeetingStatus.TRANSCRIBED || meeting.status == MeetingStatus.FAILED) {
                            VerticalHairline(height = 20.dp)
                            LiquidGlassActionGroupItem(
                                icon = Icons.Outlined.Refresh,
                                contentDescription = "Gỡ băng lại",
                                onClick = onRetranscribe
                            )
                        }
                        if (!showAiWorkspace && meeting.status == MeetingStatus.TRANSCRIBED && meeting.transcriptText.isNotBlank()) {
                            VerticalHairline(height = 20.dp)
                            LiquidGlassActionGroupItem(
                                icon = Icons.Outlined.AutoAwesome,
                                contentDescription = "Viết lại bằng AI (Tùy chọn)",
                                tint = palette.brandText,
                                onClick = { showOptionalAiDialog = true }
                            )
                        }
                    }
                }

                // Sliding Liquid Glass Lens tabs appear ONLY when user configured AI or already has AI docs
                if (showAiWorkspace) {
                    StudioSegmentedControl(
                        options = listOf(
                            "Bản gỡ băng",
                            "Văn bản AI (${documents.count { it.status == DocumentStatus.READY }})"
                        ),
                        selectedIndex = activeTab,
                        onSelect = { activeTab = it },
                        modifier = Modifier.padding(
                            start = DesignTokens.Grid2,
                            end = DesignTokens.Grid2,
                            top = 2.dp,
                            bottom = 8.dp
                        )
                    )
                }
            }

            if (activeTab == 0 || !showAiWorkspace) {
                TranscriptTabContent(
                    meeting = meeting,
                    segments = segments,
                    hasApiKey = hasApiKey,
                    onCopyRaw = { onCopy(meeting.title, meeting.transcriptText) },
                    onShareRaw = {
                        onShareText(meeting.title, TranscriptMarkdownFormatter.format(meeting, segments))
                    },
                    onExportRawMarkdown = {
                        onExportMarkdown(
                            meeting.title,
                            "go-bang",
                            TranscriptMarkdownFormatter.format(meeting, segments)
                        )
                    },
                    onOpenAiTab = { activeTab = 1 },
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

    if (showOptionalAiDialog) {
        OptionalAiDialog(
            onDismiss = { showOptionalAiDialog = false },
            onOpenSettings = {
                showOptionalAiDialog = false
                onOpenSettings()
            }
        )
    }
}

@Composable
private fun TranscriptTabContent(
    meeting: MeetingEntity,
    segments: List<TranscriptSegment>,
    hasApiKey: Boolean,
    onCopyRaw: () -> Unit,
    onShareRaw: () -> Unit,
    onExportRawMarkdown: () -> Unit,
    onOpenAiTab: () -> Unit,
    onRetryTranscribe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasTranscript = meeting.status == MeetingStatus.TRANSCRIBED && meeting.transcriptText.isNotBlank()

    Box(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = DesignTokens.Grid2,
                end = DesignTokens.Grid2,
                top = 6.dp,
                bottom = if (hasTranscript) 104.dp + navBarBottom else 24.dp + navBarBottom
            ),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
        ) {
            if (meeting.status == MeetingStatus.TRANSCRIBING) {
                item {
                    val pct = (meeting.progress * 100).toInt().coerceIn(0, 99)
                    SpecularCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(DesignTokens.Grid2),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Đang gỡ băng ngoại tuyến ($pct%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink
                            )
                            Text(
                                text = "tinyasr (vi.tzf, beam=4) đang xử lý. Âm thanh luôn ở lại trên điện thoại.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                            LinearProgressIndicator(
                                progress = { meeting.progress.coerceIn(0.02f, 1f) },
                                color = palette.brand,
                                trackColor = palette.brandContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                            )
                        }
                    }
                }
            } else if (meeting.status == MeetingStatus.FAILED) {
                item {
                    SpecularCard(
                        accentBorderColor = palette.accentRecord.copy(alpha = 0.55f),
                        containerTopColor = palette.accentContainer,
                        containerBottomColor = palette.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(DesignTokens.Grid2),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                modifier = Modifier
                                    .heightIn(min = DesignTokens.MinTouchTarget)
                                    .widthIn(min = DesignTokens.MinTouchTarget)
                            ) {
                                Text("Thử gỡ băng lại", color = palette.accentText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else if (meeting.transcriptText.isBlank()) {
                item {
                    SpecularCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Không nhận diện được lời nói trong bản ghi âm này.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(DesignTokens.Grid3)
                        )
                    }
                }
            } else {
                item {
                    val wordCount = remember(meeting.transcriptText) {
                        meeting.transcriptText.trim().split(Regex("\\s+")).size
                    }
                    val visibleSegments = remember(segments) { segments.filter { it.text.isNotBlank() } }
                    SpecularCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(DesignTokens.Grid2),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StudioSectionHeader(
                                title = "$wordCount TỪ · TINYASR VI",
                                trailing = if (visibleSegments.isNotEmpty()) "${visibleSegments.size} ĐOẠN" else null
                            )
                            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)

                            if (visibleSegments.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    for (seg in visibleSegments) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusChip))
                                                    .border(
                                                        DesignTokens.Hairline,
                                                        palette.hairlineStrong,
                                                        RoundedCornerShape(DesignTokens.RadiusChip)
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = TranscriptMarkdownFormatter.formatTimestamp(seg.startSec),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.brandText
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

        // Sleek Floating Liquid Glass Raw Export Dock (no permanent AI deck blocking the text!)
        if (hasTranscript) {
            LiquidGlassDock(
                glowColor = palette.glowBrand,
                shape = RoundedCornerShape(DesignTokens.RadiusPill),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassActionGroup {
                        LiquidGlassActionGroupItem(
                            icon = Icons.Outlined.ContentCopy,
                            contentDescription = "Sao chép bản gỡ băng",
                            onClick = onCopyRaw
                        )
                        VerticalHairline(height = 20.dp)
                        LiquidGlassActionGroupItem(
                            icon = Icons.Outlined.Share,
                            contentDescription = "Chia sẻ bản gỡ băng",
                            onClick = onShareRaw
                        )
                    }

                    LiquidGlassCapsuleButton(
                        label = if (hasApiKey) ".md" else "Tải .md",
                        icon = Icons.Outlined.Download,
                        luminousFillColor = palette.brand,
                        contentColor = palette.onBrand,
                        onClick = onExportRawMarkdown,
                        modifier = Modifier.weight(1f)
                    )

                    if (hasApiKey) {
                        LiquidGlassCapsuleButton(
                            label = "AI",
                            icon = Icons.Outlined.AutoAwesome,
                            contentColor = palette.brandText,
                            onClick = onOpenAiTab,
                            modifier = Modifier.weight(0.95f)
                        )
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
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val readyDoc = activeDoc?.takeIf { it.status == DocumentStatus.READY }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DesignTokens.Grid2, vertical = 10.dp)
            ) {
                TemplatePrecisionGrid(
                    selected = selectedTemplate,
                    readyTemplates = readySet,
                    onSelect = onSelectTemplate
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = DesignTokens.Grid2,
                    end = DesignTokens.Grid2,
                    bottom = if (readyDoc != null) 104.dp + navBarBottom else 24.dp + navBarBottom
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1_5)
            ) {
                if (isRewriting) {
                    item {
                        SpecularCard(
                            accentBorderColor = palette.brand.copy(alpha = 0.55f),
                            containerTopColor = palette.brandContainer,
                            containerBottomColor = palette.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(DesignTokens.Grid2),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                            SpecularCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(DesignTokens.Grid3),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    LiquidGlassCapsuleButton(
                                        label = if (hasApiKey) "Tạo bằng $modelLabel" else "Thêm API Key trong Cài đặt",
                                        icon = Icons.Outlined.AutoAwesome,
                                        luminousFillColor = palette.brand,
                                        contentColor = palette.onBrand,
                                        enabled = !isRewriting && meeting.transcriptText.isNotBlank(),
                                        onClick = onRewrite
                                    )
                                }
                            }
                        }
                    }
                    activeDoc.status == DocumentStatus.PENDING_NETWORK -> {
                        item {
                            SpecularCard(
                                accentBorderColor = palette.warningText.copy(alpha = 0.50f),
                                containerTopColor = palette.warningContainer,
                                containerBottomColor = palette.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(DesignTokens.Grid2),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    LiquidGlassCapsuleButton(
                                        label = "Thử viết lại ngay",
                                        luminousFillColor = palette.brand,
                                        contentColor = palette.onBrand,
                                        enabled = !isRewriting,
                                        onClick = onRewrite
                                    )
                                }
                            }
                        }
                    }
                    activeDoc.status == DocumentStatus.ERROR -> {
                        item {
                            SpecularCard(
                                accentBorderColor = palette.accentRecord.copy(alpha = 0.55f),
                                containerTopColor = palette.accentContainer,
                                containerBottomColor = palette.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(DesignTokens.Grid2),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        LiquidGlassCapsuleButton(
                                            label = "Thử lại",
                                            luminousFillColor = palette.brand,
                                            contentColor = palette.onBrand,
                                            enabled = !isRewriting,
                                            onClick = onRewrite
                                        )
                                        LiquidGlassCapsuleButton(
                                            label = "Mở Cài đặt",
                                            onClick = onOpenSettings
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        item {
                            SpecularCard(
                                containerTopColor = palette.surfaceSubtle,
                                containerBottomColor = palette.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "MODEL · ${ApiSettingsStore.friendlyModelLabel(activeDoc.modelUsed)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onRewrite,
                                        enabled = !isRewriting,
                                        modifier = Modifier
                                            .heightIn(min = DesignTokens.MinTouchTarget)
                                            .widthIn(min = DesignTokens.MinTouchTarget)
                                    ) {
                                        Text(
                                            if (hasApiKey) "Tạo lại" else "Cài đặt AI",
                                            color = palette.brandText,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            MarkdownReader(
                                markdown = activeDoc.contentMarkdown,
                                templateLabel = selectedTemplate.label
                            )
                        }
                    }
                }
            }
        }

        // Floating Liquid Glass AI Export Dock (uniform 48dp capsule row, >= 8dp gaps)
        if (readyDoc != null) {
            LiquidGlassDock(
                glowColor = palette.glowSapphire,
                shape = RoundedCornerShape(DesignTokens.RadiusPill),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassActionGroup {
                        LiquidGlassActionGroupItem(
                            icon = Icons.Outlined.ContentCopy,
                            contentDescription = "Sao chép văn bản AI",
                            onClick = { onCopy(meeting.title, readyDoc.contentMarkdown) }
                        )
                        VerticalHairline(height = 20.dp)
                        LiquidGlassActionGroupItem(
                            icon = Icons.Outlined.Share,
                            contentDescription = "Chia sẻ văn bản AI",
                            onClick = { onShareText(meeting.title, readyDoc.contentMarkdown) }
                        )
                    }

                    LiquidGlassCapsuleButton(
                        label = ".md",
                        icon = Icons.Outlined.Download,
                        contentColor = palette.brandText,
                        onClick = {
                            onExportMarkdown(meeting.title, selectedTemplate.fileSuffix, readyDoc.contentMarkdown)
                        },
                        modifier = Modifier.weight(0.95f)
                    )

                    LiquidGlassCapsuleButton(
                        label = ".docx",
                        luminousFillColor = palette.ctaPrimary,
                        contentColor = palette.onCtaPrimary,
                        onClick = {
                            onExportDocx(meeting.title, selectedTemplate.fileSuffix, readyDoc.contentMarkdown)
                        },
                        modifier = Modifier.weight(1.05f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplatePrecisionGrid(
    selected: RewriteTemplate,
    readyTemplates: Set<RewriteTemplate>,
    onSelect: (RewriteTemplate) -> Unit
) {
    val rows = RewriteTemplate.entries.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (tpl in row) {
                    TemplatePrecisionTile(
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
private fun TemplatePrecisionTile(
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
    SpecularCard(
        shape = RoundedCornerShape(DesignTokens.RadiusControl),
        containerTopColor = if (isSelected) palette.brandContainer else palette.surfaceSubtle,
        containerBottomColor = if (isSelected) palette.brandContainer.copy(alpha = 0.85f) else palette.surface,
        accentBorderColor = if (isSelected) palette.brand else palette.hairlineStrong,
        borderWidth = if (isSelected) 1.5.dp else DesignTokens.Hairline,
        onClick = onClick,
        modifier = modifier
            .heightIn(min = DesignTokens.MinTouchTarget)
            .widthIn(min = DesignTokens.MinTouchTarget)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) palette.brandText else palette.inkSecondary,
                modifier = Modifier.size(17.dp)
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
private fun OptionalAiDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = SoHopTheme.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceTop,
        title = {
            Text(
                "Viết lại bằng AI (Tùy chọn)",
                color = palette.ink
            )
        },
        text = {
            Text(
                "Bạn có thể xuất tệp .md thô hoàn toàn ngoại tuyến mà không cần API Key. Nếu muốn AI tự tóm tắt biên bản hoặc tách đầu việc, hãy thêm API Key trong Cài đặt.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        },
        confirmButton = {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .heightIn(min = DesignTokens.MinTouchTarget)
                    .widthIn(min = DesignTokens.MinTouchTarget)
            ) {
                Text("Mở Cài đặt", color = palette.brandText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = DesignTokens.MinTouchTarget)
                    .widthIn(min = DesignTokens.MinTouchTarget)
            ) {
                Text("Để sau", color = palette.inkSecondary)
            }
        }
    )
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
        containerColor = palette.surfaceTop,
        title = { Text("Ngữ cảnh cuộc họp", color = palette.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Tiêu đề",
                    placeholder = "Tên cuộc họp"
                )
                StudioTextField(
                    value = participants,
                    onValueChange = { participants = it },
                    label = "Người tham dự",
                    placeholder = "Ví dụ: Minh, Lan, Hùng"
                )
                StudioTextField(
                    value = terms,
                    onValueChange = { terms = it },
                    label = "Thuật ngữ riêng",
                    placeholder = "Ví dụ: KPI, OKR, CRM"
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), participants.trim(), terms.trim()) },
                modifier = Modifier
                    .heightIn(min = DesignTokens.MinTouchTarget)
                    .widthIn(min = DesignTokens.MinTouchTarget)
            ) {
                Text("Lưu", color = palette.brandText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = DesignTokens.MinTouchTarget)
                    .widthIn(min = DesignTokens.MinTouchTarget)
            ) {
                Text("Hủy", color = palette.inkSecondary)
            }
        }
    )
}
