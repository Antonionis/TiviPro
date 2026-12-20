package com.tivipro.data.network

import com.tivipro.data.network.TmdbHelper.TmdbActorCredit
import com.tivipro.data.network.TmdbHelper.TmdbActorSearchResult
import com.tivipro.data.repository.DataRepository
import com.tivipro.model.Series
import com.tivipro.model.VodMovie
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class MovieMatchResult(
    val movie: VodMovie,
    val isTitleMatch: Boolean,
    val matchedActorName: String? = null
)

data class SeriesMatchResult(
    val series: Series,
    val isTitleMatch: Boolean,
    val matchedActorName: String? = null
)

object SearchNormalization {

    private val ACCENTS_REGEX = Regex("\\p{M}+")
    private val NON_ALPHANUM_REGEX = Regex("[^a-z0-9\\s]")
    private val SPLIT_REGEX = Regex("\\s+")
    private val PREFIX_REGEX = Regex("""(?i)^\s*\[?[a-z0-9_ -]{2,6}\]?\s*\|\s*""")
    private val ES_REGEX = Regex("""(?i)^\s*es\s*\|\s*""")
    private val DASH_YEAR_REGEX = Regex("""(?i)\s*[-–—]\s*[({\[]?\d{4}[)}\]]?\s*$""")
    private val PAREN_YEAR_REGEX = Regex("""(?i)\s*[({\[]\d{4}[)}\]]\s*$""")
    private val FORMAT_TAGS_REGEX = Regex("""(?i)\s*[({\[]?\s*(?:4k|fhd|hd|sd|uhd|hdr|1080p|720p|castellano|español|latino|dual|multi|subtitulado|sub)[)}\]]?\s*$""")
    private val YEAR_REGEX = Regex("""\b(19\d\d|20\d\d)\b""")

    private val cleanTitleCache = ConcurrentHashMap<String, String>()
    private val normalizedTextCache = ConcurrentHashMap<String, String>()

    fun normalizeText(text: String): String {
        if (text.isBlank()) return ""
        return normalizedTextCache.getOrPut(text) {
            val temp = Normalizer.normalize(text, Normalizer.Form.NFD)
            val noAccents = temp.replace(ACCENTS_REGEX, "")
            noAccents.lowercase(Locale.ROOT).replace(NON_ALPHANUM_REGEX, " ").trim()
        }
    }

    fun matchesWordAgnostic(targetNormalized: String, queryNormalized: String): Boolean {
        if (queryNormalized.isBlank()) return true
        val queryTokens = queryNormalized.split(SPLIT_REGEX).filter { it.isNotBlank() }
        if (queryTokens.isEmpty()) return true
        return queryTokens.all { token -> targetNormalized.contains(token) }
    }

    fun cleanTitleForSearch(rawTitle: String): String {
        if (rawTitle.isBlank()) return ""
        return cleanTitleCache.getOrPut(rawTitle) {
            var title = rawTitle.trim()
            title = title.replace(PREFIX_REGEX, "")
            title = title.replace(ES_REGEX, "")
            title = title.replace(DASH_YEAR_REGEX, "")
            title = title.replace(PAREN_YEAR_REGEX, "")
            title = title.replace(FORMAT_TAGS_REGEX, "")
            normalizeText(title)
        }
    }

    fun extractYear(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = YEAR_REGEX.find(raw)
        return match?.value
    }

