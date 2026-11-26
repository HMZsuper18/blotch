package com.hamzah.blotch.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzah.blotch.ui.BlotchIcons
import com.hamzah.blotch.R
import com.hamzah.blotch.RoomUiState
import com.hamzah.blotch.core.DrawTool
import com.hamzah.blotch.core.GamePhase
import com.hamzah.blotch.core.GameSettings
import com.hamzah.blotch.core.PlayerDto
import com.hamzah.blotch.core.PointDto
import com.hamzah.blotch.core.RoomSnapshot
import com.hamzah.blotch.core.StrokeDto
import com.hamzah.blotch.core.WordLanguage
import com.hamzah.blotch.net.JoinQr
import com.hamzah.blotch.net.RoomAddress
import com.hamzah.blotch.ui.BlotBackground
import com.hamzah.blotch.ui.BlobAvatar
import com.hamzah.blotch.ui.BusyOverlay
import com.hamzah.blotch.ui.ConnectionPill
import com.hamzah.blotch.ui.Coral
import com.hamzah.blotch.ui.CoralDark
import com.hamzah.blotch.ui.Ink
import com.hamzah.blotch.ui.InkCard
import com.hamzah.blotch.ui.BlotchLogo
import com.hamzah.blotch.ui.InkSoft
import com.hamzah.blotch.ui.Mint
import com.hamzah.blotch.ui.Paper
import com.hamzah.blotch.ui.Peach
import com.hamzah.blotch.ui.PrimaryButton
import com.hamzah.blotch.ui.SecondaryButton
import com.hamzah.blotch.ui.SegmentedChoice
import com.hamzah.blotch.ui.Teal
import com.hamzah.blotch.ui.TealDark
import com.hamzah.blotch.ui.Yellow
import com.hamzah.blotch.ui.connectionLabel
import com.hamzah.blotch.ui.game.GameContent
import com.hamzah.blotch.net.ConnectionState

@Composable
fun RoomScreen(
    state: RoomUiState,
    onChooseWord: (Int) -> Unit,
    onGuess: (String) -> Unit,
    onChat: (String) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onBeginStroke: (DrawTool, Long, Float, PointDto) -> String,
    onAppendStroke: (String, List<PointDto>) -> Unit,
    onCompleteStroke: (String, StrokeDto) -> Unit,
    onStart: () -> Unit,
    onPlayAgain: () -> Unit,
    onSettings: (GameSettings) -> Unit,
    onKick: (String) -> Unit,
    onLeave: () -> Unit
) {
    val room = state.room ?: return
    var confirmLeave by remember { mutableStateOf(false) }

    BackHandler { confirmLeave = true }

    BlotBackground {
        Box(Modifier.fillMaxSize()) {
            when (room.phase) {
                GamePhase.LOBBY -> LobbyContent(
                    state = state,
                    room = room,
                    onSettings = onSettings,
                    onKick = onKick,
                    onStart = onStart,
                    onLeaveRequest = { confirmLeave = true }
                )

                GamePhase.GAME_OVER -> ResultsContent(
                    state = state,
                    room = room,
                    onPlayAgain = onPlayAgain,
                    onLeaveRequest = { confirmLeave = true }
                )

                else -> GameContent(
                    state = state,
                    room = room,
                    onChooseWord = onChooseWord,
                    onGuess = onGuess,
                    onChat = onChat,
                    onUndo = onUndo,
                    onClear = onClear,
                    onBeginStroke = onBeginStroke,
                    onAppendStroke = onAppendStroke,
                    onCompleteStroke = onCompleteStroke,
                    onLeaveRequest = { confirmLeave = true }
                )
            }

            if (state.connection != ConnectionState.CONNECTED) {
                BusyOverlay(
                    text = if (state.connection == ConnectionState.RECONNECTING) {
                        stringResource(R.string.reconnecting)
                    } else {
                        stringResource(R.string.connecting)
                    }
                )
            }

            AnimatedVisibility(
                visible = room.phase == GamePhase.REVEAL,
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.97f,
                    animationSpec = tween(220)
                ),
                exit = fadeOut(tween(180))
            ) {
                RevealSplash(room = room)
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.leave_confirm_title)) },
            text = { Text(stringResource(R.string.leave_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    onLeave()
                }) {
                    Text(stringResource(R.string.leave), color = CoralDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp)
        )
    }
}

