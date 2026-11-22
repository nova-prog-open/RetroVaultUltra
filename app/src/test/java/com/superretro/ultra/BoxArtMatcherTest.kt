package com.superretro.ultra

import com.superretro.ultra.data.artwork.BoxArtMatcher
import com.superretro.ultra.domain.model.ConsoleSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxArtMatcherTest {

    @Test
    fun `sanitizes special characters and generates valid direct boxart URLs`() {
        assertEquals("F-Zero GX", BoxArtMatcher.sanitizeLibretroName("F-Zero GX"))
        assertEquals("Mario _ Luigi_ Superstar Saga", BoxArtMatcher.sanitizeLibretroName("Mario & Luigi: Superstar Saga"))

        val urls = BoxArtMatcher.buildDirectCandidateUrls(
            ConsoleSystem.N64,
            listOf("Super Mario 64")
        )
        assertTrue(
            urls.contains(
                "https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_Nintendo_64/master/Named_Boxarts/Super%20Mario%2064%20(USA).png"
            )
        )
    }

    @Test
    fun `fuzzy matcher resolves truncated 8-dot-3 tablet ROM names to exact boxart files`() {
        val mdIndex = listOf(
            "Action Fighter (USA, Europe).png",
            "Aerobiz (USA).png",
            "Aerobiz Supersonic (USA).png",
            "Alien Soldier (Europe).png",
            "Alien Storm (World).png",
            "Animaniacs (USA).png",
            "Sonic The Hedgehog (USA, Europe).png"
        )

        assertEquals("Aerobiz (USA).png", BoxArtMatcher.findBestFuzzyMatch(listOf("AEROBIZ"), mdIndex))
        assertEquals("Alien Soldier (Europe).png", BoxArtMatcher.findBestFuzzyMatch(listOf("ALIENSOL"), mdIndex))
        assertEquals("Animaniacs (USA).png", BoxArtMatcher.findBestFuzzyMatch(listOf("ANIMAN"), mdIndex))
        assertEquals("Action Fighter (USA, Europe).png", BoxArtMatcher.findBestFuzzyMatch(listOf("ACTIONFT"), mdIndex))
        assertEquals("Alien Storm (World).png", BoxArtMatcher.findBestFuzzyMatch(listOf("ALINSTRM"), mdIndex))
    }

    @Test
    fun `fuzzy matcher prefers USA region and matches Spanish or dirty filenames`() {
        val ps1Index = listOf(
            "Crash Bandicoot 2 - Cortex Strikes Back (Japan).png",
            "Crash Bandicoot 2 - Cortex Strikes Back (Europe).png",
            "Crash Bandicoot 2 - Cortex Strikes Back (USA).png"
        )
        assertEquals(
            "Crash Bandicoot 2 - Cortex Strikes Back (USA).png",
            BoxArtMatcher.findBestFuzzyMatch(listOf("Crash Bandicoot 2 - Cortex Strikes Back"), ps1Index)
        )
    }

    @Test
    fun `fuzzy matcher treats accented titles as their ascii equivalents`() {
        val index = listOf("Pokemon - Edicion Roja (Spain).png", "Pokémon Pinball (USA).png")
        assertEquals(
            "Pokemon - Edicion Roja (Spain).png",
            BoxArtMatcher.findBestFuzzyMatch(listOf("Pokémon - Edición Roja"), index)
        )
    }
}
