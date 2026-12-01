package com.superretro.ultra.domain.model

enum class RetroThemePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val backgroundHex: Long,
    val surfaceHex: Long,
    val surfaceElevatedHex: Long,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long,
    val textPrimaryHex: Long,
    val textSecondaryHex: Long
) {
    CLASSICBOY_GOLD(
        id = "classicboy_gold",
        title = "ClassicBoy Gold",
        subtitle = "Carbón consola, acento dorado ámbar y cian táctil",
        backgroundHex = 0xFF0D1117,
        surfaceHex = 0xFF161B22,
        surfaceElevatedHex = 0xFF21262D,
        primaryHex = 0xFFF59E0B,
        secondaryHex = 0xFF38BDF8,
        tertiaryHex = 0xFF34D399,
        textPrimaryHex = 0xFFF8FAFC,
        textSecondaryHex = 0xFF94A3B8
    ),
    SNES_USA(
        id = "snes_usa",
        title = "SNES Classic (USA)",
        subtitle = "Gris grafito, púrpura 16-bit y acento dorado",
        backgroundHex = 0xFF100E18,
        surfaceHex = 0xFF1B1829,
        surfaceElevatedHex = 0xFF26213A,
        primaryHex = 0xFF8B5CF6,
        secondaryHex = 0xFFC084FC,
        tertiaryHex = 0xFFFACC15,
        textPrimaryHex = 0xFFF8FAFC,
        textSecondaryHex = 0xFFB8B2CE
    ),
    SUPER_FAMICOM(
        id = "super_famicom",
        title = "Super Famicom JP",
        subtitle = "Carbón profundo y botones arcoíris arcade",
        backgroundHex = 0xFF121318,
        surfaceHex = 0xFF1D2028,
        surfaceElevatedHex = 0xFF282C38,
        primaryHex = 0xFFEF4444,
        secondaryHex = 0xFF22C55E,
        tertiaryHex = 0xFF3B82F6,
        textPrimaryHex = 0xFFF8FAFC,
        textSecondaryHex = 0xFFB3BAC9
    ),
    MEGA_DRIVE(
        id = "mega_drive",
        title = "Sega Mega Drive",
        subtitle = "Negro 16-bit con azul eléctrico y rojo Genesis",
        backgroundHex = 0xFF0A0D16,
        surfaceHex = 0xFF121829,
        surfaceElevatedHex = 0xFF1B243E,
        primaryHex = 0xFF3B82F6,
        secondaryHex = 0xFFEF4444,
        tertiaryHex = 0xFF38BDF8,
        textPrimaryHex = 0xFFF1F5F9,
        textSecondaryHex = 0xFF9EB0CF
    ),
    PS1_HERITAGE(
        id = "ps1_heritage",
        title = "PlayStation Heritage",
        subtitle = "Gris platino retro con acentos DualShock",
        backgroundHex = 0xFF14171C,
        surfaceHex = 0xFF21262E,
        surfaceElevatedHex = 0xFF2D333E,
        primaryHex = 0xFF38BDF8,
        secondaryHex = 0xFFEC4899,
        tertiaryHex = 0xFF4ADE80,
        textPrimaryHex = 0xFFF8FAFC,
        textSecondaryHex = 0xFFB7C0CE
    ),
    WIIU_GAMEPAD(
        id = "wiiu_gamepad",
        title = "Wii U GamePad Pro",
        subtitle = "Obsidiana brillante y neón cian Nintendo HD",
        backgroundHex = 0xFF091119,
        surfaceHex = 0xFF111D2B,
        surfaceElevatedHex = 0xFF192B3F,
        primaryHex = 0xFF06B6D4,
        secondaryHex = 0xFF38BDF8,
        tertiaryHex = 0xFFA855F7,
        textPrimaryHex = 0xFFF0F9FF,
        textSecondaryHex = 0xFF9AC0D8
    );

    companion object {
        fun fromId(id: String): RetroThemePreset =
            entries.firstOrNull { it.id == id } ?: CLASSICBOY_GOLD
    }
}

enum class LibraryViewMode(val label: String) {
    CARTRIDGE_GRID("Cuadrícula Cartuchos"),
    CLASSIC_LIST("Lista Clásica")
}

enum class LibrarySortOrder(val label: String) {
    RECENT("Recientes"),
    TITLE_ASC("A–Z"),
    CONSOLE("Consola"),
    FAVORITES("Favoritos")
}

enum class VideoFilterMode(val nativeCode: Int, val label: String) {
    SHARP(0, "Pixel Sharp"),
    BILINEAR(1, "Bilinear Suave"),
    CRT_SCANLINES(2, "CRT Scanlines"),
    LCD_GRID(3, "LCD Portátil")
}

enum class AspectRatioMode(val nativeCode: Int, val label: String) {
    FIT_DAR(0, "Original (4:3 / DAR)"),
    FILL_STRETCH(1, "Pantalla Completa"),
    INTEGER_SCALE(2, "Escala Entera")
}

data class AppPreferences(
    val themeId: String = RetroThemePreset.CLASSICBOY_GOLD.id,
    val viewMode: LibraryViewMode = LibraryViewMode.CARTRIDGE_GRID,
    val gridDensityColumns: Int = 0, // 0 = Auto (adaptable)
    val videoFilter: VideoFilterMode = VideoFilterMode.CRT_SCANLINES,
    val aspectMode: AspectRatioMode = AspectRatioMode.FIT_DAR,
    val showHudTelemetry: Boolean = true,
    val playerName: String = "Jugador1",
    val hapticFeedback: Boolean = true
)
