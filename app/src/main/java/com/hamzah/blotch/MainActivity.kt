package com.hamzah.blotch

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamzah.blotch.ui.BlotchIcons
import com.hamzah.blotch.ui.BackPill
import com.hamzah.blotch.ui.BlotBackground
import com.hamzah.blotch.ui.BlotchTheme
import com.hamzah.blotch.ui.BusyOverlay
import com.hamzah.blotch.ui.Ink
import com.hamzah.blotch.ui.InkSoft
import com.hamzah.blotch.ui.BlotchLogo
import com.hamzah.blotch.ui.MessageBanner
import com.hamzah.blotch.ui.Paper
import com.hamzah.blotch.ui.PrimaryButton
import com.hamzah.blotch.ui.screens.HomeScreen
import com.hamzah.blotch.ui.screens.JoinScreen
import com.hamzah.blotch.ui.screens.RoomScreen

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
        enableEdgeToEdge()
        setContent {
            BlotchTheme {
                BlotchRoot()
            }
        }
    }
}

@SuppressLint("InlinedApi")
@Composable
private fun BlotchRoot(viewModel: RoomViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val permissionError = stringResource(R.string.error_permission)
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPermissionInfo by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAction
        pendingAction = null
        if (granted) {
            action?.invoke()
        } else {
            viewModel.reportError(permissionError)
        }
    }

    fun ensureLocalNetwork(action: () -> Unit) {
        val needsPermission = Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_LOCAL_NETWORK
            ) != PackageManager.PERMISSION_GRANTED
        if (!needsPermission) {
            action()
        } else {
            pendingAction = action
            showPermissionInfo = true
        }
    }

    LaunchedEffect(state.inRoom) {
        view.keepScreenOn = state.inRoom
    }
    DisposableEffect(Unit) {
        onDispose { view.keepScreenOn = false }
    }

    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        when {
            state.screen == AppScreen.HOME -> HomeScreen(
                state = state,
                onNameChange = viewModel::setProfileName,
                onAvatar = viewModel::setAvatar,
                onCreate = { ensureLocalNetwork { viewModel.hostRoom() } },
                onJoin = viewModel::openJoin
            )

            state.screen == AppScreen.JOIN -> JoinScreen(
                state = state,
                onBack = viewModel::backToHome,
                onJoinCode = { code -> ensureLocalNetwork { viewModel.joinByCode(code) } },
                onJoinAddress = { address -> ensureLocalNetwork { viewModel.joinAddress(address) } },
                onQr = { contents -> ensureLocalNetwork { viewModel.joinByQr(contents) } }
            )

            state.room == null -> ConnectingScreen(
                state = state,
                onCancel = { viewModel.leaveRoom() }
            )

            else -> RoomScreen(
                state = state,
                onChooseWord = viewModel::chooseWord,
                onGuess = viewModel::guess,
                onChat = viewModel::chat,
                onUndo = viewModel::undoStroke,
                onClear = viewModel::clearBoard,
                onBeginStroke = viewModel::beginStroke,
                onAppendStroke = viewModel::appendStroke,
                onCompleteStroke = viewModel::completeStroke,
                onStart = viewModel::startGame,
                onPlayAgain = viewModel::playAgain,
                onSettings = viewModel::updateSettings,
                onKick = viewModel::kick,
                onLeave = { viewModel.leaveRoom() }
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val error = state.error
            val notice = state.notice
            when {
                error != null -> MessageBanner(
                    message = error,
                    isError = true,
                    onDismiss = viewModel::clearError,
                    modifier = Modifier.widthIn(max = 560.dp)
                )

                notice != null -> MessageBanner(
                    message = notice,
                    isError = false,
                    onDismiss = viewModel::clearNotice,
                    modifier = Modifier.widthIn(max = 560.dp)
                )
            }
        }

        if (state.busy) {
            BusyOverlay(
                text = if (state.screen == AppScreen.JOIN) {
                    stringResource(R.string.finding_room)
                } else {
                    stringResource(R.string.connecting_room)
                }
            )
        }
    }

    if (showPermissionInfo) {
        AlertDialog(
            onDismissRequest = {
                showPermissionInfo = false
                pendingAction = null
            },
            title = { Text(stringResource(R.string.permission_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.permission_rationale)) },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionInfo = false
                    permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                }) {
                    Text(stringResource(R.string.got_it), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPermissionInfo = false
                    pendingAction = null
                }) {
                    Text(stringResource(R.string.cancel))
                }
            },
            containerColor = Paper,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
        )
    }
}

@Composable
private fun ConnectingScreen(state: RoomUiState, onCancel: () -> Unit) {
    BackHandler { onCancel() }
    BlotBackground {
        Box(Modifier.fillMaxSize().padding(22.dp)) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 420.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
                color = Paper,
                border = androidx.compose.foundation.BorderStroke(2.dp, Ink.copy(alpha = 0.12f))
            ) {
                Column(
                    Modifier.padding(horizontal = 26.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BlotchLogo(avatarIndex = state.avatarIndex, size = 106.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.connecting_room),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Ink,
                        textAlign = TextAlign.Center
                    )
                    state.roomAddress?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${it.host}:${it.port}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSoft
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    CircularProgressIndicator(color = com.hamzah.blotch.ui.Teal)
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(
                        text = stringResource(R.string.cancel),
                        modifier = Modifier.fillMaxWidth(),
                        icon = BlotchIcons.Close,
                        onClick = onCancel
                    )
                }
            }
            BackPill(
                text = stringResource(R.string.back),
                onClick = onCancel,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }
    }
}
