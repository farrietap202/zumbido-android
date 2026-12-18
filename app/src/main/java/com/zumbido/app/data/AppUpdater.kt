package com.zumbido.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.zumbido.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

@Immutable
data class UpdateReleaseInfo(
    val versionName: String,
    val title: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed interface UpdateCheckStatus {
    data object Idle : UpdateCheckStatus
    data object Checking : UpdateCheckStatus
    data class UpToDate(val currentVersion: String) : UpdateCheckStatus
    data class Available(val release: UpdateReleaseInfo) : UpdateCheckStatus
    data class Downloading(val release: UpdateReleaseInfo, val progress: Float, val downloadedMb: Float, val totalMb: Float) : UpdateCheckStatus
    data class ReadyToInstall(val release: UpdateReleaseInfo, val apkFile: File) : UpdateCheckStatus
    data class Error(val message: String) : UpdateCheckStatus
}

/**
 * Built-in OTA self-updater powered by GitHub Releases API.
 * Checks for newer versions, downloads the signed universal APK with live progress,
 * and launches Android's native Package Installer via FileProvider (phones, tablets & Android TV).
 */
class AppUpdater(
    private val context: Context,
    private val client: OkHttpClient
) {
    companion object {
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/farrietap202/zumbido-android/releases/latest"
    }

    suspend fun checkForUpdate(): UpdateCheckStatus = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Zumbido-Android/${BuildConfig.VERSION_NAME}")
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckStatus.Error("No se pudo consultar GitHub (HTTP ${resp.code})")
                }
                val raw = resp.body?.string().orEmpty()
                val obj = JSONObject(raw)
                val tagName = obj.optString("tag_name").trim()
                val remoteVersion = tagName.removePrefix("v").removePrefix("V")
                if (remoteVersion.isBlank()) {
                    return@withContext UpdateCheckStatus.UpToDate(BuildConfig.VERSION_NAME)
                }

                if (!isRemoteVersionNewer(BuildConfig.VERSION_NAME, remoteVersion)) {
                    return@withContext UpdateCheckStatus.UpToDate(BuildConfig.VERSION_NAME)
                }

                val assets = obj.optJSONArray("assets")
                var apkUrl = ""
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url")
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }
                if (apkUrl.isBlank()) {
                    return@withContext UpdateCheckStatus.UpToDate(BuildConfig.VERSION_NAME)
                }

                UpdateCheckStatus.Available(
                    UpdateReleaseInfo(
                        versionName = remoteVersion,
                        title = obj.optString("name", "Zumbido v$remoteVersion"),
                        changelog = obj.optString("body", "Mejoras de rendimiento y nuevas fuentes virales.").trim(),
                        apkDownloadUrl = apkUrl,
                        apkSizeBytes = apkSize,
                        htmlUrl = obj.optString("html_url", "https://github.com/farrietap202/zumbido-android/releases/latest")
                    )
                )
            }
        }.getOrElse { err ->
            UpdateCheckStatus.Error("Sin conexión para buscar actualizaciones (${err.localizedMessage ?: "error de red"})")
        }
    }

    suspend fun downloadUpdateApk(
        release: UpdateReleaseInfo,
        onProgress: (Float, Float, Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean previous update APKs
            updatesDir.listFiles()?.forEach { runCatching { it.delete() } }
            val outFile = File(updatesDir, "Zumbido-v${release.versionName}.apk")

            val req = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "Zumbido-Android/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Error de descarga HTTP ${resp.code}")
                val body = resp.body ?: error("Respuesta vacía al descargar APK")
                val total = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes.coerceAtLeast(1L)
                val totalMb = total / (1024f * 1024f)

                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L || downloaded >= total) {
                                lastEmit = now
                                val progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                onProgress(progress, downloaded / (1024f * 1024f), totalMb)
                            }
                        }
                        output.flush()
                    }
                }
            }
            outFile
        }
    }

    fun needsInstallPermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
    }

    fun buildInstallPermissionIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun buildInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    internal fun isRemoteVersionNewer(local: String, remote: String): Boolean {
        val localParts = local.split("-").first().split(".").map { it.toIntOrNull() ?: 0 }
        val remoteParts = remote.split("-").first().split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(localParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val l = localParts.getOrElse(i) { 0 }
            val r = remoteParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
