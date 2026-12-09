package wot.kairo.domain.util

import wot.kairo.domain.model.EpisodeItem
import java.time.LocalDate

object HtmlTextSanitizer {
    private val breakTags = Regex("<\\s*(br|/?p)\\s*/?\\s*>", RegexOption.IGNORE_CASE)
    private val anyTag = Regex("<[^>]+>")
    private val multiWhitespace = Regex("[ \\t\\x0B\\f]+")
    private val multiNewlines = Regex("\\n{3,}")

    /**
     * Converts HTML snippets (such as TVmaze show/episode summaries) into clean plain text
     * without requiring Android framework Html APIs.
     */
    fun toPlainText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(breakTags, "\n")
            .replace(anyTag, "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace(multiWhitespace, " ")
            .lines()
            .joinToString("\n") { it.trim() }
            .replace(multiNewlines, "\n\n")
            .trim()
    }
}

object EpisodeProgressCalculator {

    data class SeriesProgress(
        val watchedAiredCount: Int,
        val totalAiredCount: Int,
        val nextUnwatchedAired: EpisodeItem?,
        val futureEpisodesCount: Int,
        val unknownDateEpisodesCount: Int
    ) {
        val fraction: Float
            get() = if (totalAiredCount <= 0) 0f else (watchedAiredCount.toFloat() / totalAiredCount.toFloat()).coerceIn(0f, 1f)
    }

    fun isEpisodeAired(episode: EpisodeItem, today: LocalDate = LocalDate.now()): Boolean {
        val date = episode.parsedAirDate ?: return false
        return !date.isAfter(today)
    }

    fun isEpisodeFuture(episode: EpisodeItem, today: LocalDate = LocalDate.now()): Boolean {
        val date = episode.parsedAirDate ?: return false
        return date.isAfter(today)
    }

    fun calculate(
        episodes: List<EpisodeItem>,
        watchedKeys: Set<Pair<Int, Int>>,
        includeSpecials: Boolean = false,
        today: LocalDate = LocalDate.now()
    ): SeriesProgress {
        val eligible = episodes
            .filter { includeSpecials || it.seasonNumber > 0 }
            .sortedWith(compareBy<EpisodeItem> { it.seasonNumber }.thenBy { it.episodeNumber })

        val aired = eligible.filter { isEpisodeAired(it, today) }
        val futureCount = eligible.count { isEpisodeFuture(it, today) }
        val unknownCount = eligible.count { it.parsedAirDate == null }

        val watchedAired = aired.count { (it.seasonNumber to it.episodeNumber) in watchedKeys }
        val nextUnwatched = aired.firstOrNull { (it.seasonNumber to it.episodeNumber) !in watchedKeys }

        return SeriesProgress(
            watchedAiredCount = watchedAired,
            totalAiredCount = aired.size,
            nextUnwatchedAired = nextUnwatched,
            futureEpisodesCount = futureCount,
            unknownDateEpisodesCount = unknownCount
        )
    }
}
