package com.tivipro.data.trakt

import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface TraktApiService {

    // ==========================================
    // 1. OAuth & Authentication Endpoints
    // ==========================================

    @POST("oauth/token")
    suspend fun exchangeToken(
        @Body request: TraktTokenRequest
    ): Response<TraktTokenResponse>

    @POST("oauth/token")
    fun refreshTokenSync(
        @Body request: TraktTokenRequest
    ): Call<TraktTokenResponse>

    @POST("oauth/device/code")
    suspend fun getDeviceCode(
        @Body request: TraktDeviceCodeRequest
    ): Response<TraktDeviceCodeResponse>

    @POST("oauth/device/token")
    fun exchangeDeviceToken(
        @Body request: TraktDeviceTokenRequest
    ): Call<TraktTokenResponse>

    // ==========================================
    // 2. Profile & Account Settings
    // ==========================================

    @GET("users/settings")
    suspend fun getUserSettings(): Response<TraktUserSettingsResponse>

    // ==========================================
    // 3. Watchlist
    // ==========================================

    @GET("sync/watchlist/{type}")
    suspend fun getWatchlist(
        @Path("type") type: String = "movies"
    ): Response<List<TraktWatchlistItem>>

    @POST("sync/watchlist")
    suspend fun addToWatchlist(
        @Body payload: TraktSyncPayload
    ): Response<TraktSyncResponse>

    @POST("sync/watchlist/remove")
    suspend fun removeFromWatchlist(
        @Body payload: TraktSyncPayload
    ): Response<TraktSyncResponse>

    // ==========================================
    // 4. History
    // ==========================================

    @GET("sync/history/{type}")
    suspend fun getHistory(
        @Path("type") type: String = "movies"
    ): Response<List<TraktHistoryItem>>

    @POST("sync/history")
    suspend fun addToHistory(
        @Body payload: TraktSyncPayload
    ): Response<TraktSyncResponse>

    @POST("sync/history/remove")
    suspend fun removeFromHistory(
        @Body payload: TraktSyncPayload
    ): Response<TraktSyncResponse>

    // ==========================================
    // 5. Custom Lists
    // ==========================================

    @GET("users/me/lists")
    suspend fun getUserLists(): Response<List<TraktCustomList>>

    @GET("users/me/lists/{id}/items/{type}")
    suspend fun getCustomListItems(
        @Path("id") listId: String,
        @Path("type") type: String = "movies"
    ): Response<List<TraktListItem>>

    // ==========================================
    // 6. Scrobbling (Real-time Playback Progress)
    // ==========================================

    @POST("scrobble/start")
    suspend fun scrobbleStart(
        @Body payload: TraktScrobblePayload
    ): Response<TraktScrobbleResponse>

    @POST("scrobble/pause")
    suspend fun scrobblePause(
        @Body payload: TraktScrobblePayload
    ): Response<TraktScrobbleResponse>

    @POST("scrobble/stop")
    suspend fun scrobbleStop(
        @Body payload: TraktScrobblePayload
    ): Response<TraktScrobbleResponse>

    // ==========================================
    // 7. Watched Progress & Last Activities
    // ==========================================

    @GET("sync/last_activities")
    suspend fun getLastActivities(): Response<TraktLastActivities>

    @GET("sync/watched/movies")
    suspend fun getWatchedMovies(
        @retrofit2.http.Query("page") page: Int = 1,
        @retrofit2.http.Query("limit") limit: Int = 100
    ): Response<List<TraktWatchedMovie>>

    @GET("sync/watched/shows")
    suspend fun getWatchedShows(
        @retrofit2.http.Query("extended") extended: String = "progress",
        @retrofit2.http.Query("page") page: Int = 1,
        @retrofit2.http.Query("limit") limit: Int = 100
    ): Response<List<TraktWatchedShow>>
}
