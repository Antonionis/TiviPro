package com.tivipro.data.trakt

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.tivipro.BuildConfig
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object TraktNetworkModule {

    private const val BASE_URL = "https://api.trakt.tv/"
    private val lock = Any()

    @Volatile
    private var authManager: TraktAuthManager? = null

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    fun initialize(context: Context) {
        if (authManager == null) {
            synchronized(lock) {
                if (authManager == null) {
                    authManager = TraktAuthManager(context.applicationContext)
                }
            }
        }
    }

    private fun getAuthManager(): TraktAuthManager? {
        if (authManager == null) {
            synchronized(lock) {
                if (authManager == null) {
                    try {
                        authManager = TraktAuthManager(com.tivipro.TiviProApplication.instance)
                    } catch (_: Exception) {}
                }
            }
        }
        return authManager
    }

    // ==========================================
    // Interceptor de Cabeceras Trakt.tv
    // ==========================================

    private val headerInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
            .header("Content-Type", "application/json")
            .header("trakt-api-version", "2")
            .header("trakt-api-key", BuildConfig.TRAKT_CLIENT_ID)

        val token = getAuthManager()?.getAccessToken()
        if (!token.isNullOrBlank() && original.header("Authorization") == null) {
            builder.header("Authorization", "Bearer $token")
        }

        chain.proceed(builder.build())
    }

    // ==========================================
    // Authenticator Thread-Safe para Refresh Token (401)
    // ==========================================

    private val tokenAuthenticator = object : Authenticator {
        override fun authenticate(route: Route?, response: Response): Request? {
            // Evitar bucle infinito si la petición que falló fue la de token
            if (response.request.url.encodedPath.contains("oauth/token")) {
                return null
            }

            val manager = getAuthManager() ?: return null

            synchronized(lock) {
                val currentAccessToken = manager.getAccessToken()
                val requestAccessToken = response.request.header("Authorization")?.replace("Bearer ", "")

                // 1. Si otro hilo ya renovó el token mientras esperábamos el cerrojo
                if (!currentAccessToken.isNullOrBlank() && currentAccessToken != requestAccessToken) {
                    return response.request.newBuilder()
                        .header("Authorization", "Bearer $currentAccessToken")
                        .build()
                }

                // 2. Intentar refrescar el token de forma síncrona
                val refreshToken = manager.getRefreshToken() ?: run {
                    manager.clearTokens()
                    return null
                }

                val refreshRequest = TraktTokenRequest(
                    clientId = BuildConfig.TRAKT_CLIENT_ID,
                    grantType = "refresh_token",
                    refreshToken = refreshToken
                )

                try {
                    val refreshResponse = apiService.refreshTokenSync(refreshRequest).execute()

                    if (refreshResponse.isSuccessful && refreshResponse.body() != null) {
                        val newTokenResponse = refreshResponse.body()!!
                        manager.saveTokenResponse(newTokenResponse)

                        // Reintentar la petición original con el nuevo token
                        return response.request.newBuilder()
                            .header("Authorization", "Bearer ${newTokenResponse.accessToken}")
                            .build()
                    } else {
                        // Refresh token caducado o revocado
                        manager.clearTokens()
                        return null
                    }
                } catch (_: Exception) {
                    return null
                }
            }
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        }

        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(headerInterceptor)
            .authenticator(tokenAuthenticator)
            .addInterceptor(logging)
            .build()
    }

    val apiService: TraktApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TraktApiService::class.java)
    }
}
