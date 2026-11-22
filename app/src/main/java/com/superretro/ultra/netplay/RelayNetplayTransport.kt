package com.superretro.ultra.netplay

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Internet relay transport for rollback packets. The relay only pairs two
 * peers by a short private room code and forwards opaque binary frames. TLS is
 * mandatory outside debug builds through a wss:// endpoint.
 */
class RelayNetplayTransport(
    relayUrl: String,
    roomCode: String,
    role: String
) : NetplayTransport {
    private val incoming = LinkedBlockingQueue<ByteArray>(256)
    private val closed = AtomicBoolean(false)
    private val opened = AtomicBoolean(false)
    private val relayPeer = InetSocketAddress(InetAddress.getLoopbackAddress(), 1)
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()
    private val webSocket: WebSocket

    override val localPort: Int = 0

    init {
        val normalizedRoom = OnlineRoomCode.normalize(roomCode)
        require(OnlineRoomCode.isValid(normalizedRoom)) { "Código de sala inválido" }
        require(role == "host" || role == "client") { "Rol de relay inválido" }

        val uri = URI(relayUrl)
        require(uri.scheme.equals("wss", ignoreCase = true) || uri.scheme.equals("ws", ignoreCase = true)) {
            "El relay debe usar wss:// (ws:// solo para desarrollo local)"
        }
        val separator = if (relayUrl.contains('?')) '&' else '?'
        val socketUrl = buildString {
            append(relayUrl)
            append(separator)
            append("room=")
            append(URLEncoder.encode(normalizedRoom, Charsets.UTF_8.name()))
            append("&role=")
            append(role)
        }
        val request = Request.Builder().url(socketUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened.set(true)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (bytes.size in 1..MAX_PACKET_BYTES) {
                    incoming.offer(bytes.toByteArray())
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                closed.set(true)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                closed.set(true)
            }
        })
    }

    override fun send(packet: NetplayPacket, target: InetSocketAddress) {
        if (closed.get() || !opened.get()) return
        val encoded = NetplayProtocol.encode(packet)
        if (encoded.size <= MAX_PACKET_BYTES) {
            webSocket.send(encoded.toByteString())
        }
    }

    override fun receive(onPacket: (NetplayPacket, InetSocketAddress) -> Unit): Boolean {
        val bytes = incoming.poll(250, TimeUnit.MILLISECONDS)
        if (bytes != null) {
            NetplayProtocol.decode(bytes)?.let { onPacket(it, relayPeer) }
        }
        return !closed.get() || incoming.isNotEmpty()
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            webSocket.close(1000, "session closed")
        } else {
            webSocket.cancel()
        }
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    companion object {
        private const val MAX_PACKET_BYTES = 2048
    }
}

object OnlineRoomCode {
    private const val LENGTH = 6
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generate(): String = buildString(LENGTH) {
        repeat(LENGTH) {
            append(ALPHABET[random.nextInt(ALPHABET.length)])
        }
    }

    fun normalize(value: String): String = value
        .trim()
        .uppercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() }

    fun isValid(value: String): Boolean =
        value.length == LENGTH && value.all { it in ALPHABET }
}
