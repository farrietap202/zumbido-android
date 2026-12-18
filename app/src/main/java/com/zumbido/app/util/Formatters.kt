package com.zumbido.app.util

import com.zumbido.app.model.Platform
import com.zumbido.app.model.VideoCategory
import java.text.Normalizer
import java.util.Locale
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt

object Formatters {

    fun formatCompactCount(count: Long): String {
        return when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 10_000L -> String.format(Locale.US, "%.0fK", count / 1_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
            else -> count.toString()
        }.replace(".0", "")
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
        val match = Regex("""(\d+(?:[.,]\d+)?)\s*([kmb]|mil|m\b|millones?)?""").find(cleaned)
            ?: return cleaned.filter { it.isDigit() }.toLongOrNull() ?: 0L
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
        val safeViews = views.coerceAtLeast(1L).toDouble()
        val volumeFactor = (ln(safeViews) / ln(50_000_000.0)).coerceIn(0.25, 1.0)
        val engagementRatio = ((likes * 1.0 + comments * 4.0) / safeViews).coerceIn(0.0, 0.25)
        val engagementFactor = (engagementRatio / 0.10).coerceIn(0.2, 1.0)
        return ((volumeFactor * 65.0) + (engagementFactor * 34.0)).roundToInt().coerceIn(60, 99)
    }

    fun normalizeForSearch(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9@#\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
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
