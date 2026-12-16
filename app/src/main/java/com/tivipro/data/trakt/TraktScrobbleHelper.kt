package com.tivipro.data.trakt

import android.content.Context
import android.util.Log
import com.tivipro.model.Episode
import com.tivipro.model.VodMovie
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object TraktScrobbleHelper {

    private val repository by lazy { TraktRepository() }

    private suspend fun resolveMovie(movie: VodMovie): TraktMovie {
        val tmdbId = movie.tmdbId ?: com.tivipro.data.network.TmdbHelper.fetchTmdbMovieDetail(movie.name)?.tmdbId
        val ids = if (tmdbId != null && tmdbId > 0) TraktIds(tmdb = tmdbId) else null
        return TraktMovie(
            title = cleanTitle(movie.name),
            year = extractYear(movie.releaseDate, movie.name),
            ids = ids
        )
    }

    private suspend fun resolveShow(seriesTitle: String): TraktShow {
        val tmdbId = com.tivipro.data.network.TmdbHelper.fetchTmdbSeriesDetail(seriesTitle)?.tmdbId
        val ids = if (tmdbId != null && tmdbId > 0) TraktIds(tmdb = tmdbId) else null
        return TraktShow(
            title = cleanTitle(seriesTitle),
            year = extractYear(null, seriesTitle),
            ids = ids
        )
    }

    fun scrobbleMovieStart(context: Context, movie: VodMovie, currentPositionMs: Long, durationMs: Long) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return
        val progressPercent = calculateProgressPercent(currentPositionMs, durationMs)

        CoroutineScope(Dispatchers.IO).launch {
            val traktMovie = resolveMovie(movie)
            val payload = TraktScrobblePayload(
                movie = traktMovie,
                progress = progressPercent
            )
            val result = repository.scrobbleStart(payload)
            Log.d("TraktSync", "scrobbleMovieStart result: $result")
        }
    }

    fun scrobbleMoviePause(context: Context, movie: VodMovie, currentPositionMs: Long, durationMs: Long) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return
        val progressPercent = calculateProgressPercent(currentPositionMs, durationMs)

        CoroutineScope(Dispatchers.IO).launch {
            val traktMovie = resolveMovie(movie)
            val payload = TraktScrobblePayload(
                movie = traktMovie,
                progress = progressPercent
            )
            val result = repository.scrobblePause(payload)
            Log.d("TraktSync", "scrobbleMoviePause result: $result")
        }
    }

    fun scrobbleMovieStop(context: Context, movie: VodMovie, currentPositionMs: Long, durationMs: Long) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return
        val progressPercent = calculateProgressPercent(currentPositionMs, durationMs)

        CoroutineScope(Dispatchers.IO).launch {
            val traktMovie = resolveMovie(movie)
            val payload = TraktScrobblePayload(
                movie = traktMovie,
                progress = progressPercent
            )
            val result = repository.scrobbleStop(payload)
            Log.d("TraktSync", "scrobbleMovieStop result: $result")
            if (progressPercent >= 80f) {
                markMovieWatchedInTrakt(context, movie)
            }
        }
    }

    fun markMovieWatchedInTrakt(context: Context, movie: VodMovie) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return

        CoroutineScope(Dispatchers.IO).launch {
            val traktMovie = resolveMovie(movie)
            val payload = TraktSyncPayload(
                movies = listOf(traktMovie)
            )
            val result = repository.addToHistory(payload)
            Log.d("TraktSync", "markMovieWatchedInTrakt result: $result")
        }
    }

    fun scrobbleEpisodeStart(context: Context, seriesTitle: String, episode: Episode, currentPositionMs: Long, durationMs: Long) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return
        val progressPercent = calculateProgressPercent(currentPositionMs, durationMs)

        CoroutineScope(Dispatchers.IO).launch {
            val traktShow = resolveShow(seriesTitle)
            val payload = TraktScrobblePayload(
                show = traktShow,
                episode = TraktEpisode(
                    season = episode.seasonNum,
                    number = episode.episodeNum,
                    title = episode.title
                ),
                progress = progressPercent
            )
            val result = repository.scrobbleStart(payload)
            Log.d("TraktSync", "scrobbleEpisodeStart result: $result")
        }
    }

    fun scrobbleEpisodePause(context: Context, seriesTitle: String, episode: Episode, currentPositionMs: Long, durationMs: Long) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return
        val progressPercent = calculateProgressPercent(currentPositionMs, durationMs)

        CoroutineScope(Dispatchers.IO).launch {
            val traktShow = resolveShow(seriesTitle)
            val payload = TraktScrobblePayload(
                show = traktShow,
                episode = TraktEpisode(
                    season = episode.seasonNum,
                    number = episode.episodeNum,
                    title = episode.title
                ),
                progress = progressPercent
            )
            val result = repository.scrobblePause(payload)
            Log.d("TraktSync", "scrobbleEpisodePause result: $result")
        }
    }

    fun scrobbleEpisodeStop(context: Context, seriesTitle: String, episode: Episode, currentPositionMs: Long, durationMs: Long) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return
        val progressPercent = calculateProgressPercent(currentPositionMs, durationMs)

        CoroutineScope(Dispatchers.IO).launch {
            val traktShow = resolveShow(seriesTitle)
            val payload = TraktScrobblePayload(
                show = traktShow,
                episode = TraktEpisode(
                    season = episode.seasonNum,
                    number = episode.episodeNum,
                    title = episode.title
                ),
                progress = progressPercent
            )
            val result = repository.scrobbleStop(payload)
            Log.d("TraktSync", "scrobbleEpisodeStop result: $result")
            if (progressPercent >= 80f) {
                markEpisodeWatchedInTrakt(context, seriesTitle, episode)
            }
        }
    }

    fun markEpisodeWatchedInTrakt(context: Context, seriesTitle: String, episode: Episode) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return

        CoroutineScope(Dispatchers.IO).launch {
            val baseShow = resolveShow(seriesTitle)
            val showWithEpisode = baseShow.copy(
                seasons = listOf(
                    TraktSyncSeason(
                        number = episode.seasonNum,
                        episodes = listOf(TraktSyncEpisode(number = episode.episodeNum))
                    )
                )
            )
            val payload = TraktSyncPayload(shows = listOf(showWithEpisode))
            val result = repository.addToHistory(payload)
            Log.d("TraktSync", "markEpisodeWatchedInTrakt result: $result")
        }
    }

    fun markSeriesWatchedInTrakt(context: Context, seriesTitle: String, episodes: List<Episode>) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn() || episodes.isEmpty()) return

        CoroutineScope(Dispatchers.IO).launch {
            val baseShow = resolveShow(seriesTitle)
            val seasonGroups = episodes.groupBy { it.seasonNum }
            val traktSeasons = seasonGroups.map { (seasonNum, eps) ->
                TraktSyncSeason(
                    number = seasonNum,
                    episodes = eps.map { ep -> TraktSyncEpisode(number = ep.episodeNum) }
                )
            }
            val showWithSeasons = baseShow.copy(seasons = traktSeasons)
            val payload = TraktSyncPayload(shows = listOf(showWithSeasons))
            val result = repository.addToHistory(payload)
            Log.d("TraktSync", "markSeriesWatchedInTrakt result: $result")
        }
    }

    suspend fun fetchAllWatchedMovies(repo: TraktRepository = repository): TraktResult<List<TraktWatchedMovie>> {
        val all = mutableListOf<TraktWatchedMovie>()
        var page = 1
        val limit = 100
        while (true) {
            val res = repo.getWatchedMovies(page = page, limit = limit)
            when (res) {
                is TraktResult.Success -> {
                    val list = res.data
                    if (list.isEmpty()) break
                    all.addAll(list)
                    if (list.size < limit) break
                    page++
                }
                is TraktResult.Error -> return res
                is TraktResult.SessionExpired -> return res
                is TraktResult.LimitExceeded -> return res
                is TraktResult.VipRequired -> return res
                is TraktResult.RateLimitExceeded -> return TraktResult.Error(message = "Rate limit exceeded")
            }
        }
        return TraktResult.Success(all)
    }

    suspend fun fetchAllWatchedShows(repo: TraktRepository = repository): TraktResult<List<TraktWatchedShow>> {
        val all = mutableListOf<TraktWatchedShow>()
        var page = 1
        val limit = 100
        while (true) {
            val res = repo.getWatchedShows(page = page, limit = limit)
            when (res) {
                is TraktResult.Success -> {
                    val list = res.data
                    if (list.isEmpty()) break
                    all.addAll(list)
                    if (list.size < limit) break
                    page++
                }
                is TraktResult.Error -> return res
                is TraktResult.SessionExpired -> return res
                is TraktResult.LimitExceeded -> return res
                is TraktResult.VipRequired -> return res
                is TraktResult.RateLimitExceeded -> return TraktResult.Error(message = "Rate limit exceeded")
            }
        }
        return TraktResult.Success(all)
    }

    suspend fun syncTraktHistoryToApp(
        context: Context,
        dataRepo: com.tivipro.data.repository.DataRepository,
        force: Boolean = false,
        traktRepo: TraktRepository = repository
    ) {
        val authManager = TraktAuthManager(context)
        if (!authManager.isLoggedIn()) return

        withContext(Dispatchers.IO) {
            try {
                val prefs = context.getSharedPreferences("tivipro_trakt_sync_prefs", Context.MODE_PRIVATE)

                // 1. Check /sync/last_activities before full download if not forced
                if (!force) {
                    val lastActResult = traktRepo.getLastActivities()
                    if (lastActResult is TraktResult.Success) {
                        val activities = lastActResult.data
                        val movieWatchedAt = activities.movies?.watchedAt
                        val episodeWatchedAt = activities.episodes?.watchedAt

                        val savedMovieAt = prefs.getString("trakt_last_movies_watched_at", null)
                        val savedEpisodeAt = prefs.getString("trakt_last_episodes_watched_at", null)

                        if (savedMovieAt != null && savedEpisodeAt != null &&
                            savedMovieAt == movieWatchedAt && savedEpisodeAt == episodeWatchedAt &&
                            dataRepo.getTraktWatchedSet().isNotEmpty()
                        ) {
                            Log.d("TraktSync", "Trakt last_activities unchanged ($movieWatchedAt / $episodeWatchedAt). Skipping full sync.")
                            return@withContext
                        }

                        // Save latest timestamps
                        prefs.edit()
                            .putString("trakt_last_movies_watched_at", movieWatchedAt)
                            .putString("trakt_last_episodes_watched_at", episodeWatchedAt)
                            .apply()
                    }
                }

                val newTraktSet = mutableSetOf<String>()

                // 2. Download Watched Movies with Pagination
                val moviesRes = fetchAllWatchedMovies(traktRepo)
                if (moviesRes !is TraktResult.Success) {
                    Log.e("TraktSync", "Error fetching movies from Trakt. Aborting sync without modifying set.")
                    return@withContext
                }
                val watchedMovies = moviesRes.data
                for (item in watchedMovies) {
                    val tmdbId = item.movie?.ids?.tmdb
                    if (tmdbId != null && tmdbId > 0) {
                        newTraktSet.add("movie:$tmdbId")
                    }
                    val traktTitle = item.movie?.title?.let { cleanTitle(it) }
                    if (!traktTitle.isNullOrBlank()) {
                        newTraktSet.add("movie_title:${traktTitle.lowercase()}")
                    }
                }

                // 3. Download Watched Shows/Episodes with Pagination
                val showsRes = fetchAllWatchedShows(traktRepo)
                if (showsRes !is TraktResult.Success) {
                    Log.e("TraktSync", "Error fetching shows from Trakt. Aborting sync without modifying set.")
                    return@withContext
                }
                val watchedShows = showsRes.data
                for (item in watchedShows) {
                    val showTmdbId = item.show?.ids?.tmdb
                    val showTitle = item.show?.title?.let { cleanTitle(it) }

                    if (showTmdbId != null && showTmdbId > 0) {
                        newTraktSet.add("show:$showTmdbId")
                    }
                    if (!showTitle.isNullOrBlank()) {
                        newTraktSet.add("show_title:${showTitle.lowercase()}")
                    }

                    for (season in item.seasons ?: emptyList()) {
                        for (episode in season.episodes ?: emptyList()) {
                            if (showTmdbId != null && showTmdbId > 0) {
                                newTraktSet.add("episode:$showTmdbId:${season.number}:${episode.number}")
                            }
                            if (!showTitle.isNullOrBlank()) {
                                newTraktSet.add("episode_title:${showTitle.lowercase()}:${season.number}:${episode.number}")
                            }
                        }
                    }
                }

                // 4. FULL REPLACEMENT of Trakt Watched Set
                dataRepo.updateTraktWatchedSet(newTraktSet)
                Log.d("TraktSync", "Trakt sync completed successfully. Total keys in trakt_watched_set: ${newTraktSet.size}")

            } catch (e: Exception) {
                Log.e("TraktSync", "Error in syncTraktHistoryToApp: ${e.message}")
            }
        }
    }

    private fun calculateProgressPercent(positionMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 0f
        val pct = (positionMs.toFloat() / durationMs.toFloat()) * 100f
        return pct.coerceIn(0f, 100f)
    }

    private fun extractYear(releaseDate: String?, title: String): Int? {
        if (!releaseDate.isNullOrBlank()) {
            val y = releaseDate.trim().take(4).toIntOrNull()
            if (y != null && y in 1900..2099) return y
        }
        val match = Regex("""\b((?:19|20)\d{2})\b""").find(title)
        return match?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun isTitleMatch(rawLocalName: String, traktTitle: String): Boolean {
        val localClean = cleanTitle(rawLocalName).lowercase()
        val traktClean = cleanTitle(traktTitle).lowercase()
        if (localClean.isBlank() || traktClean.isBlank()) return false

        if (localClean == traktClean) return true
        if (localClean.contains(traktClean) || traktClean.contains(localClean)) return true

        val localWords = localClean.split(Regex("""\W+""")).filter { it.length > 2 }
        val traktWords = traktClean.split(Regex("""\W+""")).filter { it.length > 2 }
        if (localWords.isNotEmpty() && traktWords.isNotEmpty()) {
            val commonCount = localWords.intersect(traktWords.toSet()).size
            if (commonCount >= (traktWords.size.coerceAtMost(localWords.size))) {
                return true
            }
        }
        return false
    }

    private fun cleanTitle(rawTitle: String): String {
        var t = rawTitle.trim()
        t = t.replace(Regex("""\[.*?]"""), " ")
        t = t.replace(Regex("""\((?:\d{4}|4K|2K|HD|FHD|UHD|1080p|720p|Castellano|ES|ESP|Multi|Dual|Latino|Sub|Subtitulado)\)""", RegexOption.IGNORE_CASE), " ")
        t = t.replace(Regex("""(?i)^(?:es|esp|spa|lat|dual|multi|4k|fhd|hd|sd|uhd|cine|cinema|vip|3d|\d{2,3})\s*[:|\-–—]\s*"""), "")
        t = t.replace(Regex("""\b(?:19|20)\d{2}\b"""), " ")
        t = t.replace(Regex("""(?i)\b(4k|fhd|hd|sd|uhd|hdr|1080p|720p|castellano|español|latino|dual|multi|subtitulado|sub|x264|x265|hevc|mkv|avi|mp4)\b"""), " ")
        t = t.replace(Regex("""^[\s\-–—:]+|[\s\-–—:]+$"""), "")
        return t.replace(Regex("""\s+"""), " ").trim()
    }
}
