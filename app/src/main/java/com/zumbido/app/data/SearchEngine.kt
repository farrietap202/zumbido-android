package com.zumbido.app.data

import com.zumbido.app.model.DurationFilter
import com.zumbido.app.model.HashtagTrend
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SearchMode
import com.zumbido.app.model.SearchSuggestion
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.ContentFilter
import com.zumbido.app.util.Formatters
import com.zumbido.app.util.PublishedTime
import kotlin.math.abs

/**
 * High-precision Spanish-first search & cross-platform #hashtag engine:
 * - Supports 3 search modes: Todo (ALL), # Hashtags (HASHTAG), and Creadores (CREATOR)
 * - Accent, punctuation, '#' & '@' normalization ("#humor" == "Humor")
 * - Spanish singular/plural stemming ("memes" == "meme", "bromas" == "broma")
 * - Humor/Comedy/Trends synonym expansion (zero legacy music/sports terms)
 * - Levenshtein typo tolerance for tokens >= 4 chars
 * - Live trending #hashtag cloud & zero-latency autocomplete extracted from real catalog
 */
object SearchEngine {

    private val synonyms: Map<String, List<String>> = mapOf(
        "risa" to listOf("humor", "comedia", "chiste", "meme", "gracioso", "broma", "jaja", "funny"),
        "chiste" to listOf("humor", "comedia", "risa", "meme", "gracioso", "standup", "sketch"),
        "humor" to listOf("comedia", "meme", "risa", "broma", "gracioso", "sketch", "funny", "chiste"),
        "comedia" to listOf("humor", "sketch", "standup", "parodia", "chiste", "risa", "meme"),
        "meme" to listOf("humor", "risa", "comedia", "gracioso", "jaja", "viral"),
        "broma" to listOf("prank", "fail", "caida", "susto", "gracioso", "blooper", "humor"),
        "fail" to listOf("caida", "broma", "blooper", "gracioso", "prank", "risa"),
        "trend" to listOf("viral", "reto", "challenge", "tendencia", "pov"),
        "reto" to listOf("challenge", "trend", "viral", "tendencia", "broma"),
        "curiosidad" to listOf("datos", "sabias", "misterio", "ciencia", "historia", "experimento"),
        "animal" to listOf("gato", "perro", "mascota", "kitten", "cat", "dog", "tierno"),
        "gato" to listOf("cat", "kitten", "michi", "animal", "mascota", "cute"),
        "perro" to listOf("dog", "lomito", "perrito", "animal", "mascota"),
        "storytime" to listOf("chisme", "anecdota", "historia", "reaccion", "podcast", "entrevista"),
        "chisme" to listOf("storytime", "reaccion", "entrevista", "podcast", "critica"),
        "comida" to listOf("receta", "cocina", "taco", "postre", "chef", "restaurante", "pizza"),
        "receta" to listOf("cocina", "comida", "chef", "postre", "facil", "taco"),
        "juego" to listOf("gaming", "minecraft", "fortnite", "gta", "stream", "gameplay", "roblox"),
        "celular" to listOf("tecnologia", "iphone", "android", "truco", "hack", "app", "ia"),
        "truco" to listOf("hack", "tip", "secreto", "celular", "whatsapp", "tecnologia"),
        "corto" to listOf("short", "reel", "tiktok"),
        "entrevista" to listOf("podcast", "reaccion", "charla", "storytime"),
        "podcast" to listOf("entrevista", "charla", "reaccion", "comedia", "cotorrisa"),
        "parodia" to listOf("sketch", "imitacion", "comedia", "humor")
    )

    val trendingSuggestions: List<String> = listOf(
        "Humor latino",
        "Comedia sketches",
        "Memes virales",
        "Fails graciosos",
        "Bromas pesadas",
        "Stand up comedy",
        "La Cotorrisa",
        "enchufetv",
        "Storytime",
        "Curiosidades",
        "Recetas rápidas",
        "Trucos celular"
    )

    val fallbackTrendingHashtags: List<String> = listOf(
        "humor", "comedia", "memes", "fails", "bromas", "trend",
        "chistes", "storytime", "curiosidades", "risa", "sketches", "recetas"
    )

