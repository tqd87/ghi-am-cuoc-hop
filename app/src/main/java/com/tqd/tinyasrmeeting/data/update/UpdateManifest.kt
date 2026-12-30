package com.tqd.tinyasrmeeting.data.update

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Serializable
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long = 0L,
    val minSdk: Int = 26,
    val releaseNotes: String = "",
    val publishedAt: String = "",
    val author: String = ""
)

sealed interface UpdateEvaluation {
    data class Available(val manifest: UpdateManifest) : UpdateEvaluation
    data object UpToDate : UpdateEvaluation
    data class IncompatibleSdk(val minSdk: Int) : UpdateEvaluation
    data class Invalid(val reason: String) : UpdateEvaluation
}

object UpdateValidator {
    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun evaluate(
        manifest: UpdateManifest,
        currentVersionCode: Int,
        deviceSdkInt: Int,
        requireHttps: Boolean = true
    ): UpdateEvaluation {
        if (manifest.versionCode <= 0) {
            return UpdateEvaluation.Invalid("Mã phiên bản không hợp lệ.")
        }
        if (manifest.versionName.isBlank()) {
            return UpdateEvaluation.Invalid("Thiếu tên phiên bản.")
        }
        if (!SHA256_REGEX.matches(manifest.sha256.trim())) {
            return UpdateEvaluation.Invalid("Mã kiểm tra SHA-256 không hợp lệ.")
        }
        val parsedUrl = manifest.apkUrl.trim().toHttpUrlOrNull()
            ?: return UpdateEvaluation.Invalid("Đường dẫn tải APK không hợp lệ.")
        if (requireHttps && !parsedUrl.isHttps) {
            return UpdateEvaluation.Invalid("Liên kết cập nhật phải dùng HTTPS.")
        }
        if (manifest.sizeBytes < 0L) {
            return UpdateEvaluation.Invalid("Dung lượng tệp cập nhật không hợp lệ.")
        }
        if (deviceSdkInt < manifest.minSdk) {
            return UpdateEvaluation.IncompatibleSdk(manifest.minSdk)
        }
        return if (manifest.versionCode > currentVersionCode) {
            UpdateEvaluation.Available(
                manifest.copy(
                    versionName = manifest.versionName.trim(),
                    apkUrl = parsedUrl.toString(),
                    sha256 = manifest.sha256.trim().lowercase()
                )
            )
        } else {
            UpdateEvaluation.UpToDate
        }
    }

    fun isValidDownloadUrl(url: String, requireHttps: Boolean = true): Boolean {
        val parsed = url.trim().toHttpUrlOrNull() ?: return false
        return !requireHttps || parsed.isHttps
    }

    fun safeApkFileName(versionName: String, versionCode: Int): String {
        val cleaned = versionName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "update" }
        return "so-hop-v${cleaned}-${versionCode}.apk"
    }
}
