package com.superretro.ultra.netplay

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress

interface NetplayTransport {
    val localPort: Int
    fun send(packet: NetplayPacket, target: InetSocketAddress)
    fun receive(onPacket: (NetplayPacket, InetSocketAddress) -> Unit): Boolean
    fun close()
}

class UdpNetplayTransport(bindPort: Int = 0) : NetplayTransport {
    private val socket = DatagramSocket(bindPort).apply {
        soTimeout = 250
        reuseAddress = true
    }

    override val localPort: Int
        get() = socket.localPort

    override fun send(packet: NetplayPacket, target: InetSocketAddress) {
        if (socket.isClosed) return
        val bytes = NetplayProtocol.encode(packet)
        val dp = DatagramPacket(bytes, bytes.size, target)
        socket.send(dp)
    }

    override fun receive(onPacket: (NetplayPacket, InetSocketAddress) -> Unit): Boolean {
        if (socket.isClosed) return false
        val buf = ByteArray(2048)
        val dp = DatagramPacket(buf, buf.size)
        return try {
            socket.receive(dp)
            val decoded = NetplayProtocol.decode(dp.data, dp.length)
            val sender = InetSocketAddress(dp.address, dp.port)
            if (decoded != null) {
                onPacket(decoded, sender)
            }
            true
        } catch (_: java.net.SocketTimeoutException) {
            true
        } catch (_: Exception) {
            !socket.isClosed
        }
    }

    override fun close() {
        try {
            socket.close()
        } catch (_: Exception) {
        }
    }

    companion object {
        fun parseAddress(host: String, port: Int): InetSocketAddress =
            InetSocketAddress(InetAddress.getByName(host), port)
    }
}
