package com.superretro.ultra.engine

import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.EngineArchitecture

data class EngineLaunchResult(
    val success: Boolean,
    val errorMessage: String? = null,
    val coreDisplayInfo: String = ""
)

interface EmulatorEngine {
    val architecture: EngineArchitecture
    fun startSession(corePath: String, romPath: String, systemDir: String, saveDir: String): EngineLaunchResult
    fun applyCheats(cheats: List<CheatEntry>)
    fun reset()
    fun stop()
}

class LibretroEngine : EmulatorEngine {
    override val architecture: EngineArchitecture = EngineArchitecture.LIBRETRO_EMBEDDED

    override fun startSession(
        corePath: String,
        romPath: String,
        systemDir: String,
        saveDir: String
    ): EngineLaunchResult {
        val coreErr = LibretroNativeBridge.nativeLoadCore(corePath, systemDir, saveDir)
        if (coreErr.isNotEmpty()) {
            return EngineLaunchResult(success = false, errorMessage = coreErr)
        }
        val gameErr = LibretroNativeBridge.nativeLoadGame(romPath, systemDir, saveDir)
        if (gameErr.isNotEmpty()) {
            val coreMsg = LibretroNativeBridge.nativeGetLastCoreMessage()
            LibretroNativeBridge.nativeUnload()
            val fullMsg = if (coreMsg.isNotBlank() && !gameErr.contains(coreMsg)) {
                "$gameErr — $coreMsg"
            } else {
                gameErr
            }
            return EngineLaunchResult(success = false, errorMessage = fullMsg)
        }
        return EngineLaunchResult(
            success = true,
            coreDisplayInfo = LibretroNativeBridge.nativeGetCoreMeta()
        )
    }

    override fun applyCheats(cheats: List<CheatEntry>) {
        val enabledCodes = cheats.filter { it.enabled }.map { it.code }.toTypedArray()
        LibretroNativeBridge.nativeApplyCheats(enabledCodes)
    }

    override fun reset() {
        LibretroNativeBridge.nativeResetCore()
    }

    override fun stop() {
        LibretroNativeBridge.nativeUnload()
    }
}

object HeavyModuleRegistry {
    data class HeavyModuleSpec(
        val console: ConsoleSystem,
        val moduleId: String,
        val engineName: String,
        val licenseSummary: String,
        val graphicsApi: String,
        val roadmapNote: String
    )

    val specs: Map<ConsoleSystem, HeavyModuleSpec> = mapOf(
        ConsoleSystem.PS2 to HeavyModuleSpec(
            console = ConsoleSystem.PS2,
            moduleId = "play_ps2_arm64",
            engineName = "Play! Pure ARM64 (BSD)",
            licenseSummary = "BSD 2-Clause (comercialmente embebible)",
            graphicsApi = "Vulkan 1.1 / OpenGL ES 3.2",
            roadmapNote = "Preparado para compilar Play! como módulo estático/so + soporte de cheats .pnach"
        ),
        ConsoleSystem.WII_U to HeavyModuleSpec(
            console = ConsoleSystem.WII_U,
            moduleId = "cemu_wiiu_arm64",
            engineName = "Cemu ARM64/Vulkan (MPL-2.0)",
            licenseSummary = "MPL-2.0 (compatible con app cerrada comercial)",
            graphicsApi = "Vulkan 1.2 + SPIR-V",
            roadmapNote = "Módulo preparado para Cemu nativo embebido + Graphic Packs (rules.txt/patches.txt)"
        ),
        ConsoleSystem.GAMECUBE to HeavyModuleSpec(
            console = ConsoleSystem.GAMECUBE,
            moduleId = "dolphin_corepack",
            engineName = "Dolphin GameCube",
            licenseSummary = "GPLv2+ vía Core-Pack opcional separado",
            graphicsApi = "Vulkan / OpenGL ES 3.2",
            roadmapNote = "Se integra vía Core-Pack APK independiente para respetar licencia GPL"
        ),
        ConsoleSystem.WII to HeavyModuleSpec(
            console = ConsoleSystem.WII,
            moduleId = "dolphin_corepack",
            engineName = "Dolphin Wii",
            licenseSummary = "GPLv2+ vía Core-Pack opcional separado",
            graphicsApi = "Vulkan / OpenGL ES 3.2",
            roadmapNote = "Se integra vía Core-Pack APK independiente con mapeo de Wii Remote"
        ),
        ConsoleSystem.N3DS to HeavyModuleSpec(
            console = ConsoleSystem.N3DS,
            moduleId = "azahar_corepack",
            engineName = "Azahar 3DS",
            licenseSummary = "GPLv2 vía Core-Pack opcional separado",
            graphicsApi = "Vulkan / OpenGL ES 3.2",
            roadmapNote = "Doble pantalla configurable en el editor táctil SuperRetro"
        )
    )
}
