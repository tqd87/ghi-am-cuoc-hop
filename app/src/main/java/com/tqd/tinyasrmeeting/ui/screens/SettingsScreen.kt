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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tqd.tinyasrmeeting.BuildConfig
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.data.llm.GlassStyle
import com.tqd.tinyasrmeeting.data.llm.LlmPreset
import com.tqd.tinyasrmeeting.data.llm.ThemeMode
import com.tqd.tinyasrmeeting.data.update.UpdateManifest
import com.tqd.tinyasrmeeting.data.update.UpdateUiState
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassCapsuleButton
import com.tqd.tinyasrmeeting.ui.components.LiquidGlassIconButton
import com.tqd.tinyasrmeeting.ui.components.PulsingBeacon
import com.tqd.tinyasrmeeting.ui.components.SpecularCard
import com.tqd.tinyasrmeeting.ui.components.StudioBackdrop
import com.tqd.tinyasrmeeting.ui.components.StudioSectionHeader
import com.tqd.tinyasrmeeting.ui.components.StudioSegmentedControl
import com.tqd.tinyasrmeeting.ui.components.StudioStepHeader
import com.tqd.tinyasrmeeting.ui.components.StudioTextField
import com.tqd.tinyasrmeeting.ui.components.TelemetryChip
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Calm Settings screen organized around the raw `.md`-first workflow:
 * 1. Giao diện & Liquid Glass (Dark/System/Light + Glass Intensity)
 * 2. Lưu trữ & Ghi âm
 * 3. Trợ lý AI viết lại (Tùy chọn — collapsed by default, full API key setup inside)
 * 4. Thông tin & Tác giả
 */
