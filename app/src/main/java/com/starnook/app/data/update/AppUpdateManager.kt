package com.starnook.app.data.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.starnook.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class AppReleaseInfo(
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestRelease: AppReleaseInfo?) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

data class UpdateDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

sealed interface ApkInstallLaunchResult {
    data object Launched : ApkInstallLaunchResult
    data object NeedsInstallPermission : ApkInstallLaunchResult
    data class Error(val message: String) : ApkInstallLaunchResult
}

/**
 * Zero-cost Direct In-App Updater powered by public GitHub Releases.
 * Checks the latest signed APK release, downloads it with live progress,
 * verifies ZIP/APK magic bytes, and triggers Android's native Package Installer.
 */
class AppUpdateManager(
    private val latestReleaseApiUrl: String = DEFAULT_LATEST_RELEASE_API_URL,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val metadataClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .followRedirects(true)
        .followSslRedirects(true)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(latestReleaseApiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "StarNook-Android/$currentVersionName")
            .get()
            .build()

        runCatching {
            metadataClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error(
                        if (response.code == 403 || response.code == 429) {
                            "Update server rate limit reached. Try again shortly."
                        } else {
                            "Update check failed (HTTP ${response.code})"
                        },
                    )
                }

                val root = json.parseToJsonElement(raw).jsonObject
                val rawTag = root["tag_name"]?.jsonPrimitive?.content.orEmpty().trim()
                val normalizedVersion = normalizeVersion(rawTag)
                if (normalizedVersion.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Invalid release metadata received.")
                }

                val title = root["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "StarNook v$normalizedVersion"
                val notes = root["body"]?.jsonPrimitive?.content.orEmpty().trim()
                val htmlUrl = root["html_url"]?.jsonPrimitive?.content.orEmpty().ifBlank { DEFAULT_RELEASES_PAGE_URL }
                val publishedAt = root["published_at"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }

                val apkAsset = root["assets"]?.jsonArray
                    ?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }
                    ?.firstOrNull { asset ->
                        asset["name"]?.jsonPrimitive?.content.orEmpty().endsWith(".apk", ignoreCase = true)
                    }

                val release = AppReleaseInfo(
                    versionName = normalizedVersion,
                    title = title,
                    releaseNotes = notes,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                    apkFileName = apkAsset?.get("name")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                    apkSizeBytes = apkAsset?.get("size")?.jsonPrimitive?.longOrNull ?: 0L,
                    publishedAt = publishedAt,
                )

                if (compareSemanticVersions(release.versionName, currentVersionName) > 0) {
                    UpdateCheckResult.UpdateAvailable(release)
                } else {
                    UpdateCheckResult.UpToDate(
                        currentVersion = normalizeVersion(currentVersionName),
                        latestRelease = release,
                    )
                }
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.localizedMessage ?: "Unable to reach update server.")
        }
    }

    suspend fun downloadUpdateApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (UpdateDownloadProgress) -> Unit,
    ): Result<File> = downloadUpdateApkToDir(
        updatesDir = File(context.cacheDir, "updates"),
        release = release,
        onProgress = onProgress,
    )

    suspend fun downloadUpdateApkToDir(
        updatesDir: File,
        release: AppReleaseInfo,
        onProgress: (UpdateDownloadProgress) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("No APK asset attached to this release."))

        runCatching {
            updatesDir.mkdirs()
            // Clean up any stale partial or older APK files before downloading
            updatesDir.listFiles()?.forEach { old -> old.delete() }

            val safeVersion = release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(updatesDir, "starnook-v$safeVersion.apk")

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "StarNook-Android/$currentVersionName")
                .get()
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: error("Empty download response")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes

                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                var lastReportMs = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportMs = now
                                onProgress(UpdateDownloadProgress(downloadedBytes = downloaded, totalBytes = totalBytes))
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(UpdateDownloadProgress(downloadedBytes = downloaded, totalBytes = if (totalBytes > 0L) totalBytes else downloaded))
            }

            if (!isValidApkFile(targetFile)) {
                targetFile.delete()
                error("Downloaded file failed APK integrity verification.")
            }
            targetFile
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!apkFile.exists() || !isValidApkFile(apkFile)) {
            return ApkInstallLaunchResult.Error("Update package not found or invalid.")
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            return ApkInstallLaunchResult.NeedsInstallPermission
        }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallLaunchResult.Launched
        }.getOrElse { err ->
            ApkInstallLaunchResult.Error(err.localizedMessage ?: "Unable to launch package installer.")
        }
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    companion object {
        const val DEFAULT_LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/Safeman-nassiry/starnook/releases/latest"
        const val DEFAULT_RELEASES_PAGE_URL =
            "https://github.com/Safeman-nassiry/starnook/releases/latest"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+').trim()

        /**
         * Returns > 0 if [remoteVersion] is newer than [localVersion], 0 if equal, < 0 if older.
         */
        fun compareSemanticVersions(remoteVersion: String, localVersion: String): Int {
            val remoteParts = normalizeVersion(remoteVersion).split('.').map { it.toIntOrNull() ?: 0 }
            val localParts = normalizeVersion(localVersion).split('.').map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, localParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r != l) return r.compareTo(l)
            }
            return 0
        }

        internal fun isValidApkFile(file: File): Boolean {
            if (!file.exists() || file.length() < 4L) return false
            val header = ByteArray(2)
            val read = runCatching {
                file.inputStream().use { it.read(header) }
            }.getOrDefault(0)
            // APK files are ZIP archives starting with 'P' (0x50), 'K' (0x4B)
            return read == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
        }
    }
}
