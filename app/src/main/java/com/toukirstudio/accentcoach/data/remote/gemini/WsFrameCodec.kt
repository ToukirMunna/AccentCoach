package com.toukirstudio.accentcoach.data.remote.gemini

import android.util.Base64
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

/**
 * RFC 6455 HTTP upgrade handshake and WebSocket frame encoding/decoding helpers.
 */
internal object WsFrameCodec {

    fun performHandshake(
        input: BufferedInputStream,
        output: OutputStream,
        host: String,
        port: Int,
        pathAndQuery: String,
        random: SecureRandom,
        writeLock: Any
    ) {
        val keyBytes = ByteArray(16).also { random.nextBytes(it) }
        val wsKey = Base64.encodeToString(keyBytes, Base64.NO_WRAP)
        val hostHeader = if (port == 443) host else "$host:$port"
        val request = buildString {
            append("GET $pathAndQuery HTTP/1.1\r\n")
            append("Host: $hostHeader\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Key: $wsKey\r\n")
            append("Sec-WebSocket-Version: 13\r\n")
            append("\r\n")
        }
        synchronized(writeLock) {
            output.write(request.toByteArray(StandardCharsets.US_ASCII))
            output.flush()
        }

        val statusLine = readHttpLine(input)
        if (!statusLine.contains("101")) {
            throw IOException("WebSocket handshake failed: $statusLine")
        }
        while (readHttpLine(input).isNotEmpty()) {
            // Drain response headers
        }
    }

    fun writeFrame(
        out: OutputStream,
        opcode: Int,
        payload: ByteArray,
        random: SecureRandom,
        writeLock: Any
    ) {
        val maskKey = ByteArray(4).also { random.nextBytes(it) }
        val header = ByteArrayOutputStream()
        header.write(0x80 or (opcode and 0x0F))
        when {
            payload.size <= 125 -> header.write(0x80 or payload.size)
            payload.size <= 65535 -> {
                header.write(0x80 or 126)
                header.write((payload.size ushr 8) and 0xFF)
                header.write(payload.size and 0xFF)
            }
            else -> {
                header.write(0x80 or 127)
                val len = payload.size.toLong()
                for (shift in 56 downTo 0 step 8) {
                    header.write(((len ushr shift) and 0xFFL).toInt())
                }
            }
        }
        header.write(maskKey)
        val masked = ByteArray(payload.size) { i ->
            (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
        }
        synchronized(writeLock) {
            out.write(header.toByteArray())
            out.write(masked)
            out.flush()
        }
    }

    fun readByte(input: BufferedInputStream): Int {
        val b = input.read()
        if (b == -1) throw EOFException("Unexpected EOF in WebSocket frame")
        return b
    }

    fun readExact(input: BufferedInputStream, length: Int): ByteArray {
        val buf = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(buf, offset, length - offset)
            if (read == -1) throw EOFException("Unexpected EOF reading payload")
            offset += read
        }
        return buf
    }

    private fun readHttpLine(input: BufferedInputStream): String {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) throw EOFException("Unexpected EOF during handshake")
            if (b == '\n'.code) {
                if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') sb.setLength(sb.length - 1)
                return sb.toString()
            }
            sb.append(b.toChar())
        }
    }
}
