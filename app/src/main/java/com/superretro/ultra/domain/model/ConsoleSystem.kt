package com.superretro.ultra.domain.model

enum class Manufacturer(val displayName: String) {
    NINTENDO("Nintendo"),
    SEGA("Sega"),
    SNK("SNK"),
    SONY("Sony"),
    BUILTIN("RetroVault")
}

enum class EngineArchitecture(val label: String) {
    LIBRETRO_EMBEDDED("Libretro Nativo"),
    NATIVE_HEAVY_MODULE("Módulo Nativo ARM64 / Vulkan")
}

enum class CheatFormat(val extension: String, val label: String) {
    LIBRETRO_CHT(".cht", "Libretro / Game Genie / AR"),
    PS2_PNACH(".pnach", "PS2 PNACH"),
    WIIU_GRAPHIC_PACK("rules.txt", "Wii U Graphic Pack")
}

enum class NetplayCapability(val label: String) {
    ROLLBACK_READY("Rollback LAN"),
    ROLLBACK_EXPERIMENTAL("Rollback Beta"),
    NETWORK_RELAY_ONLY("Red / Relay")
}

enum class LicenseType(val label: String, val commerciallyEmbeddable: Boolean) {
    MIT("MIT", true),
    BSD("BSD", true),
    MPL_2_0("MPL-2.0", true),
    ISC("ISC", true),
    EXTERNAL_GPL("GPL (Core-Pack Opcional)", false)
}

enum class ControllerProfileType(val label: String) {
    SNES_4BTN("Pad 4 Botones + L/R"),
    SEGA_6BTN("Pad 6 Botones Arcade"),
    N64_PAD("Pad N64 (Stick + C + Z)"),
    DUAL_ANALOG("Doble Stick + L1/L2/R1/R2"),
    WIIU_GAMEPAD("Wii U GamePad Pro"),
    HANDHELD_GBA("Portátil D-Pad + A/B/L/R")
}

