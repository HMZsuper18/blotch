package com.hamzah.blotch.ui.game

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import com.hamzah.blotch.ui.BlotchIcons
import com.hamzah.blotch.R
import com.hamzah.blotch.RoomUiState
import com.hamzah.blotch.core.ChatKind
import com.hamzah.blotch.core.DrawTool
import com.hamzah.blotch.core.GamePhase
import com.hamzah.blotch.core.PlayerDto
import com.hamzah.blotch.core.PointDto
import com.hamzah.blotch.core.RoomSnapshot
import com.hamzah.blotch.core.StrokeDto
import com.hamzah.blotch.core.WordLanguage
import com.hamzah.blotch.core.WordOption
import com.hamzah.blotch.net.ConnectionState
import com.hamzah.blotch.ui.AvatarColors
import com.hamzah.blotch.ui.BlobAvatar
import com.hamzah.blotch.ui.Blue
import com.hamzah.blotch.ui.Coral
import com.hamzah.blotch.ui.CoralDark
import com.hamzah.blotch.ui.Ink
import com.hamzah.blotch.ui.InkSoft
import com.hamzah.blotch.ui.InkCard
import com.hamzah.blotch.ui.Paper
import com.hamzah.blotch.ui.Mint
import com.hamzah.blotch.ui.Peach
import com.hamzah.blotch.ui.Purple
import com.hamzah.blotch.ui.Rose
import com.hamzah.blotch.ui.Teal
import com.hamzah.blotch.ui.TealDark
import com.hamzah.blotch.ui.TimerRing
import com.hamzah.blotch.ui.Yellow
import com.hamzah.blotch.ui.categoryLabel
import com.hamzah.blotch.ui.chatEntryText
import com.hamzah.blotch.ui.languageLabel
import com.hamzah.blotch.ui.screens.RoomHeader
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val DrawColors = listOf(Ink, Coral, Yellow, Teal, Blue, Purple, Peach, Rose)

