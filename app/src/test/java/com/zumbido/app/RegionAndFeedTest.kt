package com.zumbido.app

import com.zumbido.app.data.AppUpdater
import com.zumbido.app.data.SearchEngine
import com.zumbido.app.data.network.InstagramCaption
import com.zumbido.app.data.network.executeCancellable
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.SortMode
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
import com.zumbido.app.util.MediaExpiry
import com.zumbido.app.util.PublishedTime
import com.zumbido.app.util.SpanishContent
import java.net.InetAddress
import java.net.ServerSocket
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionAndFeedTest {

    private fun video(
        id: String,
        region: HispanicRegion = HispanicRegion.ALL_HISPANIC,
        platform: Platform = Platform.TIKTOK,
        score: Int = 80,
        publishedAtMs: Long = 0L
    ) = ViralVideo(
        id = id,
        title = "Video $id",
        creatorName = "Creador",
        platform = platform,
        category = VideoCategory.HUMOR,
        region = region,
        thumbnailUrl = "https://example.com/$id.jpg",
        videoUrl = "https://example.com/$id",
        viralScore = score,
        publishedAtMs = publishedAtMs
    )

    @Test
    fun costaRica_isAvailableAndResolvedFromTheDeviceCountry() {
        assertTrue(HispanicRegion.CR in HispanicRegion.countries)
        assertEquals("Costa Rica", HispanicRegion.CR.displayName)
        assertEquals(HispanicRegion.CR, HispanicRegion.fromCountryCode("cr"))
        // ALL_HISPANIC also uses "MX" towards YouTube; Mexican videos must still be tagged as Mexican
        assertEquals(HispanicRegion.MX, HispanicRegion.fromCountryCode("MX"))
        assertNull(HispanicRegion.fromCountryCode("JP"))
        assertNull(HispanicRegion.fromCountryCode(null))
        assertEquals("memes costa rica viral", HispanicRegion.CR.localize("memes español viral"))
        assertEquals("recetas costa rica", HispanicRegion.CR.localize("recetas"))
        assertEquals("recetas", HispanicRegion.ALL_HISPANIC.localize("recetas"))
    }

    @Test
    fun selectedCountry_goesFirstWithoutHidingTheRest() {
        val pool = listOf(
            video("mx", HispanicRegion.MX, score = 99),
            video("cr1", HispanicRegion.CR, score = 70),
            video("es", HispanicRegion.ES, score = 95),
            video("cr2", HispanicRegion.CR, score = 90)
        )
        val ranked = SearchEngine.filterAndRank(pool, sortMode = SortMode.MOST_VIRAL, preferredRegion = HispanicRegion.CR)
        assertEquals(listOf("cr2", "cr1", "mx", "es"), ranked.map { it.id })
        val all = SearchEngine.filterAndRank(pool, sortMode = SortMode.MOST_VIRAL)
        assertEquals(listOf("mx", "es", "cr2", "cr1"), all.map { it.id })
    }

    @Test
    fun loadingMore_neverReordersWhatIsAlreadyOnScreen() {
        val first = (1..40).map { video("a$it") }
        val more = (1..20).map { video("b$it") }
        fun order(videos: List<ViralVideo>) = SearchEngine.filterAndRank(
            videos, sortMode = SortMode.RANDOM, shuffleSeed = 7L, shuffleCount = first.size
        ).map { it.id }

        val before = order(first)
        val after = order(first + more)
        assertEquals(before, after.take(first.size))
        assertEquals(more.map { it.id }, after.drop(first.size))
        assertFalse("must actually shuffle", before == first.map { it.id })
    }

    @Test
    fun recent_sortsByRealPublicationDate() {
        val now = System.currentTimeMillis()
        val pool = listOf(
            video("old", publishedAtMs = now - 90_000_000L),
            video("unknown", platform = Platform.FACEBOOK),
            video("new", publishedAtMs = now - 1_000L)
        )
        assertEquals(
            listOf("new", "old", "unknown"),
            SearchEngine.filterAndRank(pool, sortMode = SortMode.RECENT).map { it.id }
        )
    }

    @Test
    fun publishedTime_isReadFromIdsAndLabels() {
        val now = 1_798_675_200_000L // 2026-12-31
        val day = 86_400_000L
        // Reel dated December 28, 2026 by Instagram itself
        val reel = PublishedTime.fromInstagramShortcode("DhfyWxfxCx6", now)
        assertTrue(now - reel in 0..4 * day)
        assertEquals(1_700_000_000_000L, PublishedTime.fromTikTokId((1_700_000_000L shl 32).toString(), now))
        assertEquals(now - 21 * day, PublishedTime.fromRelativeLabel("hace 3 semanas", now))
        assertEquals(now - 2 * day, PublishedTime.fromRelativeLabel("Transmitido hace 2 días", now))
        assertEquals(0L, PublishedTime.fromRelativeLabel("Tendencia", now))
        assertEquals(0L, PublishedTime.fromTikTokId("abc", now))
    }

    @Test
    fun expiredCdnLinks_areDetected() {
        val now = 1_798_675_200_000L
        assertTrue(MediaExpiry.isExpired("https://scontent.cdninstagram.com/a.jpg?oh=1&oe=60000000", now))
        assertFalse(MediaExpiry.isExpired("https://scontent.cdninstagram.com/a.jpg?oe=7FFFFFFF&x=1", now))
        assertTrue(MediaExpiry.isExpired("https://p16.tiktokcdn.com/a.jpg?x-expires=1700000000&x-signature=z", now))
        assertFalse(MediaExpiry.isExpired("https://i.ytimg.com/vi/abc/hqdefault.jpg", now))
    }

    @Test
    fun instagramCaption_readsHandleInSpanishAndEnglish() {
        val es = "1,424 likes, 10 comments - katherinne.gonzalezcr el December 28, 2026: \"Toros del 6\nPura vida\". "
        assertEquals("katherinne.gonzalezcr", InstagramCaption.handleOf(es))
        assertEquals("Toros del 6 Pura vida", InstagramCaption.captionOf(es))
        assertEquals("ana_cr", InstagramCaption.handleOf("3M likes, 2 comments - ana_cr on June 1, 2026: \"hi\"."))
        assertEquals("alexalvaradop", InstagramCaption.handleOf("alexalvaradop el December 29, 2026: \"hola\"."))
    }

    @Test
    fun regionalFeeds_keepSpanishAndDropTheRest() {
        assertTrue(SpanishContent.isRelevant("CR", ""))
        assertTrue(SpanishContent.isRelevant("US", "Cuando mi mamá llega y no lavé los platos"))
        assertFalse(SpanishContent.isRelevant("JP", "SUUMOで来場"))
        assertFalse(SpanishContent.isRelevant("US", "New office means growing the team"))
    }

    @Test
    fun metrics_neverPresentAnEstimateAsReal() {
        assertEquals("1.2M", Formatters.metricLabel(1_200_000, estimated = false))
        assertEquals("~48K", Formatters.metricLabel(48_000, estimated = true))
        assertEquals("—", Formatters.metricLabel(0, estimated = true))
        assertEquals("~48K", Formatters.metricLabel(48_000, estimated = true, exact = true))
    }

    /** Installed 1.9 apps read the same feed file: a country they do not know must not break them. */
    @Test
    fun feedWithAnUnknownCountry_stillDecodes() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val raw = """{"id":"x","title":"t","creatorName":"c","platform":"TIKTOK","category":"HUMOR",
            "region":"ZZ","thumbnailUrl":"u","videoUrl":"v","campoFuturo":1}"""
        assertEquals(HispanicRegion.ALL_HISPANIC, json.decodeFromString<ViralVideo>(raw).region)
    }

    @Test
    fun updater_comparesVersionsAndCleansNotes() {
        assertTrue(AppUpdater.isRemoteVersionNewer("1.9.0", "2.0.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.9.0", "1.10.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("2.0.0", "2.0.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("2.0.0", "1.9.9"))
        assertEquals(
            "Novedades\n• Costa Rica en web",
            AppUpdater.plainText("## Novedades\n- **Costa Rica** en [web](https://example.com)")
        )
    }

    /** Before, a hung server held the whole feed for OkHttp's own timeout regardless of ours. */
    @Test
    fun networkTimeouts_areRealTimeouts() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { silentServer ->
            val request = Request.Builder().url("http://127.0.0.1:${silentServer.localPort}/").build()
            val started = System.nanoTime()
            val result = runBlocking {
                withTimeoutOrNull(300L) { OkHttpClient().executeCancellable(request) { it.code } }
            }
            assertNull(result)
            assertTrue((System.nanoTime() - started) / 1_000_000L < 3_000L)
        }
    }
}
