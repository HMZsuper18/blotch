package com.hamzah.blotch.net

import com.hamzah.blotch.core.ClientMessage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import com.hamzah.blotch.core.GamePhase
import com.hamzah.blotch.core.ServerMessage
import java.net.ServerSocket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkGameTest {
    private class ClientLog {
        private val channel = Channel<ServerMessage>(Channel.UNLIMITED)
        private val backlog = mutableListOf<ServerMessage>()

        fun offer(message: ServerMessage) {
            channel.trySend(message)
        }

        suspend fun await(
            timeoutMs: Long = 15_000L,
            predicate: (ServerMessage) -> Boolean
        ): ServerMessage {
            backlog.firstOrNull(predicate)?.let {
                backlog.remove(it)
                return it
            }
            return withTimeout(timeoutMs) {
                while (true) {
                    val message = channel.receive()
                    if (predicate(message)) return@withTimeout message
                    backlog += message
                }
                error("unreachable")
            }
        }

        fun has(predicate: (ServerMessage) -> Boolean): Boolean =
            backlog.any(predicate)
    }

    @Test
    fun aReconnectingPlayerDoesNotGetMarkedDisconnectedByTheOldSocket() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val server = HostServer("ABC123", "127.0.0.1", port)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val hostLog = ClientLog()
        val guestLog = ClientLog()
        val http = HttpClient(OkHttp) { install(WebSockets) }
        var hostClient: RoomClient? = null
        var guestClient: RoomClient? = null
        try {
            server.start()
            hostClient = RoomClient(scope, hostLog::offer) {}
            hostClient.connect("ws://127.0.0.1:$port/ws", ClientMessage.Join("ABC123", "Host", 0))
            hostLog.await { it is ServerMessage.Welcome }

            guestClient = RoomClient(scope, guestLog::offer) {}
            guestClient.connect("ws://127.0.0.1:$port/ws", ClientMessage.Join("ABC123", "Guest", 1))
            val guestWelcome = guestLog.await { it is ServerMessage.Welcome } as ServerMessage.Welcome
            hostLog.await {
                it is ServerMessage.RoomState && it.snapshot.players.size == 2
            }

            guestClient.stop()
            http.webSocket("ws://127.0.0.1:$port/ws") {
                send(
                    Frame.Text(
                        encodeClient(
                            ClientMessage.Resume(
                                roomCode = "ABC123",
                                playerId = guestWelcome.playerId,
                                token = guestWelcome.resumeToken
                            )
                        )
                    )
                )
                val resumed = decodeServer((incoming.receive() as Frame.Text).readText())
                    as ServerMessage.Welcome
                assertFalse(resumed.isHost)
                hostLog.await {
                    it is ServerMessage.RoomState &&
                        it.snapshot.players.singleOrNull { p -> p.id == guestWelcome.playerId }
                            ?.connected == true
                }
            }
        } finally {
            http.close()
            hostClient?.stop()
            guestClient?.stop()
            server.stop()
            scope.cancel()
        }
    }

    @Test
    fun twoClientsCanJoinStartGuessAndReveal() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val server = HostServer("ABC123", "127.0.0.1", port)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val hostLog = ClientLog()
        val guestLog = ClientLog()
        var hostClient: RoomClient? = null
        var guestClient: RoomClient? = null
        try {
            server.start()
            hostClient = RoomClient(
                scope = scope,
                onMessage = hostLog::offer,
                onState = {}
            )
            hostClient.connect(
                "ws://127.0.0.1:$port/ws",
                ClientMessage.Join("ABC123", "Host", 0)
            )
            val hostWelcome = hostLog.await {
                it is ServerMessage.Welcome
            } as ServerMessage.Welcome
            assertTrue(hostWelcome.isHost)

            guestClient = RoomClient(
                scope = scope,
                onMessage = guestLog::offer,
                onState = {}
            )
            guestClient.connect(
                "ws://127.0.0.1:$port/ws",
                ClientMessage.Join("ABC123", "Guest", 1)
            )
            val guestWelcome = guestLog.await {
                it is ServerMessage.Welcome
            } as ServerMessage.Welcome
            assertFalse(guestWelcome.isHost)

            hostLog.await {
                it is ServerMessage.RoomState && it.snapshot.players.size == 2
            }

            hostClient.send(ClientMessage.StartGame)
            val choosing = hostLog.await {
                it is ServerMessage.RoomState && it.snapshot.phase == GamePhase.CHOOSING
            } as ServerMessage.RoomState
            val drawerId = choosing.snapshot.currentDrawerId
            assertNotNull(drawerId)
            val hostIsDrawer = drawerId == hostWelcome.playerId
            val drawerLog = if (hostIsDrawer) hostLog else guestLog
            val otherLog = if (hostIsDrawer) guestLog else hostLog
            val drawerClient = if (hostIsDrawer) hostClient else guestClient
            val otherClient = if (hostIsDrawer) guestClient else hostClient

            val options = drawerLog.await {
                it is ServerMessage.WordOptions
            } as ServerMessage.WordOptions
            assertEquals(3, options.options.size)
            drawerClient.send(ClientMessage.ChooseWord(0))
            val privateWord = drawerLog.await {
                it is ServerMessage.PrivateWord
            } as ServerMessage.PrivateWord
            val drawing = hostLog.await {
                it is ServerMessage.RoomState && it.snapshot.phase == GamePhase.DRAWING
            } as ServerMessage.RoomState
            assertTrue(!drawing.snapshot.includesStrokes || drawing.snapshot.strokes.isEmpty())

            otherClient.send(ClientMessage.Guess(privateWord.word))
            val reveal = hostLog.await {
                it is ServerMessage.RoomState && it.snapshot.phase == GamePhase.REVEAL
            } as ServerMessage.RoomState
            assertEquals(privateWord.word, reveal.snapshot.revealedWord)
            val guesserId = if (hostIsDrawer) guestWelcome.playerId else hostWelcome.playerId
            val guesser = reveal.snapshot.players.single { it.id == guesserId }
            val drawer = reveal.snapshot.players.single { it.id == drawerId }
            assertTrue(guesser.score > 0)
            assertEquals(25, drawer.score)
            assertFalse(
                otherLog.has {
                    it is ServerMessage.PrivateWord ||
                        it is ServerMessage.WordOptions
                }
            )
            val serialized = encodeServer(ServerMessage.RoomState(drawing.snapshot))
            assertFalse(serialized.contains(privateWord.word))
        } finally {
            hostClient?.stop()
            guestClient?.stop()
            server.stop()
            scope.cancel()
        }
    }
}
