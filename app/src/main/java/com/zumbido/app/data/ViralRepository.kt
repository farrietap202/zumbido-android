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
import com.zumbido.app.model.SearchMode
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.ContentFilter
import com.zumbido.app.util.Formatters
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

/**
 * Trend, Humor, Comedia & Viral Entertainment Multi-Platform Repository:
 * - Strictly filters out Music Videos and Sports from Home & Zapping feeds
 * - Unlimited pagination across TikTok, Instagram, Facebook, and YouTube
 * - Real YouTube continuation-token search pagination
 * - Universal MP4 downloader & on-demand PlaybackResolver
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

    private val ytSearchContinuations = ConcurrentHashMap<String, String>()

    // 100% focused on Trends, Humor, Comedia, Memes, Fails, Bromas, Sketches & Curiosidades (ZERO music/sports!)
    private val ytEndlessTopics = listOf(
        "humor latino memes graciosos viral español",
        "comedia sketches chistes risa español",
        "videos graciosos caidas fails viral español",
        "stand up comedy comedia latina mejores chistes",
        "bromas pesadas pranks graciosos español",
        "trends virales retos graciosos español",
        "animales graciosos videos tiernos viral español",
        "curiosidades increibles datos ciencia misterio español",
        "storytime chisme anecdotas graciosas español",
        "reacciones graciosas virales stream español",
        "parodias imitaciones comedia español",
        "shorts virales comedia mexico españa argentina",
        "recetas faciles rapidas comida callejera viral",
        "gaming español momentos graciosos fails clips",
        "podcasts comedia entrevistas graciosas español",
        "trucos celular tecnologia hacks virales español",
        "cosas de papas mamas latinas humor comedia",
        "experimentos locos curiosidades virales español"
    )

    suspend fun loadInitialInstantFeed(): List<ViralVideo> {
        val bundled = remoteFeedSource.loadBundledFallbackFeed()
        val cached = settingsRepository.loadFeedCache()
            .filterNot { it.id.startsWith("tt_yt_") || it.id.startsWith("ig_yt_") || it.id.startsWith("fb_yt_") }
            .filterNot { it.embedUrl?.contains("/embed/v2/=es") == true }
            .map { remoteFeedSource.sanitizeVideo(it) }
            .filter { ContentFilter.isAllowedInMainFeed(it) }

        val mergedPool = (cached + bundled + CuratedHispanicSeed.initialCatalog)
            .filter { ContentFilter.isAllowedInMainFeed(it) }
            .distinctBy { it.id }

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
        val ytHumorDeferred = async {
            withTimeoutOrNull(10_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "humor latino comedia memes graciosos viral español",
                    region = region,
                    targetPlatform = Platform.YOUTUBE,
                    maxItems = 26
                )
            }.orEmpty().filter { ContentFilter.isAllowedInMainFeed(it) }
        }
        val ytComedyDeferred = async {
            withTimeoutOrNull(10_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "sketches comedia stand up fails bromas risa español",
                    region = region,
                    targetPlatform = Platform.YOUTUBE,
                    maxItems = 24
                )
            }.orEmpty().filter { ContentFilter.isAllowedInMainFeed(it) }
        }
        val ytTrendsDeferred = async {
            withTimeoutOrNull(10_000L) {
                youtubeSource.searchSpanishVideos(
                    query = "trends virales curiosidades retos shorts graciosos español",
                    region = region,
                    targetPlatform = Platform.YOUTUBE,
                    maxItems = 24
                )
            }.orEmpty().filter { ContentFilter.isAllowedInMainFeed(it) }
        }
        val tikTokLiveDeferred = async {
            withTimeoutOrNull(14_000L) {
                tikTokSource.fetchTrending(region, pageOffset = 0, count = 48)
            }.orEmpty().filter { ContentFilter.isAllowedInMainFeed(it) }
        }
        val instagramLiveDeferred = async {
            withTimeoutOrNull(12_000L) {
                instagramSource.fetchLiveReels(region, pageOffset = 0, maxTotal = 28)
            }.orEmpty().filter { ContentFilter.isAllowedInMainFeed(it) }
        }
        val facebookLiveDeferred = async {
            withTimeoutOrNull(13_000L) {
                facebookSource.fetchLiveVideos(region, pageOffset = 0, maxTotal = 56)
            }.orEmpty().filter { ContentFilter.isAllowedInMainFeed(it) }
        }

        val remoteCdn = remoteCdnDeferred.await()
        val bundled = bundledDeferred.await()
        val cdnPool = (remoteCdn + bundled)
            .filter { ContentFilter.isAllowedInMainFeed(it) }
            .distinctBy { it.id }

        val ytItems = (
            ytHumorDeferred.await() +
                ytComedyDeferred.await() +
                ytTrendsDeferred.await() +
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

    suspend fun loadMoreViralVideos(
        page: Int,
        region: HispanicRegion,
        selectedPlatform: Platform?,
        selectedCategory: VideoCategory = VideoCategory.ALL,
        existingIds: Set<String>
    ): List<ViralVideo> = coroutineScope {
        val categoryQuery = when (selectedCategory) {
            VideoCategory.ALL -> null
            VideoCategory.HUMOR -> "humor latino memes chistes risa español"
            VideoCategory.COMEDY -> "comedia sketches stand up parodias monologos español"
            VideoCategory.TRENDS -> "trends virales retos challenge tendencia español"
            VideoCategory.FAILS_PRANKS -> "fails caidas bromas pesadas pranks graciosos español"
            VideoCategory.CURIOSITIES -> "curiosidades datos increibles ciencia misterio español"
            VideoCategory.PODCAST_REACTIONS -> "podcasts comedia storytime chisme reacciones español"
            VideoCategory.FOOD_TRAVEL -> "recetas comida callejera retos cocina viral español"
            VideoCategory.GAMING -> "gaming español momentos graciosos fails clips stream"
            VideoCategory.TECH -> "tecnologia trucos celular hacks apps virales español"
            VideoCategory.SHORTS_REELS -> "shorts virales humor comedia graciosos español"
            else -> "humor comedia trends virales español"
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
                        else -> " recopilacion graciosos"
                    }
                    val forcedCat = selectedCategory.takeIf { it != VideoCategory.ALL && it.visibleInUi }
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
                    (a + b).filter { ContentFilter.isAllowedInMainFeed(it) }.distinctBy { it.id }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.TIKTOK) {
                add(async {
                    withTimeoutOrNull(13_000L) {
                        tikTokSource.fetchTrending(region, pageOffset = page, count = 36)
                    }.orEmpty().filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.INSTAGRAM) {
                add(async {
                    val list = if (categoryQuery != null) {
                        withTimeoutOrNull(11_000L) {
                            instagramSource.searchLiveReels(categoryQuery, region, maxTotal = 18)
                        }.orEmpty() + withTimeoutOrNull(10_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 18)
                        }.orEmpty()
                    } else {
                        withTimeoutOrNull(12_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 24)
                        }.orEmpty()
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.FACEBOOK) {
                add(async {
                    val list = if (categoryQuery != null) {
                        withTimeoutOrNull(12_000L) {
                            facebookSource.searchLiveVideos(categoryQuery, maxTotal = 42)
                        }.orEmpty()
                    } else {
                        withTimeoutOrNull(12_000L) {
                            facebookSource.fetchLiveVideos(region, pageOffset = page, maxTotal = 48)
                        }.orEmpty()
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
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
        searchMode: SearchMode = SearchMode.ALL,
        page: Int = 0
    ): List<ViralVideo> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@coroutineScope emptyList()

        if (urlParser.looksLikeVideoUrl(trimmed)) {
            val parsed = urlParser.parseUrlToVideo(trimmed)
            return@coroutineScope listOfNotNull(parsed)
        }

        val effectiveMode = SearchEngine.resolveEffectiveMode(trimmed, searchMode)
        val cleanTagSlug = Formatters.normalizeTagSlug(trimmed)
        val primaryKeyword = Formatters.normalizeForSearch(trimmed)
            .split(" ")
            .firstOrNull { it.length >= 3 }
            .orEmpty()
        val tokenKey = "${effectiveMode.name}_${trimmed.lowercase()}_${region.countryCode}"

        val jobs = buildList {
            if (platformFilter == null || platformFilter == Platform.YOUTUBE) {
                add(async {
                    val rawList = if (page == 0) {
                        val p1 = withTimeoutOrNull(8_500L) {
                            if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                                youtubeSource.searchByHashtagPaged(cleanTagSlug, region, maxItems = 30)
                            } else {
                                youtubeSource.searchSpanishVideosPaged("$trimmed español", region, Platform.YOUTUBE, maxItems = 30)
                            }
                        }
                        p1?.continuationToken?.let { ytSearchContinuations[tokenKey] = it }
                        val extraQuery = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                            "#$cleanTagSlug #shorts humor viral"
                        } else {
                            "$trimmed humor viral shorts español"
                        }
                        val p2 = withTimeoutOrNull(8_500L) {
                            youtubeSource.searchSpanishVideos(extraQuery, region, Platform.YOUTUBE, maxItems = 22)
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
                                2 -> "comedia viral español"
                                3 -> "shorts reels español"
                                4 -> "latino tendencia"
                                else -> "nuevo viral 2026 español"
                            }
                            val q = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                                "#$cleanTagSlug $extraTag"
                            } else "$trimmed $extraTag"
                            withTimeoutOrNull(8_500L) {
                                youtubeSource.searchSpanishVideos(q, region, Platform.YOUTUBE, maxItems = 28)
                            }.orEmpty()
                        }
                    }
                    rawList.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (platformFilter == null || platformFilter == Platform.TIKTOK) {
                add(async {
                    val combined = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                        val byTag = withTimeoutOrNull(9_500L) {
                            tikTokSource.searchByHashtag(cleanTagSlug, region, page = page, count = 20)
                        }.orEmpty()
                        val byFallback = if (byTag.size < 4 && page == 0) {
                            withTimeoutOrNull(7_000L) { tikTokSource.fetchTrending(region, pageOffset = 1, count = 18) }
                                .orEmpty()
                                .filter { v ->
                                    val txt = Formatters.normalizeForSearch("${v.title} ${v.tags.joinToString(" ")}")
                                    txt.contains(cleanTagSlug)
                                }
                        } else emptyList()
                        byTag + byFallback
                    } else {
                        val searchHits = if (page == 0) {
                            withTimeoutOrNull(6_000L) { tikTokSource.search(trimmed, region, count = 18) }.orEmpty()
                        } else emptyList()
                        val challengeHits = if (searchHits.size < 5 && primaryKeyword.length >= 3) {
                            withTimeoutOrNull(8_500L) {
                                tikTokSource.searchByHashtag(primaryKeyword, region, page = page, count = 16)
                            }.orEmpty()
                        } else emptyList()
                        val regionalMore = if (searchHits.isEmpty() && challengeHits.isEmpty()) {
                            withTimeoutOrNull(8_000L) {
                                tikTokSource.fetchTrending(region, pageOffset = page + 1, count = 20)
                            }.orEmpty()
                        } else emptyList()
                        searchHits + challengeHits + regionalMore
                    }
                    combined.filter { ContentFilter.isAllowedInMainFeed(it) }.distinctBy { it.id }
                })
            }
            if (platformFilter == null || platformFilter == Platform.INSTAGRAM) {
                add(async {
                    val list = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                        withTimeoutOrNull(9_500L) {
                            instagramSource.searchByHashtag(cleanTagSlug, region, maxTotal = 18)
                        }.orEmpty()
                    } else if (page == 0) {
                        withTimeoutOrNull(8_500L) {
                            instagramSource.searchLiveReels(trimmed, region, maxTotal = 18)
                        }.orEmpty()
                    } else {
                        withTimeoutOrNull(8_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 14)
                        }.orEmpty()
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (platformFilter == null || platformFilter == Platform.FACEBOOK) {
                add(async {
                    val list = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                        withTimeoutOrNull(9_500L) {
                            facebookSource.searchByHashtag(cleanTagSlug, maxTotal = 36)
                        }.orEmpty()
                    } else if (page == 0) {
                        withTimeoutOrNull(8_500L) {
                            facebookSource.searchLiveVideos(trimmed, maxTotal = 36)
                        }.orEmpty()
                    } else {
                        withTimeoutOrNull(8_500L) {
                            facebookSource.fetchLiveVideos(region, pageOffset = page, maxTotal = 28)
                        }.orEmpty()
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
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
