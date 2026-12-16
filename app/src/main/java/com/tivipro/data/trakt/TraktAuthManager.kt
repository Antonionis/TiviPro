package com.tivipro.data.trakt

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.tivipro.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom

class TraktAuthManager(private val context: Context) {

    private val prefs: SharedPreferences by lazy { createEncryptedPrefs(context) }

    private var pendingCodeVerifier: String?
        get() = prefs.getString(KEY_PENDING_VERIFIER, null)
        set(value) {
            prefs.edit().putString(KEY_PENDING_VERIFIER, value).apply()
        }

    // ==========================================
    // 1. Secure Token Storage (EncryptedSharedPreferences)
    // ==========================================

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "tivipro_trakt_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            // Fallback para dispositivos TV antiguos con KeyStore incompatible
            context.getSharedPreferences("tivipro_trakt_prefs_fallback", Context.MODE_PRIVATE)
        }
    }

    private val durableFallbackPrefs: SharedPreferences by lazy {
        context.getSharedPreferences("tivipro_trakt_prefs_fallback", Context.MODE_PRIVATE)
    }

    fun saveTokenResponse(tokenResponse: TraktTokenResponse) {
        val nowSeconds = System.currentTimeMillis() / 1000L
        val expiresAt = nowSeconds + tokenResponse.expiresIn
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokenResponse.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokenResponse.refreshToken)
            .putLong(KEY_EXPIRES_AT, expiresAt)
            .putLong(KEY_CREATED_AT, tokenResponse.createdAt)
            .remove(KEY_PENDING_VERIFIER)
            .apply()

        try {
            durableFallbackPrefs.edit()
                .putString(KEY_ACCESS_TOKEN, tokenResponse.accessToken)
                .putString(KEY_REFRESH_TOKEN, tokenResponse.refreshToken)
                .putLong(KEY_EXPIRES_AT, expiresAt)
                .putLong(KEY_CREATED_AT, tokenResponse.createdAt)
                .apply()
        } catch (_: Exception) {}
    }

    fun getAccessToken(): String? {
        val token = prefs.getString(KEY_ACCESS_TOKEN, null)
        if (!token.isNullOrBlank()) return token
        return durableFallbackPrefs.getString(KEY_ACCESS_TOKEN, null)
    }

    fun getRefreshToken(): String? {
        val token = prefs.getString(KEY_REFRESH_TOKEN, null)
        if (!token.isNullOrBlank()) return token
        return durableFallbackPrefs.getString(KEY_REFRESH_TOKEN, null)
    }

    fun isLoggedIn(): Boolean {
        val token = getAccessToken()
        return !token.isNullOrBlank()
    }

    fun isTokenExpired(): Boolean {
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L).let {
            if (it > 0L) it else durableFallbackPrefs.getLong(KEY_EXPIRES_AT, 0L)
        }
        if (expiresAt <= 0L) return true
        val currentSeconds = System.currentTimeMillis() / 1000L
        return currentSeconds >= (expiresAt - 60L)
    }

    fun clearTokens() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_CREATED_AT)
            .remove(KEY_PENDING_VERIFIER)
            .apply()

        try {
            durableFallbackPrefs.edit()
                .remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_EXPIRES_AT)
                .remove(KEY_CREATED_AT)
                .apply()
        } catch (_: Exception) {}
    }

    // ==========================================
    // 2. Mobile Flow: OAuth 2.0 + PKCE (S256)
    // ==========================================

    fun launchOAuthPKCE(context: Context) {
        val verifier = generateCodeVerifier()
        pendingCodeVerifier = verifier
        val challenge = generateCodeChallenge(verifier)

        val authUri = Uri.parse(AUTH_URL).buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", BuildConfig.TRAKT_CLIENT_ID)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .build()

        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()

        customTabsIntent.launchUrl(context, authUri)
    }

    suspend fun handleOAuthRedirect(uri: Uri): TraktResult<TraktTokenResponse> = withContext(Dispatchers.IO) {
        val code = uri.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            val error = uri.getQueryParameter("error") ?: "Código de autorización no recibido en el callback"
            return@withContext TraktResult.Error(message = error)
        }

        val verifier = pendingCodeVerifier
        if (verifier.isNullOrBlank()) {
            return@withContext TraktResult.Error(message = "code_verifier no encontrado para completar PKCE")
        }

        val request = TraktTokenRequest(
            code = code,
            clientId = BuildConfig.TRAKT_CLIENT_ID,
            redirectUri = REDIRECT_URI,
            grantType = "authorization_code",
            codeVerifier = verifier
        )

        val result = safeTraktCall {
            TraktNetworkModule.apiService.exchangeToken(request)
        }

        if (result is TraktResult.Success) {
            saveTokenResponse(result.data)
        }
        return@withContext result
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP).trim()
    }

    private fun generateCodeChallenge(verifier: String): String {
        val bytes = verifier.toByteArray(Charsets.US_ASCII)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP).trim()
    }

    // ==========================================
    // 3. Android TV Flow: Device Flow
    // ==========================================

    suspend fun requestDeviceCode(): TraktResult<TraktDeviceCodeResponse> = withContext(Dispatchers.IO) {
        safeTraktCall {
            TraktNetworkModule.apiService.getDeviceCode(TraktDeviceCodeRequest(clientId = BuildConfig.TRAKT_CLIENT_ID))
        }
    }

    suspend fun pollDeviceToken(
        deviceCodeResponse: TraktDeviceCodeResponse,
        onStatusUpdate: (String) -> Unit = {}
    ): TraktResult<TraktTokenResponse> = withContext(Dispatchers.IO) {
        val pollIntervalMs = (deviceCodeResponse.interval.coerceAtLeast(5)) * 1000L
        val expireTimeMs = System.currentTimeMillis() + (deviceCodeResponse.expiresIn * 1000L)

        val request = TraktDeviceTokenRequest(
            code = deviceCodeResponse.deviceCode,
            clientId = BuildConfig.TRAKT_CLIENT_ID
        )

        while (System.currentTimeMillis() < expireTimeMs) {
            delay(pollIntervalMs)

            try {
                val response = TraktNetworkModule.apiService.exchangeDeviceToken(request).execute()
                val code = response.code()

                when {
                    response.isSuccessful && response.body() != null -> {
                        val tokenResp = response.body()!!
                        saveTokenResponse(tokenResp)
                        return@withContext TraktResult.Success(tokenResp)
                    }
                    code == 400 -> {
                        // Pending approval by user on trakt.tv/activate
                        onStatusUpdate("Esperando autorización en trakt.tv/activate...")
                    }
                    code == 404 -> {
                        return@withContext TraktResult.Error(code = 404, message = "Código de dispositivo no encontrado.")
                    }
                    code == 409 -> {
                        onStatusUpdate("Código ya autorizado anteriormente.")
                    }
                    code == 410 -> {
                        return@withContext TraktResult.Error(code = 410, message = "El código de dispositivo ha caducado. Vuelve a generarlo.")
                    }
                    code == 418 -> {
                        return@withContext TraktResult.Error(code = 418, message = "Autorización denegada por el usuario.")
                    }
                    code == 429 -> {
                        onStatusUpdate("Límite de solicitudes de verificación excedido, ralentizando...")
                        delay(2000L)
                    }
                    else -> {
                        onStatusUpdate("Verificando autorización en Trakt.tv...")
                    }
                }
            } catch (e: Exception) {
                onStatusUpdate("Conectando con Trakt.tv...")
            }
        }

        return@withContext TraktResult.Error(message = "El tiempo de vinculación del dispositivo ha expirado.")
    }

    companion object {
        private const val AUTH_URL = "https://trakt.tv/oauth/authorize"
        const val REDIRECT_URI = "tivipro://auth/trakt"

        private const val KEY_ACCESS_TOKEN = "trakt_access_token"
        private const val KEY_REFRESH_TOKEN = "trakt_refresh_token"
        private const val KEY_EXPIRES_AT = "trakt_expires_at"
        private const val KEY_CREATED_AT = "trakt_created_at"
        private const val KEY_PENDING_VERIFIER = "trakt_pending_code_verifier"
    }
}
