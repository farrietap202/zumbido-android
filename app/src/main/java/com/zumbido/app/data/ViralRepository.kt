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
import com.zumbido.app.data.network.roundRobin
import com.zumbido.app.data.network.runCatchingCancellable
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SearchMode
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.ContentFilter
import com.zumbido.app.util.Formatters
import com.zumbido.app.util.MediaExpiry
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient

/**
 * Humor, comedy & trends repository across TikTok, Instagram, Facebook and YouTube.
 * All ranking, filtering and parsing happens off the main thread.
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
        "shorts virales comedia español",
        "recetas faciles rapidas comida callejera viral",
        "gaming español momentos graciosos fails clips",
        "podcasts comedia entrevistas graciosas español",
        "trucos celular tecnologia hacks virales español",
        "cosas de papas mamas latinas humor español",
        "experimentos locos curiosidades virales español"
    )

    suspend fun loadInitialInstantFeed(): List<ViralVideo> = withContext(Dispatchers.Default) {
        val bundled = remoteFeedSource.loadBundledFallbackFeed()
        val cached = settingsRepository.loadFeedCache()
            .filterNot { MediaExpiry.isExpired(it.thumbnailUrl) }
            .map { remoteFeedSource.sanitizeVideo(it) }
            .filter { ContentFilter.isAllowedInMainFeed(it) }

        val pool = (cached + bundled).distinctBy { it.id }
        Platform.entries.map { p -> pool.filter { it.platform == p } }
            .roundRobin()
            .ifEmpty { CuratedHispanicSeed.initialCatalog }
    }

    /**
     * First load: the shared feed plus each network queried live. Returns only what was actually
     * fetched now; empty means that nothing could be reached.
     */
    suspend fun fetchLiveViralFeed(region: HispanicRegion): List<ViralVideo> = withContext(Dispatchers.Default) {
        coroutineScope {
            val cdn = async { orEmptyAfter(9_000L) { remoteFeedSource.fetchRemoteGitHubFeed() } }
            val youtube = listOf(
                "humor comedia memes graciosos viral español",
                "sketches comedia stand up fails bromas risa español",
                "trends virales curiosidades retos shorts graciosos español"
            ).map { query -> async { searchYouTubeFor(query, region, maxItems = 26) } }
            val tikTok = async { orEmptyAfter(15_000L) { tikTokSource.fetchTrending(region, pageOffset = 0, count = 48) } }
            val instagram = async { orEmptyAfter(12_000L) { instagramSource.fetchLiveReels(region, pageOffset = 0, maxTotal = 28) } }
            val facebook = async { orEmptyAfter(13_000L) { facebookSource.fetchLiveVideos(region, pageOffset = 0, maxTotal = 56) } }

            val pool = (tikTok.await() + instagram.await() + facebook.await() + youtube.awaitAll().flatten() + cdn.await())
                .filter { ContentFilter.isAllowedInMainFeed(it) }
                .distinctBy { it.id }
            val feed = Platform.entries.map { p -> pool.filter { it.platform == p } }.roundRobin()
            settingsRepository.saveFeedCache(feed)
            feed
        }
    }

    /** YouTube has no regional trending feed, so the country goes in the query itself. */
    private suspend fun searchYouTubeFor(
        query: String,
        region: HispanicRegion,
        maxItems: Int,
        forcedCategory: VideoCategory? = null
    ): List<ViralVideo> = orEmptyAfter(10_000L) {
        youtubeSource.searchSpanishVideos(
            query = query.replace("español", region.searchHint),
            region = region,
            forcedCategory = forcedCategory,
            maxItems = maxItems,
            contentRegion = region
        )
    }

    /** One slow or broken network must never take the other three down. */
    private suspend fun orEmptyAfter(timeoutMs: Long, load: suspend () -> List<ViralVideo>): List<ViralVideo> =
        withTimeoutOrNull(timeoutMs) { runCatchingCancellable { load() }.getOrDefault(emptyList()) }.orEmpty()

    suspend fun loadMoreViralVideos(
        page: Int,
        region: HispanicRegion,
        selectedPlatform: Platform?,
        selectedCategory: VideoCategory = VideoCategory.ALL,
        existingIds: Set<String>
    ): List<ViralVideo> = withContext(Dispatchers.Default) { coroutineScope {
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
                        3 -> " tendencia ${currentYear()}"
                        else -> " recopilacion graciosos"
                    }
                    val forcedCat = selectedCategory.takeIf { it != VideoCategory.ALL && it.visibleInUi }
                    // First query about the user's country, second one generic for variety
                    val local = async { searchYouTubeFor("$t1$variation", region, maxItems = 28, forcedCategory = forcedCat) }
                    val generic = async {
                        searchYouTubeFor(
                            if (categoryQuery != null) "$categoryQuery shorts$variation" else "$t2$variation",
                            HispanicRegion.ALL_HISPANIC,
                            maxItems = 26,
                            forcedCategory = forcedCat
                        )
                    }
                    val a = local.await()
                    val b = generic.await()
                    (a + b).filter { ContentFilter.isAllowedInMainFeed(it) }.distinctBy { it.id }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.TIKTOK) {
                add(async {
                    orEmptyAfter(15_000L) {
                        tikTokSource.fetchTrending(region, pageOffset = page, count = 36)
                    }.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.INSTAGRAM) {
                add(async {
                    val list = if (categoryQuery != null) {
                        orEmptyAfter(11_000L) {
                            instagramSource.searchLiveReels(categoryQuery, maxTotal = 18)
                        } + orEmptyAfter(10_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 18)
                        }
                    } else {
                        orEmptyAfter(12_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 24)
                        }
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (selectedPlatform == null || selectedPlatform == Platform.FACEBOOK) {
                add(async {
                    val list = if (categoryQuery != null) {
                        orEmptyAfter(12_000L) {
                            facebookSource.searchLiveVideos(categoryQuery, region, maxTotal = 42)
                        }
                    } else {
                        orEmptyAfter(12_000L) {
                            facebookSource.fetchLiveVideos(region, pageOffset = page, maxTotal = 48)
                        }
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
        }

        jobs.awaitAll().roundRobin()
            .filterNot { existingIds.contains(it.id) }
            .distinctBy { it.id }
    } }

    suspend fun searchLiveAcrossPlatforms(
        query: String,
        region: HispanicRegion,
        platformFilter: Platform?,
        searchMode: SearchMode = SearchMode.ALL,
        page: Int = 0
    ): List<ViralVideo> = withContext(Dispatchers.Default) { coroutineScope {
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
                                youtubeSource.searchSpanishVideosPaged("$trimmed español", region, maxItems = 30)
                            }
                        }
                        p1?.continuationToken?.let { ytSearchContinuations[tokenKey] = it }
                        val extraQuery = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                            "#$cleanTagSlug #shorts humor viral"
                        } else {
                            "$trimmed humor viral shorts español"
                        }
                        val p2 = orEmptyAfter(8_500L) {
                            youtubeSource.searchSpanishVideos(extraQuery, region, maxItems = 22)
                        }
                        ((p1?.videos.orEmpty()) + p2).distinctBy { it.id }
                    } else {
                        val savedToken = ytSearchContinuations[tokenKey]
                        if (savedToken != null) {
                            val next = withTimeoutOrNull(8_500L) {
                                youtubeSource.continueSpanishSearch(savedToken, region, maxItems = 30)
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
                                else -> "nuevo viral ${currentYear()} español"
                            }
                            val q = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                                "#$cleanTagSlug $extraTag"
                            } else "$trimmed $extraTag"
                            orEmptyAfter(8_500L) {
                                youtubeSource.searchSpanishVideos(q, region, maxItems = 28)
                            }
                        }
                    }
                    rawList.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (platformFilter == null || platformFilter == Platform.TIKTOK) {
                add(async {
                    val combined = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                        val byTag = orEmptyAfter(9_500L) {
                            tikTokSource.searchByHashtag(cleanTagSlug, region, page = page, count = 20)
                        }
                        val byFallback = if (byTag.size < 4 && page == 0) {
                            orEmptyAfter(7_000L) { tikTokSource.fetchTrending(region, pageOffset = 1, count = 18) }
                                .filter { v ->
                                    val txt = Formatters.normalizeForSearch("${v.title} ${v.tags.joinToString(" ")}")
                                    txt.contains(cleanTagSlug)
                                }
                        } else emptyList()
                        byTag + byFallback
                    } else {
                        val searchHits = if (page == 0) {
                            orEmptyAfter(6_000L) { tikTokSource.search(trimmed, region, count = 18) }
                        } else emptyList()
                        val challengeHits = if (searchHits.size < 5 && primaryKeyword.length >= 3) {
                            orEmptyAfter(8_500L) {
                                tikTokSource.searchByHashtag(primaryKeyword, region, page = page, count = 16)
                            }
                        } else emptyList()
                        val regionalMore = if (searchHits.isEmpty() && challengeHits.isEmpty()) {
                            orEmptyAfter(8_000L) {
                                tikTokSource.fetchTrending(region, pageOffset = page + 1, count = 20)
                            }
                        } else emptyList()
                        searchHits + challengeHits + regionalMore
                    }
                    combined.filter { ContentFilter.isAllowedInMainFeed(it) }.distinctBy { it.id }
                })
            }
            if (platformFilter == null || platformFilter == Platform.INSTAGRAM) {
                add(async {
                    val list = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                        orEmptyAfter(9_500L) {
                            instagramSource.searchByHashtag(cleanTagSlug, region, maxTotal = 18)
                        }
                    } else if (page == 0) {
                        orEmptyAfter(8_500L) {
                            instagramSource.searchLiveReels(trimmed, maxTotal = 18)
                        }
                    } else {
                        orEmptyAfter(8_000L) {
                            instagramSource.fetchLiveReels(region, pageOffset = page, maxTotal = 14)
                        }
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
            if (platformFilter == null || platformFilter == Platform.FACEBOOK) {
                add(async {
                    val list = if (effectiveMode == SearchMode.HASHTAG && cleanTagSlug.length >= 2) {
                        orEmptyAfter(9_500L) {
                            facebookSource.searchByHashtag(cleanTagSlug, region, maxTotal = 36)
                        }
                    } else if (page == 0) {
                        orEmptyAfter(8_500L) {
                            facebookSource.searchLiveVideos(trimmed, region, maxTotal = 36)
                        }
                    } else {
                        orEmptyAfter(8_500L) {
                            facebookSource.fetchLiveVideos(region, pageOffset = page, maxTotal = 28)
                        }
                    }
                    list.filter { ContentFilter.isAllowedInMainFeed(it) }
                })
            }
        }

        jobs.awaitAll().roundRobin().distinctBy { it.id }
    } }

    private fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    suspend fun resolveForPlayback(video: ViralVideo): ViralVideo {
        return playbackResolver.resolveForPlayback(video)
    }
}
