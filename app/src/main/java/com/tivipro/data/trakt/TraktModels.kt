package com.tivipro.data.trakt

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// ==========================================
// 1. OAuth & Authentication Models
// ==========================================

@JsonClass(generateAdapter = true)
data class TraktTokenRequest(
    @Json(name = "code") val code: String? = null,
    @Json(name = "client_id") val clientId: String,
    @Json(name = "client_secret") val clientSecret: String? = null,
    @Json(name = "redirect_uri") val redirectUri: String? = null,
    @Json(name = "grant_type") val grantType: String,
    @Json(name = "code_verifier") val codeVerifier: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null
)

@JsonClass(generateAdapter = true)
data class TraktTokenResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "token_type") val tokenType: String,
    @Json(name = "expires_in") val expiresIn: Long,
    @Json(name = "refresh_token") val refreshToken: String,
    @Json(name = "scope") val scope: String,
    @Json(name = "created_at") val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class TraktDeviceCodeRequest(
    @Json(name = "client_id") val clientId: String
)

@JsonClass(generateAdapter = true)
data class TraktDeviceCodeResponse(
    @Json(name = "device_code") val deviceCode: String,
    @Json(name = "user_code") val userCode: String,
    @Json(name = "verification_url") val verificationUrl: String,
    @Json(name = "expires_in") val expiresIn: Int,
    @Json(name = "interval") val interval: Int
)

@JsonClass(generateAdapter = true)
data class TraktDeviceTokenRequest(
    @Json(name = "code") val code: String,
    @Json(name = "client_id") val clientId: String,
    @Json(name = "client_secret") val clientSecret: String? = ""
)

// ==========================================
// 2. User Settings & VIP Models
// ==========================================

@JsonClass(generateAdapter = true)
data class TraktUserSettingsResponse(
    @Json(name = "user") val user: TraktUser,
    @Json(name = "account") val account: TraktAccountDetails? = null,
    @Json(name = "limits") val limits: TraktAccountLimits? = null
)

@JsonClass(generateAdapter = true)
data class TraktUser(
    @Json(name = "username") val username: String,
    @Json(name = "private") val isPrivate: Boolean = false,
    @Json(name = "name") val name: String? = null,
    @Json(name = "vip") val isVip: Boolean = false,
    @Json(name = "vip_ep") val isVipEp: Boolean = false,
    @Json(name = "ids") val ids: TraktUserIds? = null,
    @Json(name = "joined_at") val joinedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class TraktUserIds(
    @Json(name = "slug") val slug: String? = null
)

@JsonClass(generateAdapter = true)
data class TraktAccountDetails(
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "date_format") val dateFormat: String? = null
)

@JsonClass(generateAdapter = true)
data class TraktAccountLimits(
    @Json(name = "list") val listLimits: TraktLimitItem? = null,
    @Json(name = "watchlist") val watchlistLimits: TraktLimitItem? = null
)

@JsonClass(generateAdapter = true)
data class TraktLimitItem(
    @Json(name = "item_count") val itemCount: Int? = null
)

// ==========================================
// 3. Media & ID Models
// ==========================================

@JsonClass(generateAdapter = true)
data class TraktIds(
    @Json(name = "trakt") val trakt: Long? = null,
    @Json(name = "slug") val slug: String? = null,
    @Json(name = "tvdb") val tvdb: Long? = null,
    @Json(name = "imdb") val imdb: String? = null,
    @Json(name = "tmdb") val tmdb: Long? = null
)

@JsonClass(generateAdapter = true)
data class TraktMovie(
    @field:Json(name = "title") val title: String,
    @field:Json(name = "year") val year: Int? = null,
    @field:Json(name = "ids") val ids: TraktIds? = null
)

@JsonClass(generateAdapter = true)
data class TraktSyncEpisode(
    @field:Json(name = "number") val number: Int
)

@JsonClass(generateAdapter = true)
data class TraktSyncSeason(
    @field:Json(name = "number") val number: Int,
    @field:Json(name = "episodes") val episodes: List<TraktSyncEpisode>? = null
)

@JsonClass(generateAdapter = true)
data class TraktShow(
    @field:Json(name = "title") val title: String,
    @field:Json(name = "year") val year: Int? = null,
    @field:Json(name = "ids") val ids: TraktIds? = null,
    @field:Json(name = "seasons") val seasons: List<TraktSyncSeason>? = null
)

@JsonClass(generateAdapter = true)
data class TraktEpisode(
    @field:Json(name = "season") val season: Int,
    @field:Json(name = "number") val number: Int,
    @field:Json(name = "title") val title: String? = null,
    @field:Json(name = "ids") val ids: TraktIds? = null,
    @field:Json(name = "show") val show: TraktShow? = null
)

// ==========================================
// 4. Sync & Watchlist Models
// ==========================================

