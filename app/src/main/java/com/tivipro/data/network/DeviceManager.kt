package com.tivipro.data.network

import android.content.Context
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID

data class DeviceLicenseStatus(
    val isBlocked: Boolean = false,
    val isPremium: Boolean = false,
    val deviceId: String = ""
)

data class QrCredentialsResult(
    val status: String = "",
    val metodo: String = "",
    val url: String = "",
    val usuario: String = "",
    val password: String = ""
)

object DeviceManager {

    const val MANAGEMENT_SERVER_IP = "tivipro.duckdns.org"
    private const val DEFAULT_SERVER_URL = "https://$MANAGEMENT_SERVER_IP/tivipro/api.php"

    /**
     * Obtiene el ID único y permanente del dispositivo (6 caracteres).
     * Calculado de forma determinista usando el hardware del dispositivo para que
     * PERMANEZCA SIEMPRE EL MISMO tras desinstalar, reinstalar o actualizar la app.
     */
    fun getDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences("tivipro_device_prefs", Context.MODE_PRIVATE)
        var id = prefs.getString("device_id", "")
        if (!id.isNullOrBlank() && id.length == 6) {
            return id.uppercase()
        }

        // 1. Obtener Android ID de hardware
        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: Exception) { null }

        // 2. Construir semilla de hardware determinista única del dispositivo físico
        val hwFingerprint = "${Build.BOARD}_${Build.BRAND}_${Build.DEVICE}_${Build.HARDWARE}_${Build.MANUFACTURER}_${Build.MODEL}_${Build.PRODUCT}"
        val rawSeed = if (!androidId.isNullOrBlank() && androidId != "9774d56d682e549c" && androidId != "unknown") {
            "$androidId-$hwFingerprint"
        } else {
            hwFingerprint
        }

        // 3. Generar código de 6 caracteres alfanuméricos 100% determinista
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val hash = kotlin.math.abs(rawSeed.hashCode().toLong() xor (rawSeed.length.toLong() * 31L))
        val sb = StringBuilder()
        var seed = hash
        for (i in 0 until 6) {
            val idx = ((seed + i * 31L) % chars.length).toInt()
            sb.append(chars[idx])
            seed /= 7L
        }
        id = sb.toString().uppercase()
        prefs.edit().putString("device_id", id).apply()
        return id
    }

    private fun parseJsonBoolean(json: JSONObject, vararg keys: String): Boolean {
        for (key in keys) {
            if (!json.has(key)) continue
            val obj = json.opt(key) ?: continue
            if (obj is Boolean) return obj
            if (obj is Number) return obj.toInt() == 1
            val str = obj.toString().trim().lowercase()
            if (str == "true" || str == "1" || str == "yes" || str == "si" || str == "s" || str == "active" || str == "premium") {
                return true
            }
        }
        return false
    }

    private fun extractNonEmptyJsonString(json: JSONObject, vararg keys: String): String {
        for (key in keys) {
            if (!json.has(key)) continue
            val obj = json.opt(key) ?: continue
            if (obj == JSONObject.NULL) continue
            val str = obj.toString().trim()
            if (str.isNotBlank() && !str.equals("null", ignoreCase = true)) {
                return str
            }
        }
        return ""
    }

    /**
     * Verifica la licencia del dispositivo enviando device_id, modelo y versión de OS
     * al servidor web en tivipro.duckdns.org/admin/api.php.
     */
    suspend fun verificarDispositivo(context: Context): DeviceLicenseStatus = withContext(Dispatchers.IO) {
        val deviceId = getDeviceId(context)
        val modelo = "${Build.MANUFACTURER} ${Build.MODEL}"
        val versionOs = Build.VERSION.RELEASE ?: "Android"

        val prefsDevice = context.getSharedPreferences("tivipro_device_prefs", Context.MODE_PRIVATE)
        val prefsSession = context.getSharedPreferences("tivipro_session", Context.MODE_PRIVATE)

        // Registrar/actualizar fecha y hora del último uso en panel.php
        try {
            val panelUrl = "https://tivipro.duckdns.org/tivipro/panel.php?api_check=1&device_id=$deviceId"
            val client = NetworkModule.getOkHttpClient()
            val req = Request.Builder().url(panelUrl).get().header("User-Agent", "TiviPro-App").build()
            client.newCall(req).enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {}
                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) { response.close() }
            })
        } catch (_: Exception) {}

        val urls = listOf(
            "https://tivipro.duckdns.org/tivipro/api.php",
            "https://$MANAGEMENT_SERVER_IP/tivipro/api.php",
            "http://84.235.239.152/tivipro/api.php"
        )

        for (urlStr in urls) {
            try {
                val client = NetworkModule.getOkHttpClient()
                val formBody = FormBody.Builder()
                    .add("device_id", deviceId)
                    .add("id_dispositivo", deviceId)
                    .add("modelo", modelo)
                    .add("model", modelo)
                    .add("os", versionOs)
                    .add("version_os", versionOs)
                    .add("nombre_app", "tivipro")
                    .add("app", "tivipro")
                    .add("app_name", "tivipro")
                    .add("action", "register")
                    .build()

                val requestBuilder = Request.Builder()
                    .url(urlStr)
                    .post(formBody)
                    .header("User-Agent", "TiviPro-App")
                    .header("X-Device-ID", deviceId)

                val user = com.tivipro.BuildConfig.BASIC_AUTH_USER
                val pass = com.tivipro.BuildConfig.BASIC_AUTH_PASS
                if (user.isNotBlank() && pass.isNotBlank()) {
                    requestBuilder.header("Authorization", Credentials.basic(user, pass))
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    val responseText = response.body?.string() ?: ""
                    val firstBrace = responseText.indexOf('{')
                    val lastBrace = responseText.lastIndexOf('}')

                    if (firstBrace >= 0 && lastBrace > firstBrace) {
                        val jsonStr = responseText.substring(firstBrace, lastBrace + 1)
                        val json = JSONObject(jsonStr)

                        val serverIsPremium = parseJsonBoolean(json, "es_premium", "premium", "is_premium", "esPremium", "vip", "activo")
                        val isBlocked = parseJsonBoolean(json, "bloqueado", "blocked", "is_blocked", "isBlocked", "banned")
                        val effectiveIsPremium = serverIsPremium

                        val telegramFromDb = extractNonEmptyJsonString(json, "telegram", "telegram_user", "chat_id", "user_telegram")
                        if (telegramFromDb.isNotBlank()) {
                            TelegramAlertManager.saveTelegramConfig(context, telegramFromDb)
                        }

                        val expectedToken = "active_${deviceId.hashCode()}"
                        val tokenToSave = if (effectiveIsPremium) expectedToken else "inactive"
                        
                        prefsDevice.edit()
                            .putString("p_status_v2", tokenToSave)
                            .putBoolean("is_premium", effectiveIsPremium)
                            .apply()
                        prefsSession.edit()
                            .putString("p_status_v2", tokenToSave)
                            .putBoolean("is_premium", effectiveIsPremium)
                            .apply()

                        return@withContext DeviceLicenseStatus(
                            isBlocked = isBlocked,
                            isPremium = effectiveIsPremium,
                            deviceId = deviceId
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val expectedToken = "active_${deviceId.hashCode()}"
        val savedTokenDev = prefsDevice.getString("p_status_v2", "")
        val savedTokenSes = prefsSession.getString("p_status_v2", "")
        
        val savedPremium = (savedTokenDev == expectedToken) || (savedTokenSes == expectedToken)
        DeviceLicenseStatus(isBlocked = false, isPremium = savedPremium, deviceId = deviceId)
    }

    /**
     * Consulta al servidor web si se han enviado credenciales para Iniciar Sesión por QR / Remoto.
     * Petición: https://tivipro.duckdns.org/tivipro/api.php?device_id=[DEVICE_ID]&tipo_dispositivo=tv
     */
    suspend fun pollQrLoginCredentials(context: Context): QrCredentialsResult? = withContext(Dispatchers.IO) {
        val deviceId = getDeviceId(context)
        val urlApi = "https://$MANAGEMENT_SERVER_IP/tivipro/api.php?device_id=$deviceId&tipo_dispositivo=tv&nombre_app=tivipro"

        try {
            val client = NetworkModule.getOkHttpClient()
            val requestBuilder = Request.Builder()
                .url(urlApi)
                .get()
                .header("User-Agent", "TiviPro-App")
                .header("X-Device-ID", deviceId)

            client.newCall(requestBuilder.build()).execute().use { response ->
                val responseText = response.body?.string() ?: ""
                val firstBrace = responseText.indexOf('{')
                val lastBrace = responseText.lastIndexOf('}')

                if (firstBrace >= 0 && lastBrace > firstBrace) {
                    val jsonStr = responseText.substring(firstBrace, lastBrace + 1)
                    val json = JSONObject(jsonStr)

                    val status = json.optString("status", "")
                    if ("success".equals(status, ignoreCase = true) || status.isBlank()) {
                        val metodo = json.optString("metodo", "xtream").trim().lowercase()
                        val url = json.optString("url", json.optString("server_url", json.optString("xtream_url", json.optString("m3u_url", "")))).trim()
                        val usuario = json.optString("usuario", json.optString("username", json.optString("xtream_usuario", ""))).trim()
                        val password = json.optString("password", json.optString("pass", json.optString("xtream_password", ""))).trim()

                        if (url.isNotBlank()) {
                            if (metodo == "xtream" && usuario.isNotBlank()) {
                                return@withContext QrCredentialsResult(
                                    status = "success",
                                    metodo = "xtream",
                                    url = url,
                                    usuario = usuario,
                                    password = password
                                )
                            } else if (metodo == "m3u") {
                                return@withContext QrCredentialsResult(
                                    status = "success",
                                    metodo = "m3u",
                                    url = url,
                                    usuario = "",
                                    password = ""
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        null
    }

    /**
     * Consulta al servidor web si se ha enviado la ID/Usuario de Telegram desde la web telegram.php.
     * Petición: https://tivipro.duckdns.org/tivipro/telegram.php?device_id=[DEVICE_ID]&action=poll
     */
    suspend fun pollTelegramCredentials(context: Context): String? = withContext(Dispatchers.IO) {
        val deviceId = getDeviceId(context)
        if (deviceId.isBlank()) return@withContext null

        val urls = listOf(
            "https://tivipro.duckdns.org/tivipro/telegram.php?device_id=$deviceId&action=poll",
            "https://$MANAGEMENT_SERVER_IP/tivipro/telegram.php?device_id=$deviceId&action=poll",
            "https://tivipro.duckdns.org/tivipro/api.php?device_id=$deviceId&action=get_telegram",
            "https://$MANAGEMENT_SERVER_IP/tivipro/api.php?device_id=$deviceId&action=get_telegram",
            "https://$MANAGEMENT_SERVER_IP/tivipro/api.php?device_id=$deviceId"
        )

        for (urlApi in urls) {
            try {
                val client = NetworkModule.getOkHttpClient()
                val requestBuilder = Request.Builder()
                    .url(urlApi)
                    .get()
                    .header("User-Agent", "TiviPro-App")
                    .header("X-Device-ID", deviceId)

                client.newCall(requestBuilder.build()).execute().use { response ->
                    val responseText = response.body?.string() ?: ""
                    val firstBrace = responseText.indexOf('{')
                    val lastBrace = responseText.lastIndexOf('}')

                    if (firstBrace >= 0 && lastBrace > firstBrace) {
                        val jsonStr = responseText.substring(firstBrace, lastBrace + 1)
                        val json = JSONObject(jsonStr)

                        val telegramUser = extractNonEmptyJsonString(
                            json,
                            "telegram", "telegram_user", "chat_id", "user_telegram", "id_telegram"
                        )

                        if (telegramUser.isNotBlank() && !telegramUser.equals("null", ignoreCase = true)) {
                            TelegramAlertManager.saveTelegramConfig(context, telegramUser)
                            return@withContext telegramUser
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        null
    }

    /**
     * Sincroniza la ID/Usuario de Telegram con el servidor actualizando la columna `telegram` en la BD MySQL.
     * Petición POST: https://tivipro.duckdns.org/tivipro/telegram.php (o api.php)
     */
    suspend fun syncTelegramUserToDatabase(context: Context, telegramUser: String): Boolean = withContext(Dispatchers.IO) {
        val deviceId = getDeviceId(context)
        if (deviceId.isBlank()) return@withContext false

        val urls = listOf(
            "https://tivipro.duckdns.org/tivipro/telegram.php",
            "https://$MANAGEMENT_SERVER_IP/tivipro/telegram.php",
            "https://$MANAGEMENT_SERVER_IP/tivipro/api.php"
        )

        for (targetUrl in urls) {
            try {
                val client = NetworkModule.getOkHttpClient()
                val formBody = FormBody.Builder()
                    .add("device_id", deviceId)
                    .add("id_dispositivo", deviceId)
                    .add("telegram", telegramUser.trim())
                    .add("telegram_user", telegramUser.trim())
                    .add("chat_id", telegramUser.trim())
                    .add("action", if (telegramUser.isBlank()) "clear_telegram" else "update_telegram")
                    .build()

                val request = Request.Builder()
                    .url(targetUrl)
                    .post(formBody)
                    .header("User-Agent", "TiviPro-App")
                    .header("X-Device-ID", deviceId)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        return@withContext true
                    }
                }
            } catch (_: Exception) {}
        }
        false
    }

    /**
     * Envía la información del dispositivo al servidor web de gestión.
     */
    suspend fun pingManagementServer(
        context: Context,
        customUrl: String = DEFAULT_SERVER_URL
    ): Boolean = withContext(Dispatchers.IO) {
        val targetUrl = customUrl.ifBlank { DEFAULT_SERVER_URL }
        try {
            val client = NetworkModule.getOkHttpClient()
            val deviceId = getDeviceId(context)

            val currentVersion = try {
                val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                pInfo.versionName ?: "1.6"
            } catch (_: Exception) { "1.6" }

            val jsonBody = JSONObject().apply {
                put("device_id", deviceId)
                put("model", Build.MODEL)
                put("manufacturer", Build.MANUFACTURER)
                put("app_version", currentVersion)
                put("timestamp", System.currentTimeMillis())
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val body = jsonBody.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url(targetUrl)
                .post(body)
                .header("User-Agent", "TiviPro-App")
                .header("X-Device-ID", deviceId)
                .build()

            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
