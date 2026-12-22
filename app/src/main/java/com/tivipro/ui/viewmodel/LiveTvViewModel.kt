package com.tivipro.ui.viewmodel

import android.content.Context
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.tivipro.data.repository.DataRepository
import com.tivipro.model.Category
import com.tivipro.model.EpgProgram
import com.tivipro.model.LiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LiveTvUiState(
    val categories: List<Category> = emptyList(),
    val selectedCategory: Category? = null,
    val isFavoritesSelected: Boolean = false,
    val isCatchupSelected: Boolean = false,
    val channels: List<LiveChannel> = emptyList(),
    val selectedChannel: LiveChannel? = null,
    val epgPrograms: List<EpgProgram> = emptyList(),
    val isLoading: Boolean = false
)

class LiveTvViewModel(
    val repository: DataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveTvUiState())
    val uiState: StateFlow<LiveTvUiState> = _uiState.asStateFlow()

    private var _liveTvPlayer: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    fun getOrCreatePlayer(context: Context): ExoPlayer {
        val player = _liveTvPlayer
        if (player != null) {
            try {
                if (player.applicationLooper.thread.isAlive) {
                    return player
                }
            } catch (_: Exception) {}
        }
        val playerOkHttpClient = repository.getPlayerOkHttpClient()
        val okHttpDataSourceFactory = OkHttpDataSource.Factory(playerOkHttpClient)
            .setUserAgent("VLC/3.0.18 LibVLC/3.0.18")
        val mediaSourceFactory = DefaultMediaSourceFactory(okHttpDataSourceFactory)

        val newPlayer = ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                volume = 1.0f
                playWhenReady = true
            }
        _liveTvPlayer = newPlayer
        return newPlayer
    }

    fun releasePlayer() {
        _liveTvPlayer?.let { player ->
            try {
                player.stop()
                player.clearMediaItems()
                player.release()
            } catch (_: Exception) {}
        }
        _liveTvPlayer = null
    }

    override fun onCleared() {
        super.onCleared()
        releasePlayer()
    }

    init {
        loadData()
        observeEpgSourceMode()
    }

    private fun observeEpgSourceMode() {
        viewModelScope.launch {
            repository.epgSourceMode.collect {
                refreshEpgData()
            }
        }
    }

    fun refreshEpgData() {
        viewModelScope.launch {
            val activeChannel = _uiState.value.selectedChannel
            if (activeChannel != null) {
                try {
                    val epg = repository.getEpgForChannel(activeChannel.id, activeChannel.epgId)
                    _uiState.value = _uiState.value.copy(epgPrograms = epg)
                } catch (_: Exception) {}
            }
        }
    }

    fun loadData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val cats = repository.getLiveCategories()
                val channels = if (_uiState.value.isCatchupSelected) {
                    repository.getCatchupChannels()
                } else if (_uiState.value.isFavoritesSelected) {
                    repository.getFavoriteChannels()
                } else {
                    repository.getLiveChannels(_uiState.value.selectedCategory?.id)
                }
                val currentSelected = _uiState.value.selectedChannel
                val activeChannel = if (currentSelected != null && channels.any { it.id == currentSelected.id }) {
                    currentSelected
                } else {
                    channels.firstOrNull()
                }
                val epg = if (activeChannel != null) {
                    repository.getEpgForChannel(activeChannel.id, activeChannel.epgId)
                } else emptyList()

                _uiState.value = _uiState.value.copy(
                    categories = cats,
                    channels = channels,
                    selectedChannel = activeChannel,
                    epgPrograms = epg,
                    isLoading = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectCategory(category: Category?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                selectedCategory = category,
                isFavoritesSelected = false,
                isCatchupSelected = false,
                isLoading = true
            )
            try {
                val channels = repository.getLiveChannels(category?.id)
                val firstChannel = channels.firstOrNull()
                val epg = if (firstChannel != null) {
                    repository.getEpgForChannel(firstChannel.id, firstChannel.epgId)
                } else emptyList()

                _uiState.value = _uiState.value.copy(
                    channels = channels,
                    selectedChannel = firstChannel,
                    epgPrograms = epg,
                    isLoading = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectFavorites() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                selectedCategory = null,
                isFavoritesSelected = true,
                isCatchupSelected = false,
                isLoading = true
            )
            try {
                val favs = repository.getFavoriteChannels()
                val firstChannel = favs.firstOrNull()
                val epg = if (firstChannel != null) {
                    repository.getEpgForChannel(firstChannel.id, firstChannel.epgId)
                } else emptyList()

                _uiState.value = _uiState.value.copy(
                    channels = favs,
                    selectedChannel = firstChannel,
                    epgPrograms = epg,
                    isLoading = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectCatchup() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                selectedCategory = null,
                isFavoritesSelected = false,
                isCatchupSelected = true,
                isLoading = true
            )
            try {
                val catchupChs = repository.getCatchupChannels()
                val firstChannel = catchupChs.firstOrNull()
                val epg = if (firstChannel != null) {
                    repository.getEpgForChannel(firstChannel.id, firstChannel.epgId)
                } else emptyList()

                _uiState.value = _uiState.value.copy(
                    channels = catchupChs,
                    selectedChannel = firstChannel,
                    epgPrograms = epg,
                    isLoading = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun selectChannel(channel: LiveChannel) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(selectedChannel = channel)
            try {
                val epg = repository.getEpgForChannel(channel.id, channel.epgId)
                _uiState.value = _uiState.value.copy(epgPrograms = epg)
            } catch (_: Exception) {}
        }
    }

    fun toggleFavorite(channelId: String) {
        repository.toggleFavoriteChannel(channelId)
        viewModelScope.launch {
            try {
                val updatedChannels = if (_uiState.value.isCatchupSelected) {
                    repository.getCatchupChannels()
                } else if (_uiState.value.isFavoritesSelected) {
                    repository.getFavoriteChannels()
                } else {
                    repository.getLiveChannels(_uiState.value.selectedCategory?.id)
                }
                _uiState.value = _uiState.value.copy(channels = updatedChannels)
            } catch (_: Exception) {}
        }
    }
}
