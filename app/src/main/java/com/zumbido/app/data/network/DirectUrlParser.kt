package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Detects and parses pasted or shared URLs from TikTok, Instagram, YouTube, and Facebook
 * so the user can watch ANY viral video directly inside Zumbido.
 */
class DirectUrlParser(private val client: OkHttpClient) {

    fun looksLikeVideoUrl(input: String): Boolean {
        val lower = input.trim().lowercase()
        return (lower.startsWith("http://") || lower.startsWith("https://")) && (
            lower.contains("youtube.com") ||
                lower.contains("youtu.be") ||
                lower.contains("tiktok.com") ||
                lower.contains("instagram.com") ||
                lower.contains("facebook.com") ||
                lower.contains("fb.watch")
            )
    }

    fun extractFirstUrl(sharedText: String): String? {
        val match = Regex("""https?://\S+""").find(sharedText) ?: return null
        return match.value.trimEnd('.', ',', ')', ']')
    }

    suspend fun parseUrlToVideo(rawUrl: String): ViralVideo? = withContext(Dispatchers.IO) {
        val url = extractFirstUrl(rawUrl) ?: rawUrl.trim()
        val lower = url.lowercase()
        when {
            lower.contains("youtube.com") || lower.contains("youtu.be") -> parseYouTube(url)
            lower.contains("tiktok.com") -> parseTikTok(url)
            lower.contains("instagram.com") -> parseInstagram(url)
            lower.contains("facebook.com") || lower.contains("fb.watch") -> parseFacebook(url)
            else -> null
        }
    }

    private fun parseYouTube(url: String): ViralVideo? {
        val idRegexes = listOf(
            Regex("""(?:youtube\.com/watch\?.*?v=)([A-Za-z0-9_-]{11})"""),
            Regex("""(?:youtu\.be/)([A-Za-z0-9_-]{11})"""),
            Regex("""(?:youtube\.com/shorts/)([A-Za-z0-9_-]{11})"""),
            Regex("""(?:youtube\.com/embed/)([A-Za-z0-9_-]{11})""")
        )
        val videoId = idRegexes.firstNotNullOfOrNull { it.find(url)?.groupValues?.getOrNull(1) } ?: return null
        val isShort = url.contains("/shorts/", ignoreCase = true)

        var title = "Video viral de YouTube"
        var author = "YouTube"
        runCatching {
            val encoded = URLEncoder.encode("https://www.youtube.com/watch?v=$videoId", "UTF-8")
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .header("User-Agent", "Mozilla/5.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    title = obj.optString("title", title)
                    author = obj.optString("author_name", author)
                }
            }
        }

        return ViralVideo(
            id = "yt_$videoId",
            title = title,
            description = "Importado directamente desde YouTube",
            creatorName = author,
            creatorHandle = "@${author.replace(" ", "")}",
            platform = Platform.YOUTUBE,
            category = if (isShort) VideoCategory.SHORTS_REELS else VideoCategory.HUMOR,
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            videoUrl = "https://www.youtube.com/watch?v=$videoId",
            embedUrl = "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&playsinline=1&rel=0&hl=es",
            playbackSource = PlaybackSource.YOUTUBE_EMBED,
            views = 120_000L,
            likes = 14_500L,
            comments = 980L,
            durationSeconds = if (isShort) 45 else 180,
            publishedLabel = "Enlace directo",
            isVertical = isShort,
            viralScore = 90
        )
    }

    private fun parseTikTok(url: String): ViralVideo {
        var title = "Video viral de TikTok"
        var author = "Creador TikTok"
        var handle = "@tiktok"
        var thumb = ""
        var directPlay: String? = null
        var views = 250_000L
        var likes = 32_000L
        var comments = 1_400L
        var duration = 30
        var videoId = Regex("""/video/(\d+)""").find(url)?.groupValues?.getOrNull(1)
            ?: url.hashCode().toUInt().toString()

        runCatching {
            val encoded = URLEncoder.encode(url, "UTF-8")
            val req = Request.Builder()
                .url("https://www.tikwm.com/api/?url=$encoded")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val data = root.optJSONObject("data")
                    if (data != null) {
                        videoId = data.optString("id", videoId)
                        title = data.optString("title", title).ifBlank { title }
                        thumb = data.optString("cover", thumb)
                        directPlay = data.optString("play").takeIf { it.startsWith("http") }
                        views = data.optLong("play_count", views)
                        likes = data.optLong("digg_count", likes)
                        comments = data.optLong("comment_count", comments)
                        duration = data.optInt("duration", duration)
                        val authorObj = data.optJSONObject("author")
                        if (authorObj != null) {
                            author = authorObj.optString("nickname", author)
                            handle = "@${authorObj.optString("unique_id", "tiktok")}"
                        }
                    }
                }
            }
        }

        val embed = if (videoId.all { it.isDigit() }) {
            "https://www.tiktok.com/embed/v2/$videoId?lang=es"
        } else {
            url
        }

        return ViralVideo(
            id = "tt_$videoId",
            title = title,
            description = "Video reproducido desde TikTok",
            creatorName = author,
            creatorHandle = handle,
            platform = Platform.TIKTOK,
            category = VideoCategory.SHORTS_REELS,
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = thumb,
            videoUrl = url,
            directStreamUrl = directPlay,
            embedUrl = embed,
            playbackSource = if (directPlay != null) PlaybackSource.DIRECT_MP4 else PlaybackSource.TIKTOK_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            durationSeconds = duration,
            publishedLabel = "Enlace directo",
            isVertical = true,
            viralScore = 92
        )
    }

    private fun parseInstagram(url: String): ViralVideo {
        val code = Regex("""instagram\.com/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""")
            .find(url)?.groupValues?.getOrNull(1)
        val embed = if (code != null) {
            "https://www.instagram.com/reel/$code/embed/"
        } else {
            url
        }
        return ViralVideo(
            id = "ig_${code ?: url.hashCode().toUInt()}",
            title = "Reel viral de Instagram",
            description = "Abierto directamente desde Instagram Reels",
            creatorName = "Instagram Reels",
            creatorHandle = "@instagram",
            platform = Platform.INSTAGRAM,
            category = VideoCategory.SHORTS_REELS,
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = "",
            videoUrl = url,
            embedUrl = embed,
            playbackSource = PlaybackSource.INSTAGRAM_EMBED,
            views = 180_000L,
            likes = 21_000L,
            comments = 850L,
            durationSeconds = 35,
            publishedLabel = "Enlace directo",
            isVertical = true,
            viralScore = 89
        )
    }

    private fun parseFacebook(url: String): ViralVideo {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val embed = "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=false&autoplay=true&t=0"
        return ViralVideo(
            id = "fb_${url.hashCode().toUInt()}",
            title = "Video viral de Facebook",
            description = "Abierto directamente desde Facebook Watch / Reels",
            creatorName = "Facebook Watch",
            creatorHandle = "@facebook",
            platform = Platform.FACEBOOK,
            category = VideoCategory.SHORTS_REELS,
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = "",
            videoUrl = url,
            embedUrl = embed,
            playbackSource = PlaybackSource.FACEBOOK_EMBED,
            views = 210_000L,
            likes = 18_500L,
            comments = 1_120L,
            durationSeconds = 60,
            publishedLabel = "Enlace directo",
            isVertical = url.contains("/reel/", ignoreCase = true),
            viralScore = 88
        )
    }
}
