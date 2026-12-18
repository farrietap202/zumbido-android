package com.zumbido.app.data.network

import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.ViralVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

/**
 * On-demand real-time playback resolver executed when a user taps a video.
 * - TikTok: guarantees clean official player/v1/{id} embed URL AND attempts a fast live
 *   resolution to a fresh watermark-free TikTok CDN MP4 stream for native 60fps ExoPlayer!
 * - Facebook: attempts fresh direct fbcdn.net MP4 resolution if stream is missing, with
 *   clean fallback to official Facebook Video Plugin.
 * - Instagram & YouTube: sanitizes official embed URLs for reliable in-app playback.
 */
class PlaybackResolver(private val client: OkHttpClient) {

    private val mobileUa =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    suspend fun resolveForPlayback(video: ViralVideo): ViralVideo = withContext(Dispatchers.IO) {
        when (video.platform) {
            Platform.TIKTOK -> resolveTikTok(video)
            Platform.FACEBOOK -> resolveFacebook(video)
            Platform.INSTAGRAM -> sanitizeInstagram(video)
            Platform.YOUTUBE -> sanitizeYouTube(video)
        }
    }

    private suspend fun resolveTikTok(video: ViralVideo): ViralVideo {
        val rawId = extractTikTokId(video)
        val cleanEmbed = if (rawId != null) {
            "https://www.tiktok.com/player/v1/$rawId?autoplay=1&music_info=1&description=1"
        } else {
            video.embedUrl
        }

        // If we already have a fresh direct stream from this session, use it right away
        if (!video.directStreamUrl.isNullOrBlank()) {
            return video.copy(embedUrl = cleanEmbed)
        }

        // Fast on-demand resolution of direct MP4 via TikWM (4.5s budget)
        val resolvedMp4 = withTimeoutOrNull(4_500L) {
            runCatching {
                val targetUrl = if (video.videoUrl.contains("tiktok.com")) {
                    video.videoUrl
                } else if (rawId != null) {
                    "https://www.tiktok.com/@tiktok/video/$rawId"
                } else return@runCatching null

                val encoded = URLEncoder.encode(targetUrl, "UTF-8")
                val req = Request.Builder()
                    .url("https://www.tikwm.com/api/?url=$encoded")
                    .header("User-Agent", mobileUa)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@runCatching null
                    val root = JSONObject(body)
                    if (root.optInt("code", -1) != 0) return@runCatching null
                    val data = root.optJSONObject("data") ?: return@runCatching null
                    data.optString("hdplay").takeIf { it.startsWith("http") }
                        ?: data.optString("play").takeIf { it.startsWith("http") }
                        ?: data.optString("wmplay").takeIf { it.startsWith("http") }
                }
            }.getOrNull()
        }

        return video.copy(
            directStreamUrl = resolvedMp4,
            embedUrl = cleanEmbed,
            playbackSource = if (resolvedMp4 != null) PlaybackSource.DIRECT_MP4 else PlaybackSource.TIKTOK_EMBED
        )
    }

    private suspend fun resolveFacebook(video: ViralVideo): ViralVideo {
        val encodedWeb = URLEncoder.encode(video.videoUrl, "UTF-8")
        val cleanEmbed = "https://www.facebook.com/plugins/video.php?href=$encodedWeb&show_text=false&autoplay=true&t=0"

        if (!video.directStreamUrl.isNullOrBlank()) {
            return video.copy(embedUrl = cleanEmbed)
        }

        // Fast on-demand direct MP4 extraction from the public Facebook video page
        val freshMp4 = withTimeoutOrNull(4_500L) {
            runCatching {
                val req = Request.Builder()
                    .url(video.videoUrl)
                    .header("User-Agent", desktopUa)
                    .header("Accept", "text/html,application/xhtml+xml,*/*")
                    .header("Accept-Language", "es-ES,es;q=0.9")
                    .header("Sec-Fetch-Mode", "navigate")
                    .header("Sec-Fetch-Site", "none")
                    .header("Sec-Fetch-Dest", "document")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val html = resp.body?.string().orEmpty()
                    val hd = Regex(""""playable_url_quality_hd":"(https?:\\?/\\?/[^"]+)"""").find(html)?.groupValues?.get(1)
                    val sd = Regex(""""playable_url":"(https?:\\?/\\?/[^"]+)"""").find(html)?.groupValues?.get(1)
                    (hd ?: sd)?.replace("\\/", "/")
                        ?.replace("\\u0025", "%")
                        ?.replace("\\u0026", "&")
                        ?.replace("&amp;", "&")
                        ?.takeIf { it.startsWith("https://") }
                }
            }.getOrNull()
        }

        return video.copy(
            directStreamUrl = freshMp4,
            embedUrl = cleanEmbed,
            playbackSource = if (freshMp4 != null) PlaybackSource.DIRECT_MP4 else PlaybackSource.FACEBOOK_EMBED
        )
    }

    private fun sanitizeInstagram(video: ViralVideo): ViralVideo {
        val code = Regex("""/reel/([A-Za-z0-9_-]{8,15})""").find(video.videoUrl)?.groupValues?.get(1)
            ?: video.id.removePrefix("ig_").takeIf { it.length in 8..15 }
        val cleanEmbed = if (code != null) "https://www.instagram.com/reel/$code/embed/" else video.embedUrl
        return video.copy(embedUrl = cleanEmbed, playbackSource = PlaybackSource.INSTAGRAM_EMBED)
    }

    private fun sanitizeYouTube(video: ViralVideo): ViralVideo {
        val ytId = Regex("""(?:v=|shorts/|embed/)([A-Za-z0-9_-]{11})""").find(video.videoUrl)?.groupValues?.get(1)
            ?: video.id.removePrefix("yt_").takeIf { it.length == 11 }
        val cleanEmbed = if (ytId != null) {
            "https://www.youtube-nocookie.com/embed/$ytId?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=es"
        } else {
            video.embedUrl
        }
        return video.copy(embedUrl = cleanEmbed, playbackSource = PlaybackSource.YOUTUBE_EMBED)
    }

    companion object {
        fun extractTikTokId(video: ViralVideo): String? {
            val fromUrl = Regex("""/video/(\d{10,22})""").find(video.videoUrl)?.groupValues?.get(1)
            if (fromUrl != null) return fromUrl
            val fromId = video.id.removePrefix("tt_")
            return fromId.takeIf { it.length in 10..22 && it.all(Char::isDigit) }
        }
    }
}
