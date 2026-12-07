package com.example.data.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import kotlin.math.min

enum class WsConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class WsStreamEvent(
    val seq: Long,
    val type: String,
    val payload: JSONObject
)

class ApexWebSocketClient(
    private val okHttpClient: OkHttpClient,
    private val scope: CoroutineScope
) {
    private var activeSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var currentUrl: String = ""
    private var currentToken: String = ""
    private var backoffMs: Long = 1_000L
    private var manualDisconnect = false

    private val _state = MutableStateFlow(WsConnectionState.DISCONNECTED)
    val state: StateFlow<WsConnectionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<WsStreamEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<WsStreamEvent> = _events.asSharedFlow()

    fun connect(baseHttpUrl: String, jwtToken: String) {
        val clean = baseHttpUrl.trim().trimEnd('/')
        if (clean.isEmpty() || jwtToken.isBlank()) return
        val wsBase = when {
            clean.startsWith("https://") -> "wss://" + clean.removePrefix("https://")
            clean.startsWith("http://") -> "ws://" + clean.removePrefix("http://")
            else -> return
        }
        currentUrl = "$wsBase/api/ws?token=$jwtToken"
        currentToken = jwtToken
        manualDisconnect = false
        backoffMs = 1_000L
        openSocket()
    }

    fun disconnect() {
        manualDisconnect = true
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        activeSocket?.close(1000, "Client disconnect")
        activeSocket = null
        _state.value = WsConnectionState.DISCONNECTED
    }

    private fun openSocket() {
        activeSocket?.cancel()
        _state.value = WsConnectionState.CONNECTING
        val req = Request.Builder().url(currentUrl).build()
        activeSocket = okHttpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                backoffMs = 1_000L
                _state.value = WsConnectionState.CONNECTED
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val json = JSONObject(text)
                    val seq = json.optLong("seq", 0L)
                    val type = json.optString("type", "unknown")
                    if (seq > 0L) {
                        webSocket.send("""{"type":"ack","seq":$seq}""")
                    }
                    _events.tryEmit(WsStreamEvent(seq, type, json))
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _state.value = WsConnectionState.DISCONNECTED
                heartbeatJob?.cancel()
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _state.value = WsConnectionState.DISCONNECTED
                heartbeatJob?.cancel()
                if (!manualDisconnect) scheduleReconnect()
            }
        })
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (_state.value == WsConnectionState.CONNECTED) {
                webSocket.send("""{"type":"heartbeat","ts":${System.currentTimeMillis()}}""")
                delay(1_000L)
            }
        }
    }

    private fun scheduleReconnect() {
        if (manualDisconnect || currentUrl.isBlank()) return
        reconnectJob?.cancel()
        val wait = backoffMs
        backoffMs = min(30_000L, backoffMs * 2L)
        reconnectJob = scope.launch(Dispatchers.IO) {
            delay(wait)
            if (!manualDisconnect) openSocket()
        }
    }
}
