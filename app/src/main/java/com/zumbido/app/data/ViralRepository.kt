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
import java.util.concurrent.ConcurrentHashMap

/**
 * Unlimited Multi-Platform Spanish Viral Repository:
 * - ZERO artificial caps on total videos or search results
 * - Dedicated Spanish Humor, Comedy, Memes & All-Topics discovery across all 4 networks
 * - True YouTube continuation-token pagination for endless search & home browsing
 * - On-demand PlaybackResolver & universal VideoDownloader support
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
    val videoDownloader = VideoDownloader(context, okHttpClient, playbackResolver)
    val urlParser = DirectUrlParser(okHttpClient)

    // Stores real YouTube continuation tokens per search query for truly unlimited search pagination!
    private val ytSearchContinuations = ConcurrentHashMap<String, String>()

    private val ytEndlessTopics = listOf(
        "humor latino memes graciosos viral español",
        "comedia sketches chistes risa español",
        "videos graciosos caidas fails viral español",
        "musica latina tendencia reggaeton oficial",
        "goles futbol jugadas virales español",
        "curiosidades increibles datos ciencia español",
        "recetas faciles rapidas comida deliciosa",
        "gaming español mejores momentos clips graciosos",
        "podcasts virales entrevistas historias español",
        "tecnologia trucos celular android ia",
        "shorts virales comedia mexico españa argentina",
        "viajes lugares increibles vlog español",
        "reacciones graciosas virales stream español",
        "stand up comedy comedia latina mejores chistes",
        "animales graciosos videos tiernos viral español",
        "retos bromas pesadas virales español",
        "deportes momentos epicos futbol boxeo español",
        "parodias imitaciones humor español"
    )

    suspend fun loadInitialInstantFeed(): List<ViralVideo> {
        val bundled = remoteFeedSource.loadBundledFallbackFeed()
        val cached = settingsRepository.loadFeedCache()
            .filterNot { it.id.startsWith("tt_yt_") || it.id.startsWith("ig_yt_") || it.id.startsWith("fb_yt_") }
            .filterNot { it.embedUrl?.contains("/embed/v2/=es") == true }
            .map { remoteFeedSource.sanitizeVideo(it) }

        // Always merge bundled mega-seed + disk cache so upgrading from older versions
        // IMMEDIATELY unlocks the full 350+ multi-platform catalog on millisecond 0!
        val mergedPool = (cached + bundled + CuratedHispanicSeed.initialCatalog).distinctBy { it.id }
        return interleaveLists(
            listOf(
                mergedPool.filter { it.platform == Platform.TIKTOK },
                mergedPool.filter { it.platform == Platform.INSTAGRAM },
                mergedPool.filter { it.platform == Platform.FACEBOOK },
                mergedPool.filter { it.platform == Platform.YOUTUBE }
            )
        ).ifEmpty { CuratedHispanicSeed.initialCatalog }
    }

    suspend fun fetchLiveViralFeed(region: HispanicRegion): List<ViralVideo> = coroutineScope {
        val remoteCdnDeferred = async {
            withTimeoutOrNull(8_000L) { remoteFeedSource.fetchRemoteGitHubFeed() }.orEmpty()
        }
        val bundledDeferred = async {
            remoteFeedSource.loadBundledFallbackFeed()
        }
        val ytTrendingDeferred = async {
            withTimeoutOrNull(10_000L) { youtubeSource.fetchTrending(region, maxItems = 24) }.orEmpty()
        }
        val ytHumorDeferred = async {
            withTimeoutOrNull(10_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "humor latino comedia memes graciosos viral español",
                    region = region,
                    targetPlatform = Platform.YOUTUBE,
                    maxItems = 24
                )
            }.orEmpty()
        }
        val ytShortsDeferred = async {
            withTimeoutOrNull(10_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "shorts virales curiosidades recetas futbol español",
                    region = region,
                    targetPlatform = Platform.YOUTUBE,
                    maxItems = 22
                )
            }.orEmpty()
        }
        val tikTokLiveDeferred = async {
            withTimeoutOrNull(14_000L) {
                tikTokSource.fetchTrending(region, pageOffset = 0, count = 48)
            }.orEmpty()
        }
        val instagramLiveDeferred = async {
            withTimeoutOrNull(12_000L) {
                instagramSource.fetchLiveReels(region, pageOffset = 0, maxTotal = 28)
            }.orEmpty()
        }
        val facebookLiveDeferred = async {
            withTimeoutOrNull(13_000L) {
                facebookSource.fetchLiveVideos(region, pageOffset = 0, maxTotal = 54)
            }.orEmpty()
        }

        val remoteCdn = remoteCdnDeferred.await()
        val bundled = bundledDeferred.await()
        val cdnPool = if (remoteCdn.size >= 12) (remoteCdn + bundled).distinctBy { it.id } else bundled

        val ytItems = (
            ytTrendingDeferred.await() +
                ytHumorDeferred.await() +
                ytShortsDeferred.await() +
                cdnPool.filter { it.platform == Platform.YOUTUBE }
            ).distinctBy { it.id }
            .ifEmpty { CuratedHispanicSeed.initialCatalog }
        val ttItems = (tikTokLiveDeferred.await() + cdnPool.filter { it.platform == Platform.TIKTOK })
            .distinctBy { it.id }
        val igItems = (instagramLiveDeferred.await() + cdnPool.filter { it.platform == Platform.INSTAGRAM })
            .distinctBy { it.id }
        val fbItems = (facebookLiveDeferred.await() + cdnPool.filter { it.platform == Platform.FACEBOOK })
            .distinctBy { it.id }

        val interleaved = interleaveLists(listOf(ttItems, igItems, fbItems, ytItems))
        val finalFeed = interleaved.distinctBy { it.id }.ifEmpty { CuratedHispanicSeed.initialCatalog }
        settingsRepository.saveFeedCache(finalFeed)
        finalFeed
    }

    /**
     * Unlimited "Cargar más videos" pagination across all 4 platforms.
     * Fetches 2 diverse YouTube topics + fresh regional TikToks + deeper Instagram Reels +
     * next batch of Hispanic Facebook pages (with up to 12 videos per page) on EVERY call!
     */
    suspend fun loadMoreViralVideos(
        page: Int,
        region: HispanicRegion,
        selectedPlatform: Platform?,
        selectedCategory: com.zumbido.app.model.VideoCategory = com.zumbido.app.model.VideoCategory.ALL,
        existingIds: Set<String>
    ): List<ViralVideo> = coroutineScope {
        val categoryQuery = when (selectedCategory) {
            com.zumbido.app.model.VideoCategory.ALL -> null
            com.zumbido.app.model.VideoCategory.HUMOR -> "humor latino comedia memes chistes risa español"
            com.zumbido.app.model.VideoCategory.MUSIC_DANCE -> "musica latina reggaeton baile canciones virales"
            com.zumbido.app.model.VideoCategory.SPORTS -> "futbol goles deportes jugadas virales español"
            com.zumbido.app.model.VideoCategory.GAMING -> "gaming español videojuegos clips graciosos stream"
            com.zumbido.app.model.VideoCategory.CURIOSITIES -> "curiosidades datos increibles ciencia misterio español"
            com.zumbido.app.model.VideoCategory.FOOD_TRAVEL -> "recetas cocina comida facil viajes español"
            com.zumbido.app.model.VideoCategory.TECH -> "tecnologia trucos celular android iphone ia español"
            com.zumbido.app.model.VideoCategory.PODCAST_REACTIONS -> "podcasts entrevistas reacciones virales español"
            com.zumbido.app.model.VideoCategory.SHORTS_REELS -> "shorts virales graciosos español"
        }

        val jobs = buildList {
            if (selectedPlatform == null || selectedPlatform == Platform.YOUTUBE) {
                add(async {
                    val t1 = categoryQuery ?: ytEndlessTopics[(page * 2) % ytEndlessTopics.size]
                    val t2 = ytEndlessTopics[(page * 2 + 1) % ytEndlessTopics.size]
                    val variation = when (page % 5) {
                        0 -> ""
                        1 -> " nuevo viral"
                        2 -> " mejores momentos"
                        3 -> " tendencia 2026"
                        else -> " recopilacion clips"
                    }
                    val forcedCat = selectedCategory.takeIf { it != com.zumbido.app.model.VideoCategory.ALL }
                    val a = withTimeoutOrNull(9_000L) {
                        youtubeSource.searchSpanishVideos("$t1$variation", region, Platform.YOUTUBE, forcedCategory = forcedCat, maxItems = 28)
                    }.orEmpty()
                    val b = withTimeoutOrNull(9_000L) {
                        youtubeSource.searchSpanishVideos(
                            if (categoryQuery != null) "$categoryQuery shorts$variation" else "$t2$variation",
                            region,
                            Platform.YOUTUBE,
                            forcedCategory = forcedCat,
                            maxItems = 26
                        )
                    }.orEmpty()
                    (a + b).distinctBy { it.id }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.TIKTOK) {
                add(async {
                    withTimeoutOrNull(13_000L) {
                        tikTokSource.fetchTrending(region, pageOffset = page, count = 36)
                    }.orEmpty()
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.INSTAGRAM) {
                add(async {
                    if (categoryQuery != null) {
                        withTimeoutOrNull(12_000L) {
                            instagramSource.searchLiveReels(categoryQuery, region, maxTotal = 20)
                        }.orEmpty() + withTimeoutOrNull(10_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 20)
                        }.orEmpty()
                    } else {
                        withTimeoutOrNull(12_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 24)
                        }.orEmpty()
                    }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.FACEBOOK) {
                add(async {
                    if (categoryQuery != null) {
                        withTimeoutOrNull(12_000L) {
                            facebookSource.searchLiveVideos(categoryQuery, maxTotal = 42)
                        }.orEmpty()
                    } else {
                        withTimeoutOrNull(12_000L) {
                            facebookSource.fetchLiveVideos(region, pageOffset = page, maxTotal = 48)
                        }.orEmpty()
                    }
                })
            }
        }

        val batches = jobs.map { it.await() }
        interleaveLists(batches)
            .filterNot { existingIds.contains(it.id) }
            .distinctBy { it.id }
    }

    /**
     * Unlimited Deep Search across all 4 platforms:
     * - Page 0: Runs exact query + Spanish viral variation in parallel on YouTube (storing the real
     *   YouTube continuation token!), plus TikTok, Instagram RSS, and 8 matched Hispanic Facebook pages.
     * - Page 1..∞: Follows the real YouTube continuation token + loads more TikTok/Instagram/Facebook
     *   matches with ZERO cap!
     */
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

        val tokenKey = "${trimmed.lowercase()}_${region.countryCode}"

        val jobs = buildList {
            if (platformFilter == null || platformFilter == Platform.YOUTUBE) {
                add(async {
                    if (page == 0) {
                        val p1 = withTimeoutOrNull(8_500L) {
                            youtubeSource.searchSpanishVideosPaged("$trimmed español", region, Platform.YOUTUBE, maxItems = 30)
                        }
                        p1?.continuationToken?.let { ytSearchContinuations[tokenKey] = it }
                        val p2 = withTimeoutOrNull(8_500L) {
                            youtubeSource.searchSpanishVideos("$trimmed viral humor shorts español", region, Platform.YOUTUBE, maxItems = 20)
                        }.orEmpty()
                        ((p1?.videos.orEmpty()) + p2).distinctBy { it.id }
                    } else {
                        val savedToken = ytSearchContinuations[tokenKey]
                        if (savedToken != null) {
                            val next = withTimeoutOrNull(8_500L) {
                                youtubeSource.continueSpanishSearch(savedToken, region, Platform.YOUTUBE, maxItems = 30)
                            }
                            if (next?.continuationToken != null) {
                                ytSearchContinuations[tokenKey] = next.continuationToken
                            } else {
                                ytSearchContinuations.remove(tokenKey)
                            }
                            next?.videos.orEmpty()
                        } else {
                            val extraTag = when (page % 5) {
                                1 -> "gracioso humor español"
                                2 -> "mejores momentos viral"
                                3 -> "shorts reels español"
                                4 -> "latino comedia tendencia"
                                else -> "nuevo viral 2026 español"
                            }
                            withTimeoutOrNull(8_500L) {
                                youtubeSource.searchSpanishVideos("$trimmed $extraTag", region, Platform.YOUTUBE, maxItems = 28)
                            }.orEmpty()
                        }
                    }
                })
            }
            if (platformFilter == null || platformFilter == Platform.TIKTOK) {
                add(async {
                    val searchHits = if (page == 0) {
                        withTimeoutOrNull(6_500L) { tikTokSource.search(trimmed, region, count = 20) }.orEmpty()
                    } else emptyList()
                    val regionalMore = withTimeoutOrNull(8_000L) {
                        tikTokSource.fetchTrending(region, pageOffset = page + 1, count = 24)
                    }.orEmpty()
                    (searchHits + regionalMore).distinctBy { it.id }
                })
            }
            if (platformFilter == null || platformFilter == Platform.INSTAGRAM) {
                add(async {
                    if (page == 0) {
                        withTimeoutOrNull(8_000L) { instagramSource.searchLiveReels(trimmed, region, maxTotal = 16) }.orEmpty()
                    } else {
                        withTimeoutOrNull(8_000L) { instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 14) }.orEmpty()
                    }
                })
            }
            if (platformFilter == null || platformFilter == Platform.FACEBOOK) {
                add(async {
                    if (page == 0) {
                        withTimeoutOrNull(8_500L) { facebookSource.searchLiveVideos(trimmed, maxTotal = 36) }.orEmpty()
                    } else {
                        withTimeoutOrNull(8_500L) { facebookSource.fetchLiveVideos(region, pageOffset = page, maxTotal = 28) }.orEmpty()
                    }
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
