package com.zumbido.app

import com.zumbido.app.data.SearchEngine
import com.zumbido.app.data.network.CuratedHispanicSeed
import com.zumbido.app.model.Platform
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.util.ContentFilter
import com.zumbido.app.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun contentFilter_blocksMusicAndSports_allowsHumorAndTrends() {
        assertTrue(ContentFilter.isBlockedMusicOrSports("SHAKIRA || BZRP Music Sessions #53"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("Los mejores goles de Messi en Champions League"))
        assertTrue(ContentFilter.isBlockedMusicOrSports("Bad Bunny - Video Oficial Reggaeton"))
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
}
