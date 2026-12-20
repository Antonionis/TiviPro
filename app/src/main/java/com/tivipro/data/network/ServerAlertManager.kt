package com.tivipro.data.network

import android.content.Context
import android.content.SharedPreferences
import com.tivipro.model.SportsEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

@Serializable
data class RegisterAlertRequest(
    val action: String = "register",
    @SerialName("device_id") val deviceId: String,
    @SerialName("chat_id") val chatId: String,
    @SerialName("event_id") val eventId: String,
    val title: String,
    val competition: String,
    val channel: String,
    @SerialName("start_ts") val startTs: Long,
    @SerialName("lead_minutes") val leadMinutes: Int
)

@Serializable
data class CancelAlertRequest(
    val action: String = "cancel",
    @SerialName("device_id") val deviceId: String,
    @SerialName("event_id") val eventId: String
)

@Serializable
data class ListAlertsRequest(
    val action: String = "list",
    @SerialName("device_id") val deviceId: String
)

@Serializable
data class RemoteAlert(
    @SerialName("event_id") val eventId: String = "",
    val title: String = "",
    val competition: String = "",
    val channel: String = "",
    @SerialName("start_ts") val startTs: Long = 0L,
    @SerialName("lead_minutes") val leadMinutes: Int = ServerAlertManager.DEFAULT_LEAD_MINUTES,
    @SerialName("alert_at") val alertAt: Long? = null
)

@Serializable
data class ServerAlertResponse(
    val ok: Boolean = false,
    val error: String? = null,
    @SerialName("alert_at") val alertAt: Long? = null,
    val deleted: Int? = null,
    val alerts: List<RemoteAlert>? = null
)

sealed class ServerAlertResult {
    data class Registered(val alertAt: Long? = null) : ServerAlertResult()
    data class Cancelled(val deleted: Int = 0) : ServerAlertResult()
    data class Listed(val alerts: List<RemoteAlert>) : ServerAlertResult()
    data class Error(val message: String, val httpCode: Int? = null) : ServerAlertResult()
}

data class AlertSyncResult(
    val ok: Boolean,
    val registeredCount: Int = 0,
    val pendingCount: Int = 0,
    val expiredCleanedCount: Int = 0,
    val errorMessage: String? = null
)

data class SavedAlert(
    val id: String,
    val title: String,
    val competition: String,
    val startTimestampSec: Long,
    val dateTimeDisplay: String = "",
    val channelName: String = "",
    val leadMinutes: Int = ServerAlertManager.DEFAULT_LEAD_MINUTES,
    val pendingSync: Boolean = false
)

interface AlertStore {
    fun getAll(): Map<String, SavedAlert>
    fun put(alert: SavedAlert)
    fun remove(eventId: String)
    fun replaceAll(alerts: Map<String, SavedAlert>)
}

class SharedPreferencesAlertStore(
    private val prefs: SharedPreferences
) : AlertStore {

    override fun getAll(): Map<String, SavedAlert> {
        val jsonStr = prefs.getString(KEY_SAVED_ALERTS_JSON, "") ?: ""
        val map = mutableMapOf<String, SavedAlert>()
        try {
            if (jsonStr.isNotBlank()) {
                val jsonObj = JSONObject(jsonStr)
                val keys = jsonObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = jsonObj.getJSONObject(key)
                    val rawTs = if (obj.has("startTimestampSec")) {
                        obj.optLong("startTimestampSec", 0L)
                    } else {
                        obj.optLong("startTimestampMs", 0L)
                    }
                    val lead = obj.optInt("leadMinutes", ServerAlertManager.DEFAULT_LEAD_MINUTES)
                    map[key] = SavedAlert(
                        id = obj.optString("id", key),
                        title = obj.optString("title", ""),
                        competition = obj.optString("competition", ""),
                        startTimestampSec = ServerAlertManager.normalizeTimestampToSeconds(rawTs),
                        dateTimeDisplay = obj.optString("dateTimeDisplay", ""),
                        channelName = obj.optString("channelName", ""),
                        leadMinutes = ServerAlertManager.normalizeLeadMinutes(lead),
                        pendingSync = obj.optBoolean("pendingSync", false)
                    )
                }
            } else {
                val oldIds = prefs.getStringSet(KEY_ALERTED_IDS, emptySet()) ?: emptySet()
                for (oldId in oldIds) {
                    map[oldId] = SavedAlert(
                        id = oldId,
                        title = "Evento Deportivo",
                        competition = "",
                        startTimestampSec = 0L,
                        pendingSync = false
                    )
                }
            }
        } catch (_: Exception) {}
        return map
    }

    override fun put(alert: SavedAlert) {
        val current = getAll().toMutableMap()
        current[alert.id] = alert
        replaceAll(current)
    }

    override fun remove(eventId: String) {
        val current = getAll().toMutableMap()
        if (current.remove(eventId) != null) {
            replaceAll(current)
        }
    }

    override fun replaceAll(alerts: Map<String, SavedAlert>) {
        try {
            val jsonObj = JSONObject()
            val idSet = mutableSetOf<String>()
            for ((k, v) in alerts) {
                idSet.add(k)
                val obj = JSONObject().apply {
                    put("id", v.id)
                    put("title", v.title)
                    put("competition", v.competition)
                    put("startTimestampSec", v.startTimestampSec)
                    put("dateTimeDisplay", v.dateTimeDisplay)
                    put("channelName", v.channelName)
                    put("leadMinutes", v.leadMinutes)
                    put("pendingSync", v.pendingSync)
                }
                jsonObj.put(k, obj)
            }
            prefs.edit()
                .putString(KEY_SAVED_ALERTS_JSON, jsonObj.toString())
                .putStringSet(KEY_ALERTED_IDS, idSet)
                .apply()
        } catch (_: Exception) {}
    }

    companion object {
        private const val KEY_SAVED_ALERTS_JSON = "saved_alerts_json"
        private const val KEY_ALERTED_IDS = "alerted_event_ids"
    }
}

