package com.superretro.ultra

import com.superretro.ultra.data.cheats.CheatParser
import com.superretro.ultra.data.cheats.CheatFileMatcher
import com.superretro.ultra.domain.model.CheatFormat
import com.superretro.ultra.domain.model.CheatSource
import com.superretro.ultra.domain.model.ConsoleSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheatParserTest {

    @Test
    fun `fuzzy cheat matcher handles short and accented rom names`() {
        val files = listOf(
            "Alien Storm (USA, Europe).cht",
            "Pokemon - Edicion Roja (Spain).cht",
            "Sonic the Hedgehog (World).cht"
        )
        assertEquals(
            "Alien Storm (USA, Europe).cht",
            CheatFileMatcher.findBest(listOf("ALINSTRM"), files)
        )
        assertEquals(
            "Pokemon - Edicion Roja (Spain).cht",
            CheatFileMatcher.findBest(listOf("Pokémon Edición Roja"), files)
        )
    }

    @Test
    fun `parses Libretro cht format correctly`() {
        val sample = """
            cheats = 2
            cheat0_desc = "Infinite Lives"
            cheat0_code = "7E0DBE63"
            cheat0_enable = true
            cheat1_desc = "Moon Jump"
            cheat1_code = "7E009D01"
            cheat1_enable = false
        """.trimIndent()

        val parsed = CheatParser.parseLibretroCht(sample, "rom1", "ABCD1234", CheatSource.CLOUD_AUTO)
        assertEquals(2, parsed.size)
        assertEquals("Infinite Lives", parsed[0].description)
        assertEquals("7E0DBE63", parsed[0].code)
        assertTrue(parsed[0].enabled)
        assertFalse(parsed[1].enabled)
        assertEquals(CheatFormat.LIBRETRO_CHT, parsed[0].format)
    }

    @Test
    fun `parses PS2 pnach patches grouped by comment`() {
        val sample = """
            gametitle=Shadow of the Colossus
            comment=Widescreen 16:9
            patch=1,EE,002F1A40,word,3C013F40
            patch=1,EE,002F1A44,word,34210000

            comment=Infinite Stamina
            patch=1,EE,2045C110,word,447A0000
        """.trimIndent()

        val parsed = CheatParser.parsePs2Pnach(sample, "ps2_rom", "DEADBEEF", CheatSource.IMPORTED)
        assertEquals(2, parsed.size)
        assertEquals("Widescreen 16:9", parsed[0].description)
        assertTrue(parsed[0].code.contains("002F1A40"))
        assertTrue(parsed[0].code.contains("002F1A44"))
        assertEquals(CheatFormat.PS2_PNACH, parsed[1].format)
    }

    @Test
    fun `parses Wii U Cemu graphic pack rules`() {
        val sample = """
            [Definition]
            name = FPS++ 60fps Mod
            path = "The Legend of Zelda: Breath of the Wild/Mods/FPS++"

            [Preset]
            name = 60 FPS Locked
            ${'$'}fpsLimit = 60

            [Preset]
            name = 30 FPS Original
            ${'$'}fpsLimit = 30
        """.trimIndent()

        val parsed = CheatParser.parseWiiUGraphicPack(sample, "wiiu_rom", "CAFEBABE", CheatSource.CLOUD_AUTO)
        assertEquals(2, parsed.size)
        assertEquals("FPS++ 60fps Mod: 60 FPS Locked", parsed[0].description)
        assertEquals(CheatFormat.WIIU_GRAPHIC_PACK, parsed[0].format)
    }

    @Test
    fun `parses GeckoCodes txt format from codes rc24 xyz`() {
        val sample = """
            SMNE01
            New Super Mario Bros

            Hardcore Super Mario [Bully@Wiiplaza]
            04060668 38000000
            *Die once -> "Game Over"*

            Moon Jump [Author]
            283A1AC8 00000800
            04001234 3F800000
        """.trimIndent()

        val parsed = CheatParser.parseGeckoTxt(sample, "wii_rom", "12345678", CheatSource.CLOUD_AUTO)
        assertEquals(2, parsed.size)
        assertEquals("Hardcore Super Mario [Bully@Wiiplaza]", parsed[0].description)
        assertEquals("04060668 38000000", parsed[0].code)
        assertEquals("Moon Jump [Author]", parsed[1].description)
        assertEquals("283A1AC8 00000800+04001234 3F800000", parsed[1].code)
        assertEquals(CheatFormat.LIBRETRO_CHT, parsed[0].format)
    }

    @Test
    fun `parses CTRPF 3DS txt format and resolves Neo Geo cheat directory`() {
        val sample = """
            [90000 Coins Collected, Game v1.0]
            D3000000 14000000
            0013C784 00015F90

            [Mirror Mode, Game v1.0]
            2013C9B0 000000FF
        """.trimIndent()

        val parsed = CheatParser.parse3dsCtrpfTxt(sample, "3ds_rom", "CAFE0001", CheatSource.CLOUD_AUTO)
        assertEquals(2, parsed.size)
        assertEquals("90000 Coins Collected, Game v1.0", parsed[0].description)
        assertEquals("D3000000 14000000+0013C784 00015F90", parsed[0].code)
        assertEquals("2013C9B0 000000FF", parsed[1].code)
        assertEquals("FBNeo - Arcade Games", ConsoleSystem.NEO_GEO.cheatDbDirectory())
    }
}
