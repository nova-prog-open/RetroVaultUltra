package com.superretro.ultra

import com.superretro.ultra.netplay.NetplayPacket
import com.superretro.ultra.netplay.NetplayProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetplayProtocolTest {

    @Test
    fun `roundtrips HELLO WELCOME INPUT_FRAME STATE_SYNC and PING packets`() {
        val hello = NetplayPacket.Hello("sala1", "Player1", "SR16DEMO", "sr16")
        assertEquals(hello, NetplayProtocol.decode(NetplayProtocol.encode(hello)))

        val welcome = NetplayPacket.Welcome(assignedPort = 1, initialFrame = 42, hostName = "HostP1")
        assertEquals(welcome, NetplayProtocol.decode(NetplayProtocol.encode(welcome)))

        val input = NetplayPacket.InputFrame(
            frameNumber = 1234,
            port = 1,
            buttons = 0x0155,
            lx = -12000,
            ly = 32767,
            rx = 0,
            ry = -400
        )
        assertEquals(input, NetplayProtocol.decode(NetplayProtocol.encode(input)))

        val payload = byteArrayOf(1, 2, 3, 4, 5, 99, -12)
        val sync = NetplayPacket.StateSync(frameNumber = 10, chunkIndex = 0, totalChunks = 2, payload = payload)
        val decodedSync = NetplayProtocol.decode(NetplayProtocol.encode(sync)) as NetplayPacket.StateSync
        assertEquals(10, decodedSync.frameNumber)
        assertArrayEquals(payload, decodedSync.payload)

        val ping = NetplayPacket.Ping(9876543210L)
        assertEquals(ping, NetplayProtocol.decode(NetplayProtocol.encode(ping)))
    }

    @Test
    fun `returns null for invalid magic or truncated packet`() {
        assertNull(NetplayProtocol.decode(byteArrayOf(0, 1, 2)))
        assertNull(NetplayProtocol.decode(byteArrayOf(0x11, 0x22, 0x33, 0x44, 1, 0, 1)))
    }
}
