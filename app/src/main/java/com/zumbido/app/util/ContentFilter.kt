package com.zumbido.app.util

import com.zumbido.app.model.VideoCategory
import com.zumbido.app.model.ViralVideo

/**
 * Enforces Zumbido's core viral focus: Trends, Humor, Comedia, Memes, Fails, Sketches,
 * Curiosidades, and viral entertainment — strictly filtering out Music Videos and Sports.
 */
object ContentFilter {

    private val musicBlockedTerms = listOf(
        "official video", "video oficial", "music video", "videoclip", "lyric video",
        "official audio", "audio oficial", "bzrp", "music sessions", "vevo",
        "reggaeton", "cancion", "cancion oficial", "album completo", "concierto en vivo",
        "fullsong", "lovesong", "songedit", "viralsong", "treandingsong", "lyrics",
        "karol g", "shakira", "bad bunny", "luis fonsi", "daddy yankee",
        "peso pluma", "feid", "quevedo", "maluma", "j balvin", "rauw alejandro",
        "enrique iglesias", "ozuna", "anuel aa", "nicki minaj", "arcangel",
        "bizarrap", "corrido tumbado", "corridos tumbados", "cumbia mix",
        "salsa mix", "bachata", "estreno musical", "video musical", "single oficial",
        "spotify", "billboard", "grammy", "latin grammy", "tour 2025", "tour 2026"
    )

    private val sportsBlockedTerms = listOf(
        "futbol", "golazo", "goles", "real madrid", "fc barcelona", "barcelona",
        "laliga", "la liga", "champions league", "champions", "espn", "chiringuito",
        "messi", "cristiano ronaldo", "mbappe", "vinicius", "neymar", "haaland",
        "nba", "boxeo", "ufc", "formula 1", "f1", "partido completo", "resumen partido",
        "penal", "penalti", "estadio", "seleccion mexicana", "seleccion argentina",
        "seleccion espanola", "deporte", "deportes", "serie a", "premier league",
        "acmilan", "ac milan", "napoli", "napolimilan", "tiktokcalcio", "calcio",
        "liga mx", "ligamx", "chivas", "chivasdelguadalajara", "cruz azul",
        "copa america", "mundial", "tenis", "beisbol", "nfl", "fifa",
        "libertadores", "boca juniors", "river plate", "atletico de madrid",
        "el clasico", "fichajes", "balon de oro", "deportivo", "cancha",
        "saprissa", "alajuelense", "herediano", "cartagines", "fedefut", "la sele"
    )

    private val sponsoredBlockedTerms = listOf(
        "turbotax", "quickbooks", "intuit", "dominos"
    )

    private val adHashtagRegex = Regex("""(^|\s)#(?:ad|sponsored|publicidad)(\s|$)""", RegexOption.IGNORE_CASE)

    fun isBlockedMusicOrSports(
        title: String,
        author: String = "",
        tags: List<String> = emptyList(),
        category: VideoCategory? = null
    ): Boolean {
        if (category == VideoCategory.MUSIC_DANCE || category == VideoCategory.SPORTS) {
            return true
        }
        val rawCombined = "$title $author ${tags.joinToString(" ")}"
        if (adHashtagRegex.containsMatchIn(rawCombined)) return true
        val padded = " " + Formatters.normalizeForSearch(rawCombined) + " "
        if (musicBlockedTerms.any { padded.contains(" $it ") }) return true
        if (sportsBlockedTerms.any { padded.contains(" $it ") }) return true
        if (sponsoredBlockedTerms.any { padded.contains(" $it ") }) return true
        return false
    }

    fun isAllowedInMainFeed(video: ViralVideo): Boolean {
        return !isBlockedMusicOrSports(
            title = video.title,
            author = "${video.creatorName} ${video.creatorHandle}",
            tags = video.tags,
            category = video.category
        )
    }

    fun hasHiddenHashtag(video: ViralVideo, hiddenSlugs: Set<String>): Boolean {
        if (hiddenSlugs.isEmpty()) return false
        val videoTags = (
            Formatters.extractHashtags("${video.title} ${video.description}", maxCount = 16) +
                video.tags
            ).map { Formatters.normalizeTagSlug(it) }.filter { it.isNotBlank() }
        if (videoTags.any { it in hiddenSlugs }) return true
        val normTitle = " " + Formatters.normalizeForSearch(video.title) + " "
        return hiddenSlugs.any { slug -> slug.length >= 3 && normTitle.contains(" $slug ") }
    }
}
