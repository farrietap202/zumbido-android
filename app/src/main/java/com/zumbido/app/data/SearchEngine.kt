package com.zumbido.app.data

import com.zumbido.app.model.DurationFilter
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters

/**
 * High-precision Spanish-first search engine with:
 * - Accent & punctuation normalization ("musica" == "Música", "futbol" == "Fútbol")
 * - Multi-token AND/OR weighted scoring (exact title > prefix > creator > tag > description)
 * - Synonym expansion for common Hispanic slang & topics
 * - Levenshtein typo tolerance for words >= 4 chars
 * - Platform, Category, Duration, and Sort filtering
 */
object SearchEngine {

    private val synonyms: Map<String, List<String>> = mapOf(
        "risa" to listOf("humor", "comedia", "chiste", "meme", "gracioso", "broma"),
        "chiste" to listOf("humor", "comedia", "risa", "meme", "gracioso"),
        "humor" to listOf("comedia", "meme", "memes", "risa", "broma", "gracioso", "sketch"),
        "meme" to listOf("memes", "humor", "risa", "comedia", "viral"),
        "musica" to listOf("cancion", "baile", "reggaeton", "bzrp", "bizarrap", "concierto", "ritmo"),
        "baile" to listOf("musica", "coreografia", "trend", "tiktok", "reto"),
        "futbol" to listOf("gol", "goles", "deporte", "deportes", "messi", "champions", "liga"),
        "deporte" to listOf("futbol", "gol", "boxeo", "velada", "nba", "f1", "deportes"),
        "comida" to listOf("receta", "cocina", "tacos", "postre", "chef", "viaje"),
        "receta" to listOf("cocina", "comida", "chef", "postre", "facil"),
        "juego" to listOf("gaming", "minecraft", "fortnite", "gta", "stream", "gameplay"),
        "celular" to listOf("tecnologia", "iphone", "android", "truco", "app", "ia"),
        "corto" to listOf("short", "shorts", "reel", "reels", "tiktok"),
        "entrevista" to listOf("podcast", "reaccion", "charla", "debate")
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
        "Luisito Comunica",
        "Curiosidades",
        "Recetas rápidas",
        "Trucos celular"
    )

    fun filterAndRank(
        videos: List<ViralVideo>,
        query: String = "",
        platform: Platform? = null,
        category: VideoCategory = VideoCategory.ALL,
        durationFilter: DurationFilter = DurationFilter.ANY,
        sortMode: SortMode = SortMode.MOST_VIRAL,
        shuffleSeed: Long = 0L,
        remoteMatchedIds: Set<String> = emptySet()
    ): List<ViralVideo> {
        val baseFiltered = videos.asSequence()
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

        val normalizedQuery = Formatters.normalizeForSearch(query)
        val matched = if (normalizedQuery.isBlank()) {
            baseFiltered
        } else {
            val tokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
            baseFiltered.mapNotNull { video ->
                val rawScore = scoreVideo(video, normalizedQuery, tokens)
                // NEVER discard a video explicitly returned by live remote search for this query!
                val finalScore = if (remoteMatchedIds.contains(video.id)) {
                    rawScore + 35
                } else {
                    rawScore
                }
                if (finalScore > 0) video to finalScore else null
            }.sortedByDescending { it.second }.map { it.first }
        }

        if (normalizedQuery.isNotBlank() && (sortMode == SortMode.RANDOM || sortMode == SortMode.MOST_VIRAL)) {
            return matched
        }

        return when (sortMode) {
            SortMode.RANDOM -> {
                if (shuffleSeed == 0L) matched.shuffled()
                else matched.shuffled(java.util.Random(shuffleSeed))
            }
            SortMode.MOST_VIRAL -> matched.sortedWith(
                compareByDescending<ViralVideo> { it.viralScore }.thenByDescending { it.views }
            )
            SortMode.MOST_LIKED -> matched.sortedByDescending { it.likes }
            SortMode.MOST_COMMENTED -> matched.sortedByDescending { it.comments }
            SortMode.RECENT -> matched // Preserves freshest live feed order
        }
    }

    private fun scoreVideo(video: ViralVideo, fullQuery: String, tokens: List<String>): Int {
        val titleNorm = Formatters.normalizeForSearch(video.title)
        val creatorNorm = Formatters.normalizeForSearch("${video.creatorName} ${video.creatorHandle}")
        val tagsNorm = Formatters.normalizeForSearch(
            video.tags.joinToString(" ") + " " + video.platform.displayName + " " + video.category.displayName + " " + video.region.displayName
        )
        val descNorm = Formatters.normalizeForSearch(video.description)

        var score = 0
        if (titleNorm.contains(fullQuery)) score += 120
        if (creatorNorm.contains(fullQuery)) score += 95
        if (tagsNorm.contains(fullQuery)) score += 65

        val titleWords = titleNorm.split(" ").filter { it.length >= 2 }
        var matchedTokens = 0

        for (token in tokens) {
            var tokenScore = 0
            if (titleNorm.contains(token)) tokenScore += 45
            if (creatorNorm.contains(token)) tokenScore += 38
            if (tagsNorm.contains(token)) tokenScore += 28
            if (descNorm.contains(token)) tokenScore += 14

            // Synonym expansion
            if (tokenScore == 0) {
                val expanded = synonyms[token].orEmpty()
                if (expanded.any { titleNorm.contains(it) || tagsNorm.contains(it) || descNorm.contains(it) }) {
                    tokenScore += 22
                }
            }

            // Fuzzy typo tolerance for tokens >= 4 chars
            if (tokenScore == 0 && token.length >= 4) {
                val maxDist = if (token.length >= 7) 2 else 1
                val fuzzyHit = titleWords.any { word ->
                    kotlin.math.abs(word.length - token.length) <= maxDist &&
                        Formatters.levenshteinDistance(word, token) <= maxDist
                }
                if (fuzzyHit) tokenScore += 18
            }

            if (tokenScore > 0) {
                matchedTokens++
                score += tokenScore
            }
        }

        // Boost when every query token matched
        if (matchedTokens == tokens.size && tokens.isNotEmpty()) {
            score += 50
        } else if (tokens.size > 1 && matchedTokens == 0) {
            return 0
        }

        // Small engagement tie-breaker
        if (score > 0) {
            score += (video.viralScore / 10)
        }
        return score
    }
}
