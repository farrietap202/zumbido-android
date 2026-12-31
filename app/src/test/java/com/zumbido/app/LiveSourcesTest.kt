package com.zumbido.app

import com.zumbido.app.data.network.FacebookLiveSource
import com.zumbido.app.data.network.InstagramLiveSource
import com.zumbido.app.data.network.TikTokLiveSource
import com.zumbido.app.data.network.YouTubeLiveSource
import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.ViralVideo
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Hits the real networks, so it only runs on demand: `gradle testDebugUnitTest -Plive`. */
class LiveSourcesTest {

    private val client = OkHttpClient()

    @Before
    fun onlyOnDemand() = assumeTrue(System.getProperty("zumbido.live") == "true")

    private fun check(name: String, videos: List<ViralVideo>) {
        val local = videos.filter { it.region == HispanicRegion.CR }
        println("[$name] ${videos.size} videos, ${local.size} de Costa Rica")
        local.take(4).forEach { println("    ${it.creatorHandle} | ${it.title.take(70)} | ${it.views}") }
        assertTrue("$name: no Costa Rican videos", local.isNotEmpty())
        assertTrue("$name: repeated ids", videos.map { it.id }.distinct().size == videos.size)
        assertTrue("$name: missing thumbnails", videos.all { it.thumbnailUrl.startsWith("https://") })
    }

    @Test
    fun tikTok() = runBlocking { check("TikTok", TikTokLiveSource(client).fetchTrending(HispanicRegion.CR, count = 48)) }

    @Test
    fun instagram() = runBlocking {
        val reels = InstagramLiveSource(client).fetchLiveReels(HispanicRegion.CR, maxTotal = 28)
        check("Instagram", reels)
        assertTrue("handles not parsed", reels.count { it.creatorName == "instagram" } <= reels.size / 4)
    }

    @Test
    fun facebook() = runBlocking {
        check("Facebook", FacebookLiveSource(client).fetchLiveVideos(HispanicRegion.CR, maxTotal = 56))
    }

    @Test
    fun youTube() = runBlocking {
        check(
            "YouTube",
            YouTubeLiveSource(client).searchSpanishVideos(
                query = "humor comedia memes graciosos viral costa rica",
                region = HispanicRegion.CR,
                contentRegion = HispanicRegion.CR
            ).also { videos ->
                assertTrue("views not parsed", videos.count { it.views > 0L } > videos.size / 2)
                assertTrue("dates not parsed", videos.count { it.publishedAtMs > 0L } > videos.size / 2)
            }
        )
    }
}
