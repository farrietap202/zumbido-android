package com.zumbido.app

import com.zumbido.app.data.SearchEngine
import com.zumbido.app.data.network.CuratedHispanicSeed
import com.zumbido.app.model.DurationFilter
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndFormattersTest {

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
    }

    @Test
    fun normalizeAndFuzzySearch_matchesAccentsAndTypos() {
        val seed = CuratedHispanicSeed.initialCatalog
        val byAccentless = SearchEngine.filterAndRank(seed, query = "musica bizarrap")
        assertTrue(byAccentless.isNotEmpty())
        assertTrue(byAccentless.first().creatorName.contains("Bizarrap", ignoreCase = true))

        val byTypo = SearchEngine.filterAndRank(seed, query = "Despasito")
        assertTrue(byTypo.any { it.title.contains("Despacito", ignoreCase = true) })
    }

    @Test
    fun platformAndSortFilters_workAccurately() {
        val seed = CuratedHispanicSeed.initialCatalog
        val onlyYt = SearchEngine.filterAndRank(seed, platform = Platform.YOUTUBE)
        assertEquals(seed.size, onlyYt.size)
        assertTrue(onlyYt.all { it.platform == Platform.YOUTUBE })

        // Ensure no YouTube video is disguised as TikTok, Instagram, or Facebook in the seed
        assertTrue(SearchEngine.filterAndRank(seed, platform = Platform.TIKTOK).isEmpty())
        assertTrue(SearchEngine.filterAndRank(seed, platform = Platform.INSTAGRAM).isEmpty())
        assertTrue(SearchEngine.filterAndRank(seed, platform = Platform.FACEBOOK).isEmpty())

        val sortedByLikes = SearchEngine.filterAndRank(seed, sortMode = SortMode.MOST_LIKED)
        assertTrue(sortedByLikes.first().likes >= sortedByLikes.last().likes)

        val mediumOnly = SearchEngine.filterAndRank(seed, durationFilter = DurationFilter.MEDIUM)
        assertTrue(mediumOnly.isNotEmpty())
    }

    @Test
    fun classifyCategory_detectsSpanishTopics() {
        assertEquals(
            VideoCategory.SPORTS,
            Formatters.classifyCategory("Los mejores goles de Messi en Champions")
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
}
