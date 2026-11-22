package com.superretro.ultra.domain.model

enum class CoreAvailability(val label: String) {
    DOWNLOADED_READY("Descargado Listo"),
    EMBEDDED_READY("Embebido Listo"),
    CORE_PACK_INSTALLED("Core-Pack Instalado"),
    IMPORTED_EXTERNAL("Importado (.so)"),
    HEAVY_MODULE_PLANNED("Módulo Nativo (Roadmap)"),
    MISSING_INSTALL("Disponible para Descargar")
}

data class CoreDescriptor(
    val console: ConsoleSystem,
    val availability: CoreAvailability,
    val resolvedSoPath: String?,
    val activeCoreId: String? = null,
    val notes: String
)
