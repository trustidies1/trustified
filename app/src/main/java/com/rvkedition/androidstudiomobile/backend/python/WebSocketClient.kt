package com.rvkedition.androidstudiomobile.backend.python

import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * WebSocket client for communicating with the local Python server.
 * Handles IPC between Kotlin frontend and Python backend daemon.
 */
class WebSocketClient {

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private val gson = Gson()
    private val responseChannel = Channel<String>(Channel.BUFFERED)

    var onBuildOutput: ((String) -> Unit)? = null
    var onConnectionStateChanged: ((Boolean) -> Unit)? = null

    fun connect(port: Int = PythonServerService.SERVER_PORT) {
        val request = Request.Builder()
            .url("ws://127.0.0.1:$port")
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onConnectionStateChanged?.invoke(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = gson.fromJson(text, JsonObject::class.java)
                when (json.get("type")?.asString) {
                    "build_output" -> {
                        val line = json.get("line")?.asString ?: ""
                        onBuildOutput?.invoke(line)
                    }
                    else -> {
                        responseChannel.trySend(text)
                    }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                onConnectionStateChanged?.invoke(false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onConnectionStateChanged?.invoke(false)
            }
        })
    }

    fun disconnect() {
        webSocket?.close(1000, "Client disconnecting")
        webSocket = null
    }

    suspend fun gradleSync(projectPath: String): JsonObject = withContext(Dispatchers.IO) {
        sendAndReceive(mapOf(
            "action" to "gradle_sync",
            "project_path" to projectPath
        ))
    }

    suspend fun resolveDependencies(buildFilePath: String): JsonObject = withContext(Dispatchers.IO) {
        sendAndReceive(mapOf(
            "action" to "resolve_deps",
            "build_file" to buildFilePath
        ))
    }

    suspend fun startBuild(
        projectPath: String,
        task: String = "assembleDebug"
    ): JsonObject = withContext(Dispatchers.IO) {
        sendAndReceive(mapOf(
            "action" to "build",
            "project_path" to projectPath,
            "task" to task
        ))
    }

    suspend fun parseBuildLog(logText: String): JsonObject = withContext(Dispatchers.IO) {
        sendAndReceive(mapOf(
            "action" to "parse_log",
            "log" to logText
        ))
    }

    private suspend fun sendAndReceive(data: Map<String, String>): JsonObject {
        val json = gson.toJson(data)
        webSocket?.send(json)
        val response = responseChannel.receive()
        return gson.fromJson(response, JsonObject::class.java)
    }
}
