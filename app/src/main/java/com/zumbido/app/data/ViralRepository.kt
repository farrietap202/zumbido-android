package com.zumbido.app.data

import com.zumbido.app.data.network.CuratedHispanicSeed
import com.zumbido.app.data.network.DirectUrlParser
import com.zumbido.app.data.network.FacebookLiveSource
import com.zumbido.app.data.network.InstagramLiveSource
import com.zumbido.app.data.network.TikTokLiveSource
import com.zumbido.app.data.network.YouTubeLiveSource
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.ViralVideo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient

/**
 * 100% Authentic Multi-Platform Spanish Viral Repository.
 * Every platform fetches ONLY genuine videos from its real network:
 * - TikTok: TikWM live Spanish regional feeds (direct TikTok CDN MP4 + real stats)
 * - Instagram: Live Spanish Instagram Reels (real instagram.com/reel/{code} + live OpenGraph stats/covers)
 * - Facebook: Live Hispanic public Facebook video pages (direct fbcdn.net MP4 + real stats/covers)
 * - YouTube: Live YouTube InnerTube Spanish Trending & Shorts (youtube.com)
 *
 * ZERO YouTube videos are ever relabeled as TikTok, Instagram, or Facebook.
 */
class ViralRepository(
    okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository
) {
    private val youtubeSource = YouTubeLiveSource(okHttpClient)
    private val tikTokSource = TikTokLiveSource(okHttpClient)
    private val instagramSource = InstagramLiveSource(okHttpClient)
    private val facebookSource = FacebookLiveSource(okHttpClient)
    val urlParser = DirectUrlParser(okHttpClient)

    suspend fun loadInitialInstantFeed(): List<ViralVideo> {
        val cached = settingsRepository.loadFeedCache()
            // Discard any legacy v1.0.0 cached items where YT videos had tt_yt_/ig_yt_/fb_yt_ prefixes
            .filterNot { it.id.startsWith("tt_yt_") || it.id.startsWith("ig_yt_") || it.id.startsWith("fb_yt_") }
        return if (cached.size >= 8) cached else CuratedHispanicSeed.initialCatalog
    }

    suspend fun fetchLiveViralFeed(region: HispanicRegion): List<ViralVideo> = coroutineScope {
        val ytDeferred = async {
            withTimeoutOrNull(11_000L) {
                val trending = youtubeSource.fetchTrending(region, maxItems = 18)
                val shorts = youtubeSource.searchSpanishVideos(
                    query = "shorts virales humor curiosidades español",
                    region = region,
                    targetPlatform = Platform.YOUTUBE,
                    maxItems = 8
                )
                (trending + shorts).distinctBy { it.id }
            }.orEmpty()
        }

        val tikTokDeferred = async {
            withTimeoutOrNull(14_000L) {
                tikTokSource.fetchTrending(region, count = 24)
            }.orEmpty()
        }

        val instagramDeferred = async {
            withTimeoutOrNull(14_000L) {
                instagramSource.fetchLiveReels(region, maxTotal = 18)
            }.orEmpty()
        }

        val facebookDeferred = async {
            withTimeoutOrNull(14_000L) {
                facebookSource.fetchLiveVideos(region, maxTotal = 22)
            }.orEmpty()
        }

        val ytItems = ytDeferred.await()
        val ttItems = tikTokDeferred.await()
        val igItems = instagramDeferred.await()
        val fbItems = facebookDeferred.await()

        val interleaved = interleaveLists(listOf(ttItems, igItems, fbItems, ytItems))

        val merged = LinkedHashMap<String, ViralVideo>()
        val seenTitles = HashSet<String>()
        for (video in interleaved) {
            val titleKey = "${video.platform.name}_${video.title.lowercase().take(42)}"
            if (seenTitles.add(titleKey)) {
                merged.putIfAbsent(video.id, video)
            }
        }

        if (merged.values.none { it.platform == Platform.YOUTUBE }) {
            CuratedHispanicSeed.initialCatalog.forEach { merged.putIfAbsent(it.id, it) }
        }

        val finalFeed = merged.values.toList().ifEmpty { CuratedHispanicSeed.initialCatalog }
        settingsRepository.saveFeedCache(finalFeed)
        finalFeed
    }

    suspend fun searchLiveAcrossPlatforms(
        query: String,
        region: HispanicRegion,
        platformFilter: Platform?
    ): List<ViralVideo> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@coroutineScope emptyList()

        // Direct URL paste support for all 4 networks
        if (urlParser.looksLikeVideoUrl(trimmed)) {
            val parsed = urlParser.parseUrlToVideo(trimmed)
            return@coroutineScope listOfNotNull(parsed)
        }

        // Only query authentic network search endpoints (never disguise YouTube as IG/FB/TikTok!)
        val jobs = buildList {
            if (platformFilter == null || platformFilter == Platform.YOUTUBE) {
                add(async {
                    withTimeoutOrNull(7_000L) {
                        youtubeSource.searchSpanishVideos(
                            query = "$trimmed español",
                            region = region,
                            targetPlatform = Platform.YOUTUBE,
                            maxItems = 14
                        )
                    }.orEmpty()
                })
            }
            if (platformFilter == null || platformFilter == Platform.TIKTOK) {
                add(async {
                    withTimeoutOrNull(7_000L) {
                        tikTokSource.search(trimmed, region, count = 12)
                    }.orEmpty()
                })
            }
        }

        val batches = jobs.map { it.await() }
        val unique = LinkedHashMap<String, ViralVideo>()
        for (video in interleaveLists(batches)) {
            unique.putIfAbsent(video.id, video)
        }
        unique.values.toList()
    }

    private fun interleaveLists(lists: List<List<ViralVideo>>): List<ViralVideo> {
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        val out = ArrayList<ViralVideo>(lists.sumOf { it.size })
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) out.add(list[i])
            }
        }
        return out
    }
}
