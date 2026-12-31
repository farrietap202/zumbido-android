package com.zumbido.app.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
enum class Platform(
    val displayName: String,
    val shortName: String,
    val brandColorHex: Long,
    val secondaryColorHex: Long,
    val baseUrl: String
) {
    TIKTOK(
        displayName = "TikTok",
        shortName = "TikTok",
        brandColorHex = 0xFFFE2C55,
        secondaryColorHex = 0xFF25F4EE,
        baseUrl = "https://www.tiktok.com"
    ),
    INSTAGRAM(
        displayName = "Instagram",
        shortName = "Instagram",
        brandColorHex = 0xFFE1306C,
        secondaryColorHex = 0xFFFCAF45,
        baseUrl = "https://www.instagram.com"
    ),
    YOUTUBE(
        displayName = "YouTube",
        shortName = "YouTube",
        brandColorHex = 0xFFFF0033,
        secondaryColorHex = 0xFFFF4E45,
        baseUrl = "https://www.youtube.com"
    ),
    FACEBOOK(
        displayName = "Facebook",
        shortName = "Facebook",
        brandColorHex = 0xFF1877F2,
        secondaryColorHex = 0xFF42A5F5,
        baseUrl = "https://www.facebook.com"
    )
}

@Immutable
@Serializable
enum class VideoCategory(val displayName: String, val emoji: String, val visibleInUi: Boolean = true) {
    ALL("Todos", "✨", true),
    HUMOR("Humor y Memes", "😂", true),
    COMEDY("Comedia y Sketches", "🎭", true),
    TRENDS("Trends Virales", "🔥", true),
    FAILS_PRANKS("Fails y Bromas", "🤣", true),
    CURIOSITIES("Curiosidades", "🧠", true),
    PODCAST_REACTIONS("Reacciones y Chisme", "🎙️", true),
    FOOD_TRAVEL("Comida y Retos", "🌮", true),
    GAMING("Gaming Gracioso", "🎮", true),
    TECH("Trucos y Tech", "📱", true),
    SHORTS_REELS("Shorts y Reels", "⚡", true),
    // Legacy enum entries kept hidden for backwards-compatible deserialization
    MUSIC_DANCE("Música", "🎵", false),
    SPORTS("Deportes", "⚽", false);

    companion object {
        val visibleEntries: List<VideoCategory> = entries.filter { it.visibleInUi }
    }
}

@Immutable
@Serializable
enum class HispanicRegion(
    val displayName: String,
    val flag: String,
    val countryCode: String,
    /** Words that make a search query about this country instead of generic Spanish content. */
    val searchHint: String
) {
    ALL_HISPANIC("Todo Hispano", "🌎", "MX", "español"),
    CR("Costa Rica", "🇨🇷", "CR", "costa rica"),
    MX("México", "🇲🇽", "MX", "mexico"),
    ES("España", "🇪🇸", "ES", "españa"),
    AR("Argentina", "🇦🇷", "AR", "argentina"),
    CO("Colombia", "🇨🇴", "CO", "colombia"),
    CL("Chile", "🇨🇱", "CL", "chile"),
    PE("Perú", "🇵🇪", "PE", "peru");

    /** Turns a generic Spanish query into one about this country. */
    fun localize(query: String): String = when {
        this == ALL_HISPANIC -> query
        "español" in query -> query.replace("español", searchHint)
        else -> "$query $searchHint"
    }

    companion object {
        val countries: List<HispanicRegion> = entries.filter { it != ALL_HISPANIC }

        fun fromCountryCode(code: String?): HispanicRegion? =
            countries.firstOrNull { it.countryCode.equals(code?.trim(), ignoreCase = true) }
    }
}

@Immutable
@Serializable
enum class SortMode(val displayName: String) {
    RANDOM("Aleatorio"),
    MOST_VIRAL("Más Virales"),
    MOST_LIKED("Más Likes"),
    MOST_COMMENTED("Más Comentados"),
    RECENT("Recientes")
}

@Immutable
@Serializable
enum class SearchMode(val displayName: String, val prefix: String) {
    ALL("Todo", ""),
    HASHTAG("# Hashtags", "#"),
    CREATOR("Creadores", "@")
}

@Immutable
data class HashtagTrend(
    val tag: String,
    val count: Int,
    val platforms: Set<Platform>
)

@Immutable
data class SearchSuggestion(
    val text: String,
    val mode: SearchMode,
    val subtitle: String = "",
    val count: Int = 0
)

