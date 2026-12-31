package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
import com.zumbido.app.util.SpanishContent
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * Spanish-language TikTok trends via the public TikWM endpoints.
 * TikWM allows about one request per second, hence the spacing between regional calls.
 */
class TikTokLiveSource(private val client: OkHttpClient) {

    private val userAgent =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private val challengeIdCache = ConcurrentHashMap<String, String>()

    suspend fun fetchTrending(
        region: HispanicRegion,
        pageOffset: Int = 0,
        count: Int = 24,
        budgetMs: Long = 12_000L
    ): List<ViralVideo> =
        withContext(Dispatchers.IO) {
            val countries = HispanicRegion.countries
            val regionsToTry = if (region == HispanicRegion.ALL_HISPANIC) {
                List(4) { i -> countries[(pageOffset * 4 + i) % countries.size] }
            } else {
                // The regional feed returns a different batch on every call, so ask for the user's
                // country several times and top up with another one.
                val others = countries - region
                listOf(region, region, region, others[pageOffset % others.size])
            }
            // TikWM limits how often calls start but takes about 5 s to answer each one, so they
            // overlap: TikWmGate spaces the starts and a slow country does not hold back the others.
            coroutineScope {
                regionsToTry.map { country ->
                    async { withTimeoutOrNull(budgetMs) { fetchRegionFeed(country, count = 30) }.orEmpty() }
                }.awaitAll()
            }.flatten().distinctBy { it.id }.take(count)
        }

