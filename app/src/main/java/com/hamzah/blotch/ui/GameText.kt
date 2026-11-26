package com.hamzah.blotch.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hamzah.blotch.R
import com.hamzah.blotch.core.ChatEntry
import com.hamzah.blotch.core.ChatKind
import com.hamzah.blotch.core.WordLanguage
import com.hamzah.blotch.net.ConnectionState

@Composable
fun categoryLabel(key: String): String = when (key) {
    "animals" -> stringResource(R.string.category_animals)
    "food" -> stringResource(R.string.category_food)
    "nature" -> stringResource(R.string.category_nature)
    "objects" -> stringResource(R.string.category_objects)
    "places" -> stringResource(R.string.category_places)
    "actions" -> stringResource(R.string.category_actions)
    "clothing" -> stringResource(R.string.category_clothing)
    "transport" -> stringResource(R.string.category_transport)
    "fantasy" -> stringResource(R.string.category_fantasy)
    else -> key
}

@Composable
fun chatEntryText(entry: ChatEntry): String {
    val name = entry.authorName.orEmpty()
    return when (entry.kind) {
        ChatKind.CHAT -> "$name: ${entry.text}"
        ChatKind.JOIN -> stringResource(R.string.system_join, name)
        ChatKind.LEAVE -> stringResource(R.string.system_leave, name)
        ChatKind.TURN_START -> stringResource(R.string.system_turn, name)
        ChatKind.CORRECT -> stringResource(R.string.system_correct, name)
        ChatKind.REVEAL -> stringResource(R.string.system_reveal, entry.text)
        ChatKind.GAME_OVER -> stringResource(R.string.system_game_over, entry.text)
        ChatKind.CLOSE -> entry.text
    }
}

@Composable
fun languageLabel(language: WordLanguage): String = when (language) {
    WordLanguage.ENGLISH -> stringResource(R.string.word_language_english_short)
    WordLanguage.ARABIC -> stringResource(R.string.word_language_arabic_short)
}

@Composable
fun connectionLabel(connection: ConnectionState): String = when (connection) {
    ConnectionState.CONNECTED -> stringResource(R.string.connected)
    ConnectionState.CONNECTING -> stringResource(R.string.connecting)
    ConnectionState.RECONNECTING -> stringResource(R.string.reconnecting)
    ConnectionState.DISCONNECTED -> stringResource(R.string.connection_lost)
    ConnectionState.FAILED -> stringResource(R.string.connection_lost)
}