enum class ConsoleSystem(
    val id: String,
    val displayName: String,
    val shortTag: String,
    val manufacturer: Manufacturer,
    val extensions: Set<String>,
    val controllerProfile: ControllerProfileType,
    val recommendedCoreName: String,
    val recommendedCoreLib: String,
    val licenseType: LicenseType,
    val architecture: EngineArchitecture,
    val cheatFormat: CheatFormat,
    val netplayCapability: NetplayCapability,
    val libretroDbDir: String,
    val accentHex: Long,
    val generationLabel: String
) {
    SUPER_RETRO_16_DEMO(
        id = "sr16",
        displayName = "RetroVault 16 (Demo Nativo)",
        shortTag = "SR16",
        manufacturer = Manufacturer.BUILTIN,
        extensions = setOf("sr16"),
        controllerProfile = ControllerProfileType.SNES_4BTN,
        recommendedCoreName = "Star Blaster 16 Core",
        recommendedCoreLib = "libcore_superretro16.so",
        licenseType = LicenseType.MIT,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "SuperRetro16",
        accentHex = 0xFF8B5CF6,
        generationLabel = "16-Bit Built-in"
    ),

    // --- NINTENDO ---
    NES(
        id = "nes",
        displayName = "Nintendo NES",
        shortTag = "NES",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("nes", "unf", "fds"),
        controllerProfile = ControllerProfileType.HANDHELD_GBA,
        recommendedCoreName = "ares NES",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Nintendo - Nintendo Entertainment System",
        accentHex = 0xFFEF4444,
        generationLabel = "8-Bit"
    ),
    SNES(
        id = "snes",
        displayName = "Super Nintendo (SNES)",
        shortTag = "SNES",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("sfc", "smc", "fig", "swc"),
        controllerProfile = ControllerProfileType.SNES_4BTN,
        recommendedCoreName = "ares SFC / bsnes-mercury",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Nintendo - Super Nintendo Entertainment System",
        accentHex = 0xFF7C3AED,
        generationLabel = "16-Bit"
    ),
    GB(
        id = "gb",
        displayName = "Game Boy",
        shortTag = "GB",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("gb"),
        controllerProfile = ControllerProfileType.HANDHELD_GBA,
        recommendedCoreName = "SameBoy",
        recommendedCoreLib = "libcore_sameboy.so",
        licenseType = LicenseType.MIT,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Nintendo - Game Boy",
        accentHex = 0xFF84CC16,
        generationLabel = "Portátil 8-Bit"
    ),
    GBC(
        id = "gbc",
        displayName = "Game Boy Color",
        shortTag = "GBC",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("gbc"),
        controllerProfile = ControllerProfileType.HANDHELD_GBA,
        recommendedCoreName = "SameBoy",
        recommendedCoreLib = "libcore_sameboy.so",
        licenseType = LicenseType.MIT,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Nintendo - Game Boy Color",
        accentHex = 0xFFA855F7,
        generationLabel = "Portátil Color"
    ),
    GBA(
        id = "gba",
        displayName = "Game Boy Advance",
        shortTag = "GBA",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("gba"),
        controllerProfile = ControllerProfileType.HANDHELD_GBA,
        recommendedCoreName = "mGBA",
        recommendedCoreLib = "libcore_mgba.so",
        licenseType = LicenseType.MPL_2_0,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Nintendo - Game Boy Advance",
        accentHex = 0xFF6366F1,
        generationLabel = "Portátil 32-Bit"
    ),
    N64(
        id = "n64",
        displayName = "Nintendo 64",
        shortTag = "N64",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("n64", "z64", "v64"),
        controllerProfile = ControllerProfileType.N64_PAD,
        recommendedCoreName = "ares N64",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_EXPERIMENTAL,
        libretroDbDir = "Nintendo - Nintendo 64",
        accentHex = 0xFF10B981,
        generationLabel = "64-Bit"
    ),
    NDS(
        id = "nds",
        displayName = "Nintendo DS",
        shortTag = "NDS",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("nds", "dsi"),
        controllerProfile = ControllerProfileType.SNES_4BTN,
        recommendedCoreName = "melonDS (Core-Pack)",
        recommendedCoreLib = "libcore_melonds.so",
        licenseType = LicenseType.EXTERNAL_GPL,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_EXPERIMENTAL,
        libretroDbDir = "Nintendo - Nintendo DS",
        accentHex = 0xFF0EA5E9,
        generationLabel = "Dual Screen"
    ),
    GAMECUBE(
        id = "gc",
        displayName = "Nintendo GameCube",
        shortTag = "GC",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("gcz", "rvz", "gcm"),
        controllerProfile = ControllerProfileType.DUAL_ANALOG,
        recommendedCoreName = "Dolphin Module (Core-Pack)",
        recommendedCoreLib = "libcore_dolphin.so",
        licenseType = LicenseType.EXTERNAL_GPL,
        architecture = EngineArchitecture.NATIVE_HEAVY_MODULE,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.NETWORK_RELAY_ONLY,
        libretroDbDir = "Nintendo - GameCube",
        accentHex = 0xFF6D28D9,
        generationLabel = "128-Bit"
    ),
    WII(
        id = "wii",
        displayName = "Nintendo Wii",
        shortTag = "WII",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("wbfs", "wad", "rvz"),
        controllerProfile = ControllerProfileType.DUAL_ANALOG,
        recommendedCoreName = "Dolphin Module (Core-Pack)",
        recommendedCoreLib = "libcore_dolphin.so",
        licenseType = LicenseType.EXTERNAL_GPL,
        architecture = EngineArchitecture.NATIVE_HEAVY_MODULE,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.NETWORK_RELAY_ONLY,
        libretroDbDir = "Nintendo - Wii",
        accentHex = 0xFF38BDF8,
        generationLabel = "Motion / Vulkan"
    ),
    N3DS(
        id = "3ds",
        displayName = "Nintendo 3DS",
        shortTag = "3DS",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("3ds", "cci", "cia"),
        controllerProfile = ControllerProfileType.DUAL_ANALOG,
        recommendedCoreName = "Azahar Module (Core-Pack)",
        recommendedCoreLib = "libcore_azahar.so",
        licenseType = LicenseType.EXTERNAL_GPL,
        architecture = EngineArchitecture.NATIVE_HEAVY_MODULE,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.NETWORK_RELAY_ONLY,
        libretroDbDir = "Nintendo - Nintendo 3DS",
        accentHex = 0xFFF43F5E,
        generationLabel = "3D Portátil"
    ),
    WII_U(
        id = "wiiu",
        displayName = "Nintendo Wii U",
        shortTag = "WII U",
        manufacturer = Manufacturer.NINTENDO,
        extensions = setOf("wud", "wux", "wua", "rpx"),
        controllerProfile = ControllerProfileType.WIIU_GAMEPAD,
        recommendedCoreName = "Cemu ARM64/Vulkan",
        recommendedCoreLib = "libcore_cemu.so",
        licenseType = LicenseType.MPL_2_0,
        architecture = EngineArchitecture.NATIVE_HEAVY_MODULE,
        cheatFormat = CheatFormat.WIIU_GRAPHIC_PACK,
        netplayCapability = NetplayCapability.NETWORK_RELAY_ONLY,
        libretroDbDir = "Nintendo - Wii U",
        accentHex = 0xFF06B6D4,
        generationLabel = "HD / Vulkan"
    ),

    // --- SEGA ---
    MASTER_SYSTEM(
        id = "sms",
        displayName = "Sega Master System",
        shortTag = "SMS",
        manufacturer = Manufacturer.SEGA,
        extensions = setOf("sms"),
        controllerProfile = ControllerProfileType.HANDHELD_GBA,
        recommendedCoreName = "ares SMS",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Sega - Master System - Mark III",
        accentHex = 0xFF2563EB,
        generationLabel = "8-Bit"
    ),
    GAME_GEAR(
        id = "gg",
        displayName = "Sega Game Gear",
        shortTag = "GG",
        manufacturer = Manufacturer.SEGA,
        extensions = setOf("gg"),
        controllerProfile = ControllerProfileType.HANDHELD_GBA,
        recommendedCoreName = "ares GG",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Sega - Game Gear",
        accentHex = 0xFF3B82F6,
        generationLabel = "Portátil Color"
    ),
    MEGA_DRIVE(
        id = "md",
        displayName = "Sega Mega Drive / Genesis",
        shortTag = "MD",
        manufacturer = Manufacturer.SEGA,
        extensions = setOf("md", "gen", "smd"),
        controllerProfile = ControllerProfileType.SEGA_6BTN,
        recommendedCoreName = "ares MD",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Sega - Mega Drive - Genesis",
        accentHex = 0xFF1D4ED8,
        generationLabel = "16-Bit"
    ),
    SEGA_CD(
        id = "scd",
        displayName = "Sega CD / Mega-CD",
        shortTag = "SCD",
        manufacturer = Manufacturer.SEGA,
        extensions = setOf("chd", "cue"),
        controllerProfile = ControllerProfileType.SEGA_6BTN,
        recommendedCoreName = "ares Mega-CD",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Sega - Mega-CD - Sega CD",
        accentHex = 0xFF60A5FA,
        generationLabel = "16-Bit CD"
    ),
    SEGA_32X(
        id = "32x",
        displayName = "Sega 32X",
        shortTag = "32X",
        manufacturer = Manufacturer.SEGA,
        extensions = setOf("32x"),
        controllerProfile = ControllerProfileType.SEGA_6BTN,
        recommendedCoreName = "ares 32X",
        recommendedCoreLib = "libcore_ares.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Sega - 32X",
        accentHex = 0xFFEC4899,
        generationLabel = "32-Bit Addon"
    ),
    SATURN(
        id = "saturn",
        displayName = "Sega Saturn",
        shortTag = "SAT",
        manufacturer = Manufacturer.SEGA,
        extensions = setOf("sat", "chd"),
        controllerProfile = ControllerProfileType.SEGA_6BTN,
        recommendedCoreName = "Saturn MIT / Kronos",
        recommendedCoreLib = "libcore_saturn_mit.so",
        licenseType = LicenseType.MIT,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_EXPERIMENTAL,
        libretroDbDir = "Sega - Saturn",
        accentHex = 0xFF818CF8,
        generationLabel = "32-Bit"
    ),
    DREAMCAST(
        id = "dc",
        displayName = "Sega Dreamcast",
        shortTag = "DC",
        manufacturer = Manufacturer.SEGA,
        extensions = setOf("cdi", "gdi", "chd"),
        controllerProfile = ControllerProfileType.DUAL_ANALOG,
        recommendedCoreName = "Flycast (Core-Pack)",
        recommendedCoreLib = "libcore_flycast.so",
        licenseType = LicenseType.EXTERNAL_GPL,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_EXPERIMENTAL,
        libretroDbDir = "Sega - Dreamcast",
        accentHex = 0xFFF97316,
        generationLabel = "128-Bit"
    ),

    // --- SNK / ARCADE ---
    NEO_GEO(
        id = "neogeo",
        displayName = "SNK Neo Geo / Arcade",
        shortTag = "NEO GEO",
        manufacturer = Manufacturer.SNK,
        extensions = setOf("zip", "7z", "neo"),
        controllerProfile = ControllerProfileType.SEGA_6BTN,
        recommendedCoreName = "Geolith / FinalBurn Neo",
        recommendedCoreLib = "libgeolith_libretro_android.so",
        licenseType = LicenseType.BSD,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "SNK - Neo Geo",
        accentHex = 0xFFE11D48,
        generationLabel = "Arcade 16/32-Bit"
    ),

    // --- SONY ---
    PS1(
        id = "ps1",
        displayName = "Sony PlayStation (PS1)",
        shortTag = "PS1",
        manufacturer = Manufacturer.SONY,
        extensions = setOf("pbp", "cue", "chd", "bin", "psx"),
        controllerProfile = ControllerProfileType.DUAL_ANALOG,
        recommendedCoreName = "PCSX-ReARMed / SwanStation",
        recommendedCoreLib = "libcore_ps1_isc.so",
        licenseType = LicenseType.ISC,
        architecture = EngineArchitecture.LIBRETRO_EMBEDDED,
        cheatFormat = CheatFormat.LIBRETRO_CHT,
        netplayCapability = NetplayCapability.ROLLBACK_READY,
        libretroDbDir = "Sony - PlayStation",
        accentHex = 0xFF94A3B8,
        generationLabel = "32-Bit"
    ),
    PS2(
        id = "ps2",
        displayName = "Sony PlayStation 2 (PS2)",
        shortTag = "PS2",
        manufacturer = Manufacturer.SONY,
        extensions = setOf("iso", "cso", "chd", "elf"),
        controllerProfile = ControllerProfileType.DUAL_ANALOG,
        recommendedCoreName = "Play! Pure ARM64",
        recommendedCoreLib = "libcore_play.so",
        licenseType = LicenseType.BSD,
        architecture = EngineArchitecture.NATIVE_HEAVY_MODULE,
        cheatFormat = CheatFormat.PS2_PNACH,
        netplayCapability = NetplayCapability.NETWORK_RELAY_ONLY,
        libretroDbDir = "Sony - PlayStation 2",
        accentHex = 0xFF0284C7,
        generationLabel = "128-Bit"
    );

    fun cheatDbDirectory(): String =
        if (this == NEO_GEO) "FBNeo - Arcade Games" else libretroDbDir

    val acceptedCoreLibs: List<String>
        get() = when (this) {
            SNES -> listOf(
                "libcore_ares.so",
                "libcore_snes.so",
                "libmednafen_supafaust_libretro_android.so",
                "libsnes9x_libretro_android.so",
                "libbsnes_libretro_android.so"
            )
            MASTER_SYSTEM, GAME_GEAR -> listOf(
                "libcore_ares.so",
                "libgearsystem_libretro_android.so",
                "libcore_genesis.so",
                "libgenesis_plus_gx_libretro_android.so",
                "libpicodrive_libretro_android.so"
            )
            MEGA_DRIVE -> listOf(
                "libcore_ares.so",
                "libblastem_libretro_android.so",
                "libcore_genesis.so",
                "libgenesis_plus_gx_libretro_android.so",
                "libpicodrive_libretro_android.so"
            )
            SEGA_CD -> listOf(
                "libcore_ares.so",
                "libcore_genesis.so",
                "libgenesis_plus_gx_libretro_android.so",
                "libpicodrive_libretro_android.so"
            )
            PS1 -> listOf(
                "libpcsx_rearmed_libretro_android.so",
                "libcore_ps1_isc.so",
                "libcore_ps1.so",
                "libswanstation_libretro_android.so",
                "libmednafen_psx_hw_libretro_android.so"
            )
            N64 -> listOf(
                "libcore_ares.so",
                "libcore_n64.so",
                "libmupen64plus_next_gles3_libretro_android.so"
            )
            NES -> listOf(
                "libcore_ares.so",
                "libcore_nes.so",
                "libfceumm_libretro_android.so",
                "libnestopia_libretro_android.so"
            )
            GBA -> listOf("libcore_mgba.so", "libmgba_libretro_android.so")
            GB, GBC -> listOf("libcore_sameboy.so", "libsameboy_libretro_android.so")
            NDS -> listOf("libcore_melonds.so", "libmelondsds_libretro_android.so", "libmelonds_libretro_android.so")
            GAMECUBE, WII -> listOf("libcore_dolphin.so", "libdolphin_libretro_android.so")
            N3DS -> listOf("libcore_azahar.so", "libazahar_libretro.so", "libcitra_libretro_android.so")
            WII_U -> listOf("libcore_cemu.so", "libcemu_libretro_android.so")
            SEGA_32X -> listOf("libcore_ares.so", "libpicodrive_libretro_android.so")
            SATURN -> listOf("libcore_saturn_mit.so", "libmednafen_saturn_libretro_android.so", "libyabause_libretro_android.so")
            DREAMCAST -> listOf("libcore_flycast.so", "libflycast_libretro_android.so")
            NEO_GEO -> listOf("libgeolith_libretro_android.so", "libfbneo_libretro_android.so")
            PS2 -> listOf("libcore_play.so", "libplay_libretro_android.so", "libpcsx2_libretro_android.so")
            else -> listOf(recommendedCoreLib)
        }

    companion object {
        private val ignoredExtensions = setOf(
            "srm", "gsv", "sav", "state", "wbf1", "wbf2",
            "ml0", "ml1", "ml2", "ml3", "ml4", "info",
            "txt", "png", "jpg", "jpeg", "xml", "cfg",
            "mcr", "eep", "sra", "fla", "mpk", "cht", "pnach"
        )

        fun fromId(id: String): ConsoleSystem =
            entries.firstOrNull { it.id == id } ?: SNES

        fun detectByExtension(
            ext: String,
            fileName: String = "",
            folderHint: String = ""
        ): ConsoleSystem? {
            val clean = ext.lowercase().trimStart('.')
            if (clean.isBlank() || clean in ignoredExtensions) return null
            if (clean == "sr16") return SUPER_RETRO_16_DEMO

            val folder = folderHint.lowercase()
            val lowerName = fileName.lowercase()

            when {
                folder.contains("gamecube") || Regex("""\bgc\b""").containsMatchIn(folder) -> {
                    if (clean in setOf("iso", "rvz", "gcz", "gcm")) return GAMECUBE
                }
                folder.contains("wiiu") || folder.contains("wii u") -> {
                    if (clean in setOf("wud", "wux", "wua", "rpx", "iso")) return WII_U
                }
                folder.contains("wii") || folder.contains("wbfs") -> {
                    if (clean in setOf("wbfs", "rvz", "iso", "wad")) return WII
                }
                folder.contains("3ds") -> {
                    val isAuxArchive = lowerName.contains("firmware") ||
                        lowerName.contains("bios") ||
                        lowerName.contains("nand")
                    if (!isAuxArchive && clean in setOf("3ds", "cci", "cia", "cxi", "zip")) return N3DS
                }
                folder.contains("nds") || Regex("""\bds\b""").containsMatchIn(folder) -> {
                    val isAuxArchive = lowerName.contains("firmware") ||
                        lowerName.contains("bios") ||
                        lowerName.contains("nand")
                    if (!isAuxArchive && clean in setOf("nds", "dsi", "zip")) return NDS
                }
                folder.contains("ps2") -> {
                    if (clean in setOf("iso", "cso", "chd", "elf", "bin")) return PS2
                }
                folder.contains("ps1") || folder.contains("psx") || folder.contains("playstation") -> {
                    if (clean in setOf("cue", "iso", "chd", "pbp", "bin", "psx")) return PS1
                }
                folder.contains("n64") || folder.contains("ni64") || folder.contains("nintendo 64") -> {
                    if (clean in setOf("n64", "z64", "v64", "zip")) return N64
                }
                folder.contains("snes") || folder.contains("super nintendo") -> {
                    if (clean in setOf("sfc", "smc", "fig", "swc", "zip")) return SNES
                }
                folder.contains("genesis") || folder.contains("megadrive") || folder.contains("mega drive") -> {
                    if (clean == "sms") return MASTER_SYSTEM
                    if (clean == "gg") return GAME_GEAR
                    if (clean in setOf("md", "gen", "smd", "bin", "zip")) return MEGA_DRIVE
                }
                folder.contains("nes") && !folder.contains("snes") && !folder.contains("genesis") -> {
                    if (clean in setOf("nes", "unf", "fds", "zip")) return NES
                }
                folder.contains("gba") -> {
                    if (clean in setOf("gba", "zip")) return GBA
                }
                folder.contains("gbc") -> {
                    if (clean in setOf("gbc", "zip")) return GBC
                }
                folder.contains("gb") -> {
                    if (clean in setOf("gb", "zip")) return GB
                }
                folder.contains("saturn") -> {
                    if (clean in setOf("sat", "chd", "cue", "iso")) return SATURN
                }
                folder.contains("dreamcast") -> {
                    if (clean in setOf("cdi", "gdi", "chd")) return DREAMCAST
                }
                folder.contains("neogeo") || folder.contains("neo geo") || folder.contains("arcade") -> {
                    if (clean in setOf("zip", "7z")) return NEO_GEO
                }
            }

            if (clean == "zip") return null

            if (clean == "chd" || clean == "cue" || clean == "iso" || clean == "rvz" || clean == "bin") {
                return when {
                    lowerName.contains("ps2") -> PS2
                    lowerName.contains("wiiu") || lowerName.contains("wii u") -> WII_U
                    lowerName.contains("wii") -> WII
                    lowerName.contains("gc") || lowerName.contains("gamecube") -> GAMECUBE
                    lowerName.contains("dreamcast") || lowerName.contains("[dc]") -> DREAMCAST
                    lowerName.contains("saturn") -> SATURN
                    lowerName.contains("segacd") || lowerName.contains("mega-cd") -> SEGA_CD
                    clean == "rvz" -> WII
                    clean == "iso" -> PS2
                    else -> PS1
                }
            }
            return entries.firstOrNull { it != SUPER_RETRO_16_DEMO && clean in it.extensions }
        }
    }
}
