package com.tivipro.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.tivipro.model.AuthResponse
import com.tivipro.model.Category
import com.tivipro.model.CategoryType
import com.tivipro.model.Episode
import com.tivipro.model.EpgProgram
import com.tivipro.model.LiveChannel
import com.tivipro.model.Series
import com.tivipro.model.SportsEvent
import com.tivipro.model.VodMovie
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class DataSourceMode {
    MOCK,
    XTREAM,
    M3U
}

enum class EpgSourceMode {
    TIVIPRO,
    PROVIDER
}

enum class WatchStatus {
    NONE,
    IN_PROGRESS,
    COMPLETED
}

fun formatTimeMs(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).coerceAtLeast(0)
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

data class XtreamServerAccount(
    val serverUrl: String,
    val username: String,
    val password: String,
    val authResponse: AuthResponse? = null
)

data class SearchResult(
    val channels: List<LiveChannel> = emptyList(),
    val movies: List<VodMovie> = emptyList(),
    val series: List<Series> = emptyList()
)

interface DataRepository {
    val isLoggedIn: StateFlow<Boolean>
    val activeMode: StateFlow<DataSourceMode>
    val activeXtreamAccount: StateFlow<XtreamServerAccount?>
    val activePlaylist: StateFlow<com.tivipro.model.SavedPlaylist?>
    val isDohEnabled: StateFlow<Boolean>
    val epgSourceMode: StateFlow<EpgSourceMode>
    val isPremium: StateFlow<Boolean>

    fun setDohEnabled(enabled: Boolean)
    fun setEpgSourceMode(mode: EpgSourceMode)
    fun setPremiumStatus(isPremium: Boolean)
    fun isTrialActive(context: Context? = null): Boolean
    fun getTrialRemainingHours(context: Context? = null): Int
    fun getOkHttpClient(): okhttp3.OkHttpClient
    fun getPlayerOkHttpClient(): okhttp3.OkHttpClient

    fun saveSession(serverUrl: String, username: String, pass: String, authResponse: AuthResponse? = null)
    fun clearSession()

    suspend fun setMode(mode: DataSourceMode)
    suspend fun connectXtreamServer(serverUrl: String, username: String, password: String): Result<AuthResponse>
    suspend fun loadM3uFromUrl(url: String): Result<Unit>
    suspend fun loadM3uFromText(content: String): Result<Unit>

    suspend fun getLiveCategories(): List<Category>
    suspend fun getLiveChannels(categoryId: String? = null): List<LiveChannel>
    suspend fun getVodCategories(): List<Category>
    suspend fun getVodMovies(categoryId: String? = null): List<VodMovie>
    suspend fun getSeriesCategories(): List<Category>
    suspend fun getSeriesList(categoryId: String? = null): List<Series>
    suspend fun getSeriesEpisodes(seriesId: String): List<Episode>
    suspend fun getEpgForChannel(channelId: String, streamId: String? = null, forceProvider: Boolean = false): List<EpgProgram>
    suspend fun getSportsEvents(): List<SportsEvent>

    suspend fun searchContent(query: String): SearchResult
    fun toggleFavoriteChannel(channelId: String)
    fun toggleFavoriteMovie(movieId: String)
    fun toggleFavoriteSeries(seriesId: String)
    fun getFavoriteChannels(): List<LiveChannel>
    fun getFavoriteMovies(): List<VodMovie>
    fun getFavoriteSeries(): List<Series>

    fun addRecentChannel(channelId: String)
    fun getRecentChannels(): List<LiveChannel>
    fun clearRecentChannels()

    val watchedItemIdsFlow: kotlinx.coroutines.flow.StateFlow<Set<String>>
    fun markWatched(id: String)
    fun unmarkWatched(id: String)
    fun isWatched(id: String): Boolean
    fun isMovieWatched(movie: VodMovie): Boolean
    fun isEpisodeWatched(seriesTmdbId: Long?, seriesTitle: String?, episode: Episode): Boolean
    fun saveTmdbIdForMovie(movieId: String, tmdbId: Long)
    fun getTmdbIdForMovie(movieId: String): Long?
    fun saveTmdbIdForSeries(seriesId: String, tmdbId: Long)
    fun getTmdbIdForSeries(seriesId: String): Long?
    fun updateTraktWatchedSet(newSet: Set<String>)
    fun getTraktWatchedSet(): Set<String>
    fun getWatchedIds(): Set<String>
    fun markEpisodeWatched(seriesId: String, episodeId: String)
    fun getNextUnwatchedEpisode(seriesId: String, episodes: List<Episode>): Episode?
    fun isSeriesStartedAndUnfinished(seriesId: String, episodes: List<Episode>): Boolean
    fun getMovieWatchStatus(movieId: String): WatchStatus
    fun getMovieWatchStatus(movie: VodMovie): WatchStatus
    fun getSeriesWatchStatus(seriesId: String, episodes: List<Episode>): WatchStatus
    fun getSeriesWatchStatus(series: Series, episodes: List<Episode>): WatchStatus
    fun getEpisodeWatchStatus(episodeId: String): WatchStatus

    fun savePlaybackPosition(id: String, positionMs: Long, durationMs: Long)
    fun getPlaybackPosition(id: String): Long
    fun getPlaybackDuration(id: String): Long
    fun clearPlaybackPosition(id: String)

    suspend fun refreshData()
    fun getHiddenCategoryIds(): Set<String>
    fun toggleCategoryHidden(categoryId: String)
    fun setAllCategoriesHidden(categoryIds: List<String>, hideAll: Boolean)
    suspend fun getAllLiveCategories(): List<Category>
    fun getCategoryOrder(): List<String>
    fun saveCategoryOrder(order: List<String>)
    fun exportBackupToJson(): String
    fun importBackupFromJson(jsonStr: String): Boolean

    fun getPersistentCastIndex(): Map<String, Set<String>>
    fun saveCastForTitle(itemId: String, actorNames: Set<String>, tmdbId: Long? = null)
    fun cleanupCastIndex(validItemIds: Set<String>)

    fun getSavedPlaylists(): List<com.tivipro.model.SavedPlaylist>
    fun getMaxAllowedPlaylists(): Int
    fun savePlaylist(playlist: com.tivipro.model.SavedPlaylist)
    fun deletePlaylist(playlistId: String)
    suspend fun switchPlaylist(playlistId: String): Boolean
    suspend fun getCatchupChannels(): List<LiveChannel>
    fun buildCatchupStreamUrl(streamId: String, startTimestampSec: Long, durationMinutes: Long): String
}

