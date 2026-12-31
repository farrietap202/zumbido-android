package com.zumbido.app.data.network

import com.zumbido.app.model.HispanicRegion
import com.zumbido.app.model.Platform
import com.zumbido.app.model.PlaybackSource
import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo
import com.zumbido.app.util.Formatters
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Facebook Watch & Videos live aggregator with pagination & search.
 * Strictly matches genuine Video IDs (never Page Owner IDs) so every embed & MP4 works.
 */
class FacebookLiveSource(private val client: OkHttpClient) {

    private data class FbPageSpec(
        val slug: String,
        val displayName: String,
        val region: HispanicRegion,
        val defaultCategory: VideoCategory,
        val keywords: List<String>
    )

    private val verifiedHispanicPages = listOf(
        FbPageSpec("ElDeforma", "El Deforma", HispanicRegion.MX, VideoCategory.HUMOR, listOf("humor", "memes", "comedia", "risa", "mexico", "satira", "gracioso")),
        FbPageSpec("enchufetv", "enchufetv", HispanicRegion.ALL_HISPANIC, VideoCategory.COMEDY, listOf("humor", "comedia", "risa", "sketch", "latino", "meme", "chiste")),
        FbPageSpec("BackdoorHumor", "Backdoor Humor", HispanicRegion.MX, VideoCategory.COMEDY, listOf("humor", "comedia", "sketch", "risa", "chiste", "gracioso", "parodia")),
        FbPageSpec("LaCotorrisa", "La Cotorrisa", HispanicRegion.MX, VideoCategory.COMEDY, listOf("comedia", "standup", "humor", "risa", "chiste", "podcast", "cotorrisa")),
        FbPageSpec("memelasdeorizaba", "Memelas de Orizaba", HispanicRegion.MX, VideoCategory.HUMOR, listOf("memes", "humor", "risa", "mexico", "comedia", "gracioso")),
        FbPageSpec("Werevertumorro", "Werevertumorro", HispanicRegion.MX, VideoCategory.COMEDY, listOf("humor", "comedia", "risa", "mexico", "latino", "viral")),
        FbPageSpec("UnTalFredo", "UnTalFredo", HispanicRegion.MX, VideoCategory.PODCAST_REACTIONS, listOf("chisme", "humor", "storytime", "comedia", "viral", "trend")),
        FbPageSpec("ElHormiguero", "El Hormiguero", HispanicRegion.ES, VideoCategory.COMEDY, listOf("humor", "entrevista", "espana", "risa", "comedia", "retos")),
        FbPageSpec("ChumelTorres", "Chumel Torres", HispanicRegion.MX, VideoCategory.COMEDY, listOf("humor", "satira", "comedia", "risa", "mexico")),
        FbPageSpec("ElPulsoDeLaRepublica", "El Pulso de la República", HispanicRegion.MX, VideoCategory.COMEDY, listOf("comedia", "humor", "satira", "risa", "viral")),
        FbPageSpec("YordiRosado", "Yordi Rosado", HispanicRegion.MX, VideoCategory.PODCAST_REACTIONS, listOf("entrevista", "storytime", "comedia", "viral", "chisme")),
        FbPageSpec("CoreanoVlogs", "Coreano Vlogs", HispanicRegion.MX, VideoCategory.TRENDS, listOf("humor", "retos", "comida", "viral", "trend", "reacciones")),
        FbPageSpec("LaRutaDeLaGarnacha", "La Ruta de la Garnacha", HispanicRegion.MX, VideoCategory.FOOD_TRAVEL, listOf("comida", "tacos", "retos", "viral", "humor")),
        FbPageSpec("LuisitoComunica", "Luisito Comunica", HispanicRegion.MX, VideoCategory.FOOD_TRAVEL, listOf("luisito", "viaje", "comida", "mexico", "curiosidades", "trend")),
        FbPageSpec("kiwilimon", "Kiwilimón", HispanicRegion.MX, VideoCategory.FOOD_TRAVEL, listOf("receta", "cocina", "comida", "postre", "tacos", "facil")),
        FbPageSpec("Pictoline", "Pictoline", HispanicRegion.ALL_HISPANIC, VideoCategory.CURIOSITIES, listOf("curiosidades", "humor", "datos", "ciencia", "historia", "viral")),
        FbPageSpec("Sopitas", "Sopitas", HispanicRegion.MX, VideoCategory.CURIOSITIES, listOf("viral", "trend", "curiosidades", "memes")),
        FbPageSpec("PlayGroundMag", "PlayGround", HispanicRegion.ES, VideoCategory.CURIOSITIES, listOf("curiosidades", "historia", "ciencia", "viral", "espana", "datos")),
        FbPageSpec("BadabunOficial", "Badabun", HispanicRegion.MX, VideoCategory.TRENDS, listOf("badabun", "viral", "reto", "bromas", "trend", "pareja")),
        FbPageSpec("VengaLaAlegria", "Venga La Alegría", HispanicRegion.MX, VideoCategory.HUMOR, listOf("humor", "retos", "entretenimiento", "mexico", "viral", "risa")),
        FbPageSpec("DespiertaAmerica", "Despierta América", HispanicRegion.ALL_HISPANIC, VideoCategory.PODCAST_REACTIONS, listOf("latino", "chisme", "entretenimiento", "humor", "viral")),
        FbPageSpec("Telemundo", "Telemundo", HispanicRegion.ALL_HISPANIC, VideoCategory.PODCAST_REACTIONS, listOf("telemundo", "latino", "chisme", "viral", "entrevista")),
        // Costa Rica
        FbPageSpec("mediadocenaoficial", "La Media Docena", HispanicRegion.CR, VideoCategory.COMEDY, listOf("humor", "comedia", "sketch", "risa", "tico", "costa", "rica", "media", "docena")),
        FbPageSpec("PelandoElOjo", "Pelando el Ojo", HispanicRegion.CR, VideoCategory.COMEDY, listOf("humor", "comedia", "satira", "parodia", "tico", "costa", "rica")),
        FbPageSpec("elchineadazocr", "El Chineadazo", HispanicRegion.CR, VideoCategory.COMEDY, listOf("humor", "comedia", "risa", "chiste", "tico", "costa", "rica")),
        FbPageSpec("CostaRicaMemes", "Memes Costa Rica", HispanicRegion.CR, VideoCategory.HUMOR, listOf("memes", "humor", "risa", "tico", "costa", "rica")),
        FbPageSpec("ticosmemes", "Ticos Memes", HispanicRegion.CR, VideoCategory.HUMOR, listOf("memes", "humor", "gracioso", "tico", "costa", "rica")),
        FbPageSpec("soloencostarica", "Solo en Costa Rica", HispanicRegion.CR, VideoCategory.TRENDS, listOf("viral", "trend", "curiosidades", "tico", "costa", "rica")),
        FbPageSpec("exafmcostarica", "Exa FM Costa Rica", HispanicRegion.CR, VideoCategory.TRENDS, listOf("humor", "viral", "trend", "retos", "tico", "costa", "rica")),
        FbPageSpec("ElChinamo", "El Chinamo", HispanicRegion.CR, VideoCategory.HUMOR, listOf("humor", "entretenimiento", "viral", "tico", "costa", "rica")),
        FbPageSpec("QueBuenaTardeCR", "Teletica Entretenimiento", HispanicRegion.CR, VideoCategory.PODCAST_REACTIONS, listOf("chisme", "entretenimiento", "entrevista", "teletica", "tico", "costa", "rica")),
        FbPageSpec("debocaenbocacr", "De Boca en Boca CR", HispanicRegion.CR, VideoCategory.PODCAST_REACTIONS, listOf("chisme", "farandula", "entretenimiento", "teletica", "tico", "costa", "rica")),
        FbPageSpec("BuenDiaCR", "Buen Día", HispanicRegion.CR, VideoCategory.FOOD_TRAVEL, listOf("receta", "cocina", "comida", "teletica", "tico", "costa", "rica"))
    )

