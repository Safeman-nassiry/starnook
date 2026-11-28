package com.starnook.app.data.update

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.nio.file.Files

class AppUpdateManagerTest {

    private lateinit var server: MockWebServer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("starnook-update-test").toFile()
        server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    @Test
    fun semanticVersionComparisonHandlesMajorMinorPatchAndPrefixes() {
        assertTrue(AppUpdateManager.compareSemanticVersions("v3.4.0", "3.3.0") > 0)
        assertTrue(AppUpdateManager.compareSemanticVersions("3.10.0", "3.9.9") > 0)
        assertEquals(0, AppUpdateManager.compareSemanticVersions("v3.4.0", "3.4.0"))
        assertTrue(AppUpdateManager.compareSemanticVersions("3.2.5", "3.4.0") < 0)
        assertEquals(0, AppUpdateManager.compareSemanticVersions("3.4.0-rc1", "3.4.0"))
    }

    @Test
    fun checkForUpdateReturnsUpdateAvailableWithApkAsset() = runTest {
        val apkUrl = "http://127.0.0.1:${server.port}/download/StarNook-v3.5.0-release.apk"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "tag_name": "v3.5.0",
                      "name": "StarNook v3.5.0",
                      "body": "Direct updater and speed improvements.",
                      "html_url": "https://github.com/Safeman-nassiry/starnook/releases/tag/v3.5.0",
                      "published_at": "2026-11-29T10:00:00Z",
                      "assets": [
                        {
                          "name": "StarNook-v3.5.0-release.apk",
                          "size": 45600000,
                          "browser_download_url": "$apkUrl"
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )

        val manager = AppUpdateManager(
            latestReleaseApiUrl = "http://127.0.0.1:${server.port}/releases/latest",
            currentVersionName = "3.4.0",
        )
        val result = manager.checkForUpdate()
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val release = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("3.5.0", release.versionName)
        assertEquals(apkUrl, release.apkDownloadUrl)
        assertEquals(45600000L, release.apkSizeBytes)
    }

    @Test
    fun checkForUpdateReturnsUpToDateWhenSameVersion() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"tag_name":"v3.4.0","name":"StarNook v3.4.0","body":"","html_url":"https://example.com","assets":[]}"""),
        )
        val manager = AppUpdateManager(
            latestReleaseApiUrl = "http://127.0.0.1:${server.port}/releases/latest",
            currentVersionName = "3.4.0",
        )
        val result = manager.checkForUpdate()
        assertTrue(result is UpdateCheckResult.UpToDate)
    }

    @Test
    fun downloadUpdateApkStreamsFileReportsProgressAndValidatesZipHeader() = runTest {
        val fakeApkBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(8192) { 0x42 }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", fakeApkBytes.size.toString())
                .setBody(Buffer().write(fakeApkBytes)),
        )

        val manager = AppUpdateManager(
            latestReleaseApiUrl = "http://127.0.0.1:${server.port}/releases/latest",
            currentVersionName = "3.4.0",
        )
        val release = AppReleaseInfo(
            versionName = "3.5.0",
            title = "StarNook v3.5.0",
            releaseNotes = "Notes",
            htmlUrl = "https://example.com",
            apkDownloadUrl = "http://127.0.0.1:${server.port}/StarNook-v3.5.0.apk",
            apkFileName = "StarNook-v3.5.0.apk",
            apkSizeBytes = fakeApkBytes.size.toLong(),
            publishedAt = null,
        )

        val progressUpdates = mutableListOf<UpdateDownloadProgress>()
        val downloaded = manager.downloadUpdateApkToDir(tempDir, release) { progressUpdates += it }
        assertTrue(downloaded.isSuccess)
        val apkFile = downloaded.getOrThrow()
        assertTrue(apkFile.exists())
        assertEquals(fakeApkBytes.size.toLong(), apkFile.length())
        assertTrue(progressUpdates.isNotEmpty())
        assertEquals(1f, progressUpdates.last().fraction, 0.01f)
    }
}
