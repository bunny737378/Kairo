package com.example.domain.util

import com.example.domain.model.EpisodeItem
import java.time.LocalDate

object TokenNormalizer {

    sealed class ValidationResult {
        data class Valid(val normalizedToken: String) : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()
    }

    /**
     * Normalizes user-pasted TMDB v4 API Read Access Tokens:
     * - Trims leading/trailing whitespace and newlines
     * - Strips accidental leading "Bearer " prefix (case-insensitive)
     * - Rejects empty input or whitespace/control characters inside the token
     */
    fun normalizeAndValidate(rawInput: String): ValidationResult {
        var cleaned = rawInput.trim()
        if (cleaned.isEmpty()) {
            return ValidationResult.Invalid("Enter your TMDB API Read Access Token.")
        }
        val bearerPrefix = Regex("^bearer\\s+", RegexOption.IGNORE_CASE)
        cleaned = cleaned.replaceFirst(bearerPrefix, "").trim()
        if (cleaned.isEmpty()) {
            return ValidationResult.Invalid("Enter the token value after 'Bearer'.")
        }
        if (cleaned.any { it.isWhitespace() || it.code < 0x21 || it.code > 0x7E }) {
            return ValidationResult.Invalid("Token contains invalid spaces or unsupported characters.")
        }
        if (cleaned.length < 16) {
            return ValidationResult.Invalid("This looks too short to be a TMDB API Read Access Token.")
        }
        return ValidationResult.Valid(cleaned)
    }

    /**
     * Masks a token for safe display if ever needed; never exposes full secret.
     */
    fun mask(token: String?): String {
        if (token.isNullOrBlank()) return ""
        if (token.length <= 8) return "••••••••"
        return "${token.take(4)}••••••••${token.takeLast(4)}"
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
