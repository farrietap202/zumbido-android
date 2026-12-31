package com.zumbido.app.util

import com.zumbido.app.model.Platform
import com.zumbido.app.model.VideoCategory
import java.text.Normalizer
import java.util.Locale
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt

object Formatters {

    /** Neutral score for videos whose network publishes no numbers at all. */
    const val UNKNOWN_VIRAL_SCORE = 75

    private val diacritics = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonAlphanumeric = Regex("[^a-z0-9\\s]")
    private val nonSlug = Regex("[^a-z0-9_]")
    private val whitespace = Regex("\\s+")
    private val hashtagRegex = Regex("""#([A-Za-zÀ-ÿ0-9_]{2,28})""")
    private val viewCountRegex = Regex("""(\d+(?:[.,]\d+)*)\s*(mil\b|millones|millón|[kmb]\b)?""")
    private val hexEntity = Regex("""&#x([0-9A-Fa-f]+);""")
    private val decimalEntity = Regex("""&#(\d+);""")

    fun formatCompactCount(count: Long): String {
        return when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 10_000L -> String.format(Locale.US, "%.0fK", count / 1_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
            else -> count.toString()
        }.replace(".0", "")
    }

    /** "1.2M", "~48K" when Zumbido estimated the number, or "—" when nobody knows it. */
    fun metricLabel(count: Long, estimated: Boolean, exact: Boolean = false): String {
        if (count <= 0L) return "—"
        val text = if (exact && !estimated) formatExactCount(count) else formatCompactCount(count)
        return if (estimated) "~$text" else text
    }

    fun formatExactCount(count: Long): String {
        return String.format(Locale("es", "ES"), "%,d", count)
    }

    fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return "Reel"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    fun parseSpanishViewCount(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.lowercase(Locale.ROOT)
            .replace("visualizaciones", "")
            .replace("vistas", "")
            .replace("views", "")
            .replace("de ", "")
            .replace("\u00A0", " ")
            .trim()
        val match = viewCountRegex.find(cleaned) ?: return 0L
        val numberText = match.groupValues[1]
        val suffix = match.groupValues[2]

        // Handle thousand separators like "1.234.567" vs decimals like "1,4 M"
        val base = if (suffix.isBlank() && numberText.count { it == '.' || it == ',' } >= 1) {
            val parts = numberText.split('.', ',')
            if (parts.last().length == 3) {
                parts.joinToString("").toDoubleOrNull() ?: 0.0
            } else {
                numberText.replace(',', '.').toDoubleOrNull() ?: 0.0
            }
        } else {
            numberText.replace(',', '.').toDoubleOrNull() ?: 0.0
        }

        val mult = when {
            suffix.startsWith("b") -> 1_000_000_000.0
            suffix.startsWith("m") && suffix != "mil" -> 1_000_000.0
            suffix == "k" || suffix == "mil" -> 1_000.0
            else -> 1.0
        }
        return (base * mult).toLong().coerceAtLeast(0L)
    }

    fun decodeHtmlEntities(input: String): String {
        var result = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
        result = hexEntity.replace(result) { m ->
            val cp = m.groupValues[1].toIntOrNull(16)
            if (cp != null) String(Character.toChars(cp)) else m.value
        }
        result = decimalEntity.replace(result) { m ->
            val cp = m.groupValues[1].toIntOrNull()
            if (cp != null) String(Character.toChars(cp)) else m.value
        }
        return result
    }

