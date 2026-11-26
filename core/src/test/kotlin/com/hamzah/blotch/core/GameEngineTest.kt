package com.hamzah.blotch.core

import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {
    private class Harness(seed: Int = 7) {
        var now = 1_000L
        private var ids = 0
        private var tokens = 0
        val engine = GameEngine(
            roomCode = "ABC123",
            clock = { now },
            random = Random(seed),
            idGenerator = { "p${++ids}" },
            tokenGenerator = { "t${++tokens}" },
            disconnectGraceMs = 20_000L
        )

        fun join(name: String, avatar: Int = 0): JoinOutcome.Accepted =
            engine.join(name, avatar) as JoinOutcome.Accepted

        fun snapshot(includeStrokes: Boolean = true) = engine.snapshot(includeStrokes)

        fun start(hostId: String): RoomSnapshot {
            engine.handle(hostId, ClientMessage.StartGame)
            return snapshot()
        }

        fun choose(drawerId: String, index: Int = 0): Pair<RoomSnapshot, String> {
            val result = engine.handle(drawerId, ClientMessage.ChooseWord(index))
            val word = result.deliveries
                .map { it.message }
                .filterIsInstance<ServerMessage.PrivateWord>()
                .single()
                .word
            return snapshot() to word
        }
    }

    @Test
    fun firstPlayerHostsAndOthersJoin() {
        val h = Harness()
        val host = h.join("Host")
        val guest = h.join("Guest", 1)
        assertTrue(host.isHost)
        assertFalse(guest.isHost)
        val snapshot = h.snapshot()
        assertEquals(GamePhase.LOBBY, snapshot.phase)
        assertEquals(2, snapshot.players.size)
        assertEquals(host.playerId, snapshot.hostId)
        assertTrue(snapshot.canStart)
    }

    @Test
    fun onlyHostCanStartAndChangeSettings() {
        val h = Harness()
        val host = h.join("Host")
        val guest = h.join("Guest")
        val rejectedStart = h.engine.handle(guest.playerId, ClientMessage.StartGame)
        val error = rejectedStart.deliveries.single()
        assertEquals(guest.playerId, error.targetPlayerId)
        assertTrue(error.message is ServerMessage.Error)
        assertEquals(GamePhase.LOBBY, h.snapshot().phase)

        h.engine.handle(
            host.playerId,
            ClientMessage.UpdateSettings(GameSettings(wordLanguage = WordLanguage.ARABIC))
        )
        assertEquals(WordLanguage.ARABIC, h.snapshot().settings.wordLanguage)

        val rejectedSettings = h.engine.handle(
            guest.playerId,
            ClientMessage.UpdateSettings(GameSettings(wordLanguage = WordLanguage.ENGLISH))
        )
        assertEquals(guest.playerId, rejectedSettings.deliveries.single().targetPlayerId)
        assertEquals(WordLanguage.ARABIC, h.snapshot().settings.wordLanguage)
    }

    @Test
    fun hostSelectedArabicWordsAreUsed() {
        val h = Harness(seed = 11)
        val host = h.join("Host")
        h.join("Guest")
        h.engine.handle(
            host.playerId,
            ClientMessage.UpdateSettings(
                GameSettings(wordLanguage = WordLanguage.ARABIC, rounds = 1, drawSeconds = 60)
            )
        )
        val choosing = h.start(host.playerId)
        assertEquals(GamePhase.CHOOSING, choosing.phase)
        assertEquals(WordLanguage.ARABIC, choosing.settings.wordLanguage)
        val drawer = choosing.currentDrawerId!!
        val options = h.engine.privateStateFor(drawer)
            .filterIsInstance<ServerMessage.WordOptions>()
            .single()
            .options
        assertEquals(3, options.size)
        val arabic = Regex("[\\u0600-\\u06FF]")
        assertTrue(options.all { arabic.containsMatchIn(it.word) })
        val (drawing, word) = h.choose(drawer)
        assertEquals(GamePhase.DRAWING, drawing.phase)
        assertTrue(arabic.containsMatchIn(word))
        assertTrue(drawing.wordHint.contains("_"))
        assertEquals(WordLanguage.ARABIC, drawing.settings.wordLanguage)
    }

    @Test
    fun correctGuessScoresAndPublicSnapshotHidesSecret() {
        val h = Harness(seed = 5)
        val host = h.join("Host")
        val guest = h.join("Guest", 1)
        val choosing = h.start(host.playerId)
        val drawerId = choosing.currentDrawerId!!
        val guesserId = if (drawerId == host.playerId) guest.playerId else host.playerId
        val (_, word) = h.choose(drawerId)
        val drawing = h.snapshot(includeStrokes = false)
        val serialized = Json.encodeToString(RoomSnapshot.serializer(), drawing)
        assertFalse(serialized.contains("\"$word\""))

        h.engine.handle(guesserId, ClientMessage.Guess(word))
        val revealed = h.snapshot()
        assertEquals(GamePhase.REVEAL, revealed.phase)
        assertEquals(word, revealed.revealedWord)
        val guesser = revealed.players.single { it.id == guesserId }
        val drawer = revealed.players.single { it.id == drawerId }
        assertTrue(guesser.score > 0)
        assertEquals(25, drawer.score)
        assertTrue(guesser.guessed)
    }

    @Test
    fun chatClearsWhenTheNextTurnBegins() {
        val h = Harness(seed = 5)
        val host = h.join("Host")
        val guest = h.join("Guest")
        val choosing = h.start(host.playerId)
        val drawer = choosing.currentDrawerId!!
        val guesser = if (drawer == host.playerId) guest.playerId else host.playerId
        val (_, word) = h.choose(drawer)
        h.engine.handle(guesser, ClientMessage.Chat("hello"))
        assertTrue(h.snapshot().messages.any { it.kind == ChatKind.CHAT && it.text == "hello" })
        h.engine.handle(guesser, ClientMessage.Guess(word))
        val reveal = h.snapshot()
        assertEquals(GamePhase.REVEAL, reveal.phase)
        assertNotNull(reveal.nextDrawerId)
        h.now += 4_000L
        h.engine.tick()
        val nextTurn = h.snapshot()
        assertEquals(GamePhase.CHOOSING, nextTurn.phase)
        assertTrue(nextTurn.messages.none { it.text == "hello" })
        assertTrue(nextTurn.messages.all { it.kind == ChatKind.TURN_START })
        assertEquals(reveal.nextDrawerId, nextTurn.currentDrawerId)
    }

    @Test
    fun drawerCannotChatWhileDrawing() {
        val h = Harness(seed = 6)
        val host = h.join("Host")
        val guest = h.join("Guest")
        val choosing = h.start(host.playerId)
        val drawer = choosing.currentDrawerId!!
        h.choose(drawer)
        val result = h.engine.handle(drawer, ClientMessage.Chat("hello"))
        val error = result.deliveries.single().message
        assertTrue(error is ServerMessage.Error)
        assertEquals("The drawer cannot chat while drawing.", (error as ServerMessage.Error).message)
        val chat = h.snapshot().messages.filter { it.kind == ChatKind.CHAT }
        assertTrue(chat.none { it.authorName == "Host" || it.authorName == "Guest" })
        assertTrue(guest.playerId.isNotBlank())
    }

    @Test
    fun closeGuessIsPrivateFeedback() {
        val h = Harness(seed = 5)
        val host = h.join("Host")
        val guest = h.join("Guest", 1)
        val choosing = h.start(host.playerId)
        val drawerId = choosing.currentDrawerId!!
        val guesserId = if (drawerId == host.playerId) guest.playerId else host.playerId
        val options = h.engine.privateStateFor(drawerId)
            .filterIsInstance<ServerMessage.WordOptions>()
            .single()
            .options
        val longIndex = options.indexOfFirst { it.word.length >= 5 }.coerceAtLeast(0)
        val (_, word) = h.choose(drawerId, longIndex)
        val close = if (word.length > 4) word.dropLast(1) + "x" else word + "x"
        val result = h.engine.handle(guesserId, ClientMessage.Guess(close))
        val feedback = result.deliveries
            .map { it.message }
            .filterIsInstance<ServerMessage.GuessFeedback>()
            .single()
        assertFalse(feedback.correct)
        if (word.length >= 5) assertTrue(feedback.close)
    }

    @Test
    fun timerMovesThroughTurnsAndEndsGame() {
        val h = Harness(seed = 2)
        val host = h.join("Host")
        val guest = h.join("Guest")
        h.engine.handle(
            host.playerId,
            ClientMessage.UpdateSettings(GameSettings(rounds = 1, drawSeconds = 30))
        )
        var snapshot = h.start(host.playerId)
        val firstDrawer = snapshot.currentDrawerId!!
        h.choose(firstDrawer)
        h.now += 31_000
        h.engine.tick()
        snapshot = h.snapshot()
        assertEquals(GamePhase.REVEAL, snapshot.phase)
        assertNotNull(snapshot.nextDrawerId)
        assertTrue(snapshot.nextDrawerId != firstDrawer)
        h.now += 7_000
        h.engine.tick()
        snapshot = h.snapshot()
        assertEquals(GamePhase.CHOOSING, snapshot.phase)
        assertEquals(2, snapshot.turnNumber)
        val secondDrawer = snapshot.currentDrawerId!!
        assertTrue(secondDrawer != firstDrawer)
        h.choose(secondDrawer)
        h.now += 31_000
        h.engine.tick()
        h.now += 7_000
        h.engine.tick()
        assertEquals(GamePhase.GAME_OVER, h.snapshot().phase)
        assertTrue(h.snapshot().winnerNames.isNotEmpty())
        assertTrue(guest.playerId.isNotBlank())
    }

    @Test
    fun hintRevealsLettersButNeverTheWholeWord() {
        val h = Harness(seed = 8)
        val host = h.join("Host")
        h.join("Guest")
        h.engine.handle(
            host.playerId,
            ClientMessage.UpdateSettings(GameSettings(rounds = 1, drawSeconds = 30))
        )
        val choosing = h.start(host.playerId)
        val drawer = choosing.currentDrawerId!!
        val (initial, word) = h.choose(drawer)
        val initialHint = initial.wordHint
        h.now += 14_000
        h.engine.tick()
        val laterHint = h.snapshot().wordHint
        assertTrue(initialHint != laterHint)
        assertTrue(laterHint.contains("_"))
    }

    @Test
    fun reconnectRestoresThePlayer() {
        val h = Harness()
        val host = h.join("Host")
        val guest = h.join("Guest")
        h.engine.markDisconnected(guest.playerId)
        assertEquals(false, h.snapshot().players.single { it.id == guest.playerId }.connected)
        val resumed = h.engine.resume(guest.playerId, guest.resumeToken)
        assertTrue(resumed is ResumeOutcome.Accepted)
        assertEquals(true, h.snapshot().players.single { it.id == guest.playerId }.connected)
        val bad = h.engine.resume(guest.playerId, "wrong")
        assertTrue(bad is ResumeOutcome.Rejected)
        assertNotNull(host.playerId)
    }

    @Test
    fun strokesOnlyComeFromTheDrawer() {
        val h = Harness(seed = 4)
        val host = h.join("Host")
        val guest = h.join("Guest")
        val choosing = h.start(host.playerId)
        val drawer = choosing.currentDrawerId!!
        val spectator = if (drawer == host.playerId) guest.playerId else host.playerId
        h.choose(drawer)
        val start = ClientMessage.StrokeStart(
            strokeId = "s1",
            tool = DrawTool.PEN,
            color = 0xFFFF0000,
            width = 0.01f,
            point = PointDto(0.1f, 0.2f)
        )
        h.engine.handle(spectator, start)
        assertTrue(h.snapshot(true).strokes.isEmpty())
        h.engine.handle(drawer, start)
        assertTrue(h.snapshot(true).strokes.isNotEmpty())
        h.engine.handle(
            drawer,
            ClientMessage.StrokeAppend("s1", listOf(PointDto(2f, -1f)))
        )
        val point = h.snapshot(true).strokes.single().points.last()
        assertEquals(1f, point.x)
        assertEquals(0f, point.y)
    }
}