    fun filterAndMatchMovies(
        allMovies: List<VodMovie>,
        query: String,
        actorResults: List<TmdbActorSearchResult>,
        persistentIndex: Map<String, Set<String>>,
        repository: DataRepository? = null
    ): List<MovieMatchResult> {
        if (query.isBlank()) {
            return allMovies.map { MovieMatchResult(it, isTitleMatch = true) }
        }

        val normQuery = normalizeText(query)
        val titleMatches = mutableListOf<MovieMatchResult>()
        val actorMatches = mutableListOf<MovieMatchResult>()

        for (movie in allMovies) {
            val normMovieTitle = cleanTitleForSearch(movie.name)
            val rawNormMovieTitle = normalizeText(movie.name)
            val isTitleMatch = matchesWordAgnostic(normMovieTitle, normQuery) ||
                    matchesWordAgnostic(rawNormMovieTitle, normQuery) ||
                    movie.name.contains(query, ignoreCase = true)

            if (isTitleMatch) {
                titleMatches.add(MovieMatchResult(movie, isTitleMatch = true))
                continue
            }

            val localCastNames = movie.cast.map { it.name } + (persistentIndex[movie.id] ?: emptySet())
            val matchedLocalActor = localCastNames.firstOrNull { actorName ->
                val normActor = normalizeText(actorName)
                matchesWordAgnostic(normActor, normQuery) || normActor.contains(normQuery)
            }

            if (matchedLocalActor != null) {
                actorMatches.add(MovieMatchResult(movie, isTitleMatch = false, matchedActorName = matchedLocalActor))
                continue
            }

            var tmdbMatchedActorName: String? = null
            var matchedCreditTmdbId: Long? = null

            val movieYear = extractYear(movie.name) ?: extractYear(movie.releaseDate)

            for (actorRes in actorResults) {
                val matchingCredit = actorRes.movieCredits.firstOrNull { credit ->
                    val isTmdbIdMatch = movie.tmdbId != null && movie.tmdbId > 0 && movie.tmdbId == credit.tmdbId

                    val cleanCreditTitle = cleanTitleForSearch(credit.title)
                    val isTitleSimilarity = matchesWordAgnostic(normMovieTitle, cleanCreditTitle) ||
                            matchesWordAgnostic(cleanCreditTitle, normMovieTitle)

                    val isYearMatch = if (movieYear != null && credit.releaseYear != null) {
                        movieYear == credit.releaseYear
                    } else true

                    isTmdbIdMatch || (isTitleSimilarity && isYearMatch)
                }

                if (matchingCredit != null) {
                    tmdbMatchedActorName = actorRes.actorName
                    matchedCreditTmdbId = matchingCredit.tmdbId
                    break
                }
            }

            if (tmdbMatchedActorName != null) {
                repository?.saveCastForTitle(movie.id, setOf(tmdbMatchedActorName), matchedCreditTmdbId)
                actorMatches.add(MovieMatchResult(movie, isTitleMatch = false, matchedActorName = tmdbMatchedActorName))
            }
        }

        return titleMatches + actorMatches
    }

    fun filterAndMatchSeries(
        allSeries: List<Series>,
        query: String,
        actorResults: List<TmdbActorSearchResult>,
        persistentIndex: Map<String, Set<String>>,
        repository: DataRepository? = null
    ): List<SeriesMatchResult> {
        if (query.isBlank()) {
            return allSeries.map { SeriesMatchResult(it, isTitleMatch = true) }
        }

        val normQuery = normalizeText(query)
        val titleMatches = mutableListOf<SeriesMatchResult>()
        val actorMatches = mutableListOf<SeriesMatchResult>()

        for (series in allSeries) {
            val normSeriesTitle = cleanTitleForSearch(series.name)
            val rawNormSeriesTitle = normalizeText(series.name)
            val isTitleMatch = matchesWordAgnostic(normSeriesTitle, normQuery) ||
                    matchesWordAgnostic(rawNormSeriesTitle, normQuery) ||
                    series.name.contains(query, ignoreCase = true)

            if (isTitleMatch) {
                titleMatches.add(SeriesMatchResult(series, isTitleMatch = true))
                continue
            }

            val localCastNames = series.cast.map { it.name } + (persistentIndex[series.id] ?: emptySet())
            val matchedLocalActor = localCastNames.firstOrNull { actorName ->
                val normActor = normalizeText(actorName)
                matchesWordAgnostic(normActor, normQuery) || normActor.contains(normQuery)
            }

            if (matchedLocalActor != null) {
                actorMatches.add(SeriesMatchResult(series, isTitleMatch = false, matchedActorName = matchedLocalActor))
                continue
            }

            var tmdbMatchedActorName: String? = null
            var matchedCreditTmdbId: Long? = null

            val seriesYear = extractYear(series.name) ?: extractYear(series.releaseDate)

            for (actorRes in actorResults) {
                val matchingCredit = actorRes.tvCredits.firstOrNull { credit ->
                    val isTmdbIdMatch = series.tmdbId != null && series.tmdbId > 0 && series.tmdbId == credit.tmdbId

                    val cleanCreditTitle = cleanTitleForSearch(credit.title)
                    val isTitleSimilarity = matchesWordAgnostic(normSeriesTitle, cleanCreditTitle) ||
                            matchesWordAgnostic(cleanCreditTitle, normSeriesTitle)

                    val isYearMatch = if (seriesYear != null && credit.releaseYear != null) {
                        seriesYear == credit.releaseYear
                    } else true

                    isTmdbIdMatch || (isTitleSimilarity && isYearMatch)
                }

                if (matchingCredit != null) {
                    tmdbMatchedActorName = actorRes.actorName
                    matchedCreditTmdbId = matchingCredit.tmdbId
                    break
                }
            }

            if (tmdbMatchedActorName != null) {
                repository?.saveCastForTitle(series.id, setOf(tmdbMatchedActorName), matchedCreditTmdbId)
                actorMatches.add(SeriesMatchResult(series, isTitleMatch = false, matchedActorName = tmdbMatchedActorName))
            }
        }

        return titleMatches + actorMatches
    }
}
