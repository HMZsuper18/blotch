package com.hamzah.blotch.net

import com.hamzah.blotch.core.ClientMessage
import com.hamzah.blotch.core.ServerMessage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ConnectionState {
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    DISCONNECTED,
    FAILED
}

class RoomClient(
    private val scope: CoroutineScope,
    private val onMessage: (ServerMessage) -> Unit,
    private val onState: (ConnectionState) -> Unit
) {
    private val http = HttpClient(OkHttp) {
        install(WebSockets) {
            pingIntervalMillis = 15_000L
        }
    }

    private var job: Job? = null
    private var outgoing: Channel<ClientMessage>? = null

    @Volatile
    private var playerId: String? = null

    @Volatile
    private var resumeToken: String? = null

    @Volatile
    private var stopped = false

    @Volatile
    private var url: String? = null

    @Volatile
    private var joinInfo: ClientMessage.Join? = null

    fun connect(url: String, join: ClientMessage.Join) {
        if (job != null) return
        stopped = false
        this.url = url
        this.joinInfo = join
        onState(ConnectionState.CONNECTING)
        job = scope.launch(Dispatchers.IO) {
            runLoop()
        }
    }

    fun send(message: ClientMessage) {
        outgoing?.trySend(message)
    }

    fun stop() {
        stopped = true
        outgoing?.close()
        outgoing = null
        job?.cancel()
        job = null
        onState(ConnectionState.DISCONNECTED)
    }

    private suspend fun runLoop() {
        var attempts = 0
        while (scope.isActive && !stopped) {
            val target = url ?: break
            var welcomedThisSession = false
            var fatal = false
            try {
                http.webSocket(target) {
                    onState(ConnectionState.CONNECTED)
                    attempts = 0
                    welcomedThisSession = false
                    val channel = Channel<ClientMessage>(Channel.UNLIMITED)
                    this@RoomClient.outgoing = channel
                    val initial = if (playerId != null && resumeToken != null) {
                        ClientMessage.Resume(
                            roomCode = joinInfo?.roomCode.orEmpty(),
                            playerId = playerId!!,
                            token = resumeToken!!
                        )
                    } else {
                        joinInfo
                    }
                    if (initial == null) {
                        fatal = true
                        return@webSocket
                    }
                    send(Frame.Text(encodeClient(initial)))
                    val sender = launch {
                        for (message in channel) {
                            send(Frame.Text(encodeClient(message)))
                        }
                    }
                    try {
                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            val message = runCatching { decodeServer(text) }.getOrNull() ?: continue
                            when (message) {
                                is ServerMessage.Welcome -> {
                                    playerId = message.playerId
                                    resumeToken = message.resumeToken
                                    welcomedThisSession = true
                                }

                                is ServerMessage.Kicked -> fatal = true
                                is ServerMessage.Error -> if (!welcomedThisSession) fatal = true
                                else -> Unit
                            }
                            onMessage(message)
                            if (fatal) break
                        }
                    } finally {
                        sender.cancel()
                        channel.close()
                        if (this@RoomClient.outgoing === channel) this@RoomClient.outgoing = null
                    }
                }
            } catch (_: Throwable) {
                // Retry below unless explicitly stopped.
            }
            if (stopped) break
            if (fatal) {
                onState(ConnectionState.FAILED)
                break
            }
            attempts++
            val maxAttempts = if (welcomedThisSession) 20 else 10
            if (attempts > maxAttempts) {
                onState(ConnectionState.FAILED)
                break
            }
            onState(ConnectionState.RECONNECTING)
            delay(1_000L)
        }
        if (!stopped) onState(ConnectionState.DISCONNECTED)
    }

}
