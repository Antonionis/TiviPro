package com.tivipro.data.network

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

data class MdblistRatings(
    val imdbScore: Double? = null,
    val imdbVotes: Int? = null,
    val tomatoesScore: Int? = null,
    val tomatoesAudienceScore: Int? = null,
    val metacriticScore: Int? = null,
    val mdblistScore: Int? = null,
    val tmdbScore: Int? = null
)

data class MdblistUserProfile(
    val username: String = "",
    val email: String = "",
    val isConnected: Boolean = false,
    val isSubscriber: Boolean = false
)

object MdblistHelper {

    private const val PREFS_NAME = "tivipro_mdblist_prefs"
    private const val DEFAULT_API_KEY = "b24n1k12u8p24s0z3o457x9" // Default MDBList API Key

    private val cache = java.util.concurrent.ConcurrentHashMap<String, MdblistRatings>()

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isConnected(context: Context): Boolean {
        return getPrefs(context).getBoolean("is_connected", false) && getApiKey(context).isNotBlank()
    }

    fun getUsername(context: Context): String {
        return getPrefs(context).getString("username", "") ?: ""
    }

    fun disconnect(context: Context) {
        getPrefs(context).edit()
            .putBoolean("is_connected", false)
            .putString("username", "")
            .remove("custom_api_key")
            .apply()
        cache.clear()
    }

