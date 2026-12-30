package com.tqd.tinyasrmeeting.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.data.llm.LlmPreset
import com.tqd.tinyasrmeeting.data.llm.ThemeMode
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import kotlinx.coroutines.launch

/**
 * Zero-friction SaaS Provider Setup Screen (Qiaomu UI Learn Bento Grid + Toggle Group + Pills):
 * 1. Pick a pre-configured AI provider (defaults to OpenCode Go · deepseek-v4.1-flash-fast)
 * 2. Paste API Key (1 tap from clipboard)
 * 3. Tap "Lưu & Kiểm tra kết nối"
 * Advanced Base URL & custom Model ID stay tucked away unless "Máy chủ riêng" is chosen.
 */
@Composable
fun SettingsScreen(
    initialSettings: ApiSettings,
    loadKeyForProvider: (String) -> String,
    onBack: () -> Unit,
    onSave: (ApiSettings) -> Result<ApiSettings>,
    onSaveThemeMode: (ThemeMode) -> Unit,
    onSaveDeleteAudio: (Boolean) -> Unit,
    onTestConnection: suspend (ApiSettings) -> Result<String>
) {
    val palette = SoHopTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedProviderId by remember { mutableStateOf(initialSettings.providerId) }
    val selectedPreset = remember(selectedProviderId) {
        ApiSettingsStore.presetById(selectedProviderId) ?: ApiSettingsStore.PRESETS.first()
    }
    var baseUrl by remember { mutableStateOf(initialSettings.baseUrl) }
    var model by remember { mutableStateOf(initialSettings.model) }
    var apiKey by remember { mutableStateOf(initialSettings.apiKey) }
    var configuredIds by remember { mutableStateOf(initialSettings.configuredProviderIds) }
    var themeMode by remember { mutableStateOf(initialSettings.themeMode) }
    var deleteAudio by remember { mutableStateOf(initialSettings.deleteAudioAfterTranscribe) }
    var showKey by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(selectedPreset.isCustom) }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.brand,
        unfocusedBorderColor = palette.hairline,
        focusedTextColor = palette.ink,
        unfocusedTextColor = palette.ink,
        focusedLabelColor = palette.brandText,
        unfocusedLabelColor = palette.inkSecondary,
        cursorColor = palette.brand
    )

    fun selectPreset(preset: LlmPreset) {
        selectedProviderId = preset.id
        statusMsg = null
        if (!preset.isCustom) {
            baseUrl = preset.baseUrl
            model = preset.defaultModel
            advancedExpanded = false
        } else {
            advancedExpanded = true
        }
        apiKey = loadKeyForProvider(preset.id)
    }

    fun buildDraft(): ApiSettings = ApiSettings(
        providerId = selectedProviderId,
        baseUrl = baseUrl.trim(),
        model = model.trim(),
        apiKey = apiKey.trim(),
        configuredProviderIds = configuredIds,
        themeMode = themeMode,
        deleteAudioAfterTranscribe = deleteAudio
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Quay lại", tint = palette.ink)
                    }
                    Column {
                        Text(
                            text = "Cài đặt AI & Ứng dụng",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.ink
                        )
                        Text(
                            text = "Chọn hãng đã cấu hình sẵn rồi dán API Key",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                    }
                }
                HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(DesignTokens.Grid2),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
        ) {
            // STEP 1: Pre-configured SaaS Provider Bento Grid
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
                    StepHeader(step = "1", title = "Chọn nhà cung cấp AI")
                    val rows = ApiSettingsStore.PRESETS.chunked(2)
                    for (row in rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                        ) {
                            for (preset in row) {
                                ProviderBentoCard(
                                    preset = preset,
                                    isSelected = preset.id == selectedProviderId,
                                    hasSavedKey = configuredIds.contains(preset.id),
                                    onClick = { selectPreset(preset) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (row.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // STEP 2: Single API Key input + Paste + Save & Test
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
                    StepHeader(step = "2", title = "Dán API Key (${selectedPreset.name})")

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key") },
                        placeholder = { Text(selectedPreset.keyPlaceholder) },
                        singleLine = true,
                        shape = RoundedCornerShape(DesignTokens.RadiusControl),
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                        if (!clipText.isNullOrEmpty()) {
                                            apiKey = clipText
                                            statusMsg = null
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentPaste,
                                        contentDescription = "Dán từ bộ nhớ tạm",
                                        tint = palette.brandText
                                    )
                                }
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Hiện hoặc ẩn khóa",
                                        tint = palette.inkSecondary
                                    )
                                }
                            }
                        },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = selectedPreset.keyHelpText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }

                    // Model quick chips (pre-selected, zero typing needed)
                    if (selectedPreset.models.isNotEmpty()) {
                        HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
                        Text(
                            text = "MODEL ĐANG DÙNG",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                        ) {
                            for (opt in selectedPreset.models) {
                                val chosen = model == opt.id
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = DesignTokens.MinTouchTarget)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                        .background(if (chosen) palette.brandContainer else palette.surfaceSubtle)
                                        .border(
                                            if (chosen) 1.5.dp else DesignTokens.Hairline,
                                            if (chosen) palette.brand else palette.hairline,
                                            RoundedCornerShape(DesignTokens.RadiusControl)
                                        )
                                        .clickable { model = opt.id }
                                        .padding(horizontal = DesignTokens.Grid1_5, vertical = DesignTokens.Grid1),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column {
                                        Text(
                                            text = opt.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (chosen) palette.brandText else palette.ink
                                        )
                                        Text(
                                            text = opt.note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (chosen) palette.brandText else palette.inkSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    statusMsg?.let { (ok, msg) ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (ok) palette.successContainer else palette.accentContainer,
                                    RoundedCornerShape(DesignTokens.RadiusControl)
                                )
                                .padding(DesignTokens.Grid1_5)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (ok) palette.successText else palette.accentText
                            )
                        }
                    }

                    // Primary Save & Test action
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                            .background(palette.brand)
                            .clickable(enabled = !busy) {
                                val draft = buildDraft()
                                val saveRes = onSave(draft)
                                val saved = saveRes.getOrElse { err ->
                                    statusMsg = false to (err.message ?: "Không thể lưu cấu hình.")
                                    return@clickable
                                }
                                baseUrl = saved.baseUrl
                                model = saved.model
                                apiKey = saved.apiKey
                                configuredIds = saved.configuredProviderIds
                                busy = true
                                statusMsg = null
                                scope.launch {
                                    val testRes = onTestConnection(saved)
                                    busy = false
                                    statusMsg = testRes.fold(
                                        onSuccess = { true to "Đã lưu & $it" },
                                        onFailure = { false to "Đã lưu nhưng lỗi kiểm tra: ${it.message ?: "Không kết nối được"}" }
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    color = palette.onBrand,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = if (busy) "Đang kiểm tra kết nối..." else "Lưu & Kiểm tra kết nối",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onBrand
                            )
                        }
                    }

                    // Secondary save without network call
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                            .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusControl))
                            .background(palette.surfaceSubtle)
                            .clickable(enabled = !busy) {
                                val draft = buildDraft()
                                val saveRes = onSave(draft)
                                saveRes.fold(
                                    onSuccess = { saved ->
                                        baseUrl = saved.baseUrl
                                        model = saved.model
                                        apiKey = saved.apiKey
                                        configuredIds = saved.configuredProviderIds
                                        statusMsg = true to "Đã lưu cấu hình ${selectedPreset.name} an toàn trên máy."
                                    },
                                    onFailure = { err ->
                                        statusMsg = false to (err.message ?: "Không thể lưu cấu hình.")
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Chỉ lưu (không kiểm tra mạng)",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.ink
                        )
                    }

                    // Collapsed Advanced Endpoint accordion (auto-open for custom)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = DesignTokens.MinTouchTarget)
                            .clickable { advancedExpanded = !advancedExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tùy chỉnh nâng cao (Base URL & Model ID)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = palette.inkSecondary
                        )
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)) {
                            OutlinedTextField(
                                value = baseUrl,
                                onValueChange = { baseUrl = it },
                                label = { Text("Base URL (OpenAI-compatible)") },
                                singleLine = true,
                                shape = RoundedCornerShape(DesignTokens.RadiusControl),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = model,
                                onValueChange = { model = it },
                                label = { Text("Model ID") },
                                singleLine = true,
                                shape = RoundedCornerShape(DesignTokens.RadiusControl),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Text(
                        text = "Âm thanh cuộc họp luôn ở lại trên máy. Chỉ văn bản gỡ băng được gửi lên ${selectedPreset.name} khi bạn bấm viết lại.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }

            // Appearance & Storage card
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
                    Text(
                        text = "GIAO DIỆN & LƯU TRỮ",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceSubtle, RoundedCornerShape(DesignTokens.RadiusControl))
                            .padding(4.dp)
                    ) {
                        for (mode in ThemeMode.entries) {
                            val selected = mode == themeMode
                            Surface(
                                color = if (selected) palette.surface else androidx.compose.ui.graphics.Color.Transparent,
                                shape = RoundedCornerShape(DesignTokens.RadiusChip),
                                shadowElevation = if (selected) DesignTokens.ElevationCard else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = DesignTokens.MinTouchTarget)
                                    .clip(RoundedCornerShape(DesignTokens.RadiusChip))
                                    .clickable {
                                        themeMode = mode
                                        onSaveThemeMode(mode)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.brandText else palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = DesignTokens.Grid2)
                        ) {
                            Text(
                                text = "Tự xóa tệp ghi âm sau khi gỡ băng",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink
                            )
                            Text(
                                text = "Tiết kiệm khoảng 115 MB mỗi giờ họp. Giữ nguyên bản chữ.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                        Switch(
                            checked = deleteAudio,
                            onCheckedChange = {
                                deleteAudio = it
                                onSaveDeleteAudio(it)
                            }
                        )
                    }
                }
            }

            // Attribution & License
            Surface(
                color = palette.surfaceSubtle,
                shape = RoundedCornerShape(DesignTokens.RadiusCard),
                border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(DesignTokens.Grid2),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.GridHalf)
                ) {
                    Text(
                        text = "Sổ Họp v1.1.0 · Nội bộ",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "STT ngoại tuyến: dkaraush/tinyasr (vi.tzf, Silero VAD, tinypar.tpar) — giấy phép GPL-3.0-or-later. Giao diện: Modern SaaS Bento (Qiaomu UI Learn).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }
            Spacer(Modifier.height(DesignTokens.Grid2))
        }
    }
}

@Composable
private fun StepHeader(step: String, title: String) {
    val palette = SoHopTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(palette.brand, RoundedCornerShape(DesignTokens.RadiusPill)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBrand,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink
        )
    }
}

@Composable
private fun ProviderBentoCard(
    preset: LlmPreset,
    isSelected: Boolean,
    hasSavedKey: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    Surface(
        color = if (isSelected) palette.brandContainer else palette.surfaceSubtle,
        shape = RoundedCornerShape(DesignTokens.RadiusControl),
        border = BorderStroke(
            if (isSelected) 1.5.dp else DesignTokens.Hairline,
            if (isSelected) palette.brand else palette.hairline
        ),
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(DesignTokens.RadiusControl))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(DesignTokens.Grid1_5),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) palette.brandText else palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hasSavedKey) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Đã lưu khóa",
                        tint = palette.successText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            preset.badge?.let { badge ->
                Box(
                    modifier = Modifier
                        .background(
                            if (isSelected) palette.surface else palette.brandContainer,
                            RoundedCornerShape(DesignTokens.RadiusPill)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.brandText
                    )
                }
            }
        }
    }
}
