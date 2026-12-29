package com.tqd.tinyasrmeeting.ui.screens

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
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.tqd.tinyasrmeeting.data.llm.ApiSettings
import com.tqd.tinyasrmeeting.data.llm.ApiSettingsStore
import com.tqd.tinyasrmeeting.data.llm.ThemeMode
import com.tqd.tinyasrmeeting.ui.theme.DesignTokens
import com.tqd.tinyasrmeeting.ui.theme.SoHopTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    initialSettings: ApiSettings,
    onBack: () -> Unit,
    onSave: (ApiSettings) -> Unit,
    onTestConnection: suspend (ApiSettings) -> Result<String>
) {
    val palette = SoHopTheme.palette
    val scope = rememberCoroutineScope()
    var baseUrl by remember { mutableStateOf(initialSettings.baseUrl) }
    var model by remember { mutableStateOf(initialSettings.model) }
    var apiKey by remember { mutableStateOf(initialSettings.apiKey) }
    var themeMode by remember { mutableStateOf(initialSettings.themeMode) }
    var deleteAudio by remember { mutableStateOf(initialSettings.deleteAudioAfterTranscribe) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.ink,
        unfocusedBorderColor = palette.hairline,
        focusedTextColor = palette.ink,
        unfocusedTextColor = palette.ink,
        focusedLabelColor = palette.ink,
        unfocusedLabelColor = palette.inkSecondary,
        cursorColor = palette.ink
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
            Text(
                text = "Cài đặt",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.ink
            )
        }
        HorizontalDivider(thickness = DesignTokens.Hairline, color = palette.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(DesignTokens.Grid2),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
        ) {
            // Cloud LLM section
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(DesignTokens.RadiusCard),
                border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(DesignTokens.Grid2),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
                ) {
                    Text(
                        text = "CLOUD LLM API (OPENAI-COMPATIBLE)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                    ) {
                        for (preset in ApiSettingsStore.PRESETS) {
                            val active = baseUrl.trimEnd('/') == preset.baseUrl
                            Box(
                                modifier = Modifier
                                    .heightIn(min = DesignTokens.MinTouchTarget)
                                    .clip(RoundedCornerShape(DesignTokens.RadiusChip))
                                    .background(if (active) palette.ink else palette.surfaceSubtle)
                                    .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusChip))
                                    .clickable {
                                        baseUrl = preset.baseUrl
                                        model = preset.defaultModel
                                    }
                                    .padding(horizontal = DesignTokens.Grid2),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) palette.onInk else palette.ink
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Model") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (mã hóa Android Keystore)") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Hiện/ẩn khóa",
                                    tint = palette.inkSecondary
                                )
                            }
                        },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Âm thanh luôn ở lại trên điện thoại. Chỉ văn bản gỡ băng được gửi lên API khi bạn bấm viết lại.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )

                    statusMsg?.let { (ok, msg) ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (ok) palette.successContainer else palette.accentContainer,
                                    RoundedCornerShape(DesignTokens.RadiusChip)
                                )
                                .padding(DesignTokens.Grid1)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (ok) palette.successText else palette.accentText
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = DesignTokens.MinTouchTarget)
                                .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusControl))
                                .background(palette.surfaceSubtle)
                                .clickable(enabled = !testing) {
                                    val draft = ApiSettings(baseUrl, model, apiKey, themeMode, deleteAudio)
                                    testing = true
                                    statusMsg = null
                                    scope.launch {
                                        val res = onTestConnection(draft)
                                        testing = false
                                        statusMsg = res.fold(
                                            onSuccess = { true to it },
                                            onFailure = { false to (it.message ?: "Không kết nối được") }
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (testing) "Đang kiểm tra..." else "Kiểm tra kết nối",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.ink
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = DesignTokens.MinTouchTarget)
                                .clip(RoundedCornerShape(DesignTokens.RadiusControl))
                                .background(palette.ink)
                                .clickable {
                                    onSave(ApiSettings(baseUrl, model, apiKey, themeMode, deleteAudio))
                                    statusMsg = true to "Đã lưu cấu hình an toàn."
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Lưu cài đặt",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onInk
                            )
                        }
                    }
                }
            }

            // Appearance & Storage section
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(DesignTokens.RadiusCard),
                border = BorderStroke(DesignTokens.Hairline, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(DesignTokens.Grid2),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Grid2)
                ) {
                    Text(
                        text = "GIAO DIỆN & LƯU TRỮ",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Grid1)
                    ) {
                        for (mode in ThemeMode.entries) {
                            val selected = mode == themeMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = DesignTokens.MinTouchTarget)
                                    .clip(RoundedCornerShape(DesignTokens.RadiusChip))
                                    .background(if (selected) palette.ink else palette.surfaceSubtle)
                                    .border(DesignTokens.Hairline, palette.hairline, RoundedCornerShape(DesignTokens.RadiusChip))
                                    .clickable {
                                        themeMode = mode
                                        onSave(ApiSettings(baseUrl, model, apiKey, mode, deleteAudio))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 2,
                                    color = if (selected) palette.onInk else palette.ink
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = DesignTokens.Grid2)) {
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
                                onSave(ApiSettings(baseUrl, model, apiKey, themeMode, it))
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
                        text = "SỔ HỌP v1.0 · NỘI BỘ",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.ink,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Nhận dạng giọng nói: dkaraush/tinyasr (vi.tzf, Silero VAD, tinypar.tpar) — giấy phép GPL-3.0-or-later. Thiết kế giao diện: Swiss-Minimalist (Qiaomu UI Learn).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }
            Spacer(Modifier.height(DesignTokens.Grid2))
        }
    }
}
