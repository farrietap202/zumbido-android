package com.zumbido.app.data.network

import android.content.Context
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

@Serializable
private data class RemoteFeedEnvelope(
    val updatedAt: String = "",
    val version: Int = 1,
    val videos: List<ViralVideo> = emptyList()
)

/**
 * High-availability live feed source backed by Zumbido's auto-updated public GitHub CDN
 * (refreshed every 4 hours via GitHub Actions) plus a bundled real offline asset copy.
 * Automatically sanitizes embed URLs and classifies Spanish categories so playback
 * and category filtering work reliably across all 4 platforms.
 */
class RemoteFeedSource(
    private val context: Context,
    private val client: OkHttpClient
) {
    companion object {
        private const val REMOTE_FEED_URL =
            "https://raw.githubusercontent.com/farrietap202/zumbido-android/main/feeds/viral_feed.json"
        private const val BUNDLED_ASSET_NAME = "viral_feed_seed.json"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    suspend fun loadBundledFallbackFeed(): List<ViralVideo> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.assets.open(BUNDLED_ASSET_NAME).bufferedReader().use { it.readText() }
            json.decodeFromString<RemoteFeedEnvelope>(raw).videos
                .map(::sanitizeVideo)
                .filter { com.zumbido.app.util.ContentFilter.isAllowedInMainFeed(it) }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchRemoteGitHubFeed(): List<ViralVideo> = withContext(Dispatchers.IO) {
        val raw = runCatching {
            val req = Request.Builder()
                .url("$REMOTE_FEED_URL?t=${System.currentTimeMillis() / 60_000L}")
                .header("User-Agent", "Zumbido-Android/1.8")
                .header("Cache-Control", "no-cache")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull() ?: return@withContext emptyList()

        runCatching {
            json.decodeFromString<RemoteFeedEnvelope>(raw).videos
                .map(::sanitizeVideo)
                .filter { com.zumbido.app.util.ContentFilter.isAllowedInMainFeed(it) }
        }.getOrDefault(emptyList())
    }

    fun sanitizeVideo(v: ViralVideo): ViralVideo {
        val classified = if (v.category == VideoCategory.SHORTS_REELS || v.category == VideoCategory.ALL) {
            Formatters.classifyCategory(
                title = v.title,
                author = v.creatorName,
                tags = v.tags,
                durationSeconds = v.durationSeconds,
                platform = v.platform
            )
        } else {
            v.category
        }

        return when (v.platform) {
            Platform.TIKTOK -> {
                val vid = PlaybackResolver.extractTikTokId(v)
                val cleanEmbed = if (vid != null) {
                    "https://www.tiktok.com/player/v1/$vid?autoplay=1&music_info=1&description=1"
                } else v.embedUrl
                v.copy(
                    category = classified,
                    embedUrl = cleanEmbed,
                    playbackSource = if (!v.directStreamUrl.isNullOrBlank()) PlaybackSource.DIRECT_MP4 else PlaybackSource.TIKTOK_EMBED
                )
            }
            Platform.INSTAGRAM -> {
                val code = Regex("""/reel/([A-Za-z0-9_-]{8,15})""").find(v.videoUrl)?.groupValues?.get(1)
                    ?: v.id.removePrefix("ig_")
                v.copy(
                    category = classified,
                    embedUrl = "https://www.instagram.com/reel/$code/embed/",
                    playbackSource = PlaybackSource.INSTAGRAM_EMBED
                )
            }
            Platform.FACEBOOK -> {
                val encoded = URLEncoder.encode(v.videoUrl, "UTF-8")
                v.copy(
                    category = classified,
                    embedUrl = "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=false&autoplay=true&t=0",
                    playbackSource = if (!v.directStreamUrl.isNullOrBlank()) PlaybackSource.DIRECT_MP4 else PlaybackSource.FACEBOOK_EMBED
                )
            }
            Platform.YOUTUBE -> v.copy(category = classified)
        }
    }
}