class ServerAlertClient(
    private val endpointUrl: String,
    private val httpClient: () -> OkHttpClient,
    private val store: AlertStore,
    private val deviceIdProvider: () -> String,
    private val chatIdProvider: () -> String,
    private val leadMinutesProvider: () -> Int,
    private val clockSecondsProvider: () -> Long = { System.currentTimeMillis() / 1000L }
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun postJson(payloadJson: String): ServerAlertResponse {
        val request = Request.Builder()
            .url(endpointUrl)
            .header("Content-Type", "application/json")
            .post(payloadJson.toRequestBody(jsonMediaType))
            .build()

        httpClient().newCall(request).execute().use { response ->
            val rawBody = response.body.string()
            val parsed = try {
                if (rawBody.isNotBlank()) json.decodeFromString<ServerAlertResponse>(rawBody) else null
            } catch (_: Exception) {
                null
            }

            if (response.isSuccessful && parsed?.ok == true) {
                return parsed
            }

            val errorMsg = parsed?.error?.takeIf { it.isNotBlank() }
                ?: if (!response.isSuccessful) "Error del servidor (HTTP ${response.code})"
                else "Respuesta inválida del servidor"
            throw ServerAlertHttpException(errorMsg, response.code)
        }
    }

    private fun postRegister(
        deviceId: String,
        chatId: String,
        eventId: String,
        title: String,
        competition: String,
        channel: String,
        startTs: Long,
        leadMinutes: Int
    ): ServerAlertResult {
        return try {
            val req = RegisterAlertRequest(
                deviceId = deviceId,
                chatId = chatId,
                eventId = eventId,
                title = title,
                competition = competition,
                channel = channel,
                startTs = startTs,
                leadMinutes = leadMinutes
            )
            val res = postJson(json.encodeToString(RegisterAlertRequest.serializer(), req))
            ServerAlertResult.Registered(alertAt = res.alertAt)
        } catch (e: ServerAlertHttpException) {
            ServerAlertResult.Error(e.message ?: "Error del servidor", e.httpCode)
        } catch (e: Exception) {
            ServerAlertResult.Error(e.message?.takeIf { it.isNotBlank() } ?: "Sin conexión con el servidor")
        }
    }

    private fun postCancel(deviceId: String, eventId: String): ServerAlertResult {
        return try {
            val req = CancelAlertRequest(
                deviceId = deviceId,
                eventId = eventId
            )
            val res = postJson(json.encodeToString(CancelAlertRequest.serializer(), req))
            ServerAlertResult.Cancelled(deleted = res.deleted ?: 0)
        } catch (e: ServerAlertHttpException) {
            ServerAlertResult.Error(e.message ?: "Error del servidor", e.httpCode)
        } catch (e: Exception) {
            ServerAlertResult.Error(e.message?.takeIf { it.isNotBlank() } ?: "Sin conexión con el servidor")
        }
    }

    private fun postList(deviceId: String): ServerAlertResult {
        return try {
            val req = ListAlertsRequest(deviceId = deviceId)
            val res = postJson(json.encodeToString(ListAlertsRequest.serializer(), req))
            ServerAlertResult.Listed(res.alerts ?: emptyList())
        } catch (e: ServerAlertHttpException) {
            ServerAlertResult.Error(e.message ?: "Error del servidor", e.httpCode)
        } catch (e: Exception) {
            ServerAlertResult.Error(e.message?.takeIf { it.isNotBlank() } ?: "Sin conexión con el servidor")
        }
    }

    suspend fun registerAlert(
        event: SportsEvent,
        leadMinutesOverride: Int? = null
    ): ServerAlertResult = withContext(Dispatchers.IO) {
        val deviceId = deviceIdProvider().trim()
        val chatId = chatIdProvider().trim()
        if (deviceId.isBlank()) {
            return@withContext ServerAlertResult.Error("No se pudo obtener el ID del dispositivo")
        }
        if (chatId.isBlank()) {
            return@withContext ServerAlertResult.Error("No hay una cuenta de Telegram vinculada")
        }

        val startTs = ServerAlertManager.normalizeTimestampToSeconds(event.startTimestamp)
        if (startTs <= 0L) {
            return@withContext ServerAlertResult.Error("El evento no tiene una hora de inicio válida")
        }

        val leadMinutes = ServerAlertManager.normalizeLeadMinutes(
            leadMinutesOverride ?: leadMinutesProvider()
        )
        val competition = event.competition.ifBlank { event.sportCategory }

        val pendingAlert = SavedAlert(
            id = event.id,
            title = event.title,
            competition = competition,
            startTimestampSec = startTs,
            dateTimeDisplay = event.dateTimeDisplay,
            channelName = event.channelName,
            leadMinutes = leadMinutes,
            pendingSync = true
        )

        val result = postRegister(
            deviceId = deviceId,
            chatId = chatId,
            eventId = event.id,
            title = event.title,
            competition = competition,
            channel = event.channelName,
            startTs = startTs,
            leadMinutes = leadMinutes
        )

        if (result is ServerAlertResult.Registered) {
            store.put(pendingAlert.copy(pendingSync = false))
        } else {
            store.put(pendingAlert.copy(pendingSync = true))
        }

        result
    }

    suspend fun registerTestAlert(): ServerAlertResult = withContext(Dispatchers.IO) {
        val deviceId = deviceIdProvider().trim()
        val chatId = chatIdProvider().trim()
        if (deviceId.isBlank()) {
            return@withContext ServerAlertResult.Error("No se pudo obtener el ID del dispositivo")
        }
        if (chatId.isBlank()) {
            return@withContext ServerAlertResult.Error("Primero vincula tu cuenta de Telegram")
        }

        val nowSec = clockSecondsProvider()
        val startTs = nowSec + (11 * 60L)
        postRegister(
            deviceId = deviceId,
            chatId = chatId,
            eventId = "${ServerAlertManager.TEST_EVENT_PREFIX}$nowSec",
            title = "Alerta de prueba TiviPro",
            competition = "Prueba de servidor",
            channel = "TiviPro",
            startTs = startTs,
            leadMinutes = ServerAlertManager.DEFAULT_LEAD_MINUTES
        )
    }

    suspend fun cancelAlert(eventId: String): ServerAlertResult = withContext(Dispatchers.IO) {
        val existing = store.getAll()[eventId]
        val deviceId = deviceIdProvider().trim()

        if (deviceId.isBlank()) {
            return@withContext ServerAlertResult.Error("No se pudo obtener el ID del dispositivo")
        }

        val result = postCancel(deviceId = deviceId, eventId = eventId)
        if (result is ServerAlertResult.Cancelled) {
            store.remove(eventId)
            return@withContext result
        }

        // If the alert was only pending locally (never confirmed on the server), drop it locally.
        if (existing?.pendingSync == true) {
            store.remove(eventId)
            return@withContext ServerAlertResult.Cancelled(deleted = 0)
        }

        result
    }

    suspend fun listAlerts(): ServerAlertResult = withContext(Dispatchers.IO) {
        val deviceId = deviceIdProvider().trim()
        if (deviceId.isBlank()) {
            return@withContext ServerAlertResult.Error("No se pudo obtener el ID del dispositivo")
        }
        postList(deviceId)
    }

    suspend fun syncAlerts(events: List<SportsEvent> = emptyList()): AlertSyncResult = withContext(Dispatchers.IO) {
        val deviceId = deviceIdProvider().trim()
        val chatId = chatIdProvider().trim()
        if (deviceId.isBlank() || chatId.isBlank()) {
            return@withContext AlertSyncResult(ok = false, errorMessage = "Telegram no vinculado")
        }

        val nowSec = clockSecondsProvider()
        val expiryCutoff = nowSec - ServerAlertManager.EXPIRED_GRACE_SECONDS
        val eventsById = events.associateBy { it.id }

        val localMap = store.getAll().toMutableMap()
        val listResult = postList(deviceId)
        if (listResult is ServerAlertResult.Error) {
            val pendingCount = localMap.values.count { it.pendingSync }
            return@withContext AlertSyncResult(
                ok = false,
                pendingCount = pendingCount,
                errorMessage = listResult.message
            )
        }

        val remoteAlerts = (listResult as ServerAlertResult.Listed).alerts
        val remoteById = remoteAlerts
            .filter { it.eventId.isNotBlank() }
            .associateBy { it.eventId }

        var expiredCleaned = 0
        var registeredCount = 0
        var firstError: String? = null

        // 1. Clean expired alerts on server (and locally if present)
        for (remote in remoteAlerts) {
            if (remote.eventId.isBlank()) continue
            val remoteStartTs = ServerAlertManager.normalizeTimestampToSeconds(remote.startTs)
            if (remoteStartTs > 0L && remoteStartTs < expiryCutoff) {
                postCancel(deviceId, remote.eventId)
                localMap.remove(remote.eventId)
                expiredCleaned++
            }
        }

        // 2. Reconcile local alerts against server list
        val localKeys = localMap.keys.toList()
        for (eventId in localKeys) {
            val local = localMap[eventId] ?: continue
            val matchingEvent = eventsById[eventId]
            val effectiveStartTs = when {
                local.startTimestampSec > 0L -> local.startTimestampSec
                matchingEvent != null -> ServerAlertManager.normalizeTimestampToSeconds(matchingEvent.startTimestamp)
                else -> 0L
            }

            if (effectiveStartTs > 0L && effectiveStartTs < expiryCutoff) {
                if (remoteById.containsKey(eventId)) {
                    postCancel(deviceId, eventId)
                }
                localMap.remove(eventId)
                expiredCleaned++
                continue
            }

            val needsRegister = local.pendingSync || !remoteById.containsKey(eventId)
            if (needsRegister) {
                if (effectiveStartTs <= 0L) {
                    localMap.remove(eventId)
                    expiredCleaned++
                    continue
                }
                val title = local.title.ifBlank { matchingEvent?.title ?: "Evento Deportivo" }
                val competition = local.competition.ifBlank {
                    matchingEvent?.let { it.competition.ifBlank { it.sportCategory } } ?: ""
                }
                val channel = local.channelName.ifBlank { matchingEvent?.channelName ?: "" }
                val lead = ServerAlertManager.normalizeLeadMinutes(local.leadMinutes)
                val regResult = postRegister(
                    deviceId = deviceId,
                    chatId = chatId,
                    eventId = eventId,
                    title = title,
                    competition = competition,
                    channel = channel,
                    startTs = effectiveStartTs,
                    leadMinutes = lead
                )
                if (regResult is ServerAlertResult.Registered) {
                    localMap[eventId] = local.copy(
                        title = title,
                        competition = competition,
                        channelName = channel,
                        startTimestampSec = effectiveStartTs,
                        leadMinutes = lead,
                        pendingSync = false
                    )
                    registeredCount++
                } else if (regResult is ServerAlertResult.Error) {
                    localMap[eventId] = local.copy(
                        startTimestampSec = effectiveStartTs,
                        pendingSync = true
                    )
                    if (firstError == null) firstError = regResult.message
                }
            } else {
                localMap[eventId] = local.copy(
                    startTimestampSec = effectiveStartTs,
                    pendingSync = false
                )
            }
        }

        // 3. Adopt valid non-expired non-test alerts present on server
        for (remote in remoteAlerts) {
            if (remote.eventId.isBlank() || remote.eventId.startsWith(ServerAlertManager.TEST_EVENT_PREFIX)) continue
            val remoteStartTs = ServerAlertManager.normalizeTimestampToSeconds(remote.startTs)
            if (remoteStartTs > 0L && remoteStartTs < expiryCutoff) continue
            if (!localMap.containsKey(remote.eventId)) {
                val matchingEvent = eventsById[remote.eventId]
                localMap[remote.eventId] = SavedAlert(
                    id = remote.eventId,
                    title = remote.title.ifBlank { matchingEvent?.title ?: "Evento Deportivo" },
                    competition = remote.competition.ifBlank { matchingEvent?.competition ?: "" },
                    startTimestampSec = remoteStartTs,
                    dateTimeDisplay = matchingEvent?.dateTimeDisplay ?: "",
                    channelName = remote.channel.ifBlank { matchingEvent?.channelName ?: "" },
                    leadMinutes = ServerAlertManager.normalizeLeadMinutes(remote.leadMinutes),
                    pendingSync = false
                )
            }
        }

        store.replaceAll(localMap)

        val pendingCount = localMap.values.count { it.pendingSync }
        AlertSyncResult(
            ok = firstError == null,
            registeredCount = registeredCount,
            pendingCount = pendingCount,
            expiredCleanedCount = expiredCleaned,
            errorMessage = firstError
        )
    }

    private class ServerAlertHttpException(message: String, val httpCode: Int) : Exception(message)
}

