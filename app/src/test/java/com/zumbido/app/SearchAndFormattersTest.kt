package com.zumbido.app

import com.zumbido.app.data.SearchEngine
import com.zumbido.app.data.network.CuratedHispanicSeed
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SearchMode
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.ContentFilter
import com.zumbido.app.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndFormattersTest {

    private fun sampleVideo(
        id: String,
        title: String,
        creator: String,
        handle: String,
        platform: Platform,
        tags: List<String>,
        viralScore: Int = 90
    ) = ViralVideo(
        id = id,
        title = title,
        description = "Descripción de prueba",
        creatorName = creator,
        creatorHandle = handle,
        platform = platform,
        category = VideoCategory.HUMOR,
        thumbnailUrl = "https://example.com/thumb.jpg",
        videoUrl = "https://example.com/$id",
        views = 100_000L,
        likes = 12_000L,
        comments = 800L,
        tags = tags,
        viralScore = viralScore
    )

    @Test
    fun formatCompactCount_formatsSpanishLargeNumbers() {
        assertEquals("950", Formatters.formatCompactCount(950))
        assertEquals("1.5K", Formatters.formatCompactCount(1_500))
        assertEquals("42K", Formatters.formatCompactCount(42_300))
        assertEquals("3.4M", Formatters.formatCompactCount(3_400_000))
        assertEquals("8.5B", Formatters.formatCompactCount(8_500_000_000))
    }

    @Test
    fun parseSpanishViewCount_handlesCommonYouTubeFormats() {
        assertEquals(1_400_000L, Formatters.parseSpanishViewCount("1,4 M de visualizaciones"))
        assertEquals(250_000L, Formatters.parseSpanishViewCount("250 K vistas"))
        assertEquals(12_345L, Formatters.parseSpanishViewCount("12.345 visualizaciones"))
        assertEquals(12_000L, Formatters.parseSpanishViewCount("12 mil vistas"))
        assertEquals(3_000_000L, Formatters.parseSpanishViewCount("3 millones de vistas"))
        assertEquals(1_234_567L, Formatters.parseSpanishViewCount("1.234.567 visualizaciones"))
        assertEquals(1_424L, Formatters.parseSpanishViewCount("1,424"))
    }

    @Test
    fun contentFilter_blocksMusicSportsAndAds_allowsHumorAndTrends() {
        assertTrue(ContentFilter.isBlockedMusicOrSports("SHAKIRA || BZRP Music Sessions #53"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("Los mejores goles de Messi en Champions League"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("Bad Bunny - Video Oficial Reggaeton"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("#Ad New office tool with QuickBooks"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("Recházame #fullsong #lovesong"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("Nadie habla del partido #ligamx #chivas"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("Amo esta canción viral"))
        assertFalse(ContentFilter.isBlockedMusicOrSports("Sketches graciosos de humor latino y comedia"))
        assertFalse(ContentFilter.isBlockedMusicOrSports("Fails y bromas pesadas virales en español"))
        assertFalse(ContentFilter.isBlockedMusicOrSports("Datos curiosos que no sabías de la historia"))
    }

    @Test
    fun remoteMatchedIds_areNeverDiscardedInSearch() {
        val seed = CuratedHispanicSeed.initialCatalog
        val remoteIds = seed.map { it.id }.toSet()
        val results = SearchEngine.filterAndRank(
            videos = seed,
            query = "comedia viral",
            remoteMatchedIds = remoteIds
        )
        assertEquals(seed.size, results.size)
        assertTrue(results.all { it.platform == Platform.YOUTUBE })
    }

    @Test
    fun hashtagSearch_matchesAcrossAllFourPlatformsIgnoringHashAndPlurals() {
        val pool = listOf(
            sampleVideo("tt_1", "Broma épica en la calle #bromas #risa", "Juan", "@juan", Platform.TIKTOK, listOf("bromas", "TikTok")),
            sampleVideo("ig_1", "Reacción de mi gato #gatos", "Ana", "@ana", Platform.INSTAGRAM, listOf("gatos", "Instagram")),
            sampleVideo("fb_1", "Sketch de broma de oficina", "Backdoor", "@backdoor", Platform.FACEBOOK, listOf("Broma", "Facebook")),
            sampleVideo("yt_1", "Compilación de bromas latinas #Broma", "ComediaTV", "@comediatv", Platform.YOUTUBE, listOf("Humor", "YouTube"))
        )

        val byHash = SearchEngine.filterAndRank(
            videos = pool,
            query = "#broma",
            searchMode = SearchMode.HASHTAG
        )
        val matchedPlatforms = byHash.map { it.platform }.toSet()
        assertTrue(matchedPlatforms.contains(Platform.TIKTOK))
        assertTrue(matchedPlatforms.contains(Platform.FACEBOOK))
        assertTrue(matchedPlatforms.contains(Platform.YOUTUBE))
        assertFalse(matchedPlatforms.contains(Platform.INSTAGRAM))
    }

    @Test
    fun hashtagMode_isAutoInferredFromLeadingHash() {
        assertEquals(SearchMode.HASHTAG, SearchEngine.resolveEffectiveMode("#humor", SearchMode.ALL))
        assertEquals(SearchMode.CREATOR, SearchEngine.resolveEffectiveMode("@enchufetv", SearchMode.ALL))
        assertEquals(SearchMode.ALL, SearchEngine.resolveEffectiveMode("sketches", SearchMode.ALL))
    }

    @Test
    fun trendingHashtags_excludesPlatformAndNoiseLabels() {
        val pool = listOf(
            sampleVideo("tt_1", "Risas #comedia #memes", "Creador1", "@c1", Platform.TIKTOK, listOf("TikTok", "MX", "Viral", "comedia")),
            sampleVideo("ig_1", "Sketch #comedia", "Creador2", "@c2", Platform.INSTAGRAM, listOf("Instagram", "Reels", "comedia")),
            sampleVideo("fb_1", "Chistes #comedia #chistes", "Creador3", "@c3", Platform.FACEBOOK, listOf("Facebook", "FAILS_PRANKS", "chistes"))
        )
        val trends = SearchEngine.extractTrendingHashtags(pool, limit = 10)
        assertTrue(trends.isNotEmpty())
        assertEquals("comedia", trends.first().tag)
        assertEquals(3, trends.first().platforms.size)
        val slugs = trends.map { Formatters.normalizeTagSlug(it.tag) }
        assertFalse(slugs.contains("tiktok"))
        assertFalse(slugs.contains("instagram"))
        assertFalse(slugs.contains("viral"))
        assertFalse(slugs.contains("mx"))
        assertFalse(slugs.contains("fails_pranks"))
    }

    @Test
    fun autocomplete_returnsMatchingHashtagsAndCreators() {
        val pool = listOf(
            sampleVideo("tt_1", "Momentos #humordepareja #humor", "HumorLatino", "@humorlatino", Platform.TIKTOK, listOf("humor", "humordepareja"))
        )
        val suggestions = SearchEngine.buildAutocompleteSuggestions(pool, "hum", SearchMode.ALL, limit = 8)
        assertTrue(suggestions.any { it.mode == SearchMode.HASHTAG && it.text.contains("humor") })
        assertTrue(suggestions.any { it.mode == SearchMode.CREATOR && it.text == "HumorLatino" })
    }

    @Test
    fun classifyCategory_detectsHumorComedyFailsAndFood() {
        assertEquals(
            VideoCategory.FAILS_PRANKS,
            Formatters.classifyCategory("Las mejores caídas y bromas pesadas del año")
        )
        assertEquals(
            VideoCategory.COMEDY,
            Formatters.classifyCategory("Nuevo sketch de comedia stand up de enchufetv")
        )
        assertEquals(
            VideoCategory.FOOD_TRAVEL,
            Formatters.classifyCategory("Receta de tacos al pastor fácil y rápida")
        )
        assertEquals(
            VideoCategory.HUMOR,
            Formatters.classifyCategory("Memes y chistes graciosos de humor latino")
        )
    }

    @Test
    fun stemSpanishToken_normalizesCommonPlurals() {
        assertEquals("meme", Formatters.stemSpanishToken("memes"))
        assertEquals("broma", Formatters.stemSpanishToken("bromas"))
        assertEquals("reaccion", Formatters.stemSpanishToken("reacciones"))
        assertEquals("gato", Formatters.stemSpanishToken("gatos"))
    }

    @Test
    fun contentFilter_hidesUserBlockedHashtags() {
        val v1 = sampleVideo("tt_1", "Mira este video #chisme #viral", "Ana", "@ana", Platform.TIKTOK, listOf("chisme"))
        val v2 = sampleVideo("tt_2", "Pura comedia latina #humor", "Luis", "@luis", Platform.TIKTOK, listOf("humor"))
        val hidden = setOf("chisme", "spoilers")
        assertTrue(ContentFilter.hasHiddenHashtag(v1, hidden))
        assertFalse(ContentFilter.hasHiddenHashtag(v2, hidden))
        assertFalse(ContentFilter.hasHiddenHashtag(v1, emptySet()))
    }
}
