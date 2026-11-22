package com.superretro.ultra

import com.superretro.ultra.data.scanner.RomHasher
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class RomHasherTest {

    @Test
    fun `strips 512-byte SMC header on SNES ROM and keeps CRC consistent`() {
        val body = ByteArray(1024) { (it % 251).toByte() }
        val header = ByteArray(512) { 0x00 }
        val withSmcHeader = header + body

        val rawHash = RomHasher.computeHashes(body, "sfc")
        val smcHash = RomHasher.computeHashes(withSmcHeader, "smc")

        assertEquals(0, rawHash.strippedHeaderBytes)
        assertEquals(512, smcHash.strippedHeaderBytes)
        assertEquals(rawHash.crc32, smcHash.crc32)
        assertEquals(rawHash.sha1, smcHash.sha1)
    }

    @Test
    fun `strips 16-byte iNES header on NES ROM`() {
        val prg = ByteArray(2048) { ((it * 7) and 0xFF).toByte() }
        val inesHeader = ByteArray(16).apply {
            this[0] = 'N'.code.toByte()
            this[1] = 'E'.code.toByte()
            this[2] = 'S'.code.toByte()
            this[3] = 0x1A.toByte()
        }
        val fullNes = inesHeader + prg

        val prgHash = RomHasher.computeHashes(prg, "bin")
        val nesHash = RomHasher.computeHashes(fullNes, "nes")
        val streamed = RomHasher.computeHashesStreaming(
            ByteArrayInputStream(fullNes),
            fullNes.size.toLong(),
            "nes"
        )

        assertEquals(16, nesHash.strippedHeaderBytes)
        assertEquals(prgHash.crc32, nesHash.crc32)
        assertEquals(nesHash.crc32, streamed.crc32)
        assertEquals(nesHash.sha1, streamed.sha1)
    }

    @Test
    fun `cleans No-Intro region and revision tags from filename`() {
        assertEquals(
            "Super Metroid",
            RomHasher.cleanNoIntroTitle("Super Metroid (Japan, USA) (En,Ja) [!].sfc")
        )
        assertEquals(
            "The Legend of Zelda - The Wind Waker HD",
            RomHasher.cleanNoIntroTitle("The Legend of Zelda - The Wind Waker HD (USA) (Rev 1).wua")
        )
    }
}
