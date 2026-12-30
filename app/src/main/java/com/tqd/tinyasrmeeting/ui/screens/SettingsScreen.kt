package com.tqd.tinyasrmeeting.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.sp
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.data.llm.LlmPreset
import com.tqd.tinyasrmeeting.data.llm.ThemeMode
import com.tqd.tinyasrmeeting.ui.components.HairlineIconButton
import com.tqd.tinyasrmeeting.ui.components.PulsingBeacon
import com.tqd.tinyasrmeeting.ui.components.SpecularCard
import com.tqd.tinyasrmeeting.ui.components.StudioBackdrop
import com.tqd.tinyasrmeeting.ui.components.StudioSectionHeader
import com.tqd.tinyasrmeeting.ui.components.StudioSegmentedControl
import com.tqd.tinyasrmeeting.ui.components.StudioStepHeader
import com.tqd.tinyasrmeeting.ui.components.StudioTextField
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import kotlinx.coroutines.launch

/**
 * Zero-friction Obsidian AI Studio Setup Screen:
 * 1. Pick a pre-configured AI provider (defaults to OpenCode Go · deepseek-v4.1-flash-fast)
 * 2. Paste API Key (1 tap from clipboard)
 * 3. Tap "Lưu & Kiểm tra kết nối"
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

    val themeOrder = remember { listOf(ThemeMode.DARK, ThemeMode.SYSTEM, ThemeMode.LIGHT) }

    fun selectPreset(preset: LlmPreset) {
        selectedProviderId = preset.id
        statusMsg = null
        if (!preset.isCustom) {
            baseUrl = preset.baseUrl
            model = preset.defaultModel
            advancedExpanded = false
        } else {
            val matchesBuiltIn = ApiSettingsStore.PRESETS.any { !it.isCustom && it.baseUrl == baseUrl.trim().trimEnd('/') }
            if (matchesBuiltIn) {
                baseUrl = ""
                model = ""
            }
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

    StudioBackdrop(isRecording = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HairlineIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Quay lại",
                        onClick = onBack
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cài đặt AI Studio",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.ink
                        )
                        Text(
                            text = "Chọn hãng cấu hình sẵn · Chỉ dán API Key",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(DesignTokens.Grid2),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
            ) {
                // STEP 1: Provider Precision Grid
                SpecularCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioStepHeader(step = "1", title = "Chọn nhà cung cấp AI")
                        val rows = ApiSettingsStore.PRESETS.chunked(2)
                        for (row in rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (preset in row) {
                                    ProviderStudioTile(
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

                // STEP 2: Single API Key input + Paste + Model chips + Save & Test
                SpecularCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioStepHeader(step = "2", title = "Dán API Key (${selectedPreset.name})")

                        StudioTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            placeholder = selectedPreset.keyPlaceholder,
                            label = "API Key",
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false
                            ),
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
                                        },
                                        modifier = Modifier.size(DesignTokens.MinTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "Dán từ bộ nhớ tạm",
                                            tint = palette.brandText,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { showKey = !showKey },
                                        modifier = Modifier.size(DesignTokens.MinTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Hiện hoặc ẩn khóa",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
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

                        if (selectedPreset.models.isNotEmpty()) {
                            HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)
                            StudioSectionHeader(title = "MODEL ĐANG DÙNG")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (opt in selectedPreset.models) {
                                    val chosen = model == opt.id
                                    SpecularCard(
                                        shape = RoundedCornerShape(DesignTokens.RadiusControl),
                                        containerTopColor = if (chosen) palette.brandContainer else palette.surfaceSubtle,
                                        containerBottomColor = if (chosen) palette.brandContainer.copy(alpha = 0.85f) else palette.surface,
                                        accentBorderColor = if (chosen) palette.brand else palette.hairlineStrong,
                                        borderWidth = if (chosen) 1.5.dp else DesignTokens.Hairline,
                                        onClick = { model = opt.id },
                                        modifier = Modifier
                                            .heightIn(min = DesignTokens.MinTouchTarget)
                                            .widthIn(min = DesignTokens.MinTouchTarget)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                            Text(
                                                text = opt.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (chosen) palette.brandText else palette.ink
                                            )
                                            Text(
                                                text = opt.note,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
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
                                    .border(
                                        DesignTokens.Hairline,
                                        if (ok) palette.successText.copy(alpha = 0.35f) else palette.accentRecord.copy(alpha = 0.45f),
                                        RoundedCornerShape(DesignTokens.RadiusControl)
                                    )
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (ok) palette.successText else palette.accentText
                                )
                            }
                        }

                        // Primary luminous CTA
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = DesignTokens.MinTouchTarget)
                                .widthIn(min = DesignTokens.MinTouchTarget)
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                        // Secondary hairline save
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = DesignTokens.MinTouchTarget)
                                .widthIn(min = DesignTokens.MinTouchTarget)
                                .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                .background(palette.surfaceSubtle)
                                .border(
                                    DesignTokens.Hairline,
                                    palette.hairlineStrong,
                                    RoundedCornerShape(DesignTokens.RadiusControl)
                                )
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
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                StudioTextField(
                                    value = baseUrl,
                                    onValueChange = { baseUrl = it },
                                    label = "Base URL (OpenAI-compatible)",
                                    placeholder = "https://...",
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        autoCorrectEnabled = false
                                    )
                                )
                                StudioTextField(
                                    value = model,
                                    onValueChange = { model = it },
                                    label = "Model ID",
                                    placeholder = "Ví dụ: qwen3-32b",
                                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false)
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
                SpecularCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioSectionHeader(title = "GIAO DIỆN & LƯU TRỮ")
                        StudioSegmentedControl(
                            options = themeOrder.map { it.label },
                            selectedIndex = themeOrder.indexOf(themeMode).coerceAtLeast(0),
                            onSelect = { idx ->
                                val mode = themeOrder[idx]
                                themeMode = mode
                                onSaveThemeMode(mode)
                            }
                        )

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
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onBrand,
                                    checkedTrackColor = palette.brand,
                                    uncheckedThumbColor = palette.inkSecondary,
                                    uncheckedTrackColor = palette.surfaceSubtle,
                                    uncheckedBorderColor = palette.hairlineStrong
                                )
                            )
                        }
                    }
                }

                // Attribution & Version
                SpecularCard(
                    containerTopColor = palette.surfaceSubtle,
                    containerBottomColor = palette.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Sổ Họp v1.2.0 · Obsidian Studio",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.ink,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tác giả: DũngTQ - 0976202028",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "STT ngoại tuyến: dkaraush/tinyasr (vi.tzf, Silero VAD, tinypar.tpar) — GPL-3.0-or-later. Thiết kế lọc qua gemini-decisions từ Qiaomu UI Learn (Kestrel, Overdrive Audio, Windlass, Vaultic, Almanac).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }
                Spacer(Modifier.height(DesignTokens.Grid2))
            }
        }
    }
}

@Composable
private fun ProviderStudioTile(
    preset: LlmPreset,
    isSelected: Boolean,
    hasSavedKey: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoHopTheme.palette
    SpecularCard(
        shape = RoundedCornerShape(DesignTokens.RadiusControl),
        containerTopColor = if (isSelected) palette.brandContainer else palette.surfaceSubtle,
        containerBottomColor = if (isSelected) palette.brandContainer.copy(alpha = 0.85f) else palette.surface,
        accentBorderColor = if (isSelected) palette.brand else palette.hairlineStrong,
        borderWidth = if (isSelected) 1.5.dp else DesignTokens.Hairline,
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 78.dp)
            .widthIn(min = DesignTokens.MinTouchTarget)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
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
                    PulsingBeacon(color = palette.successText, active = isSelected, size = 7.dp)
                }
            }
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            preset.badge?.let { badge ->
                Box(
                    modifier = Modifier
                        .background(
                            if (isSelected) palette.surface.copy(alpha = 0.85f) else palette.champagneContainer,
                            RoundedCornerShape(DesignTokens.RadiusPill)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isSelected) palette.brandText else palette.champagne
                    )
                }
            }
        }
    }
}
