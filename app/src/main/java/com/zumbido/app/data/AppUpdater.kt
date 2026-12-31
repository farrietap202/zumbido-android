package com.zumbido.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.zumbido.app.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

@Immutable
data class UpdateReleaseInfo(
    val versionName: String,
    val title: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
    /** SHA-256 published by GitHub for the asset, or empty on releases that do not have it. */
    val apkSha256: String = ""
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
 * Checks for newer versions, downloads the signed universal APK with live progress, verifies it,
 * and launches Android's native Package Installer via FileProvider (phones, tablets & Android TV).
 */
class AppUpdater(
    private val context: Context,
    private val client: OkHttpClient
) {
    private val updatesDir get() = File(context.cacheDir, "updates")

    companion object {
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/farrietap202/zumbido-android/releases/latest"

        /** Release notes are Markdown; the dialog shows plain text. */
        internal fun plainText(markdown: String): String = markdown
            .replace(Regex("""!?\[([^\]]*)]\([^)]*\)"""), "$1")
            .replace(Regex("""(?m)^#{1,6}\s*"""), "")
            .replace(Regex("""(?m)^(\s*)[-*]\s+"""), "$1• ")
            .replace(Regex("""\*\*|__|`"""), "")
            .trim()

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

    suspend fun checkForUpdate(): UpdateCheckStatus = withContext(Dispatchers.IO) {
        deleteInstalledUpdate()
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
                var apkSha256 = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url")
                            apkSize = asset.optLong("size", 0L)
                            apkSha256 = asset.optString("digest").substringAfter("sha256:", "")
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
                        changelog = plainText(obj.optString("body")),
                        apkDownloadUrl = apkUrl,
                        apkSizeBytes = apkSize,
                        htmlUrl = obj.optString("html_url", "https://github.com/farrietap202/zumbido-android/releases/latest"),
                        apkSha256 = apkSha256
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
            val dir = updatesDir.apply { mkdirs() }
            dir.listFiles()?.forEach { runCatching { it.delete() } }
            val outFile = File(dir, "Zumbido-v${release.versionName}.apk")
            val partFile = File(dir, "Zumbido-v${release.versionName}.part.apk")
            val sha256 = MessageDigest.getInstance("SHA-256")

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
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            sha256.update(buffer, 0, read)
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
            val actualSha256 = sha256.digest().joinToString("") { "%02x".format(it) }
            verify(release, partFile, actualSha256)
            check(partFile.renameTo(outFile)) { "No se pudo guardar la actualización" }
            outFile
        }.onFailure { updatesDir.deleteRecursively() }
    }

    /** Never hand Android's installer a truncated download or something that is not Zumbido. */
    private fun verify(release: UpdateReleaseInfo, apk: File, actualSha256: String) {
        val sizeOk = release.apkSizeBytes <= 0L || apk.length() == release.apkSizeBytes
        val hashOk = release.apkSha256.isBlank() || release.apkSha256.equals(actualSha256, ignoreCase = true)
        check(sizeOk && hashOk) { "La descarga llegó incompleta. Toca Reintentar." }
        val info = context.packageManager.getPackageArchiveInfo(apk.path, 0)
        check(info?.packageName == context.packageName) { "El archivo descargado no es una versión válida de Zumbido." }
    }

    /** Once the update is installed its APK is only taking up space. */
    private fun deleteInstalledUpdate() {
        updatesDir.listFiles()?.forEach { file ->
            val version = file.name.removePrefix("Zumbido-v").removeSuffix(".apk")
            if (!isRemoteVersionNewer(BuildConfig.VERSION_NAME, version)) file.delete()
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
}