@Composable
private fun RevealSplash(room: RoomSnapshot) {
    val next = room.nextDrawerId?.let { id -> room.players.firstOrNull { it.id == id } }
    val rawFraction = (room.remainingMs / 3_000f).coerceIn(0f, 1f)
    val fraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = tween(500),
        label = "reveal_progress"
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(Ink)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Coral.copy(alpha = 0.2f),
                radius = size.minDimension * 0.48f,
                center = Offset(size.width * 0.92f, size.height * 0.08f)
            )
            drawCircle(
                color = Teal.copy(alpha = 0.15f),
                radius = size.minDimension * 0.38f,
                center = Offset(size.width * 0.08f, size.height * 0.88f)
            )
            drawCircle(
                color = Yellow.copy(alpha = 0.13f),
                radius = size.minDimension * 0.25f,
                center = Offset(size.width * 0.16f, size.height * 0.2f)
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                BlotchIcons.Trophy,
                contentDescription = null,
                modifier = Modifier.size(38.dp),
                tint = Yellow
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.reveal_title),
                style = MaterialTheme.typography.labelLarge,
                color = Paper.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )
            val revealed = room.revealedWord.orEmpty()
            Text(
                revealed,
                modifier = Modifier.testTag("reveal_word"),
                style = MaterialTheme.typography.displayLarge,
                color = Yellow,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 20.sp,
                    maxFontSize = 64.sp,
                    stepSize = 2.sp
                )
            )
            Spacer(Modifier.height(30.dp))
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Paper.copy(alpha = 0.1f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Paper.copy(alpha = 0.16f))
            ) {
                if (next != null) {
                    Row(
                        Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BlobAvatar(next.avatarIndex, 58.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                stringResource(R.string.next_up),
                                style = MaterialTheme.typography.labelSmall,
                                color = Mint
                            )
                            Text(
                                next.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = Paper
                            )
                        }
                    }
                } else {
                    Row(
                        Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            BlotchIcons.Trophy,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = Yellow
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.final_scores_soon),
                            style = MaterialTheme.typography.titleLarge,
                            color = Paper
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(5.dp)
                .background(Paper.copy(alpha = 0.12f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(5.dp)
                    .background(Yellow)
            )
        }
    }
}

