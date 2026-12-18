package com.zumbido.app.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Immutable
import com.zumbido.app.data.network.PlaybackResolver
import com.zumbido.app.model.DownloadedVideo
import com.zumbido.app.model.Platform
import com.zumbido.app.model.ViralVideo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class DownloadProgressState(
    val videoId: String,
    val title: String,
    val progress: Float, // 0f..1f, -1f = resolving
    val statusText: String
)

/**
 * Universal 4-platform Video Downloader (TikTok, Facebook, Instagram Reels, YouTube).
 * Resolves direct MP4 streams via fast native endpoints + Invidious/InnerTube + passive
 * WebView media capture (including an offscreen WebView sniffer for JS-rendered Reels/embeds),
 * then saves the MP4 cleanly into Android's Gallery/Movies/Zumbido folder via MediaStore
 * so downloaded videos are playable offline both in Zumbido and in the device's Gallery!
 */
class VideoDownloader(
    private val context: Context,
    private val client: OkHttpClient,
    private val playbackResolver: PlaybackResolver
) {
    private val capturedMediaUrls = ConcurrentHashMap<String, String>()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val mobileUa =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun registerCapturedMediaUrl(videoId: String, mediaUrl: String) {
        if (mediaUrl.startsWith("https://")) {
            capturedMediaUrls[videoId] = mediaUrl
        }
    }

    suspend fun downloadVideo(
        video: ViralVideo,
        onProgress: (Float, String) -> Unit
    ): Result<DownloadedVideo> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(-1f, "Obteniendo enlace HD de ${video.platform.displayName}...")
            val streamUrl = resolveDownloadableMp4Url(video)
                ?: error("No se pudo extraer el archivo MP4 directo para este video. Ábrelo primero en el reproductor e inténtalo de nuevo.")

            onProgress(0.02f, "Descargando video...")
            val safeTitle = video.title
                .replace(Regex("[^A-Za-zÀ-ÿ0-9 _-]"), "")
                .trim()
                .replace(Regex("\\s+"), "_")
                .take(44)
                .ifBlank { "zumbido_${video.platform.shortName.lowercase()}" }
            val fileName = "${safeTitle}_${System.currentTimeMillis() % 100_000}.mp4"

            val reqBuilder = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", mobileUa)
                .header("Accept", "*/*")
            when (video.platform) {
                Platform.TIKTOK -> reqBuilder.header("Referer", "https://www.tiktok.com/")
                Platform.INSTAGRAM -> reqBuilder.header("Referer", "https://www.instagram.com/")
                Platform.FACEBOOK -> reqBuilder.header("Referer", "https://www.facebook.com/")
                Platform.YOUTUBE -> reqBuilder.header("Referer", "https://www.youtube.com/")
            }

            val savedPair = client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("El servidor rechazó la descarga (HTTP ${resp.code})")
                val body = resp.body ?: error("Archivo de video vacío")
                val totalBytes = body.contentLength().coerceAtLeast(1L)

                saveStreamToDevice(
                    fileName = fileName,
                    inputStream = body.byteStream(),
                    totalBytes = totalBytes,
                    onProgress = onProgress
                )
            }

            DownloadedVideo(
                video = video.copy(directStreamUrl = savedPair.first),
                localUri = savedPair.first,
                fileName = fileName,
                fileSizeBytes = savedPair.second,
                downloadedAtMs = System.currentTimeMillis()
            )
        }
    }

    private suspend fun resolveDownloadableMp4Url(video: ViralVideo): String? {
        // 0. Already captured from live WebView playback or ExoPlayer stream!
        capturedMediaUrls[video.id]?.let { return it }
        if (!video.directStreamUrl.isNullOrBlank() && video.directStreamUrl.startsWith("http")) {
            return video.directStreamUrl
        }

        return when (video.platform) {
            Platform.TIKTOK -> {
                playbackResolver.resolveForPlayback(video).directStreamUrl
                    ?: sniffMp4WithHiddenWebView(
                        video.embedUrl ?: video.videoUrl,
                        "https://www.tiktok.com",
                        listOf("tiktokcdn", "byteoversea", ".mp4")
                    )
            }
            Platform.FACEBOOK -> {
                playbackResolver.resolveForPlayback(video).directStreamUrl
                    ?: sniffMp4WithHiddenWebView(
                        video.embedUrl ?: video.videoUrl,
                        "https://www.facebook.com",
                        listOf("fbcdn.net", ".mp4")
                    )
            }
            Platform.INSTAGRAM -> {
                extractInstagramMp4Direct(video)
                    ?: sniffMp4WithHiddenWebView(
                        video.embedUrl ?: video.videoUrl,
                        "https://www.instagram.com",
                        listOf("cdninstagram.com", "fbcdn.net", ".mp4")
                    )
            }
            Platform.YOUTUBE -> {
                resolveYouTubeMp4(video)
                    ?: sniffMp4WithHiddenWebView(
                        video.embedUrl ?: video.videoUrl,
                        "https://www.youtube-nocookie.com",
                        listOf("googlevideo.com/videoplayback")
                    )
            }
        }
    }

    private fun extractInstagramMp4Direct(video: ViralVideo): String? {
        return runCatching {
            val req = Request.Builder()
                .url(video.videoUrl)
                .header("User-Agent", "curl/8.4.0")
                .header("Accept-Language", "es-ES,es;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val html = resp.body?.string().orEmpty()
                val m = Regex("""property="og:video(?::secure_url)?"\s+content="([^"]+)"""").find(html)
                    ?: Regex(""""video_url":"(https?:\\?/\\?/[^"]+)"""").find(html)
                m?.groupValues?.get(1)
                    ?.replace("\\/", "/")
                    ?.replace("\\u0026", "&")
                    ?.replace("&amp;", "&")
                    ?.takeIf { it.startsWith("https://") }
            }
        }.getOrNull()
    }

    private fun resolveYouTubeMp4(video: ViralVideo): String? {
        val ytId = Regex("""(?:v=|shorts/|embed/)([A-Za-z0-9_-]{11})""").find(video.videoUrl)?.groupValues?.get(1)
            ?: video.id.removePrefix("yt_").takeIf { it.length == 11 }
            ?: return null

        // Strategy 1: YouTube InnerTube ANDROID_VR (works directly on residential mobile/WiFi IPs!)
        resolveYouTubeViaInnerTube(ytId)?.let { return it }

        // Strategy 2: Healthy dynamic Invidious API instances from api.invidious.io
        resolveYouTubeViaInvidious(ytId)?.let { return it }

        return null
    }

    private fun resolveYouTubeViaInnerTube(ytId: String): String? {
        val vrUa = "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        return runCatching {
            val payload = JSONObject().apply {
                put("videoId", ytId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "ANDROID_VR")
                        put("clientVersion", "1.61.48")
                        put("deviceMake", "Oculus")
                        put("deviceModel", "Quest 3")
                        put("osName", "Android")
                        put("osVersion", "12L")
                        put("androidSdkVersion", 32)
                        put("hl", "es")
                        put("gl", "MX")
                    })
                })
            }
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", vrUa)
                .header("X-YouTube-Client-Name", "28")
                .header("X-YouTube-Client-Version", "1.61.48")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val root = JSONObject(resp.body?.string().orEmpty())
                val formats = root.optJSONObject("streamingData")?.optJSONArray("formats") ?: return@runCatching null
                var bestUrl: String? = null
                var bestHeight = 0
                for (i in 0 until formats.length()) {
                    val f = formats.optJSONObject(i) ?: continue
                    val mime = f.optString("mimeType")
                    val url = f.optString("url")
                    val h = f.optInt("height", 0)
                    if (url.startsWith("https://") && mime.contains("video/mp4") && h >= bestHeight) {
                        bestHeight = h
                        bestUrl = url
                    }
                }
                bestUrl
            }
        }.getOrNull()
    }

    private fun resolveYouTubeViaInvidious(ytId: String): String? {
        val candidateHosts = mutableListOf<String>()
        runCatching {
            val req = Request.Builder()
                .url("https://api.invidious.io/instances.json?sort_by=health")
                .header("User-Agent", desktopUa)
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    for (i in 0 until arr.length()) {
                        val pair = arr.optJSONArray(i) ?: continue
                        val meta = pair.optJSONObject(1) ?: continue
                        if (meta.optBoolean("api", false) && meta.optString("type") == "https") {
                            val uri = meta.optString("uri").trimEnd('/')
                            if (uri.startsWith("https://")) candidateHosts.add(uri)
                        }
                        if (candidateHosts.size >= 5) break
                    }
                }
            }
        }

        for (host in candidateHosts) {
            val found = runCatching {
                val req = Request.Builder()
                    .url("$host/api/v1/videos/$ytId")
                    .header("User-Agent", desktopUa)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val streams = obj.optJSONArray("formatStreams") ?: return@runCatching null
                    var best: String? = null
                    for (i in 0 until streams.length()) {
                        val s = streams.optJSONObject(i) ?: continue
                        val url = s.optString("url")
                        val container = s.optString("container")
                        if (url.startsWith("https://") && container.equals("mp4", true)) {
                            best = url
                            if (s.optString("qualityLabel").contains("720")) break
                        }
                    }
                    best
                }
            }.getOrNull()
            if (found != null) return found
        }
        return null
    }

    /**
     * Spins up a temporary offscreen WebView on the main thread to let official Instagram/TikTok/FB
     * embed players execute their JS and reveal the underlying CDN .mp4 stream URL.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun sniffMp4WithHiddenWebView(
        embedUrl: String,
        baseOrigin: String,
        hostHints: List<String>
    ): String? {
        val result = CompletableDeferred<String?>()
        var webViewRef: WebView? = null

        withContext(Dispatchers.Main) {
            runCatching {
                val wv = WebView(context).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        userAgentString = mobileUa
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val u = request?.url?.toString().orEmpty()
                            if (u.startsWith("https://") && isLikelyVideoMediaUrl(u, hostHints)) {
                                if (!result.isCompleted) result.complete(u)
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            // Probe DOM <video> src as well
                            view?.evaluateJavascript(
                                "(function(){var v=document.querySelector('video');return v?(v.currentSrc||v.src||''):'';})()"
                            ) { raw ->
                                val cleaned = raw?.trim('"')?.replace("\\u0026", "&").orEmpty()
                                if (cleaned.startsWith("https://") && !result.isCompleted) {
                                    result.complete(cleaned)
                                }
                            }
                        }
                    }
                }
                webViewRef = wv
                val html = """
                    <!DOCTYPE html><html><body style="margin:0;background:#000">
                    <iframe src="$embedUrl" style="width:360px;height:640px;border:0" allow="autoplay"></iframe>
                    </body></html>
                """.trimIndent()
                wv.loadDataWithBaseURL(baseOrigin, html, "text/html", "UTF-8", null)
            }.onFailure {
                if (!result.isCompleted) result.complete(null)
            }
        }

        val captured = withTimeoutOrNull(7_500L) { result.await() }

        withContext(Dispatchers.Main) {
            webViewRef?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.destroy()
                }
            }
        }
        return captured
    }

    private fun isLikelyVideoMediaUrl(url: String, hints: List<String>): Boolean {
        val lower = url.lowercase()
        if (lower.endsWith(".js") || lower.endsWith(".css") || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".webp") || lower.endsWith(".svg")) {
            return false
        }
        if (lower.contains(".mp4") || lower.contains("mime=video") || lower.contains("videoplayback")) {
            return hints.any { lower.contains(it) }
        }
        return false
    }

    private fun saveStreamToDevice(
        fileName: String,
        inputStream: java.io.InputStream,
        totalBytes: Long,
        onProgress: (Float, String) -> Unit
    ): Pair<String, Long> {
        var bytesWritten = 0L
        val buffer = ByteArray(16 * 1024)
        var lastEmit = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Zumbido")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("No se pudo crear el archivo en la galería")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    while (true) {
                        val read = inputStream.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        bytesWritten += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L) {
                            lastEmit = now
                            val pct = (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.98f)
                            val mb = bytesWritten / (1024f * 1024f)
                            onProgress(pct, "Descargando ${(pct * 100).toInt()}% (${String.format("%.1f", mb)} MB)")
                        }
                    }
                    out.flush()
                } ?: error("No se pudo abrir flujo de escritura")

                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                onProgress(1f, "Guardado en Galería / Movies/Zumbido")
                return uri.toString() to bytesWritten
            } catch (e: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
                "Zumbido"
            ).apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    bytesWritten += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= 120L) {
                        lastEmit = now
                        val pct = (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.98f)
                        onProgress(pct, "Descargando ${(pct * 100).toInt()}%")
                    }
                }
                out.flush()
            }
            onProgress(1f, "Descarga completada")
            return Uri.fromFile(outFile).toString() to bytesWritten
        }
    }
}
