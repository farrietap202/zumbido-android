package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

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

    private suspend fun parseYouTube(url: String): ViralVideo? {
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
        val encoded = URLEncoder.encode("https://www.youtube.com/watch?v=$videoId", "UTF-8")
        val request = Request.Builder()
            .url("https://www.youtube.com/oembed?url=$encoded&format=json")
            .header("User-Agent", "Mozilla/5.0")
            .build()
        client.fetchText(request)?.let { raw ->
            runCatching {
                val obj = JSONObject(raw)
                title = obj.optString("title", title)
                author = obj.optString("author_name", author)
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
            publishedLabel = "Enlace directo",
            tags = Formatters.extractHashtags(title, maxCount = 8) + listOf("YouTube"),
            isVertical = isShort,
            viralScore = Formatters.UNKNOWN_VIRAL_SCORE
        )
    }

    private suspend fun parseTikTok(url: String): ViralVideo {
        var title = "Video viral de TikTok"
        var author = "Creador TikTok"
        var handle = "@tiktok"
        var thumb = ""
        var directPlay: String? = null
        var views = 0L
        var likes = 0L
        var comments = 0L
        var duration = 0
        var videoId = Regex("""/video/(\d+)""").find(url)?.groupValues?.getOrNull(1)
            ?: url.hashCode().toUInt().toString()

        val request = Request.Builder()
            .url("https://www.tikwm.com/api/?url=${URLEncoder.encode(url, "UTF-8")}")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            .build()
        TikWmGate.awaitTurn()
        client.fetchText(request)?.let { raw ->
            runCatching {
                val data = JSONObject(raw).optJSONObject("data") ?: return@runCatching
                videoId = data.optString("id", videoId)
                title = data.optString("title", title).ifBlank { title }
                thumb = data.optString("cover", thumb)
                directPlay = data.optString("play").takeIf { it.startsWith("http") }
                    ?.replaceFirst("http://", "https://")
                views = data.optLong("play_count", views)
                likes = data.optLong("digg_count", likes)
                comments = data.optLong("comment_count", comments)
                duration = data.optInt("duration", duration)
                data.optJSONObject("author")?.let {
                    author = it.optString("nickname", author)
                    handle = "@${it.optString("unique_id", "tiktok")}"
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
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private suspend fun parseInstagram(url: String): ViralVideo {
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
        var views = 0L
        var likes = 0L
        var comments = 0L
        var extractedTags: List<String> = emptyList()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "curl/8.4.0")
            .header("Accept-Language", "es-ES,es;q=0.9")
            .build()
        client.fetchText(request)?.let { html ->
            metaContent(html, "og:image")?.let { thumb = it }
            metaContent(html, "og:description")?.let { rawDesc ->
                InstagramCaption.handleOf(rawDesc)?.let {
                    author = it
                    handle = "@$it"
                }
                val caption = InstagramCaption.captionOf(rawDesc)
                if (caption.isNotBlank()) {
                    title = caption.take(125)
                    extractedTags = Formatters.extractHashtags(caption, maxCount = 8)
                }
                likes = Formatters.parseSpanishViewCount(likesRegex.find(rawDesc)?.groupValues?.get(1))
                comments = Formatters.parseSpanishViewCount(commentsRegex.find(rawDesc)?.groupValues?.get(1))
                views = likes * 11L
            }
        }

        return ViralVideo(
            id = "ig_${code ?: url.hashCode().toUInt()}",
            title = title,
            description = "Abierto directamente desde Instagram Reels ($handle)",
            creatorName = author,
            creatorHandle = handle,
            platform = Platform.INSTAGRAM,
            category = Formatters.classifyCategory(title, author, extractedTags, platform = Platform.INSTAGRAM),
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = thumb,
            videoUrl = url,
            embedUrl = embed,
            playbackSource = PlaybackSource.INSTAGRAM_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            viewsEstimated = true,
            publishedLabel = "Enlace directo",
            tags = extractedTags + listOf("Instagram", "Reels"),
            isVertical = true,
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private suspend fun parseFacebook(url: String): ViralVideo {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val embed = "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=false&autoplay=true&t=0"
        var title = "Video viral de Facebook"
        var thumb = ""
        var directMp4: String? = null
        var views = 0L
        var likes = 0L
        var comments = 0L
        var extractedTags: List<String> = emptyList()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml,*/*")
            .header("Accept-Language", "es-ES,es;q=0.9")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
            .header("Sec-Fetch-Dest", "document")
            .build()
        client.fetchText(request)?.let { html ->
            fun number(pattern: String): Long? = Regex(pattern).find(html)?.groupValues?.get(1)?.toLongOrNull()
            directMp4 = PlaybackResolver.extractFacebookMp4(html)
            metaContent(html, "og:title")?.let {
                title = it.take(125)
                extractedTags = Formatters.extractHashtags(it, maxCount = 8)
            }
            metaContent(html, "og:image")?.let { thumb = it }
            views = number(""""(?:play_count|video_view_count)":(\d+)""") ?: 0L
            likes = number(""""reaction_count":(?:\{"count":)?(\d+)""") ?: 0L
            comments = number(""""(?:comment_count|total_comment_count)":(?:\{"count":)?(\d+)""") ?: 0L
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
            category = Formatters.classifyCategory(title, tags = extractedTags, platform = Platform.FACEBOOK),
            region = HispanicRegion.ALL_HISPANIC,
            thumbnailUrl = thumb,
            videoUrl = url,
            directStreamUrl = directMp4,
            embedUrl = embed,
            playbackSource = if (directMp4 != null) PlaybackSource.DIRECT_MP4 else PlaybackSource.FACEBOOK_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            publishedLabel = "Enlace directo",
            tags = extractedTags + listOf("Facebook", "Facebook Watch"),
            isVertical = url.contains("/reel/", ignoreCase = true),
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private fun metaContent(html: String, property: String): String? =
        Regex("""property="${Regex.escape(property)}"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
            ?.let(Formatters::decodeHtmlEntities)
            ?.takeIf { it.isNotBlank() }

    private companion object {
        val likesRegex = Regex("""([\d.,]+\s*[KMB]?)\s+likes?""", RegexOption.IGNORE_CASE)
        val commentsRegex = Regex("""([\d.,]+\s*[KMB]?)\s+comments?""", RegexOption.IGNORE_CASE)
    }
}