@Composable
internal fun GameContent(
    state: RoomUiState,
    room: RoomSnapshot,
    onChooseWord: (Int) -> Unit,
    onGuess: (String) -> Unit,
    onChat: (String) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onBeginStroke: (DrawTool, Long, Float, PointDto) -> String,
    onAppendStroke: (String, List<PointDto>) -> Unit,
    onCompleteStroke: (String, StrokeDto) -> Unit,
    onLeaveRequest: () -> Unit
) {
    val me = state.me
    val isDrawer = room.currentDrawerId == state.playerId
    val drawer = room.players.firstOrNull { it.id == room.currentDrawerId }
    var colorIndex by rememberSaveable { mutableIntStateOf(0) }
    var customColorArgb by rememberSaveable { mutableLongStateOf(0L) }
    var customHue by rememberSaveable { mutableFloatStateOf(-1f) }
    var penWidth by rememberSaveable { mutableFloatStateOf(0.010f) }
    var eraserWidth by rememberSaveable { mutableFloatStateOf(0.036f) }
    var eraser by rememberSaveable { mutableStateOf(false) }
    var showThickness by rememberSaveable { mutableStateOf(false) }
    var showLeaderboard by remember { mutableStateOf(false) }
    val customColor = if (customColorArgb != 0L) Color(customColorArgb.toInt()) else null
    val tool = if (eraser) DrawTool.ERASER else DrawTool.PEN
    val color = if (eraser) Color.White else customColor ?: DrawColors[colorIndex]
    val width = if (eraser) eraserWidth else penWidth
    val onPickColor: (Int) -> Unit = { index ->
        colorIndex = index
        customColorArgb = 0L
        customHue = -1f
        eraser = false
        showThickness = false
    }
    val onPickHue: (Float) -> Unit = { hue ->
        customHue = hue
        customColorArgb = Color.hsv(hue.coerceIn(0f, 359.9f), 0.68f, 0.95f)
            .toArgb()
            .toLong() and 0xFFFF_FFFFL
        eraser = false
        showThickness = false
    }
    val onWidth: (Float) -> Unit = { next ->
        if (eraser) eraserWidth = next else penWidth = next
    }
    val onEraser: () -> Unit = {
        if (eraser) {
            showThickness = true
        } else {
            eraser = true
            showThickness = false
        }
    }
    val canDraw = isDrawer && room.phase == GamePhase.DRAWING &&
        state.connection == ConnectionState.CONNECTED
    val remaining = smoothRemaining(room.remainingMs)
    val totalMs = when (room.phase) {
        GamePhase.CHOOSING -> 15_000L
        GamePhase.DRAWING -> room.settings.drawSeconds * 1_000L
        GamePhase.REVEAL -> 3_000L
        else -> 1L
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val horizontal = maxWidth > 660.dp && maxWidth > maxHeight * 1.15f
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            RoomHeader(
                roomCode = room.roomCode,
                connection = state.connection,
                onLeaveRequest = onLeaveRequest
            )
            Spacer(Modifier.height(6.dp))
            if (horizontal) {
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        StatusAndWord(
                            room = room,
                            isDrawer = isDrawer,
                            secretWord = state.secretWord,
                            remainingMs = remaining,
                            totalMs = totalMs,
                            drawer = drawer
                        )
                        Spacer(Modifier.height(6.dp))
                        BoardArea(
                            modifier = Modifier.weight(1f),
                            room = room,
                            state = state,
                            isDrawer = isDrawer,
                            canDraw = canDraw,
                            tool = tool,
                            color = color,
                            width = width,
                            onChooseWord = onChooseWord,
                            onBeginStroke = onBeginStroke,
                            onAppendStroke = onAppendStroke,
                            onCompleteStroke = onCompleteStroke
                        )
                        if (canDraw) {
                            Spacer(Modifier.height(8.dp))
                            DrawingTools(
                                colorIndex = colorIndex,
                                customColor = customColor,
                                customHue = customHue,
                                penWidth = penWidth,
                                eraserWidth = eraserWidth,
                                eraser = eraser,
                                showThickness = showThickness,
                                onColor = onPickColor,
                                onHue = onPickHue,
                                onWidth = onWidth,
                                onToggleThickness = { showThickness = !showThickness },
                                onEraser = onEraser,
                                onUndo = onUndo,
                                onClear = onClear
                            )
                        }
                    }
                    Column(Modifier.width(330.dp).fillMaxHeight()) {
                        PlayerHeader(
                            onLeaderboard = { showLeaderboard = true }
                        )
                        PlayerStrip(room = room, playerId = state.playerId, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        ChatPanel(
                            room = room,
                            playerId = state.playerId,
                            isDrawer = isDrawer,
                            guessed = me?.guessed == true,
                            onGuess = onGuess,
                            onChat = onChat,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    StatusAndWord(
                        room = room,
                        isDrawer = isDrawer,
                        secretWord = state.secretWord,
                        remainingMs = remaining,
                        totalMs = totalMs,
                        drawer = drawer
                    )
                    Spacer(Modifier.height(6.dp))
                    BoardArea(
                        modifier = Modifier.weight(1f),
                        room = room,
                        state = state,
                        isDrawer = isDrawer,
                        canDraw = canDraw,
                        tool = tool,
                        color = color,
                        width = width,
                        onChooseWord = onChooseWord,
                        onBeginStroke = onBeginStroke,
                        onAppendStroke = onAppendStroke,
                        onCompleteStroke = onCompleteStroke
                    )
                    if (canDraw) {
                        Spacer(Modifier.height(6.dp))
                            DrawingTools(
                                colorIndex = colorIndex,
                                customColor = customColor,
                                customHue = customHue,
                                penWidth = penWidth,
                                eraserWidth = eraserWidth,
                                eraser = eraser,
                                showThickness = showThickness,
                                onColor = onPickColor,
                                onHue = onPickHue,
                                onWidth = onWidth,
                                onToggleThickness = { showThickness = !showThickness },
                                onEraser = onEraser,
                                onUndo = onUndo,
                                onClear = onClear
                            )
                    }
                    Spacer(Modifier.height(6.dp))
                    PlayerHeader(onLeaderboard = { showLeaderboard = true })
                    PlayerStrip(room = room, playerId = state.playerId)
                    Spacer(Modifier.height(6.dp))
                    ChatPanel(
                        room = room,
                        playerId = state.playerId,
                        isDrawer = isDrawer,
                        guessed = me?.guessed == true,
                        onGuess = onGuess,
                        onChat = onChat,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.72f)
                            .heightIn(min = 124.dp)
                    )
                }
            }
        }
    }

    if (showLeaderboard) {
        LeaderboardDialog(
            room = room,
            playerId = state.playerId,
            onDismiss = { showLeaderboard = false }
        )
    }
}

@Composable
private fun PlayerHeader(onLeaderboard: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.players),
            style = MaterialTheme.typography.titleMedium,
            color = Ink
        )
        IconButton(onClick = onLeaderboard) {
            Icon(
                BlotchIcons.Leaderboard,
                contentDescription = stringResource(R.string.leaderboard),
                tint = CoralDark
            )
        }
    }
}

