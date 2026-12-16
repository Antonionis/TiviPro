package com.tivipro.data.trakt

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

open class TraktRepository(
    private val apiService: TraktApiService? = null
) {
    private val service: TraktApiService
        get() = apiService ?: TraktNetworkModule.apiService

    // ==========================================
    // 1. User Settings & VIP Check
    // ==========================================

    suspend fun getUserSettings(): TraktResult<TraktUserSettingsResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getUserSettings() }
    }

    // ==========================================
    // 2. Watchlist
    // ==========================================

    suspend fun getWatchlist(type: String = "movies"): TraktResult<List<TraktWatchlistItem>> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getWatchlist(type) }
    }

    suspend fun addToWatchlist(payload: TraktSyncPayload): TraktResult<TraktSyncResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.addToWatchlist(payload) }
    }

    suspend fun removeFromWatchlist(payload: TraktSyncPayload): TraktResult<TraktSyncResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.removeFromWatchlist(payload) }
    }

    // ==========================================
    // 3. History
    // ==========================================

    suspend fun getHistory(type: String = "movies"): TraktResult<List<TraktHistoryItem>> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getHistory(type) }
    }

    suspend fun addToHistory(payload: TraktSyncPayload): TraktResult<TraktSyncResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.addToHistory(payload) }
    }

    suspend fun removeFromHistory(payload: TraktSyncPayload): TraktResult<TraktSyncResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.removeFromHistory(payload) }
    }

    // ==========================================
    // 4. Custom Lists
    // ==========================================

    suspend fun getUserLists(): TraktResult<List<TraktCustomList>> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getUserLists() }
    }

    suspend fun getCustomListItems(listId: String, type: String = "movies"): TraktResult<List<TraktListItem>> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getCustomListItems(listId, type) }
    }

    // ==========================================
    // 5. Real-time Scrobbling
    // ==========================================

    suspend fun scrobbleStart(payload: TraktScrobblePayload): TraktResult<TraktScrobbleResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.scrobbleStart(payload) }
    }

    suspend fun scrobblePause(payload: TraktScrobblePayload): TraktResult<TraktScrobbleResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.scrobblePause(payload) }
    }

    suspend fun scrobbleStop(payload: TraktScrobblePayload): TraktResult<TraktScrobbleResponse> = withContext(Dispatchers.IO) {
        safeTraktCall { service.scrobbleStop(payload) }
    }

    // ==========================================
    // 6. Watched Sync & Last Activities
    // ==========================================

    open suspend fun getLastActivities(): TraktResult<TraktLastActivities> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getLastActivities() }
    }

    open suspend fun getWatchedMovies(page: Int = 1, limit: Int = 100): TraktResult<List<TraktWatchedMovie>> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getWatchedMovies(page = page, limit = limit) }
    }

    open suspend fun getWatchedShows(page: Int = 1, limit: Int = 100): TraktResult<List<TraktWatchedShow>> = withContext(Dispatchers.IO) {
        safeTraktCall { service.getWatchedShows(extended = "progress", page = page, limit = limit) }
    }
}
