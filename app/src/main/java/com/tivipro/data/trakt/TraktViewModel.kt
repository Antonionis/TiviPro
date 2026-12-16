package com.tivipro.data.trakt

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TraktUiState(
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val userProfile: TraktUser? = null,
    val userLists: List<TraktCustomList> = emptyList(),
    val watchlistMovies: List<TraktWatchlistItem> = emptyList(),
    val deviceCodeInfo: TraktDeviceCodeResponse? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class TraktViewModel(application: Application) : AndroidViewModel(application) {

    private val authManager = TraktAuthManager(application)
    private val repository = TraktRepository()

    private val _uiState = MutableStateFlow(TraktUiState(isLoggedIn = authManager.isLoggedIn()))
    val uiState: StateFlow<TraktUiState> = _uiState.asStateFlow()

    init {
        TraktNetworkModule.initialize(application)
        if (authManager.isLoggedIn()) {
            loadUserData()
        }
    }

    // ==========================================
    // 1. Mobile & TV Device Activation Flow
    // ==========================================

    fun loginWithMobileBrowser(context: Context) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = authManager.requestDeviceCode()) {
                is TraktResult.Success -> {
                    val deviceCodeInfo = result.data
                    val userCode = deviceCodeInfo.userCode
                    val url = if (userCode.isNotBlank()) "https://trakt.tv/activate/$userCode" else deviceCodeInfo.verificationUrl

                    val customTabsIntent = androidx.browser.customtabs.CustomTabsIntent.Builder().build()
                    try {
                        customTabsIntent.launchUrl(context, Uri.parse(url))
                    } catch (_: Exception) {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))
                        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    }

                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        statusMessage = "Esperando autorización en $url..."
                    )
                    pollDeviceCode(deviceCodeInfo)
                }
                is TraktResult.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = result.message)
                }
                else -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = "Error al obtener código de dispositivo")
                }
            }
        }
    }

    fun handleDeepLinkRedirect(uri: Uri) {
        if (uri.scheme == "tivipro" && uri.host == "auth" && uri.path == "/trakt") {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
                when (val result = authManager.handleOAuthRedirect(uri)) {
                    is TraktResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            isLoggedIn = true,
                            statusMessage = "¡Cuenta de Trakt.tv vinculada con éxito!"
                        )
                        loadUserData()
                    }
                    is TraktResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                    else -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = "Error de autenticación OAuth PKCE"
                        )
                    }
                }
            }
        }
    }

    // ==========================================
    // 2. Android TV Device Code Flow
    // ==========================================

    fun startDeviceCodeFlow() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = authManager.requestDeviceCode()) {
                is TraktResult.Success -> {
                    val deviceCodeInfo = result.data
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        deviceCodeInfo = deviceCodeInfo,
                        statusMessage = "Ingresa el código ${deviceCodeInfo.userCode} en ${deviceCodeInfo.verificationUrl}"
                    )
                    pollDeviceCode(deviceCodeInfo)
                }
                is TraktResult.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = result.message)
                }
                else -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = "Error al obtener código de dispositivo")
                }
            }
        }
    }

    private fun pollDeviceCode(deviceCodeInfo: TraktDeviceCodeResponse) {
        viewModelScope.launch {
            val result = authManager.pollDeviceToken(deviceCodeInfo) { status ->
                _uiState.value = _uiState.value.copy(statusMessage = status)
            }

            when (result) {
                is TraktResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLoggedIn = true,
                        deviceCodeInfo = null,
                        statusMessage = "¡Dispositivo vinculado con éxito!"
                    )
                    loadUserData()
                }
                is TraktResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        deviceCodeInfo = null,
                        errorMessage = result.message
                    )
                }
                else -> {}
            }
        }
    }

    // ==========================================
    // 3. Sync User Data & Error Handling
    // ==========================================

    fun loadUserData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            // Obtener perfil de usuario y límites
            when (val settingsResult = repository.getUserSettings()) {
                is TraktResult.Success -> {
                    val user = settingsResult.data.user
                    _uiState.value = _uiState.value.copy(userProfile = user)
                }
                is TraktResult.SessionExpired -> handleSessionExpired()
                is TraktResult.VipRequired -> handleVipRequired(settingsResult.message)
                is TraktResult.RateLimitExceeded -> handleRateLimit(settingsResult.retryAfterSeconds)
                is TraktResult.LimitExceeded -> handleLimitExceeded(settingsResult.message)
                is TraktResult.Error -> _uiState.value = _uiState.value.copy(errorMessage = settingsResult.message)
            }

            // Cargar Listas personalizadas
            when (val listsResult = repository.getUserLists()) {
                is TraktResult.Success -> {
                    _uiState.value = _uiState.value.copy(userLists = listsResult.data)
                }
                is TraktResult.SessionExpired -> handleSessionExpired()
                is TraktResult.RateLimitExceeded -> handleRateLimit(listsResult.retryAfterSeconds)
                else -> {}
            }

            // Cargar Watchlist de películas
            when (val watchlistResult = repository.getWatchlist("movies")) {
                is TraktResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        watchlistMovies = watchlistResult.data,
                        isLoading = false
                    )
                }
                is TraktResult.SessionExpired -> handleSessionExpired()
                is TraktResult.RateLimitExceeded -> handleRateLimit(watchlistResult.retryAfterSeconds)
                else -> _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun logout() {
        authManager.clearTokens()
        _uiState.value = TraktUiState(isLoggedIn = false)
    }

    private fun handleSessionExpired() {
        authManager.clearTokens()
        _uiState.value = _uiState.value.copy(
            isLoggedIn = false,
            isLoading = false,
            errorMessage = "Sesión expirada en Trakt.tv. Vuelve a iniciar sesión."
        )
    }

    private fun handleVipRequired(msg: String) {
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            errorMessage = "Función VIP: $msg"
        )
    }

    private fun handleLimitExceeded(msg: String) {
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            errorMessage = msg
        )
    }

    private fun handleRateLimit(retryAfterSeconds: Int) {
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            errorMessage = "Límite de peticiones excedido. Reintenta en $retryAfterSeconds segundos."
        )
    }
}