@Composable
private fun LeaderboardDialog(
    room: RoomSnapshot,
    playerId: String?,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Paper,
            border = BorderStroke(1.5.dp, Ink.copy(alpha = 0.12f)),
            shadowElevation = 10.dp
        ) {
            Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            BlotchIcons.Trophy,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                            tint = CoralDark
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.leaderboard),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(BlotchIcons.Close, contentDescription = null, tint = InkSoft)
                    }
                }
                Spacer(Modifier.height(6.dp))
                room.players.sortedByDescending { it.score }.forEachIndexed { index, player ->
                    val rankColor = when (index) {
                        0 -> Yellow
                        1 -> Mint
                        2 -> Peach
                        else -> Ink.copy(alpha = 0.06f)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(rankColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${index + 1}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = Ink
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        BlobAvatar(player.avatarIndex, 34.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(
                            if (player.id == playerId) {
                                "${player.name} · ${stringResource(R.string.you_badge)}"
                            } else {
                                player.name
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (player.connected) Ink else InkSoft
                        )
                        Text(
                            "${player.score}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Ink
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusAndWord(
    room: RoomSnapshot,
    isDrawer: Boolean,
    secretWord: String?,
    remainingMs: Long,
    totalMs: Long,
    drawer: PlayerDto?
) {
    val drawerName = drawer?.name.orEmpty()
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimerRing(
            remainingMs = remainingMs,
            totalMs = totalMs,
            size = 54.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(
                    R.string.turn_progress,
                    room.turnNumber.coerceAtLeast(1),
                    room.totalTurns.coerceAtLeast(1)
                ),
                style = MaterialTheme.typography.labelMedium,
                color = InkSoft
            )
            when (room.phase) {
                GamePhase.CHOOSING -> Text(
                    stringResource(R.string.choosing_word, drawerName),
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    maxLines = 2
                )

                GamePhase.REVEAL -> {
                    Text(
                        stringResource(R.string.reveal_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSoft
                    )
                    Text(
                        room.revealedWord.orEmpty(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Ink,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                else -> {
                    Text(
                        if (isDrawer) stringResource(R.string.your_word) else stringResource(R.string.word_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSoft
                    )
                    if (isDrawer) {
                        Text(
                            secretWord.orEmpty(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else {
                        WordHintSlots(
                            hint = room.wordHint,
                            rtl = room.settings.wordLanguage == WordLanguage.ARABIC
                        )
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Yellow.copy(alpha = 0.55f)
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        BlotchIcons.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = Ink
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        languageLabel(room.settings.wordLanguage),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Ink
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.time_short, (remainingMs / 1000L).toInt()),
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                color = if (remainingMs < 15_000L) CoralDark else Ink
            )
        }
    }
}

@Composable
private fun WordHintSlots(hint: String, rtl: Boolean) {
    val tokens = remember(hint) {
        hint.split(Regex("\\s+")).filter { it.isNotEmpty() }
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .semantics { contentDescription = hint },
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tokens.forEach { token ->
                Box(
                    Modifier.width(23.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        token,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardArea(
    modifier: Modifier,
    room: RoomSnapshot,
    state: RoomUiState,
    isDrawer: Boolean,
    canDraw: Boolean,
    tool: DrawTool,
    color: Color,
    width: Float,
    onChooseWord: (Int) -> Unit,
    onBeginStroke: (DrawTool, Long, Float, PointDto) -> String,
    onAppendStroke: (String, List<PointDto>) -> Unit,
    onCompleteStroke: (String, StrokeDto) -> Unit
) {
    BoxWithConstraints(
        modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val aspect = 4f / 3f
        val boardWidth = if (maxWidth / maxHeight > aspect) maxHeight * aspect else maxWidth
        val boardHeight = boardWidth / aspect
        val shape = RoundedCornerShape(26.dp)
        Box(
            Modifier
                .size(boardWidth, boardHeight)
                .border(2.dp, Ink.copy(alpha = 0.16f), shape)
                .clip(shape)
                .background(Color.White)
        ) {
            DrawingBoard(
                strokes = state.strokes,
                canDraw = canDraw,
                tool = tool,
                color = color,
                width = width,
                modifier = Modifier.fillMaxSize(),
                onBegin = onBeginStroke,
                onAppend = onAppendStroke,
                onComplete = onCompleteStroke
            )
            when (room.phase) {
                GamePhase.CHOOSING -> ChoosingOverlay(
                    room = room,
                    isDrawer = isDrawer,
                    options = state.wordOptions,
                    onChooseWord = onChooseWord
                )

                else -> Unit
            }
        }
    }
}

@Composable
private fun ChoosingOverlay(
    room: RoomSnapshot,
    isDrawer: Boolean,
    options: List<WordOption>,
    onChooseWord: (Int) -> Unit
) {
    val drawer = room.players.firstOrNull { it.id == room.currentDrawerId }
    Box(
        Modifier
            .fillMaxSize()
            .background(Paper.copy(alpha = 0.97f))
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isDrawer) {
            Column(
                Modifier
                    .widthIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.choose_word),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    stringResource(R.string.choose_word_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                if (options.isEmpty()) {
                    CircularProgressIndicator(color = Teal)
                } else {
                    val colors = listOf(Yellow, Teal, Peach)
                    options.forEachIndexed { index, option ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onChooseWord(index) },
                            shape = RoundedCornerShape(20.dp),
                            color = colors[index % colors.size],
                            border = BorderStroke(2.dp, Ink.copy(alpha = 0.16f))
                        ) {
                            Column(
                                Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    option.word,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Ink,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    categoryLabel(option.category),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSoft
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(16.dp)
            ) {
                CircularProgressIndicator(color = Teal)
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.choosing_word, drawer?.name.orEmpty()),
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun DrawingTools(
    colorIndex: Int,
    customColor: Color?,
    customHue: Float,
    penWidth: Float,
    eraserWidth: Float,
    eraser: Boolean,
    showThickness: Boolean,
    onColor: (Int) -> Unit,
    onHue: (Float) -> Unit,
    onWidth: (Float) -> Unit,
    onToggleThickness: () -> Unit,
    onEraser: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DrawColors.forEachIndexed { index, preset ->
                val selected = !eraser && customColor == null && colorIndex == index
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(preset)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) Ink else Ink.copy(alpha = 0.15f),
                            shape = CircleShape
                        )
                        .clickable { onColor(index) }
                )
            }
            Spacer(Modifier.width(2.dp))
            WideHueSelector(
                customHue = customHue,
                onHue = onHue,
                modifier = Modifier
                    .width(96.dp)
                    .height(30.dp)
            )
        }
        Spacer(Modifier.height(5.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolChip(
                label = stringResource(R.string.thickness),
                icon = BlotchIcons.Thickness,
                selected = showThickness,
                onClick = onToggleThickness
            )
            ToolChip(
                label = stringResource(R.string.eraser),
                icon = BlotchIcons.Eraser,
                selected = eraser,
                onClick = onEraser
            )
            ToolChip(
                label = stringResource(R.string.undo),
                icon = BlotchIcons.Undo,
                selected = false,
                onClick = onUndo
            )
            ToolChip(
                label = stringResource(R.string.clear),
                icon = BlotchIcons.Clear,
                selected = false,
                onClick = onClear
            )
        }
        if (showThickness) {
            val activeWidth = if (eraser) eraserWidth else penWidth
            val range = if (eraser) 0.012f..0.08f else 0.003f..0.04f
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    BlotchIcons.Thickness,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = InkSoft
                )
                Spacer(Modifier.width(6.dp))
                Slider(
                    value = activeWidth.coerceIn(range.start, range.endInclusive),
                    onValueChange = onWidth,
                    valueRange = range,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = CoralDark,
                        activeTrackColor = CoralDark,
                        inactiveTrackColor = Ink.copy(alpha = 0.12f)
                    )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.thickness),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkSoft
                )
            }
        }
    }
}

@Composable
private fun WideHueSelector(
    customHue: Float,
    onHue: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier
            .clip(RoundedCornerShape(50))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun pick(x: Float) {
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        onHue((x / widthPx).coerceIn(0f, 0.999f) * 360f)
                    }
                    pick(down.position.x)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (change.positionChanged()) {
                            pick(change.position.x)
                            change.consume()
                        }
                    }
                }
            }
    ) {
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Red,
                    Color.Yellow,
                    Color.Green,
                    Color.Cyan,
                    Color.Blue,
                    Color.Magenta,
                    Color.Red
                )
            ),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
        if (customHue >= 0f) {
            val x = size.width * (customHue.coerceIn(0f, 359.9f) / 360f)
            drawCircle(
                color = Color.White,
                radius = size.height * 0.34f,
                center = Offset(x, size.height / 2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.dp.toPx()
                )
            )
            drawCircle(
                color = Color.White,
                radius = 2.dp.toPx(),
                center = Offset(x, size.height / 2f)
            )
        }
    }
}

@Composable
private fun ToolChip(
    label: String,
    icon: ImageVector? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Ink else Color.White,
        border = BorderStroke(1.dp, Ink.copy(alpha = 0.18f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = if (selected) Paper else Ink
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Paper else Ink
            )
        }
    }
}

@Composable
private fun PlayerStrip(
    room: RoomSnapshot,
    playerId: String?,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        items(room.players, key = { it.id }) { player ->
            PlayerChip(player = player, isMe = player.id == playerId)
        }
    }
}

@Composable
private fun PlayerChip(player: PlayerDto, isMe: Boolean) {
    val isDrawer = player.isDrawer
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isDrawer -> Yellow.copy(alpha = 0.7f)
            isMe -> Teal.copy(alpha = 0.18f)
            else -> Color.White
        },
        border = BorderStroke(1.dp, Ink.copy(alpha = 0.1f))
    ) {
        Row(
            Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlobAvatar(player.avatarIndex, 28.dp)
            Spacer(Modifier.width(6.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        player.name,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (player.connected) Ink else InkSoft.copy(alpha = 0.55f),
                        maxLines = 1
                    )
                    if (isDrawer) {
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            BlotchIcons.Brush,
                            contentDescription = null,
                            modifier = Modifier.size(11.dp),
                            tint = Ink
                        )
                    } else if (player.guessed) {
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            BlotchIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = TealDark
                        )
                    }
                }
                Text(
                    "${player.score}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = InkSoft
                )
            }
        }
    }
}

@Composable
private fun ChatPanel(
    room: RoomSnapshot,
    playerId: String?,
    isDrawer: Boolean,
    guessed: Boolean,
    onGuess: (String) -> Unit,
    onChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val drawerLocked = room.phase == GamePhase.DRAWING && isDrawer
    val guessedLocked = room.phase == GamePhase.DRAWING && guessed
    val locked = drawerLocked || guessedLocked
    val canType = room.phase == GamePhase.DRAWING && !locked
    val placeholder = when {
        drawerLocked -> stringResource(R.string.drawing_chat_locked)
        guessedLocked -> stringResource(R.string.guessed_locked)
        else -> stringResource(R.string.guess_hint)
    }

    LaunchedEffect(room.messages.size) {
        if (room.messages.isNotEmpty()) {
            listState.animateScrollToItem(room.messages.lastIndex)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Ink.copy(alpha = 0.1f))
    ) {
        Column(Modifier.fillMaxSize().padding(8.dp)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(room.messages, key = { it.id }) { entry ->
                    val color = when (entry.kind) {
                        ChatKind.CORRECT -> TealDark
                        ChatKind.REVEAL, ChatKind.GAME_OVER -> CoralDark
                        ChatKind.JOIN, ChatKind.LEAVE, ChatKind.TURN_START -> InkSoft
                        else -> Ink
                    }
                    Text(
                        chatEntryText(entry),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = when (entry.kind) {
                            ChatKind.CORRECT, ChatKind.REVEAL, ChatKind.GAME_OVER -> FontWeight.Bold
                            ChatKind.JOIN, ChatKind.LEAVE, ChatKind.TURN_START -> FontWeight.Medium
                            else -> FontWeight.Normal
                        },
                        color = color
                    )
                }
            }
            if (locked) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Yellow.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            BlotchIcons.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = Ink
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            stringResource(
                                if (drawerLocked) R.string.drawing_chat_locked else R.string.guessed_locked
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(120) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = canType && room.phase == GamePhase.DRAWING,
                        placeholder = {
                            Text(
                                if (room.phase == GamePhase.DRAWING) {
                                    placeholder
                                } else {
                                    stringResource(R.string.chat_hint)
                                },
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (canType && text.isNotBlank()) {
                                onGuess(text.trim())
                                text = ""
                            }
                        })
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoralDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = canType && text.isNotBlank()) {
                                onGuess(text.trim())
                                text = ""
                            }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                BlotchIcons.Send,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.White
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(R.string.send),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun smoothRemaining(serverRemaining: Long): Long {
    var display by remember { mutableLongStateOf(serverRemaining) }
    LaunchedEffect(serverRemaining) {
        display = serverRemaining
        var last = SystemClock.elapsedRealtime()
        while (display > 0L && isActive) {
            delay(200L)
            val now = SystemClock.elapsedRealtime()
            display = (display - (now - last)).coerceAtLeast(0L)
            last = now
        }
    }
    return display
}
