package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
import com.zumbido.app.util.PublishedTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class YouTubeSearchPage(
    val videos: List<ViralVideo>,
    val continuationToken: String?
)

/**
 * Live Spanish-language viral video discovery engine powered by YouTube's public InnerTube endpoints
 * with REAL continuation-token pagination for unlimited results.
 */
class YouTubeLiveSource(private val client: OkHttpClient) {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private fun buildContextJson(regionCode: String): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "WEB")
            put("clientVersion", "2.20250201.01.00")
            put("hl", "es")
            put("gl", regionCode)
            put("utcOffsetMinutes", -360)
        })
    }

    suspend fun searchByHashtagPaged(
        rawTag: String,
        region: HispanicRegion,
        maxItems: Int = 30
    ): YouTubeSearchPage {
        val slug = Formatters.normalizeTagSlug(rawTag)
        if (slug.length < 2) return YouTubeSearchPage(emptyList(), null)
        return searchSpanishVideosPaged(
            query = "#$slug español",
            region = region,
            maxItems = maxItems
        )
    }

    suspend fun searchSpanishVideos(
        query: String,
        region: HispanicRegion,
        forcedCategory: VideoCategory? = null,
        maxItems: Int = 28,
        contentRegion: HispanicRegion = HispanicRegion.ALL_HISPANIC
    ): List<ViralVideo> = searchSpanishVideosPaged(
        query = query,
        region = region,
        forcedCategory = forcedCategory,
        maxItems = maxItems,
        contentRegion = contentRegion
    ).videos

    /**
     * [region] only localizes the YouTube request. [contentRegion] is the country the results are
     * tagged with, so pass it only when [query] itself is about that country.
     */
    suspend fun searchSpanishVideosPaged(
        query: String,
        region: HispanicRegion,
        forcedCategory: VideoCategory? = null,
        maxItems: Int = 30,
        contentRegion: HispanicRegion = HispanicRegion.ALL_HISPANIC
    ): YouTubeSearchPage = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("context", buildContextJson(region.countryCode))
            put("query", query)
        }
        val body = postInnerTube("https://www.youtube.com/youtubei/v1/search?prettyPrint=false", payload)
            ?: return@withContext YouTubeSearchPage(emptyList(), null)
        YouTubeSearchPage(
            videos = extractVideosFromJson(
                root = body,
                region = contentRegion,
                forcedCategory = forcedCategory,
                maxItems = maxItems
            ),
            continuationToken = extractContinuationToken(body)
        )
    }

    suspend fun continueSpanishSearch(
        continuationToken: String,
        region: HispanicRegion,
        maxItems: Int = 30,
        contentRegion: HispanicRegion = HispanicRegion.ALL_HISPANIC
    ): YouTubeSearchPage = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("context", buildContextJson(region.countryCode))
            put("continuation", continuationToken)
        }
        val body = postInnerTube("https://www.youtube.com/youtubei/v1/search?prettyPrint=false", payload)
            ?: return@withContext YouTubeSearchPage(emptyList(), null)
        YouTubeSearchPage(
            videos = extractVideosFromJson(
                root = body,
                region = contentRegion,
                forcedCategory = null,
                maxItems = maxItems
            ),
            continuationToken = extractContinuationToken(body)
        )
    }

    private fun extractContinuationToken(root: JSONObject): String? {
        var token: String? = null
        fun walk(node: Any?) {
            if (token != null) return
            when (node) {
                is JSONObject -> {
                    val cmd = node.optJSONObject("continuationCommand")
                    if (cmd != null) {
                        val t = cmd.optString("token")
                        if (t.length > 16) {
                            token = t
                            return
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext() && token == null) {
                        walk(node.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        if (token != null) break
                        walk(node.opt(i))
                    }
                }
            }
        }
        walk(root)
        return token
    }

    private suspend fun postInnerTube(url: String, payload: JSONObject): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", userAgent)
            .header("Accept-Language", "es-419,es;q=0.9")
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .build()
        val raw = client.fetchText(request) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun extractVideosFromJson(
        root: JSONObject,
        region: HispanicRegion,
        forcedCategory: VideoCategory? = null,
        maxItems: Int = 20
    ): List<ViralVideo> {
        val results = LinkedHashMap<String, ViralVideo>()

        fun walk(node: Any?) {
            if (results.size >= MAX_SCANNED) return
            when (node) {
                is JSONObject -> {
                    val videoRenderer = node.optJSONObject("videoRenderer")
                    if (videoRenderer != null) {
                        parseVideoRenderer(videoRenderer, region, forcedCategory)?.let { v ->
                            results.putIfAbsent(v.id, v)
                        }
                    }
                    val reelRenderer = node.optJSONObject("reelItemRenderer")
                    if (reelRenderer != null) {
                        parseReelRenderer(reelRenderer, region, forcedCategory)?.let { v ->
                            results.putIfAbsent(v.id, v)
                        }
                    }
                    val shortsLockup = node.optJSONObject("shortsLockupViewModel")
                    if (shortsLockup != null) {
                        parseShortsLockup(shortsLockup, region, forcedCategory)?.let { v ->
                            results.putIfAbsent(v.id, v)
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext() && results.size < MAX_SCANNED) {
                        val key = keys.next()
                        if (key != "videoRenderer" && key != "reelItemRenderer" && key != "shortsLockupViewModel") {
                            walk(node.opt(key))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        if (results.size >= MAX_SCANNED) break
                        walk(node.opt(i))
                    }
                }
            }
        }

        walk(root)
        // YouTube lists dozens of Shorts before the regular videos; alternate them instead
        val (shorts, videos) = results.values.partition { it.videoUrl.contains("/shorts/") }
        return listOf(videos, shorts).roundRobin().take(maxItems)
    }

    private fun parseVideoRenderer(
        obj: JSONObject,
        region: HispanicRegion,
        forcedCategory: VideoCategory?
    ): ViralVideo? {
        val videoId = obj.optString("videoId").takeIf { it.length == 11 } ?: return null
        val title = readText(obj.optJSONObject("title")).trim()
        if (title.isBlank()) return null

        val owner = obj.optJSONObject("ownerText")
            ?: obj.optJSONObject("longBylineText")
            ?: obj.optJSONObject("shortBylineText")
        val author = readText(owner).ifBlank { "YouTube" }

        val viewText = readText(obj.optJSONObject("viewCountText"))
            .ifBlank { readText(obj.optJSONObject("shortViewCountText")) }
        val views = Formatters.parseSpanishViewCount(viewText)

        val published = readText(obj.optJSONObject("publishedTimeText")).ifBlank { "Tendencia" }
        val durationText = readText(obj.optJSONObject("lengthText"))
        val durationSec = Formatters.parseDurationText(durationText)
        val isShort = durationSec in 1..65 || title.contains("#short", true) || title.contains("#reel", true)

        val (likes, comments) = estimateEngagement(views)
        val category = forcedCategory ?: Formatters.classifyCategory(
            title = title,
            author = author,
            durationSeconds = durationSec,
            platform = Platform.YOUTUBE
        )

        val snippet = readSnippet(obj)
        val combinedTags = (extractHashtags("$title $snippet") + listOf(Platform.YOUTUBE.displayName, category.displayName)).distinct()

        return ViralVideo(
            id = "yt_$videoId",
            title = cleanPlatformTitle(title),
            description = snippet,
            creatorName = author,
            creatorHandle = readChannelHandle(owner),
            platform = Platform.YOUTUBE,
            category = category,
            region = region,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            videoUrl = "https://www.youtube.com/watch?v=$videoId",
            embedUrl = "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=es",
            playbackSource = PlaybackSource.YOUTUBE_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            engagementEstimated = true,
            durationSeconds = durationSec,
            publishedLabel = published,
            publishedAtMs = PublishedTime.fromRelativeLabel(published),
            tags = combinedTags,
            isVertical = isShort,
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private fun parseReelRenderer(
        obj: JSONObject,
        region: HispanicRegion,
        forcedCategory: VideoCategory?
    ): ViralVideo? {
        val videoId = obj.optString("videoId").takeIf { it.length == 11 } ?: return null
        val title = readText(obj.optJSONObject("headline")).trim()
        if (title.isBlank()) return null
        val viewText = readText(obj.optJSONObject("viewCountText"))
        val views = Formatters.parseSpanishViewCount(viewText)
        val (likes, comments) = estimateEngagement(views)
        val category = forcedCategory ?: Formatters.classifyCategory(title, durationSeconds = 35, platform = Platform.YOUTUBE)
        return ViralVideo(
            id = "yt_$videoId",
            title = cleanPlatformTitle(title),
            creatorName = "YouTube Shorts",
            platform = Platform.YOUTUBE,
            category = category,
            region = region,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            videoUrl = "https://www.youtube.com/shorts/$videoId",
            embedUrl = "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=es",
            playbackSource = PlaybackSource.YOUTUBE_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            engagementEstimated = true,
            publishedLabel = "YouTube Shorts",
            tags = extractHashtags(title) + listOf(Platform.YOUTUBE.displayName, "Shorts"),
            isVertical = true,
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private fun parseShortsLockup(
        obj: JSONObject,
        region: HispanicRegion,
        forcedCategory: VideoCategory?
    ): ViralVideo? {
        val entityId = obj.optString("entityId")
        val videoId = Regex("""([A-Za-z0-9_-]{11})$""").find(entityId)?.groupValues?.getOrNull(1) ?: return null
        val overlay = obj.optJSONObject("overlayMetadata") ?: return null
        val title = overlay.optJSONObject("primaryText")?.optString("content").orEmpty().trim()
        if (title.isBlank()) return null
        // "32 K visualizaciones · hace 1 d"; the spelled-out date only comes in the accessibility text
        val viewText = overlay.optJSONObject("secondRow")
            ?.optJSONArray("metadataParts")?.optJSONObject(0)
            ?.optJSONObject("text")?.optString("content")
            ?: overlay.optJSONObject("secondaryText")?.optString("content").orEmpty()
        val published = publishedRegex.findAll(obj.optString("accessibilityText")).lastOrNull()?.value.orEmpty()
        val views = Formatters.parseSpanishViewCount(viewText)
        val (likes, comments) = estimateEngagement(views)
        val category = forcedCategory ?: Formatters.classifyCategory(title, durationSeconds = 40, platform = Platform.YOUTUBE)
        return ViralVideo(
            id = "yt_$videoId",
            title = cleanPlatformTitle(title),
            creatorName = "YouTube Shorts",
            platform = Platform.YOUTUBE,
            category = category,
            region = region,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            videoUrl = "https://www.youtube.com/shorts/$videoId",
            embedUrl = "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=es",
            playbackSource = PlaybackSource.YOUTUBE_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            engagementEstimated = true,
            publishedLabel = published.ifBlank { "YouTube Shorts" },
            publishedAtMs = PublishedTime.fromRelativeLabel(published),
            tags = extractHashtags(title) + listOf(Platform.YOUTUBE.displayName, "Viral"),
            isVertical = true,
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private fun readText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun readSnippet(obj: JSONObject): String {
        val snippets = obj.optJSONArray("detailedMetadataSnippets") ?: return ""
        val first = snippets.optJSONObject(0) ?: return ""
        return readText(first.optJSONObject("snippetText")).trim()
    }

    private fun extractHashtags(text: String): List<String> {
        return Formatters.extractHashtags(text, maxCount = 8)
    }

    private fun cleanPlatformTitle(title: String): String {
        return title.replace(Regex("\\s+"), " ").trim()
    }

    private fun readChannelHandle(owner: JSONObject?): String =
        owner?.optJSONArray("runs")?.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("canonicalBaseUrl")
            ?.removePrefix("/")
            ?.takeIf { it.startsWith("@") }
            .orEmpty()

    /**
     * Search results carry the real view count but not likes or comments. These use YouTube's
     * typical engagement rates and are always flagged as estimated so the UI can say so.
     */
    private fun estimateEngagement(views: Long): Pair<Long, Long> =
        (views * 0.04).toLong() to (views * 0.003).toLong()

    private companion object {
        const val MAX_SCANNED = 80
        val publishedRegex = Regex("""hace \d+ \p{L}+""")
    }
}
