package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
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
            tags = Formatters.extractHashtags(title, maxCount = 8) + listOf("YouTube"),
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
            "https://www.tiktok.com/player/v1/$videoId?autoplay=1&music_info=1&description=1"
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
            category = Formatters.classifyCategory(title, author, durationSeconds = duration, platform = Platform.TIKTOK),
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
            tags = Formatters.extractHashtags(title, maxCount = 8) + listOf("TikTok"),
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
        var title = "Reel viral de Instagram"
        var author = "Instagram Reels"
        var handle = "@instagram"
        var thumb = ""
        var views = 180_000L
        var likes = 21_000L
        var comments = 850L
        var extractedTags: List<String> = emptyList()

        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "curl/8.4.0")
                .header("Accept-Language", "es-ES,es;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val html = resp.body?.string().orEmpty()
                val rawDesc = Regex("""property="og:description"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
                    ?.replace("&amp;", "&")?.replace("&quot;", "\"")?.replace("&#039;", "'")
                val rawImg = Regex("""property="og:image"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
                    ?.replace("&amp;", "&")
                if (!rawImg.isNullOrBlank()) thumb = rawImg
                if (!rawDesc.isNullOrBlank()) {
                    Regex("""-\s+([A-Za-z0-9._]+)\s+on\s+""").find(rawDesc)?.groupValues?.get(1)?.let {
                        author = it
                        handle = "@$it"
                    }
                    val caption = Regex(""":\s*"(.*)"\s*\.?\s*$""").find(rawDesc)?.groupValues?.get(1)
                        ?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                    if (caption.isNotBlank()) {
                        title = caption.take(125)
                        extractedTags = Formatters.extractHashtags(caption, maxCount = 8)
                    }
                    val parsedLikes = Formatters.parseSpanishViewCount(
                        Regex("""([\d.,]+\s*[KMBkmb]?)\s+likes?""", RegexOption.IGNORE_CASE).find(rawDesc)?.groupValues?.get(1)
                    )
                    val parsedComments = Formatters.parseSpanishViewCount(
                        Regex("""([\d.,]+\s*[KMBkmb]?)\s+comments?""", RegexOption.IGNORE_CASE).find(rawDesc)?.groupValues?.get(1)
                    )
                    if (parsedLikes > 0) {
                        likes = parsedLikes
                        views = (likes * 10.5).toLong()
                    }
                    if (parsedComments > 0) comments = parsedComments
                }
            }
        }

        return ViralVideo(
            id = "ig_${code ?: url.hashCode().toUInt()}",
            title = title,
            description = "Abierto directamente desde Instagram Reels ($handle)",
            creatorName = author,
            creatorHandle = handle,
            platform = Platform.INSTAGRAM,
            category = Formatters.classifyCategory(title, author, extractedTags, durationSeconds = 30, platform = Platform.INSTAGRAM),
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = thumb,
            videoUrl = url,
            embedUrl = embed,
            playbackSource = PlaybackSource.INSTAGRAM_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            durationSeconds = 32,
            publishedLabel = "Enlace directo",
            tags = extractedTags + listOf("Instagram", "Reels"),
            isVertical = true,
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private fun parseFacebook(url: String): ViralVideo {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val embed = "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=false&autoplay=true&t=0"
        var title = "Video viral de Facebook"
        var thumb = ""
        var directMp4: String? = null
        var views = 210_000L
        var likes = 18_500L
        var comments = 1_120L
        var extractedTags: List<String> = emptyList()

        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,*/*")
                .header("Accept-Language", "es-ES,es;q=0.9")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-Site", "none")
                .header("Sec-Fetch-Dest", "document")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val html = resp.body?.string().orEmpty()
                val hd = Regex(""""playable_url_quality_hd":"(https?:\\?/\\?/[^"]+)"""").find(html)?.groupValues?.get(1)
                val sd = Regex(""""playable_url":"(https?:\\?/\\?/[^"]+)"""").find(html)?.groupValues?.get(1)
                directMp4 = (hd ?: sd)?.replace("\\/", "/")?.replace("\\u0025", "%")?.replace("\\u0026", "&")?.replace("&amp;", "&")
                    ?.takeIf { it.startsWith("https://") }
                val ogTitle = Regex("""property="og:title"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
                    ?.replace("&amp;", "&")?.replace("&quot;", "\"")?.replace("&#039;", "'")
                if (!ogTitle.isNullOrBlank()) {
                    title = ogTitle.take(125)
                    extractedTags = Formatters.extractHashtags(ogTitle, maxCount = 8)
                }
                val ogImg = Regex("""property="og:image"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
                    ?.replace("&amp;", "&")
                if (!ogImg.isNullOrBlank()) thumb = ogImg
                Regex(""""(?:play_count|video_view_count)":(\d+)""").find(html)?.groupValues?.get(1)?.toLongOrNull()?.let { views = it }
                Regex(""""reaction_count":(?:\{"count":)?(\d+)""").find(html)?.groupValues?.get(1)?.toLongOrNull()?.let { likes = it }
                Regex(""""(?:comment_count|total_comment_count)":(?:\{"count":)?(\d+)""").find(html)?.groupValues?.get(1)?.toLongOrNull()?.let { comments = it }
            }
        }

        val fbVidId = Regex("""/videos/(?:[^/"\s]+/)?(\d{10,20})""").find(url)?.groupValues?.get(1)
            ?: Regex("""/reel/(\d{10,20})""").find(url)?.groupValues?.get(1)
        return ViralVideo(
            id = "fb_${fbVidId ?: url.hashCode().toUInt()}",
            title = title,
            description = "Abierto directamente desde Facebook Watch / Reels",
            creatorName = "Facebook Watch",
            creatorHandle = "@facebook",
            platform = Platform.FACEBOOK,
            category = Formatters.classifyCategory(title, tags = extractedTags, durationSeconds = 60, platform = Platform.FACEBOOK),
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = thumb,
            videoUrl = url,
            directStreamUrl = directMp4,
            embedUrl = embed,
            playbackSource = if (directMp4 != null) PlaybackSource.DIRECT_MP4 else PlaybackSource.FACEBOOK_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            durationSeconds = 60,
            publishedLabel = "Enlace directo",
            tags = extractedTags + listOf("Facebook", "Facebook Watch"),
            isVertical = url.contains("/reel/", ignoreCase = true),
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }
}
