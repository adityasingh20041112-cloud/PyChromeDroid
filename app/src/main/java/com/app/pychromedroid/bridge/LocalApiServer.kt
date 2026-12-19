package com.app.pychromedroid.bridge

import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.HashMap

class LocalApiServer(
    port: Int,
    private val onEvent: (String, JSONObject) -> Unit
) : NanoHTTPD("127.0.0.1", port) {

    @Volatile
    private var pauseLatch: CountDownLatch? = null

    fun resumeFromUser() {
        pauseLatch?.countDown()
        pauseLatch = null
    }

    override fun serve(session: IHTTPSession): Response {
        val bodyMap = HashMap<String, String>()
        if (session.method == Method.POST) {
            try {
                session.parseBody(bodyMap)
            } catch (e: Exception) {
                // Ignore parse errors on empty body
            }
        }
        val json = runCatching { JSONObject(bodyMap["postData"] ?: "{}") }.getOrDefault(JSONObject())

        return when (session.uri) {
            "/log" -> {
                onEvent("log", json)
                newFixedLengthResponse(Response.Status.OK, "application/json", """{"ok":true}""")
            }
            "/pause" -> {
                val latch = CountDownLatch(1)
                pauseLatch = latch
                onEvent("pause", json)
                try {
                    latch.await()
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                newFixedLengthResponse(Response.Status.OK, "application/json", """{"resumed":true}""")
            }
            "/status" -> {
                newFixedLengthResponse(Response.Status.OK, "application/json", """{"status":"running"}""")
            }
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        }
    }
}
