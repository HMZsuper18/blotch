package com.hamzah.blotch

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hamzah.blotch.core.ChatKind
import com.hamzah.blotch.core.ClientMessage
import com.hamzah.blotch.core.DrawTool
import com.hamzah.blotch.core.GamePhase
import com.hamzah.blotch.core.GameSettings
import com.hamzah.blotch.core.PointDto
import com.hamzah.blotch.core.ServerMessage
import com.hamzah.blotch.core.StrokeDto
import com.hamzah.blotch.core.WordLanguage
import com.hamzah.blotch.core.WordOption
import com.hamzah.blotch.data.BlotchPreferences
import com.hamzah.blotch.data.Profile
import com.hamzah.blotch.net.ConnectionState
import com.hamzah.blotch.net.DiscoveredRoom
import com.hamzah.blotch.net.HostServer
import com.hamzah.blotch.net.JoinQr
import com.hamzah.blotch.net.LanAddress
import com.hamzah.blotch.net.MulticastLock
import com.hamzah.blotch.net.NsdBrowser
import com.hamzah.blotch.net.NsdRegistrar
import com.hamzah.blotch.net.RoomAddress
import com.hamzah.blotch.net.RoomClient
import com.hamzah.blotch.net.WifiBinding
import java.security.SecureRandom
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class AppScreen {
    HOME,
    JOIN,
    ROOM
}

data class RoomUiState(
    val screen: AppScreen = AppScreen.HOME,
    val profileName: String = "",
    val avatarIndex: Int = 0,
    val connection: ConnectionState = ConnectionState.DISCONNECTED,
    val room: com.hamzah.blotch.core.RoomSnapshot? = null,
    val playerId: String? = null,
    val isHost: Boolean = false,
    val roomAddress: RoomAddress? = null,
    val wordOptions: List<WordOption> = emptyList(),
    val wordChoiceDeadline: Long = 0L,
    val secretWord: String? = null,
    val secretCategory: String? = null,
    val strokes: List<StrokeDto> = emptyList(),
    val remainingMs: Long = 0L,
    val notice: String? = null,
    val error: String? = null,
    val busy: Boolean = false
) {
    val me get() = room?.players?.firstOrNull { it.id == playerId }
    val isDrawer get() = room?.currentDrawerId == playerId
    val canStart get() = isHost && (room?.players?.count { it.connected } ?: 0) >= 2
    val inRoom get() = screen == AppScreen.ROOM && room != null
}

class RoomViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val preferences = BlotchPreferences(application)
    private val _state = MutableStateFlow(RoomUiState())
    val state: StateFlow<RoomUiState> = _state.asStateFlow()

    private val multicast = MulticastLock(application)
    private var nsdRegistrar: NsdRegistrar? = null
    private var nsdBrowser: NsdBrowser? = null
    private var hostServer: HostServer? = null
    private var roomClient: RoomClient? = null
    private var hostIp: String? = null
    private var hostPort: Int = 0
    private var noticeJob: Job? = null
    private var joinedOnce = false
    private val localStrokeIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            preferences.profile.collect { profile ->
                if (!joinedOnce) {
                    _state.update {
                        it.copy(
                            profileName = if (it.profileName.isBlank()) profile.name else it.profileName,
                            avatarIndex = profile.avatarIndex
                        )
                    }
                }
            }
        }
    }

    fun setProfileName(name: String) {
        _state.update { it.copy(profileName = name.take(16)) }
    }

    fun setAvatar(index: Int) {
        _state.update { it.copy(avatarIndex = index.coerceIn(0, 7)) }
        viewModelScope.launch {
            val current = _state.value
            preferences.save(current.profileName, current.avatarIndex)
        }
    }

    fun openJoin() {
        if (_state.value.room == null) {
            _state.update { it.copy(screen = AppScreen.JOIN, error = null, notice = null) }
        }
    }

    fun backToHome() {
        if (_state.value.room == null) {
            _state.update {
                it.copy(screen = AppScreen.HOME, error = null, notice = null, busy = false)
            }
        }
    }

    fun hostRoom() {
        val current = _state.value
        if (current.busy || current.room != null) return
        if (!localNetworkAllowed()) {
            showError(app.getString(R.string.vm_permission_host))
            return
        }
        val name = current.profileName.trim().ifBlank { app.getString(R.string.default_player_name) }
        persistProfile(name)
        _state.update { it.copy(busy = true, error = null, notice = null) }
        viewModelScope.launch {
            joinedOnce = true
            val ip = LanAddress.wifiIpv4(app)
            if (ip == null) {
                _state.update {
                    it.copy(
                        busy = false,
                        error = app.getString(R.string.vm_wifi_host)
                    )
                }
                return@launch
            }
            WifiBinding.bindToWifi(app)
            hostIp = ip
            val code = generateRoomCode()
            var started: HostServer? = null
            var port = 0
            for (candidate in 8765..8774) {
                val server = HostServer(roomCode = code, bindHost = ip, port = candidate)
                val ok = withContext(Dispatchers.IO) {
                    runCatching { server.start() }.isSuccess
                }
                if (ok) {
                    started = server
                    port = candidate
                    break
                }
            }
            if (started == null) {
                stopSession()
                _state.update {
                    it.copy(
                        busy = false,
                        error = app.getString(R.string.vm_room_open_failed)
                    )
                }
                return@launch
            }
            hostServer = started
            hostPort = port
            _state.update {
                it.copy(
                    screen = AppScreen.ROOM,
                    roomAddress = RoomAddress(ip, port, code),
                    connection = ConnectionState.CONNECTING
                )
            }
            multicast.acquire()
            startClient(
                address = RoomAddress(ip, port, code),
                name = name
            )
        }
    }

    fun joinByCode(rawCode: String) {
        val code = rawCode.trim().uppercase()
        if (code.length != JoinQr.ROOM_CODE_LENGTH) {
            showError(app.getString(R.string.vm_code_length))
            return
        }
        if (_state.value.busy) return
        if (!localNetworkAllowed()) {
            showError(app.getString(R.string.vm_permission_join))
            return
        }
        val name = _state.value.profileName.trim().ifBlank { app.getString(R.string.default_player_name) }
        persistProfile(name)
        _state.update { it.copy(busy = true, error = null, notice = null) }
        viewModelScope.launch {
            joinedOnce = true
            WifiBinding.bindToWifi(app)
            multicast.acquire()
            val found = CompletableDeferred<DiscoveredRoom?>()
            val browser = NsdBrowser(
                context = app,
                onRoom = { room ->
                    if (room.roomCode == code && !found.isCompleted) found.complete(room)
                },
                onFailure = {
                    if (!found.isCompleted) found.complete(null)
                }
            )
            nsdBrowser = browser
            browser.start()
            val result = withTimeoutOrNull(9_000L) { found.await() }
            browser.stop()
            nsdBrowser = null
            if (result == null) {
                _state.update {
                    it.copy(
                        busy = false,
                        error = app.getString(R.string.error_room_not_found)
                    )
                }
                return@launch
            }
            connectAsGuest(
                address = RoomAddress(result.host, result.port, result.roomCode),
                name = name
            )
        }
    }

    fun joinByQr(contents: String) {
        val address = JoinQr.parse(contents)
        if (address == null) {
            showError(app.getString(R.string.vm_invalid_qr))
            return
        }
        joinAddress(address)
    }

    fun joinAddress(address: RoomAddress) {
        if (address.roomCode.length != JoinQr.ROOM_CODE_LENGTH ||
            address.host.isBlank() ||
            address.port !in 1..65535
        ) {
            showError(app.getString(R.string.vm_invalid_address))
            return
        }
        if (!localNetworkAllowed()) {
            showError(app.getString(R.string.vm_permission_join))
            return
        }
        if (_state.value.busy) return
        val name = _state.value.profileName.trim().ifBlank { app.getString(R.string.default_player_name) }
        persistProfile(name)
        _state.update { it.copy(busy = true, error = null, notice = null) }
        viewModelScope.launch {
            joinedOnce = true
            WifiBinding.bindToWifi(app)
            connectAsGuest(address, name)
        }
    }

    private suspend fun connectAsGuest(address: RoomAddress, name: String) {
        stopSession()
        WifiBinding.bindToWifi(app)
        multicast.acquire()
        _state.update {
            it.copy(
                screen = AppScreen.ROOM,
                roomAddress = address,
                connection = ConnectionState.CONNECTING,
                room = null
            )
        }
        startClient(address, name)
    }

    private fun startClient(address: RoomAddress, name: String) {
        stopClientOnly()
        val client = RoomClient(
            scope = viewModelScope,
            onMessage = { message ->
                viewModelScope.launch { handleServerMessage(message) }
            },
            onState = { connection ->
                viewModelScope.launch { handleConnection(connection) }
            }
        )
        roomClient = client
        client.connect(
            url = address.webSocketUrl(),
            join = ClientMessage.Join(
                roomCode = address.roomCode,
                name = name,
                avatarIndex = _state.value.avatarIndex
            )
        )
    }

    private suspend fun handleServerMessage(message: ServerMessage) {
        when (message) {
            is ServerMessage.Welcome -> {
                _state.update {
                    it.copy(
                        screen = AppScreen.ROOM,
                        playerId = message.playerId,
                        isHost = message.isHost,
                        room = message.snapshot,
                        roomAddress = it.roomAddress,
                        strokes = message.snapshot.strokes,
                        remainingMs = message.snapshot.remainingMs,
                        connection = ConnectionState.CONNECTED,
                        busy = false,
                        error = null
                    )
                }
                localStrokeIds.clear()
                if (message.isHost) {
                    registerHostDiscovery()
                }
            }

            is ServerMessage.RoomState -> {
                val snapshot = message.snapshot
                _state.update { current ->
                    val keepSecret = snapshot.phase == GamePhase.DRAWING
                    current.copy(
                        room = snapshot,
                        strokes = if (snapshot.includesStrokes) snapshot.strokes else current.strokes,
                        remainingMs = snapshot.remainingMs,
                        wordOptions = if (snapshot.phase == GamePhase.CHOOSING) {
                            current.wordOptions
                        } else {
                            emptyList()
                        },
                        secretWord = if (keepSecret) current.secretWord else null,
                        secretCategory = if (keepSecret) current.secretCategory else null,
                        busy = false
                    )
                }
                if (snapshot.includesStrokes) localStrokeIds.clear()
            }

            is ServerMessage.TimerTick -> {
                _state.update { it.copy(remainingMs = message.remainingMs) }
            }

            is ServerMessage.WordOptions -> {
                _state.update {
                    it.copy(
                        wordOptions = message.options,
                        wordChoiceDeadline = message.deadlineEpochMs,
                        secretWord = null,
                        secretCategory = null
                    )
                }
            }

            is ServerMessage.PrivateWord -> {
                _state.update {
                    it.copy(
                        secretWord = message.word,
                        secretCategory = message.category,
                        wordOptions = emptyList()
                    )
                }
            }

            is ServerMessage.StrokeStarted -> {
                if (localStrokeIds.contains(message.strokeId)) return
                _state.update {
                    it.copy(
                        strokes = it.strokes + StrokeDto(
                            id = message.strokeId,
                            tool = message.tool,
                            color = message.color,
                            width = message.width,
                            points = listOf(message.point),
                            complete = false
                        )
                    )
                }
            }

            is ServerMessage.StrokeAppended -> {
                if (localStrokeIds.contains(message.strokeId)) return
                _state.update { current ->
                    current.copy(
                        strokes = current.strokes.map { stroke ->
                            if (stroke.id == message.strokeId) {
                                stroke.copy(points = stroke.points + message.points)
                            } else {
                                stroke
                            }
                        }
                    )
                }
            }

            is ServerMessage.StrokeEnded -> {
                if (localStrokeIds.contains(message.strokeId)) return
                _state.update { current ->
                    current.copy(
                        strokes = current.strokes.map {
                            if (it.id == message.strokeId) it.copy(complete = true) else it
                        }
                    )
                }
            }

            ServerMessage.BoardUndo -> {
                _state.update {
                    it.copy(strokes = it.strokes.dropLast(1))
                }
            }

            ServerMessage.BoardClear -> {
                localStrokeIds.clear()
                _state.update { it.copy(strokes = emptyList()) }
            }

            is ServerMessage.GuessFeedback -> {
                when {
                    message.correct -> showNotice(app.getString(R.string.correct_points, message.points))
                    message.close -> showNotice(app.getString(R.string.very_close))
                    else -> Unit
                }
            }

            is ServerMessage.Kicked -> {
                showError(app.getString(R.string.vm_kicked))
                leaveRoom(sendLeave = false)
            }

            is ServerMessage.Error -> {
                _state.update { it.copy(error = localizeError(message.message), busy = false) }
            }

            is ServerMessage.Pong -> Unit
        }
    }

    private fun handleConnection(connection: ConnectionState) {
        _state.update { it.copy(connection = connection) }
        when (connection) {
            ConnectionState.FAILED -> {
                val message = _state.value.error ?: if (_state.value.room == null) {
                    app.getString(R.string.vm_connection_failed)
                } else {
                    app.getString(R.string.vm_connection_lost)
                }
                _state.update {
                    it.copy(
                        screen = if (it.isHost) AppScreen.HOME else AppScreen.JOIN,
                        room = null,
                        playerId = null,
                        isHost = false,
                        roomAddress = null,
                        strokes = emptyList(),
                        busy = false,
                        error = message
                    )
                }
                viewModelScope.launch { cleanupAfterFailure() }
            }

            ConnectionState.CONNECTED -> {
                _state.update { it.copy(busy = false) }
            }

            else -> Unit
        }
    }

    private suspend fun cleanupAfterFailure() {
        stopClientOnly()
        stopHostServer()
        nsdRegistrar?.unregister()
        nsdRegistrar = null
        multicast.release()
        WifiBinding.unbind(app)
        localStrokeIds.clear()
    }

    private fun registerHostDiscovery() {
        val ip = hostIp ?: return
        val port = hostPort
        if (port == 0) return
        val code = _state.value.room?.roomCode ?: return
        val registrar = nsdRegistrar ?: NsdRegistrar(app)
        nsdRegistrar = registrar
        registrar.register(code, port) {
            viewModelScope.launch { showNotice(app.getString(R.string.discovery_unavailable)) }
        }
        _state.update {
            it.copy(roomAddress = RoomAddress(ip, port, code))
        }
    }

    fun updateSettings(settings: GameSettings) {
        if (!_state.value.isHost) return
        roomClient?.send(ClientMessage.UpdateSettings(settings))
    }

    fun setWordLanguage(language: WordLanguage) {
        val settings = _state.value.room?.settings ?: return
        updateSettings(settings.copy(wordLanguage = language))
    }

    fun startGame() {
        roomClient?.send(ClientMessage.StartGame)
    }

    fun chooseWord(index: Int) {
        roomClient?.send(ClientMessage.ChooseWord(index))
    }

    fun guess(text: String) {
        if (text.isBlank()) return
        roomClient?.send(ClientMessage.Guess(text.trim()))
    }

    fun chat(text: String) {
        if (text.isBlank()) return
        roomClient?.send(ClientMessage.Chat(text.trim()))
    }

    fun kick(playerId: String) {
        roomClient?.send(ClientMessage.Kick(playerId))
    }

    fun playAgain() {
        roomClient?.send(ClientMessage.PlayAgain)
    }

    fun beginStroke(tool: DrawTool, color: Long, width: Float, point: PointDto): String {
        val id = UUID.randomUUID().toString()
        localStrokeIds += id
        roomClient?.send(ClientMessage.StrokeStart(id, tool, color, width, point))
        return id
    }

    fun appendStroke(strokeId: String, points: List<PointDto>) {
        if (points.isEmpty()) return
        roomClient?.send(ClientMessage.StrokeAppend(strokeId, points))
    }

    fun completeStroke(strokeId: String, stroke: StrokeDto) {
        roomClient?.send(ClientMessage.StrokeEnd(strokeId))
        _state.update { it.copy(strokes = it.strokes + stroke) }
    }

    fun undoStroke() {
        roomClient?.send(ClientMessage.Undo)
    }

    fun clearBoard() {
        roomClient?.send(ClientMessage.Clear)
    }

    fun leaveRoom(sendLeave: Boolean = true) {
        viewModelScope.launch {
            if (sendLeave) {
                roomClient?.send(ClientMessage.Leave)
                delay(120)
            }
            stopSession()
            joinedOnce = false
            _state.update {
                RoomUiState(
                    screen = AppScreen.HOME,
                    profileName = it.profileName,
                    avatarIndex = it.avatarIndex
                )
            }
        }
    }

    private suspend fun stopSession() {
        stopClientOnly()
        stopHostServer()
        nsdBrowser?.stop()
        nsdBrowser = null
        nsdRegistrar?.unregister()
        nsdRegistrar = null
        multicast.release()
        WifiBinding.unbind(app)
        hostIp = null
        hostPort = 0
        localStrokeIds.clear()
    }

    private fun stopClientOnly() {
        roomClient?.stop()
        roomClient = null
    }

    private suspend fun stopHostServer() {
        val server = hostServer
        hostServer = null
        if (server != null) {
            withContext(Dispatchers.IO) { server.stop() }
        }
    }

    private fun localNetworkAllowed(): Boolean {
        if (Build.VERSION.SDK_INT < 37) return true
        return ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.ACCESS_LOCAL_NETWORK
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun persistProfile(name: String) {
        viewModelScope.launch {
            preferences.save(name, _state.value.avatarIndex)
        }
    }

    private fun localizeError(message: String): String {
        val key = when (message) {
            "The game has already started." -> R.string.err_game_started
            "This room is full." -> R.string.err_room_full
            "Please enter a name." -> R.string.err_name_required
            "That name is already taken." -> R.string.err_name_taken
            "This session has expired." -> R.string.err_session_expired
            "You are not in this room." -> R.string.err_not_in_room
            "Only the host can start the game." -> R.string.err_host_start
            "The game is already running." -> R.string.err_game_running
            "You need at least two players." -> R.string.err_need_players
            "Only the host can change settings." -> R.string.err_host_settings
            "Settings are locked once the game starts." -> R.string.err_settings_locked
            "It is not time to choose a word." -> R.string.err_choose_time
            "Only the drawer can choose a word." -> R.string.err_choose_drawer
            "That word choice is not available." -> R.string.err_choice_unavailable
            "Guessing is closed right now." -> R.string.err_guessing_closed
            "The drawer cannot guess." -> R.string.err_drawer_guess
            "The drawer cannot chat while drawing." -> R.string.err_drawer_chat
            "You already guessed this word." -> R.string.err_already_guessed
            "There is no active word." -> R.string.err_no_word
            "You already guessed. Chat is locked until the reveal." -> R.string.err_chat_locked
            "Only the host can remove players." -> R.string.err_host_kick
            "The host cannot remove themselves." -> R.string.err_kick_self
            "That player is no longer here." -> R.string.err_player_gone
            "Only the host can restart the room." -> R.string.err_host_restart
            "The game is still running." -> R.string.err_still_running
            "This version of Blotch cannot join that room." -> R.string.err_version
            "That room code does not match." -> R.string.err_room_code
            else -> null
        }
        return if (key == null) message else app.getString(key)
    }

    private fun showNotice(message: String) {
        noticeJob?.cancel()
        _state.update { it.copy(notice = message) }
        noticeJob = viewModelScope.launch {
            delay(2_600L)
            _state.update { if (it.notice == message) it.copy(notice = null) else it }
        }
    }

    private fun showError(message: String) {
        _state.update { it.copy(error = message, busy = false) }
    }

    fun reportError(message: String) {
        showError(message)
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null) }
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return String(CharArray(JoinQr.ROOM_CODE_LENGTH) {
            alphabet[random.nextInt(alphabet.length)]
        })
    }

    override fun onCleared() {
        nsdRegistrar?.unregister()
        nsdBrowser?.stop()
        multicast.release()
        roomClient?.stop()
        hostServer?.let { server ->
            CoroutineScope(Dispatchers.IO).launch { server.stop() }
        }
        WifiBinding.unbind(app)
    }
}

private fun RoomAddress.webSocketUrl(): String {
    val formattedHost = if (host.contains(':')) "[$host]" else host
    return "ws://$formattedHost:$port/ws"
}
