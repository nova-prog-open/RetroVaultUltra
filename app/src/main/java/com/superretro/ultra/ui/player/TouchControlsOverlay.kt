package com.superretro.ultra.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superretro.ultra.domain.model.ControlGroupId
import com.superretro.ultra.domain.model.ControlGroupTransform
import com.superretro.ultra.domain.model.ControllerProfileType
import com.superretro.ultra.domain.model.TouchControlLayout
import com.superretro.ultra.engine.LibretroNativeBridge
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import kotlin.math.roundToInt

@Composable
fun TouchControlsOverlay(
    profile: ControllerProfileType,
    layout: TouchControlLayout,
    isEditMode: Boolean,
    onUpdateLayout: (TouchControlLayout) -> Unit,
    onSaveEdit: (TouchControlLayout) -> Unit,
    onResetEdit: () -> Unit,
    onInputChanged: (buttonsMask: Int, lx: Int, ly: Int, rx: Int, ry: Int) -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    var selectedGroup by remember { mutableStateOf(ControlGroupId.DPAD) }

    var dpadBits by remember { mutableIntStateOf(0) }
    var actionBits by remember { mutableIntStateOf(0) }
    var shoulderLBits by remember { mutableIntStateOf(0) }
    var shoulderRBits by remember { mutableIntStateOf(0) }
    var metaBits by remember { mutableIntStateOf(0) }
    var leftStickX by remember { mutableIntStateOf(0) }
    var leftStickY by remember { mutableIntStateOf(0) }
    var rightStickX by remember { mutableIntStateOf(0) }
    var rightStickY by remember { mutableIntStateOf(0) }

    fun emitCombined() {
        onInputChanged(
            dpadBits or actionBits or shoulderLBits or shoulderRBits or metaBits,
            leftStickX,
            leftStickY,
            rightStickX,
            rightStickY
        )
    }

    val hasAnalogs = profile == ControllerProfileType.DUAL_ANALOG ||
        profile == ControllerProfileType.N64_PAD ||
        profile == ControllerProfileType.WIIU_GAMEPAD
    val hasRightAnalog = profile == ControllerProfileType.DUAL_ANALOG ||
        profile == ControllerProfileType.WIIU_GAMEPAD

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        fun moveGroup(group: ControlGroupId, dx: Float, dy: Float) {
            val cur = layout.groups[group] ?: return
            val nx = (cur.offsetXFraction + dx / widthPx).coerceIn(0.06f, 0.94f)
            val ny = (cur.offsetYFraction + dy / heightPx).coerceIn(0.10f, 0.93f)
            val updated = layout.groups.toMutableMap()
            updated[group] = cur.copy(offsetXFraction = nx, offsetYFraction = ny)
            onUpdateLayout(layout.copy(groups = updated))
        }

        // D-PAD
        GroupContainer(
            group = ControlGroupId.DPAD,
            transform = layout.groups[ControlGroupId.DPAD] ?: ControlGroupTransform(0.14f, 0.70f),
            opacity = layout.opacity,
            widthPx = widthPx,
            heightPx = heightPx,
            isEditMode = isEditMode,
            isSelected = selectedGroup == ControlGroupId.DPAD,
            onSelect = { selectedGroup = ControlGroupId.DPAD },
            onDrag = { dx, dy -> moveGroup(ControlGroupId.DPAD, dx, dy) }
        ) {
            VirtualDPad(
                isEditMode = isEditMode,
                onMaskChanged = {
                    dpadBits = it
                    emitCombined()
                }
            )
        }

        // ACTION BUTTONS
        GroupContainer(
            group = ControlGroupId.ACTION_BUTTONS,
            transform = layout.groups[ControlGroupId.ACTION_BUTTONS] ?: ControlGroupTransform(0.86f, 0.70f),
            opacity = layout.opacity,
            widthPx = widthPx,
            heightPx = heightPx,
            isEditMode = isEditMode,
            isSelected = selectedGroup == ControlGroupId.ACTION_BUTTONS,
            onSelect = { selectedGroup = ControlGroupId.ACTION_BUTTONS },
            onDrag = { dx, dy -> moveGroup(ControlGroupId.ACTION_BUTTONS, dx, dy) }
        ) {
            VirtualActionCluster(
                profile = profile,
                isEditMode = isEditMode,
                onMaskChanged = {
                    actionBits = it
                    emitCombined()
                }
            )
        }

        // SHOULDER L
        GroupContainer(
            group = ControlGroupId.SHOULDER_L,
            transform = layout.groups[ControlGroupId.SHOULDER_L] ?: ControlGroupTransform(0.12f, 0.22f),
            opacity = layout.opacity,
            widthPx = widthPx,
            heightPx = heightPx,
            isEditMode = isEditMode,
            isSelected = selectedGroup == ControlGroupId.SHOULDER_L,
            onSelect = { selectedGroup = ControlGroupId.SHOULDER_L },
            onDrag = { dx, dy -> moveGroup(ControlGroupId.SHOULDER_L, dx, dy) }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TouchPillButton(
                    label = if (profile == ControllerProfileType.DUAL_ANALOG || profile == ControllerProfileType.WIIU_GAMEPAD) "L1" else "L",
                    isEditMode = isEditMode
                ) { pressed ->
                    shoulderLBits = if (pressed) shoulderLBits or LibretroNativeBridge.BTN_L else shoulderLBits and LibretroNativeBridge.BTN_L.inv()
                    emitCombined()
                }
                if (profile == ControllerProfileType.DUAL_ANALOG || profile == ControllerProfileType.WIIU_GAMEPAD || profile == ControllerProfileType.N64_PAD) {
                    TouchPillButton(
                        label = if (profile == ControllerProfileType.N64_PAD) "Z" else "L2",
                        isEditMode = isEditMode
                    ) { pressed ->
                        shoulderLBits = if (pressed) shoulderLBits or LibretroNativeBridge.BTN_L2 else shoulderLBits and LibretroNativeBridge.BTN_L2.inv()
                        emitCombined()
                    }
                }
            }
        }

        // SHOULDER R
        GroupContainer(
            group = ControlGroupId.SHOULDER_R,
            transform = layout.groups[ControlGroupId.SHOULDER_R] ?: ControlGroupTransform(0.88f, 0.22f),
            opacity = layout.opacity,
            widthPx = widthPx,
            heightPx = heightPx,
            isEditMode = isEditMode,
            isSelected = selectedGroup == ControlGroupId.SHOULDER_R,
            onSelect = { selectedGroup = ControlGroupId.SHOULDER_R },
            onDrag = { dx, dy -> moveGroup(ControlGroupId.SHOULDER_R, dx, dy) }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TouchPillButton(
                    label = if (profile == ControllerProfileType.DUAL_ANALOG || profile == ControllerProfileType.WIIU_GAMEPAD) "R1" else "R",
                    isEditMode = isEditMode
                ) { pressed ->
                    shoulderRBits = if (pressed) shoulderRBits or LibretroNativeBridge.BTN_R else shoulderRBits and LibretroNativeBridge.BTN_R.inv()
                    emitCombined()
                }
                if (profile == ControllerProfileType.DUAL_ANALOG || profile == ControllerProfileType.WIIU_GAMEPAD) {
                    TouchPillButton(label = "R2", isEditMode = isEditMode) { pressed ->
                        shoulderRBits = if (pressed) shoulderRBits or LibretroNativeBridge.BTN_R2 else shoulderRBits and LibretroNativeBridge.BTN_R2.inv()
                        emitCombined()
                    }
                }
            }
        }

        // SYSTEM META (SELECT / START)
        GroupContainer(
            group = ControlGroupId.SYSTEM_META,
            transform = layout.groups[ControlGroupId.SYSTEM_META] ?: ControlGroupTransform(0.50f, 0.90f),
            opacity = layout.opacity,
            widthPx = widthPx,
            heightPx = heightPx,
            isEditMode = isEditMode,
            isSelected = selectedGroup == ControlGroupId.SYSTEM_META,
            onSelect = { selectedGroup = ControlGroupId.SYSTEM_META },
            onDrag = { dx, dy -> moveGroup(ControlGroupId.SYSTEM_META, dx, dy) }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TouchPillButton(label = "SELECT", isEditMode = isEditMode, compact = true) { pressed ->
                    metaBits = if (pressed) metaBits or LibretroNativeBridge.BTN_SELECT else metaBits and LibretroNativeBridge.BTN_SELECT.inv()
                    emitCombined()
                }
                TouchPillButton(label = "START", isEditMode = isEditMode, compact = true) { pressed ->
                    metaBits = if (pressed) metaBits or LibretroNativeBridge.BTN_START else metaBits and LibretroNativeBridge.BTN_START.inv()
                    emitCombined()
                }
            }
        }

        // ANALOG STICKS (when applicable)
        if (hasAnalogs) {
            GroupContainer(
                group = ControlGroupId.LEFT_ANALOG,
                transform = layout.groups[ControlGroupId.LEFT_ANALOG] ?: ControlGroupTransform(0.24f, 0.84f),
                opacity = layout.opacity,
                widthPx = widthPx,
                heightPx = heightPx,
                isEditMode = isEditMode,
                isSelected = selectedGroup == ControlGroupId.LEFT_ANALOG,
                onSelect = { selectedGroup = ControlGroupId.LEFT_ANALOG },
                onDrag = { dx, dy -> moveGroup(ControlGroupId.LEFT_ANALOG, dx, dy) }
            ) {
                VirtualThumbstick(label = "L", isEditMode = isEditMode) { ax, ay ->
                    leftStickX = ax
                    leftStickY = ay
                    emitCombined()
                }
            }
        }
        if (hasRightAnalog) {
            GroupContainer(
                group = ControlGroupId.RIGHT_ANALOG,
                transform = layout.groups[ControlGroupId.RIGHT_ANALOG] ?: ControlGroupTransform(0.76f, 0.84f),
                opacity = layout.opacity,
                widthPx = widthPx,
                heightPx = heightPx,
                isEditMode = isEditMode,
                isSelected = selectedGroup == ControlGroupId.RIGHT_ANALOG,
                onSelect = { selectedGroup = ControlGroupId.RIGHT_ANALOG },
                onDrag = { dx, dy -> moveGroup(ControlGroupId.RIGHT_ANALOG, dx, dy) }
            ) {
                VirtualThumbstick(label = "R", isEditMode = isEditMode) { ax, ay ->
                    rightStickX = ax
                    rightStickY = ay
                    emitCombined()
                }
            }
        }

        // Floating Editor Controls Bar
        if (isEditMode) {
            val activeTransform = layout.groups[selectedGroup] ?: ControlGroupTransform(0.5f, 0.5f, 1f)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface.copy(alpha = 0.95f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
                    .border(1.5.dp, palette.tertiary, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "EDITOR TÁCTIL • Arrastra los bloques • Editando: ${selectedGroup.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.tertiary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Tamaño (${String.format(java.util.Locale.ROOT, "%.2fx", activeTransform.scale)})", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Slider(
                            value = activeTransform.scale,
                            onValueChange = { newScale ->
                                val map = layout.groups.toMutableMap()
                                map[selectedGroup] = activeTransform.copy(scale = newScale)
                                onUpdateLayout(layout.copy(groups = map))
                            },
                            valueRange = 0.6f..1.8f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Opacidad (${(layout.opacity * 100).roundToInt()}%)", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Slider(
                            value = layout.opacity,
                            onValueChange = { onUpdateLayout(layout.copy(opacity = it)) },
                            valueRange = 0.15f..1.0f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onResetEdit) {
                            Text("Restablecer")
                        }
                        Button(
                            onClick = { onSaveEdit(layout) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                        ) {
                            Text("Guardar Perfil")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupContainer(
    group: ControlGroupId,
    transform: ControlGroupTransform,
    opacity: Float,
    widthPx: Float,
    heightPx: Float,
    isEditMode: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    content: @Composable () -> Unit
) {
    val boxSizeEstimate = 150f
    val centerX = (transform.offsetXFraction * widthPx - boxSizeEstimate / 2f).roundToInt()
    val centerY = (transform.offsetYFraction * heightPx - boxSizeEstimate / 2f).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset(centerX, centerY) }
            .scale(transform.scale)
            .alpha(if (isEditMode) 0.95f else opacity)
            .then(
                if (isEditMode) {
                    Modifier
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) Color(0xFFFACC15) else Color.White.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(4.dp)
                        .pointerInput(group) {
                            detectDragGestures(
                                onDragStart = { onSelect() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onDrag(dragAmount.x, dragAmount.y)
                                }
                            )
                        }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun VirtualDPad(
    isEditMode: Boolean,
    onMaskChanged: (Int) -> Unit
) {
    var activeMask by remember { mutableIntStateOf(0) }
    val sizeDp = 134.dp

    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color(0xFF1F1C2E).copy(alpha = 0.72f))
            .border(2.dp, Color(0xFF8B5CF6).copy(alpha = 0.65f), CircleShape)
            .then(
                if (isEditMode) Modifier else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun updateFromPos(x: Float, y: Float) {
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val nx = (x / w) * 2f - 1f
                            val ny = (y / h) * 2f - 1f
                            var mask = 0
                            if (nx < -0.25f) mask = mask or LibretroNativeBridge.BTN_LEFT
                            if (nx > 0.25f) mask = mask or LibretroNativeBridge.BTN_RIGHT
                            if (ny < -0.25f) mask = mask or LibretroNativeBridge.BTN_UP
                            if (ny > 0.25f) mask = mask or LibretroNativeBridge.BTN_DOWN
                            if (mask != activeMask) {
                                activeMask = mask
                                onMaskChanged(mask)
                            }
                        }
                        updateFromPos(down.position.x, down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                activeMask = 0
                                onMaskChanged(0)
                                break
                            }
                            updateFromPos(p.position.x, p.position.y)
                            p.consume()
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Cross visual
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 104.dp)
                .background(Color(0xFF332D4B), RoundedCornerShape(8.dp))
        )
        Box(
            modifier = Modifier
                .size(width = 104.dp, height = 36.dp)
                .background(Color(0xFF332D4B), RoundedCornerShape(8.dp))
        )
        Text("▲", color = if ((activeMask and LibretroNativeBridge.BTN_UP) != 0) Color(0xFFFACC15) else Color.White.copy(0.75f), fontSize = 14.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
        Text("▼", color = if ((activeMask and LibretroNativeBridge.BTN_DOWN) != 0) Color(0xFFFACC15) else Color.White.copy(0.75f), fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
        Text("◀", color = if ((activeMask and LibretroNativeBridge.BTN_LEFT) != 0) Color(0xFFFACC15) else Color.White.copy(0.75f), fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp))
        Text("▶", color = if ((activeMask and LibretroNativeBridge.BTN_RIGHT) != 0) Color(0xFFFACC15) else Color.White.copy(0.75f), fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))
    }
}

@Composable
private fun VirtualActionCluster(
    profile: ControllerProfileType,
    isEditMode: Boolean,
    onMaskChanged: (Int) -> Unit
) {
    var pressedBits by remember { mutableIntStateOf(0) }
    fun setBit(bit: Int, down: Boolean) {
        pressedBits = if (down) pressedBits or bit else pressedBits and bit.inv()
        onMaskChanged(pressedBits)
    }

    if (profile == ControllerProfileType.SEGA_6BTN) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroRoundButton("X", Color(0xFF64748B), isEditMode) { setBit(LibretroNativeBridge.BTN_X, it) }
                RetroRoundButton("Y", Color(0xFF64748B), isEditMode) { setBit(LibretroNativeBridge.BTN_Y, it) }
                RetroRoundButton("Z", Color(0xFF64748B), isEditMode) { setBit(LibretroNativeBridge.BTN_R, it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroRoundButton("A", Color(0xFF2563EB), isEditMode) { setBit(LibretroNativeBridge.BTN_Y, it) }
                RetroRoundButton("B", Color(0xFFDC2626), isEditMode) { setBit(LibretroNativeBridge.BTN_B, it) }
                RetroRoundButton("C", Color(0xFFF59E0B), isEditMode) { setBit(LibretroNativeBridge.BTN_A, it) }
            }
        }
    } else {
        // Classic SuperRetro16 4-button diamond (SNES / PS / Wii U / Handheld)
        Box(modifier = Modifier.size(136.dp)) {
            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                RetroRoundButton("X", Color(0xFF3B82F6), isEditMode) { setBit(LibretroNativeBridge.BTN_X, it) }
            }
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                RetroRoundButton("Y", Color(0xFF22C55E), isEditMode) { setBit(LibretroNativeBridge.BTN_Y, it) }
            }
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                RetroRoundButton("A", Color(0xFFEF4444), isEditMode) { setBit(LibretroNativeBridge.BTN_A, it) }
            }
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                RetroRoundButton("B", Color(0xFFFACC15), isEditMode) { setBit(LibretroNativeBridge.BTN_B, it) }
            }
        }
    }
}

