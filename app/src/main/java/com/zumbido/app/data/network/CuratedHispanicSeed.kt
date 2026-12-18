package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo

/**
 * Guaranteed-playable, high-engagement Spanish-language viral seed videos across
 * YouTube, TikTok, Instagram, and Facebook so first launch is instantaneous (<100ms)
 * even while live multi-platform feeds refresh in the background.
 */
object CuratedHispanicSeed {

    private fun ytVideo(
        idPrefix: String,
        ytId: String,
        title: String,
        description: String,
        creator: String,
        handle: String,
        platform: Platform,
        category: VideoCategory,
        region: HispanicRegion,
        views: Long,
        likes: Long,
        comments: Long,
        durationSec: Int,
        tags: List<String>,
        isVertical: Boolean = false,
        viralScore: Int = 94
    ): ViralVideo = ViralVideo(
        id = "${idPrefix}_$ytId",
        title = title,
        description = description,
        creatorName = creator,
        creatorHandle = handle,
        platform = platform,
        category = category,
        region = region,
        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
        videoUrl = "https://www.youtube.com/watch?v=$ytId",
        embedUrl = "https://www.youtube-nocookie.com/embed/$ytId?autoplay=1&playsinline=1&rel=0&modestbranding=1&hl=es",
        playbackSource = PlaybackSource.YOUTUBE_EMBED,
        views = views,
        likes = likes,
        comments = comments,
        shares = (likes * 0.16).toLong(),
        durationSeconds = durationSec,
        publishedLabel = "Viral destacado",
        tags = tags + listOf(platform.displayName, category.displayName, region.displayName),
        isVertical = isVertical,
        viralScore = viralScore
    )

    val initialCatalog: List<ViralVideo> = listOf(
        ytVideo(
            idPrefix = "yt",
            ytId = "CocEMWdc7Ck",
            title = "SHAKIRA || BZRP Music Sessions #53 — El fenómeno viral que rompió récords",
            description = "La sesión histórica de Bizarrap y Shakira que dominó tendencias en todo el mundo hispano.",
            creator = "Bizarrap",
            handle = "@bizarrap",
            platform = Platform.YOUTUBE,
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
            idPrefix = "yt",
            ytId = "A_g3lMcWVy0",
            title = "QUEVEDO || BZRP Music Sessions #52 — Quédate (Viral Global)",
            description = "El himno hispano que arrasó en España y Latinoamérica durante meses.",
            creator = "Bizarrap",
            handle = "@bizarrap",
            platform = Platform.YOUTUBE,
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
            idPrefix = "yt",
            ytId = "kJQP7kiw5Fk",
            title = "Luis Fonsi - Despacito ft. Daddy Yankee (Récord histórico hispano)",
            description = "El video en español más visto en la historia de internet.",
            creator = "Luis Fonsi",
            handle = "@luisfonsi",
            platform = Platform.YOUTUBE,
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
            idPrefix = "yt",
            ytId = "Cr8K88UcO0s",
            title = "Bad Bunny - Tití Me Preguntó (Video Oficial Viral)",
            description = "Uno de los videos latinos más compartidos y recreados en redes sociales.",
            creator = "Bad Bunny",
            handle = "@badbunnypr",
            platform = Platform.INSTAGRAM,
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.MX,
            views = 945_000_000L,
            likes = 9_800_000L,
            comments = 310_000L,
            durationSec = 250,
            tags = listOf("bad bunny", "reggaeton", "reels", "baile", "latino"),
            isVertical = true,
            viralScore = 97
        ),
        ytVideo(
            idPrefix = "fb",
            ytId = "DiItGE3eAyQ",
            title = "Daddy Yankee & Snow - Con Calma (Coreografía viral en Facebook y Reels)",
            description = "El reto de baile en español que se volvió viral en millones de videos.",
            creator = "Daddy Yankee",
            handle = "@daddyyankee",
            platform = Platform.FACEBOOK,
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.CO,
            views = 2_950_000_000L,
            likes = 15_200_000L,
            comments = 520_000L,
            durationSec = 211,
            tags = listOf("con calma", "baile", "facebook", "reto", "viral"),
            viralScore = 96
        ),
        ytVideo(
            idPrefix = "ig",
            ytId = "p7bfOZek9t4",
            title = "KAROL G, Nicki Minaj - Tusa (Fenómeno viral en Instagram Reels)",
            description = "Tendencia imparable de música y memes en todo el mundo hispanohablante.",
            creator = "KAROL G",
            handle = "@karolg",
            platform = Platform.INSTAGRAM,
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.CO,
            views = 1_540_000_000L,
            likes = 11_900_000L,
            comments = 395_000L,
            durationSec = 209,
            tags = listOf("karol g", "tusa", "colombia", "instagram", "reels"),
            isVertical = true,
            viralScore = 96
        ),
        ytVideo(
            idPrefix = "tt",
            ytId = "wnJ6LuUFpMo",
            title = "J Balvin, Willy William - Mi Gente (Trend viral en TikTok Hispano)",
            description = "Ritmo y energía que inspiraron millones de clips virales en TikTok.",
            creator = "J Balvin",
            handle = "@jbalvin",
            platform = Platform.TIKTOK,
            category = VideoCategory.SHORTS_REELS,
            region = HispanicRegion.CO,
            views = 3_420_000_000L,
            likes = 18_400_000L,
            comments = 610_000L,
            durationSec = 186,
            tags = listOf("mi gente", "tiktok", "baile", "colombia", "trend"),
            isVertical = true,
            viralScore = 97
        ),
        ytVideo(
            idPrefix = "fb",
            ytId = "NUsoVlDFqZg",
            title = "Enrique Iglesias - Bailando (Clásico viral más compartido en Facebook)",
            description = "Un clásico que sigue sumando millones de reproducciones cada semana.",
            creator = "Enrique Iglesias",
            handle = "@enriqueiglesias",
            platform = Platform.FACEBOOK,
            category = VideoCategory.MUSIC_DANCE,
            region = HispanicRegion.ES,
            views = 3_620_000_000L,
            likes = 14_100_000L,
            comments = 490_000L,
            durationSec = 287,
            tags = listOf("bailando", "espana", "facebook", "musica", "clasico"),
            viralScore = 95
        )
    )
}
