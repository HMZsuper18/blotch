package com.hamzah.blotch.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val PROTOCOL_VERSION = 1

@Serializable
sealed interface ClientMessage {
    @Serializable
    @SerialName("join")
    data class Join(
        val roomCode: String,
        val name: String,
        val avatarIndex: Int,
        val protocolVersion: Int = PROTOCOL_VERSION
    ) : ClientMessage

    @Serializable
    @SerialName("resume")
    data class Resume(
        val roomCode: String,
        val playerId: String,
        val token: String
    ) : ClientMessage

    @Serializable
    @SerialName("start_game")
    data object StartGame : ClientMessage

    @Serializable
    @SerialName("update_settings")
    data class UpdateSettings(val settings: GameSettings) : ClientMessage

    @Serializable
    @SerialName("choose_word")
    data class ChooseWord(val index: Int) : ClientMessage

    @Serializable
    @SerialName("stroke_start")
    data class StrokeStart(
        val strokeId: String,
        val tool: DrawTool,
        val color: Long,
        val width: Float,
        val point: PointDto
    ) : ClientMessage

    @Serializable
    @SerialName("stroke_append")
    data class StrokeAppend(
        val strokeId: String,
        val points: List<PointDto>
    ) : ClientMessage

    @Serializable
    @SerialName("stroke_end")
    data class StrokeEnd(val strokeId: String) : ClientMessage

    @Serializable
    @SerialName("undo")
    data object Undo : ClientMessage

    @Serializable
    @SerialName("clear")
    data object Clear : ClientMessage

    @Serializable
    @SerialName("guess")
    data class Guess(val text: String) : ClientMessage

    @Serializable
    @SerialName("chat")
    data class Chat(val text: String) : ClientMessage

    @Serializable
    @SerialName("kick")
    data class Kick(val playerId: String) : ClientMessage

    @Serializable
    @SerialName("play_again")
    data object PlayAgain : ClientMessage

    @Serializable
    @SerialName("leave")
    data object Leave : ClientMessage

    @Serializable
    @SerialName("ping")
    data class Ping(val clientTimeMs: Long) : ClientMessage
}

@Serializable
sealed interface ServerMessage {
    @Serializable
    @SerialName("welcome")
    data class Welcome(
        val playerId: String,
        val resumeToken: String,
        val isHost: Boolean,
        val snapshot: RoomSnapshot
    ) : ServerMessage

    @Serializable
    @SerialName("room_state")
    data class RoomState(val snapshot: RoomSnapshot) : ServerMessage

    @Serializable
    @SerialName("timer")
    data class TimerTick(val remainingMs: Long) : ServerMessage

    @Serializable
    @SerialName("word_options")
    data class WordOptions(
        val options: List<WordOption>,
        val deadlineEpochMs: Long
    ) : ServerMessage

    @Serializable
    @SerialName("private_word")
    data class PrivateWord(
        val word: String,
        val category: String
    ) : ServerMessage

    @Serializable
    @SerialName("stroke_start")
    data class StrokeStarted(
        val strokeId: String,
        val tool: DrawTool,
        val color: Long,
        val width: Float,
        val point: PointDto
    ) : ServerMessage

    @Serializable
    @SerialName("stroke_append")
    data class StrokeAppended(
        val strokeId: String,
        val points: List<PointDto>
    ) : ServerMessage

    @Serializable
    @SerialName("stroke_end")
    data class StrokeEnded(val strokeId: String) : ServerMessage

    @Serializable
    @SerialName("board_undo")
    data object BoardUndo : ServerMessage

    @Serializable
    @SerialName("board_clear")
    data object BoardClear : ServerMessage

    @Serializable
    @SerialName("guess_feedback")
    data class GuessFeedback(
        val correct: Boolean,
        val close: Boolean,
        val points: Int,
        val message: String?
    ) : ServerMessage

    @Serializable
    @SerialName("pong")
    data class Pong(val clientTimeMs: Long) : ServerMessage

    @Serializable
    @SerialName("kicked")
    data class Kicked(val reason: String) : ServerMessage

    @Serializable
    @SerialName("error")
    data class Error(val message: String) : ServerMessage
}

@Serializable
data class Delivery(
    val targetPlayerId: String?,
    val message: ServerMessage
)

data class EngineResult(
    val stateChanged: Boolean = false,
    val includeStrokes: Boolean = false,
    val deliveries: List<Delivery> = emptyList(),
    val kickedPlayerIds: List<String> = emptyList(),
    val closeRoom: Boolean = false
)
