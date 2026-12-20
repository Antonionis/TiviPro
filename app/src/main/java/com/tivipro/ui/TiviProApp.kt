package com.tivipro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tivipro.data.network.UpdateInfo
import com.tivipro.data.network.UpdateManager
import com.tivipro.ui.components.UpdateDialog
import com.tivipro.data.repository.DataRepositoryImpl
import com.tivipro.ui.screens.CatchupScreen
import com.tivipro.ui.screens.DashboardScreen
import com.tivipro.ui.screens.LiveTvScreen
import com.tivipro.ui.screens.LoginScreen
import com.tivipro.ui.screens.MoviesScreen
import com.tivipro.ui.screens.SeriesScreen
import com.tivipro.ui.screens.SettingsScreen
import com.tivipro.ui.screens.SportsScreen
import com.tivipro.ui.theme.DarkBackground
import com.tivipro.ui.theme.TiviProTheme
import com.tivipro.ui.viewmodel.AppScreen
import com.tivipro.ui.viewmodel.AuthViewModel
import com.tivipro.ui.viewmodel.LiveTvViewModel
import com.tivipro.ui.viewmodel.MainViewModel
import com.tivipro.ui.viewmodel.SportsViewModel
import com.tivipro.ui.viewmodel.VodViewModel

@Composable
fun TiviProApp(
    modifier: Modifier = Modifier
) {
    TiviProTheme {
        val context = LocalContext.current.applicationContext
        // Shared single repository instance
        val repository = remember(context) { DataRepositoryImpl.getInstance(context) }

        val mainViewModel: MainViewModel = viewModel { MainViewModel(repository) }
        val authViewModel: AuthViewModel = viewModel { AuthViewModel(repository) }
        val liveTvViewModel: LiveTvViewModel = viewModel { LiveTvViewModel(repository) }
        val vodViewModel: VodViewModel = viewModel { VodViewModel(repository) }
        val sportsViewModel: SportsViewModel = viewModel { SportsViewModel(repository) }

        val isLoggedIn by mainViewModel.isLoggedIn.collectAsState()
        val currentScreen by mainViewModel.currentScreen.collectAsState()
        val activePlaybackTarget by mainViewModel.activePlaybackTarget.collectAsState()

        // Check for App Updates on Startup
        val activityContext = LocalContext.current
        var pendingUpdateInfo by remember { androidx.compose.runtime.mutableStateOf<UpdateInfo?>(null) }

        LaunchedEffect(Unit) {
            try {
                val updateInfo = UpdateManager.checkForUpdate(activityContext)
                if (updateInfo.isUpdateAvailable) {
                    pendingUpdateInfo = updateInfo
                }
            } catch (_: Exception) {}
        }

        // Obligatorily refresh channel list & server data on app launch when logged in
        LaunchedEffect(isLoggedIn) {
            if (isLoggedIn) {
                mainViewModel.navigateTo(AppScreen.DASHBOARD)
                mainViewModel.reloadPlaylist {
                    liveTvViewModel.loadData()
                    vodViewModel.loadData()
                    sportsViewModel.loadSportsEvents()
                }
                if (com.tivipro.data.network.TelegramAlertManager.isConfigured(activityContext)) {
                    try {
                        val events = repository.getSportsEvents()
                        com.tivipro.data.network.ServerAlertManager.syncAlerts(activityContext, events)
                    } catch (_: Exception) {}
                }
            } else {
                mainViewModel.navigateTo(AppScreen.LOGIN)
            }
        }

        // Handle system back button navigation safely
        val backHandlerEnabled = activePlaybackTarget != null || currentScreen != AppScreen.DASHBOARD

        BackHandler(enabled = backHandlerEnabled) {
            try {
                if (activePlaybackTarget != null) {
                    mainViewModel.clearPlayback()
                } else if (currentScreen != AppScreen.DASHBOARD) {
                    mainViewModel.navigateTo(AppScreen.DASHBOARD)
                }
            } catch (_: Exception) {}
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(DarkBackground)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen_transition"
            ) { screen ->
                when (screen) {
                    AppScreen.LOGIN -> {
                        LoginScreen(
                            viewModel = authViewModel,
                            onLoginSuccess = {
                                liveTvViewModel.loadData()
                                vodViewModel.loadData()
                                sportsViewModel.loadSportsEvents()
                                mainViewModel.navigateTo(AppScreen.DASHBOARD)
                            }
                        )
                    }
                    AppScreen.DASHBOARD -> {
                        DashboardScreen(
                            viewModel = mainViewModel,
                            liveTvViewModel = liveTvViewModel,
                            vodViewModel = vodViewModel
                        )
                    }
                    AppScreen.LIVE_TV, AppScreen.EPG -> {
                        LiveTvScreen(
                            viewModel = liveTvViewModel,
                            onChannelPlay = { channel ->
                                mainViewModel.playChannel(channel)
                            },
                            onBackClick = { mainViewModel.navigateTo(AppScreen.DASHBOARD) },
                            isFullScreenActive = activePlaybackTarget != null
                        )
                    }
                    AppScreen.MOVIES -> {
                        MoviesScreen(
                            viewModel = vodViewModel,
                            onMoviePlay = { movie, startPos ->
                                mainViewModel.playMovie(movie, startPositionMs = startPos)
                            },
                            onBackClick = { mainViewModel.navigateTo(AppScreen.DASHBOARD) }
                        )
                    }
                    AppScreen.SERIES -> {
                        SeriesScreen(
                            viewModel = vodViewModel,
                            onEpisodePlay = { ep, startPos ->
                                val sTitle = vodViewModel.uiState.value.selectedSeries?.name ?: "Serie"
                                mainViewModel.playStream(
                                    title = ep.title,
                                    streamUrl = ep.streamUrl,
                                    subTitle = "S${ep.seasonNum} E${ep.episodeNum} • ${ep.duration ?: ""}",
                                    isLive = false,
                                    logoUrl = ep.iconUrl,
                                    mediaId = ep.id,
                                    startPositionMs = startPos,
                                    isMovie = false,
                                    seriesTitle = sTitle,
                                    seasonNum = ep.seasonNum,
                                    episodeNum = ep.episodeNum
                                )
                            },
                            onBackClick = { mainViewModel.navigateTo(AppScreen.DASHBOARD) }
                        )
                    }
                    AppScreen.SPORTS -> {
                        SportsScreen(
                            viewModel = sportsViewModel,
                            onEventPlay = { event ->
                                mainViewModel.playStream(
                                    title = event.title,
                                    streamUrl = event.streamUrl,
                                    subTitle = "${event.competition} • ${event.channelName}",
                                    isLive = true,
                                    logoUrl = event.iconUrl
                                )
                            },
                            onBackClick = { mainViewModel.navigateTo(AppScreen.DASHBOARD) }
                        )
                    }
                    AppScreen.FAVORITES -> {
                        DashboardScreen(
                            viewModel = mainViewModel,
                            liveTvViewModel = liveTvViewModel,
                            vodViewModel = vodViewModel
                        )
                    }
                    AppScreen.SETTINGS -> {
                        SettingsScreen(
                            viewModel = mainViewModel,
                            onLogoutClick = {
                                authViewModel.logout()
                                mainViewModel.navigateTo(AppScreen.LOGIN)
                            },
                            onBackClick = { mainViewModel.navigateTo(AppScreen.DASHBOARD) }
                        )
                    }
                    AppScreen.CATCHUP -> {
                        CatchupScreen(
                            viewModel = mainViewModel,
                            onProgramPlay = { channel, program, url ->
                                mainViewModel.playStream(
                                    title = "🔴 ${program.title}",
                                    streamUrl = url,
                                    subTitle = "${channel.name} • Emisión en diferido",
                                    isLive = false,
                                    logoUrl = channel.iconUrl
                                )
                            },
                            onBackClick = { mainViewModel.navigateTo(AppScreen.DASHBOARD) }
                        )
                    }
                }
            }

            // Full Screen Player Overlay when activePlaybackTarget is present
            val activeTarget = activePlaybackTarget
            if (activeTarget != null) {
                val currentSeries = vodViewModel.uiState.collectAsState().value.selectedSeries
                val currentEpisodes = vodViewModel.uiState.collectAsState().value.seriesEpisodes

                val onNextEpisodeCallback: (() -> Unit)? = if (currentSeries != null && currentEpisodes.isNotEmpty()) {
                    {
                        val nextEp = vodViewModel.getNextUnwatchedEpisode(currentSeries.id, currentEpisodes)
                        if (nextEp != null) {
                            mainViewModel.playStream(
                                title = nextEp.title,
                                streamUrl = nextEp.streamUrl,
                                subTitle = "S${nextEp.seasonNum} E${nextEp.episodeNum} • ${nextEp.duration ?: ""}",
                                isLive = false,
                                logoUrl = nextEp.iconUrl,
                                mediaId = nextEp.id,
                                startPositionMs = 0L,
                                isMovie = false,
                                seriesTitle = currentSeries.name,
                                seasonNum = nextEp.seasonNum,
                                episodeNum = nextEp.episodeNum
                            )
                        }
                    }
                } else null

                val isLiveTvActive = currentScreen == AppScreen.LIVE_TV || currentScreen == AppScreen.EPG
                val liveTvPlayerToUse = if (isLiveTvActive && activeTarget.isLive) {
                    liveTvViewModel.getOrCreatePlayer(activityContext)
                } else null

                com.tivipro.ui.player.PlayerScreen(
                    playbackTarget = activeTarget,
                    repository = repository,
                    liveTvPlayer = liveTvPlayerToUse,
                    onChannelChange = { ch -> liveTvViewModel.selectChannel(ch) },
                    onNextEpisode = onNextEpisodeCallback,
                    onBackClick = { mainViewModel.clearPlayback() }
                )
            }

            // Update Dialog Popup
            val updateInfo = pendingUpdateInfo
            if (updateInfo != null) {
                UpdateDialog(
                    updateInfo = updateInfo,
                    onDismiss = { pendingUpdateInfo = null }
                )
            }
        }
    }
}
