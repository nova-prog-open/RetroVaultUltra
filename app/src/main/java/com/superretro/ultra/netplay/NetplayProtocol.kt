package com.superretro.ultra.netplay

import java.nio.ByteBuffer
import java.nio.ByteOrder

sealed class NetplayPacket {
    data class Hello(
        val roomId: String,
        val playerName: String,
        val romHash: String,
        val consoleId: String
    ) : NetplayPacket()

    data class Welcome(
        val assignedPort: Int,
        val initialFrame: Int,
        val hostName: String
    ) : NetplayPacket()

    data class StateSync(
        val frameNumber: Int,
        val chunkIndex: Int,
        val totalChunks: Int,
        val payload: ByteArray
    ) : NetplayPacket() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is StateSync) return false
            return frameNumber == other.frameNumber &&
                chunkIndex == other.chunkIndex &&
                totalChunks == other.totalChunks &&
                payload.contentEquals(other.payload)
        }

        override fun hashCode(): Int {
            var res = frameNumber
            res = 31 * res + chunkIndex
            res = 31 * res + totalChunks
            res = 31 * res + payload.contentHashCode()
            return res
        }
    }

    data class InputFrame(
        val frameNumber: Int,
        val port: Int,
        val buttons: Int,
        val lx: Short = 0,
        val ly: Short = 0,
        val rx: Short = 0,
        val ry: Short = 0
    ) : NetplayPacket()

    data class Ping(val timestampNanos: Long) : NetplayPacket()
    data class Pong(val timestampNanos: Long) : NetplayPacket()
}

object NetplayProtocol {
    private const val MAGIC: Int = 0x53523136 // "SR16"
    private const val OP_HELLO: Byte = 1
    private const val OP_WELCOME: Byte = 2
    private const val OP_STATE_SYNC: Byte = 3
    private const val OP_INPUT_FRAME: Byte = 4
    private const val OP_PING: Byte = 5
    private const val OP_PONG: Byte = 6

    private fun writeStr(buf: ByteBuffer, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val len = bytes.size.coerceAtMost(255)
        buf.putShort(len.toShort())
        buf.put(bytes, 0, len)
    }

    private fun readStr(buf: ByteBuffer): String? {
        if (buf.remaining() < 2) return null
        val len = buf.short.toInt() and 0xFFFF
        if (len > buf.remaining()) return null
        val bytes = ByteArray(len)
        buf.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    fun encode(packet: NetplayPacket): ByteArray {
        val buf = ByteBuffer.allocate(2048).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(MAGIC)
        when (packet) {
            is NetplayPacket.Hello -> {
                buf.put(OP_HELLO)
                writeStr(buf, packet.roomId)
                writeStr(buf, packet.playerName)
                writeStr(buf, packet.romHash)
                writeStr(buf, packet.consoleId)
            }
            is NetplayPacket.Welcome -> {
                buf.put(OP_WELCOME)
                buf.putInt(packet.assignedPort)
                buf.putInt(packet.initialFrame)
                writeStr(buf, packet.hostName)
            }
            is NetplayPacket.StateSync -> {
                buf.put(OP_STATE_SYNC)
                buf.putInt(packet.frameNumber)
                buf.putInt(packet.chunkIndex)
                buf.putInt(packet.totalChunks)
                buf.putInt(packet.payload.size)
                buf.put(packet.payload)
            }
            is NetplayPacket.InputFrame -> {
                buf.put(OP_INPUT_FRAME)
                buf.putInt(packet.frameNumber)
                buf.putInt(packet.port)
                buf.putInt(packet.buttons)
                buf.putShort(packet.lx)
                buf.putShort(packet.ly)
                buf.putShort(packet.rx)
                buf.putShort(packet.ry)
            }
            is NetplayPacket.Ping -> {
                buf.put(OP_PING)
                buf.putLong(packet.timestampNanos)
            }
            is NetplayPacket.Pong -> {
                buf.put(OP_PONG)
                buf.putLong(packet.timestampNanos)
            }
        }
        val size = buf.position()
        val out = ByteArray(size)
        buf.flip()
        buf.get(out)
        return out
    }

    fun decode(bytes: ByteArray, length: Int = bytes.size): NetplayPacket? {
        if (length < 5 || length > bytes.size) return null
        val buf = ByteBuffer.wrap(bytes, 0, length).order(ByteOrder.BIG_ENDIAN)
        if (buf.int != MAGIC) return null
        val op = buf.get()
        return when (op) {
            OP_HELLO -> {
                val room = readStr(buf) ?: return null
                val player = readStr(buf) ?: return null
                val hash = readStr(buf) ?: return null
                val console = readStr(buf) ?: return null
                NetplayPacket.Hello(room, player, hash, console)
            }
            OP_WELCOME -> {
                if (buf.remaining() < 8) return null
                val port = buf.int
                val frame = buf.int
                val host = readStr(buf) ?: return null
                NetplayPacket.Welcome(port, frame, host)
            }
            OP_STATE_SYNC -> {
                if (buf.remaining() < 16) return null
                val frame = buf.int
                val idx = buf.int
                val total = buf.int
                val len = buf.int
                if (len < 0 || len > buf.remaining()) return null
                val payload = ByteArray(len)
                buf.get(payload)
                NetplayPacket.StateSync(frame, idx, total, payload)
            }
            OP_INPUT_FRAME -> {
                if (buf.remaining() < 20) return null
                NetplayPacket.InputFrame(
                    frameNumber = buf.int,
                    port = buf.int,
                    buttons = buf.int,
                    lx = buf.short,
                    ly = buf.short,
                    rx = buf.short,
                    ry = buf.short
                )
            }
            OP_PING -> {
                if (buf.remaining() < 8) return null
                NetplayPacket.Ping(buf.long)
            }
            OP_PONG -> {
                if (buf.remaining() < 8) return null
                NetplayPacket.Pong(buf.long)
            }
            else -> null
        }
    }
}
