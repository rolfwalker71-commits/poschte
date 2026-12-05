package ch.rolfwalker.poschte.core

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.WebSocket
import okhttp3.WebSocketListener

class ApiException(val status: Int, message: String) : IOException(message)

object Api {
    private val client = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).followRedirects(false).build()
    private val socketClient = client.newBuilder().callTimeout(0, TimeUnit.SECONDS).pingInterval(25, TimeUnit.SECONDS).build()
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    suspend fun call(
        server: String,
        token: String?,
        method: String,
        path: String,
        body: (JsonObjectBuilder.() -> Unit)? = null,
    ): String = withContext(Dispatchers.IO) {
        val payload = if (method == "GET" || method == "DELETE") null
        else (body?.let { buildJsonObject(it) } ?: JsonObject(emptyMap())).toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(server + path).method(method, payload)
        if (token != null) request.header("Authorization", "Bearer $token")
        client.newCall(request.build()).execute().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful) {
                val message = runCatching {
                    json.parseToJsonElement(text).jsonObject.getValue("error").jsonObject.getValue("message").jsonPrimitive.content
                }.getOrNull()
                throw ApiException(response.code, message ?: "Serverfehler ${response.code}")
            }
            text
        }
    }

    fun live(account: Account, listener: WebSocketListener): WebSocket = socketClient.newWebSocket(
        Request.Builder().url("${account.server}/api/ws").header("Authorization", "Bearer ${account.token}").build(),
        listener,
    )
}
