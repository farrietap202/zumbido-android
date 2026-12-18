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
            ytId = "jNQXAC9IVRw",
            title = "El primer video viral de la historia de internet (Clásico curioso)",
            description = "Curiosidad histórica de YouTube.",
            creator = "jawed",
            handle = "@jawed",
            category = VideoCategory.CURIOSITIES,
            region = HispanicRegion.ALL_HISPANIC,
            views = 350_000_000L,
            likes = 17_000_000L,
            comments = 10_500_000L,
            durationSec = 19,
            tags = listOf("curiosidades", "viral", "historia", "trend"),
            viralScore = 95
        )
    )
}
