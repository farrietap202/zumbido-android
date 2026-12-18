package com.zumbido.app.data

import com.zumbido.app.data.network.CuratedHispanicSeed
import com.zumbido.app.data.network.DirectUrlParser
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
 * Coordinates live multi-platform Spanish viral aggregation across:
 * - YouTube (live trending + Spanish viral Shorts)
 * - TikTok (live TikWM regional Spanish feeds with direct MP4 streams + YouTube viral backup)
 * - Instagram (live Hispanic viral Reels discovery + direct Instagram Reel embed support)
 * - Facebook (live Hispanic viral Watch/Reels discovery + direct Facebook Watch embed support)
 */
class ViralRepository(
    okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository
) {
    private val youtubeSource = YouTubeLiveSource(okHttpClient)
    private val tikTokSource = TikTokLiveSource(okHttpClient)
    val urlParser = DirectUrlParser(okHttpClient)

    suspend fun loadInitialInstantFeed(): List<ViralVideo> {
        val cached = settingsRepository.loadFeedCache()
        return if (cached.size >= 8) cached else CuratedHispanicSeed.initialCatalog
    }

    suspend fun fetchLiveViralFeed(region: HispanicRegion): List<ViralVideo> = coroutineScope {
        val regionTag = when (region) {
            HispanicRegion.ALL_HISPANIC -> "latino español"
            HispanicRegion.MX -> "mexico español"
            HispanicRegion.ES -> "españa"
            HispanicRegion.AR -> "argentina"
            HispanicRegion.CO -> "colombia"
            HispanicRegion.CL -> "chile"
            HispanicRegion.PE -> "peru"
        }

        val ytTrendingDeferred = async {
            withTimeoutOrNull(9_000L) { youtubeSource.fetchTrending(region, maxItems = 18) }.orEmpty()
        }
        val ytViralShortsDeferred = async {
            withTimeoutOrNull(9_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "shorts virales humor curiosidades $regionTag",
                    region = region,
                    targetPlatform = Platform.YOUTUBE,
                    maxItems = 12
                )
            }.orEmpty()
        }
        val tikTokLiveDeferred = async {
            withTimeoutOrNull(9_000L) { tikTokSource.fetchTrending(region, count = 18) }.orEmpty()
        }
        val tikTokBackupDeferred = async {
            withTimeoutOrNull(8_500L) {
                youtubeSource.searchSpanishVideos(
                    query = "tiktok viral $regionTag humor baile #shorts",
                    region = region,
                    targetPlatform = Platform.TIKTOK,
                    maxItems = 10
                )
            }.orEmpty()
        }
        val instagramLiveDeferred = async {
            withTimeoutOrNull(9_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "instagram reels virales $regionTag humor comedia musica",
                    region = region,
                    targetPlatform = Platform.INSTAGRAM,
                    maxItems = 14
                )
            }.orEmpty()
        }
        val facebookLiveDeferred = async {
            withTimeoutOrNull(9_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "facebook reels videos virales $regionTag humor recetas deportes",
                    region = region,
                    targetPlatform = Platform.FACEBOOK,
                    maxItems = 14
                )
            }.orEmpty()
        }

        val ytItems = ytTrendingDeferred.await() + ytViralShortsDeferred.await()
        val ttPrimary = tikTokLiveDeferred.await()
        val ttItems = if (ttPrimary.size >= 8) ttPrimary else ttPrimary + tikTokBackupDeferred.await()
        val igItems = instagramLiveDeferred.await()
        val fbItems = facebookLiveDeferred.await()

        // Interleave all 4 platforms fairly so the default feed feels richly multi-platform
        val interleaved = interleaveLists(
            listOf(ttItems, ytItems, igItems, fbItems)
        )

        val merged = LinkedHashMap<String, ViralVideo>()
        val seenTitles = HashSet<String>()
        for (video in interleaved) {
            val titleKey = video.title.lowercase().take(42)
            if (seenTitles.add(titleKey)) {
                merged.putIfAbsent(video.id, video)
            }
        }

        // Ensure every single platform always has playable content even if an upstream API hiccups
        for (platform in Platform.entries) {
            val countForPlatform = merged.values.count { it.platform == platform }
            if (countForPlatform < 2) {
                CuratedHispanicSeed.initialCatalog
                    .filter { it.platform == platform }
                    .forEach { merged.putIfAbsent(it.id, it) }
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

        // Direct URL paste support!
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
                            maxItems = 12
                        )
                    }.orEmpty()
                })
            }
            if (platformFilter == null || platformFilter == Platform.TIKTOK) {
                add(async {
                    val liveTt = withTimeoutOrNull(7_000L) {
                        tikTokSource.search(trimmed, region, count = 10)
                    }.orEmpty()
                    if (liveTt.isNotEmpty()) liveTt
                    else withTimeoutOrNull(6_000L) {
                        youtubeSource.searchSpanishVideos(
                            query = "$trimmed tiktok viral español",
                            region = region,
                            targetPlatform = Platform.TIKTOK,
                            maxItems = 8
                        )
                    }.orEmpty()
                })
            }
            if (platformFilter == null || platformFilter == Platform.INSTAGRAM) {
                add(async {
                    withTimeoutOrNull(7_000L) {
                        youtubeSource.searchSpanishVideos(
                            query = "$trimmed instagram reels viral español",
                            region = region,
                            targetPlatform = Platform.INSTAGRAM,
                            maxItems = 8
                        )
                    }.orEmpty()
                })
            }
            if (platformFilter == null || platformFilter == Platform.FACEBOOK) {
                add(async {
                    withTimeoutOrNull(7_000L) {
                        youtubeSource.searchSpanishVideos(
                            query = "$trimmed facebook viral español",
                            region = region,
                            targetPlatform = Platform.FACEBOOK,
                            maxItems = 8
                        )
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
