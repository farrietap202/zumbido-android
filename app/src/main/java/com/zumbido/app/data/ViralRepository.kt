package com.zumbido.app.data

import android.content.Context
import com.zumbido.app.data.network.CuratedHispanicSeed
import com.zumbido.app.data.network.DirectUrlParser
import com.zumbido.app.data.network.FacebookLiveSource
import com.zumbido.app.data.network.InstagramLiveSource
import com.zumbido.app.data.network.PlaybackResolver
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
 * Definitive Multi-Platform Spanish Viral Repository with:
 * - Guaranteed real content across TikTok, Instagram, Facebook, and YouTube
 * - Endless "Cargar más videos" pagination across all 4 platforms
 * - Deep live search across all 4 networks (YouTube + TikTok + Instagram + Facebook)
 * - On-demand PlaybackResolver (fresh direct MP4 streams + sanitized official embeds)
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
    val playbackResolver = PlaybackResolver(okHttpClient)
    val urlParser = DirectUrlParser(okHttpClient)

    private val ytLoadMoreTopics = listOf(
        "humor latino viral gracioso",
        "musica latina tendencia oficial",
        "goles futbol virales resumen",
        "curiosidades increibles datos español",
        "recetas faciles rapidas comida",
        "gaming español mejores momentos clips",
        "podcasts virales entrevistas español",
        "tecnologia trucos celular android",
        "shorts virales comedia mexico españa argentina",
        "viajes lugares increibles vlog español",
        "reacciones graciosas virales español",
        "memes chistes comedia en español"
    )

    suspend fun loadInitialInstantFeed(): List<ViralVideo> {
        val cached = settingsRepository.loadFeedCache()
            .filterNot { it.id.startsWith("tt_yt_") || it.id.startsWith("ig_yt_") || it.id.startsWith("fb_yt_") }
            .filterNot { it.embedUrl?.contains("/embed/v2/=es") == true }
            .map { remoteFeedSource.sanitizeVideo(it) }
        val hasAll4Cached = Platform.entries.all { p -> cached.any { it.platform == p } }
        if (cached.size >= 20 && hasAll4Cached) return cached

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
                    maxItems = 10
                )
                (trending + shorts).distinctBy { it.id }
            }.orEmpty()
        }
        val tikTokLiveDeferred = async {
            withTimeoutOrNull(12_000L) {
                tikTokSource.fetchTrending(region, pageOffset = 0, count = 24)
            }.orEmpty()
        }
        val instagramLiveDeferred = async {
            withTimeoutOrNull(11_000L) {
                instagramSource.fetchLiveReels(region, pageOffset = 0, maxTotal = 16)
            }.orEmpty()
        }
        val facebookLiveDeferred = async {
            withTimeoutOrNull(11_000L) {
                facebookSource.fetchLiveVideos(region, pageOffset = 0, maxTotal = 18)
            }.orEmpty()
        }

        val remoteCdn = remoteCdnDeferred.await()
        val bundled = bundledDeferred.await()
        val cdnPool = if (remoteCdn.size >= 12) remoteCdn else (remoteCdn + bundled).distinctBy { it.id }

        val ytItems = ytDeferred.await().ifEmpty { CuratedHispanicSeed.initialCatalog }
        val ttItems = (tikTokLiveDeferred.await() + cdnPool.filter { it.platform == Platform.TIKTOK })
            .distinctBy { it.id }
            .take(40)
        val igItems = (instagramLiveDeferred.await() + cdnPool.filter { it.platform == Platform.INSTAGRAM })
            .distinctBy { it.id }
            .take(26)
        val fbItems = (facebookLiveDeferred.await() + cdnPool.filter { it.platform == Platform.FACEBOOK })
            .distinctBy { it.id }
            .take(28)

        val interleaved = interleaveLists(listOf(ttItems, igItems, fbItems, ytItems))
        val finalFeed = interleaved.distinctBy { it.id }.ifEmpty { CuratedHispanicSeed.initialCatalog }
        settingsRepository.saveFeedCache(finalFeed)
        finalFeed
    }

    /**
     * Loads an additional fresh batch of real viral videos when the user taps "Cargar más videos".
     * Rotates queries, regional TikTok pools, Instagram RSS pages, and Facebook creator pages.
     */
    suspend fun loadMoreViralVideos(
        page: Int,
        region: HispanicRegion,
        selectedPlatform: Platform?,
        existingIds: Set<String>
    ): List<ViralVideo> = coroutineScope {
        val jobs = buildList {
            if (selectedPlatform == null || selectedPlatform == Platform.YOUTUBE) {
                add(async {
                    val topic = ytLoadMoreTopics[page % ytLoadMoreTopics.size]
                    val topic2 = ytLoadMoreTopics[(page + 5) % ytLoadMoreTopics.size]
                    val a = withTimeoutOrNull(8_500L) {
                        youtubeSource.searchSpanishVideos(topic, region, Platform.YOUTUBE, maxItems = 14)
                    }.orEmpty()
                    val b = if (selectedPlatform == Platform.YOUTUBE) {
                        withTimeoutOrNull(8_500L) {
                            youtubeSource.searchSpanishVideos(topic2, region, Platform.YOUTUBE, maxItems = 12)
                        }.orEmpty()
                    } else emptyList()
                    (a + b).distinctBy { it.id }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.TIKTOK) {
                add(async {
                    withTimeoutOrNull(11_000L) {
                        tikTokSource.fetchTrending(region, pageOffset = page, count = 20)
                    }.orEmpty()
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.INSTAGRAM) {
                add(async {
                    withTimeoutOrNull(11_000L) {
                        instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 14)
                    }.orEmpty()
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.FACEBOOK) {
                add(async {
                    withTimeoutOrNull(11_000L) {
                        facebookSource.fetchLiveVideos(region, pageOffset = page, maxTotal = 14)
                    }.orEmpty()
                })
            }
        }

        val batches = jobs.map { it.await() }
        interleaveLists(batches)
            .filterNot { existingIds.contains(it.id) }
            .distinctBy { it.id }
    }

    suspend fun searchLiveAcrossPlatforms(
        query: String,
        region: HispanicRegion,
        platformFilter: Platform?,
        page: Int = 0
    ): List<ViralVideo> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@coroutineScope emptyList()

        if (urlParser.looksLikeVideoUrl(trimmed)) {
            val parsed = urlParser.parseUrlToVideo(trimmed)
            return@coroutineScope listOfNotNull(parsed)
        }

        val pageSuffix = when (page % 4) {
            0 -> "español"
            1 -> "viral español"
            2 -> "latino comedia tendencia"
            else -> "shorts clips español"
        }

        val jobs = buildList {
            if (platformFilter == null || platformFilter == Platform.YOUTUBE) {
                add(async {
                    withTimeoutOrNull(7_500L) {
                        youtubeSource.searchSpanishVideos(
                            query = "$trimmed $pageSuffix",
                            region = region,
                            targetPlatform = Platform.YOUTUBE,
                            maxItems = 16
                        )
                    }.orEmpty()
                })
            }
            if (platformFilter == null || platformFilter == Platform.TIKTOK) {
                add(async {
                    val searchHits = withTimeoutOrNull(6_500L) {
                        tikTokSource.search(trimmed, region, count = 14)
                    }.orEmpty()
                    if (searchHits.isNotEmpty()) searchHits
                    else withTimeoutOrNull(7_000L) {
                        tikTokSource.fetchTrending(region, pageOffset = page + 1, count = 14)
                    }.orEmpty()
                })
            }
            if (platformFilter == null || platformFilter == Platform.INSTAGRAM) {
                add(async {
                    withTimeoutOrNull(7_500L) {
                        instagramSource.searchLiveReels(trimmed, region, maxTotal = 10)
                    }.orEmpty()
                })
            }
            if (platformFilter == null || platformFilter == Platform.FACEBOOK) {
                add(async {
                    withTimeoutOrNull(7_500L) {
                        facebookSource.searchLiveVideos(trimmed, maxTotal = 12)
                    }.orEmpty()
                })
            }
        }

        val batches = jobs.map { it.await() }
        interleaveLists(batches).distinctBy { it.id }
    }

    suspend fun resolveForPlayback(video: ViralVideo): ViralVideo {
        return playbackResolver.resolveForPlayback(video)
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
