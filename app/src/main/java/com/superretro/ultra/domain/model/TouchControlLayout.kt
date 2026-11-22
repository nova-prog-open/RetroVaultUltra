package com.superretro.ultra.domain.model

enum class ControlOrientation(val id: String, val label: String) {
    PORTRAIT("portrait", "Vertical"),
    LANDSCAPE("landscape", "Horizontal")
}

enum class ControlGroupId(val label: String) {
    DPAD("Cruceta D-Pad"),
    ACTION_BUTTONS("Botones Acción"),
    SHOULDER_L("Gatillos L / L2"),
    SHOULDER_R("Gatillos R / R2"),
    SYSTEM_META("Start / Select"),
    LEFT_ANALOG("Stick Izquierdo"),
    RIGHT_ANALOG("Stick Derecho")
}

data class ControlGroupTransform(
    val offsetXFraction: Float,
    val offsetYFraction: Float,
    val scale: Float = 1.0f
)

data class TouchControlLayout(
    val consoleId: String,
    val orientation: ControlOrientation,
    val opacity: Float = 0.78f,
    val groups: Map<ControlGroupId, ControlGroupTransform> = defaultGroups(orientation)
) {
    companion object {
        fun defaultGroups(orientation: ControlOrientation): Map<ControlGroupId, ControlGroupTransform> {
            return if (orientation == ControlOrientation.LANDSCAPE) {
                mapOf(
                    ControlGroupId.DPAD to ControlGroupTransform(0.11f, 0.66f, 1.05f),
                    ControlGroupId.ACTION_BUTTONS to ControlGroupTransform(0.88f, 0.64f, 1.05f),
                    ControlGroupId.SHOULDER_L to ControlGroupTransform(0.11f, 0.20f, 0.95f),
                    ControlGroupId.SHOULDER_R to ControlGroupTransform(0.89f, 0.20f, 0.95f),
                    ControlGroupId.SYSTEM_META to ControlGroupTransform(0.50f, 0.89f, 0.90f),
                    ControlGroupId.LEFT_ANALOG to ControlGroupTransform(0.24f, 0.82f, 0.90f),
                    ControlGroupId.RIGHT_ANALOG to ControlGroupTransform(0.76f, 0.82f, 0.90f)
                )
            } else {
                mapOf(
                    ControlGroupId.DPAD to ControlGroupTransform(0.22f, 0.76f, 1.0f),
                    ControlGroupId.ACTION_BUTTONS to ControlGroupTransform(0.78f, 0.76f, 1.0f),
                    ControlGroupId.SHOULDER_L to ControlGroupTransform(0.16f, 0.56f, 0.92f),
                    ControlGroupId.SHOULDER_R to ControlGroupTransform(0.84f, 0.56f, 0.92f),
                    ControlGroupId.SYSTEM_META to ControlGroupTransform(0.50f, 0.91f, 0.90f),
                    ControlGroupId.LEFT_ANALOG to ControlGroupTransform(0.32f, 0.88f, 0.85f),
                    ControlGroupId.RIGHT_ANALOG to ControlGroupTransform(0.68f, 0.88f, 0.85f)
                )
            }
        }
    }
}