    /**
     * Infers effective search mode if user explicitly prefixes query with `#` or `@`
     * while staying in `SearchMode.ALL`.
     */
    fun resolveEffectiveMode(query: String, requestedMode: SearchMode): SearchMode {
        val trimmed = query.trim()
        return when {
            requestedMode != SearchMode.ALL -> requestedMode
            trimmed.startsWith("#") && trimmed.length >= 2 -> SearchMode.HASHTAG
            trimmed.startsWith("@") && trimmed.length >= 2 -> SearchMode.CREATOR
            else -> SearchMode.ALL
        }
    }

    fun filterAndRank(
        videos: List<ViralVideo>,
        query: String = "",
        searchMode: SearchMode = SearchMode.ALL,
        platform: Platform? = null,
        category: VideoCategory = VideoCategory.ALL,
        durationFilter: DurationFilter = DurationFilter.ANY,
        sortMode: SortMode = SortMode.MOST_VIRAL,
        shuffleSeed: Long = 0L,
        remoteMatchedIds: Set<String> = emptySet(),
        /** Only the first [shuffleCount] videos are shuffled; later ones were loaded afterwards and stay at the end. */
        shuffleCount: Int = Int.MAX_VALUE,
        hiddenHashtags: Set<String> = emptySet(),
        /** This country's videos go first, each group keeping the requested order. */
        preferredRegion: HispanicRegion = HispanicRegion.ALL_HISPANIC
    ): List<ViralVideo> {
        val source = if (sortMode == SortMode.RANDOM) stableShuffle(videos, shuffleSeed, shuffleCount) else videos
        val baseFiltered = source.asSequence()
            .filterNot { video -> ContentFilter.hasHiddenHashtag(video, hiddenHashtags) }
            .filter { video -> platform == null || video.platform == platform }
            .filter { video ->
                when (category) {
                    VideoCategory.ALL -> true
                    VideoCategory.SHORTS_REELS -> video.isVertical || video.durationSeconds in 1..65 || video.category == VideoCategory.SHORTS_REELS
                    else -> video.category == category
                }
            }
            .filter { video ->
                when (durationFilter) {
                    DurationFilter.ANY -> true
                    DurationFilter.SHORT -> video.durationSeconds in 1..65 || video.isVertical
                    DurationFilter.MEDIUM -> video.durationSeconds in 66..600
                    DurationFilter.LONG -> video.durationSeconds > 600
                }
            }
            .toList()

        val effectiveMode = resolveEffectiveMode(query, searchMode)
        val normalizedQuery = Formatters.normalizeForSearch(query)
        val matched = if (normalizedQuery.isBlank()) {
            baseFiltered
        } else {
            val tokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
            baseFiltered.mapNotNull { video ->
                val rawScore = when (effectiveMode) {
                    SearchMode.HASHTAG -> scoreHashtag(video, normalizedQuery, tokens)
                    SearchMode.CREATOR -> scoreCreator(video, normalizedQuery, tokens)
                    SearchMode.ALL -> scoreVideo(video, normalizedQuery, tokens)
                }
                // NEVER discard a video explicitly returned by live remote search for this query
                val finalScore = if (remoteMatchedIds.contains(video.id)) {
                    rawScore + if (effectiveMode == SearchMode.HASHTAG) 45 else 35
                } else {
                    rawScore
                }
                if (finalScore > 0) video to finalScore else null
            }.sortedByDescending { it.second }.map { it.first }
        }

        if (normalizedQuery.isNotBlank() && (sortMode == SortMode.RANDOM || sortMode == SortMode.MOST_VIRAL)) {
            return matched
        }

        val sorted = when (sortMode) {
            SortMode.RANDOM -> matched
            SortMode.MOST_VIRAL -> matched.sortedWith(
                compareByDescending<ViralVideo> { it.viralScore }.thenByDescending { it.views }
            )
            SortMode.MOST_LIKED -> matched.sortedByDescending { it.likes }
            SortMode.MOST_COMMENTED -> matched.sortedByDescending { it.comments }
            SortMode.RECENT -> {
                val now = System.currentTimeMillis()
                matched.map { it to PublishedTime.of(it, now) }.sortedByDescending { it.second }.map { it.first }
            }
        }
        return if (normalizedQuery.isBlank()) preferRegion(sorted, preferredRegion) else sorted
    }

    fun preferRegion(videos: List<ViralVideo>, region: HispanicRegion): List<ViralVideo> {
        if (region == HispanicRegion.ALL_HISPANIC) return videos
        val (own, others) = videos.partition { it.region == region }
        return own + others
    }

