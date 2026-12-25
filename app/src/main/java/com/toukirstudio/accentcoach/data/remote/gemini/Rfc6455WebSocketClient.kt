package com.toukirstudio.accentcoach.data.remote.gemini

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.concurrent.thread

/**
 * Minimal RFC 6455 WebSocket client over TLS [SSLSocket] with zero external dependencies.
 */
internal class Rfc6455WebSocketClient(
    private val onOpen: () -> Unit,
    private val onTextMessage: (String) -> Unit,
    private val onClosed: (Int, String) -> Unit,
    private val onFailure: (Throwable) -> Unit
) {
    private val writeLock = Any()
    private val random = SecureRandom()

    @Volatile
    private var socket: SSLSocket? = null

    @Volatile
    private var outputStream: OutputStream? = null

    @Volatile
    private var isClosed = false

    fun connect(wssUrl: String) {
        thread(name = "GeminiWsReader", isDaemon = true) {
            try {
                val uri = URI(wssUrl)
                val host = uri.host ?: throw IllegalArgumentException("Invalid WebSocket host")
                val port = if (uri.port > 0) uri.port else 443
                val pathAndQuery = buildString {
                    append(if (uri.rawPath.isNullOrEmpty()) "/" else uri.rawPath)
                    if (!uri.rawQuery.isNullOrEmpty()) append('?').append(uri.rawQuery)
                }
                val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val sslSocket = (factory.createSocket(host, port) as SSLSocket).apply {
                    soTimeout = 60_000
                    startHandshake()
                }
                socket = sslSocket
                val input = BufferedInputStream(sslSocket.inputStream)
                val output = sslSocket.outputStream
                outputStream = output

                WsFrameCodec.performHandshake(input, output, host, port, pathAndQuery, random, writeLock)
                onOpen()
                readLoop(input)
            } catch (t: Throwable) {
                if (!isClosed) onFailure(t)
            } finally {
                closeQuietly()
            }
        }
    }

    fun sendText(text: String) {
        val out = outputStream ?: return
        WsFrameCodec.writeFrame(out, 0x1, text.toByteArray(StandardCharsets.UTF_8), random, writeLock)
    }

    fun close(code: Int = 1000, reason: String = "Normal closure") {
        if (isClosed) return
        isClosed = true
        runCatching {
            val out = outputStream ?: return@runCatching
            val reasonBytes = reason.toByteArray(StandardCharsets.UTF_8)
            val payload = ByteArray(2 + reasonBytes.size)
            payload[0] = ((code ushr 8) and 0xFF).toByte()
            payload[1] = (code and 0xFF).toByte()
            System.arraycopy(reasonBytes, 0, payload, 2, reasonBytes.size)
            WsFrameCodec.writeFrame(out, 0x8, payload, random, writeLock)
        }
        closeQuietly()
    }

    private fun readLoop(input: BufferedInputStream) {
        val fragmentedBuffer = ByteArrayOutputStream()
        var fragmentedOpcode = -1

        while (!isClosed) {
            val b0 = input.read()
            if (b0 == -1) {
                if (!isClosed) onClosed(1006, "EOF")
                return
            }
            val b1 = WsFrameCodec.readByte(input)
            val fin = (b0 and 0x80) != 0
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var length = (b1 and 0x7F).toLong()
            if (length == 126L) {
                length = ((WsFrameCodec.readByte(input) shl 8) or WsFrameCodec.readByte(input)).toLong()
            } else if (length == 127L) {
                length = 0L
                repeat(8) { length = (length shl 8) or WsFrameCodec.readByte(input).toLong() }
            }
            val maskKey = if (masked) ByteArray(4) { WsFrameCodec.readByte(input).toByte() } else null
            val payload = WsFrameCodec.readExact(input, length.toInt())
            if (maskKey != null) {
                for (i in payload.indices) payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
            }
            if (!handleOpcode(opcode, fin, payload, fragmentedBuffer) { fragmentedOpcode = it }) return
            if (fin && opcode == 0x0 && (fragmentedOpcode == 0x1 || fragmentedOpcode == 0x2)) {
                onTextMessage(String(fragmentedBuffer.toByteArray(), StandardCharsets.UTF_8))
                fragmentedBuffer.reset()
                fragmentedOpcode = -1
            }
        }
    }

    private fun handleOpcode(
        opcode: Int,
        fin: Boolean,
        payload: ByteArray,
        fragmentedBuffer: ByteArrayOutputStream,
        setFragOpcode: (Int) -> Unit
    ): Boolean {
        when (opcode) {
            0x8 -> {
                val code = if (payload.size >= 2) {
                    ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
                } else 1000
                val reason = if (payload.size > 2) String(payload, 2, payload.size - 2, StandardCharsets.UTF_8) else ""
                isClosed = true
                onClosed(code, reason)
                return false
            }
            0x9 -> outputStream?.let { WsFrameCodec.writeFrame(it, 0xA, payload, random, writeLock) }
            0x0 -> fragmentedBuffer.write(payload)
            0x1, 0x2 -> {
                if (fin) {
                    onTextMessage(String(payload, StandardCharsets.UTF_8))
                } else {
                    setFragOpcode(opcode)
                    fragmentedBuffer.reset()
                    fragmentedBuffer.write(payload)
                }
            }
        }
        return true
    }

    private fun closeQuietly() {
        runCatching { socket?.close() }
        socket = null
        outputStream = null
    }
}
