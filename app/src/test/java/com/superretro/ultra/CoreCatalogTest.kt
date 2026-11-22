package com.superretro.ultra

import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.engine.DownloadableCoreCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreCatalogTest {

    @Test
    fun `catalog includes recommended downloadable cores across Nintendo Sega and Sony`() {
        val expectedConsoles = listOf(
            ConsoleSystem.NES,
            ConsoleSystem.SNES,
            ConsoleSystem.GB,
            ConsoleSystem.GBC,
            ConsoleSystem.GBA,
            ConsoleSystem.N64,
            ConsoleSystem.NDS,
            ConsoleSystem.GAMECUBE,
            ConsoleSystem.WII,
            ConsoleSystem.N3DS,
            ConsoleSystem.WII_U,
            ConsoleSystem.MASTER_SYSTEM,
            ConsoleSystem.GAME_GEAR,
            ConsoleSystem.MEGA_DRIVE,
            ConsoleSystem.SEGA_CD,
            ConsoleSystem.SEGA_32X,
            ConsoleSystem.SATURN,
            ConsoleSystem.DREAMCAST,
            ConsoleSystem.PS1,
            ConsoleSystem.PS2
        )

        for (console in expectedConsoles) {
            val spec = DownloadableCoreCatalog.recommendedSpecFor(console)
            assertNotNull("Missing core for ${console.id}", spec)
            assertTrue(spec!!.buildDownloadUrl("arm64-v8a").startsWith("https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/"))
            assertTrue(spec.buildDownloadUrl("arm64-v8a").endsWith(".so.zip"))
        }
    }

    @Test
    fun `verifies key core ids and commercial license flags`() {
        assertEquals("pcsx_rearmed", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.PS1)?.id)
        assertEquals("mupen64plus_next_gles3", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.N64)?.id)
        assertEquals("azahar", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.N3DS)?.id)
        assertEquals("cemu", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.WII_U)?.id)
        assertEquals("mednafen_supafaust", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.SNES)?.id)
        assertEquals("gearsystem", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.MASTER_SYSTEM)?.id)
        assertEquals("blastem", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.MEGA_DRIVE)?.id)
        assertEquals("geolith", DownloadableCoreCatalog.recommendedSpecFor(ConsoleSystem.NEO_GEO)?.id)
        assertTrue(
            "libmednafen_supafaust_libretro_android.so" in ConsoleSystem.SNES.acceptedCoreLibs
        )
        assertTrue(
            "libgearsystem_libretro_android.so" in ConsoleSystem.MASTER_SYSTEM.acceptedCoreLibs
        )
        assertTrue(
            "libblastem_libretro_android.so" in ConsoleSystem.MEGA_DRIVE.acceptedCoreLibs
        )
        assertTrue(
            "libgeolith_libretro_android.so" in ConsoleSystem.NEO_GEO.acceptedCoreLibs
        )
        assertTrue(DownloadableCoreCatalog.findById("sameboy")?.isCommercialPermissive == true)
        assertTrue(DownloadableCoreCatalog.findById("mgba")?.isCommercialPermissive == true)
        assertTrue(DownloadableCoreCatalog.findById("play")?.isCommercialPermissive == true)
        assertTrue(DownloadableCoreCatalog.findById("geolith")?.isCommercialPermissive == true)
    }
}
