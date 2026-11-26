package com.hamzah.blotch.core

import kotlinx.serialization.Serializable

enum class WordLanguage {
    ENGLISH,
    ARABIC
}

enum class GamePhase {
    LOBBY,
    CHOOSING,
    DRAWING,
    REVEAL,
    GAME_OVER
}

enum class DrawTool {
    PEN,
    ERASER
}

enum class ChatKind {
    CHAT,
    JOIN,
    LEAVE,
    TURN_START,
    CORRECT,
    CLOSE,
    REVEAL,
    GAME_OVER
}

@Serializable
data class GameSettings(
    val wordLanguage: WordLanguage = WordLanguage.ENGLISH,
    val rounds: Int = 3,
    val drawSeconds: Int = 80,
    val maxPlayers: Int = 8
) {
    fun sanitized(): GameSettings = copy(
        rounds = rounds.coerceIn(1, 5),
        drawSeconds = drawSeconds.coerceIn(30, 180),
        maxPlayers = maxPlayers.coerceIn(2, 8)
    )
}

@Serializable
data class WordOption(
    val word: String,
    val category: String
)

@Serializable
data class PointDto(
    val x: Float,
    val y: Float
)

@Serializable
data class StrokeDto(
    val id: String,
    val tool: DrawTool,
    val color: Long,
    val width: Float,
    val points: List<PointDto>,
    val complete: Boolean
)

@Serializable
data class PlayerDto(
    val id: String,
    val name: String,
    val avatarIndex: Int,
    val score: Int,
    val connected: Boolean,
    val guessed: Boolean,
    val isHost: Boolean,
    val isDrawer: Boolean
)

@Serializable
data class ChatEntry(
    val id: Long,
    val kind: ChatKind,
    val authorName: String? = null,
    val text: String = ""
)

@Serializable
data class RoomSnapshot(
    val roomCode: String,
    val phase: GamePhase,
    val hostId: String?,
    val settings: GameSettings,
    val players: List<PlayerDto>,
    val currentDrawerId: String?,
    val turnNumber: Int,
    val totalTurns: Int,
    val remainingMs: Long,
    val wordHint: String,
    val wordLength: Int,
    val revealedWord: String?,
    val messages: List<ChatEntry>,
    val strokes: List<StrokeDto>,
    val includesStrokes: Boolean,
    val canStart: Boolean,
    val winnerNames: List<String> = emptyList(),
    val nextDrawerId: String? = null
)

@Serializable
data class WordChoiceState(
    val options: List<WordOption>,
    val deadlineEpochMs: Long
)
