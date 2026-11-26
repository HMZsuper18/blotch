package com.hamzah.blotch.net

import com.hamzah.blotch.core.ClientMessage
import com.hamzah.blotch.core.ServerMessage
import kotlinx.serialization.json.Json

val BlotchJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
    explicitNulls = false
}

fun encodeClient(message: ClientMessage): String =
    BlotchJson.encodeToString(ClientMessage.serializer(), message)

fun decodeClient(text: String): ClientMessage =
    BlotchJson.decodeFromString(ClientMessage.serializer(), text)

fun encodeServer(message: ServerMessage): String =
    BlotchJson.encodeToString(ServerMessage.serializer(), message)

fun decodeServer(text: String): ServerMessage =
    BlotchJson.decodeFromString(ServerMessage.serializer(), text)
