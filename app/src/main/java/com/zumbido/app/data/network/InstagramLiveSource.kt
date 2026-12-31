package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
import com.zumbido.app.util.PublishedTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Instagram Reels aggregator: finds reels embedded in per-country entertainment RSS feeds and
 * resolves their public metadata from Instagram.
 */
class InstagramLiveSource(private val client: OkHttpClient) {

    private val verifiedFallbackShortcodes = listOf(
        "DbnBMD6tjrE",
        "Dbk8WZgND7r",
        "DbiEgl5NyA_",
        "Dbk8qMFNl30",
        "Dboz5xTSr79",
        "DhANk1no7lq",
        "Dg5uZ3FApxS",
        "DgNiy4fI85F"
    )

    private val feedUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private data class RssFeed(val region: HispanicRegion, val url: String)

    private val rssFeeds = listOf(
        RssFeed(HispanicRegion.CR, "https://www.nacion.com/arc/outboundfeeds/rss/category/viva/?outputType=xml"),
        RssFeed(HispanicRegion.MX, "https://los40.com.mx/arc/outboundfeeds/rss/?outputType=xml"),
        RssFeed(HispanicRegion.ES, "https://los40.com/arc/outboundfeeds/rss/?outputType=xml"),
        RssFeed(HispanicRegion.CO, "https://los40.com.co/arc/outboundfeeds/rss/?outputType=xml"),
        RssFeed(HispanicRegion.AR, "https://los40.com.ar/arc/outboundfeeds/rss/?outputType=xml"),
        RssFeed(HispanicRegion.CL, "https://los40.cl/arc/outboundfeeds/rss/?outputType=xml")
    )

