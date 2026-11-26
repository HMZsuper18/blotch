package com.hamzah.blotch.net

import com.hamzah.blotch.core.ClientMessage
import com.hamzah.blotch.core.Delivery
import com.hamzah.blotch.core.GameEngine
import com.hamzah.blotch.core.GamePhase
import com.hamzah.blotch.core.JoinOutcome
import com.hamzah.blotch.core.PROTOCOL_VERSION
import com.hamzah.blotch.core.ResumeOutcome
import com.hamzah.blotch.core.ServerMessage
import com.hamzah.blotch.core.WordBank
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HostServer(
    val roomCode: String,
    private val bindHost: String,
    private val port: Int,
    wordBank: WordBank = WordBank()
) {
    private val engine = GameEngine(roomCode = roomCode, wordBank = wordBank)
    private val engineMutex = Mutex()
    private val sessions = ConcurrentHashMap<String, ClientSession>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickerJob: Job? = null
    private var stopServer: (() -> Unit)? = null
    private var stopped = false

    suspend fun start() {
        if (stopServer != null) return
        val server = embeddedServer(CIO, host = bindHost, port = port) {
            blotchModule()
        }
        server.start(wait = false)
        stopServer = {
            server.stop(500, 1_500)
        }
        tickerJob = scope.launch { runTicker() }
    }

    suspend fun stop() {
        if (stopped) return
        stopped = true
        tickerJob?.cancel()
        val all = sessions.values.toList()
        sessions.clear()
        all.forEach { runCatching { it.close("The host closed the room.") } }
        stopServer?.invoke()
        scope.cancel()
    }

    fun participantCount(): Int = engine.playerCount

    private fun Application.blotchModule() {
        install(WebSockets) {
            pingPeriodMillis = 15_000L
            timeoutMillis = 30_000L
            maxFrameSize = 2L * 1024 * 1024
            masking = false
        }
        routing {
            webSocket("/ws") {
                handleSocket(this)
            }
        }
    }

    private suspend fun handleSocket(socket: WebSocketSession) {
        var playerId: String? = null
        var session: ClientSession? = null
        try {
            for (frame in socket.incoming) {
                val text = (frame as? Frame.Text)?.readText() ?: continue
                val message = runCatching { decodeClient(text) }.getOrNull()
                if (message == null) {
                    socket.send(Frame.Text(encodeServer(ServerMessage.Error("Invalid message."))))
                    continue
                }
                if (playerId == null) {
                    val authenticated = authenticate(socket, message)
                    if (authenticated == null) return
                    playerId = authenticated.first
                    session = authenticated.second
                    continue
                }
                if (message is ClientMessage.Join || message is ClientMessage.Resume) {
                    session?.send(ServerMessage.Error("Already connected."))
                    continue
                }
                handlePlayerMessage(playerId, message)
            }
        } catch (_: Throwable) {
            // Remote close, network loss, or shutdown.
        } finally {
            val currentPlayer = playerId
            val currentSession = session
            if (currentPlayer != null && currentSession != null) {
                val wasCurrent = sessions.remove(currentPlayer, currentSession)
                if (wasCurrent) {
                    val result = engineMutex.withLock {
                        engine.markDisconnected(currentPlayer)
                    }
                    if (!stopped) {
                        deliver(result.deliveries)
                        if (result.stateChanged) broadcastState(result.includeStrokes)
                    }
                }
            }
        }
    }

    private suspend fun authenticate(
        socket: WebSocketSession,
        message: ClientMessage
    ): Pair<String, ClientSession>? {
        return when (message) {
            is ClientMessage.Join -> {
                if (message.protocolVersion != PROTOCOL_VERSION) {
                    reject(socket, "This version of Blotch cannot join that room.")
                    return null
                }
                if (!message.roomCode.equals(roomCode, ignoreCase = true)) {
                    reject(socket, "That room code does not match.")
                    return null
                }
                val outcome = engineMutex.withLock {
                    engine.join(message.name, message.avatarIndex)
                }
                when (outcome) {
                    is JoinOutcome.Rejected -> {
                        reject(socket, outcome.reason)
                        null
                    }

                    is JoinOutcome.Accepted -> {
                        val session = ClientSession(outcome.playerId, socket)
                        sessions[outcome.playerId] = session
                        val snapshot = engineMutex.withLock { engine.snapshot(includeStrokes = true) }
                        session.send(
                            ServerMessage.Welcome(
                                playerId = outcome.playerId,
                                resumeToken = outcome.resumeToken,
                                isHost = outcome.isHost,
                                snapshot = snapshot
                            )
                        )
                        broadcastState(includeStrokes = false)
                        outcome.playerId to session
                    }
                }
            }

            is ClientMessage.Resume -> {
                if (!message.roomCode.equals(roomCode, ignoreCase = true)) {
                    reject(socket, "That room code does not match.")
                    return null
                }
                val outcome = engineMutex.withLock {
                    engine.resume(message.playerId, message.token)
                }
                when (outcome) {
                    is ResumeOutcome.Rejected -> {
                        reject(socket, outcome.reason)
                        null
                    }

                    is ResumeOutcome.Accepted -> {
                        val existing = sessions.remove(outcome.playerId)
                        if (existing != null) {
                            runCatching { existing.close("Reconnected from another session.") }
                        }
                        val session = ClientSession(outcome.playerId, socket)
                        sessions[outcome.playerId] = session
                        val snapshot = engineMutex.withLock { engine.snapshot(includeStrokes = true) }
                        session.send(
                            ServerMessage.Welcome(
                                playerId = outcome.playerId,
                                resumeToken = message.token,
                                isHost = outcome.isHost,
                                snapshot = snapshot
                            )
                        )
                        val privateState = engineMutex.withLock {
                            engine.privateStateFor(outcome.playerId)
                        }
                        privateState.forEach { session.send(it) }
                        broadcastState(includeStrokes = false)
                        outcome.playerId to session
                    }
                }
            }

            else -> {
                reject(socket, "Join a room first.")
                null
            }
        }
    }

    private suspend fun reject(socket: WebSocketSession, reason: String) {
        runCatching {
            socket.send(Frame.Text(encodeServer(ServerMessage.Error(reason))))
            socket.close(CloseReason(CloseReason.Codes.NORMAL, reason))
        }
    }

    private suspend fun handlePlayerMessage(playerId: String, message: ClientMessage) {
        val result = engineMutex.withLock {
            engine.handle(playerId, message)
        }
        deliver(result.deliveries)
        if (result.stateChanged) broadcastState(result.includeStrokes)
        result.kickedPlayerIds.forEach { kicked ->
            val session = sessions.remove(kicked)
            if (session != null) {
                runCatching { session.close("Removed from the room.") }
            }
        }
        if (result.closeRoom) {
            stop()
        }
    }

    private suspend fun deliver(deliveries: List<Delivery>) {
        deliveries.forEach { delivery ->
            if (delivery.targetPlayerId == null) {
                sessions.values.toList().forEach {
                    runCatching { it.send(delivery.message) }
                }
            } else {
                sessions[delivery.targetPlayerId]?.let {
                    runCatching { it.send(delivery.message) }
                }
            }
        }
    }

    private suspend fun broadcastState(includeStrokes: Boolean) {
        if (stopped) return
        val snapshot = engineMutex.withLock { engine.snapshot(includeStrokes) }
        val message = ServerMessage.RoomState(snapshot)
        sessions.values.toList().forEach {
            runCatching { it.send(message) }
        }
    }

    private suspend fun runTicker() {
        var lastTimerTick = 0L
        while (scope.isActive && !stopped) {
            delay(250)
            val result = engineMutex.withLock { engine.tick() }
            deliver(result.deliveries)
            if (result.stateChanged) broadcastState(result.includeStrokes)
            if (result.closeRoom) {
                stop()
                return
            }
            val now = System.currentTimeMillis()
            if (now - lastTimerTick >= 1_000L) {
                lastTimerTick = now
                val timer = engineMutex.withLock {
                    val phase = engine.currentPhase
                    if (phase == GamePhase.CHOOSING ||
                        phase == GamePhase.DRAWING ||
                        phase == GamePhase.REVEAL
                    ) {
                        ServerMessage.TimerTick(engine.timerRemainingMs())
                    } else {
                        null
                    }
                }
                if (timer != null) {
                    sessions.values.toList().forEach {
                        runCatching { it.send(timer) }
                    }
                }
            }
        }
    }

    private class ClientSession(
        val playerId: String,
        private val socket: WebSocketSession
    ) {
        private val sendMutex = Mutex()

        suspend fun send(message: ServerMessage) {
            sendMutex.withLock {
                socket.send(Frame.Text(encodeServer(message)))
            }
        }

        suspend fun close(reason: String) {
            runCatching {
                socket.close(CloseReason(CloseReason.Codes.NORMAL, reason))
            }
        }
    }
}
