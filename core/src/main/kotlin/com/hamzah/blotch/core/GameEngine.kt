package com.hamzah.blotch.core

import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

sealed interface JoinOutcome {
    data class Accepted(
        val playerId: String,
        val resumeToken: String,
        val isHost: Boolean
    ) : JoinOutcome

    data class Rejected(val reason: String) : JoinOutcome
}

sealed interface ResumeOutcome {
    data class Accepted(val playerId: String, val isHost: Boolean) : ResumeOutcome
    data class Rejected(val reason: String) : ResumeOutcome
}

class GameEngine(
    val roomCode: String,
    private val wordBank: WordBank = WordBank(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val random: Random = Random.Default,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val tokenGenerator: () -> String = { UUID.randomUUID().toString() },
    private val disconnectGraceMs: Long = 20_000L
) {
    private data class PlayerState(
        val id: String,
        val name: String,
        val avatarIndex: Int,
        val resumeToken: String,
        val isHost: Boolean,
        val joinedAt: Long,
        var score: Int = 0,
        var connected: Boolean = true,
        var guessed: Boolean = false,
        var disconnectedAt: Long? = null
    )

    private data class BoardStroke(
        val id: String,
        val tool: DrawTool,
        val color: Long,
        val width: Float,
        val points: MutableList<PointDto>,
        var complete: Boolean = false
    )

    private var phase: GamePhase = GamePhase.LOBBY
    private var settings = GameSettings()
    private var hostId: String? = null
    private val players = linkedMapOf<String, PlayerState>()
    private var currentDrawerId: String? = null
    private var turnIndex = 0
    private var totalTurns = 0
    private val turnOrder = mutableListOf<String>()
    private var deadline = 0L
    private var drawingStartedAt = 0L
    private var currentWord: WordEntry? = null
    private var revealedWord: String? = null
    private var pendingOptions: List<WordEntry> = emptyList()
    private var revealedIndices = mutableSetOf<Int>()
    private var hintStage = 0
    private val usedWords = mutableSetOf<String>()
    private val strokes = mutableListOf<BoardStroke>()
    private val messages = mutableListOf<ChatEntry>()
    private var nextChatId = 1L
    private var winnerNames: List<String> = emptyList()
    private val lastGuessAt = mutableMapOf<String, Long>()
    private val outbox = mutableListOf<Delivery>()
    private var activePlayerId: String? = null

    val hostPlayerId: String? get() = hostId
    val currentPhase: GamePhase get() = phase
    val playerCount: Int get() = players.size

    fun join(name: String, avatarIndex: Int): JoinOutcome {
        if (phase != GamePhase.LOBBY) {
            return JoinOutcome.Rejected("The game has already started.")
        }
        if (players.size >= settings.maxPlayers) {
            return JoinOutcome.Rejected("This room is full.")
        }
        val cleanName = sanitizeName(name)
        if (cleanName.isBlank()) return JoinOutcome.Rejected("Please enter a name.")
        if (players.values.any { it.name.equals(cleanName, ignoreCase = true) }) {
            return JoinOutcome.Rejected("That name is already taken.")
        }
        val now = clock()
        val player = PlayerState(
            id = idGenerator(),
            name = cleanName,
            avatarIndex = avatarIndex.coerceIn(0, 7),
            resumeToken = tokenGenerator(),
            isHost = players.isEmpty(),
            joinedAt = now
        )
        if (player.isHost) hostId = player.id
        players[player.id] = player
        addSystemMessage(ChatKind.JOIN, player.name)
        return JoinOutcome.Accepted(player.id, player.resumeToken, player.isHost)
    }

    fun resume(playerId: String, token: String): ResumeOutcome {
        val player = players[playerId]
        if (player == null || player.resumeToken != token) {
            return ResumeOutcome.Rejected("This session has expired.")
        }
        player.connected = true
        player.disconnectedAt = null
        return ResumeOutcome.Accepted(player.id, player.isHost)
    }

    fun privateStateFor(playerId: String): List<ServerMessage> {
        if (playerId != currentDrawerId) return emptyList()
        return when (phase) {
            GamePhase.CHOOSING -> if (pendingOptions.isEmpty()) {
                emptyList()
            } else {
                listOf(
                    ServerMessage.WordOptions(
                        pendingOptions.map { WordOption(it.word, it.category) },
                        deadline
                    )
                )
            }

            GamePhase.DRAWING -> currentWord?.let {
                listOf(ServerMessage.PrivateWord(it.word, it.category))
            } ?: emptyList()

            else -> emptyList()
        }
    }

    fun handle(playerId: String, message: ClientMessage): EngineResult {
        outbox.clear()
        activePlayerId = playerId
        val player = players[playerId] ?: return errorResult("You are not in this room.")
        if (!player.connected) {
            player.connected = true
            player.disconnectedAt = null
        }
        return when (message) {
            is ClientMessage.StartGame -> startGame(player)
            is ClientMessage.UpdateSettings -> updateSettings(player, message.settings)
            is ClientMessage.ChooseWord -> chooseWord(player, message.index)
            is ClientMessage.StrokeStart -> startStroke(player, message)
            is ClientMessage.StrokeAppend -> appendStroke(player, message)
            is ClientMessage.StrokeEnd -> endStroke(player, message)
            is ClientMessage.Undo -> undo(player)
            is ClientMessage.Clear -> clearBoard(player)
            is ClientMessage.Guess -> guess(player, message.text)
            is ClientMessage.Chat -> chat(player, message.text)
            is ClientMessage.Kick -> kick(player, message.playerId)
            is ClientMessage.PlayAgain -> playAgain(player)
            is ClientMessage.Leave -> leave(player)
            is ClientMessage.Ping -> {
                outbox += Delivery(playerId, ServerMessage.Pong(message.clientTimeMs))
                result()
            }

            is ClientMessage.Join, is ClientMessage.Resume ->
                errorResult("Already joined.")
        }
    }

    fun tick(): EngineResult {
        outbox.clear()
        val now = clock()
        var changed = false
        var includeStrokes = false

        when (phase) {
            GamePhase.CHOOSING -> if (now >= deadline) {
                val choice = pendingOptions.randomOrNull(random)
                if (choice != null) {
                    startDrawing(choice, now)
                } else {
                    endTurn(now)
                }
                changed = true
                includeStrokes = true
            }

            GamePhase.DRAWING -> {
                val hintChanged = revealHintIfNeeded(now)
                if (now >= deadline) {
                    endTurn(now)
                    changed = true
                } else if (hintChanged) {
                    changed = true
                }
                val eligible = players.values.count {
                    it.connected && it.id != currentDrawerId && !it.guessed
                }
                if (eligible == 0) {
                    endTurn(now)
                    changed = true
                }
            }

            GamePhase.REVEAL -> if (now >= deadline) {
                advanceTurn(now)
                changed = true
                includeStrokes = true
            }

            GamePhase.LOBBY, GamePhase.GAME_OVER -> Unit
        }

        val disconnected = players.values.filter {
            !it.isHost && !it.connected && it.disconnectedAt != null &&
                now - it.disconnectedAt!! >= disconnectGraceMs
        }
        if (disconnected.isNotEmpty()) {
            disconnected.forEach { gone ->
                players.remove(gone.id)
                addSystemMessage(ChatKind.LEAVE, gone.name)
                if (currentDrawerId == gone.id) {
                    endTurn(now)
                    includeStrokes = true
                }
            }
            changed = true
        }

        return if (changed) result(stateChanged = true, includeStrokes = includeStrokes) else result()
    }

    fun markDisconnected(playerId: String): EngineResult {
        outbox.clear()
        val player = players[playerId] ?: return result()
        if (player.isHost) {
            player.connected = false
            player.disconnectedAt = clock()
            return result(stateChanged = true)
        }
        player.connected = false
        player.disconnectedAt = clock()
        return result(stateChanged = true)
    }

    fun snapshot(includeStrokes: Boolean): RoomSnapshot = RoomSnapshot(
        roomCode = roomCode,
        phase = phase,
        hostId = hostId,
        settings = settings,
        players = players.values.map {
            PlayerDto(
                id = it.id,
                name = it.name,
                avatarIndex = it.avatarIndex,
                score = it.score,
                connected = it.connected,
                guessed = it.guessed,
                isHost = it.isHost,
                isDrawer = it.id == currentDrawerId
            )
        },
        currentDrawerId = currentDrawerId,
        turnNumber = if (phase == GamePhase.LOBBY) 0 else turnIndex + 1,
        totalTurns = totalTurns,
        remainingMs = remainingMs(),
        wordHint = publicHint(),
        wordLength = currentWord?.word?.count { it.isLetter() } ?: 0,
        revealedWord = revealedWord,
        messages = messages.toList(),
        strokes = if (includeStrokes) strokes.map { it.toDto() } else emptyList(),
        includesStrokes = includeStrokes,
        canStart = phase == GamePhase.LOBBY && hostId != null &&
            players.values.count { it.connected } >= 2,
        winnerNames = winnerNames,
        nextDrawerId = if (phase == GamePhase.REVEAL) upcomingDrawerId() else null
    )

    fun playerName(playerId: String): String? = players[playerId]?.name

    fun connectedPlayerIds(): List<String> = players.values.filter { it.connected }.map { it.id }

    fun timerRemainingMs(): Long = remainingMs()

    private fun startGame(player: PlayerState): EngineResult {
        if (!player.isHost) return errorResult("Only the host can start the game.")
        if (phase != GamePhase.LOBBY) return errorResult("The game is already running.")
        val connected = players.values.filter { it.connected }
        if (connected.size < 2) return errorResult("You need at least two players.")
        settings = settings.sanitized()
        winnerNames = emptyList()
        revealedWord = null
        currentWord = null
        usedWords.clear()
        strokes.clear()
        messages.clear()
        nextChatId = 1L
        players.values.forEach {
            it.score = 0
            it.guessed = false
        }
        turnOrder.clear()
        turnOrder += connected.shuffled(random).map { it.id }
        totalTurns = turnOrder.size * settings.rounds
        turnIndex = 0
        beginTurn(clock())
        return result(stateChanged = true, includeStrokes = true)
    }

    private fun updateSettings(player: PlayerState, newSettings: GameSettings): EngineResult {
        if (!player.isHost) return errorResult("Only the host can change settings.")
        if (phase != GamePhase.LOBBY) return errorResult("Settings are locked once the game starts.")
        settings = newSettings.sanitized()
        return result(stateChanged = true)
    }

    private fun chooseWord(player: PlayerState, index: Int): EngineResult {
        if (phase != GamePhase.CHOOSING) return errorResult("It is not time to choose a word.")
        if (player.id != currentDrawerId) return errorResult("Only the drawer can choose a word.")
        val chosen = pendingOptions.getOrNull(index)
            ?: return errorResult("That word choice is not available.")
        pendingOptions = emptyList()
        startDrawing(chosen, clock())
        return result(stateChanged = true, includeStrokes = true)
    }

    private fun beginTurn(now: Long) {
        val activeOrder = turnOrder.filter { players[it]?.connected == true }
        if (activeOrder.isEmpty()) {
            finishGame()
            return
        }
        while (turnIndex < totalTurns) {
            val candidate = turnOrder[turnIndex % turnOrder.size]
            if (players[candidate]?.connected == true) break
            turnIndex++
        }
        if (turnIndex >= totalTurns) {
            finishGame()
            return
        }
        currentDrawerId = turnOrder[turnIndex % turnOrder.size]
        players.values.forEach { it.guessed = false }
        currentWord = null
        revealedWord = null
        pendingOptions = wordBank.options(
            language = settings.wordLanguage,
            random = random,
            usedKeys = usedWords,
            count = 3
        )
        revealedIndices.clear()
        hintStage = 0
        strokes.clear()
        phase = GamePhase.CHOOSING
        deadline = now + WORD_CHOICE_MS
        val drawerName = players[currentDrawerId]?.name ?: "Player"
        addSystemMessage(ChatKind.TURN_START, drawerName)
        val drawerId = currentDrawerId
        if (drawerId != null) {
            outbox += Delivery(
                drawerId,
                ServerMessage.WordOptions(
                    pendingOptions.map { WordOption(it.word, it.category) },
                    deadline
                )
            )
        }
    }

    private fun startDrawing(choice: WordEntry, now: Long) {
        currentWord = choice
        usedWords += choice.key
        phase = GamePhase.DRAWING
        drawingStartedAt = now
        deadline = now + settings.drawSeconds * 1_000L
        revealedIndices.clear()
        hintStage = 0
        currentDrawerId?.let {
            outbox += Delivery(it, ServerMessage.PrivateWord(choice.word, choice.category))
        }
    }

    private fun revealHintIfNeeded(now: Long): Boolean {
        val word = currentWord ?: return false
        val duration = settings.drawSeconds * 1_000L
        if (duration <= 0) return false
        val remainingRatio = (deadline - now).toDouble() / duration
        val targetStage = when {
            remainingRatio <= 0.30 -> 2
            remainingRatio <= 0.60 -> 1
            else -> 0
        }
        if (targetStage <= hintStage) return false
        val letterCount = word.word.count { it.isLetter() }
        val maxRevealed = (letterCount - 1).coerceAtLeast(0)
        repeat(targetStage - hintStage) {
            if (revealedIndices.size >= maxRevealed) return@repeat
            val candidates = word.word.indices.filter {
                word.word[it].isLetter() && !revealedIndices.contains(it)
            }
            if (candidates.isNotEmpty()) {
                revealedIndices += candidates.random(random)
            }
        }
        hintStage = targetStage
        return true
    }

    private fun guess(player: PlayerState, rawText: String): EngineResult {
        if (phase != GamePhase.DRAWING) return errorResult("Guessing is closed right now.")
        if (player.id == currentDrawerId) return errorResult("The drawer cannot guess.")
        if (player.guessed) return errorResult("You already guessed this word.")
        val word = currentWord ?: return errorResult("There is no active word.")
        val text = sanitizeText(rawText, 120)
        if (text.isBlank()) return result()
        val now = clock()
        val last = lastGuessAt[player.id] ?: 0L
        if (now - last < 400L) return result()
        lastGuessAt[player.id] = now

        if (word.accepts(text)) {
            player.guessed = true
            val remaining = (deadline - now).coerceAtLeast(0L)
            val fraction = remaining.toDouble() / (settings.drawSeconds * 1_000.0)
            val points = 50 + (150 * fraction).roundToInt()
            player.score += points
            players[currentDrawerId]?.let { it.score += 25 }
            addSystemMessage(ChatKind.CORRECT, player.name)
            outbox += Delivery(
                player.id,
                ServerMessage.GuessFeedback(
                    correct = true,
                    close = false,
                    points = points,
                    message = word.word
                )
            )
            val everyoneGuessed = players.values
                .filter { it.connected && it.id != currentDrawerId }
                .all { it.guessed }
            if (everyoneGuessed) endTurn(now)
            return result(stateChanged = true)
        }

        addChatMessage(player.name, text)
        val close = word.aliases.any { GuessNormalizer.isClose(text, it) } ||
            GuessNormalizer.isClose(text, word.word)
        outbox += Delivery(
            player.id,
            ServerMessage.GuessFeedback(
                correct = false,
                close = close,
                points = 0,
                message = if (close) "Very close!" else null
            )
        )
        return result(stateChanged = true)
    }

    private fun chat(player: PlayerState, rawText: String): EngineResult {
        if (phase == GamePhase.DRAWING && player.id == currentDrawerId) {
            return errorResult("The drawer cannot chat while drawing.")
        }
        if (phase == GamePhase.DRAWING && player.guessed) {
            return errorResult("You already guessed. Chat is locked until the reveal.")
        }
        val text = sanitizeText(rawText, 120)
        if (text.isBlank()) return result()
        addChatMessage(player.name, text)
        return result(stateChanged = true)
    }

    private fun kick(player: PlayerState, targetId: String): EngineResult {
        if (!player.isHost) return errorResult("Only the host can remove players.")
        if (targetId == player.id) return errorResult("The host cannot remove themselves.")
        val target = players[targetId] ?: return errorResult("That player is no longer here.")
        players.remove(targetId)
        addSystemMessage(ChatKind.LEAVE, target.name)
        outbox += Delivery(targetId, ServerMessage.Kicked("The host removed you from the room."))
        if (currentDrawerId == targetId) {
            endTurn(clock())
        }
        return result(
            stateChanged = true,
            includeStrokes = currentDrawerId == targetId,
            kickedPlayerIds = listOf(targetId)
        )
    }

    private fun playAgain(player: PlayerState): EngineResult {
        if (!player.isHost) return errorResult("Only the host can restart the room.")
        if (phase != GamePhase.GAME_OVER) return errorResult("The game is still running.")
        phase = GamePhase.LOBBY
        currentDrawerId = null
        currentWord = null
        revealedWord = null
        winnerNames = emptyList()
        pendingOptions = emptyList()
        revealedIndices.clear()
        strokes.clear()
        usedWords.clear()
        turnOrder.clear()
        turnIndex = 0
        totalTurns = 0
        players.values.forEach {
            it.score = 0
            it.guessed = false
        }
        return result(stateChanged = true, includeStrokes = true)
    }

    private fun leave(player: PlayerState): EngineResult {
        if (player.isHost) {
            return result(closeRoom = true)
        }
        players.remove(player.id)
        addSystemMessage(ChatKind.LEAVE, player.name)
        if (currentDrawerId == player.id) endTurn(clock())
        return result(stateChanged = true)
    }

    private fun startStroke(player: PlayerState, message: ClientMessage.StrokeStart): EngineResult {
        if (!canDraw(player)) return result()
        if (strokes.size >= MAX_STROKES) return result()
        val point = sanitizePoint(message.point) ?: return result()
        if (strokes.any { it.id == message.strokeId }) return result()
        val stroke = BoardStroke(
            id = message.strokeId,
            tool = message.tool,
            color = message.color,
            width = message.width.coerceIn(0.0005f, 0.2f),
            points = mutableListOf(point)
        )
        strokes += stroke
        outbox += Delivery(
            null,
            ServerMessage.StrokeStarted(
                strokeId = stroke.id,
                tool = stroke.tool,
                color = stroke.color,
                width = stroke.width,
                point = point
            )
        )
        return result()
    }

    private fun appendStroke(player: PlayerState, message: ClientMessage.StrokeAppend): EngineResult {
        if (!canDraw(player)) return result()
        val stroke = strokes.firstOrNull { it.id == message.strokeId && !it.complete } ?: return result()
        if (stroke.points.size >= MAX_POINTS_PER_STROKE) return result()
        val incoming = message.points.take(64).mapNotNull { sanitizePoint(it) }
        if (incoming.isEmpty()) return result()
        val room = MAX_POINTS_PER_STROKE - stroke.points.size
        val accepted = incoming.take(room)
        stroke.points += accepted
        outbox += Delivery(null, ServerMessage.StrokeAppended(stroke.id, accepted))
        return result()
    }

    private fun endStroke(player: PlayerState, message: ClientMessage.StrokeEnd): EngineResult {
        if (!canDraw(player)) return result()
        val stroke = strokes.firstOrNull { it.id == message.strokeId && !it.complete } ?: return result()
        stroke.complete = true
        outbox += Delivery(null, ServerMessage.StrokeEnded(stroke.id))
        return result()
    }

    private fun undo(player: PlayerState): EngineResult {
        if (!canDraw(player)) return result()
        if (strokes.isEmpty()) return result()
        strokes.removeAt(strokes.lastIndex)
        outbox += Delivery(null, ServerMessage.BoardUndo)
        return result()
    }

    private fun clearBoard(player: PlayerState): EngineResult {
        if (!canDraw(player)) return result()
        strokes.clear()
        outbox += Delivery(null, ServerMessage.BoardClear)
        return result()
    }

    private fun canDraw(player: PlayerState): Boolean =
        phase == GamePhase.DRAWING && player.id == currentDrawerId && player.connected

    private fun endTurn(now: Long) {
        val word = currentWord
        revealedWord = word?.word
        phase = GamePhase.REVEAL
        deadline = now + REVEAL_MS
        addSystemMessage(ChatKind.REVEAL, word?.word)
    }

    private fun advanceTurn(now: Long) {
        revealedWord = null
        currentWord = null
        revealedIndices.clear()
        currentDrawerId = null
        turnIndex++
        if (turnIndex >= totalTurns) {
            finishGame()
        } else {
            messages.clear()
            nextChatId = 1L
            beginTurn(now)
        }
    }

    private fun upcomingDrawerId(): String? {
        var index = turnIndex + 1
        while (index < totalTurns) {
            val candidate = turnOrder[index % turnOrder.size]
            if (players[candidate]?.connected == true) return candidate
            index++
        }
        return null
    }

    private fun finishGame() {
        phase = GamePhase.GAME_OVER
        currentDrawerId = null
        currentWord = null
        revealedWord = null
        pendingOptions = emptyList()
        deadline = 0L
        val best = players.values.maxOfOrNull { it.score } ?: 0
        winnerNames = players.values.filter { it.score == best }.map { it.name }
        addSystemMessage(ChatKind.GAME_OVER, winnerNames.joinToString(", "))
    }

    private fun remainingMs(): Long {
        return when (phase) {
            GamePhase.CHOOSING, GamePhase.DRAWING, GamePhase.REVEAL ->
                (deadline - clock()).coerceAtLeast(0L)

            else -> 0L
        }
    }

    private fun publicHint(): String {
        val word = currentWord ?: return ""
        return buildString {
            word.word.forEachIndexed { index, char ->
                when {
                    char.isWhitespace() -> append("  ")
                    !char.isLetter() -> append(char)
                    revealedIndices.contains(index) -> append(char)
                    else -> append('_')
                }
                if (char.isLetter() || revealedIndices.contains(index)) append(' ')
            }
        }.trim()
    }

    private fun addSystemMessage(kind: ChatKind, name: String?, text: String? = null) {
        messages += ChatEntry(
            id = nextChatId++,
            kind = kind,
            authorName = name,
            text = text.orEmpty()
        )
        if (messages.size > MAX_MESSAGES) {
            messages.removeAt(0)
        }
    }

    private fun addChatMessage(name: String, text: String) {
        messages += ChatEntry(
            id = nextChatId++,
            kind = ChatKind.CHAT,
            authorName = name,
            text = text
        )
        if (messages.size > MAX_MESSAGES) {
            messages.removeAt(0)
        }
    }

    private fun result(
        stateChanged: Boolean = false,
        includeStrokes: Boolean = false,
        kickedPlayerIds: List<String> = emptyList(),
        closeRoom: Boolean = false
    ) = EngineResult(
        stateChanged = stateChanged,
        includeStrokes = includeStrokes,
        deliveries = outbox.toList(),
        kickedPlayerIds = kickedPlayerIds,
        closeRoom = closeRoom
    ).also { outbox.clear() }

    private fun errorResult(message: String): EngineResult {
        val target = activePlayerId
        outbox.clear()
        return EngineResult(
            deliveries = listOf(Delivery(target, ServerMessage.Error(message)))
        )
    }

    private fun sanitizeName(input: String): String =
        input.filterNot { it.isISOControl() }.trim().take(16)

    private fun sanitizeText(input: String, max: Int): String =
        input.filterNot { it.isISOControl() }.trim().take(max)

    private fun sanitizePoint(point: PointDto): PointDto? {
        if (!point.x.isFinite() || !point.y.isFinite()) return null
        return PointDto(point.x.coerceIn(0f, 1f), point.y.coerceIn(0f, 1f))
    }

    private fun BoardStroke.toDto() = StrokeDto(
        id = id,
        tool = tool,
        color = color,
        width = width,
        points = points.toList(),
        complete = complete
    )

    private companion object {
        const val WORD_CHOICE_MS = 15_000L
        const val REVEAL_MS = 3_000L
        const val MAX_MESSAGES = 80
        const val MAX_STROKES = 600
        const val MAX_POINTS_PER_STROKE = 4_000
    }
}