class DataRepositoryImpl private constructor(
    context: Context? = null,
    private val xtreamRepository: XtreamRepository = XtreamRepositoryImpl(),
    private val m3uRepository: M3URepository = M3URepositoryImpl(),
    private val sportsRepository: SportsRepository = SportsRepositoryImpl()
) : DataRepository {

    companion object {
        @Volatile
        private var instance: DataRepositoryImpl? = null

        fun getInstance(context: Context): DataRepositoryImpl {
            return instance ?: synchronized(this) {
                instance ?: DataRepositoryImpl(context.applicationContext).also { instance = it }
            }
        }

        fun createForTest(): DataRepositoryImpl {
            return DataRepositoryImpl()
        }
    }

    private val appContext: Context? = context ?: run {
        try { com.tivipro.TiviProApplication.instance } catch (_: Exception) { null }
    }

    private val durablePrefs: SharedPreferences? by lazy {
        appContext?.getSharedPreferences("tivipro_session", Context.MODE_PRIVATE)
    }

    private val prefs: SharedPreferences by lazy {
        appContext?.let { ctx ->
            createOrRecoverPrefs(ctx)
        } ?: testPrefs ?: InMemorySharedPreferences().also { testPrefs = it }
    }
    private var testPrefs: SharedPreferences? = null

    private class InMemorySharedPreferences : SharedPreferences {
        private val map = mutableMapOf<String, Any?>()

        override fun getAll(): Map<String, *> = map.toMap()
        override fun getString(key: String, defValue: String?): String? = (map[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = (map[key] as? Set<String>) ?: defValues
        override fun getInt(key: String, defValue: Int): Int = (map[key] as? Int) ?: defValue
        override fun getLong(key: String, defValue: Long): Long = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = Editor()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        inner class Editor : SharedPreferences.Editor {
            private val changes = mutableMapOf<String, Any?>()
            private val removes = mutableSetOf<String>()

            override fun putString(key: String, value: String?): SharedPreferences.Editor { changes[key] = value; return this }
            override fun putStringSet(key: String, values: Set<String>?): SharedPreferences.Editor { changes[key] = values; return this }
            override fun putInt(key: String, value: Int): SharedPreferences.Editor { changes[key] = value; return this }
            override fun putLong(key: String, value: Long): SharedPreferences.Editor { changes[key] = value; return this }
            override fun putFloat(key: String, value: Float): SharedPreferences.Editor { changes[key] = value; return this }
            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor { changes[key] = value; return this }
            override fun remove(key: String): SharedPreferences.Editor { removes.add(key); return this }
            override fun clear(): SharedPreferences.Editor { map.clear(); return this }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                removes.forEach { map.remove(it) }
                map.putAll(changes)
            }
        }
    }

    private fun createOrRecoverPrefs(ctx: Context): SharedPreferences {
        val durable = ctx.getSharedPreferences("tivipro_session", Context.MODE_PRIVATE)
        return try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(ctx)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            val enc = androidx.security.crypto.EncryptedSharedPreferences.create(
                ctx,
                "tivipro_secure_session",
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            migrateBackupIfEmpty(durable, enc)
            enc
        } catch (_: Exception) {
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    ctx.deleteSharedPreferences("tivipro_secure_session")
                }
            } catch (_: Exception) {}
            durable
        }
    }

    private fun migrateBackupIfEmpty(source: SharedPreferences, target: SharedPreferences) {
        val srcUser = source.getString("username", "") ?: ""
        val tgtUser = target.getString("username", "") ?: ""
        if (srcUser.isNotBlank() && tgtUser.isBlank()) {
            val editor = target.edit()
            source.all.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> @Suppress("UNCHECKED_CAST") editor.putStringSet(key, value as Set<String>)
                }
            }
            editor.apply()
        }
    }

    private fun saveDurableBackup(action: (SharedPreferences.Editor) -> Unit) {
        durablePrefs?.let { p ->
            try {
                val editor = p.edit()
                action(editor)
                editor.apply()
            } catch (_: Exception) {}
        }
    }

    private val _isLoggedIn = MutableStateFlow(
        (!prefs?.getString("username", "").isNullOrBlank() && !prefs?.getString("password", "").isNullOrBlank()) ||
        !prefs?.getString("m3u_url", "").isNullOrBlank() ||
        prefs?.getBoolean("is_logged_in", false) == true
    )
    override val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _activeMode = MutableStateFlow(
        if (_isLoggedIn.value) {
            val savedMode = prefs?.getString("data_source_mode", "XTREAM")
            if (savedMode == "M3U" || (!prefs?.getString("m3u_url", "").isNullOrBlank() && prefs?.getString("username", "").isNullOrBlank())) {
                DataSourceMode.M3U
            } else {
                DataSourceMode.XTREAM
            }
        } else {
            DataSourceMode.MOCK
        }
    )
    override val activeMode: StateFlow<DataSourceMode> = _activeMode.asStateFlow()

    private val _activeXtreamAccount = MutableStateFlow<XtreamServerAccount?>(
        if (_isLoggedIn.value) {
            val savedServer = prefs?.getString("server_url", "") ?: ""
            val savedUser = prefs?.getString("username", "") ?: ""
            val savedPass = prefs?.getString("password", "") ?: ""
            XtreamServerAccount(savedServer, savedUser, savedPass)
        } else null
    )
    override val activeXtreamAccount: StateFlow<XtreamServerAccount?> = _activeXtreamAccount.asStateFlow()

    private val _activePlaylist = MutableStateFlow<com.tivipro.model.SavedPlaylist?>(null)
    override val activePlaylist: StateFlow<com.tivipro.model.SavedPlaylist?> = _activePlaylist.asStateFlow()

    init {
        val savedDoh = prefs?.getBoolean("doh_enabled", true) ?: true
        com.tivipro.data.network.NetworkModule.setDohEnabled(savedDoh)
    }

    override val isDohEnabled: StateFlow<Boolean> = com.tivipro.data.network.NetworkModule.isDohEnabled

    override fun setDohEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("doh_enabled", enabled)?.apply()
        com.tivipro.data.network.NetworkModule.setDohEnabled(enabled)
    }

    private val _epgSourceMode = MutableStateFlow<EpgSourceMode>(
        if (prefs?.getString("epg_source_mode", "TIVIPRO") == "PROVIDER") EpgSourceMode.PROVIDER else EpgSourceMode.TIVIPRO
    )
    override val epgSourceMode: StateFlow<EpgSourceMode> = _epgSourceMode.asStateFlow()

    override fun setEpgSourceMode(mode: EpgSourceMode) {
        _epgSourceMode.value = mode
        prefs?.edit()?.putString("epg_source_mode", mode.name)?.apply()
    }

    override fun isTrialActive(context: Context?): Boolean {
        if (com.tivipro.BuildConfig.SOLO_GRATIS) return false
        val ctx = context ?: appContext ?: return false
        val prefsDev = try { ctx.getSharedPreferences("tivipro_device_prefs", Context.MODE_PRIVATE) } catch (_: Exception) { return false }
        var installMs = prefsDev.getLong("first_install_timestamp_ms", 0L)
        if (installMs == 0L) {
            installMs = System.currentTimeMillis()
            prefsDev.edit().putLong("first_install_timestamp_ms", installMs).apply()
        }
        val elapsedMs = System.currentTimeMillis() - installMs
        return elapsedMs in 0L..(72 * 3600 * 1000L)
    }

    override fun getTrialRemainingHours(context: Context?): Int {
        if (com.tivipro.BuildConfig.SOLO_GRATIS) return 0
        val ctx = context ?: appContext ?: return 0
        val prefsDev = try { ctx.getSharedPreferences("tivipro_device_prefs", Context.MODE_PRIVATE) } catch (_: Exception) { return 0 }
        val installMs = prefsDev.getLong("first_install_timestamp_ms", 0L)
        if (installMs == 0L) return 72
        val elapsedMs = System.currentTimeMillis() - installMs
        val remainingMs = (72 * 3600 * 1000L) - elapsedMs
        return (remainingMs / (3600 * 1000L)).toInt().coerceIn(0, 72)
    }

    private val _isPremium = MutableStateFlow<Boolean>(
        run {
            if (com.tivipro.BuildConfig.SOLO_GRATIS) {
                false
            } else {
                val deviceId = appContext?.let { com.tivipro.data.network.DeviceManager.getDeviceId(it) } ?: ""
                val expectedToken = if (deviceId.isNotBlank()) "active_${deviceId.hashCode()}" else ""
                val devToken = appContext?.getSharedPreferences("tivipro_device_prefs", Context.MODE_PRIVATE)?.getString("p_status_v2", "") ?: ""
                val sesToken = prefs.getString("p_status_v2", "") ?: ""
                val isTokenValid = (devToken == expectedToken && expectedToken.isNotBlank()) || (sesToken == expectedToken && expectedToken.isNotBlank())

                val savedIsPremium = (prefs.getBoolean("is_premium", false) == true ||
                appContext?.getSharedPreferences("tivipro_device_prefs", Context.MODE_PRIVATE)?.getBoolean("is_premium", false) == true) &&
                isTokenValid

                savedIsPremium || isTrialActive(appContext)
            }
        }
    )
    override val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    override fun setPremiumStatus(isPremium: Boolean) {
        val effectiveIsPremium = if (com.tivipro.BuildConfig.SOLO_GRATIS) false else (isPremium || isTrialActive(appContext))
        _isPremium.value = effectiveIsPremium
        val deviceId = appContext?.let { com.tivipro.data.network.DeviceManager.getDeviceId(it) } ?: ""
        val expectedToken = if (deviceId.isNotBlank()) "active_${deviceId.hashCode()}" else ""
        val tokenToSave = if (effectiveIsPremium) expectedToken else "inactive"

        prefs.edit()
            .putBoolean("is_premium", effectiveIsPremium)
            .putString("p_status_v2", tokenToSave)
            .apply()
        try {
            appContext?.getSharedPreferences("tivipro_device_prefs", Context.MODE_PRIVATE)
                ?.edit()
                ?.putBoolean("is_premium", effectiveIsPremium)
                ?.putString("p_status_v2", tokenToSave)
                ?.apply()
        } catch (_: Exception) {}

        if (!effectiveIsPremium) {
            val currentList = getSavedPlaylists()
            if (currentList.isNotEmpty()) {
                val activeIdx = currentList.indexOfFirst { it.isActive }
                val targetActiveIdx = if (activeIdx >= 0) activeIdx else 0
                val updatedList = currentList.mapIndexed { idx, pl ->
                    pl.copy(isActive = (idx == targetActiveIdx))
                }
                persistPlaylists(updatedList)
            }
        }
    }

    override fun getOkHttpClient(): okhttp3.OkHttpClient {
        return com.tivipro.data.network.NetworkModule.getOkHttpClient(isDohEnabled.value)
    }

    override fun getPlayerOkHttpClient(): okhttp3.OkHttpClient {
        return com.tivipro.data.network.NetworkModule.getPlayerOkHttpClient(isDohEnabled.value)
    }

    private var cachedM3uResult: com.tivipro.data.parser.M3UParseResult? = null

    private val favoriteChannelIds = mutableSetOf<String>().apply {
        addAll(prefs?.getStringSet("favorite_channel_ids", emptySet()) ?: emptySet())
    }
    private val favoriteMovieIds = mutableSetOf<String>().apply {
        addAll(prefs?.getStringSet("favorite_movie_ids", emptySet()) ?: emptySet())
    }
    private val favoriteSeriesIds = mutableSetOf<String>().apply {
        addAll(prefs?.getStringSet("favorite_series_ids", emptySet()) ?: emptySet())
    }

    // In-memory cache for loaded real data
    @Volatile private var xtreamLiveCategories = listOf<Category>()
    @Volatile private var xtreamLiveChannels = listOf<LiveChannel>()
    @Volatile private var xtreamVodCategories = listOf<Category>()
    @Volatile private var xtreamVodMovies = listOf<VodMovie>()
    @Volatile private var xtreamSeriesCategories = listOf<Category>()
    @Volatile private var xtreamSeriesList = listOf<Series>()

    override fun saveSession(serverUrl: String, username: String, pass: String, authResponse: AuthResponse?) {
        _isLoggedIn.value = true
        val acc = XtreamServerAccount(serverUrl, username, pass, authResponse)
        _activeXtreamAccount.value = acc
        _activeMode.value = DataSourceMode.XTREAM
        prefs?.edit()?.apply {
            putBoolean("is_logged_in", true)
            putString("server_url", serverUrl)
            putString("username", username)
            putString("password", pass)
            putString("data_source_mode", "XTREAM")
            apply()
        }
        saveDurableBackup { ed ->
            ed.putBoolean("is_logged_in", true)
                .putString("server_url", serverUrl)
                .putString("username", username)
                .putString("password", pass)
                .putString("data_source_mode", "XTREAM")
        }
    }

    override fun clearSession() {
        _isLoggedIn.value = false
        _activeXtreamAccount.value = null
        _activeMode.value = DataSourceMode.MOCK
        cachedM3uResult = null
        xtreamLiveCategories = emptyList()
        xtreamLiveChannels = emptyList()
        xtreamVodCategories = emptyList()
        xtreamVodMovies = emptyList()
        xtreamSeriesCategories = emptyList()
        xtreamSeriesList = emptyList()
        favoriteChannelIds.clear()
        favoriteMovieIds.clear()
        favoriteSeriesIds.clear()
        prefs?.edit()?.apply {
            putBoolean("is_logged_in", false)
            putString("server_url", "")
            putString("username", "")
            putString("password", "")
            putString("m3u_url", "")
            putString("data_source_mode", "MOCK")
            apply()
        }
        saveDurableBackup { ed ->
            ed.putBoolean("is_logged_in", false)
                .putString("server_url", "")
                .putString("username", "")
                .putString("password", "")
                .putString("m3u_url", "")
                .putString("data_source_mode", "MOCK")
        }
    }

    override suspend fun setMode(mode: DataSourceMode) {
        _activeMode.value = mode
        if (mode == DataSourceMode.MOCK) {
            clearSession()
        }
    }

    override suspend fun connectXtreamServer(
        serverUrl: String,
        username: String,
        password: String
    ): Result<AuthResponse> {
        val result = xtreamRepository.authenticate(serverUrl, username, password)
        result.onSuccess { auth ->
            saveSession(serverUrl, username, password, auth)

            // Pre-fetch categories and lists in background if authenticated
            runCatching {
                xtreamLiveCategories = xtreamRepository.getLiveCategories(serverUrl, username, password).getOrDefault(emptyList())
                xtreamLiveChannels = xtreamRepository.getLiveChannels(serverUrl, username, password).getOrDefault(emptyList())
                xtreamVodCategories = xtreamRepository.getVodCategories(serverUrl, username, password).getOrDefault(emptyList())
                xtreamVodMovies = xtreamRepository.getVodMovies(serverUrl, username, password).getOrDefault(emptyList())
                xtreamSeriesCategories = xtreamRepository.getSeriesCategories(serverUrl, username, password).getOrDefault(emptyList())
                xtreamSeriesList = xtreamRepository.getSeriesList(serverUrl, username, password).getOrDefault(emptyList())
            }
        }
        return result
    }

    override suspend fun loadM3uFromUrl(url: String): Result<Unit> {
        val result = m3uRepository.fetchAndParseFromUrl(url)
        return result.map { parseResult ->
            cachedM3uResult = parseResult
            _activeMode.value = DataSourceMode.M3U
            _isLoggedIn.value = true
            prefs?.edit()?.apply {
                putBoolean("is_logged_in", true)
                putString("m3u_url", url)
                putString("data_source_mode", "M3U")
                apply()
            }
        }
    }

    override suspend fun loadM3uFromText(content: String): Result<Unit> {
        val result = m3uRepository.parseFromText(content)
        return result.map { parseResult ->
            cachedM3uResult = parseResult
            _activeMode.value = DataSourceMode.M3U
        }
    }

    override fun getHiddenCategoryIds(): Set<String> {
        return prefs?.getStringSet("hidden_category_ids", emptySet()) ?: emptySet()
    }

    override fun exportBackupToJson(): String {
        val json = org.json.JSONObject().apply {
            put("category_order", prefs?.getString("category_order", ""))
            put("server_url", prefs?.getString("server_url", ""))
            put("username", prefs?.getString("username", ""))
            put("password", prefs?.getString("password", ""))
            put("data_source_mode", prefs?.getString("data_source_mode", "XTREAM"))
            put("m3u_url", prefs?.getString("m3u_url", ""))
            put("is_logged_in", prefs?.getBoolean("is_logged_in", false) == true)

            val hiddenSet = prefs?.getStringSet("hidden_category_ids", emptySet()) ?: emptySet()
            put("hidden_category_ids", org.json.JSONArray(hiddenSet))

            val favChannels = favoriteChannelIds
            put("favorite_channels", org.json.JSONArray(favChannels))

            val favMovies = favoriteMovieIds
            put("favorite_movies", org.json.JSONArray(favMovies))

            val favSeries = favoriteSeriesIds
            put("favorite_series", org.json.JSONArray(favSeries))

            val playlistsJsonStr = prefs?.getString("saved_playlists_json", "") ?: ""
            if (playlistsJsonStr.isNotBlank()) {
                try {
                    put("saved_playlists", org.json.JSONArray(playlistsJsonStr))
                } catch (_: Exception) {
                    put("saved_playlists_str", playlistsJsonStr)
                }
            }
        }
        return json.toString()
    }

    override fun importBackupFromJson(jsonStr: String): Boolean {
        return try {
            if (jsonStr.isBlank()) return false
            val json = org.json.JSONObject(jsonStr)

            val categoryOrder = json.optString("category_order", "")
            val serverUrl = json.optString("server_url", "")
            val username = json.optString("username", "")
            val password = json.optString("password", "")
            val dataSourceMode = json.optString("data_source_mode", "XTREAM")
            val m3uUrl = json.optString("m3u_url", "")
            val isLoggedIn = json.optBoolean("is_logged_in", true)

            val hiddenArray = json.optJSONArray("hidden_category_ids")
            val hiddenSet = mutableSetOf<String>()
            if (hiddenArray != null) {
                for (i in 0 until hiddenArray.length()) {
                    hiddenSet.add(hiddenArray.getString(i))
                }
            }

            val favChannelsArray = json.optJSONArray("favorite_channels")
            if (favChannelsArray != null) {
                favoriteChannelIds.clear()
                for (i in 0 until favChannelsArray.length()) {
                    favoriteChannelIds.add(favChannelsArray.getString(i))
                }
                prefs?.edit()?.putStringSet("favorite_channel_ids", favoriteChannelIds.toSet())?.apply()
            }

            val favMoviesArray = json.optJSONArray("favorite_movies")
            if (favMoviesArray != null) {
                favoriteMovieIds.clear()
                for (i in 0 until favMoviesArray.length()) {
                    favoriteMovieIds.add(favMoviesArray.getString(i))
                }
                prefs?.edit()?.putStringSet("favorite_movie_ids", favoriteMovieIds.toSet())?.apply()
            }

            val favSeriesArray = json.optJSONArray("favorite_series")
            if (favSeriesArray != null) {
                favoriteSeriesIds.clear()
                for (i in 0 until favSeriesArray.length()) {
                    favoriteSeriesIds.add(favSeriesArray.getString(i))
                }
                prefs?.edit()?.putStringSet("favorite_series_ids", favoriteSeriesIds.toSet())?.apply()
            }

            val playlistsArray = json.optJSONArray("saved_playlists")
            val playlistsStr = json.optString("saved_playlists_str", "")

            val p = prefs
            if (p != null) {
                val editor = p.edit()
                if (categoryOrder.isNotBlank()) editor.putString("category_order", categoryOrder)
                if (serverUrl.isNotBlank()) editor.putString("server_url", serverUrl)
                if (username.isNotBlank()) editor.putString("username", username)
                if (password.isNotBlank()) editor.putString("password", password)
                if (dataSourceMode.isNotBlank()) editor.putString("data_source_mode", dataSourceMode)
                if (m3uUrl.isNotBlank()) editor.putString("m3u_url", m3uUrl)
                editor.putBoolean("is_logged_in", true)
                if (hiddenSet.isNotEmpty()) editor.putStringSet("hidden_category_ids", hiddenSet)
                if (playlistsArray != null) {
                    editor.putString("saved_playlists_json", playlistsArray.toString())
                } else if (playlistsStr.isNotBlank()) {
                    editor.putString("saved_playlists_json", playlistsStr)
                }
                editor.commit()
                saveDurableBackup { ed ->
                    if (serverUrl.isNotBlank()) ed.putString("server_url", serverUrl)
                    if (username.isNotBlank()) ed.putString("username", username)
                    if (password.isNotBlank()) ed.putString("password", password)
                    ed.putBoolean("is_logged_in", true)
                }
            }

            if (serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                saveSession(serverUrl, username, password)
            } else if (m3uUrl.isNotBlank()) {
                _isLoggedIn.value = true
                _activeMode.value = DataSourceMode.M3U
            } else if (getSavedPlaylists().isNotEmpty()) {
                _isLoggedIn.value = true
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    override fun toggleCategoryHidden(categoryId: String) {
        val current = getHiddenCategoryIds().toMutableSet()
        if (current.contains(categoryId)) {
            current.remove(categoryId)
        } else {
            current.add(categoryId)
        }
        prefs?.edit()?.putStringSet("hidden_category_ids", current)?.apply()
    }

    override fun setAllCategoriesHidden(categoryIds: List<String>, hideAll: Boolean) {
        val current = getHiddenCategoryIds().toMutableSet()
        if (hideAll) {
            current.addAll(categoryIds)
        } else {
            current.removeAll(categoryIds.toSet())
        }
        prefs?.edit()?.putStringSet("hidden_category_ids", current)?.apply()
    }

    override suspend fun refreshData() {
        if (_activeMode.value == DataSourceMode.M3U) {
            val savedM3uUrl = prefs?.getString("m3u_url", "") ?: ""
            if (savedM3uUrl.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val result = m3uRepository.fetchAndParseFromUrl(savedM3uUrl)
                        result.getOrNull()?.let { parseResult ->
                            cachedM3uResult = parseResult
                        }
                    }
                }
            }
            return
        }

        val acc = _activeXtreamAccount.value ?: run {
            val savedServer = prefs?.getString("server_url", "") ?: ""
            val savedUser = prefs?.getString("username", "") ?: ""
            val savedPass = prefs?.getString("password", "") ?: ""
            if (savedServer.isNotBlank() && savedUser.isNotBlank() && savedPass.isNotBlank()) {
                val newAcc = XtreamServerAccount(savedServer, savedUser, savedPass)
                _activeXtreamAccount.value = newAcc
                newAcc
            } else null
        } ?: return

        withContext(Dispatchers.IO) {
            runCatching {
                // Obligatory real HTTP network authentication handshake on launch
                val authResult = xtreamRepository.authenticate(acc.serverUrl, acc.username, acc.password)
                val authRes = authResult.getOrNull()

                if (authRes != null && authRes.userInfo?.auth == 1) {
                    _activeXtreamAccount.value = acc.copy(authResponse = authRes)
                    _isLoggedIn.value = true
                    prefs?.edit()?.putBoolean("is_logged_in", true)?.apply()
                } else if (authRes != null && authRes.userInfo?.auth == 0) {
                    _isLoggedIn.value = false
                    prefs?.edit()?.putBoolean("is_logged_in", false)?.apply()
                    return@runCatching
                } else if (authRes != null) {
                    _activeXtreamAccount.value = acc.copy(authResponse = authRes)
                }

                coroutineScope {
                    val liveCatsDeferred = async { xtreamRepository.getLiveCategories(acc.serverUrl, acc.username, acc.password).getOrDefault(emptyList()) }
                    val liveChsDeferred = async { xtreamRepository.getLiveChannels(acc.serverUrl, acc.username, acc.password).getOrDefault(emptyList()) }
                    val vodCatsDeferred = async { xtreamRepository.getVodCategories(acc.serverUrl, acc.username, acc.password).getOrDefault(emptyList()) }
                    val vodMovsDeferred = async { xtreamRepository.getVodMovies(acc.serverUrl, acc.username, acc.password).getOrDefault(emptyList()) }
                    val serCatsDeferred = async { xtreamRepository.getSeriesCategories(acc.serverUrl, acc.username, acc.password).getOrDefault(emptyList()) }
                    val serListDeferred = async { xtreamRepository.getSeriesList(acc.serverUrl, acc.username, acc.password).getOrDefault(emptyList()) }

                    val liveCats = liveCatsDeferred.await()
                    val liveChs = liveChsDeferred.await()
                    val vodCats = vodCatsDeferred.await()
                    val vodMovs = vodMovsDeferred.await()
                    val serCats = serCatsDeferred.await()
                    val serList = serListDeferred.await()

                    if (liveCats.isNotEmpty()) xtreamLiveCategories = liveCats
                    if (liveChs.isNotEmpty()) xtreamLiveChannels = liveChs
                    if (vodCats.isNotEmpty()) xtreamVodCategories = vodCats
                    if (vodMovs.isNotEmpty()) xtreamVodMovies = vodMovs
                    if (serCats.isNotEmpty()) xtreamSeriesCategories = serCats
                    if (serList.isNotEmpty()) xtreamSeriesList = serList
                }
            }
        }
    }

    override fun getCategoryOrder(): List<String> {
        val raw = prefs?.getString("category_order", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
    }

    override fun saveCategoryOrder(order: List<String>) {
        prefs?.edit()?.putString("category_order", order.joinToString(","))?.apply()
    }

    override suspend fun getAllLiveCategories(): List<Category> {
        val rawCats = when (_activeMode.value) {
            DataSourceMode.MOCK -> emptyList()
            DataSourceMode.XTREAM -> {
                if (xtreamLiveCategories.isNotEmpty()) xtreamLiveCategories
                else {
                    val acc = _activeXtreamAccount.value ?: return emptyList()
                    xtreamRepository.getLiveCategories(acc.serverUrl, acc.username, acc.password)
                        .getOrDefault(emptyList())
                        .also { xtreamLiveCategories = it }
                }
            }
            DataSourceMode.M3U -> {
                cachedM3uResult?.categories?.filter { it.type == CategoryType.LIVE } ?: emptyList()
            }
        }
        val order = if (isPremium.value) getCategoryOrder() else emptyList()
        return if (order.isNotEmpty()) {
            rawCats.sortedBy { cat ->
                val idx = order.indexOf(cat.id)
                if (idx >= 0) idx else 999
            }
        } else {
            rawCats
        }
    }

    override suspend fun getLiveCategories(): List<Category> {
        val hidden = getHiddenCategoryIds()
        val allCats = getAllLiveCategories()
        return allCats.filter { !hidden.contains(it.id) }
    }

    override suspend fun getLiveChannels(categoryId: String?): List<LiveChannel> {
        val hidden = getHiddenCategoryIds()
        val rawChannels = when (_activeMode.value) {
            DataSourceMode.MOCK -> emptyList()
            DataSourceMode.XTREAM -> {
                val acc = _activeXtreamAccount.value ?: run {
                    val savedServer = prefs?.getString("server_url", "") ?: ""
                    val savedUser = prefs?.getString("username", "") ?: ""
                    val savedPass = prefs?.getString("password", "") ?: ""
                    if (savedServer.isNotBlank() && savedUser.isNotBlank() && savedPass.isNotBlank()) {
                        val newAcc = XtreamServerAccount(savedServer, savedUser, savedPass)
                        _activeXtreamAccount.value = newAcc
                        newAcc
                    } else null
                }
                if (acc != null && xtreamLiveChannels.isEmpty()) {
                    xtreamLiveChannels = xtreamRepository.getLiveChannels(acc.serverUrl, acc.username, acc.password)
                        .getOrDefault(emptyList())
                }
                xtreamLiveChannels
            }
            DataSourceMode.M3U -> {
                if (cachedM3uResult == null || cachedM3uResult?.liveChannels.isNullOrEmpty()) {
                    val savedM3uUrl = prefs?.getString("m3u_url", "") ?: ""
                    if (savedM3uUrl.isNotBlank()) {
                        runCatching {
                            val res = m3uRepository.fetchAndParseFromUrl(savedM3uUrl)
                            res.getOrNull()?.let { parseResult ->
                                cachedM3uResult = parseResult
                            }
                        }
                    }
                }
                cachedM3uResult?.liveChannels ?: emptyList()
            }
        }

        val visibleChannels = if (hidden.isEmpty() || rawChannels.all { hidden.contains(it.categoryId) }) {
            rawChannels
        } else {
            rawChannels.filter { !hidden.contains(it.categoryId) }
        }

        val filtered = if (categoryId.isNullOrBlank()) {
            visibleChannels
        } else {
            visibleChannels.filter { it.categoryId == categoryId }
        }

        return filtered.map { ch ->
            ch.copy(
                isFavorite = favoriteChannelIds.contains(ch.id)
            )
        }
    }

    override suspend fun getCatchupChannels(): List<LiveChannel> {
        val hidden = getHiddenCategoryIds()
        val allChannels = getLiveChannels()
        return allChannels.filter { it.tvArchive == 1 && !hidden.contains(it.categoryId) }
    }

    override fun buildCatchupStreamUrl(streamId: String, startTimestampSec: Long, durationMinutes: Long): String {
        val acc = _activeXtreamAccount.value ?: return ""
        return xtreamRepository.buildCatchupStreamUrl(
            acc.serverUrl, acc.username, acc.password, streamId, startTimestampSec, durationMinutes
        )
    }

    override suspend fun getVodCategories(): List<Category> {
        val rawCats = when (_activeMode.value) {
            DataSourceMode.MOCK -> emptyList()
            DataSourceMode.XTREAM -> {
                if (xtreamVodCategories.isNotEmpty()) xtreamVodCategories
                else {
                    val acc = _activeXtreamAccount.value ?: return emptyList()
                    xtreamRepository.getVodCategories(acc.serverUrl, acc.username, acc.password)
                        .getOrDefault(emptyList())
                        .also { xtreamVodCategories = it }
                }
            }
            DataSourceMode.M3U -> {
                cachedM3uResult?.categories?.filter { it.type == CategoryType.VOD } ?: emptyList()
            }
        }
        val order = if (isPremium.value) getCategoryOrder() else emptyList()
        return if (order.isNotEmpty()) {
            rawCats.sortedBy { cat ->
                val idx = order.indexOf(cat.id)
                if (idx >= 0) idx else 999
            }
        } else rawCats
    }

    override suspend fun getVodMovies(categoryId: String?): List<VodMovie> {
        val rawMovies = when (_activeMode.value) {
            DataSourceMode.MOCK -> emptyList()
            DataSourceMode.XTREAM -> {
                val acc = _activeXtreamAccount.value
                if (acc != null && xtreamVodMovies.isEmpty()) {
                    xtreamVodMovies = xtreamRepository.getVodMovies(acc.serverUrl, acc.username, acc.password)
                        .getOrDefault(emptyList())
                }
                xtreamVodMovies
            }
            DataSourceMode.M3U -> {
                cachedM3uResult?.vodMovies ?: emptyList()
            }
        }

        val filtered = if (categoryId.isNullOrBlank()) {
            rawMovies
        } else {
            rawMovies.filter { it.categoryId == categoryId }
        }

        val castIndex = getPersistentCastIndex()
        return filtered.map { m ->
            val savedTmdbId = getTmdbIdForMovie(m.id) ?: m.tmdbId
            val savedCastNames = castIndex[m.id]
            val mergedCast = if (!savedCastNames.isNullOrEmpty() && m.cast.isEmpty()) {
                savedCastNames.map { com.tivipro.model.CastMember(name = it) }
            } else m.cast

            m.copy(
                isFavorite = favoriteMovieIds.contains(m.id),
                tmdbId = savedTmdbId,
                cast = mergedCast
            )
        }
    }

    override suspend fun getSeriesCategories(): List<Category> {
        val rawCats = when (_activeMode.value) {
            DataSourceMode.MOCK -> emptyList()
            DataSourceMode.XTREAM -> {
                if (xtreamSeriesCategories.isNotEmpty()) xtreamSeriesCategories
                else {
                    val acc = _activeXtreamAccount.value ?: run {
                        val savedServer = prefs?.getString("server_url", "") ?: ""
                        val savedUser = prefs?.getString("username", "") ?: ""
                        val savedPass = prefs?.getString("password", "") ?: ""
                        if (savedServer.isNotBlank() && savedUser.isNotBlank() && savedPass.isNotBlank()) {
                            val newAcc = XtreamServerAccount(savedServer, savedUser, savedPass)
                            _activeXtreamAccount.value = newAcc
                            newAcc
                        } else null
                    } ?: return emptyList()
                    xtreamRepository.getSeriesCategories(acc.serverUrl, acc.username, acc.password)
                        .getOrDefault(emptyList())
                        .also { xtreamSeriesCategories = it }
                }
            }
            DataSourceMode.M3U -> {
                cachedM3uResult?.categories?.filter { it.type == CategoryType.SERIES } ?: emptyList()
            }
        }
        val order = if (isPremium.value) getCategoryOrder() else emptyList()
        return if (order.isNotEmpty()) {
            rawCats.sortedBy { cat ->
                val idx = order.indexOf(cat.id)
                if (idx >= 0) idx else 999
            }
        } else rawCats
    }

    override suspend fun getSeriesList(categoryId: String?): List<Series> {
        val rawSeries = when (_activeMode.value) {
            DataSourceMode.MOCK -> emptyList()
            DataSourceMode.XTREAM -> {
                val acc = _activeXtreamAccount.value ?: run {
                    val savedServer = prefs?.getString("server_url", "") ?: ""
                    val savedUser = prefs?.getString("username", "") ?: ""
                    val savedPass = prefs?.getString("password", "") ?: ""
                    if (savedServer.isNotBlank() && savedUser.isNotBlank() && savedPass.isNotBlank()) {
                        val newAcc = XtreamServerAccount(savedServer, savedUser, savedPass)
                        _activeXtreamAccount.value = newAcc
                        newAcc
                    } else null
                }
                if (acc != null && xtreamSeriesList.isEmpty()) {
                    xtreamSeriesList = xtreamRepository.getSeriesList(acc.serverUrl, acc.username, acc.password)
                        .getOrDefault(emptyList())
                }
                xtreamSeriesList
            }
            DataSourceMode.M3U -> {
                cachedM3uResult?.seriesList ?: emptyList()
            }
        }

        val filtered = if (categoryId.isNullOrBlank()) {
            rawSeries
        } else {
            rawSeries.filter { it.categoryId == categoryId }
        }

        val castIndex = getPersistentCastIndex()
        return filtered.map { s ->
            val savedTmdbId = getTmdbIdForSeries(s.id) ?: s.tmdbId
            val savedCastNames = castIndex[s.id]
            val mergedCast = if (!savedCastNames.isNullOrEmpty() && s.cast.isEmpty()) {
                savedCastNames.map { com.tivipro.model.CastMember(name = it) }
            } else s.cast

            s.copy(
                isFavorite = favoriteSeriesIds.contains(s.id),
                tmdbId = savedTmdbId,
                cast = mergedCast
            )
        }
    }

    override suspend fun getSeriesEpisodes(seriesId: String): List<Episode> {
        if (_activeMode.value == DataSourceMode.XTREAM) {
            val acc = _activeXtreamAccount.value ?: run {
                val savedServer = prefs?.getString("server_url", "") ?: ""
                val savedUser = prefs?.getString("username", "") ?: ""
                val savedPass = prefs?.getString("password", "") ?: ""
                if (savedServer.isNotBlank() && savedUser.isNotBlank() && savedPass.isNotBlank()) {
                    val newAcc = XtreamServerAccount(savedServer, savedUser, savedPass)
                    _activeXtreamAccount.value = newAcc
                    newAcc
                } else null
            }
            if (acc != null) {
                val remote = xtreamRepository.getSeriesEpisodes(acc.serverUrl, acc.username, acc.password, seriesId)
                if (remote.isSuccess) {
                    val list = remote.getOrDefault(emptyList())
                    if (list.isNotEmpty()) return list
                }
            }
        }
        return emptyList()
    }

    private fun cleanChannelNameForEpg(rawName: String): String {
        var clean = rawName
            .replace(Regex("""(?i)^\s*(ES\b|ES\s*4k-?|ES\s*fhd-?|ES\s*hd-?|ES\||ES:|-|\[ES]|\bHD\b|\bFHD\b|\b4K\b|\bSD\b)\s*"""), "")
            .replace(Regex("""(?i)\s*(HD|FHD|4K|SD|\d+k|\.tv)$"""), "")
            .replace(Regex("""(?i)\bmovistar\b"""), "m+")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .lowercase()

        if (clean == "tve 1" || clean == "tve1" || clean == "la1" || clean == "la 1") clean = "la 1"
        if (clean == "tve 2" || clean == "tve2" || clean == "la2" || clean == "la 2") clean = "la 2"
        return clean
    }

    private fun isChannelMatch(cleanTarget: String, cleanXmlName: String): Boolean {
        if (cleanTarget.isBlank() || cleanXmlName.isBlank()) return false

        val t = cleanTarget.replace(" ", "")
        val x = cleanXmlName.replace(" ", "")
        if (t == x) return true

        if (cleanTarget == "ten" || cleanXmlName == "ten") {
            return cleanTarget == "ten" && cleanXmlName == "ten"
        }

        if (cleanTarget == "la 1" || cleanXmlName == "la 1") {
            return cleanTarget.startsWith("la 1") && cleanXmlName.startsWith("la 1")
        }
        if (cleanTarget == "la 2" || cleanXmlName == "la 2") {
            return cleanTarget.startsWith("la 2") && cleanXmlName.startsWith("la 2")
        }

        // Strict channel number matching (e.g. "m+ liga de campeones 1" vs "2")
        val targetNum = Regex("""\b(\d+)\b""").find(cleanTarget)?.value
        val xmlNum = Regex("""\b(\d+)\b""").find(cleanXmlName)?.value
        if (targetNum != null || xmlNum != null) {
            if (targetNum != xmlNum) return false
        }

        // Avoid matching generic short names (e.g. "m+", "es", "la", "tv")
        if (cleanTarget.length < 4 || cleanXmlName.length < 4) return false

        // For substring matches, both cleanTarget and cleanXmlName must share the primary name token
        // and not differ by key suffixes (like "2", "3", "360", "bar", "latam")
        val targetTokens = cleanTarget.split(" ").filter { it.isNotBlank() }
        val xmlTokens = cleanXmlName.split(" ").filter { it.isNotBlank() }

        if (targetTokens.size > 1 && xmlTokens.size > 1) {
            val targetLast = targetTokens.last()
            val xmlLast = xmlTokens.last()
            if (targetLast != xmlLast && (targetLast.length <= 3 || xmlLast.length <= 3)) {
                return false
            }
        }

        return t.contains(x) || x.contains(t)
    }

    override suspend fun getEpgForChannel(channelId: String, streamId: String?, forceProvider: Boolean): List<EpgProgram> = withContext(Dispatchers.IO) {
        if (forceProvider || _epgSourceMode.value == EpgSourceMode.PROVIDER) {
            if (_activeMode.value == DataSourceMode.XTREAM) {
                if (xtreamLiveChannels.isEmpty()) {
                    getLiveChannels()
                }
                val acc = _activeXtreamAccount.value
                if (acc != null) {
                    val targetChannel = xtreamLiveChannels.firstOrNull {
                        it.id == channelId || it.epgId == channelId || (streamId != null && (it.id == streamId || it.epgId == streamId))
                    }
                    val sId = targetChannel?.id ?: streamId ?: channelId
                    val result = xtreamRepository.getShortEpg(acc.serverUrl, acc.username, acc.password, sId, limit = 10)
                    if (result.isSuccess) {
                        val providerProgs = result.getOrDefault(emptyList())
                        val nowSec = System.currentTimeMillis() / 1000L
                        return@withContext providerProgs.map { p ->
                            val live = nowSec in p.startTimestamp..p.endTimestamp
                            val catchup = if (targetChannel != null && targetChannel.tvArchive == 1 && p.endTimestamp < nowSec) {
                                val durationMins = ((p.endTimestamp - p.startTimestamp) / 60L).coerceAtLeast(1L)
                                xtreamRepository.buildCatchupStreamUrl(acc.serverUrl, acc.username, acc.password, targetChannel.id, p.startTimestamp, durationMins)
                            } else null

                            p.copy(isLive = live, catchupUrl = catchup)
                        }.sortedBy { it.startTimestamp }
                    }
                }
            }
            return@withContext emptyList()
        }

        // Default or Fallback: TiviPro EPG (External DobleM EPG)
        try {
            val xmlTvResult = sportsRepository.getXmlTvData()
            if (xmlTvResult.programs.isEmpty()) return@withContext emptyList()

            if (xtreamLiveChannels.isEmpty()) {
                getLiveChannels()
            }

            val targetChannel = xtreamLiveChannels.firstOrNull { it.id == channelId || it.epgId == channelId || (streamId != null && it.epgId == streamId) }
            val acc = _activeXtreamAccount.value
            val rawName = targetChannel?.name ?: channelId
            val cleanedName = cleanChannelNameForEpg(rawName)
            val tvgId = targetChannel?.epgId

            val matchedXmlChannelIds = xmlTvResult.channels.entries.filter { (id, ch) ->
                id.equals(tvgId, ignoreCase = true) ||
                id.equals(channelId, ignoreCase = true) ||
                ch.displayNames.any { displayName ->
                    val cleanDisplay = cleanChannelNameForEpg(displayName)
                    isChannelMatch(cleanedName, cleanDisplay)
                }
            }.map { it.key }.toSet()

            val matchingProgs = xmlTvResult.programs.filter { p ->
                p.channelId == channelId || (tvgId != null && p.channelId == tvgId) || matchedXmlChannelIds.contains(p.channelId)
            }

            if (matchingProgs.isNotEmpty()) {
                val nowSec = System.currentTimeMillis() / 1000L
                return@withContext matchingProgs.map { p ->
                    val live = nowSec in p.startTimeSeconds..p.stopTimeSeconds
                    val catchup = if (targetChannel != null && targetChannel.tvArchive == 1 && acc != null && p.stopTimeSeconds < nowSec) {
                        val durationMins = ((p.stopTimeSeconds - p.startTimeSeconds) / 60L).coerceAtLeast(1L)
                        xtreamRepository.buildCatchupStreamUrl(acc.serverUrl, acc.username, acc.password, targetChannel.id, p.startTimeSeconds, durationMins)
                    } else null

                    EpgProgram(
                        id = "${p.channelId}_${p.startTimeSeconds}",
                        channelId = channelId,
                        title = p.title,
                        description = p.description ?: "",
                        startTimestamp = p.startTimeSeconds,
                        endTimestamp = p.stopTimeSeconds,
                        isLive = live,
                        catchupUrl = catchup
                    )
                }.sortedBy { it.startTimestamp }
            }
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun getSavedPlaylists(): List<com.tivipro.model.SavedPlaylist> {
        val jsonStr = prefs.getString("saved_playlists_json", "") ?: ""
        if (jsonStr.isBlank()) {
            val acc = _activeXtreamAccount.value
            if (acc != null && acc.serverUrl.isNotBlank()) {
                val defaultPl = com.tivipro.model.SavedPlaylist(
                    id = "default_1",
                    name = "Lista Principal",
                    mode = DataSourceMode.XTREAM,
                    serverUrl = acc.serverUrl,
                    username = acc.username,
                    password = acc.password,
                    isActive = true
                )
                val list = listOf(defaultPl)
                persistPlaylists(list)
                return list
            }
            return emptyList()
        }
        val res = parsePlaylistListJson(jsonStr)
        _activePlaylist.value = res.firstOrNull { it.isActive } ?: res.firstOrNull()
        return res
    }

    private fun escapeJsonStr(str: String?): String {
        if (str == null) return ""
        return str.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
    }

    private fun extractJsonField(jsonObjStr: String, fieldName: String): String {
        val pattern = Regex("""\"$fieldName\"\s*:\s*\"([^\"]*)\"""")
        val match = pattern.find(jsonObjStr)
        return match?.groupValues?.getOrNull(1) ?: ""
    }

    private fun parsePlaylistListJson(jsonStr: String): List<com.tivipro.model.SavedPlaylist> {
        if (jsonStr.isBlank()) return emptyList()
        val list = mutableListOf<com.tivipro.model.SavedPlaylist>()
        try {
            val array = org.json.JSONArray(jsonStr)
            if (array.length() > 0) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.optString("id", "")
                    val name = obj.optString("name", "")
                    val modeStr = obj.optString("mode", "XTREAM")
                    val mode = if (modeStr == "M3U") DataSourceMode.M3U else DataSourceMode.XTREAM
                    val serverUrl = obj.optString("serverUrl", "")
                    val username = obj.optString("username", "")
                    val password = obj.optString("password", "")
                    val m3uUrl = obj.optString("m3uUrl", "")
                    val isActive = obj.optBoolean("isActive", false)
                    if (id.isNotBlank()) {
                        list.add(
                            com.tivipro.model.SavedPlaylist(
                                id = id, name = name, mode = mode,
                                serverUrl = serverUrl, username = username, password = password,
                                m3uUrl = m3uUrl, isActive = isActive
                            )
                        )
                    }
                }
                if (list.isNotEmpty()) return list
            }
        } catch (_: Exception) {}

        try {
            val objectRegex = Regex("""\{[^}]*\}""")
            val matches = objectRegex.findAll(jsonStr)
            for (m in matches) {
                val objStr = m.value
                val id = extractJsonField(objStr, "id")
                val name = extractJsonField(objStr, "name")
                val modeStr = extractJsonField(objStr, "mode")
                val mode = if (modeStr == "M3U") DataSourceMode.M3U else DataSourceMode.XTREAM
                val serverUrl = extractJsonField(objStr, "serverUrl")
                val username = extractJsonField(objStr, "username")
                val password = extractJsonField(objStr, "password")
                val m3uUrl = extractJsonField(objStr, "m3uUrl")
                val isActive = objStr.contains("\"isActive\":true")
                if (id.isNotBlank()) {
                    list.add(
                        com.tivipro.model.SavedPlaylist(
                            id = id, name = name, mode = mode,
                            serverUrl = serverUrl, username = username, password = password,
                            m3uUrl = m3uUrl, isActive = isActive
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        return list
    }

    private fun persistPlaylists(list: List<com.tivipro.model.SavedPlaylist>) {
        try {
            val sb = StringBuilder("[")
            list.forEachIndexed { i, pl ->
                if (i > 0) sb.append(",")
                sb.append("{")
                sb.append("\"id\":\"").append(escapeJsonStr(pl.id)).append("\",")
                sb.append("\"name\":\"").append(escapeJsonStr(pl.name)).append("\",")
                sb.append("\"mode\":\"").append(pl.mode.name).append("\",")
                sb.append("\"serverUrl\":\"").append(escapeJsonStr(pl.serverUrl)).append("\",")
                sb.append("\"username\":\"").append(escapeJsonStr(pl.username)).append("\",")
                sb.append("\"password\":\"").append(escapeJsonStr(pl.password)).append("\",")
                sb.append("\"m3uUrl\":\"").append(escapeJsonStr(pl.m3uUrl)).append("\",")
                sb.append("\"isActive\":").append(pl.isActive)
                sb.append("}")
            }
            sb.append("]")
            prefs.edit().putString("saved_playlists_json", sb.toString()).apply()
        } catch (_: Exception) {}
    }

    override fun getMaxAllowedPlaylists(): Int = if (isPremium.value) 5 else 1

    override fun savePlaylist(playlist: com.tivipro.model.SavedPlaylist) {
        val currentList = getSavedPlaylists().toMutableList()
        val existingIndex = currentList.indexOfFirst { it.id == playlist.id }
        val maxAllowed = getMaxAllowedPlaylists()
        if (existingIndex >= 0) {
            currentList[existingIndex] = playlist
        } else {
            if (currentList.size >= maxAllowed) {
                if (!isPremium.value) {
                    throw IllegalStateException("La versión gratuita permite 1 lista. Pásate a Premium para añadir hasta 5.")
                } else {
                    throw IllegalStateException("Has alcanzado el límite máximo de 5 listas de reproducción.")
                }
            }
            currentList.add(playlist)
        }
        persistPlaylists(currentList)
    }

    override fun deletePlaylist(playlistId: String) {
        val currentList = getSavedPlaylists().filter { it.id != playlistId }
        persistPlaylists(currentList)
    }

    override suspend fun switchPlaylist(playlistId: String): Boolean {
        val currentList = getSavedPlaylists()
        val target = currentList.firstOrNull { it.id == playlistId } ?: return false

        val updatedList = currentList.map { pl ->
            pl.copy(isActive = pl.id == playlistId)
        }
        persistPlaylists(updatedList)

        _activePlaylist.value = target.copy(isActive = true)

        if (target.mode == DataSourceMode.XTREAM) {
            saveSession(target.serverUrl, target.username, target.password)
            val authRes = xtreamRepository.authenticate(target.serverUrl, target.username, target.password)
            if (authRes.isSuccess) {
                refreshData()
                return true
            }
        } else if (target.mode == DataSourceMode.M3U) {
            loadM3uFromUrl(target.m3uUrl)
            return true
        }
        return false
    }



    override suspend fun getSportsEvents(): List<SportsEvent> = withContext(Dispatchers.IO) {
        val channels = getLiveChannels()
        sportsRepository.getSportsEvents(channels)
    }

private val titleCleanCache = java.util.concurrent.ConcurrentHashMap<String, String>()

private fun cleanTitleRepo(rawTitle: String): String {
    if (rawTitle.isBlank()) return ""
    return titleCleanCache.getOrPut(rawTitle) {
        var t = rawTitle.trim()
        t = t.replace(Regex("""\[.*?]"""), " ")
        t = t.replace(Regex("""\((?:\d{4}|4K|2K|HD|FHD|UHD|1080p|720p|Castellano|ES|ESP|Multi|Dual|Latino|Sub|Subtitulado)\)""", RegexOption.IGNORE_CASE), " ")
        t = t.replace(Regex("""(?i)^(?:es|esp|spa|lat|dual|multi|4k|fhd|hd|sd|uhd|cine|cinema|vip|3d|\d{2,3})\s*[:|\-–—]\s*"""), "")
        t = t.replace(Regex("""\b(?:19|20)\d{2}\b"""), " ")
        t = t.replace(Regex("""(?i)\b(4k|fhd|hd|sd|uhd|hdr|1080p|720p|castellano|español|latino|dual|multi|subtitulado|sub|x264|x265|hevc|mkv|avi|mp4)\b"""), " ")
        t = t.replace(Regex("""^[\s\-–—:]+|[\s\-–—:]+$"""), "")
        t.replace(Regex("""\s+"""), " ").lowercase().trim()
    }
}

    override suspend fun searchContent(query: String): SearchResult = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext SearchResult()
        val q = query.trim().lowercase()

        val movies = getVodMovies(null)
        val series = getSeriesList(null)
        val channels = getLiveChannels(null)

        fun cleanTitle(raw: String): String {
            var title = raw.trim()
            title = title.replace(Regex("""(?i)^\s*\[?[a-z0-9_ -]{2,6}\]?\s*\|\s*"""), "")
            title = title.replace(Regex("""(?i)^\s*es\s*\|\s*"""), "")
            title = title.replace(Regex("""(?i)\s*[-–—]\s*[({\[]?\d{4}[)}\]]?\s*$"""), "")
            title = title.replace(Regex("""(?i)\s*[({\[]\d{4}[)}\]]\s*$"""), "")
            title = title.replace(Regex("""(?i)\s*[({\[]?\s*(?:4k|fhd|hd|sd|uhd|hdr|1080p|720p|castellano|español|latino|dual|multi|subtitulado|sub)[)}\]]?\s*$"""), "")
            return title.trim().lowercase()
        }

        val cleanQ = cleanTitle(query)

        val actorDetail = if (q.length >= 3) {
            try {
                com.tivipro.data.network.TmdbHelper.fetchTmdbPersonDetail(q)
            } catch (_: Exception) { null }
        } else null

        val actorKnownTitles: List<String> = actorDetail?.knownForMovies?.map { cleanTitle(it.title) } ?: emptyList()

        val matchingChannels = channels.filter { ch ->
            val cName = cleanTitle(ch.name)
            cName.contains(cleanQ) || cleanQ.contains(cName) || ch.name.lowercase().contains(q)
        }

        val matchingMovies = movies.filter { m ->
            val cName = cleanTitle(m.name)
            val matchesTitle = cName.contains(cleanQ) || cleanQ.contains(cName) || m.name.lowercase().contains(q)
            val matchesCast = m.cast.any { it.name.lowercase().contains(q) }
            val matchesDesc = m.description?.lowercase()?.contains(q) == true
            val matchesActorKnown = if (actorKnownTitles.isNotEmpty()) {
                actorKnownTitles.any { knownTitle ->
                    cName.contains(knownTitle) || knownTitle.contains(cName)
                }
            } else false
            matchesTitle || matchesCast || matchesDesc || matchesActorKnown
        }

        val matchingSeries = series.filter { s ->
            val cName = cleanTitle(s.name)
            val matchesTitle = cName.contains(cleanQ) || cleanQ.contains(cName) || s.name.lowercase().contains(q)
            val matchesCast = s.cast.any { it.name.lowercase().contains(q) }
            val matchesDesc = s.overview?.lowercase()?.contains(q) == true
            val matchesActorKnown = if (actorKnownTitles.isNotEmpty()) {
                actorKnownTitles.any { knownTitle ->
                    cName.contains(knownTitle) || knownTitle.contains(cName)
                }
            } else false
            matchesTitle || matchesCast || matchesDesc || matchesActorKnown
        }

        SearchResult(
            channels = matchingChannels,
            movies = matchingMovies,
            series = matchingSeries
        )
    }

    override fun toggleFavoriteChannel(channelId: String) {
        if (favoriteChannelIds.contains(channelId)) {
            favoriteChannelIds.remove(channelId)
        } else {
            favoriteChannelIds.add(channelId)
        }
        prefs?.edit()?.putStringSet("favorite_channel_ids", favoriteChannelIds.toSet())?.apply()
    }

    override fun toggleFavoriteMovie(movieId: String) {
        if (favoriteMovieIds.contains(movieId)) {
            favoriteMovieIds.remove(movieId)
        } else {
            favoriteMovieIds.add(movieId)
        }
        prefs?.edit()?.putStringSet("favorite_movie_ids", favoriteMovieIds.toSet())?.apply()
    }

    override fun toggleFavoriteSeries(seriesId: String) {
        if (favoriteSeriesIds.contains(seriesId)) {
            favoriteSeriesIds.remove(seriesId)
        } else {
            favoriteSeriesIds.add(seriesId)
        }
        prefs?.edit()?.putStringSet("favorite_series_ids", favoriteSeriesIds.toSet())?.apply()
    }

    override fun getFavoriteChannels(): List<LiveChannel> {
        return xtreamLiveChannels.filter { favoriteChannelIds.contains(it.id) }
            .map { it.copy(isFavorite = true) }
    }

    override fun getFavoriteMovies(): List<VodMovie> {
        return xtreamVodMovies.filter { favoriteMovieIds.contains(it.id) }
            .map { it.copy(isFavorite = true) }
    }

    override fun getFavoriteSeries(): List<Series> {
        return xtreamSeriesList.filter { favoriteSeriesIds.contains(it.id) }
            .map { it.copy(isFavorite = true) }
    }

    private val recentChannelIds = mutableListOf<String>().apply {
        val raw = prefs?.getString("recent_channel_ids_csv", "") ?: ""
        if (raw.isNotBlank()) {
            addAll(raw.split(",").filter { it.isNotBlank() })
        }
    }

    override fun addRecentChannel(channelId: String) {
        if (channelId.isBlank()) return
        recentChannelIds.remove(channelId)
        recentChannelIds.add(0, channelId)
        while (recentChannelIds.size > 5) {
            recentChannelIds.removeAt(recentChannelIds.size - 1)
        }
        prefs?.edit()?.putString("recent_channel_ids_csv", recentChannelIds.joinToString(","))?.apply()
    }

    override fun getRecentChannels(): List<LiveChannel> {
        val channels = xtreamLiveChannels
        return recentChannelIds.mapNotNull { id -> channels.firstOrNull { it.id == id } }
    }

    override fun clearRecentChannels() {
        recentChannelIds.clear()
        prefs?.edit()?.remove("recent_channel_ids_csv")?.apply()
    }

    private val watchedItemIds = mutableSetOf<String>().apply {
        addAll(prefs?.getStringSet("watched_item_ids", emptySet()) ?: emptySet())
    }
    private val _watchedItemIdsFlow = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(watchedItemIds.toSet())
    override val watchedItemIdsFlow: kotlinx.coroutines.flow.StateFlow<Set<String>> = _watchedItemIdsFlow.asStateFlow()

    private var cachedCastIndex: MutableMap<String, MutableSet<String>>? = null

    override fun getPersistentCastIndex(): Map<String, Set<String>> {
        if (cachedCastIndex == null) {
            val jsonStr = prefs?.getString("persistent_cast_index_json", "") ?: ""
            val map = mutableMapOf<String, MutableSet<String>>()
            if (jsonStr.isNotBlank()) {
                try {
                    val json = org.json.JSONObject(jsonStr)
                    val keys = json.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val arr = json.optJSONArray(k)
                        val set = mutableSetOf<String>()
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val v = arr.optString(i, "")
                                if (v.isNotBlank()) set.add(v)
                            }
                        }
                        if (set.isNotEmpty()) {
                            map[k] = set
                        }
                    }
                } catch (_: Exception) {}
            }
            cachedCastIndex = map
        }
        return cachedCastIndex ?: emptyMap()
    }

    override fun saveCastForTitle(itemId: String, actorNames: Set<String>, tmdbId: Long?) {
        if (itemId.isBlank() || actorNames.isEmpty()) return
        val map = getPersistentCastIndex().toMutableMap()
        val existing = map[itemId]?.toMutableSet() ?: mutableSetOf()
        val normalizedNames = actorNames.map { com.tivipro.data.network.SearchNormalization.normalizeText(it) }.filter { it.isNotBlank() }
        existing.addAll(normalizedNames)
        map[itemId] = existing
        cachedCastIndex = map.mapValues { it.value.toMutableSet() }.toMutableMap()

        if (tmdbId != null && tmdbId > 0) {
            if (itemId.startsWith("mov_") || itemId.contains("movie")) {
                saveTmdbIdForMovie(itemId, tmdbId)
            } else {
                saveTmdbIdForSeries(itemId, tmdbId)
            }
        }

        persistCastIndex(map)
    }

    override fun cleanupCastIndex(validItemIds: Set<String>) {
        if (validItemIds.isEmpty()) return
        val map = getPersistentCastIndex().toMutableMap()
        val initialSize = map.size
        map.keys.retainAll(validItemIds)
        if (map.size != initialSize) {
            cachedCastIndex = map.mapValues { it.value.toMutableSet() }.toMutableMap()
            persistCastIndex(map)
        }
    }

    private fun persistCastIndex(map: Map<String, Set<String>>) {
        try {
            val json = org.json.JSONObject()
            map.forEach { (k, set) ->
                json.put(k, org.json.JSONArray(set))
            }
            prefs?.edit()?.putString("persistent_cast_index_json", json.toString())?.apply()
        } catch (_: Exception) {}
    }

    private val playbackPositions = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val playbackDurations = java.util.concurrent.ConcurrentHashMap<String, Long>()

    override fun savePlaybackPosition(id: String, positionMs: Long, durationMs: Long) {
        if (id.isBlank()) return
        if (durationMs > 0 && (positionMs >= (durationMs * 0.95).toLong() || (durationMs - positionMs) < 15000L)) {
            markWatched(id)
            clearPlaybackPosition(id)
        } else if (positionMs > 5000L) {
            playbackPositions[id] = positionMs
            playbackDurations[id] = durationMs
            prefs?.edit()
                ?.putLong("playback_pos_$id", positionMs)
                ?.putLong("playback_dur_$id", durationMs)
                ?.apply()
        }
    }

    override fun getPlaybackPosition(id: String): Long {
        if (id.isBlank()) return 0L
        return playbackPositions.getOrPut(id) {
            prefs?.getLong("playback_pos_$id", 0L) ?: 0L
        }
    }

    override fun getPlaybackDuration(id: String): Long {
        if (id.isBlank()) return 0L
        return playbackDurations.getOrPut(id) {
            prefs?.getLong("playback_dur_$id", 0L) ?: 0L
        }
    }

    override fun clearPlaybackPosition(id: String) {
        if (id.isBlank()) return
        playbackPositions.remove(id)
        playbackDurations.remove(id)
        prefs?.edit()
            ?.remove("playback_pos_$id")
            ?.remove("playback_dur_$id")
            ?.apply()
    }

    private val tmdbMovieIds = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val tmdbSeriesIds = java.util.concurrent.ConcurrentHashMap<String, Long>()

    override fun saveTmdbIdForMovie(movieId: String, tmdbId: Long) {
        if (movieId.isBlank() || tmdbId <= 0L) return
        tmdbMovieIds[movieId] = tmdbId
        prefs?.edit()?.putLong("tmdb_id_movie_$movieId", tmdbId)?.apply()
    }

    override fun getTmdbIdForMovie(movieId: String): Long? {
        if (movieId.isBlank()) return null
        return tmdbMovieIds[movieId] ?: prefs?.getLong("tmdb_id_movie_$movieId", -1L)?.takeIf { it > 0L }
    }

    override fun saveTmdbIdForSeries(seriesId: String, tmdbId: Long) {
        if (seriesId.isBlank() || tmdbId <= 0L) return
        tmdbSeriesIds[seriesId] = tmdbId
        prefs?.edit()?.putLong("tmdb_id_series_$seriesId", tmdbId)?.apply()
    }

    override fun getTmdbIdForSeries(seriesId: String): Long? {
        if (seriesId.isBlank()) return null
        return tmdbSeriesIds[seriesId] ?: prefs?.getLong("tmdb_id_series_$seriesId", -1L)?.takeIf { it > 0L }
    }

    private fun publishWatchedFlow() {
        _watchedItemIdsFlow.value = watchedItemIds.toSet() + traktWatchedSet.toSet()
    }

    override fun markWatched(id: String) {
        if (id.isBlank()) return
        watchedItemIds.add(id)
        prefs?.edit()?.putStringSet("watched_item_ids", watchedItemIds.toSet())?.apply()
        clearPlaybackPosition(id)
        publishWatchedFlow()
    }

    override fun unmarkWatched(id: String) {
        if (id.isBlank()) return
        watchedItemIds.remove(id)
        prefs?.edit()?.putStringSet("watched_item_ids", watchedItemIds.toSet())?.apply()
        clearPlaybackPosition(id)
        publishWatchedFlow()
    }

    @Volatile
    private var hasTraktMovieTitleKeys: Boolean = false
    @Volatile
    private var hasTraktSeriesTitleKeys: Boolean = false

    private val traktWatchedSet = mutableSetOf<String>().apply {
        val loaded = prefs?.getStringSet("trakt_watched_set", emptySet()) ?: emptySet()
        addAll(loaded)
        hasTraktMovieTitleKeys = loaded.any { it.startsWith("movie_title:") }
        hasTraktSeriesTitleKeys = loaded.any { it.startsWith("show_title:") || it.startsWith("episode_title:") }
    }

    override fun updateTraktWatchedSet(newSet: Set<String>) {
        traktWatchedSet.clear()
        traktWatchedSet.addAll(newSet)
        hasTraktMovieTitleKeys = newSet.any { it.startsWith("movie_title:") }
        hasTraktSeriesTitleKeys = newSet.any { it.startsWith("show_title:") || it.startsWith("episode_title:") }
        prefs?.edit()?.putStringSet("trakt_watched_set", traktWatchedSet.toSet())?.apply()
        publishWatchedFlow()
    }

    override fun getTraktWatchedSet(): Set<String> = traktWatchedSet.toSet()

    override fun isMovieWatched(movie: VodMovie): Boolean {
        if (watchedItemIds.contains(movie.id)) return true
        val tmdbId = movie.tmdbId ?: getTmdbIdForMovie(movie.id)
        if (tmdbId != null && tmdbId > 0) {
            if (traktWatchedSet.contains("movie:$tmdbId")) return true
        }
        if (hasTraktMovieTitleKeys) {
            val cleanName = cleanTitleRepo(movie.name)
            if (cleanName.isNotBlank() && traktWatchedSet.contains("movie_title:$cleanName")) return true
        }
        return false
    }

    override fun isEpisodeWatched(seriesTmdbId: Long?, seriesTitle: String?, episode: Episode): Boolean {
        if (watchedItemIds.contains(episode.id)) return true
        if (seriesTmdbId != null && seriesTmdbId > 0) {
            if (traktWatchedSet.contains("episode:$seriesTmdbId:${episode.seasonNum}:${episode.episodeNum}")) return true
        }
        if (hasTraktSeriesTitleKeys && !seriesTitle.isNullOrBlank()) {
            val cleanShow = cleanTitleRepo(seriesTitle)
            if (cleanShow.isNotBlank() && traktWatchedSet.contains("episode_title:$cleanShow:${episode.seasonNum}:${episode.episodeNum}")) return true
        }
        return false
    }

    override fun isWatched(id: String): Boolean {
        if (id.isBlank()) return false
        if (watchedItemIds.contains(id)) return true
        val movie = xtreamVodMovies.firstOrNull { it.id == id }
        if (movie != null && isMovieWatched(movie)) return true
        val series = xtreamSeriesList.firstOrNull { it.id == id }
        if (series != null) {
            val showTmdbId = series.tmdbId ?: getTmdbIdForSeries(series.id)
            val cleanShow = cleanTitleRepo(series.name)
            if (showTmdbId != null && traktWatchedSet.contains("show:$showTmdbId")) return true
            if (cleanShow.isNotBlank() && traktWatchedSet.contains("show_title:$cleanShow")) return true
        }
        return false
    }

    override fun getWatchedIds(): Set<String> {
        return watchedItemIds.toSet()
    }

    override fun markEpisodeWatched(seriesId: String, episodeId: String) {
        if (episodeId.isNotBlank()) markWatched(episodeId)
        if (seriesId.isNotBlank()) markWatched(seriesId)
    }

    override fun getNextUnwatchedEpisode(seriesId: String, episodes: List<Episode>): Episode? {
        if (episodes.isEmpty()) return null
        val series = xtreamSeriesList.firstOrNull { it.id == seriesId }
        val showTmdbId = series?.tmdbId ?: getTmdbIdForSeries(seriesId)
        val showTitle = series?.name
        val sortedEps = episodes.sortedWith(compareBy({ it.seasonNum }, { it.episodeNum }))
        val nextEp = sortedEps.firstOrNull { ep -> !isEpisodeWatched(showTmdbId, showTitle, ep) }
        return nextEp ?: sortedEps.firstOrNull()
    }

    override fun isSeriesStartedAndUnfinished(seriesId: String, episodes: List<Episode>): Boolean {
        if (episodes.isEmpty()) return watchedItemIds.contains(seriesId)
        val series = xtreamSeriesList.firstOrNull { it.id == seriesId }
        val showTmdbId = series?.tmdbId ?: getTmdbIdForSeries(seriesId)
        val showTitle = series?.name
        val watchedCount = episodes.count { ep -> isEpisodeWatched(showTmdbId, showTitle, ep) }
        val inProgressCount = episodes.count { getPlaybackPosition(it.id) > 5000L }
        return (watchedCount > 0 || inProgressCount > 0) && watchedCount < episodes.size
    }

    override fun getMovieWatchStatus(movieId: String): WatchStatus {
        if (movieId.isBlank()) return WatchStatus.NONE
        if (watchedItemIds.contains(movieId)) return WatchStatus.COMPLETED
        val movie = xtreamVodMovies.firstOrNull { it.id == movieId }
        if (movie != null && isMovieWatched(movie)) return WatchStatus.COMPLETED
        return if (getPlaybackPosition(movieId) > 5000L) WatchStatus.IN_PROGRESS else WatchStatus.NONE
    }

    override fun getMovieWatchStatus(movie: VodMovie): WatchStatus {
        if (isMovieWatched(movie)) return WatchStatus.COMPLETED
        return if (getPlaybackPosition(movie.id) > 5000L) WatchStatus.IN_PROGRESS else WatchStatus.NONE
    }

    override fun getSeriesWatchStatus(seriesId: String, episodes: List<Episode>): WatchStatus {
        if (seriesId.isBlank()) return WatchStatus.NONE
        if (watchedItemIds.contains(seriesId)) return WatchStatus.COMPLETED

        val series = xtreamSeriesList.firstOrNull { it.id == seriesId }
        val showTmdbId = series?.tmdbId ?: getTmdbIdForSeries(seriesId)
        val cleanShow = series?.name?.let { cleanTitleRepo(it) } ?: ""

        if ((showTmdbId != null && showTmdbId > 0 && traktWatchedSet.contains("show:$showTmdbId")) ||
            (cleanShow.isNotBlank() && traktWatchedSet.contains("show_title:$cleanShow"))) {
            return WatchStatus.COMPLETED
        }

        val hasTraktEpisodeActivity = traktWatchedSet.any { key ->
            (showTmdbId != null && showTmdbId > 0 && key.startsWith("episode:$showTmdbId:")) ||
            (cleanShow.isNotBlank() && key.startsWith("episode_title:$cleanShow:"))
        }

        if (episodes.isEmpty()) {
            return if (hasTraktEpisodeActivity) WatchStatus.IN_PROGRESS else WatchStatus.NONE
        }

        val watchedCount = episodes.count { ep -> isEpisodeWatched(showTmdbId, series?.name, ep) }
        val inProgressCount = episodes.count { getPlaybackPosition(it.id) > 5000L }

        return when {
            watchedCount == episodes.size -> WatchStatus.COMPLETED
            watchedCount > 0 || inProgressCount > 0 || hasTraktEpisodeActivity -> WatchStatus.IN_PROGRESS
            else -> WatchStatus.NONE
        }
    }

    override fun getSeriesWatchStatus(series: Series, episodes: List<Episode>): WatchStatus {
        if (series.id.isBlank()) return WatchStatus.NONE
        if (watchedItemIds.contains(series.id)) return WatchStatus.COMPLETED

        val showTmdbId = series.tmdbId ?: getTmdbIdForSeries(series.id)
        val cleanShow = cleanTitleRepo(series.name)

        if ((showTmdbId != null && showTmdbId > 0 && traktWatchedSet.contains("show:$showTmdbId")) ||
            (cleanShow.isNotBlank() && traktWatchedSet.contains("show_title:$cleanShow"))) {
            return WatchStatus.COMPLETED
        }

        val hasTraktEpisodeActivity = traktWatchedSet.any { key ->
            (showTmdbId != null && showTmdbId > 0 && key.startsWith("episode:$showTmdbId:")) ||
            (cleanShow.isNotBlank() && key.startsWith("episode_title:$cleanShow:"))
        }

        if (episodes.isEmpty()) {
            return if (hasTraktEpisodeActivity) WatchStatus.IN_PROGRESS else WatchStatus.NONE
        }

        val watchedCount = episodes.count { ep -> isEpisodeWatched(showTmdbId, series.name, ep) }
        val inProgressCount = episodes.count { getPlaybackPosition(it.id) > 5000L }

        return when {
            watchedCount == episodes.size -> WatchStatus.COMPLETED
            watchedCount > 0 || inProgressCount > 0 || hasTraktEpisodeActivity -> WatchStatus.IN_PROGRESS
            else -> WatchStatus.NONE
        }
    }

    override fun getEpisodeWatchStatus(episodeId: String): WatchStatus {
        if (episodeId.isBlank()) return WatchStatus.NONE
        if (watchedItemIds.contains(episodeId)) return WatchStatus.COMPLETED
        return if (getPlaybackPosition(episodeId) > 5000L) WatchStatus.IN_PROGRESS else WatchStatus.NONE
    }
}
