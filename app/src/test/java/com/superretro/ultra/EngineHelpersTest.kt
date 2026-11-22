package com.superretro.ultra

import com.superretro.ultra.data.scanner.RomHeaderReader
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.engine.CoreManager
import com.superretro.ultra.engine.EmulationRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class EngineHelpersTest {

    @Test
    fun `ps1 prioritizes pcsx_rearmed before mednafen_psx_hw`() {
        val libs = ConsoleSystem.PS1.acceptedCoreLibs
        val pcsxIdx = libs.indexOf("libpcsx_rearmed_libretro_android.so")
        val mednafenIdx = libs.indexOf("libmednafen_psx_hw_libretro_android.so")
        assertTrue(pcsxIdx >= 0)
        assertTrue(mednafenIdx > pcsxIdx)
    }

    @Test
    fun `normalizes safe dolphin sys zip paths and blocks traversal or executables`() {
        assertEquals(
            "GC/dsp_coef.bin",
            CoreManager.normalizeDolphinSysEntryPath("dolphin-emu/Sys/GC/dsp_coef.bin")
        )
        assertEquals(
            "GameSettings/D43E01.ini",
            CoreManager.normalizeDolphinSysEntryPath("Sys\\GameSettings\\D43E01.ini")
        )
        assertNull(CoreManager.normalizeDolphinSysEntryPath("dolphin-emu/Sys/GC/"))
        assertNull(CoreManager.normalizeDolphinSysEntryPath("dolphin-emu/license.txt"))
        assertNull(CoreManager.normalizeDolphinSysEntryPath("dolphin-emu/Sys/../../evil.bin"))
        assertNull(CoreManager.normalizeDolphinSysEntryPath("dolphin-emu/Sys/libhack.so"))
        assertNull(CoreManager.normalizeDolphinSysEntryPath("dolphin-emu/Sys/libhack.so.1"))
    }

    @Test
    fun `extracts direct primary storage candidate path from saf document uris safely`() {
        val uri = "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/" +
            "primary%3AROMs%2Fgamecube%2FF-Zero%20GX%20(USA).iso"
        assertEquals(
            "/storage/emulated/0/ROMs/gamecube/F-Zero GX (USA).iso",
            EmulationRunner.extractCandidatePrimaryStoragePath(uri)
        )

        val plusUri = "content://com.android.externalstorage.documents/document/primary%3AROMs%2FGame%2B1.iso"
        assertEquals(
            "/storage/emulated/0/ROMs/Game+1.iso",
            EmulationRunner.extractCandidatePrimaryStoragePath(plusUri)
        )

        val traversalUri = "content://com.android.externalstorage.documents/document/primary%3AROMs%2F..%2Fsecret.iso"
        assertNull(EmulationRunner.extractCandidatePrimaryStoragePath(traversalUri))

        val downloadUri = "content://com.android.providers.downloads.documents/document/123"
        assertNull(EmulationRunner.extractCandidatePrimaryStoragePath(downloadUri))
    }

    @Test
    fun `extracts gamecube and wii game ids from iso wbfs rvz headers and fallback filename`() {
        val gcIso = "GFZE01F-Zero GX".toByteArray(Charsets.US_ASCII)
        assertEquals(
            "GFZE01",
            RomHeaderReader.extractDiscGameId(ByteArrayInputStream(gcIso), "F-Zero GX.iso", ConsoleSystem.GAMECUBE)
        )

        val wbfs = ByteArray(0x210)
        "WBFS".toByteArray(Charsets.US_ASCII).copyInto(wbfs, 0)
        "SMNE01".toByteArray(Charsets.US_ASCII).copyInto(wbfs, 0x200)
        assertEquals(
            "SMNE01",
            RomHeaderReader.extractDiscGameId(ByteArrayInputStream(wbfs), "New Super Mario Bros. Wii.wbfs", ConsoleSystem.WII)
        )

        val rvz = ByteArray(0x64)
        byteArrayOf('R'.code.toByte(), 'V'.code.toByte(), 'Z'.code.toByte(), 1).copyInto(rvz, 0)
        "RSBE01".toByteArray(Charsets.US_ASCII).copyInto(rvz, 0x58)
        assertEquals(
            "RSBE01",
            RomHeaderReader.extractDiscGameId(ByteArrayInputStream(rvz), "Smash.rvz", ConsoleSystem.WII)
        )

        assertEquals(
            "SVME01",
            RomHeaderReader.extractDiscGameId(ByteArrayInputStream(ByteArray(16)), "SVME01.wbfs", ConsoleSystem.WII)
        )
        assertNull(
            RomHeaderReader.extractDiscGameId(ByteArrayInputStream(ByteArray(16)), "Mario6.iso", ConsoleSystem.GAMECUBE)
        )
    }
}