    fun parseDurationText(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        val parts = raw.trim().split(":").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0
        }
    }

    fun computeViralScore(views: Long, likes: Long, comments: Long): Int {
        if (views <= 0L) return UNKNOWN_VIRAL_SCORE
        val safeViews = views.coerceAtLeast(1L).toDouble()
        val volumeFactor = (ln(safeViews) / ln(50_000_000.0)).coerceIn(0.25, 1.0)
        val engagementRatio = ((likes * 1.0 + comments * 4.0) / safeViews).coerceIn(0.0, 0.25)
        val engagementFactor = (engagementRatio / 0.10).coerceIn(0.2, 1.0)
        return ((volumeFactor * 65.0) + (engagementFactor * 34.0)).roundToInt().coerceIn(60, 99)
    }

    fun normalizeForSearch(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(diacritics, "")
            .replace(nonAlphanumeric, " ")
            .replace(whitespace, " ")
            .trim()
    }

    fun normalizeTagSlug(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(diacritics, "")
            .replace("#", "")
            .replace("@", "")
            .replace(nonSlug, "")
            .trim()
    }

    fun stemSpanishToken(token: String): String {
        val t = token.trim().lowercase(Locale.ROOT)
        if (t.length <= 3) return t
        return when {
            t.length >= 6 && t.endsWith("iones") -> t.dropLast(5) + "ion"
            t.length >= 6 && t.endsWith("ces") -> t.dropLast(3) + "z"
            t.length >= 5 && t.endsWith("es") && (
                t.endsWith("les") || t.endsWith("nes") || t.endsWith("res") || t.endsWith("ses")
                ) -> t.dropLast(2)
            t.length >= 4 && t.endsWith("s") && !t.endsWith("ss") -> t.dropLast(1)
            else -> t
        }
    }

    private val noiseTagSlugs = setOf(
        "tiktok", "instagram", "facebook", "facebookwatch", "youtube", "reels", "reel",
        "short", "shorts", "mx", "es", "ar", "co", "cl", "pe", "us", "latam",
        "all_hispanic", "todohispano", "mexico", "espana", "argentina", "colombia",
        "chile", "peru", "todos", "all", "viral", "virales", "fyp", "parati", "foryou",
        "foryoupage", "fypage", "fy", "xyzbca", "trending", "explore", "explorepage",
        "ad", "ads", "sponsored", "publicidad", "creadorhispano", "creadortiktok",
        "humor_y_memes", "humorymemes", "comediaysketches", "fails_pranks", "failsybromas",
        "trendsvirales", "podcast_reactions", "reaccionesychisme", "food_travel",
        "comidayretos", "gaminggracioso", "trucosytech", "shorts_reels", "shortsyreels",
        "comedy", "curiosities", "music_dance", "sports", "tendencia", "video", "videos"
    )

    fun isNoiseTag(rawTag: String): Boolean {
        val slug = normalizeTagSlug(rawTag)
        if (slug.length < 3 || slug.length > 28) return true
        if (slug.all(Char::isDigit)) return true
        return slug in noiseTagSlugs
    }

    fun extractHashtags(text: String, maxCount: Int = 8): List<String> {
        if (text.isBlank()) return emptyList()
        val out = LinkedHashMap<String, String>()
        for (match in hashtagRegex.findAll(text)) {
            val raw = match.groupValues[1]
            val slug = normalizeTagSlug(raw)
            if (slug.length < 2 || slug.all(Char::isDigit)) continue
            if (slug == "ad" || slug == "sponsored") continue
            out.putIfAbsent(slug, raw)
            if (out.size >= maxCount) break
        }
        return out.values.toList()
    }

    fun extractDisplayHashtags(
        title: String,
        description: String,
        tags: List<String>,
        creatorName: String = "",
        limit: Int = 3
    ): List<String> {
        val creatorSlug = normalizeTagSlug(creatorName)
        val out = LinkedHashMap<String, String>()
        fun tryAdd(candidate: String) {
            if (out.size >= limit) return
            val clean = candidate.trim().removePrefix("#").trim()
            val slug = normalizeTagSlug(clean)
            if (clean.contains(" ") || isNoiseTag(clean)) return
            if (creatorSlug.isNotBlank() && slug == creatorSlug) return
            out.putIfAbsent(slug, clean)
        }
        extractHashtags("$title $description", maxCount = 10).forEach(::tryAdd)
        tags.forEach(::tryAdd)
        return out.values.toList()
    }

    fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }

    fun classifyCategory(
        title: String,
        author: String = "",
        tags: List<String> = emptyList(),
        durationSeconds: Int = 0,
        platform: Platform = Platform.YOUTUBE
    ): VideoCategory {
        val text = " " + normalizeForSearch("$title $author ${tags.joinToString(" ")}") + " "
        return when {
            containsAnyWord(text, "fail", "fails", "caida", "caidas", "broma", "bromas", "prank", "susto", "tropezon", "chistoso", "blooper", "bloopers") ->
                VideoCategory.FAILS_PRANKS
            containsAnyWord(text, "sketch", "sketches", "stand up", "standup", "monologo", "comedia", "comediante", "parodia", "imitacion", "enchufetv", "backdoor", "werevertumorro", "cotorrisa", "chumel", "pulso", "hormiguero") ->
                VideoCategory.COMEDY
            containsAnyWord(text, "meme", "memes", "humor", "risa", "gracioso", "chiste", "chistes", "mama latina", "jaja", "funny", "funnyreels", "deforma", "memelas") ->
                VideoCategory.HUMOR
            containsAnyWord(text, "trend", "trends", "reto", "retos", "challenge", "pov", "parati", "fyp", "viral", "virales", "tendencia", "coreanovlogs") ->
                VideoCategory.TRENDS
            containsAnyWord(text, "minecraft", "fortnite", "gta", "valorant", "free fire", "roblox", "gameplay", "rubius", "auron", "vegetta", "ibai", "elxokas", "thegrefg", "spreen", "gaming", "stream", "twitch", "videojuego") ->
                VideoCategory.GAMING
            containsAnyWord(text, "receta", "cocina", "comida", "tacos", "asado", "viaje", "viajando", "luisito", "chef", "postre", "street food", "probando comida", "restaurante", "pizza", "kiwilimon", "garnacha") ->
                VideoCategory.FOOD_TRAVEL
            containsAnyWord(text, "iphone", "android", "samsung", "xiaomi", "tecnologia", "inteligencia artificial", "ia", "review", "unboxing", "celular", "pc gamer", "app", "truco", "trucos") ->
                VideoCategory.TECH
            containsAnyWord(text, "podcast", "entrevista", "reaccion", "reaccionando", "charla", "chisme", "storytime", "critica", "debate", "historia real", "untalfredo", "yordi", "badabun", "venga", "despierta", "telemundo") ->
                VideoCategory.PODCAST_REACTIONS
            containsAnyWord(text, "dato curioso", "curiosidades", "sabias que", "misterio", "ciencia", "experimento", "top 10", "increible", "espacio", "historia", "datos", "psicologia", "pictoline", "playground", "sopitas") ->
                VideoCategory.CURIOSITIES
            durationSeconds in 1..65 || platform == Platform.TIKTOK || platform == Platform.INSTAGRAM || containsAnyWord(text, "short", "shorts", "reel", "reels", "tiktok") ->
                VideoCategory.SHORTS_REELS
            else -> VideoCategory.HUMOR
        }
    }

    private fun containsAnyWord(paddedText: String, vararg terms: String): Boolean {
        return terms.any { paddedText.contains(" $it ") }
    }
}