    /**
     * Shuffles the first [count] videos and leaves the rest untouched, so loading another page
     * appends to the list instead of reordering what the user is already looking at.
     */
    fun stableShuffle(videos: List<ViralVideo>, seed: Long, count: Int): List<ViralVideo> {
        val head = count.coerceIn(0, videos.size)
        return videos.subList(0, head).shuffled(java.util.Random(seed)) + videos.subList(head, videos.size)
    }

    private fun scoreHashtag(video: ViralVideo, fullQuery: String, tokens: List<String>): Int {
        val compactSlug = Formatters.normalizeTagSlug(fullQuery)
        val rawTitleDesc = "${video.title} ${video.description}"
        val extractedSlugs = (
            Formatters.extractHashtags(rawTitleDesc, maxCount = 16) +
                video.tags
            ).map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }.toSet()
        val extractedStemmed = extractedSlugs.map { Formatters.stemSpanishToken(it) }.toSet()
        val titleNorm = Formatters.normalizeForSearch(video.title)
        val titleWords = titleNorm.split(" ").filter { it.length >= 2 }
        val descNorm = Formatters.normalizeForSearch(video.description)
        val tagsNorm = Formatters.normalizeForSearch(video.tags.joinToString(" ") + " " + video.category.displayName)

        var score = 0
        if (compactSlug.isNotBlank()) {
            val compactStem = Formatters.stemSpanishToken(compactSlug)
            if (compactSlug in extractedSlugs) score += 200
            else if (compactStem in extractedStemmed) score += 165
            else if (extractedSlugs.any { it.contains(compactSlug) || (compactSlug.length >= 4 && compactSlug.contains(it) && it.length >= 4) }) {
                score += 120
            }
        }

        var matchedTokens = 0
        for (token in tokens) {
            val slug = Formatters.normalizeTagSlug(token)
            val stem = Formatters.stemSpanishToken(token)
            var tokScore = 0
            if (slug in extractedSlugs) tokScore += 140
            else if (stem in extractedStemmed) tokScore += 110
            else if (extractedSlugs.any { it.startsWith(slug) || (slug.length >= 4 && it.contains(slug)) }) {
                tokScore += 85
            }

            if (titleNorm.contains(token) || titleWords.any { Formatters.stemSpanishToken(it) == stem }) {
                tokScore += 55
            }
            if (tagsNorm.contains(token) || tagsNorm.contains(stem)) {
                tokScore += 40
            }
            if (descNorm.contains(token) || descNorm.contains(stem)) {
                tokScore += 20
            }

            if (tokScore == 0) {
                val expanded = synonyms[stem] ?: synonyms[token].orEmpty()
                if (expanded.any { it in extractedStemmed || it in extractedSlugs || titleNorm.contains(it) }) {
                    tokScore += 32
                }
            }

            if (tokScore == 0 && token.length >= 4) {
                val maxDist = if (token.length >= 7) 2 else 1
                val fuzzyTag = extractedSlugs.any { tag ->
                    abs(tag.length - slug.length) <= maxDist && Formatters.levenshteinDistance(tag, slug) <= maxDist
                }
                if (fuzzyTag) tokScore += 36
            }

            if (tokScore > 0) {
                matchedTokens++
                score += tokScore
            }
        }

