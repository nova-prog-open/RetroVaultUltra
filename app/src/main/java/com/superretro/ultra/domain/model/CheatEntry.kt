package com.superretro.ultra.domain.model

enum class CheatSource(val label: String) {
    BUILTIN("Integrado"),
    CLOUD_AUTO("Auto-Cheat Nube"),
    MANUAL("Manual"),
    IMPORTED("Importado")
}

data class CheatEntry(
    val id: String,
    val romId: String,
    val romHash: String,
    val description: String,
    val code: String,
    val format: CheatFormat,
    val enabled: Boolean,
    val source: CheatSource
)
