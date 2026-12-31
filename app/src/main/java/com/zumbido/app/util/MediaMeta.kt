package com.zumbido.app.util

import com.zumbido.app.model.Platform
import com.zumbido.app.model.ViralVideo

/** Signed CDN links (thumbnails, MP4s) carry their own expiry date; past it they answer 403. */
object MediaExpiry {
    private val metaExpiry = Regex("""[?&]oe=([0-9A-Fa-f]{8})(?:&|$)""")
    private val tikTokExpiry = Regex("""[?&]x-expires=(\d{10})""")

    fun expiresAtMs(url: String): Long? {
        metaExpiry.find(url)?.let { return it.groupValues[1].toLong(16) * 1000L }
        tikTokExpiry.find(url)?.let { return it.groupValues[1].toLong() * 1000L }
        return null
    }

    fun isExpired(url: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val expiresAt = expiresAtMs(url) ?: return false
        return expiresAt <= nowMs
    }
}

/** Best known publication time, used to sort by "Recientes". */
object PublishedTime {
    private const val INSTAGRAM_EPOCH_MS = 1_314_220_021_721L
    private const val EARLIEST_MS = 1_100_000_000_000L // 2004, before any of the four networks
    private const val DAY_MS = 86_400_000L
    private const val SHORTCODE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val relative = Regex("""(\d+)\s+(segundo|minuto|hora|d[ií]a|semana|mes|año)""")

    fun of(video: ViralVideo, nowMs: Long = System.currentTimeMillis()): Long {
        if (video.publishedAtMs > 0L) return video.publishedAtMs
        return when (video.platform) {
            Platform.TIKTOK -> fromTikTokId(video.id.removePrefix("tt_"), nowMs)
            Platform.INSTAGRAM -> fromInstagramShortcode(video.id.removePrefix("ig_"), nowMs)
            Platform.YOUTUBE, Platform.FACEBOOK -> fromRelativeLabel(video.publishedLabel, nowMs)
        }
    }

    /** TikTok ids are snowflakes: the high 32 bits are the creation time in seconds. */
    fun fromTikTokId(id: String, nowMs: Long = System.currentTimeMillis()): Long {
        val snowflake = id.toLongOrNull() ?: return 0L
        return plausible(snowflake.ushr(32) * 1000L, nowMs)
    }

    /** Instagram shortcodes are base64 media ids whose high bits are milliseconds since 2011-08-24. */
    fun fromInstagramShortcode(code: String, nowMs: Long = System.currentTimeMillis()): Long {
        if (code.length < 10) return 0L
        var mediaId = 0L
        for (c in code.take(11)) {
            val digit = SHORTCODE_ALPHABET.indexOf(c)
            if (digit < 0) return 0L
            mediaId = mediaId * 64L + digit
        }
        return plausible(mediaId.ushr(23) + INSTAGRAM_EPOCH_MS, nowMs)
    }

    /** Parses YouTube labels such as "hace 3 semanas". */
    fun fromRelativeLabel(label: String, nowMs: Long = System.currentTimeMillis()): Long {
        val match = relative.find(label.lowercase()) ?: return 0L
        val amount = match.groupValues[1].toLongOrNull() ?: return 0L
        val unitMs = when (match.groupValues[2]) {
            "segundo" -> 1_000L
            "minuto" -> 60_000L
            "hora" -> 3_600_000L
            "semana" -> 7 * DAY_MS
            "mes" -> 30 * DAY_MS
            "año" -> 365 * DAY_MS
            else -> DAY_MS
        }
        return plausible(nowMs - amount * unitMs, nowMs)
    }

    private fun plausible(ms: Long, nowMs: Long): Long = if (ms in EARLIEST_MS..(nowMs + DAY_MS)) ms else 0L
}

/** Regional TikTok feeds mix in worldwide hits; this keeps the ones a Spanish speaker would follow. */
object SpanishContent {
    private val creatorRegions = setOf(
        "MX", "ES", "AR", "CO", "CL", "PE", "CR", "VE", "EC", "GT", "HN", "SV",
        "NI", "PA", "DO", "PR", "CU", "BO", "PY", "UY", "GQ"
    )
    private val hints = setOf(
        "el", "los", "las", "una", "que", "con", "para", "por", "cuando", "como", "pero", "esto",
        "este", "esta", "mi", "tu", "su", "del", "muy", "asi", "porque", "quien", "donde", "parati",
        "humor", "risa", "espanol", "comedia", "es", "en", "y"
    )

    fun isRelevant(creatorRegion: String, title: String): Boolean =
        creatorRegion.uppercase() in creatorRegions || looksSpanish(title)

    fun looksSpanish(text: String): Boolean {
        if (text.any { it in "ñÑ¿¡" }) return true
        return Formatters.normalizeForSearch(text).split(' ').toSet().count { it in hints } >= 2
    }
}
