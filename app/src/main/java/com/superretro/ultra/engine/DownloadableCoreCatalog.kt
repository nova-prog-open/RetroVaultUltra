package com.superretro.ultra.engine

import android.os.Build
import com.superretro.ultra.domain.model.ConsoleSystem

data class DownloadableCoreSpec(
    val id: String,
    val displayName: String,
    val libFileName: String,
    val buildbotStem: String,
    val consoles: Set<ConsoleSystem>,
    val licenseLabel: String,
    val isCommercialPermissive: Boolean,
    val isRecommendedFor: Set<ConsoleSystem> = emptySet(),
    val notes: String,
    val archiveFileName: String = "${buildbotStem}_libretro_android.so.zip"
) {
    fun buildDownloadUrl(abi: String = "arm64-v8a"): String =
        "https://buildbot.libretro.com/nightly/android/latest/$abi/$archiveFileName"
}

object DownloadableCoreCatalog {

    val allSpecs: List<DownloadableCoreSpec> = listOf(
        // --- NINTENDO ---
        DownloadableCoreSpec(
            id = "fceumm",
            displayName = "FCEUmm (NES)",
            libFileName = "libfceumm_libretro_android.so",
            buildbotStem = "fceumm",
            consoles = setOf(ConsoleSystem.NES),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.NES),
            notes = "Rápido, soporte FDS, cheats y Netplay Rollback."
        ),
        DownloadableCoreSpec(
            id = "nestopia",
            displayName = "Nestopia UE (NES)",
            libFileName = "libnestopia_libretro_android.so",
            buildbotStem = "nestopia",
            consoles = setOf(ConsoleSystem.NES),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            notes = "Alta precisión de hardware NES / Famicom."
        ),
        DownloadableCoreSpec(
            id = "mesen",
            displayName = "Mesen (NES)",
            libFileName = "libmesen_libretro_android.so",
            buildbotStem = "mesen",
            consoles = setOf(ConsoleSystem.NES),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            notes = "Precisión ciclo a ciclo con soporte HD Packs."
        ),
        DownloadableCoreSpec(
            id = "mednafen_supafaust",
            displayName = "Beetle Supafaust (SNES)",
            libFileName = "libmednafen_supafaust_libretro_android.so",
            buildbotStem = "mednafen_supafaust",
            consoles = setOf(ConsoleSystem.SNES),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.SNES),
            notes = "Emulador SNES rápido, multihilo y 100% GPLv2 sin restricciones comerciales."
        ),
        DownloadableCoreSpec(
            id = "snes9x",
            displayName = "Snes9x (SNES)",
            libFileName = "libsnes9x_libretro_android.so",
            buildbotStem = "snes9x",
            consoles = setOf(ConsoleSystem.SNES),
            licenseLabel = "Non-Commercial",
            isCommercialPermissive = false,
            notes = "Excelente velocidad, chips especiales (FX/SA-1) y Rollback (solo uso no comercial)."
        ),
        DownloadableCoreSpec(
            id = "bsnes",
            displayName = "bsnes (SNES)",
            libFileName = "libbsnes_libretro_android.so",
            buildbotStem = "bsnes",
            consoles = setOf(ConsoleSystem.SNES),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            notes = "Emulación SNES de máxima precisión."
        ),
        DownloadableCoreSpec(
            id = "bsnes_mercury_balanced",
            displayName = "bsnes-mercury Balanced (SNES)",
            libFileName = "libbsnes_mercury_balanced_libretro_android.so",
            buildbotStem = "bsnes_mercury_balanced",
            consoles = setOf(ConsoleSystem.SNES),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            notes = "Balance ideal entre precisión bsnes y rendimiento móvil."
        ),
        DownloadableCoreSpec(
            id = "mesen-s",
            displayName = "Mesen-S (SNES / GB)",
            libFileName = "libmesen-s_libretro_android.so",
            buildbotStem = "mesen-s",
            consoles = setOf(ConsoleSystem.SNES),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            notes = "Alternativa moderna con soporte Super Game Boy."
        ),
        DownloadableCoreSpec(
            id = "sameboy",
            displayName = "SameBoy (GB / GBC)",
            libFileName = "libsameboy_libretro_android.so",
            buildbotStem = "sameboy",
            consoles = setOf(ConsoleSystem.GB, ConsoleSystem.GBC),
            licenseLabel = "MIT",
            isCommercialPermissive = true,
            isRecommendedFor = setOf(ConsoleSystem.GB, ConsoleSystem.GBC),
            notes = "Licencia MIT comercialmente libre. Alta precisión GB/GBC."
        ),
        DownloadableCoreSpec(
            id = "gambatte",
            displayName = "Gambatte (GB / GBC)",
            libFileName = "libgambatte_libretro_android.so",
            buildbotStem = "gambatte",
            consoles = setOf(ConsoleSystem.GB, ConsoleSystem.GBC),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            notes = "Ligero con paletas clásicas Game Boy."
        ),
        DownloadableCoreSpec(
            id = "mgba",
            displayName = "mGBA (GBA / GB / GBC)",
            libFileName = "libmgba_libretro_android.so",
            buildbotStem = "mgba",
            consoles = setOf(ConsoleSystem.GBA, ConsoleSystem.GB, ConsoleSystem.GBC),
            licenseLabel = "MPL-2.0",
            isCommercialPermissive = true,
            isRecommendedFor = setOf(ConsoleSystem.GBA),
            notes = "Estándar GBA con RTC, cheats y licencia MPL-2.0."
        ),
        DownloadableCoreSpec(
            id = "mupen64plus_next_gles3",
            displayName = "Mupen64Plus-Next GLES3 (N64)",
            libFileName = "libmupen64plus_next_gles3_libretro_android.so",
            buildbotStem = "mupen64plus_next_gles3",
            consoles = setOf(ConsoleSystem.N64),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.N64),
            notes = "GLideN64 por hardware GLES3 para Nintendo 64."
        ),
        DownloadableCoreSpec(
            id = "parallel_n64",
            displayName = "ParaLLEl N64",
            libFileName = "libparallel_n64_libretro_android.so",
            buildbotStem = "parallel_n64",
            consoles = setOf(ConsoleSystem.N64),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            notes = "Alternativa rápida para juegos clásicos de N64."
        ),
        DownloadableCoreSpec(
            id = "melonds",
            displayName = "melonDS (Nintendo DS)",
            libFileName = "libmelonds_libretro_android.so",
            buildbotStem = "melonds",
            consoles = setOf(ConsoleSystem.NDS),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.NDS),
            notes = "Doble pantalla, pantalla táctil y alta compatibilidad NDS."
        ),
        DownloadableCoreSpec(
            id = "melondsds",
            displayName = "melonDS DS",
            libFileName = "libmelondsds_libretro_android.so",
            buildbotStem = "melondsds",
            consoles = setOf(ConsoleSystem.NDS),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            notes = "Versión moderna de melonDS con mejoras OpenGL."
        ),
        DownloadableCoreSpec(
            id = "desmume",
            displayName = "DeSmuME (Nintendo DS)",
            libFileName = "libdesmume_libretro_android.so",
            buildbotStem = "desmume",
            consoles = setOf(ConsoleSystem.NDS),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            notes = "Core clásico para Nintendo DS."
        ),
        DownloadableCoreSpec(
            id = "dolphin",
            displayName = "Dolphin (GameCube / Wii)",
            libFileName = "libdolphin_libretro_android.so",
            buildbotStem = "dolphin",
            consoles = setOf(ConsoleSystem.GAMECUBE, ConsoleSystem.WII),
            licenseLabel = "GPLv2+",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.GAMECUBE, ConsoleSystem.WII),
            notes = "Emulador oficial GameCube y Wii (.iso, .rvz, .wbfs)."
        ),
        DownloadableCoreSpec(
            id = "azahar",
            displayName = "Azahar (Nintendo 3DS)",
            libFileName = "libazahar_libretro.so",
            buildbotStem = "azahar",
            consoles = setOf(ConsoleSystem.N3DS),
            licenseLabel = "GPLv2+",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.N3DS),
            notes = "Core moderno de Nintendo 3DS para ARM64 / GLES3.",
            archiveFileName = "azahar_libretro.so.zip"
        ),
        DownloadableCoreSpec(
            id = "citra",
            displayName = "Citra (Nintendo 3DS)",
            libFileName = "libcitra_libretro_android.so",
            buildbotStem = "citra",
            consoles = setOf(ConsoleSystem.N3DS),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            notes = "Emulador 3DS ARM64 GLES3."
        ),
        DownloadableCoreSpec(
            id = "cemu",
            displayName = "Cemu (Nintendo Wii U)",
            libFileName = "libcemu_libretro_android.so",
            buildbotStem = "cemu",
            consoles = setOf(ConsoleSystem.WII_U),
            licenseLabel = "MPL-2.0",
            isCommercialPermissive = true,
            isRecommendedFor = setOf(ConsoleSystem.WII_U),
            notes = "Core experimental ARM64/Vulkan/GLES para Wii U."
        ),

        // --- SEGA ---
        DownloadableCoreSpec(
            id = "gearsystem",
            displayName = "Gearsystem (SMS / GG / SG-1000)",
            libFileName = "libgearsystem_libretro_android.so",
            buildbotStem = "gearsystem",
            consoles = setOf(ConsoleSystem.MASTER_SYSTEM, ConsoleSystem.GAME_GEAR),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.MASTER_SYSTEM, ConsoleSystem.GAME_GEAR),
            notes = "Emulador limpio GPLv3 para Sega Master System y Game Gear."
        ),
        DownloadableCoreSpec(
            id = "blastem",
            displayName = "BlastEm (Mega Drive / Genesis)",
            libFileName = "libblastem_libretro_android.so",
            buildbotStem = "blastem",
            consoles = setOf(ConsoleSystem.MEGA_DRIVE),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.MEGA_DRIVE),
            notes = "Emulador GPLv3 ciclo a ciclo para Sega Mega Drive / Genesis."
        ),
        DownloadableCoreSpec(
            id = "genesis_plus_gx",
            displayName = "Genesis Plus GX (SMS / GG / MD / CD)",
            libFileName = "libgenesis_plus_gx_libretro_android.so",
            buildbotStem = "genesis_plus_gx",
            consoles = setOf(
                ConsoleSystem.MASTER_SYSTEM,
                ConsoleSystem.GAME_GEAR,
                ConsoleSystem.MEGA_DRIVE,
                ConsoleSystem.SEGA_CD
            ),
            licenseLabel = "Non-Commercial",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.SEGA_CD),
            notes = "Core completo 8/16-bit Sega y Sega CD (sideload no comercial)."
        ),
        DownloadableCoreSpec(
            id = "picodrive",
            displayName = "PicoDrive (SMS / MD / CD / 32X)",
            libFileName = "libpicodrive_libretro_android.so",
            buildbotStem = "picodrive",
            consoles = setOf(
                ConsoleSystem.MASTER_SYSTEM,
                ConsoleSystem.MEGA_DRIVE,
                ConsoleSystem.SEGA_CD,
                ConsoleSystem.SEGA_32X
            ),
            licenseLabel = "MAME-like",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.SEGA_32X),
            notes = "Soporte completo de Sega 32X y velocidad extrema ARM64."
        ),
        DownloadableCoreSpec(
            id = "yabause",
            displayName = "Yabause (Sega Saturn)",
            libFileName = "libyabause_libretro_android.so",
            buildbotStem = "yabause",
            consoles = setOf(ConsoleSystem.SATURN),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.SATURN),
            notes = "Core ligero para Sega Saturn."
        ),
        DownloadableCoreSpec(
            id = "mednafen_saturn",
            displayName = "Beetle Saturn (Sega Saturn)",
            libFileName = "libmednafen_saturn_libretro_android.so",
            buildbotStem = "mednafen_saturn",
            consoles = setOf(ConsoleSystem.SATURN),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            notes = "Alta precisión Saturn (requiere CPU potente)."
        ),
        DownloadableCoreSpec(
            id = "flycast",
            displayName = "Flycast (Dreamcast)",
            libFileName = "libflycast_libretro_android.so",
            buildbotStem = "flycast",
            consoles = setOf(ConsoleSystem.DREAMCAST),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.DREAMCAST),
            notes = "Sega Dreamcast GLES3 (.cdi, .gdi, .chd)."
        ),

        // --- SNK / ARCADE ---
        DownloadableCoreSpec(
            id = "geolith",
            displayName = "Geolith (SNK Neo Geo)",
            libFileName = "libgeolith_libretro_android.so",
            buildbotStem = "geolith",
            consoles = setOf(ConsoleSystem.NEO_GEO),
            licenseLabel = "BSD-3-Clause",
            isCommercialPermissive = true,
            isRecommendedFor = setOf(ConsoleSystem.NEO_GEO),
            notes = "Neo Geo AES/MVS de ciclo preciso bajo licencia BSD-3-Clause (soporta .neo y MAME romsets)."
        ),
        DownloadableCoreSpec(
            id = "fbneo",
            displayName = "FinalBurn Neo (Neo Geo / Arcade)",
            libFileName = "libfbneo_libretro_android.so",
            buildbotStem = "fbneo",
            consoles = setOf(ConsoleSystem.NEO_GEO),
            licenseLabel = "Non-Commercial",
            isCommercialPermissive = false,
            notes = "Neo Geo y placas arcade compatibles (cláusula no comercial en su código base)."
        ),

        // --- SONY ---
        DownloadableCoreSpec(
            id = "pcsx_rearmed",
            displayName = "PCSX-ReARMed (PS1)",
            libFileName = "libpcsx_rearmed_libretro_android.so",
            buildbotStem = "pcsx_rearmed",
            consoles = setOf(ConsoleSystem.PS1),
            licenseLabel = "GPLv2",
            isCommercialPermissive = false,
            isRecommendedFor = setOf(ConsoleSystem.PS1),
            notes = "Muy rápido en ARM64. Funciona con scph1001.bin o BIOS HLE integrada."
        ),
        DownloadableCoreSpec(
            id = "swanstation",
            displayName = "SwanStation (PS1 HD)",
            libFileName = "libswanstation_libretro_android.so",
            buildbotStem = "swanstation",
            consoles = setOf(ConsoleSystem.PS1),
            licenseLabel = "GPLv3",
            isCommercialPermissive = false,
            notes = "Escalado HD y alta fidelidad para PS1 (requiere BIOS PS1)."
        ),
        DownloadableCoreSpec(
            id = "play",
            displayName = "Play! (PlayStation 2)",
            libFileName = "libplay_libretro_android.so",
            buildbotStem = "play",
            consoles = setOf(ConsoleSystem.PS2),
            licenseLabel = "BSD",
            isCommercialPermissive = true,
            isRecommendedFor = setOf(ConsoleSystem.PS2),
            notes = "Licencia BSD comercialmente libre. Pure ARM64 PS2 sin BIOS."
        )
    )

    fun specsForConsole(console: ConsoleSystem): List<DownloadableCoreSpec> =
        allSpecs.filter { console in it.consoles }

    fun recommendedSpecFor(console: ConsoleSystem): DownloadableCoreSpec? =
        allSpecs.firstOrNull { console in it.isRecommendedFor }
            ?: specsForConsole(console).firstOrNull()

    fun findById(id: String): DownloadableCoreSpec? =
        allSpecs.firstOrNull { it.id == id }

    fun devicePrimaryAbi(): String {
        val supported = runCatching { Build.SUPPORTED_ABIS.toList() }.getOrDefault(emptyList())
        return when {
            "arm64-v8a" in supported -> "arm64-v8a"
            "armeabi-v7a" in supported -> "armeabi-v7a"
            "x86_64" in supported -> "x86_64"
            else -> "arm64-v8a"
        }
    }
}
