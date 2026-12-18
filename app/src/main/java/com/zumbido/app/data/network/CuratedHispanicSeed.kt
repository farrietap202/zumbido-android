package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo

/**
 * Clean, 100% authentic offline-first seed videos.
 * IMPORTANT: Every seed item strictly belongs to its genuine platform (no YouTube videos
 * disguised as TikTok, Instagram, or Facebook). Live multi-platform sources populate all
 * 4 networks immediately upon launch.
 */
object CuratedHispanicSeed {

    private fun ytVideo(
        ytId: String,
        title: String,
        description: String,
        creator: String,
        handle: String,
        category: VideoCategory,
        region: HispanicRegion,
        views: Long,
        likes: Long,
        comments: Long,
        durationSec: Int,
        tags: List<String>,
        viralScore: Int = 96
    ): ViralVideo = ViralVideo(
        id = "yt_$ytId",
        title = title,
        description = description,
        creatorName = creator,
        creatorHandle = handle,
        platform = Platform.YOUTUBE,
        category = category,
        region = region,
        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
        videoUrl = "https://www.youtube.com/watch?v=$ytId",
        embedUrl = "https://www.youtube-nocookie.com/embed/$ytId?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=es",
        playbackSource = PlaybackSource.YOUTUBE_EMBED,
        views = views,
        likes = likes,
        comments = comments,
        shares = (likes * 0.15).toLong(),
        durationSeconds = durationSec,
        publishedLabel = "Viral destacado · YouTube",
        tags = tags + listOf("YouTube", category.displayName, region.displayName),
        isVertical = false,
        viralScore = viralScore
    )

    val initialCatalog: List<ViralVideo> = listOf(
        ytVideo(
            ytId = "CocEMWdc7Ck",
            title = "SHAKIRA || BZRP Music Sessions #53 — El fenómeno viral que rompió récords",
            description = "La sesión histórica de Bizarrap y Shakira en YouTube.",
            creator = "Bizarrap",
            handle = "@bizarrap",
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.AR,
            views = 768_000_000L,
            likes = 16_800_000L,
            comments = 980_000L,
            durationSec = 218,
            tags = listOf("bizarrap", "shakira", "musica", "argentina", "colombia"),
            viralScore = 99
        ),
        ytVideo(
            ytId = "A_g3lMcWVy0",
            title = "QUEVEDO || BZRP Music Sessions #52 — Quédate",
            description = "El himno hispano que arrasó en España y Latinoamérica.",
            creator = "Bizarrap",
            handle = "@bizarrap",
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.ES,
            views = 695_000_000L,
            likes = 11_400_000L,
            comments = 445_000L,
            durationSec = 204,
            tags = listOf("quevedo", "bizarrap", "espana", "musica"),
            viralScore = 98
        ),
        ytVideo(
            ytId = "kJQP7kiw5Fk",
            title = "Luis Fonsi - Despacito ft. Daddy Yankee (Récord histórico hispano)",
            description = "El video en español más visto en la historia de YouTube.",
            creator = "Luis Fonsi",
            handle = "@luisfonsi",
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.ALL_HISPANIC,
            views = 8_560_000_000L,
            likes = 54_000_000L,
            comments = 4_200_000L,
            durationSec = 282,
            tags = listOf("despacito", "luis fonsi", "daddy yankee", "musica", "baile"),
            viralScore = 99
        ),
        ytVideo(
            ytId = "Cr8K88UcO0s",
            title = "Bad Bunny - Tití Me Preguntó (Video Oficial)",
            description = "Uno de los éxitos latinos más vistos en YouTube.",
            creator = "Bad Bunny",
            handle = "@badbunnypr",
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.MX,
            views = 945_000_000L,
            likes = 9_800_000L,
            comments = 310_000L,
            durationSec = 250,
            tags = listOf("bad bunny", "reggaeton", "musica", "latino"),
            viralScore = 97
        )
    )
}