    private val codeRegex = Regex("""instagram\.com/(?:[^/"'\s<>]+/)?reel/([A-Za-z0-9_-]{8,15})""")
    private val itemRegex = Regex("""<item>(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)

    suspend fun fetchLiveReels(
        region: HispanicRegion,
        pageOffset: Int = 0,
        maxTotal: Int = 16
    ): List<ViralVideo> = coroutineScope {
        val batches = rssFeeds.map { feed ->
            async { feed.region to extractRecentShortcodes(fetchRssXml(feed.url).orEmpty()) }
        }.awaitAll()

        // The user's own country first, then the rest taking turns
        val (own, others) = batches.partition { it.first == region }
        val regionByCode = LinkedHashMap<String, HispanicRegion>()
        for (group in listOf(own, others)) {
            group.map { (feedRegion, codes) -> codes.map { it to feedRegion } }
                .roundRobin()
                .forEach { (code, feedRegion) -> regionByCode.putIfAbsent(code, feedRegion) }
        }
        verifiedFallbackShortcodes.forEach { regionByCode.putIfAbsent(it, HispanicRegion.ALL_HISPANIC) }

        regionByCode.entries.toList()
            .drop(pageOffset * maxTotal)
            .take(maxTotal + 6)
            .map { (code, feedRegion) -> async { resolveReelMetadata(code, feedRegion) } }
            .awaitAll().filterNotNull().distinctBy { it.id }.take(maxTotal)
    }

    /**
     * Searches the RSS articles that embed Instagram Reels for the user's query, then resolves
     * the matched Reels live from Instagram.
     */
    suspend fun searchLiveReels(query: String, maxTotal: Int = 10): List<ViralVideo> =
        coroutineScope {
            val qNorm = Formatters.normalizeForSearch(query)
            val tokens = qNorm.split(" ").filter { it.length >= 2 }
            if (tokens.isEmpty()) return@coroutineScope emptyList()

            val matched = LinkedHashMap<String, HispanicRegion>()
            val xmls = rssFeeds.map { feed ->
                async { feed.region to fetchRssXml(feed.url).orEmpty() }
            }.awaitAll()

            for ((feedRegion, xml) in xmls) {
                for (itemMatch in itemRegex.findAll(xml)) {
                    val block = itemMatch.groupValues[1]
                    if (!block.contains("instagram.com")) continue
                    val normBlock = Formatters.normalizeForSearch(block)
                    if (tokens.any { normBlock.contains(it) }) {
                        codeRegex.findAll(block).forEach { matched.putIfAbsent(it.groupValues[1], feedRegion) }
                    }
                }
            }

            matched.entries.take(maxTotal + 4)
                .map { (code, feedRegion) -> async { resolveReelMetadata(code, feedRegion) } }
                .awaitAll().filterNotNull().distinctBy { it.id }.take(maxTotal)
        }

    suspend fun searchByHashtag(rawTag: String, region: HispanicRegion, maxTotal: Int = 16): List<ViralVideo> {
        val slug = Formatters.normalizeTagSlug(rawTag)
        if (slug.length < 2) return emptyList()
        val matched = searchLiveReels(slug, maxTotal = maxTotal)
        if (matched.size >= 4) return matched
        val fresh = fetchLiveReels(region, pageOffset = 0, maxTotal = maxTotal + 6)
        return (matched + fresh.filter { v ->
            val allText = Formatters.normalizeForSearch("${v.title} ${v.tags.joinToString(" ")} ${v.creatorName}")
            allText.contains(slug)
        }).distinctBy { it.id }.take(maxTotal)
    }

    private suspend fun fetchRssXml(rssUrl: String): String? = client.fetchText(
        Request.Builder()
            .url(rssUrl)
            .header("User-Agent", feedUa)
            .header("Accept", "application/xml,text/xml,*/*")
            .build()
    )

    /** Some feeds keep republishing years-old articles; those reels are not a trend anymore. */
    private fun extractRecentShortcodes(xml: String): List<String> {
        val oldest = System.currentTimeMillis() - MAX_REEL_AGE_MS
        return codeRegex.findAll(xml)
            .map { it.groupValues[1] }
            .distinct()
            .filter { PublishedTime.fromInstagramShortcode(it) >= oldest }
            .take(40)
            .toList()
    }

    private suspend fun resolveReelMetadata(shortcode: String, region: HispanicRegion): ViralVideo? {
        val html = client.fetchText(
            Request.Builder()
                .url("https://www.instagram.com/reel/$shortcode/")
                .header("User-Agent", "curl/8.4.0")
                .header("Accept", "text/html,application/xhtml+xml,*/*")
                .header("Accept-Language", "es-ES,es;q=0.9")
                .build()
        ) ?: return null

        val rawDesc = Regex("""property="og:description"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
            ?.let(Formatters::decodeHtmlEntities)
            ?: return null
        val rawImg = Regex("""property="og:image"\s+content="([^"]+)"""").find(html)?.groupValues?.get(1)
            ?.let(Formatters::decodeHtmlEntities)
            ?: ""
        if (rawImg.isBlank()) return null

        val likesText = Regex("""([\d.,]+\s*[KMBkmb]?)\s+likes?""", RegexOption.IGNORE_CASE)
            .find(rawDesc)?.groupValues?.get(1)
        val commentsText = Regex("""([\d.,]+\s*[KMBkmb]?)\s+comments?""", RegexOption.IGNORE_CASE)
            .find(rawDesc)?.groupValues?.get(1)
        val handle = InstagramCaption.handleOf(rawDesc) ?: "instagram"

        val caption = InstagramCaption.captionOf(rawDesc)

        val likes = Formatters.parseSpanishViewCount(likesText)
        val comments = Formatters.parseSpanishViewCount(commentsText)
        val views = likes * 11L

        val title = caption.take(125).ifBlank { "Reel de @$handle en Instagram" }
        val tags = Formatters.extractHashtags("$caption $rawDesc", maxCount = 8)
        val category = Formatters.classifyCategory(
            title = title,
            author = handle,
            tags = tags,
            platform = Platform.INSTAGRAM
        )

        return ViralVideo(
            id = "ig_$shortcode",
            title = title,
            description = "Reel de @$handle en Instagram",
            creatorName = handle,
            creatorHandle = "@$handle",
            platform = Platform.INSTAGRAM,
            category = category,
            region = region,
            thumbnailUrl = rawImg,
            videoUrl = "https://www.instagram.com/reel/$shortcode/",
            directStreamUrl = null,
            embedUrl = "https://www.instagram.com/reel/$shortcode/embed/",
            playbackSource = PlaybackSource.INSTAGRAM_EMBED,
            views = views,
            likes = likes,
            comments = comments,
            viewsEstimated = true,
            publishedLabel = "Instagram Reels",
            publishedAtMs = PublishedTime.fromInstagramShortcode(shortcode),
            tags = tags + listOf("Instagram", "Reels", handle, category.displayName),
            isVertical = true,
            viralScore = Formatters.computeViralScore(views, likes, comments)
        )
    }

    private companion object {
        const val MAX_REEL_AGE_MS = 120L * 86_400_000L
    }
}

/** Parses Instagram's og:description: `1,424 likes, 10 comments - handle el December 28, 2026: "caption"`. */
internal object InstagramCaption {
    // "on" or "el" depending on the language Instagram answers in; likes can be hidden
    private val handleRegex = Regex("""(?:^|-\s+)([A-Za-z0-9._]+)\s+(?:on|el)\s+\p{Lu}""")
    private val captionRegex = Regex(""":\s*"(.*)"\s*\.?\s*$""", RegexOption.DOT_MATCHES_ALL)
    private val whitespace = Regex("\\s+")

    fun handleOf(description: String): String? = handleRegex.find(description)?.groupValues?.get(1)

    fun captionOf(description: String): String =
        captionRegex.find(description)?.groupValues?.get(1)?.replace(whitespace, " ")?.trim().orEmpty()
}