    private val playableRegex = Regex(""""playable_url(?:_quality_hd)?":"(https?:\\?/\\?/[^"]+)"""")
    private val videoIdRegexes = listOf(
        Regex(""""__typename":"Video","id":"(\d{10,20})""""),
        Regex(""""video_id":"(\d{10,20})""""),
        Regex("""/videos/(?:[^/"\s]+/)?(\d{10,20})""")
    )
    private val viewsRegex = Regex(""""(?:play_count|video_view_count)":(\d+)""")
    private val likesRegex = Regex(""""reaction_count":(?:\{"count":)?(\d+)""")
    private val commentsRegex = Regex(""""(?:comment_count|total_comment_count)":(?:\{"count":)?(\d+)""")
    private val publishTimeRegex = Regex(""""publish_time":(\d{10})""")

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    suspend fun fetchLiveVideos(
        region: HispanicRegion,
        pageOffset: Int = 0,
        maxTotal: Int = 48
    ): List<ViralVideo> = coroutineScope {
        val ordered = when (region) {
            // Pages are grouped by country; interleave them so every batch mixes several
            HispanicRegion.ALL_HISPANIC -> verifiedHispanicPages.groupBy { it.region }.values.toList().roundRobin()
            else -> verifiedHispanicPages.filter { it.region == region } +
                verifiedHispanicPages.filterNot { it.region == region }
        }
        val batchSize = 7
        val sliceStart = (pageOffset * batchSize) % ordered.size
        val selected = (0 until batchSize).map { i -> ordered[(sliceStart + i) % ordered.size] }

        val batches = selected.map { spec ->
            async(Dispatchers.IO) { fetchPageVideos(spec, maxPerPage = 12) }
        }.awaitAll()

        interleaveUnique(batches, maxTotal)
    }

    suspend fun searchLiveVideos(
        query: String,
        region: HispanicRegion = HispanicRegion.ALL_HISPANIC,
        maxTotal: Int = 36
    ): List<ViralVideo> = coroutineScope {
        val qNorm = Formatters.normalizeForSearch(query)
        val tokens = qNorm.split(" ").filter { it.length >= 2 }
        val rankedPages = verifiedHispanicPages
            .sortedByDescending { spec ->
                val text = Formatters.normalizeForSearch("${spec.displayName} ${spec.keywords.joinToString(" ")}")
                tokens.count { tok -> text.contains(tok) } * 2 + (if (spec.region == region) 3 else 0)
            }
            .take(8)

        val batches = rankedPages.map { spec ->
            async(Dispatchers.IO) { fetchPageVideos(spec, maxPerPage = 12) }
        }.awaitAll()

        interleaveUnique(batches, maxTotal)
    }

    suspend fun searchByHashtag(rawTag: String, region: HispanicRegion, maxTotal: Int = 36): List<ViralVideo> {
        val slug = Formatters.normalizeTagSlug(rawTag)
        if (slug.length < 2) return emptyList()
        val stem = Formatters.stemSpanishToken(slug)
        val fetched = searchLiveVideos(slug, region, maxTotal = maxTotal + 12)
        val matched = fetched.filter { v ->
            val tagSlugs = (Formatters.extractHashtags(v.title, maxCount = 12) + v.tags)
                .map { Formatters.normalizeTagSlug(it) }
            val textNorm = Formatters.normalizeForSearch("${v.title} ${v.creatorName}")
            tagSlugs.any { it == slug || it.contains(slug) || Formatters.stemSpanishToken(it) == stem } ||
                textNorm.contains(slug) || textNorm.contains(stem)
        }
        return matched.take(maxTotal)
    }

    private fun interleaveUnique(batches: List<List<ViralVideo>>, maxTotal: Int): List<ViralVideo> =
        batches.roundRobin().distinctBy { it.id }.take(maxTotal)

    private suspend fun fetchPageVideos(spec: FbPageSpec, maxPerPage: Int): List<ViralVideo> {
        val request = Request.Builder()
            .url("https://www.facebook.com/${spec.slug}/videos")
            .header("User-Agent", desktopUa)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "es-ES,es;q=0.9")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
            .header("Sec-Fetch-Dest", "document")
            .build()
        val html = client.fetchText(request) ?: return emptyList()
        return parseFacebookVideosFromHtml(html, spec, maxPerPage)
    }

    private fun parseFacebookVideosFromHtml(
        html: String,
        spec: FbPageSpec,
        maxPerPage: Int
    ): List<ViralVideo> {
        val out = LinkedHashMap<String, ViralVideo>()
        for (m in playableRegex.findAll(html)) {
            if (out.size >= maxPerPage) break
            val rawMp4 = unescapeJsonUrl(m.groupValues[1])
            if (!rawMp4.contains("fbcdn.net") || !rawMp4.startsWith("https://")) continue

            val start = (m.range.first - 1600).coerceAtLeast(0)
            val end = (m.range.last + 1800).coerceAtMost(html.length)
            val window = html.substring(start, end)

            // Strictly match authentic Video ID (never generic Page Owner ID!)
            val videoId = videoIdRegexes.firstNotNullOfOrNull { it.find(window)?.groupValues?.get(1) } ?: continue
            val key = "fb_$videoId"
            if (out.containsKey(key)) continue

            val hdMp4 = Regex(""""playable_url_quality_hd":"(https?:\\?/\\?/[^"]+)"""").find(window)
                ?.groupValues?.get(1)?.let(::unescapeJsonUrl)
                ?.takeIf { it.startsWith("https://") }
            val streamUrl = hdMp4 ?: rawMp4

            val thumb = Regex(""""preferred_thumbnail":\{"image":\{"uri":"(https?:\\?/\\?/[^"]+)"""")
                .find(window)?.groupValues?.get(1)?.let(::unescapeJsonUrl)
                ?: Regex(""""uri":"(https?:\\?/\\?/scontent[^"]+fbcdn\.net[^"]+)"""")
                    .find(window)?.groupValues?.get(1)?.let(::unescapeJsonUrl)
                ?: continue // without a cover it would be a black card

            val rawTitle = Regex(""""video_title":\{"text":"((?:[^"\\]|\\.)+)"""")
                .find(window)?.groupValues?.get(1)?.let(::unescapeJsonString)
                ?: Regex(""""message":\{"text":"((?:[^"\\]|\\.)+)"""")
                    .find(window)?.groupValues?.get(1)?.let(::unescapeJsonString)
                ?: ""

            val cleanTitle = rawTitle.replace(Regex("\\s+"), " ").trim()
                .take(125)
                .ifBlank { "Video viral de ${spec.displayName} en Facebook" }

            val views = viewsRegex.find(window)?.groupValues?.get(1)?.toLongOrNull()
            val realLikes = likesRegex.find(window)?.groupValues?.get(1)?.toLongOrNull()
            val realComments = commentsRegex.find(window)?.groupValues?.get(1)?.toLongOrNull()
            val likes = realLikes ?: ((views ?: 0L) * 0.04).toLong()
            val comments = realComments ?: (likes * 0.08).toLong()
            val publishedAtMs = publishTimeRegex.find(window)?.groupValues?.get(1)?.toLongOrNull()?.times(1000L) ?: 0L

            val durationSec = Regex(""""playable_duration_in_ms":(\d+)""").find(window)
                ?.groupValues?.get(1)?.toLongOrNull()?.div(1000L)?.toInt()
                ?: Regex("""duration_s\\":(\d+)""").find(window)?.groupValues?.get(1)?.toIntOrNull()
                ?: 0

            val width = Regex(""""width":(\d+)""").find(window)?.groupValues?.get(1)?.toIntOrNull() ?: 1280
            val height = Regex(""""height":(\d+)""").find(window)?.groupValues?.get(1)?.toIntOrNull() ?: 720
            val isVertical = height > width

            val webUrl = "https://www.facebook.com/${spec.slug}/videos/$videoId/"
            val encodedWeb = URLEncoder.encode(webUrl, "UTF-8")
            val embedUrl = "https://www.facebook.com/plugins/video.php?href=$encodedWeb&show_text=false&autoplay=true&t=0"

            val category = if (rawTitle.isNotBlank()) {
                Formatters.classifyCategory(
                    title = cleanTitle,
                    author = spec.displayName,
                    durationSeconds = durationSec,
                    platform = Platform.FACEBOOK
                )
            } else {
                spec.defaultCategory
            }

            val extractedTags = Formatters.extractHashtags(rawTitle, maxCount = 8)
            val allTags = (extractedTags + listOf("Facebook", "Facebook Watch", spec.displayName, category.displayName) + spec.keywords).distinct()

            out[key] = ViralVideo(
                id = key,
                title = cleanTitle,
                description = "Video oficial de ${spec.displayName} en Facebook Watch",
                creatorName = spec.displayName,
                creatorHandle = "@${spec.slug}",
                platform = Platform.FACEBOOK,
                category = category,
                region = spec.region,
                thumbnailUrl = thumb,
                videoUrl = webUrl,
                directStreamUrl = streamUrl,
                embedUrl = embedUrl,
                playbackSource = PlaybackSource.DIRECT_MP4,
                views = views ?: 0L,
                likes = likes,
                comments = comments,
                engagementEstimated = realLikes == null || realComments == null,
                durationSeconds = durationSec,
                publishedLabel = "Facebook",
                publishedAtMs = publishedAtMs,
                tags = allTags,
                isVertical = isVertical,
                viralScore = Formatters.computeViralScore(views ?: 0L, likes, comments)
            )
        }
        return out.values.toList()
    }

    private fun unescapeJsonUrl(raw: String): String {
        return raw.replace("\\/", "/")
            .replace("\\u0025", "%")
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("&amp;", "&")
    }

    private fun unescapeJsonString(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    'n', 'r', 't' -> { sb.append(' '); i += 2 }
                    '"' -> { sb.append('"'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    '/' -> { sb.append('/'); i += 2 }
                    'u' -> {
                        if (i + 5 < raw.length) {
                            val code = raw.substring(i + 2, i + 6).toIntOrNull(16)
                            if (code != null) { sb.append(code.toChar()); i += 6 }
                            else { sb.append(c); i++ }
                        } else { sb.append(c); i++ }
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(c); i++
            }
        }
        return sb.toString()
    }
}