object ServerAlertManager {

    const val ALERTAS_URL = "https://${DeviceManager.MANAGEMENT_SERVER_IP}/tivipro/alertas.php"
    const val DEFAULT_LEAD_MINUTES = 10
    val VALID_LEAD_TIMES = listOf(5, 10, 15)
    const val EXPIRED_GRACE_SECONDS = 300L
    const val TEST_EVENT_PREFIX = "test_"

    /**
     * Converts epoch seconds or milliseconds to epoch seconds.
     */
    fun normalizeTimestampToSeconds(rawTimestamp: Long): Long {
        if (rawTimestamp <= 0L) return 0L
        return if (rawTimestamp >= 10_000_000_000L) rawTimestamp / 1000L else rawTimestamp
    }

    fun normalizeLeadMinutes(minutes: Int): Int {
        return if (minutes in VALID_LEAD_TIMES) minutes else DEFAULT_LEAD_MINUTES
    }

    private fun createClient(context: Context): ServerAlertClient {
        val appContext = context.applicationContext
        return ServerAlertClient(
            endpointUrl = ALERTAS_URL,
            httpClient = { NetworkModule.getOkHttpClient() },
            store = SharedPreferencesAlertStore(TelegramAlertManager.getPrefs(appContext)),
            deviceIdProvider = { DeviceManager.getDeviceId(appContext) },
            chatIdProvider = { TelegramAlertManager.getTelegramUser(appContext) },
            leadMinutesProvider = { TelegramAlertManager.getLeadTimeMinutes(appContext) }
        )
    }