@JsonClass(generateAdapter = true)
data class TraktSyncPayload(
    @Json(name = "movies") val movies: List<TraktMovie>? = null,
    @Json(name = "shows") val shows: List<TraktShow>? = null,
    @Json(name = "episodes") val episodes: List<TraktEpisode>? = null
)

@JsonClass(generateAdapter = true)
data class TraktSyncResponse(
    @Json(name = "added") val added: TraktSyncCounts? = null,
    @Json(name = "deleted") val deleted: TraktSyncCounts? = null,
    @Json(name = "existing") val existing: TraktSyncCounts? = null,
    @Json(name = "not_found") val notFound: TraktSyncPayload? = null
)

@JsonClass(generateAdapter = true)
data class TraktSyncCounts(
    @Json(name = "movies") val movies: Int = 0,
    @Json(name = "shows") val shows: Int = 0,
    @Json(name = "episodes") val episodes: Int = 0
)

@JsonClass(generateAdapter = true)
data class TraktWatchlistItem(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "listed_at") val listedAt: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "movie") val movie: TraktMovie? = null,
    @Json(name = "show") val show: TraktShow? = null
)

@JsonClass(generateAdapter = true)
data class TraktHistoryItem(
    @Json(name = "id") val id: Long,
    @Json(name = "watched_at") val watchedAt: String,
    @Json(name = "action") val action: String? = null,
    @Json(name = "type") val type: String,
    @Json(name = "movie") val movie: TraktMovie? = null,
    @Json(name = "show") val show: TraktShow? = null,
    @Json(name = "episode") val episode: TraktEpisode? = null
)

// ==========================================
// 5. Watched Progress & Last Activities Models
// ==========================================

@JsonClass(generateAdapter = true)
data class TraktActivitySection(
    @Json(name = "watched_at") val watchedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class TraktLastActivities(
    @Json(name = "all") val all: String? = null,
    @Json(name = "movies") val movies: TraktActivitySection? = null,
    @Json(name = "episodes") val episodes: TraktActivitySection? = null,
    @Json(name = "shows") val shows: TraktActivitySection? = null
)

@JsonClass(generateAdapter = true)
data class TraktWatchedMovie(
    @Json(name = "plays") val plays: Int? = null,
    @Json(name = "last_watched_at") val lastWatchedAt: String? = null,
    @Json(name = "movie") val movie: TraktMovie? = null
)

@JsonClass(generateAdapter = true)
data class TraktWatchedEpisode(
    @Json(name = "number") val number: Int,
    @Json(name = "plays") val plays: Int? = null,
    @Json(name = "last_watched_at") val lastWatchedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class TraktWatchedSeason(
    @Json(name = "number") val number: Int,
    @Json(name = "episodes") val episodes: List<TraktWatchedEpisode>? = null
)

@JsonClass(generateAdapter = true)
data class TraktWatchedShow(
    @Json(name = "plays") val plays: Int? = null,
    @Json(name = "last_watched_at") val lastWatchedAt: String? = null,
    @Json(name = "show") val show: TraktShow? = null,
    @Json(name = "seasons") val seasons: List<TraktWatchedSeason>? = null
)

// ==========================================
// 5. Custom Lists Models
// ==========================================

@JsonClass(generateAdapter = true)
data class TraktCustomList(
    @Json(name = "name") val name: String,
    @Json(name = "description") val description: String? = null,
    @Json(name = "privacy") val privacy: String? = "private",
    @Json(name = "display_numbers") val displayNumbers: Boolean? = false,
    @Json(name = "allow_comments") val allowComments: Boolean? = true,
    @Json(name = "item_count") val itemCount: Int = 0,
    @Json(name = "ids") val ids: TraktIds
)

@JsonClass(generateAdapter = true)
data class TraktListItem(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "rank") val rank: Int? = null,
    @Json(name = "listed_at") val listedAt: String? = null,
    @Json(name = "type") val type: String,
    @Json(name = "movie") val movie: TraktMovie? = null,
    @Json(name = "show") val show: TraktShow? = null,
    @Json(name = "episode") val episode: TraktEpisode? = null
)

// ==========================================
// 6. Scrobble Models
// ==========================================

@JsonClass(generateAdapter = true)
data class TraktScrobblePayload(
    @field:Json(name = "movie") val movie: TraktMovie? = null,
    @field:Json(name = "show") val show: TraktShow? = null,
    @field:Json(name = "episode") val episode: TraktEpisode? = null,
    @field:Json(name = "progress") val progress: Float,
    @field:Json(name = "app_version") val appVersion: String = "2.2",
    @field:Json(name = "app_date") val appDate: String = "2026-03-31"
)

@JsonClass(generateAdapter = true)
data class TraktScrobbleResponse(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "action") val action: String? = null,
    @Json(name = "progress") val progress: Float? = null,
    @Json(name = "movie") val movie: TraktMovie? = null,
    @Json(name = "episode") val episode: TraktEpisode? = null
)