@Composable
fun SettingsScreen(
    initialSettings: ApiSettings,
    loadKeyForProvider: (String) -> String,
    onBack: () -> Unit,
    onSave: (ApiSettings) -> Result<ApiSettings>,
    onSaveThemeMode: (ThemeMode) -> Unit,
    onSaveGlassStyle: (GlassStyle) -> Unit,
    onSaveDeleteAudio: (Boolean) -> Unit,
    onTestConnection: suspend (ApiSettings) -> Result<String>,
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onStartUpdate: (UpdateManifest) -> Unit,
    onInstallReadyUpdate: (UpdateManifest, File) -> Unit,
    onRequestInstallPermission: () -> Unit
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
    var glassStyle by remember { mutableStateOf(initialSettings.glassStyle) }
    var deleteAudio by remember { mutableStateOf(initialSettings.deleteAudioAfterTranscribe) }
    var showKey by remember { mutableStateOf(false) }
    var aiExpanded by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(selectedPreset.isCustom) }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val themeOrder = remember { listOf(ThemeMode.DARK, ThemeMode.SYSTEM, ThemeMode.LIGHT) }
    val glassOrder = remember { listOf(GlassStyle.LIQUID, GlassStyle.SUBTLE, GlassStyle.OFF) }
    val hasActiveKey = remember(selectedProviderId, baseUrl, model, apiKey) {
        ApiSettingsStore.isConfigured(
            ApiSettings(
                providerId = selectedProviderId,
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey
            )
        )
    }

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
        glassStyle = glassStyle,
        deleteAudioAfterTranscribe = deleteAudio
    )

    StudioBackdrop(isRecording = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Unified Liquid Glass Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Quay lại",
                    onClick = onBack
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cài đặt",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.ink
                    )
                    Text(
                        text = "Liquid Glass · Lưu trữ · AI tùy chọn",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = DesignTokens.Grid2, end = DesignTokens.Grid2, top = 4.dp, bottom = DesignTokens.Grid3),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
            ) {
                // 1. Appearance & Liquid Glass Controls
                SpecularCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioSectionHeader(title = "GIAO DIỆN & LIQUID GLASS")
                        StudioSegmentedControl(
                            options = themeOrder.map { it.label },
                            selectedIndex = themeOrder.indexOf(themeMode).coerceAtLeast(0),
                            onSelect = { idx ->
                                val mode = themeOrder[idx]
                                themeMode = mode
                                onSaveThemeMode(mode)
                            }
                        )
                        Text(
                            text = "Chất liệu kính (Reduced Transparency)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                        StudioSegmentedControl(
                            options = glassOrder.map { it.label },
                            selectedIndex = glassOrder.indexOf(glassStyle).coerceAtLeast(0),
                            onSelect = { idx ->
                                val style = glassOrder[idx]
                                glassStyle = style
                                onSaveGlassStyle(style)
                            }
                        )
                        Text(
                            text = "Kính lỏng chỉ đặt trên thanh điều khiển nổi; văn bản gỡ băng và thẻ nội dung luôn giữ độ tương phản sắc nét.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }

                // 2. Storage & Recording
                SpecularCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioSectionHeader(title = "LƯU TRỮ & GHI ÂM")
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
                                    text = "Tiết kiệm khoảng 115 MB mỗi giờ họp. Giữ nguyên bản chữ và tệp .md.",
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

                // 3. Optional Cloud AI Rewrite Setup (cleanly tucked inside Settings, collapsed by default)
                SpecularCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = DesignTokens.MinTouchTarget)
                                .clickable { aiExpanded = !aiExpanded }
                                .padding(DesignTokens.Grid2),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(
                                        if (hasActiveKey) palette.successContainer else palette.surfaceSubtle,
                                        RoundedCornerShape(DesignTokens.RadiusControl)
                                    )
                                    .border(
                                        DesignTokens.Hairline,
                                        if (hasActiveKey) palette.successText.copy(alpha = 0.35f) else palette.hairlineStrong,
                                        RoundedCornerShape(DesignTokens.RadiusControl)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (hasActiveKey) palette.successText else palette.inkSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Trợ lý AI viết lại",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink
                                )
                                Text(
                                    text = if (hasActiveKey) {
                                        "Đang bật · ${selectedPreset.name}"
                                    } else {
                                        "Tùy chọn — không cần nếu bạn chỉ xuất .md thô"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TelemetryChip(
                                    text = if (hasActiveKey) "ĐÃ CẤU HÌNH" else "TÙY CHỌN",
                                    bgColor = if (hasActiveKey) palette.successContainer else palette.surfaceSubtle,
                                    textColor = if (hasActiveKey) palette.successText else palette.inkSecondary,
                                    dotColor = if (hasActiveKey) palette.successText else null
                                )
                            }

                            Icon(
                                imageVector = if (aiExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (aiExpanded) "Thu gọn" else "Mở rộng",
                                tint = palette.inkSecondary
                            )
                        }

                        AnimatedVisibility(visible = aiExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = DesignTokens.Grid2,
                                        end = DesignTokens.Grid2,
                                        bottom = DesignTokens.Grid2
                                    ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)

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

                                HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)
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
                                                    contentDescription = if (showKey) "Ẩn khóa" else "Hiện khóa",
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

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = DesignTokens.MinTouchTarget)
                                        .widthIn(min = DesignTokens.MinTouchTarget)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusPill))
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

                                LiquidGlassCapsuleButton(
                                    label = "Chỉ lưu (không kiểm tra mạng)",
                                    enabled = !busy,
                                    onClick = {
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
                                    modifier = Modifier.fillMaxWidth()
                                )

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
                    }
                }

                // 4. Author, Auto-Update & Version Attribution
                SpecularCard(
                    containerTopColor = palette.surfaceSubtle,
                    containerBottomColor = palette.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Grid2),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Sổ Họp v${BuildConfig.VERSION_NAME} · Liquid Glass",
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
                                text = "STT ngoại tuyến: dkaraush/tinyasr (vi.tzf, Silero VAD, tinypar.tpar) — GPL-3.0-or-later. Thiết kế theo hệ Liquid Glass từ Qiaomu UI Learn.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }

                        HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairlineStrong)

                        StudioSectionHeader(
                            title = "CẬP NHẬT TỰ ĐỘNG · CLOUDFLARE",
                            trailing = "CODE ${BuildConfig.VERSION_CODE}"
                        )

                        val statusText = when (updateState) {
                            UpdateUiState.Idle -> "Tự động kiểm tra bản mới mỗi lần mở ứng dụng."
                            UpdateUiState.Checking -> "Đang kiểm tra bản cập nhật từ Cloudflare..."
                            UpdateUiState.UpToDate -> "Bạn đang ở phiên bản mới nhất (v${BuildConfig.VERSION_NAME})."
                            is UpdateUiState.Available -> if (updateState.manifest.sizeBytes > 0L) {
                                "Có bản mới v${updateState.manifest.versionName} (${String.format(Locale("vi", "VN"), "%.1f MB", updateState.manifest.sizeBytes / (1024.0 * 1024.0))})."
                            } else {
                                "Có bản mới v${updateState.manifest.versionName} sẵn sàng tải."
                            }
                            is UpdateUiState.Downloading -> {
                                val pct = if (updateState.totalBytes > 0L) {
                                    ((updateState.downloadedBytes.toFloat() / updateState.totalBytes.toFloat()) * 100).toInt().coerceIn(0, 100)
                                } else 0
                                "Đang tải v${updateState.manifest.versionName} ($pct%)..."
                            }
                            is UpdateUiState.Verifying -> "Đang xác thực mã SHA-256..."
                            is UpdateUiState.NeedsInstallPermission -> "Cần bật quyền cài đặt từ nguồn không xác định cho Sổ Họp."
                            is UpdateUiState.ReadyToInstall -> "Đã tải xong v${updateState.manifest.versionName} và xác thực an toàn."
                            is UpdateUiState.Error -> updateState.message
                        }

                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (updateState) {
                                is UpdateUiState.Error -> palette.accentText
                                UpdateUiState.UpToDate -> palette.successText
                                is UpdateUiState.Available,
                                is UpdateUiState.ReadyToInstall -> palette.brandText
                                is UpdateUiState.NeedsInstallPermission -> palette.warningText
                                else -> palette.inkSecondary
                            }
                        )

                        if (updateState is UpdateUiState.Downloading || updateState is UpdateUiState.Verifying) {
                            if (updateState is UpdateUiState.Downloading && updateState.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { (updateState.downloadedBytes.toFloat() / updateState.totalBytes.toFloat()).coerceIn(0.02f, 1f) },
                                    color = palette.brand,
                                    trackColor = palette.brandContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = palette.brand,
                                    trackColor = palette.brandContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(DesignTokens.RadiusPill))
                                )
                            }
                        } else {
                            when (updateState) {
                                is UpdateUiState.Available -> LiquidGlassCapsuleButton(
                                    label = "Tải & Cập nhật v${updateState.manifest.versionName}",
                                    icon = Icons.Outlined.SystemUpdate,
                                    luminousFillColor = palette.brand,
                                    contentColor = palette.onBrand,
                                    onClick = { onStartUpdate(updateState.manifest) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                is UpdateUiState.NeedsInstallPermission -> LiquidGlassCapsuleButton(
                                    label = "Cấp quyền & Cài đặt",
                                    luminousFillColor = palette.brand,
                                    contentColor = palette.onBrand,
                                    onClick = onRequestInstallPermission,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                is UpdateUiState.ReadyToInstall -> LiquidGlassCapsuleButton(
                                    label = "Cài đặt ngay v${updateState.manifest.versionName}",
                                    luminousFillColor = palette.brand,
                                    contentColor = palette.onBrand,
                                    onClick = { onInstallReadyUpdate(updateState.manifest, updateState.apkFile) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                UpdateUiState.Checking -> Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = DesignTokens.MinTouchTarget),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = palette.brand,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                else -> LiquidGlassCapsuleButton(
                                    label = if (updateState is UpdateUiState.Error && updateState.manifest != null) {
                                        "Thử tải lại bản mới"
                                    } else {
                                        "Kiểm tra cập nhật"
                                    },
                                    icon = Icons.Outlined.SystemUpdate,
                                    onClick = {
                                        if (updateState is UpdateUiState.Error && updateState.manifest != null) {
                                            onStartUpdate(updateState.manifest)
                                        } else {
                                            onCheckUpdate()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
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
                    PulsingBeacon(color = palette.successText, active = false, size = 7.dp)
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
