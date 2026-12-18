package com.zumbido.app.data

import android.content.Context
import com.zumbido.app.data.network.CuratedHispanicSeed
import com.zumbido.app.data.network.DirectUrlParser
import com.zumbido.app.data.network.FacebookLiveSource
import com.zumbido.app.data.network.InstagramLiveSource
import com.zumbido.app.data.network.RemoteFeedSource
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
 * Definitive, 100% Authentic Multi-Platform Spanish Viral Repository.
 *
 * Combines 2 real-time layers for every network so NO platform is EVER empty even on
 * carrier IPs where TikWM/Facebook/Instagram rate-limit mobile connections:
 *  - Layer A (On-device Live): YouTube InnerTube + TikTok TikWM + Instagram LOS40/OpenGraph + Facebook Public Pages
 *  - Layer B (Global CDN Live): Auto-updated GitHub feed (feeds/viral_feed.json, refreshed every 4h by GitHub Actions)
 *    + live TikTok official oEmbed thumbnail refresh + bundled real offline seed asset!
 *
 * ZERO YouTube videos are ever disguised as TikTok, Instagram, or Facebook.
 */
class ViralRepository(
    context: Context,
    okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository
) {
    private val youtubeSource = YouTubeLiveSource(okHttpClient)
    private val tikTokSource = TikTokLiveSource(okHttpClient)
    private val instagramSource = InstagramLiveSource(okHttpClient)
    private val facebookSource = FacebookLiveSource(okHttpClient)
    private val remoteFeedSource = RemoteFeedSource(context, okHttpClient)
    val urlParser = DirectUrlParser(okHttpClient)

    suspend fun loadInitialInstantFeed(): List<ViralVideo> {
        val cached = settingsRepository.loadFeedCache()
            .filterNot { it.id.startsWith("tt_yt_") || it.id.startsWith("ig_yt_") || it.id.startsWith("fb_yt_") }
        val hasAll4Cached = Platform.entries.all { p -> cached.any { it.platform == p } }
        if (cached.size >= 16 && hasAll4Cached) return cached

        val bundled = remoteFeedSource.loadBundledFallbackFeed()
        val combined = interleaveLists(
            listOf(
                bundled.filter { it.platform == Platform.TIKTOK },
                bundled.filter { it.platform == Platform.INSTAGRAM },
                bundled.filter { it.platform == Platform.FACEBOOK },
                CuratedHispanicSeed.initialCatalog
            )
        )
        return combined.ifEmpty { CuratedHispanicSeed.initialCatalog }
    }

    suspend fun fetchLiveViralFeed(region: HispanicRegion): List<ViralVideo> = coroutineScope {
        val remoteCdnDeferred = async {
            withTimeoutOrNull(8_000L) { remoteFeedSource.fetchRemoteGitHubFeed() }.orEmpty()
        }
        val bundledDeferred = async {
            remoteFeedSource.loadBundledFallbackFeed()
        }
        val ytDeferred = async {
            withTimeoutOrNull(10_000L) {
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
        val tikTokLiveDeferred = async {
            withTimeoutOrNull(13_000L) {
                tikTokSource.fetchTrending(region, count = 22)
            }.orEmpty()
        }
        val instagramLiveDeferred = async {
            withTimeoutOrNull(12_000L) {
                instagramSource.fetchLiveReels(region, maxTotal = 16)
            }.orEmpty()
        }
        val facebookLiveDeferred = async {
            withTimeoutOrNull(12_000L) {
                facebookSource.fetchLiveVideos(region, maxTotal = 20)
            }.orEmpty()
        }

        val remoteCdn = remoteCdnDeferred.await()
        val bundled = bundledDeferred.await()
        val cdnPool = if (remoteCdn.size >= 12) remoteCdn else (remoteCdn + bundled).distinctBy { it.id }

        val ytItems = ytDeferred.await().ifEmpty { CuratedHispanicSeed.initialCatalog }

        // TikTok: prefer live TikWM (direct MP4!) and always guarantee real TikToks via GitHub CDN + oEmbed thumbs
        val ttLive = tikTokLiveDeferred.await()
        val ttCdn = cdnPool.filter { it.platform == Platform.TIKTOK }
        val ttCombinedRaw = (ttLive + ttCdn).distinctBy { it.id }.take(28)
        val ttItems = if (ttLive.size < 6 && ttCombinedRaw.isNotEmpty()) {
            withTimeoutOrNull(5_000L) { remoteFeedSource.refreshTikTokThumbnailsIfNeeded(ttCombinedRaw) }
                ?: ttCombinedRaw
        } else {
            ttCombinedRaw
        }

        // Instagram: prefer live LOS40/IG OpenGraph + guarantee real Reels from GitHub CDN
        val igLive = instagramLiveDeferred.await()
        val igCdn = cdnPool.filter { it.platform == Platform.INSTAGRAM }
        val igItems = (igLive + igCdn).distinctBy { it.id }.take(22)

        // Facebook: prefer live public pages (direct fbcdn.net MP4!) + guarantee real FB Watch from GitHub CDN
        val fbLive = facebookLiveDeferred.await()
        val fbCdn = cdnPool.filter { it.platform == Platform.FACEBOOK }
        val fbItems = (fbLive + fbCdn).distinctBy { it.id }.take(24)

        val interleaved = interleaveLists(listOf(ttItems, igItems, fbItems, ytItems))

        val merged = LinkedHashMap<String, ViralVideo>()
        val seenKeys = HashSet<String>()
        for (video in interleaved) {
            val dedupKey = "${video.platform.name}_${video.id}"
            if (seenKeys.add(dedupKey)) {
                merged.putIfAbsent(video.id, video)
            }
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

        if (urlParser.looksLikeVideoUrl(trimmed)) {
            val parsed = urlParser.parseUrlToVideo(trimmed)
            return@coroutineScope listOfNotNull(parsed)
        }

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