    suspend fun registerAlert(context: Context, event: SportsEvent): ServerAlertResult {
        val isPremium = com.tivipro.data.repository.DataRepositoryImpl.getInstance(context).isPremium.value
        if (!isPremium) {
            return ServerAlertResult.Error("Las alertas automáticas por Telegram están disponibles exclusivamente en la versión Premium")
        }
        return createClient(context).registerAlert(event)
    }

    suspend fun registerTestAlert(context: Context): ServerAlertResult {
        val isPremium = com.tivipro.data.repository.DataRepositoryImpl.getInstance(context).isPremium.value
        if (!isPremium) {
            return ServerAlertResult.Error("Las alertas automáticas por Telegram están disponibles exclusivamente en la versión Premium")
        }
        return createClient(context).registerTestAlert()
    }

    suspend fun cancelAlert(context: Context, eventId: String): ServerAlertResult {
        return createClient(context).cancelAlert(eventId)
    }

    suspend fun cancelAllAlerts(context: Context): AlertSyncResult {
        val client = createClient(context)
        val activeAlerts = TelegramAlertManager.getSavedAlerts(context)
        if (activeAlerts.isEmpty()) return AlertSyncResult(ok = true)

        for (eventId in activeAlerts.keys) {
            try {
                client.cancelAlert(eventId)
            } catch (_: Exception) {}
        }
        SharedPreferencesAlertStore(TelegramAlertManager.getPrefs(context.applicationContext)).replaceAll(emptyMap())
        return AlertSyncResult(ok = true, expiredCleanedCount = activeAlerts.size)
    }

    suspend fun listAlerts(context: Context): ServerAlertResult {
        return createClient(context).listAlerts()
    }

    suspend fun syncAlerts(context: Context, events: List<SportsEvent> = emptyList()): AlertSyncResult {
        val isPremium = com.tivipro.data.repository.DataRepositoryImpl.getInstance(context).isPremium.value
        if (!isPremium) {
            cancelAllAlerts(context)
            return AlertSyncResult(ok = true)
        }
        return createClient(context).syncAlerts(events)
    }
}