@Composable
internal fun RoomHeader(
    roomCode: String,
    connection: ConnectionState,
    onLeaveRequest: () -> Unit,
    onCopyCode: () -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onCopyCode)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                stringResource(R.string.room_code_label).uppercase(),
                fontSize = 10.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
                color = InkSoft
            )
            Text(
                roomCode,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = Ink,
                letterSpacing = 2.sp
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ConnectionPill(
                text = connectionLabel(connection),
                good = connection == ConnectionState.CONNECTED
            )
            Spacer(Modifier.width(6.dp))
            TextButton(onClick = onLeaveRequest) {
                Icon(
                    BlotchIcons.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = InkSoft
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    stringResource(R.string.leave_room),
                    color = InkSoft,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun LobbyContent(
    state: RoomUiState,
    room: RoomSnapshot,
    onSettings: (GameSettings) -> Unit,
    onKick: (String) -> Unit,
    onStart: () -> Unit,
    onLeaveRequest: () -> Unit
) {
    val context = LocalContext.current
    val address = state.roomAddress
    val qr = remember(address) {
        address?.let { JoinQr.bitmap(JoinQr.buildUri(it), 480) }
    }
    val copyCode = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Blotch room", room.roomCode))
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 720.dp)) {
            RoomHeader(
                roomCode = room.roomCode,
                connection = state.connection,
                onLeaveRequest = onLeaveRequest,
                onCopyCode = copyCode
            )
            Spacer(Modifier.height(14.dp))

            ShareRoomCard(
                roomCode = room.roomCode,
                address = address,
                qr = qr,
                onCopyCode = copyCode
            )

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.players),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Ink
                )
                Text(
                    stringResource(
                        R.string.player_count,
                        room.players.size,
                        room.settings.maxPlayers
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSoft
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                room.players.forEach { player ->
                    PlayerRow(
                        player = player,
                        isMe = player.id == state.playerId,
                        canKick = state.isHost && player.id != state.playerId,
                        onKick = { onKick(player.id) }
                    )
                }
            }
            if (room.players.size < 2) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.need_players),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoralDark,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(18.dp))
            InkCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                BlotchIcons.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(21.dp),
                                tint = CoralDark
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                stringResource(R.string.room_settings),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Ink
                            )
                        }
                        if (!state.isHost) {
                            Text(
                                stringResource(R.string.locked_by_host),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSoft
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            BlotchIcons.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = TealDark
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.word_language),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SegmentedChoice(
                        options = listOf(
                            stringResource(R.string.english) to
                                (room.settings.wordLanguage == WordLanguage.ENGLISH),
                            stringResource(R.string.arabic) to
                                (room.settings.wordLanguage == WordLanguage.ARABIC)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.isHost,
                        onSelect = {
                            if (state.isHost) {
                                onSettings(
                                    room.settings.copy(
                                        wordLanguage = if (it == 0) {
                                            WordLanguage.ENGLISH
                                        } else {
                                            WordLanguage.ARABIC
                                        }
                                    )
                                )
                            }
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    SettingStepper(
                        label = stringResource(R.string.rounds),
                        value = room.settings.rounds.toString(),
                        icon = BlotchIcons.Refresh,
                        enabled = state.isHost,
                        onMinus = {
                            onSettings(room.settings.copy(rounds = (room.settings.rounds - 1).coerceAtLeast(1)))
                        },
                        onPlus = {
                            onSettings(room.settings.copy(rounds = (room.settings.rounds + 1).coerceAtMost(5)))
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingStepper(
                        label = stringResource(R.string.seconds),
                        value = room.settings.drawSeconds.toString(),
                        icon = BlotchIcons.Timer,
                        enabled = state.isHost,
                        onMinus = {
                            onSettings(
                                room.settings.copy(
                                    drawSeconds = (room.settings.drawSeconds - 10).coerceAtLeast(30)
                                )
                            )
                        },
                        onPlus = {
                            onSettings(
                                room.settings.copy(
                                    drawSeconds = (room.settings.drawSeconds + 10).coerceAtMost(180)
                                )
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            if (state.isHost) {
                PrimaryButton(
                    text = stringResource(R.string.start_game),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.canStart,
                    icon = BlotchIcons.Play,
                    onClick = onStart
                )
            } else {
                InkCard(Modifier.fillMaxWidth(), color = Paper, padding = 16.dp) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            BlotchIcons.Hourglass,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Ink
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            stringResource(R.string.waiting_for_host_start),
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            color = Ink
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShareRoomCard(
    roomCode: String,
    address: RoomAddress?,
    qr: android.graphics.Bitmap?,
    onCopyCode: () -> Unit
) {
    InkCard(
        modifier = Modifier.fillMaxWidth(),
        color = Mint,
        padding = 24.dp,
        borderColor = Ink.copy(alpha = 0.1f)
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Teal))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            stringResource(R.string.room_live),
                            style = MaterialTheme.typography.labelMedium,
                            color = TealDark
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        stringResource(R.string.share_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.same_wifi_short),
                        fontSize = 11.sp,
                        color = Ink,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sideBySide = maxWidth >= 460.dp
                if (sideBySide) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CodeBlock(
                            roomCode = roomCode,
                            onCopyCode = onCopyCode,
                            modifier = Modifier.weight(1f)
                        )
                        QrBlock(qr = qr)
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CodeBlock(roomCode = roomCode, onCopyCode = onCopyCode)
                        Spacer(Modifier.height(20.dp))
                        QrBlock(qr = qr)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Ink.copy(alpha = 0.1f))
            )
            Spacer(Modifier.height(16.dp))

            if (address != null) {
                Column {
                    Text(
                        stringResource(R.string.room_address),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSoft
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${address.host}:${address.port}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Teal))
                Spacer(Modifier.width(7.dp))
                Text(
                    stringResource(R.string.same_wifi_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft
                )
            }
        }
    }
}

@Composable
private fun CodeBlock(
    roomCode: String,
    onCopyCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.room_code_label),
            style = MaterialTheme.typography.labelSmall,
            color = InkSoft
        )
        Spacer(Modifier.height(4.dp))
        Text(
            roomCode,
            fontSize = 46.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 7.sp,
            color = Ink,
            maxLines = 1
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = CoralDark,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onCopyCode)
        ) {
            Row(
                Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    BlotchIcons.Copy,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = Color.White
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.copy_code),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun QrBlock(qr: android.graphics.Bitmap?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            border = androidx.compose.foundation.BorderStroke(1.dp, Ink.copy(alpha = 0.08f)),
            shadowElevation = 2.dp
        ) {
            if (qr != null) {
                Image(
                    bitmap = qr.asImageBitmap(),
                    contentDescription = stringResource(R.string.scan_qr),
                    modifier = Modifier
                        .padding(10.dp)
                        .size(154.dp)
                )
            } else {
                Box(
                    Modifier
                        .padding(10.dp)
                        .size(154.dp)
                        .background(Paper, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("…", fontSize = 44.sp, color = Ink.copy(alpha = 0.25f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                BlotchIcons.Qr,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = InkSoft
            )
            Spacer(Modifier.width(5.dp))
            Text(
                stringResource(R.string.scan_qr),
                style = MaterialTheme.typography.labelMedium,
                color = InkSoft
            )
        }
    }
}

@Composable
private fun PlayerRow(
    player: PlayerDto,
    isMe: Boolean,
    canKick: Boolean,
    onKick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isMe) Yellow.copy(alpha = 0.28f) else Color.White,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Ink.copy(alpha = if (isMe) 0.18f else 0.08f)
        )
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlobAvatar(player.avatarIndex, 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        player.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (player.connected) Ink else InkSoft.copy(alpha = 0.6f)
                    )
                    if (player.isHost) {
                        Spacer(Modifier.width(6.dp))
                        TinyBadge(stringResource(R.string.host_badge), Coral)
                    }
                    if (isMe) {
                        Spacer(Modifier.width(6.dp))
                        TinyBadge(stringResource(R.string.you_badge), Teal)
                    }
                }
                if (!player.connected) {
                    Text(
                        stringResource(R.string.reconnecting),
                        fontSize = 11.sp,
                        color = CoralDark
                    )
                }
            }
            if (canKick) {
                TextButton(onClick = onKick) {
                    Icon(
                        BlotchIcons.PersonRemove,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = CoralDark
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.remove_player),
                        color = CoralDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TinyBadge(text: String, color: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Ink)
    }
}

@Composable
private fun SettingStepper(
    label: String,
    value: String,
    icon: ImageVector? = null,
    enabled: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = InkSoft
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = MaterialTheme.typography.bodyLarge, color = Ink)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton("−", enabled, onMinus)
            Text(
                value,
                modifier = Modifier.width(52.dp),
                textAlign = TextAlign.Center,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = Ink
            )
            StepperButton("+", enabled, onPlus)
        }
    }
}

@Composable
private fun StepperButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (enabled) Ink else Ink.copy(alpha = 0.12f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            color = if (enabled) Paper else Ink.copy(alpha = 0.4f),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ResultsContent(
    state: RoomUiState,
    room: RoomSnapshot,
    onPlayAgain: () -> Unit,
    onLeaveRequest: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 620.dp)) {
            RoomHeader(
                roomCode = room.roomCode,
                connection = state.connection,
                onLeaveRequest = onLeaveRequest
            )
            Spacer(Modifier.height(20.dp))
            InkCard(Modifier.fillMaxWidth(), color = Yellow.copy(alpha = 0.55f)) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val winnerAvatar = room.players.maxByOrNull { it.score }?.avatarIndex
                    BlotchLogo(
                        avatarIndex = winnerAvatar ?: state.avatarIndex,
                        size = 116.dp
                    )
                    Icon(
                        BlotchIcons.Trophy,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = CoralDark
                    )
                    Text(
                        stringResource(R.string.game_over),
                        style = MaterialTheme.typography.displayMedium,
                        color = Ink,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.winner),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSoft
                    )
                    Text(
                        room.winnerNames.joinToString(" · ").ifBlank { "—" },
                        style = MaterialTheme.typography.headlineLarge,
                        color = Ink,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    BlotchIcons.Leaderboard,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = CoralDark
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    stringResource(R.string.scoreboard),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Ink
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                room.players.sortedByDescending { it.score }.forEachIndexed { index, player ->
                    val isMe = player.id == state.playerId
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isMe) Yellow.copy(alpha = 0.24f) else Color.White,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Ink.copy(alpha = 0.08f))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val rankColor = when (index) {
                                0 -> Yellow
                                1 -> Mint
                                2 -> Peach
                                else -> Ink.copy(alpha = 0.06f)
                            }
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(rankColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${index + 1}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = Ink
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            BlobAvatar(player.avatarIndex, 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                player.name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "${player.score}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Ink
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(R.string.points),
                                fontSize = 11.sp,
                                color = InkSoft
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            if (state.isHost) {
                PrimaryButton(
                    text = stringResource(R.string.play_again),
                    modifier = Modifier.fillMaxWidth(),
                    icon = BlotchIcons.Refresh,
                    onClick = onPlayAgain
                )
            } else {
                InkCard(Modifier.fillMaxWidth(), color = Paper, padding = 16.dp) {
                    Text(
                        stringResource(R.string.play_again_waiting),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                text = stringResource(R.string.leave_room),
                modifier = Modifier.fillMaxWidth(),
                accent = InkSoft,
                icon = BlotchIcons.Logout,
                onClick = onLeaveRequest
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