        if (matchedTokens == tokens.size && tokens.isNotEmpty()) score += 55
        if (score > 0) score += (video.viralScore / 10)
        return score
    }

    private fun scoreCreator(video: ViralVideo, fullQuery: String, tokens: List<String>): Int {
        val creatorNorm = Formatters.normalizeForSearch("${video.creatorName} ${video.creatorHandle}")
        val creatorSlug = Formatters.normalizeTagSlug("${video.creatorName}${video.creatorHandle}")
        val querySlug = Formatters.normalizeTagSlug(fullQuery)
        var score = 0
        if (creatorNorm.contains(fullQuery) || (querySlug.isNotBlank() && creatorSlug.contains(querySlug))) {
            score += 180
        }
        for (token in tokens) {
            if (creatorNorm.contains(token)) score += 60
            else if (token.length >= 4 && creatorNorm.split(" ").any { w ->
                    abs(w.length - token.length) <= 1 && Formatters.levenshteinDistance(w, token) <= 1
                }
            ) {
                score += 28
            }
        }
        if (score > 0) score += (video.viralScore / 12)
        return score
    }

    private fun scoreVideo(video: ViralVideo, fullQuery: String, tokens: List<String>): Int {
        val titleNorm = Formatters.normalizeForSearch(video.title)
        val creatorNorm = Formatters.normalizeForSearch("${video.creatorName} ${video.creatorHandle}")
        val hashtagSlugs = (
            Formatters.extractHashtags("${video.title} ${video.description}", maxCount = 14) + video.tags
            ).map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }.toSet()
        val tagsNorm = Formatters.normalizeForSearch(
            video.tags.joinToString(" ") + " " + video.platform.displayName + " " + video.category.displayName + " " + video.region.displayName
        )
        val descNorm = Formatters.normalizeForSearch(video.description)

        var score = 0
        if (titleNorm.contains(fullQuery)) score += 120
        if (creatorNorm.contains(fullQuery)) score += 95
        val qSlug = Formatters.normalizeTagSlug(fullQuery)
        if (qSlug.length >= 2 && qSlug in hashtagSlugs) score += 90
        if (tagsNorm.contains(fullQuery)) score += 65

        val titleWords = titleNorm.split(" ").filter { it.length >= 2 }
        val titleStems = titleWords.map { Formatters.stemSpanishToken(it) }.toSet()
        val tagStems = hashtagSlugs.map { Formatters.stemSpanishToken(it) }.toSet()
        var matchedTokens = 0

        for (token in tokens) {
            val stem = Formatters.stemSpanishToken(token)
            var tokenScore = 0
            if (titleNorm.contains(token) || stem in titleStems) tokenScore += 45
            if (creatorNorm.contains(token)) tokenScore += 38
            if (token in hashtagSlugs || stem in tagStems) tokenScore += 38
            if (tagsNorm.contains(token) || tagsNorm.contains(stem)) tokenScore += 28
            if (descNorm.contains(token) || descNorm.contains(stem)) tokenScore += 14

            if (tokenScore == 0) {
                val expanded = synonyms[stem] ?: synonyms[token].orEmpty()
                if (expanded.any { titleNorm.contains(it) || tagsNorm.contains(it) || descNorm.contains(it) || it in tagStems }) {
                    tokenScore += 24
                }
            }

            if (tokenScore == 0 && token.length >= 4) {
                val maxDist = if (token.length >= 7) 2 else 1
                val fuzzyHit = titleWords.any { word ->
                    abs(word.length - token.length) <= maxDist &&
                        Formatters.levenshteinDistance(word, token) <= maxDist
                } || hashtagSlugs.any { tag ->
                    abs(tag.length - token.length) <= maxDist &&
                        Formatters.levenshteinDistance(tag, token) <= maxDist
                }
                if (fuzzyHit) tokenScore += 20
            }

            if (tokenScore > 0) {
                matchedTokens++
                score += tokenScore
            }
        }

        if (matchedTokens == tokens.size && tokens.isNotEmpty()) {
            score += 50
        } else if (tokens.size > 1 && matchedTokens == 0) {
            return 0
        }

        if (score > 0) {
            score += (video.viralScore / 10)
        }
        return score
    }

    /**
     * Extracts real trending #hashtags from the loaded multi-platform catalog,
     * ranking tags that span multiple networks higher so users see true cross-platform trends.
     */
    fun extractTrendingHashtags(
        videos: List<ViralVideo>,
        limit: Int = 24
    ): List<HashtagTrend> {
        data class Acc(var label: String, var count: Int, val platforms: MutableSet<Platform>)
        val stats = LinkedHashMap<String, Acc>()

        for (video in videos) {
            val creatorSlug = Formatters.normalizeTagSlug(video.creatorName)
            val perVideo = LinkedHashMap<String, String>()
            fun register(raw: String) {
                val clean = raw.trim().removePrefix("#").trim()
                if (clean.contains(" ") || Formatters.isNoiseTag(clean)) return
                val slug = Formatters.normalizeTagSlug(clean)
                if (slug.isBlank() || (creatorSlug.isNotBlank() && slug == creatorSlug)) return
                perVideo.putIfAbsent(slug, clean)
            }
            Formatters.extractHashtags("${video.title} ${video.description}", maxCount = 10).forEach(::register)
            video.tags.forEach(::register)

            for ((slug, label) in perVideo) {
                val entry = stats.getOrPut(slug) { Acc(label.lowercase(), 0, mutableSetOf()) }
                entry.count++
                entry.platforms.add(video.platform)
            }
        }

        val ranked = stats.values
            .sortedWith(
                compareByDescending<Acc> { it.platforms.size * 3 + it.count }
                    .thenByDescending { it.count }
            )
            .take(limit)
            .map { HashtagTrend(tag = it.label, count = it.count, platforms = it.platforms.toSet()) }

        return if (ranked.size >= 6) ranked else {
            val existingSlugs = ranked.map { Formatters.normalizeTagSlug(it.tag) }.toSet()
            ranked + fallbackTrendingHashtags
                .filterNot { Formatters.normalizeTagSlug(it) in existingSlugs }
                .map { HashtagTrend(tag = it, count = 0, platforms = Platform.entries.toSet()) }
                .take((limit - ranked.size).coerceAtLeast(0))
        }
    }

    /**
     * Zero-latency autocomplete suggestions combining real #hashtags and @creators
     * as the user types.
     */
    fun buildAutocompleteSuggestions(
        videos: List<ViralVideo>,
        rawQuery: String,
        mode: SearchMode,
        limit: Int = 8
    ): List<SearchSuggestion> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()
        val effectiveMode = resolveEffectiveMode(trimmed, mode)
        val normSlug = Formatters.normalizeTagSlug(trimmed)
        val normQuery = Formatters.normalizeForSearch(trimmed)
        if (normSlug.isEmpty() && normQuery.isEmpty()) return emptyList()

        val suggestions = ArrayList<SearchSuggestion>(limit)

        if (effectiveMode == SearchMode.ALL || effectiveMode == SearchMode.HASHTAG) {
            val tags = extractTrendingHashtags(videos, limit = 80)
            val matchedTags = tags
                .filter {
                    val s = Formatters.normalizeTagSlug(it.tag)
                    s.startsWith(normSlug) || (normSlug.length >= 2 && s.contains(normSlug))
                }
                .sortedWith(
                    compareByDescending<HashtagTrend> { Formatters.normalizeTagSlug(it.tag).startsWith(normSlug) }
                        .thenByDescending { it.platforms.size }
                        .thenByDescending { it.count }
                )
                .take(if (effectiveMode == SearchMode.HASHTAG) limit - 1 else 5)

            // Always offer searching the exact typed word as a cross-platform #hashtag first if not already listed
            if (normSlug.length >= 2 && matchedTags.none { Formatters.normalizeTagSlug(it.tag) == normSlug }) {
                suggestions.add(
                    SearchSuggestion(
                        text = "#$normSlug",
                        mode = SearchMode.HASHTAG,
                        subtitle = "Buscar en las 4 redes",
                        count = 0
                    )
                )
            }
            matchedTags.forEach { trend ->
                val netLabel = if (trend.platforms.size > 1) "${trend.platforms.size} redes" else trend.platforms.firstOrNull()?.shortName.orEmpty()
                suggestions.add(
                    SearchSuggestion(
                        text = "#${trend.tag}",
                        mode = SearchMode.HASHTAG,
                        subtitle = listOfNotNull(
                            if (trend.count > 0) "${trend.count} videos" else null,
                            netLabel.ifBlank { null }
                        ).joinToString(" · "),
                        count = trend.count
                    )
                )
            }
        }

        if ((effectiveMode == SearchMode.ALL || effectiveMode == SearchMode.CREATOR) && suggestions.size < limit) {
            val creators = LinkedHashMap<String, Pair<String, Int>>()
            for (v in videos) {
                val cNorm = Formatters.normalizeForSearch("${v.creatorName} ${v.creatorHandle}")
                if (cNorm.contains(normQuery)) {
                    val key = v.creatorHandle.ifBlank { v.creatorName }.lowercase()
                    val existing = creators[key]
                    creators[key] = (v.creatorName to ((existing?.second ?: 0) + 1))
                }
            }
            creators.entries
                .sortedByDescending { it.value.second }
                .take(limit - suggestions.size)
                .forEach { (_, pair) ->
                    suggestions.add(
                        SearchSuggestion(
                            text = pair.first,
                            mode = SearchMode.CREATOR,
                            subtitle = "Creador · ${pair.second} videos",
                            count = pair.second
                        )
                    )
                }
        }

        return suggestions.distinctBy { "${it.mode}_${it.text.lowercase()}" }.take(limit)
    }
}