@Immutable
@Serializable
enum class DurationFilter(val displayName: String) {
    ANY("Cualquier duración"),
    SHORT("Cortos (<1m)"),
    MEDIUM("Medios (1-10m)"),
    LONG("Largos (>10m)")
}

@Immutable
@Serializable
enum class ThemeMode(val displayName: String) {
    DARK("Oscuro"),
    LIGHT("Claro"),
    AMOLED("AMOLED Puro"),
    SYSTEM("Sistema")
}

@Immutable
@Serializable
enum class AccentPalette(
    val displayName: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long
) {
    NEON_PULSE("Pulso Neón", 0xFFFF2E63, 0xFF00F5D4, 0xFFFF9F1C),
    CYBER_CYAN("Ciber Cian", 0xFF00C2FF, 0xFF7B61FF, 0xFF00F5D4),
    AMBER_FIRE("Ámbar Fuego", 0xFFFF6B00, 0xFFFFB800, 0xFFFF2E63),
    EMERALD_VIBE("Esmeralda", 0xFF00D68F, 0xFF00B4D8, 0xFFA3FF12),
    STAR_VIOLET("Violeta Estelar", 0xFF9D4EDD, 0xFFFF4D94, 0xFF4CC9F0),
    CRIMSON_GLOW("Carmesí", 0xFFE63946, 0xFFFF758F, 0xFFFFB703)
}

@Immutable
@Serializable
enum class LayoutStyle(val displayName: String) {
    COMFORTABLE_CARDS("Tarjetas Amplias"),
    COMPACT_GRID("Cuadrícula Compacta"),
    IMMERSIVE_FEED("Lista Cinematográfica")
}

@Immutable
@Serializable
enum class CardCornerStyle(val displayName: String, val radiusDp: Int) {
    ROUNDED("Redondeado", 18),
    PILL_SOFT("Suave", 24),
    SHARP_MODERN("Moderno", 10)
}

@Immutable
@Serializable
enum class FontScaleOption(val displayName: String, val scale: Float) {
    COMPACT("Compacto", 0.92f),
    NORMAL("Normal", 1.0f),
    LARGE_TV("Grande (TV)", 1.14f)
}

@Immutable
@Serializable
enum class BadgeStyle(val displayName: String) {
    SOLID("Color Completo"),
    TRANSLUCENT("Sutil Translúcido")
}

@Immutable
@Serializable
enum class PlaybackSource {
    DIRECT_MP4,
    YOUTUBE_EMBED,
    TIKTOK_EMBED,
    INSTAGRAM_EMBED,
    FACEBOOK_EMBED,
    WEB_PAGE
}

@Immutable
@Serializable
data class ViralVideo(
    val id: String,
    val title: String,
    val description: String = "",
    val creatorName: String,
    val creatorHandle: String = "",
    val platform: Platform,
    val category: VideoCategory,
    val region: HispanicRegion = HispanicRegion.ALL_HISPANIC,
    val thumbnailUrl: String,
    val videoUrl: String,
    val directStreamUrl: String? = null,
    val embedUrl: String? = null,
    val playbackSource: PlaybackSource = PlaybackSource.YOUTUBE_EMBED,
    val views: Long = 0L,
    val likes: Long = 0L,
    val comments: Long = 0L,
    val shares: Long = 0L,
    val durationSeconds: Int = 0,
    val publishedLabel: String = "Viral hoy",
    val publishedAtMs: Long = 0L,
    /** True when the network does not publish the number and Zumbido estimated it. */
    val viewsEstimated: Boolean = false,
    val engagementEstimated: Boolean = false,
    val tags: List<String> = emptyList(),
    val isVertical: Boolean = false,
    val viralScore: Int = 85
)

@Immutable
@Serializable
data class DownloadedVideo(
    val video: ViralVideo,
    val localUri: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val downloadedAtMs: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.NEON_PULSE,
    val layoutStyle: LayoutStyle = LayoutStyle.COMFORTABLE_CARDS,
    val cardCornerStyle: CardCornerStyle = CardCornerStyle.ROUNDED,
    val fontScale: FontScaleOption = FontScaleOption.NORMAL,
    val badgeStyle: BadgeStyle = BadgeStyle.SOLID,
    val region: HispanicRegion = HispanicRegion.ALL_HISPANIC,
    val defaultSortMode: SortMode = SortMode.RANDOM,
    val autoplayEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val animationsEnabled: Boolean = true,
    val showViralScore: Boolean = true,
    val compactMetrics: Boolean = false,
    val tvOverscanSafe: Boolean = true,
    val dataSaver: Boolean = false,
    val sleepTimerMinutes: Int = 0,
    val hiddenHashtags: List<String> = emptyList()
)
