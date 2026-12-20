package com.tivipro.data.network

import com.tivipro.model.SportsEvent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class ServerAlertClientTest {

    private val endpointUrl = "https://tivipro.duckdns.org/tivipro/alertas.php"
    private val receivedRequests = CopyOnWriteArrayList<RecordedRequest>()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var handler: (RecordedRequest) -> FakeResponse = { FakeResponse(200, """{"ok":true}""") }

    private data class RecordedRequest(
        val url: String,
        val method: String,
        val contentType: String?,
        val body: String
    )

    private data class FakeResponse(
        val code: Int,
        val body: String
    )

    private class InMemoryAlertStore : AlertStore {
        private val map = linkedMapOf<String, SavedAlert>()

        override fun getAll(): Map<String, SavedAlert> = map.toMap()

        override fun put(alert: SavedAlert) {
            map[alert.id] = alert
        }

        override fun remove(eventId: String) {
            map.remove(eventId)
        }

        override fun replaceAll(alerts: Map<String, SavedAlert>) {
            map.clear()
            map.putAll(alerts)
        }
    }

    @Before
    fun setUp() {
        receivedRequests.clear()
    }

    private fun createClient(
        store: AlertStore,
        leadMinutes: Int = 10,
        nowSec: Long = 1_800_000_000L
    ): ServerAlertClient {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val buffer = Buffer()
                request.body?.writeTo(buffer)
                val req = RecordedRequest(
                    url = request.url.toString(),
                    method = request.method,
                    contentType = request.header("Content-Type"),
                    body = buffer.readUtf8()
                )
                receivedRequests.add(req)

                val fake = handler(req)
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(fake.code)
                    .message(if (fake.code in 200..299) "OK" else "Error")
                    .header("Content-Type", "application/json")
                    .body(fake.body.toResponseBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            }
            .build()

        return ServerAlertClient(
            endpointUrl = endpointUrl,
            httpClient = { okHttp },
            store = store,
            deviceIdProvider = { "ABC123" },
            chatIdProvider = { "123456" },
            leadMinutesProvider = { leadMinutes },
            clockSecondsProvider = { nowSec }
        )
    }

    private fun sampleEvent(
        id: String,
        startTimestamp: Long,
        title: String = "Real Madrid vs Barcelona"
    ) = SportsEvent(
        id = id,
        title = title,
        competition = "LaLiga",
        sportCategory = "Fútbol",
        dateTab = "Hoy",
        dateTimeDisplay = "21:00",
        channelName = "DAZN LaLiga",
        startTimestamp = startTimestamp
    )

    @Test
    fun registerNormalizesSecondsAndMillisecondsToEpochSeconds() = runTest {
        val store = InMemoryAlertStore()
        val client = createClient(store, leadMinutes = 15)
        handler = { FakeResponse(200, """{"ok":true,"alert_at":1800002700}""") }

        val targetSeconds = 1_800_003_600L

        // 1) Timestamp already in seconds
        val resSec = client.registerAlert(sampleEvent("evt_sec", targetSeconds))
        assertTrue(resSec is ServerAlertResult.Registered)
        assertEquals(1_800_002_700L, (resSec as ServerAlertResult.Registered).alertAt)

        // 2) Timestamp in milliseconds
        val resMs = client.registerAlert(sampleEvent("evt_ms", targetSeconds * 1000L))
        assertTrue(resMs is ServerAlertResult.Registered)

        assertEquals(2, receivedRequests.size)
        for ((index, expectedId) in listOf("evt_sec", "evt_ms").withIndex()) {
            val req = receivedRequests[index]
            assertEquals(endpointUrl, req.url)
            assertEquals("POST", req.method)
            assertTrue(req.contentType?.contains("application/json") == true)

            val obj = json.parseToJsonElement(req.body).jsonObject
            assertEquals("register", obj["action"]?.jsonPrimitive?.content)
            assertEquals("ABC123", obj["device_id"]?.jsonPrimitive?.content)
            assertEquals("123456", obj["chat_id"]?.jsonPrimitive?.content)
            assertEquals(expectedId, obj["event_id"]?.jsonPrimitive?.content)
            assertEquals("Real Madrid vs Barcelona", obj["title"]?.jsonPrimitive?.content)
            assertEquals("LaLiga", obj["competition"]?.jsonPrimitive?.content)
            assertEquals("DAZN LaLiga", obj["channel"]?.jsonPrimitive?.content)
            assertEquals(targetSeconds, obj["start_ts"]?.jsonPrimitive?.content?.toLong())
            assertEquals(15, obj["lead_minutes"]?.jsonPrimitive?.content?.toInt())

            val saved = store.getAll()[expectedId]
            assertNotNull(saved)
            assertEquals(targetSeconds, saved!!.startTimestampSec)
            assertFalse(saved.pendingSync)
        }
    }

    @Test
    fun cancelSendsCancelRequestAndRemovesAlertLocally() = runTest {
        val store = InMemoryAlertStore()
        val client = createClient(store)
        handler = { req ->
            val action = json.parseToJsonElement(req.body).jsonObject["action"]?.jsonPrimitive?.content
            when (action) {
                "register" -> FakeResponse(200, """{"ok":true,"alert_at":1800003000}""")
                "cancel" -> FakeResponse(200, """{"ok":true,"deleted":1}""")
                else -> FakeResponse(400, """{"ok":false,"error":"Acción desconocida"}""")
            }
        }

        val event = sampleEvent("evt_cancel", 1_800_003_600L)
        assertTrue(client.registerAlert(event) is ServerAlertResult.Registered)
        assertTrue(store.getAll().containsKey("evt_cancel"))

        val cancelRes = client.cancelAlert("evt_cancel")
        assertTrue(cancelRes is ServerAlertResult.Cancelled)
        assertEquals(1, (cancelRes as ServerAlertResult.Cancelled).deleted)
        assertFalse(store.getAll().containsKey("evt_cancel"))

        val cancelBody = json.parseToJsonElement(receivedRequests.last().body).jsonObject
        assertEquals("cancel", cancelBody["action"]?.jsonPrimitive?.content)
        assertEquals("ABC123", cancelBody["device_id"]?.jsonPrimitive?.content)
        assertEquals("evt_cancel", cancelBody["event_id"]?.jsonPrimitive?.content)
    }

    @Test
    fun serverErrorLeavesAlertPendingAndRetriesOnSync() = runTest {
        val store = InMemoryAlertStore()
        val nowSec = 1_800_000_000L
        val client = createClient(store, leadMinutes = 10, nowSec = nowSec)

        // First register attempt fails with HTTP 500
        handler = { FakeResponse(500, """{"ok":false,"error":"Error interno de base de datos"}""") }

        val event = sampleEvent("evt_retry", nowSec + 3600L)
        val failRes = client.registerAlert(event)
        assertTrue(failRes is ServerAlertResult.Error)
        assertEquals("Error interno de base de datos", (failRes as ServerAlertResult.Error).message)
        assertEquals(500, failRes.httpCode)

        val savedPending = store.getAll()["evt_retry"]
        assertNotNull(savedPending)
        assertTrue(savedPending!!.pendingSync)

        // Now server recovers; syncAlerts returns empty list and should re-register the pending alert
        handler = { req ->
            val action = json.parseToJsonElement(req.body).jsonObject["action"]?.jsonPrimitive?.content
            when (action) {
                "list" -> FakeResponse(200, """{"ok":true,"alerts":[]}""")
                "register" -> FakeResponse(200, """{"ok":true,"alert_at":${nowSec + 3000L}}""")
                else -> FakeResponse(400, """{"ok":false,"error":"unexpected"}""")
            }
        }

        val syncRes = client.syncAlerts(listOf(event))
        assertTrue(syncRes.ok)
        assertEquals(1, syncRes.registeredCount)
        assertEquals(0, syncRes.pendingCount)

        val savedAfter = store.getAll()["evt_retry"]
        assertNotNull(savedAfter)
        assertFalse(savedAfter!!.pendingSync)
    }

    @Test
    fun syncReconcilesMissingLocalAlertsAndCleansExpiredOnBothSides() = runTest {
        val store = InMemoryAlertStore()
        val nowSec = 1_800_000_000L
        val client = createClient(store, leadMinutes = 10, nowSec = nowSec)

        store.put(SavedAlert("evt_missing", "Missing Match", "Liga", nowSec + 3600L, "21:00", "Canal 1", 10, pendingSync = false))
        store.put(SavedAlert("evt_expired_local", "Old Local Match", "Liga", nowSec - 900L, "18:00", "Canal 2", 10, pendingSync = false))
        store.put(SavedAlert("evt_expired_both", "Old Server Match", "Liga", nowSec - 600L, "18:30", "Canal 3", 10, pendingSync = false))
        store.put(SavedAlert("evt_synced", "Active Match", "Liga", nowSec + 7200L, "22:00", "Canal 4", 10, pendingSync = false))

        val registeredIds = mutableListOf<String>()
        val cancelledIds = mutableListOf<String>()

        handler = { req ->
            val obj = json.parseToJsonElement(req.body).jsonObject
            when (obj["action"]?.jsonPrimitive?.content) {
                "list" -> FakeResponse(
                    200,
                    """
                    {
                      "ok": true,
                      "alerts": [
                        {"event_id":"evt_synced","title":"Active Match","competition":"Liga","channel":"Canal 4","start_ts":${nowSec + 7200L},"lead_minutes":10},
                        {"event_id":"evt_expired_both","title":"Old Server Match","competition":"Liga","channel":"Canal 3","start_ts":${nowSec - 600L},"lead_minutes":10},
                        {"event_id":"evt_remote_only","title":"Remote Match","competition":"Copa","channel":"Canal 5","start_ts":${nowSec + 5400L},"lead_minutes":5},
                        {"event_id":"test_123","title":"Alerta de prueba","competition":"Prueba","channel":"TiviPro","start_ts":${nowSec + 660L},"lead_minutes":10}
                      ]
                    }
                    """.trimIndent()
                )
                "register" -> {
                    registeredIds.add(obj["event_id"]!!.jsonPrimitive.content)
                    FakeResponse(200, """{"ok":true,"alert_at":${nowSec + 3000L}}""")
                }
                "cancel" -> {
                    cancelledIds.add(obj["event_id"]!!.jsonPrimitive.content)
                    FakeResponse(200, """{"ok":true,"deleted":1}""")
                }
                else -> FakeResponse(400, """{"ok":false,"error":"unknown"}""")
            }
        }

        val syncResult = client.syncAlerts()
        assertTrue(syncResult.ok)
        assertEquals(listOf("evt_missing"), registeredIds)
        assertEquals(listOf("evt_expired_both"), cancelledIds)

        val finalAlerts = store.getAll()
        assertTrue(finalAlerts.containsKey("evt_missing"))
        assertFalse(finalAlerts["evt_missing"]!!.pendingSync)
        assertTrue(finalAlerts.containsKey("evt_synced"))
        assertTrue(finalAlerts.containsKey("evt_remote_only"))
        assertNull(finalAlerts["evt_expired_local"])
        assertNull(finalAlerts["evt_expired_both"])
        assertNull(finalAlerts["test_123"])
    }

    @Test
    fun registerTestAlertSchedulesElevenMinutesAheadWithTenMinuteLead() = runTest {
        val store = InMemoryAlertStore()
        val nowSec = 1_800_000_000L
        val client = createClient(store, leadMinutes = 5, nowSec = nowSec)
        handler = { FakeResponse(200, """{"ok":true,"alert_at":${nowSec + 60L}}""") }

        val res = client.registerTestAlert()
        assertTrue(res is ServerAlertResult.Registered)
        assertTrue(store.getAll().isEmpty())

        val obj = json.parseToJsonElement(receivedRequests.single().body).jsonObject
        assertEquals("register", obj["action"]?.jsonPrimitive?.content)
        assertTrue(obj["event_id"]!!.jsonPrimitive.content.startsWith("test_"))
        assertEquals(nowSec + 660L, obj["start_ts"]?.jsonPrimitive?.content?.toLong())
        assertEquals(10, obj["lead_minutes"]?.jsonPrimitive?.content?.toInt())
    }
}