@Composable
private fun RetroRoundButton(
    label: String,
    accent: Color,
    isEditMode: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (pressed) accent else accent.copy(alpha = 0.58f))
            .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape)
            .then(
                if (isEditMode) Modifier else Modifier.pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        onPressChanged(true)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                pressed = false
                                onPressChanged(false)
                                break
                            }
                            p.consume()
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

@Composable
private fun TouchPillButton(
    label: String,
    isEditMode: Boolean,
    compact: Boolean = false,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(width = if (compact) 68.dp else 62.dp, height = if (compact) 30.dp else 36.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed) Color(0xFF8B5CF6) else Color(0xFF231F36).copy(alpha = 0.85f))
            .border(1.5.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .then(
                if (isEditMode) Modifier else Modifier.pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        onPressChanged(true)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                pressed = false
                                onPressChanged(false)
                                break
                            }
                            p.consume()
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}

@Composable
private fun VirtualThumbstick(
    label: String,
    isEditMode: Boolean,
    onAxisChanged: (Int, Int) -> Unit
) {
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .size(86.dp)
            .clip(CircleShape)
            .background(Color(0xFF191726).copy(alpha = 0.7f))
            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .then(
                if (isEditMode) Modifier else Modifier.pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val radius = (size.width / 2f).coerceAtLeast(1f)
                        fun update(x: Float, y: Float) {
                            val nx = ((x - radius) / radius).coerceIn(-1f, 1f)
                            val ny = ((y - radius) / radius).coerceIn(-1f, 1f)
                            knobX = nx * 20f
                            knobY = ny * 20f
                            onAxisChanged((nx * 32767f).roundToInt(), (ny * 32767f).roundToInt())
                        }
                        update(down.position.x, down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                knobX = 0f
                                knobY = 0f
                                onAxisChanged(0, 0)
                                break
                            }
                            update(p.position.x, p.position.y)
                            p.consume()
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0xFF4C1D95))
                .border(1.5.dp, Color(0xFFC084FC), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
