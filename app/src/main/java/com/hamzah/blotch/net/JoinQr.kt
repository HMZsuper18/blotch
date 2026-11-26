package com.hamzah.blotch.net

import android.graphics.Bitmap
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

object JoinQr {
    fun buildUri(address: RoomAddress): String =
        "blotch://join?ip=${Uri.encode(address.host)}&port=${address.port}&room=${address.roomCode}"

    fun parse(text: String): RoomAddress? {
        val uri = runCatching { Uri.parse(text) }.getOrNull() ?: return null
        if (uri.scheme != "blotch" || uri.host != "join") return null
        val host = uri.getQueryParameter("ip") ?: return null
        val port = uri.getQueryParameter("port")?.toIntOrNull() ?: return null
        if (host.isBlank() || port !in 1..65535) return null
        val room = uri.getQueryParameter("room")?.trim()?.uppercase() ?: return null
        if (room.length != ROOM_CODE_LENGTH) return null
        return RoomAddress(host = host, port = port, roomCode = room)
    }

    fun bitmap(text: String, sizePx: Int): Bitmap {
        val matrix = MultiFormatWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx
        )
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix[x, y]) 0xFF17151F.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    const val ROOM_CODE_LENGTH = 6
}
