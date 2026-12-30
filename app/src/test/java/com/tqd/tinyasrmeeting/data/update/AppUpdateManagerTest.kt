package com.tqd.tinyasrmeeting.data.update

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class AppUpdateManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun validatorHandlesAvailableUpToDateIncompatibleAndInvalidManifests() {
        val goodSha = "a".repeat(64)
        val base = UpdateManifest(
            versionCode = 6,
            versionName = "1.4.0",
            apkUrl = "https://so-hop-updates.ngulongyquan.workers.dev/releases/so-hop-v1.4.0-arm64.apk",
            sha256 = goodSha,
            sizeBytes = 1024L,
            minSdk = 26
        )
        assertTrue(UpdateValidator.evaluate(base, currentVersionCode = 5, deviceSdkInt = 34) is UpdateEvaluation.Available)
        assertEquals(UpdateEvaluation.UpToDate, UpdateValidator.evaluate(base, currentVersionCode = 6, deviceSdkInt = 34))
        assertEquals(UpdateEvaluation.UpToDate, UpdateValidator.evaluate(base, currentVersionCode = 7, deviceSdkInt = 34))
        assertTrue(UpdateValidator.evaluate(base.copy(minSdk = 35), currentVersionCode = 5, deviceSdkInt = 34) is UpdateEvaluation.IncompatibleSdk)
        assertTrue(UpdateValidator.evaluate(base.copy(apkUrl = "http://insecure.example.com/a.apk"), 5, 34, requireHttps = true) is UpdateEvaluation.Invalid)
        assertTrue(UpdateValidator.evaluate(base.copy(sha256 = "not-a-sha"), 5, 34) is UpdateEvaluation.Invalid)
        assertTrue(UpdateValidator.evaluate(base.copy(versionCode = 0), 5, 34) is UpdateEvaluation.Invalid)
    }

    @Test
    fun defaultHttpsPolicyRejectsHttpManifestAndDownloadUrl() = runTest {
        val manager = AppUpdateManager(
            manifestUrl = server.url("/latest.json").toString(),
            currentVersionCode = 5,
            deviceSdkInt = 34,
            requireHttps = true
        )
        manager.checkForUpdate(silent = false)
        assertTrue(manager.state.value is UpdateUiState.Error)
        assertEquals(0, server.requestCount)

        val httpManifest = UpdateManifest(
            versionCode = 6,
            versionName = "1.4.0",
            apkUrl = server.url("/releases/app.apk").toString(),
            sha256 = "b".repeat(64)
        )
        manager.downloadUpdate(httpManifest, tempFolder.root)
        assertTrue(manager.state.value is UpdateUiState.Error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun checkDownloadVerifyAndReuseCachedApkSucceeds() = runTest {
        val apkBytes = "fake-apk-binary-payload-for-sha-test".repeat(100).toByteArray()
        val digest = sha256(apkBytes)
        val apkUrl = server.url("/releases/so-hop-v1.4.0-arm64.apk").toString()
        val manifestJson = """
            {
              "versionCode": 6,
              "versionName": "1.4.0",
              "apkUrl": "$apkUrl",
              "sha256": "$digest",
              "sizeBytes": ${apkBytes.size},
              "minSdk": 26,
              "releaseNotes": "Cập nhật thử nghiệm"
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(manifestJson))
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(apkBytes)))

        val manager = AppUpdateManager(
            manifestUrl = server.url("/latest.json").toString(),
            currentVersionCode = 5,
            deviceSdkInt = 34,
            requireHttps = false
        )

        manager.checkForUpdate(silent = true)
        val avail = manager.state.value as UpdateUiState.Available
        assertEquals(6, avail.manifest.versionCode)

        manager.downloadUpdate(avail.manifest, tempFolder.root)
        val ready = manager.state.value as UpdateUiState.ReadyToInstall
        assertTrue(ready.apkFile.exists())
        assertEquals(apkBytes.size.toLong(), ready.apkFile.length())
        assertEquals(2, server.requestCount)

        // Calling downloadUpdate again reuses the verified cached file with zero extra HTTP calls.
        manager.downloadUpdate(avail.manifest, tempFolder.root)
        assertTrue(manager.state.value is UpdateUiState.ReadyToInstall)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun sha256MismatchAndSizeMismatchDeletePartFileAndReportError() = runTest {
        val apkBytes = "corrupted-bytes".toByteArray()
        val badManifest = UpdateManifest(
            versionCode = 6,
            versionName = "1.4.0",
            apkUrl = server.url("/releases/bad.apk").toString(),
            sha256 = sha256("expected-different-bytes".toByteArray()),
            sizeBytes = apkBytes.size.toLong(),
            minSdk = 26
        )

        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(apkBytes)))
        val manager = AppUpdateManager(
            manifestUrl = server.url("/latest.json").toString(),
            currentVersionCode = 5,
            deviceSdkInt = 34,
            requireHttps = false
        )
        manager.downloadUpdate(badManifest, tempFolder.root)
        assertTrue(manager.state.value is UpdateUiState.Error)
        val updatesDir = File(tempFolder.root, AppUpdateManager.UPDATES_DIR_NAME)
        assertTrue(updatesDir.listFiles().orEmpty().isEmpty())

        // Size mismatch
        val wrongSizeManifest = badManifest.copy(
            sha256 = sha256(apkBytes),
            sizeBytes = apkBytes.size.toLong() + 10L
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(apkBytes)))
        manager.downloadUpdate(wrongSizeManifest, tempFolder.root)
        assertTrue(manager.state.value is UpdateUiState.Error)
        assertTrue(updatesDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun silentCheckSwallowsErrorsWhileManualCheckReportsError() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        val manager = AppUpdateManager(
            manifestUrl = server.url("/latest.json").toString(),
            currentVersionCode = 5,
            deviceSdkInt = 34,
            requireHttps = false
        )
        manager.checkForUpdate(silent = true)
        assertEquals(UpdateUiState.Idle, manager.state.value)

        server.enqueue(MockResponse().setResponseCode(500))
        manager.checkForUpdate(silent = false)
        assertTrue(manager.state.value is UpdateUiState.Error)
    }

    @Test
    fun cleanupStaleApksRemovesLeftoverApkAndPartFiles() {
        val dir = File(tempFolder.root, AppUpdateManager.UPDATES_DIR_NAME).apply { mkdirs() }
        val apk = File(dir, "old.apk").apply { writeText("x") }
        val part = File(dir, "old.apk.part").apply { writeText("y") }
        val keep = File(dir, "notes.txt").apply { writeText("z") }

        AppUpdateManager(requireHttps = false).cleanupStaleApks(tempFolder.root)
        assertFalse(apk.exists())
        assertFalse(part.exists())
        assertTrue(keep.exists())
    }
}
