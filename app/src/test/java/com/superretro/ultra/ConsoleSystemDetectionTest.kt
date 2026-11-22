package com.superretro.ultra

import com.superretro.ultra.domain.model.ConsoleSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsoleSystemDetectionTest {

    @Test
    fun `detects real tablet folder structures accurately`() {
        assertEquals(
            ConsoleSystem.GAMECUBE,
            ConsoleSystem.detectByExtension("iso", "F-Zero GX (USA).iso", "ROMs/gamecube")
        )
        assertEquals(
            ConsoleSystem.WII,
            ConsoleSystem.detectByExtension("wbfs", "RSBE01.wbfs", "ROMs/wii")
        )
        assertEquals(
            ConsoleSystem.WII,
            ConsoleSystem.detectByExtension("rvz", "Star Wars.rvz", "ROMs/wii")
        )
        assertEquals(
            ConsoleSystem.MEGA_DRIVE,
            ConsoleSystem.detectByExtension("SMD", "ALIENSOL.SMD", "ROMs/genesis/Roms")
        )
        assertEquals(
            ConsoleSystem.MASTER_SYSTEM,
            ConsoleSystem.detectByExtension("SMS", "ACTIONFT.SMS", "ROMs/genesis/Roms")
        )
        assertEquals(
            ConsoleSystem.SNES,
            ConsoleSystem.detectByExtension("smc", "Allstars.smc", "ROMs/snes")
        )
        assertEquals(
            ConsoleSystem.PS1,
            ConsoleSystem.detectByExtension("cue", "Crash Bandicoot.cue", "ROMs/ps1")
        )
        assertEquals(
            ConsoleSystem.N64,
            ConsoleSystem.detectByExtension("zip", "Super Smash Bros. (U) [!].zip", "ROMs/n64")
        )
        assertEquals(
            ConsoleSystem.NDS,
            ConsoleSystem.detectByExtension("zip", "Mario Kart DS.zip", "Ds")
        )
        assertEquals(
            ConsoleSystem.N3DS,
            ConsoleSystem.detectByExtension("3ds", "Mario Kart 7.3ds", "Roms 3ds")
        )
        assertEquals(
            ConsoleSystem.WII,
            ConsoleSystem.detectByExtension("iso", "Naruto.iso", "wbfs")
        )
        assertEquals(
            ConsoleSystem.N64,
            ConsoleSystem.detectByExtension("zip", "game.zip", "Nentendo NI64 PACKK")
        )
        assertEquals(
            ConsoleSystem.SNES,
            ConsoleSystem.detectByExtension("zip", "game.zip", "super nintendo")
        )
    }

    @Test
    fun `ignores save files and split wii parts while detecting neogeo zips`() {
        assertNull(ConsoleSystem.detectByExtension("srm", "Allstars.srm", "ROMs/snes"))
        assertNull(ConsoleSystem.detectByExtension("gsv", "AEROBIZ.gsv", "ROMs/genesis/Roms"))
        assertNull(ConsoleSystem.detectByExtension("wbf1", "RSBE01.wbf1", "ROMs/wii"))
        assertNull(ConsoleSystem.detectByExtension("ml0", "Mario Party DS (USA).ml0", "Ds"))
        assertNull(ConsoleSystem.detectByExtension("info", "disc.info", "wbfs"))
        assertNull(ConsoleSystem.detectByExtension("zip", "DS firmware + DSi NAND and firmware.zip", "Ds"))
        assertEquals(
            ConsoleSystem.NEO_GEO,
            ConsoleSystem.detectByExtension("zip", "artoffighting1.zip", "ROMs/neogeo")
        )
    }
}