    suspend fun search(query: String, region: HispanicRegion, count: Int = 12): List<ViralVideo> =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode("$query español", "UTF-8")
            val url = "https://www.tikwm.com/api/feed/search?keywords=$encoded&count=$count&cursor=0&HD=1"
            val root = getJson(url) ?: return@withContext emptyList()
            if (root.optInt("code", -1) != 0) return@withContext emptyList()
            val dataObj = root.optJSONObject("data") ?: return@withContext emptyList()
            val arr = dataObj.optJSONArray("videos") ?: return@withContext emptyList()
            parseVideoArray(arr, HispanicRegion.ALL_HISPANIC)
        }

    /**
     * Fetches authentic TikTok videos tagged with the exact #hashtag via TikWM's public
     * challenge endpoints (reliable without Cloudflare search challenge).
     */
    suspend fun searchByHashtag(
        rawTag: String,
        region: HispanicRegion,
        page: Int = 0,
        count: Int = 18
    ): List<ViralVideo> = withContext(Dispatchers.IO) {
        val slug = Formatters.normalizeTagSlug(rawTag)
        if (slug.length < 2) return@withContext emptyList()

        val challengeId = challengeIdCache[slug] ?: run {
            val infoUrl = "https://www.tikwm.com/api/challenge/info?challenge_name=${URLEncoder.encode(slug, "UTF-8")}"
            val infoRoot = getJson(infoUrl) ?: return@withContext emptyList()
            if (infoRoot.optInt("code", -1) != 0) return@withContext emptyList()
            val id = infoRoot.optJSONObject("data")?.optString("id").orEmpty()
            if (id.isNotBlank()) challengeIdCache[slug] = id
            id
        }
        if (challengeId.isBlank()) return@withContext emptyList()

        val cursor = (page * count).coerceAtLeast(0)
        val postsUrl = "https://www.tikwm.com/api/challenge/posts?challenge_id=$challengeId&count=$count&cursor=$cursor"
        val postsRoot = getJson(postsUrl) ?: return@withContext emptyList()
        if (postsRoot.optInt("code", -1) != 0) return@withContext emptyList()
        val arr = postsRoot.optJSONObject("data")?.optJSONArray("videos") ?: return@withContext emptyList()
        parseVideoArray(arr, HispanicRegion.ALL_HISPANIC, extraTag = slug)
    }

    private suspend fun fetchRegionFeed(region: HispanicRegion, count: Int): List<ViralVideo> {
        val url = "https://www.tikwm.com/api/feed/list?region=${region.countryCode}&count=$count"
        val root = getJson(url) ?: return emptyList()
        if (root.optInt("code", -1) != 0) return emptyList()
        val arr = root.optJSONArray("data") ?: return emptyList()
        return parseVideoArray(arr, region, isTrendingFeed = true)
    }

    private suspend fun getJson(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .build()
        TikWmGate.awaitTurn()
        val text = client.fetchText(request)?.takeIf { it.trimStart().startsWith("{") } ?: return null
        return runCatching { JSONObject(text) }.getOrNull()
    }

    private fun parseVideoArray(
        arr: JSONArray,
        region: HispanicRegion,
        extraTag: String? = null,
        isTrendingFeed: Boolean = false
    ): List<ViralVideo> {
        val list = ArrayList<ViralVideo>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val videoId = item.optString("video_id").ifBlank { item.optString("id") }
            if (videoId.isBlank()) continue

            val rawTitle = item.optString("title").trim()
            val views = item.optLong("play_count", 0L)
            if (isTrendingFeed) {
                // Promoted posts and worldwide hits in other languages slip into the regional feeds
                if (item.optBoolean("is_ad") || views < MIN_TRENDING_VIEWS) continue
                if (!SpanishContent.isRelevant(item.optString("region"), rawTitle)) continue
            }
            val authorObj = item.optJSONObject("author")
            val authorName = authorObj?.optString("nickname")?.ifBlank { null } ?: "Creador TikTok"
            val uniqueId = authorObj?.optString("unique_id")?.ifBlank { null } ?: "tiktok_es"

            val title = rawTitle.ifBlank { "Video viral de $authorName en TikTok" }
            val cover = item.optString("cover").ifBlank { item.optString("origin_cover") }
            val playUrl = (item.optString("play").takeIf { it.startsWith("http") }
                ?: item.optString("wmplay").takeIf { it.startsWith("http") })
                ?.replaceFirst("http://", "https://")

            val likes = item.optLong("digg_count", 0L)
            val comments = item.optLong("comment_count", 0L)
            val shares = item.optLong("share_count", 0L)
            val duration = item.optInt("duration", 0)

            val extractedTags = Formatters.extractHashtags(title, maxCount = 8)
            val tags = if (!extraTag.isNullOrBlank() && extractedTags.none { Formatters.normalizeTagSlug(it) == extraTag }) {
                listOf(extraTag) + extractedTags
            } else extractedTags
            val category = Formatters.classifyCategory(
                title = title,
                author = authorName,
                tags = tags,
                durationSeconds = duration,
                platform = Platform.TIKTOK
            )

            val webUrl = "https://www.tiktok.com/@$uniqueId/video/$videoId"
            val embedUrl = "https://www.tiktok.com/player/v1/$videoId?autoplay=1&music_info=1&description=1"

            list.add(
                ViralVideo(
                    id = "tt_$videoId",
                    title = title,
                    description = if (isTrendingFeed) "Tendencia en TikTok ${region.displayName} · @$uniqueId" else "TikTok de @$uniqueId",
                    creatorName = authorName,
                    creatorHandle = "@$uniqueId",
                    platform = Platform.TIKTOK,
                    category = category,
                    region = region,
                    thumbnailUrl = cover,
                    videoUrl = webUrl,
                    directStreamUrl = playUrl,
                    embedUrl = embedUrl,
                    playbackSource = if (playUrl != null) PlaybackSource.DIRECT_MP4 else PlaybackSource.TIKTOK_EMBED,
                    views = views,
                    likes = likes,
                    comments = comments,
                    shares = shares,
                    durationSeconds = duration,
                    publishedLabel = if (isTrendingFeed) "Tendencia · TikTok ${region.displayName}" else "TikTok",
                    publishedAtMs = item.optLong("create_time", 0L) * 1000L,
                    tags = tags + listOf("TikTok", category.displayName),
                    isVertical = true,
                    viralScore = Formatters.computeViralScore(views, likes, comments)
                )
            )
        }
        return list
    }

    private companion object {
        const val MIN_TRENDING_VIEWS = 10_000L
    }
}
