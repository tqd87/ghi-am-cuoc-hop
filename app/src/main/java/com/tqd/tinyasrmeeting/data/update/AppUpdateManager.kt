package com.tqd.tinyasrmeeting.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.tqd.tinyasrmeeting.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val manifest: UpdateManifest) : UpdateUiState
    data class Downloading(
        val manifest: UpdateManifest,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateUiState
    data class Verifying(val manifest: UpdateManifest) : UpdateUiState
    data class NeedsInstallPermission(
        val manifest: UpdateManifest,
        val apkFile: File
    ) : UpdateUiState
    data class ReadyToInstall(
        val manifest: UpdateManifest,
        val apkFile: File
    ) : UpdateUiState
    data class Error(
        val message: String,
        val manifest: UpdateManifest? = null
    ) : UpdateUiState
}

/**
 * Checks Cloudflare R2/Worker manifest (`latest.json`), streams APK updates to cache,
 * verifies exact size & SHA-256 before launching the Android package installer, and cleans up
 * stale APKs on launch.
 */
class AppUpdateManager(
    private val manifestUrl: String = BuildConfig.UPDATE_MANIFEST_URL,
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    private val deviceSdkInt: Int = Build.VERSION.SDK_INT,
    private val requireHttps: Boolean = true,
    private val client: OkHttpClient = defaultClient()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun dismiss() {
        _state.value = UpdateUiState.Idle
    }

    fun markNeedsInstallPermission(manifest: UpdateManifest, apkFile: File) {
        _state.value = UpdateUiState.NeedsInstallPermission(manifest, apkFile)
    }

    fun markReadyToInstall(manifest: UpdateManifest, apkFile: File) {
        _state.value = UpdateUiState.ReadyToInstall(manifest, apkFile)
    }

    fun markError(message: String, manifest: UpdateManifest? = null) {
        _state.value = UpdateUiState.Error(message, manifest)
    }

    fun cleanupStaleApks(cacheDir: File) {
        val dir = File(cacheDir, UPDATES_DIR_NAME)
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun checkForUpdate(silent: Boolean) {
        val current = _state.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading || current is UpdateUiState.Verifying) {
            return
        }
        val parsedManifestUrl = manifestUrl.trim().toHttpUrlOrNull()
        if (parsedManifestUrl == null || (requireHttps && !parsedManifestUrl.isHttps)) {
            _state.value = if (silent) {
                UpdateUiState.Idle
            } else {
                UpdateUiState.Error("Địa chỉ kiểm tra cập nhật không hợp lệ.")
            }
            return
        }

        if (!silent) {
            _state.value = UpdateUiState.Checking
        }

        val outcome = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(parsedManifestUrl)
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (requireHttps && !resp.request.url.isHttps) {
                        throw SecurityException("Chuyển hướng không an toàn (không phải HTTPS).")
                    }
                    if (!resp.isSuccessful) {
                        throw IOException("Máy chủ trả HTTP ${resp.code}.")
                    }
                    val body = resp.body?.string()
                        ?: throw IOException("Phản hồi manifest rỗng.")
                    val manifest = json.decodeFromString<UpdateManifest>(body)
                    UpdateValidator.evaluate(
                        manifest = manifest,
                        currentVersionCode = currentVersionCode,
                        deviceSdkInt = deviceSdkInt,
                        requireHttps = requireHttps
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) {
                    if (_state.value is UpdateUiState.Checking) {
                        _state.value = UpdateUiState.Idle
                    }
                    throw err
                }
            }
        }

        outcome.fold(
            onSuccess = { eval ->
                _state.value = when (eval) {
                    is UpdateEvaluation.Available -> UpdateUiState.Available(eval.manifest)
                    UpdateEvaluation.UpToDate -> if (silent) UpdateUiState.Idle else UpdateUiState.UpToDate
                    is UpdateEvaluation.IncompatibleSdk -> if (silent) {
                        UpdateUiState.Idle
                    } else {
                        UpdateUiState.Error("Bản mới yêu cầu Android API ${eval.minSdk} trở lên.")
                    }
                    is UpdateEvaluation.Invalid -> if (silent) {
                        UpdateUiState.Idle
                    } else {
                        UpdateUiState.Error(eval.reason)
                    }
                }
            },
            onFailure = { err ->
                _state.value = if (silent) {
                    UpdateUiState.Idle
                } else {
                    UpdateUiState.Error(err.message ?: "Không thể kiểm tra cập nhật. Kiểm tra kết nối mạng.")
                }
            }
        )
    }

    suspend fun downloadUpdate(manifest: UpdateManifest, cacheDir: File) {
        val current = _state.value
        if (current is UpdateUiState.Downloading || current is UpdateUiState.Verifying) return

        if (!UpdateValidator.isValidDownloadUrl(manifest.apkUrl, requireHttps = requireHttps)) {
            _state.value = UpdateUiState.Error("Liên kết tải APK phải dùng HTTPS hợp lệ.", manifest)
            return
        }

        val updatesDir = File(cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        val targetFile = File(updatesDir, UpdateValidator.safeApkFileName(manifest.versionName, manifest.versionCode))
        val partFile = File(updatesDir, "${targetFile.name}.part")
        val expectedSha = manifest.sha256.trim().lowercase()

        // Reuse already verified cached APK without re-downloading.
        val cachedValid = withContext(Dispatchers.IO) {
            if (!targetFile.exists()) return@withContext false
            if (manifest.sizeBytes > 0L && targetFile.length() != manifest.sizeBytes) return@withContext false
            runCatching { computeFileSha256(targetFile) == expectedSha }.getOrDefault(false)
        }
        if (cachedValid) {
            _state.value = UpdateUiState.ReadyToInstall(manifest, targetFile)
            return
        }

        _state.value = UpdateUiState.Downloading(manifest, 0L, manifest.sizeBytes)

        val result = withContext(Dispatchers.IO) {
            runCatching {
                runCatching { partFile.delete() }
                val req = Request.Builder()
                    .url(manifest.apkUrl)
                    .get()
                    .build()

                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L

                client.newCall(req).execute().use { resp ->
                    if (requireHttps && !resp.request.url.isHttps) {
                        throw SecurityException("Chuyển hướng tải APK không an toàn (không phải HTTPS).")
                    }
                    if (!resp.isSuccessful) {
                        throw IOException("Tải bản cập nhật thất bại (HTTP ${resp.code}).")
                    }
                    val body = resp.body ?: throw IOException("Không nhận được dữ liệu tệp APK.")
                    val contentLen = body.contentLength()
                    val total = if (contentLen > 0L) contentLen else manifest.sizeBytes
                    var lastReportBytes = 0L
                    var lastReportMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { out ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (downloaded - lastReportBytes >= PROGRESS_STEP_BYTES || now - lastReportMs >= PROGRESS_STEP_MS) {
                                    lastReportBytes = downloaded
                                    lastReportMs = now
                                    _state.value = UpdateUiState.Downloading(manifest, downloaded, total)
                                }
                            }
                            out.fd.sync()
                        }
                    }
                }

                _state.value = UpdateUiState.Verifying(manifest)

                if (manifest.sizeBytes > 0L && downloaded != manifest.sizeBytes) {
                    throw IOException("Dung lượng tải về không khớp (${downloaded} / ${manifest.sizeBytes} bytes).")
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (actualSha != expectedSha) {
                    throw SecurityException("Xác thực SHA-256 không khớp. Tệp đã bị hủy để đảm bảo an toàn.")
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!partFile.renameTo(targetFile)) {
                    throw IOException("Không thể hoàn tất tệp cài đặt trong bộ nhớ tạm.")
                }
                targetFile
            }.onFailure { err ->
                runCatching { partFile.delete() }
                if (err is CancellationException) {
                    val s = _state.value
                    if (s is UpdateUiState.Downloading || s is UpdateUiState.Verifying) {
                        _state.value = UpdateUiState.Available(manifest)
                    }
                    throw err
                }
            }
        }

        result.fold(
            onSuccess = { verifiedFile ->
                _state.value = UpdateUiState.ReadyToInstall(manifest, verifiedFile)
            },
            onFailure = { err ->
                _state.value = UpdateUiState.Error(
                    err.message ?: "Không thể tải bản cập nhật. Vui lòng thử lại.",
                    manifest
                )
            }
        )
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val UPDATES_DIR_NAME = "updates"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val PROGRESS_STEP_BYTES = 256 * 1024L
        private const val PROGRESS_STEP_MS = 100L

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
