package com.tivipro.data.gdrive

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.tivipro.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class DriveAuthManager(private val context: Context) {

    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "tivipro_gdrive_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences("tivipro_gdrive_fallback", Context.MODE_PRIVATE)
        }
    }

    fun saveTokenResponse(tokenResponse: GoogleTokenResponse) {
        val nowSeconds = System.currentTimeMillis() / 1000L
        val expiresAt = nowSeconds + tokenResponse.expiresIn
        val editor = prefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokenResponse.accessToken)
            .putLong(KEY_EXPIRES_AT, expiresAt)
        if (!tokenResponse.refreshToken.isNullOrBlank()) {
            editor.putString(KEY_REFRESH_TOKEN, tokenResponse.refreshToken)
        }
        editor.apply()
    }

    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)
    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    fun isLoggedIn(): Boolean {
        val token = getAccessToken()
        val refreshToken = getRefreshToken()
        return !token.isNullOrBlank() || !refreshToken.isNullOrBlank()
    }

    fun clearTokens() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .apply()
    }

    private fun checkCredentials(): String? {
        if (CLIENT_ID.isBlank() || CLIENT_SECRET.isBlank()) {
            return "Falta configurar GOOGLE_DRIVE_CLIENT_ID y GOOGLE_DRIVE_CLIENT_SECRET en local.properties (consulte DRIVE.md)."
        }
        return null
    }

    suspend fun requestDeviceCode(): DriveResult<GoogleDeviceCodeResponse> = withContext(Dispatchers.IO) {
        checkCredentials()?.let { return@withContext DriveResult.Error(message = it) }
        try {
            val res = DriveNetworkModule.authApiService.requestDeviceCode(
                clientId = CLIENT_ID,
                scope = SCOPE_DRIVE_FILE
            )
            if (res.isSuccessful && res.body() != null) {
                DriveResult.Success(res.body()!!)
            } else {
                val err = res.errorBody()?.string()?.ifBlank { null } ?: "Error HTTP ${res.code()}"
                android.util.Log.e("DriveAuth", "requestDeviceCode failed: ${res.code()} - $err")
                DriveResult.Error(code = res.code(), message = "Error al solicitar código de Google: $err")
            }
        } catch (e: Exception) {
            android.util.Log.e("DriveAuth", "requestDeviceCode exception: ${e.message}")
            DriveResult.Error(message = e.localizedMessage ?: "Excepción de red Google Drive: ${e.message}")
        }
    }

    suspend fun pollDeviceToken(
        deviceCodeInfo: GoogleDeviceCodeResponse,
        onStatusUpdate: (String) -> Unit
    ): DriveResult<GoogleTokenResponse> = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val timeoutMs = deviceCodeInfo.expiresIn * 1000L
        val intervalMs = (deviceCodeInfo.interval.coerceAtLeast(5)) * 1000L

        while (System.currentTimeMillis() - startTime < timeoutMs) {
            try {
                val res = DriveNetworkModule.authApiService.exchangeDeviceToken(
                    clientId = CLIENT_ID,
                    clientSecret = CLIENT_SECRET,
                    deviceCode = deviceCodeInfo.deviceCode
                )
                if (res.isSuccessful && res.body() != null) {
                    val tokenResp = res.body()!!
                    saveTokenResponse(tokenResp)
                    return@withContext DriveResult.Success(tokenResp)
                } else {
                    val errBody = res.errorBody()?.string() ?: ""
                    if (errBody.contains("authorization_pending")) {
                        onStatusUpdate("Esperando autorización en ${deviceCodeInfo.verificationUrl}...")
                    } else if (errBody.contains("slow_down")) {
                        delay(5000L)
                    } else if (errBody.contains("access_denied")) {
                        return@withContext DriveResult.Error(message = "Autorización denegada por el usuario.")
                    } else if (errBody.contains("expired_token")) {
                        return@withContext DriveResult.Error(message = "El código ha caducado. Vuelve a intentarlo.")
                    } else if (errBody.isNotBlank()) {
                        android.util.Log.e("DriveAuth", "pollDeviceToken error: $errBody")
                        return@withContext DriveResult.Error(message = "Error de autenticación Google: $errBody")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("DriveAuth", "Poll error: ${e.message}")
            }
            delay(intervalMs)
        }
        return@withContext DriveResult.Error(message = "Tiempo de espera agotado para la vinculación con Google Drive.")
    }

    suspend fun getValidAccessToken(): String? = withContext(Dispatchers.IO) {
        if (checkCredentials() != null) return@withContext null
        val token = getAccessToken()
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val now = System.currentTimeMillis() / 1000L

        if (!token.isNullOrBlank() && now < (expiresAt - 60L)) {
            return@withContext token
        }

        val refreshToken = getRefreshToken()
        if (!refreshToken.isNullOrBlank()) {
            try {
                val res = DriveNetworkModule.authApiService.refreshToken(
                    clientId = CLIENT_ID,
                    clientSecret = CLIENT_SECRET,
                    refreshToken = refreshToken
                )
                if (res.isSuccessful && res.body() != null) {
                    saveTokenResponse(res.body()!!)
                    return@withContext res.body()!!.accessToken
                } else {
                    val err = res.errorBody()?.string() ?: ""
                    android.util.Log.e("DriveAuth", "Refresh token failed: ${res.code()} - $err")
                }
            } catch (e: Exception) {
                android.util.Log.e("DriveAuth", "Refresh token exception: ${e.message}")
            }
        }
        return@withContext null
    }

    companion object {
        val CLIENT_ID = BuildConfig.GOOGLE_DRIVE_CLIENT_ID
        val CLIENT_SECRET = BuildConfig.GOOGLE_DRIVE_CLIENT_SECRET
        const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

        private const val KEY_ACCESS_TOKEN = "gdrive_access_token"
        private const val KEY_REFRESH_TOKEN = "gdrive_refresh_token"
        private const val KEY_EXPIRES_AT = "gdrive_expires_at"
    }
}