    fun isMdblistEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean("mdblist_enabled", true)
    }

    fun setMdblistEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean("mdblist_enabled", enabled).apply()
    }

    fun getApiKey(context: Context): String {
        val customKey = getPrefs(context).getString("custom_api_key", "") ?: ""
        if (customKey.isNotBlank()) return customKey.trim()
        return DEFAULT_API_KEY
    }

    fun saveApiKey(context: Context, apiKey: String) {
        getPrefs(context).edit().putString("custom_api_key", apiKey.trim()).apply()
    }

    suspend fun validateAndSyncAccount(context: Context, apiKey: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Pair(false, "Introduce tu clave API de MDBList")
        }

        try {
            val urls = listOf(
                "https://api.mdblist.com/user?apikey=$cleanKey",
                "https://mdblist.com/api/?apikey=$cleanKey"
            )

            val client = NetworkModule.getOkHttpClient()
            for (urlStr in urls) {
                try {
                    val request = Request.Builder()
                        .url(urlStr)
                        .get()
                        .header("User-Agent", "TiviPro-App")
                        .header("Authorization", "Bearer $cleanKey")
                        .build()

                    client.newCall(request).execute().use { response ->
                        val bodyStr = response.body?.string() ?: ""
                        if (response.isSuccessful && bodyStr.isNotBlank()) {
                            val json = JSONObject(bodyStr)
                            val isError = json.optString("response", "True") == "False" || json.has("error")
                            if (!isError) {
                                val username = json.optString("username", json.optString("user_name", json.optString("name", "Usuario MDBList"))).ifBlank { "Usuario MDBList" }

                                getPrefs(context).edit()
                                    .putBoolean("is_connected", true)
                                    .putBoolean("mdblist_enabled", true)
                                    .putString("username", username)
                                    .putString("custom_api_key", cleanKey)
                                    .apply()

                                return@withContext Pair(true, "¡Cuenta de MDBList vinculada con éxito como @$username!")
                            }
                        }
                    }
                } catch (_: Exception) {}
            }

            // Fallback check
            val testUrl = "https://mdblist.com/api/?apikey=$cleanKey&s=Dune&m=movie"
            val testReq = Request.Builder().url(testUrl).get().header("User-Agent", "TiviPro-App").build()
            client.newCall(testReq).execute().use { res ->
                val b = res.body?.string() ?: ""
                if (res.isSuccessful && b.isNotBlank() && !b.contains("Invalid API key")) {
                    getPrefs(context).edit()
                        .putBoolean("is_connected", true)
                        .putBoolean("mdblist_enabled", true)
                        .putString("username", "MDBList User")
                        .putString("custom_api_key", cleanKey)
                        .apply()
                    return@withContext Pair(true, "¡Cuenta de MDBList vinculada con éxito!")
                }
            }

            return@withContext Pair(false, "Clave API de MDBList inválida o caducada.")
        } catch (e: Exception) {
            return@withContext Pair(false, "Error al conectar con MDBList: ${e.message}")
        }
    }

    suspend fun fetchMdblistRatings(context: Context, title: String, isMovie: Boolean = true): MdblistRatings? = withContext(Dispatchers.IO) {
        if (!isMdblistEnabled(context)) return@withContext null

        val cacheKey = "${if (isMovie) "m" else "s"}_${title.trim().lowercase()}"
        cache[cacheKey]?.let { return@withContext it }

        try {
            val apiKey = getApiKey(context)
            val cleanTitle = cleanTitleForSearch(title)
            if (cleanTitle.isBlank()) return@withContext null

            val encodedTitle = URLEncoder.encode(cleanTitle, "UTF-8")
            val mediaType = if (isMovie) "movie" else "show"
            val url = "https://mdblist.com/api/?apikey=$apiKey&s=$encodedTitle&m=$mediaType"

            val client = NetworkModule.getOkHttpClient()
            val request = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", "TiviPro-App")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bodyStr = response.body?.string() ?: ""
                if (bodyStr.isBlank()) return@withContext null

                val json = JSONObject(bodyStr)
                if (json.optString("response", "True") == "False") return@withContext null

                val searchResults = json.optJSONArray("search")
                val itemObj = if (searchResults != null && searchResults.length() > 0) {
                    searchResults.getJSONObject(0)
                } else json

                val imdbId = itemObj.optString("imdbid", itemObj.optString("id", ""))

                val parsedRatings = if (imdbId.isNotBlank()) {
                    fetchRatingsByImdbId(apiKey, imdbId) ?: parseRatingsFromJson(itemObj)
                } else {
                    parseRatingsFromJson(itemObj)
                }

                if (parsedRatings != null) {
                    cache[cacheKey] = parsedRatings
                }
                return@withContext parsedRatings
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchRatingsByImdbId(apiKey: String, imdbId: String): MdblistRatings? = withContext(Dispatchers.IO) {
        try {
            val url = "https://mdblist.com/api/?apikey=$apiKey&i=$imdbId"
            val client = NetworkModule.getOkHttpClient()
            val request = Request.Builder().url(url).get().header("User-Agent", "TiviPro-App").build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val json = JSONObject(response.body?.string() ?: "")
                return@withContext parseRatingsFromJson(json)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseRatingsFromJson(json: JSONObject): MdblistRatings {
        var imdbScore: Double? = null
        var imdbVotes: Int? = null
        var tomatoesScore: Int? = null
        var tomatoesAudienceScore: Int? = null
        var metacriticScore: Int? = null
        var mdblistScore: Int? = null
        var tmdbScore: Int? = null

        val overallScore = json.optInt("score", 0)
        if (overallScore > 0) mdblistScore = overallScore

        val ratingsArr = json.optJSONArray("ratings")
        if (ratingsArr != null) {
            for (i in 0 until ratingsArr.length()) {
                val r = ratingsArr.getJSONObject(i)
                val source = r.optString("source", "").lowercase()
                val scoreVal = r.optInt("score", 0)
                val valNum = r.optDouble("value", 0.0)

                when (source) {
                    "imdb" -> {
                        if (valNum > 0.0) imdbScore = valNum
                        imdbVotes = r.optInt("votes", 0).takeIf { it > 0 }
                    }
                    "tomatoes" -> {
                        if (scoreVal > 0) tomatoesScore = scoreVal
                    }
                    "tomatoesaudience" -> {
                        if (scoreVal > 0) tomatoesAudienceScore = scoreVal
                    }
                    "metacritic" -> {
                        if (scoreVal > 0) metacriticScore = scoreVal
                    }
                    "mdblist" -> {
                        if (scoreVal > 0) mdblistScore = scoreVal
                    }
                    "tmdb" -> {
                        if (scoreVal > 0) tmdbScore = scoreVal
                    }
                }
            }
        }

        return MdblistRatings(
            imdbScore = imdbScore,
            imdbVotes = imdbVotes,
            tomatoesScore = tomatoesScore,
            tomatoesAudienceScore = tomatoesAudienceScore,
            metacriticScore = metacriticScore,
            mdblistScore = mdblistScore,
            tmdbScore = tmdbScore
        )
    }

    private fun cleanTitleForSearch(rawName: String): String {
        var title = rawName.trim()
        title = title.replace(Regex("""(?i)^\s*\[?[a-z0-9_ -]{2,6}\]?\s*\|\s*"""), "")
        title = title.replace(Regex("""(?i)^\s*es\s*\|\s*"""), "")
        title = title.replace(Regex("""(?i)\s*[-–—]\s*[({\[]?\d{4}[)}\]]?\s*$"""), "")
        title = title.replace(Regex("""(?i)\s*[({\[]\d{4}[)}\]]\s*$"""), "")
        title = title.replace(Regex("""(?i)\s*[({\[]?\s*(?:4k|fhd|hd|sd|uhd|hdr|1080p|720p|castellano|español|latino|dual|multi|subtitulado|sub)[)}\]]?\s*$"""), "")
        return title.trim()
    }
}
