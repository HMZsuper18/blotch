package com.hamzah.blotch

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamzah.blotch.core.GamePhase
import com.hamzah.blotch.core.GameSettings
import com.hamzah.blotch.core.PlayerDto
import com.hamzah.blotch.core.RoomSnapshot
import com.hamzah.blotch.core.WordLanguage
import com.hamzah.blotch.net.ConnectionState
import com.hamzah.blotch.ui.BlotchTheme
import com.hamzah.blotch.ui.screens.RoomScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class RoomScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun lobby(): RoomSnapshot = RoomSnapshot(
        roomCode = "ABC123",
        phase = GamePhase.LOBBY,
        hostId = "p1",
        settings = GameSettings(wordLanguage = WordLanguage.ARABIC, rounds = 3, drawSeconds = 80),
        players = listOf(
            PlayerDto("p1", "Hamzah", 0, 0, true, false, true, false),
            PlayerDto("p2", "Sara", 1, 0, true, false, false, false)
        ),
        currentDrawerId = null,
        turnNumber = 0,
        totalTurns = 0,
        remainingMs = 0L,
        wordHint = "",
        wordLength = 0,
        revealedWord = null,
        messages = emptyList(),
        strokes = emptyList(),
        includesStrokes = false,
        canStart = true,
        winnerNames = emptyList()
    )

    @Test
    fun lobbyShowsRoomCodePlayersAndHostWordLanguageControl() {
        val room = lobby()
        compose.setContent {
            BlotchTheme {
                RoomScreen(
                    state = RoomUiState(
                        screen = AppScreen.ROOM,
                        playerId = "p1",
                        isHost = true,
                        connection = ConnectionState.CONNECTED,
                        room = room
                    ),
                    onChooseWord = {},
                    onGuess = {},
                    onChat = {},
                    onUndo = {},
                    onClear = {},
                    onBeginStroke = { _, _, _, _ -> "" },
                    onAppendStroke = { _, _ -> },
                    onCompleteStroke = { _, _ -> },
                    onStart = {},
                    onPlayAgain = {},
                    onSettings = {},
                    onKick = {},
                    onLeave = {}
                )
            }
        }
        compose.onAllNodesWithText("ABC123").onFirst().assertExists()
        compose.onNodeWithText("Hamzah").assertIsDisplayed()
        compose.onNodeWithText("Sara").assertIsDisplayed()
        compose.onNodeWithText("Word language").assertExists()
        compose.onNodeWithText("Arabic").assertExists()
        compose.onNodeWithText("Start game").assertExists()
    }

    @Test
    fun revealSplashShowsWordAndNextDrawer() {
        val room = lobby().copy(
            phase = GamePhase.REVEAL,
            currentDrawerId = "p2",
            nextDrawerId = "p1",
            revealedWord = "CAT",
            turnNumber = 1,
            totalTurns = 6,
            remainingMs = 2_500L
        )
        compose.setContent {
            BlotchTheme {
                RoomScreen(
                    state = RoomUiState(
                        screen = AppScreen.ROOM,
                        playerId = "p1",
                        isHost = true,
                        connection = ConnectionState.CONNECTED,
                        room = room
                    ),
                    onChooseWord = {},
                    onGuess = {},
                    onChat = {},
                    onUndo = {},
                    onClear = {},
                    onBeginStroke = { _, _, _, _ -> "" },
                    onAppendStroke = { _, _ -> },
                    onCompleteStroke = { _, _ -> },
                    onStart = {},
                    onPlayAgain = {},
                    onSettings = {},
                    onKick = {},
                    onLeave = {}
                )
            }
        }
        compose.onAllNodesWithText("The word was").onFirst().assertExists()
        compose.onAllNodesWithText("CAT").onFirst().assertExists()
        compose.onNodeWithText("Up next").assertExists()
    }

    @Test
    fun drawerSeesLockedChatInsteadOfGuessInput() {
        val room = lobby().copy(
            phase = GamePhase.DRAWING,
            currentDrawerId = "p2",
            turnNumber = 1,
            totalTurns = 6,
            remainingMs = 55_000L,
            wordHint = "C _ T",
            wordLength = 3,
            includesStrokes = true
        )
        compose.setContent {
            BlotchTheme {
                RoomScreen(
                    state = RoomUiState(
                        screen = AppScreen.ROOM,
                        playerId = "p2",
                        isHost = false,
                        connection = ConnectionState.CONNECTED,
                        room = room
                    ),
                    onChooseWord = {},
                    onGuess = {},
                    onChat = {},
                    onUndo = {},
                    onClear = {},
                    onBeginStroke = { _, _, _, _ -> "" },
                    onAppendStroke = { _, _ -> },
                    onCompleteStroke = { _, _ -> },
                    onStart = {},
                    onPlayAgain = {},
                    onSettings = {},
                    onKick = {},
                    onLeave = {}
                )
            }
        }
        compose.onNodeWithText("The drawer cannot chat while drawing.").assertExists()
        compose.onNodeWithText("Type your guess…").assertDoesNotExist()
    }

    @Test
    fun leaderboardDialogOpensFromGame() {
        val room = lobby().copy(
            phase = GamePhase.DRAWING,
            currentDrawerId = "p2",
            turnNumber = 1,
            totalTurns = 6,
            remainingMs = 55_000L,
            wordHint = "C _ T",
            wordLength = 3,
            includesStrokes = true
        )
        compose.setContent {
            BlotchTheme {
                RoomScreen(
                    state = RoomUiState(
                        screen = AppScreen.ROOM,
                        playerId = "p1",
                        isHost = true,
                        connection = ConnectionState.CONNECTED,
                        room = room
                    ),
                    onChooseWord = {},
                    onGuess = {},
                    onChat = {},
                    onUndo = {},
                    onClear = {},
                    onBeginStroke = { _, _, _, _ -> "" },
                    onAppendStroke = { _, _ -> },
                    onCompleteStroke = { _, _ -> },
                    onStart = {},
                    onPlayAgain = {},
                    onSettings = {},
                    onKick = {},
                    onLeave = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Leaderboard").performClick()
        compose.onNodeWithText("Leaderboard").assertExists()
        compose.onNodeWithText("Hamzah").assertExists()
    }

    @Test
    fun arabicHintSlotsKeepOrderInAnLtrUi() {
        val room = lobby().copy(
            phase = GamePhase.DRAWING,
            currentDrawerId = "p2",
            turnNumber = 1,
            totalTurns = 6,
            remainingMs = 55_000L,
            wordHint = "ن م ر",
            wordLength = 3,
            settings = GameSettings(wordLanguage = WordLanguage.ARABIC, rounds = 3, drawSeconds = 80)
        )
        compose.setContent {
            BlotchTheme {
                RoomScreen(
                    state = RoomUiState(
                        screen = AppScreen.ROOM,
                        playerId = "p1",
                        isHost = true,
                        connection = ConnectionState.CONNECTED,
                        room = room
                    ),
                    onChooseWord = {},
                    onGuess = {},
                    onChat = {},
                    onUndo = {},
                    onClear = {},
                    onBeginStroke = { _, _, _, _ -> "" },
                    onAppendStroke = { _, _ -> },
                    onCompleteStroke = { _, _ -> },
                    onStart = {},
                    onPlayAgain = {},
                    onSettings = {},
                    onKick = {},
                    onLeave = {}
                )
            }
        }
        val first = compose.onAllNodesWithText("ن").onFirst().getUnclippedBoundsInRoot()
        val last = compose.onAllNodesWithText("ر").onFirst().getUnclippedBoundsInRoot()
        assertTrue("first Arabic letter must be to the right of the last", first.left > last.left)
    }

    @Test
    fun longRevealWordFitsOnOneLine() {
        val room = lobby().copy(
            phase = GamePhase.REVEAL,
            currentDrawerId = "p2",
            nextDrawerId = "p1",
            revealedWord = "ELECTRONICS",
            turnNumber = 1,
            totalTurns = 6,
            remainingMs = 2_500L,
            settings = GameSettings(wordLanguage = WordLanguage.ARABIC, rounds = 3, drawSeconds = 80)
        )
        compose.setContent {
            BlotchTheme {
                RoomScreen(
                    state = RoomUiState(
                        screen = AppScreen.ROOM,
                        playerId = "p1",
                        isHost = true,
                        connection = ConnectionState.CONNECTED,
                        room = room
                    ),
                    onChooseWord = {},
                    onGuess = {},
                    onChat = {},
                    onUndo = {},
                    onClear = {},
                    onBeginStroke = { _, _, _, _ -> "" },
                    onAppendStroke = { _, _ -> },
                    onCompleteStroke = { _, _ -> },
                    onStart = {},
                    onPlayAgain = {},
                    onSettings = {},
                    onKick = {},
                    onLeave = {}
                )
            }
        }
        val action = compose.onNodeWithTag("reveal_word")
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            ?.action
        val layouts = mutableListOf<TextLayoutResult>()
        compose.runOnIdle { action?.invoke(layouts) }
        val result = layouts.firstOrNull()
        assertNotNull(result)
        assertFalse("word must not be vertically clipped", result!!.hasVisualOverflow)
        assertTrue("word must fit on one line", result!!.lineCount == 1)
    }

    @Test
    fun gameShowsHintTimerAndGuessInputForGuesser() {
        val room = lobby().copy(
            phase = GamePhase.DRAWING,
            currentDrawerId = "p2",
            turnNumber = 1,
            totalTurns = 6,
            remainingMs = 55_000L,
            wordHint = "C _ T",
            wordLength = 3,
            includesStrokes = true
        )
        compose.setContent {
            BlotchTheme {
                RoomScreen(
                    state = RoomUiState(
                        screen = AppScreen.ROOM,
                        playerId = "p1",
                        isHost = true,
                        connection = ConnectionState.CONNECTED,
                        room = room
                    ),
                    onChooseWord = {},
                    onGuess = {},
                    onChat = {},
                    onUndo = {},
                    onClear = {},
                    onBeginStroke = { _, _, _, _ -> "" },
                    onAppendStroke = { _, _ -> },
                    onCompleteStroke = { _, _ -> },
                    onStart = {},
                    onPlayAgain = {},
                    onSettings = {},
                    onKick = {},
                    onLeave = {}
                )
            }
        }
        compose.onNodeWithText("Guess the word").assertExists()
        compose.onNodeWithContentDescription("C _ T").assertExists()
        compose.onNodeWithText("55s").assertExists()
        compose.onNodeWithText("Type your guess…").assertExists()
    }
}
