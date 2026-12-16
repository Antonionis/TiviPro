package com.tivipro.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tivipro.data.repository.DataRepository
import com.tivipro.model.Category
import com.tivipro.model.Episode
import com.tivipro.model.Series
import com.tivipro.model.VodMovie
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VodUiState(
    val vodCategories: List<Category> = emptyList(),
    val selectedVodCategory: Category? = null,
    val isMovieFavoritesSelected: Boolean = false,
    val vodMovies: List<VodMovie> = emptyList(),
    val selectedMovie: VodMovie? = null,
    val seriesCategories: List<Category> = emptyList(),
    val selectedSeriesCategory: Category? = null,
    val isSeriesFavoritesSelected: Boolean = false,
    val isContinueWatchingSelected: Boolean = false,
    val seriesList: List<Series> = emptyList(),
    val selectedSeries: Series? = null,
    val selectedSeasonNum: Int = 1,
    val seriesEpisodes: List<Episode> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = false
)

class VodViewModel(
    val repository: DataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VodUiState())
    val uiState: StateFlow<VodUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val vodCats = repository.getVodCategories()
                val vodMovies = if (_uiState.value.isMovieFavoritesSelected) {
                    repository.getFavoriteMovies()
                } else {
                    repository.getVodMovies(_uiState.value.selectedVodCategory?.id)
                }
                val serCats = repository.getSeriesCategories()
                val series = if (_uiState.value.isSeriesFavoritesSelected) {
                    repository.getFavoriteSeries()
                } else {
                    repository.getSeriesList(_uiState.value.selectedSeriesCategory?.id)
                }

                _uiState.value = _uiState.value.copy(
                    vodCategories = vodCats,
                    vodMovies = vodMovies,
                    seriesCategories = serCats,
                    seriesList = series,
                    isLoading = false
                )

                // Background Sync Watched History from Trakt.tv -> App
                viewModelScope.launch {
                    com.tivipro.data.trakt.TraktScrobbleHelper.syncTraktHistoryToApp(
                        context = com.tivipro.TiviProApplication.instance,
                        dataRepo = repository
                    )
                }
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectVodCategory(category: Category?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(selectedVodCategory = category, isMovieFavoritesSelected = false, isLoading = true)
            try {
                val movies = repository.getVodMovies(category?.id)
                _uiState.value = _uiState.value.copy(vodMovies = movies, isLoading = false)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectMovieFavorites() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(selectedVodCategory = null, isMovieFavoritesSelected = true, isLoading = true)
            try {
                val favs = repository.getFavoriteMovies()
                _uiState.value = _uiState.value.copy(vodMovies = favs, isLoading = false)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectMovie(movie: VodMovie?) {
        _uiState.value = _uiState.value.copy(selectedMovie = movie)
        if (movie != null) {
            viewModelScope.launch {
                val enriched = com.tivipro.data.network.TmdbHelper.enrichMovie(movie)
                _uiState.value = _uiState.value.copy(
                    selectedMovie = enriched,
                    vodMovies = _uiState.value.vodMovies.map { if (it.id == enriched.id) enriched else it }
                )
            }
        }
    }

    fun toggleMovieFavorite(movieId: String) {
        repository.toggleFavoriteMovie(movieId)
        viewModelScope.launch {
            try {
                val updated = repository.getVodMovies(_uiState.value.selectedVodCategory?.id)
                val currentSelected = _uiState.value.selectedMovie
                _uiState.value = _uiState.value.copy(
                    vodMovies = updated,
                    selectedMovie = if (currentSelected?.id == movieId) {
                        currentSelected.copy(isFavorite = !currentSelected.isFavorite)
                    } else currentSelected
                )
            } catch (_: Exception) {}
        }
    }

    fun selectSeriesCategory(category: Category?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(selectedSeriesCategory = category, isSeriesFavoritesSelected = false, isContinueWatchingSelected = false, isLoading = true)
            try {
                val series = repository.getSeriesList(category?.id)
                _uiState.value = _uiState.value.copy(seriesList = series, isLoading = false)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectSeriesFavorites() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(selectedSeriesCategory = null, isSeriesFavoritesSelected = true, isContinueWatchingSelected = false, isLoading = true)
            try {
                val favs = repository.getFavoriteSeries()
                _uiState.value = _uiState.value.copy(seriesList = favs, isLoading = false)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectContinueWatchingSeries() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(selectedSeriesCategory = null, isSeriesFavoritesSelected = false, isContinueWatchingSelected = true, isLoading = true)
            try {
                val allSeries = repository.getSeriesList(null)
                val filtered = allSeries.filter { s ->
                    val eps = repository.getSeriesEpisodes(s.id)
                    repository.isSeriesStartedAndUnfinished(s.id, eps)
                }
                _uiState.value = _uiState.value.copy(seriesList = filtered, isLoading = false)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun markMovieWatched(movie: VodMovie) {
        repository.markWatched(movie.id)
        com.tivipro.data.trakt.TraktScrobbleHelper.markMovieWatchedInTrakt(
            context = com.tivipro.TiviProApplication.instance,
            movie = movie
        )
    }

    fun markEpisodeWatched(seriesId: String, episode: Episode, seriesTitle: String = "") {
        repository.markEpisodeWatched(seriesId, episode.id)
        com.tivipro.data.trakt.TraktScrobbleHelper.markEpisodeWatchedInTrakt(
            context = com.tivipro.TiviProApplication.instance,
            seriesTitle = seriesTitle.ifBlank { _uiState.value.selectedSeries?.name ?: "Serie" },
            episode = episode
        )
    }

    fun getNextUnwatchedEpisode(seriesId: String, episodes: List<Episode>): Episode? {
        return repository.getNextUnwatchedEpisode(seriesId, episodes)
    }

    fun isMovieWatched(movie: VodMovie): Boolean {
        return repository.isMovieWatched(movie)
    }

    fun isMovieWatched(movieId: String): Boolean {
        return repository.isWatched(movieId)
    }

    fun isSeriesWatched(seriesId: String): Boolean {
        return repository.isWatched(seriesId)
    }

    fun isEpisodeWatched(episodeId: String): Boolean {
        return repository.isWatched(episodeId)
    }

    fun getMovieWatchStatus(movie: VodMovie): com.tivipro.data.repository.WatchStatus {
        return repository.getMovieWatchStatus(movie)
    }

    fun getMovieWatchStatus(movieId: String): com.tivipro.data.repository.WatchStatus {
        return repository.getMovieWatchStatus(movieId)
    }

    fun getSeriesWatchStatus(series: Series, episodes: List<Episode>): com.tivipro.data.repository.WatchStatus {
        return repository.getSeriesWatchStatus(series, episodes)
    }

    fun getSeriesWatchStatus(seriesId: String, episodes: List<Episode>): com.tivipro.data.repository.WatchStatus {
        return repository.getSeriesWatchStatus(seriesId, episodes)
    }

    fun getEpisodeWatchStatus(episodeId: String): com.tivipro.data.repository.WatchStatus {
        return repository.getEpisodeWatchStatus(episodeId)
    }

    fun selectSeries(series: Series?) {
        viewModelScope.launch {
            if (series == null) {
                _uiState.value = _uiState.value.copy(selectedSeries = null, seriesEpisodes = emptyList())
                return@launch
            }
            _uiState.value = _uiState.value.copy(selectedSeries = series, isLoading = true)
            try {
                // Fetch episodes first so they are never blocked by external TMDB enrichment
                val episodes = repository.getSeriesEpisodes(series.id)
                val seasonNums = episodes.map { it.seasonNum }.distinct().sorted()
                val seasonInfos = seasonNums.map { num -> com.tivipro.model.SeasonInfo(seasonNumber = num) }
                val initialSeason = seasonNums.firstOrNull() ?: 1

                val enriched = runCatching { com.tivipro.data.network.TmdbHelper.enrichSeries(series) }.getOrDefault(series)
                val updatedSeries = enriched.copy(seasons = if (seasonInfos.isNotEmpty()) seasonInfos else enriched.seasons)

                _uiState.value = _uiState.value.copy(
                    selectedSeries = updatedSeries,
                    selectedSeasonNum = initialSeason,
                    seriesEpisodes = episodes,
                    seriesList = _uiState.value.seriesList.map { if (it.id == updatedSeries.id) updatedSeries else it },
                    isLoading = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectSeason(seasonNum: Int) {
        _uiState.value = _uiState.value.copy(selectedSeasonNum = seasonNum)
    }

    fun toggleSeriesFavorite(seriesId: String) {
        repository.toggleFavoriteSeries(seriesId)
        viewModelScope.launch {
            try {
                val updated = repository.getSeriesList(_uiState.value.selectedSeriesCategory?.id)
                val currentSelected = _uiState.value.selectedSeries
                _uiState.value = _uiState.value.copy(
                    seriesList = updated,
                    selectedSeries = if (currentSelected?.id == seriesId) {
                        currentSelected.copy(isFavorite = !currentSelected.isFavorite)
                    } else currentSelected
                )
            } catch (_: Exception) {}
        }
    }
}
