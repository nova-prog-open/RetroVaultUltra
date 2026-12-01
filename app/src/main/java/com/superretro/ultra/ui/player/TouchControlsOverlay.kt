package com.superretro.ultra.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.ControlGroupId
import com.superretro.ultra.domain.model.ControlGroupTransform
import com.superretro.ultra.domain.model.ControllerProfileType
import com.superretro.ultra.domain.model.TouchControlLayout
import com.superretro.ultra.engine.LibretroNativeBridge
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import kotlin.math.hypot
import kotlin.math.roundToInt

private val NO_SHOULDER_CONSOLES = setOf(
    ConsoleSystem.NES,
    ConsoleSystem.GB,
    ConsoleSystem.GBC,
    ConsoleSystem.MASTER_SYSTEM,
    ConsoleSystem.GAME_GEAR
)

@Composable
fun TouchControlsOverlay(
    console: ConsoleSystem,
    profile: ControllerProfileType,
    layout: TouchControlLayout,
    hapticEnabled: Boolean = true,
    isEditMode: Boolean,
    onUpdateLayout: (TouchControlLayout) -> Unit,
    onSaveEdit: (TouchControlLayout) -> Unit,
    onResetEdit: () -> Unit,
    onInputChanged: (buttonsMask: Int, lx: Int, ly: Int, rx: Int, ry: Int) -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    var selectedGroup by remember { mutableStateOf(ControlGroupId.DPAD) }
    var editorAtBottom by remember { mutableStateOf(false) }

    var dpadBits by remember { mutableIntStateOf(0) }
    var actionBits by remember { mutableIntStateOf(0) }
    var shoulderLBits by remember { mutableIntStateOf(0) }
    var shoulderRBits by remember { mutableIntStateOf(0) }
    var metaBits by remember { mutableIntStateOf(0) }
    var leftStickX by remember { mutableIntStateOf(0) }
    var leftStickY by remember { mutableIntStateOf(0) }
    var rightStickX by remember { mutableIntStateOf(0) }
    var rightStickY by remember { mutableIntStateOf(0) }

    val latestOnInputChanged by rememberUpdatedState(onInputChanged)
    fun emitCombined() {
        latestOnInputChanged(
            dpadBits or actionBits or shoulderLBits or shoulderRBits or metaBits,
            leftStickX,
            leftStickY,
            rightStickX,
            rightStickY
        )
    }

    val hasShoulders = console !in NO_SHOULDER_CONSOLES
    val hasAnalogs = profile == ControllerProfileType.DUAL_ANALOG ||
        profile == ControllerProfileType.N64_PAD ||
        profile == ControllerProfileType.WIIU_GAMEPAD
    val hasRightAnalog = profile == ControllerProfileType.DUAL_ANALOG ||
        profile == ControllerProfileType.WIIU_GAMEPAD

    val visibleGroups = remember(hasShoulders, hasAnalogs, hasRightAnalog) {
        buildList {
            add(ControlGroupId.DPAD)
            add(ControlGroupId.ACTION_BUTTONS)
            if (hasShoulders) {
                add(ControlGroupId.SHOULDER_L)
                add(ControlGroupId.SHOULDER_R)
            }
            add(ControlGroupId.SYSTEM_META)
            if (hasAnalogs) add(ControlGroupId.LEFT_ANALOG)
            if (hasRightAnalog) add(ControlGroupId.RIGHT_ANALOG)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        fun moveGroup(group: ControlGroupId, dx: Float, dy: Float) {
            val cur = layout.groups[group] ?: return
            val nx = (cur.offsetXFraction + dx / widthPx).coerceIn(0.05f, 0.95f)
            val ny = (cur.offsetYFraction + dy / heightPx).coerceIn(0.07f, 0.95f)
            val updated = layout.groups.toMutableMap()
            updated[group] = cur.copy(offsetXFraction = nx, offsetYFraction = ny)
            onUpdateLayout(layout.copy(groups = updated))
        }

        // D-PAD
        GroupContainer(
            group = ControlGroupId.DPAD,
            transform = layout.groups[ControlGroupId.DPAD] ?: ControlGroupTransform(0.11f, 0.67f),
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
                hapticEnabled = hapticEnabled,
                onMaskChanged = {
                    dpadBits = it
                    emitCombined()
                }
            )
        }

        // ACTION BUTTONS
        GroupContainer(
            group = ControlGroupId.ACTION_BUTTONS,
            transform = layout.groups[ControlGroupId.ACTION_BUTTONS] ?: ControlGroupTransform(0.89f, 0.67f),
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
                hapticEnabled = hapticEnabled,
                onMaskChanged = {
                    actionBits = it
                    emitCombined()
                }
            )
        }

        // SHOULDER L (hidden on pure 2-button retro consoles)
        if (hasShoulders) {
            GroupContainer(
                group = ControlGroupId.SHOULDER_L,
                transform = layout.groups[ControlGroupId.SHOULDER_L] ?: ControlGroupTransform(0.09f, 0.19f),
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
                        isEditMode = isEditMode,
                        hapticEnabled = hapticEnabled
                    ) { pressed ->
                        shoulderLBits = if (pressed) shoulderLBits or LibretroNativeBridge.BTN_L else shoulderLBits and LibretroNativeBridge.BTN_L.inv()
                        emitCombined()
                    }
                    if (profile == ControllerProfileType.DUAL_ANALOG || profile == ControllerProfileType.WIIU_GAMEPAD || profile == ControllerProfileType.N64_PAD) {
                        TouchPillButton(
                            label = if (profile == ControllerProfileType.N64_PAD) "Z" else "L2",
                            isEditMode = isEditMode,
                            hapticEnabled = hapticEnabled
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
                transform = layout.groups[ControlGroupId.SHOULDER_R] ?: ControlGroupTransform(0.91f, 0.19f),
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
                        isEditMode = isEditMode,
                        hapticEnabled = hapticEnabled
                    ) { pressed ->
                        shoulderRBits = if (pressed) shoulderRBits or LibretroNativeBridge.BTN_R else shoulderRBits and LibretroNativeBridge.BTN_R.inv()
                        emitCombined()
                    }
                    if (profile == ControllerProfileType.DUAL_ANALOG || profile == ControllerProfileType.WIIU_GAMEPAD) {
                        TouchPillButton(
                            label = "R2",
                            isEditMode = isEditMode,
                            hapticEnabled = hapticEnabled
                        ) { pressed ->
                            shoulderRBits = if (pressed) shoulderRBits or LibretroNativeBridge.BTN_R2 else shoulderRBits and LibretroNativeBridge.BTN_R2.inv()
                            emitCombined()
                        }
                    }
                }
            }
        }

        // SYSTEM META (SELECT / START)
        GroupContainer(
            group = ControlGroupId.SYSTEM_META,
            transform = layout.groups[ControlGroupId.SYSTEM_META] ?: ControlGroupTransform(0.50f, 0.94f),
            opacity = layout.opacity,
            widthPx = widthPx,
            heightPx = heightPx,
            isEditMode = isEditMode,
            isSelected = selectedGroup == ControlGroupId.SYSTEM_META,
            onSelect = { selectedGroup = ControlGroupId.SYSTEM_META },
            onDrag = { dx, dy -> moveGroup(ControlGroupId.SYSTEM_META, dx, dy) }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TouchPillButton(
                    label = "SELECT",
                    isEditMode = isEditMode,
                    compact = true,
                    hapticEnabled = hapticEnabled
                ) { pressed ->
                    metaBits = if (pressed) metaBits or LibretroNativeBridge.BTN_SELECT else metaBits and LibretroNativeBridge.BTN_SELECT.inv()
                    emitCombined()
                }
                TouchPillButton(
                    label = "START",
                    isEditMode = isEditMode,
                    compact = true,
                    hapticEnabled = hapticEnabled
                ) { pressed ->
                    metaBits = if (pressed) metaBits or LibretroNativeBridge.BTN_START else metaBits and LibretroNativeBridge.BTN_START.inv()
                    emitCombined()
                }
            }
        }

        // ANALOG STICKS (when applicable)
        if (hasAnalogs) {
            GroupContainer(
                group = ControlGroupId.LEFT_ANALOG,
                transform = layout.groups[ControlGroupId.LEFT_ANALOG] ?: ControlGroupTransform(0.24f, 0.80f),
                opacity = layout.opacity,
                widthPx = widthPx,
                heightPx = heightPx,
                isEditMode = isEditMode,
                isSelected = selectedGroup == ControlGroupId.LEFT_ANALOG,
                onSelect = { selectedGroup = ControlGroupId.LEFT_ANALOG },
                onDrag = { dx, dy -> moveGroup(ControlGroupId.LEFT_ANALOG, dx, dy) }
            ) {
                VirtualThumbstick(
                    label = "L3",
                    isEditMode = isEditMode
                ) { ax, ay ->
                    leftStickX = ax
                    leftStickY = ay
                    emitCombined()
                }
            }
        }
        if (hasRightAnalog) {
            GroupContainer(
                group = ControlGroupId.RIGHT_ANALOG,
                transform = layout.groups[ControlGroupId.RIGHT_ANALOG] ?: ControlGroupTransform(0.76f, 0.80f),
                opacity = layout.opacity,
                widthPx = widthPx,
                heightPx = heightPx,
                isEditMode = isEditMode,
                isSelected = selectedGroup == ControlGroupId.RIGHT_ANALOG,
                onSelect = { selectedGroup = ControlGroupId.RIGHT_ANALOG },
                onDrag = { dx, dy -> moveGroup(ControlGroupId.RIGHT_ANALOG, dx, dy) }
            ) {
                VirtualThumbstick(
                    label = "R3",
                    isEditMode = isEditMode
                ) { ax, ay ->
                    rightStickX = ax
                    rightStickY = ay
                    emitCombined()
                }
            }
        }

        // ClassicBoy Floating Visual Layout Editor
        if (isEditMode) {
            val activeTransform = layout.groups[selectedGroup] ?: ControlGroupTransform(0.5f, 0.5f, 1f)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface.copy(alpha = 0.96f),
                modifier = Modifier
                    .align(if (editorAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .widthIn(max = 560.dp)
                    .border(1.5.dp, palette.primary, RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Editor de Controles ClassicBoy",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primary
                            )
                            Text(
                                text = "Arrastra cualquier bloque · ${selectedGroup.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        TextButton(onClick = { editorAtBottom = !editorAtBottom }) {
                            Text(
                                text = if (editorAtBottom) "Mover arriba" else "Mover abajo",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        visibleGroups.forEach { gid ->
                            FilterChip(
                                selected = selectedGroup == gid,
                                onClick = { selectedGroup = gid },
                                label = { Text(gid.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Escala ${String.format(java.util.Locale.ROOT, "%.2fx", activeTransform.scale)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.width(78.dp)
                        )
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Opacidad ${(layout.opacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.width(78.dp)
                        )
                        Slider(
                            value = layout.opacity,
                            onValueChange = { onUpdateLayout(layout.copy(opacity = it)) },
                            valueRange = 0.15f..1.0f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(onClick = onResetEdit) {
                            Text("Restablecer")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onSaveEdit(layout) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            )
                        ) {
                            Text("Guardar", fontWeight = FontWeight.Bold)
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
    val palette = LocalSuperRetroPalette.current
    var groupSize by remember { mutableStateOf(IntSize.Zero) }
    val highlightColor = if (isSelected) palette.primary else Color.White.copy(alpha = 0.48f)

    Box(
        modifier = Modifier
            .onSizeChanged { groupSize = it }
            .offset {
                val gw = groupSize.width
                val gh = groupSize.height
                val rawX = transform.offsetXFraction * widthPx - gw / 2f
                val rawY = transform.offsetYFraction * heightPx - gh / 2f
                val maxX = (widthPx - gw).roundToInt().coerceAtLeast(0)
                val maxY = (heightPx - gh).roundToInt().coerceAtLeast(0)
                IntOffset(
                    x = rawX.roundToInt().coerceIn(0, maxX),
                    y = rawY.roundToInt().coerceIn(0, maxY)
                )
            }
            .scale(transform.scale)
            .alpha(if (isEditMode) 0.96f else opacity)
            .then(
                if (isEditMode) {
                    Modifier
                        .background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = highlightColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .drawWithContent {
                            drawContent()
                            if (isSelected) {
                                val r = 4.dp.toPx()
                                drawCircle(highlightColor, radius = r, center = Offset(r, r))
                                drawCircle(highlightColor, radius = r, center = Offset(size.width - r, r))
                                drawCircle(highlightColor, radius = r, center = Offset(r, size.height - r))
                                drawCircle(highlightColor, radius = r, center = Offset(size.width - r, size.height - r))
                            }
                        }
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
    hapticEnabled: Boolean,
    onMaskChanged: (Int) -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val haptic = LocalHapticFeedback.current
    val latestHaptic by rememberUpdatedState(hapticEnabled)
    val latestOnMaskChanged by rememberUpdatedState(onMaskChanged)
    var activeMask by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .size(136.dp)
            .clip(CircleShape)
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
                            if (nx < -0.24f) mask = mask or LibretroNativeBridge.BTN_LEFT
                            if (nx > 0.24f) mask = mask or LibretroNativeBridge.BTN_RIGHT
                            if (ny < -0.24f) mask = mask or LibretroNativeBridge.BTN_UP
                            if (ny > 0.24f) mask = mask or LibretroNativeBridge.BTN_DOWN
                            if (mask != activeMask) {
                                if (latestHaptic && (mask and activeMask.inv()) != 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                activeMask = mask
                                latestOnMaskChanged(mask)
                            }
                        }
                        updateFromPos(down.position.x, down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                activeMask = 0
                                latestOnMaskChanged(0)
                                break
                            }
                            updateFromPos(p.position.x, p.position.y)
                            p.consume()
                        }
                    }
                }
            )
    ) {
        val activeColor = palette.primary
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val radius = minOf(w, h) / 2f - 2.dp.toPx()

            // Outer recessed well
            drawCircle(
                color = Color(0xFF0E131B).copy(alpha = 0.62f),
                radius = radius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.20f),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Sculpted cross arms
            val armThick = w * 0.28f
            val armLen = w * 0.78f
            val corner = CornerRadius(8.dp.toPx())
            val crossBrush = Brush.verticalGradient(
                listOf(Color(0xFF2D333E), Color(0xFF1A1F28))
            )
            drawRoundRect(
                brush = crossBrush,
                topLeft = Offset(cx - armThick / 2f, cy - armLen / 2f),
                size = Size(armThick, armLen),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = crossBrush,
                topLeft = Offset(cx - armLen / 2f, cy - armThick / 2f),
                size = Size(armLen, armThick),
                cornerRadius = corner
            )

            // Central concave dimple
            drawCircle(
                color = Color(0xFF11161F),
                radius = armThick * 0.36f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = armThick * 0.36f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )

            // Crisp chevron triangles pointing out
            val triOffset = armLen * 0.33f
            val triHalfW = armThick * 0.22f
            val triDepth = armThick * 0.20f
            val idleChevron = Color.White.copy(alpha = 0.68f)

            // UP
            val upPath = Path().apply {
                moveTo(cx, cy - triOffset - triDepth)
                lineTo(cx - triHalfW, cy - triOffset)
                lineTo(cx + triHalfW, cy - triOffset)
                close()
            }
            drawPath(upPath, if ((activeMask and LibretroNativeBridge.BTN_UP) != 0) activeColor else idleChevron)

            // DOWN
            val downPath = Path().apply {
                moveTo(cx, cy + triOffset + triDepth)
                lineTo(cx - triHalfW, cy + triOffset)
                lineTo(cx + triHalfW, cy + triOffset)
                close()
            }
            drawPath(downPath, if ((activeMask and LibretroNativeBridge.BTN_DOWN) != 0) activeColor else idleChevron)

            // LEFT
            val leftPath = Path().apply {
                moveTo(cx - triOffset - triDepth, cy)
                lineTo(cx - triOffset, cy - triHalfW)
                lineTo(cx - triOffset, cy + triHalfW)
                close()
            }
            drawPath(leftPath, if ((activeMask and LibretroNativeBridge.BTN_LEFT) != 0) activeColor else idleChevron)

            // RIGHT
            val rightPath = Path().apply {
                moveTo(cx + triOffset + triDepth, cy)
                lineTo(cx + triOffset, cy - triHalfW)
                lineTo(cx + triOffset, cy + triHalfW)
                close()
            }
            drawPath(rightPath, if ((activeMask and LibretroNativeBridge.BTN_RIGHT) != 0) activeColor else idleChevron)
        }
    }
}

@Composable
private fun VirtualActionCluster(
    profile: ControllerProfileType,
    isEditMode: Boolean,
    hapticEnabled: Boolean,
    onMaskChanged: (Int) -> Unit
) {
    var pressedBits by remember { mutableIntStateOf(0) }
    val latestOnMaskChanged by rememberUpdatedState(onMaskChanged)
    fun setBit(bit: Int, down: Boolean) {
        pressedBits = if (down) pressedBits or bit else pressedBits and bit.inv()
        latestOnMaskChanged(pressedBits)
    }

    if (profile == ControllerProfileType.SEGA_6BTN) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroRoundButton("X", Color(0xFF64748B), 42.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_X, it) }
                RetroRoundButton("Y", Color(0xFF64748B), 42.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_Y, it) }
                RetroRoundButton("Z", Color(0xFF64748B), 42.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_R, it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroRoundButton("A", Color(0xFF2563EB), 48.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_Y, it) }
                RetroRoundButton("B", Color(0xFFDC2626), 48.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_B, it) }
                RetroRoundButton("C", Color(0xFFF59E0B), 48.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_A, it) }
            }
        }
    } else if (profile == ControllerProfileType.HANDHELD_GBA) {
        // Ergonomic ClassicBoy 2-button slanted cluster (NES / GB / GBC / GBA / SMS / GG)
        Box(modifier = Modifier.size(width = 126.dp, height = 94.dp)) {
            Box(modifier = Modifier.align(Alignment.BottomStart)) {
                RetroRoundButton("B", Color(0xFFF59E0B), 54.dp, isEditMode, hapticEnabled) {
                    setBit(LibretroNativeBridge.BTN_B, it)
                }
            }
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                RetroRoundButton("A", Color(0xFFEF4444), 54.dp, isEditMode, hapticEnabled) {
                    setBit(LibretroNativeBridge.BTN_A, it)
                }
            }
        }
    } else {
        // Classic 4-button diamond (SNES / N64 / PS / DS / 3DS / Wii U)
        Box(modifier = Modifier.size(144.dp)) {
            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                RetroRoundButton("X", Color(0xFF3B82F6), 48.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_X, it) }
            }
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                RetroRoundButton("Y", Color(0xFF22C55E), 48.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_Y, it) }
            }
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                RetroRoundButton("A", Color(0xFFEF4444), 48.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_A, it) }
            }
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                RetroRoundButton("B", Color(0xFFF59E0B), 48.dp, isEditMode, hapticEnabled) { setBit(LibretroNativeBridge.BTN_B, it) }
            }
        }
    }
}

@Composable
private fun RetroRoundButton(
    label: String,
    accent: Color,
    buttonSize: Dp,
    isEditMode: Boolean,
    hapticEnabled: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val latestHaptic by rememberUpdatedState(hapticEnabled)
    val latestOnPressChanged by rememberUpdatedState(onPressChanged)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (pressed) 0.90f else 1f, label = "btnScale")

    Box(
        modifier = Modifier
            .size(buttonSize)
            .scale(scale)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    if (pressed) {
                        listOf(accent, accent.copy(alpha = 0.85f))
                    } else {
                        listOf(accent.copy(alpha = 0.72f), accent.copy(alpha = 0.40f))
                    }
                )
            )
            .border(
                width = if (pressed) 2.5.dp else 1.5.dp,
                color = if (pressed) Color.White else Color.White.copy(alpha = 0.55f),
                shape = CircleShape
            )
            .then(
                if (isEditMode) Modifier else Modifier.pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        if (latestHaptic) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnPressChanged(true)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                pressed = false
                                latestOnPressChanged(false)
                                break
                            }
                            p.consume()
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (buttonSize >= 52.dp) 17.sp else 15.sp
        )
    }
}

@Composable
private fun TouchPillButton(
    label: String,
    isEditMode: Boolean,
    compact: Boolean = false,
    hapticEnabled: Boolean = true,
    onPressChanged: (Boolean) -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val haptic = LocalHapticFeedback.current
    val latestHaptic by rememberUpdatedState(hapticEnabled)
    val latestOnPressChanged by rememberUpdatedState(onPressChanged)
    var pressed by remember { mutableStateOf(false) }

    val width = if (compact) 62.dp else 66.dp
    val height = if (compact) 25.dp else 34.dp
    val shape = RoundedCornerShape(if (compact) 13.dp else 14.dp)

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (pressed) {
                        listOf(palette.primary, palette.primary.copy(alpha = 0.85f))
                    } else {
                        listOf(Color(0xFF21262E).copy(alpha = 0.86f), Color(0xFF12161E).copy(alpha = 0.86f))
                    }
                )
            )
            .border(
                width = 1.dp,
                color = if (pressed) Color.White else Color.White.copy(alpha = 0.38f),
                shape = shape
            )
            .then(
                if (isEditMode) Modifier else Modifier.pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        if (latestHaptic) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnPressChanged(true)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                pressed = false
                                latestOnPressChanged(false)
                                break
                            }
                            p.consume()
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (pressed) palette.onPrimary else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 10.sp else 11.5.sp
        )
    }
}

@Composable
private fun VirtualThumbstick(
    label: String,
    isEditMode: Boolean,
    onAxisChanged: (Int, Int) -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val latestOnAxisChanged by rememberUpdatedState(onAxisChanged)
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(Color(0xFF0E131B).copy(alpha = 0.68f))
            .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .then(
                if (isEditMode) Modifier else Modifier.pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val radius = (size.width / 2f).coerceAtLeast(1f)
                        val maxTravel = radius * 0.52f
                        fun update(x: Float, y: Float) {
                            val dx = x - radius
                            val dy = y - radius
                            val dist = hypot(dx, dy)
                            val clamped = if (dist > maxTravel) maxTravel / dist else 1f
                            val cx = dx * clamped
                            val cy = dy * clamped
                            knobX = cx
                            knobY = cy
                            val nx = (cx / maxTravel).coerceIn(-1f, 1f)
                            val ny = (cy / maxTravel).coerceIn(-1f, 1f)
                            latestOnAxisChanged(
                                (nx * 32767f).roundToInt(),
                                (ny * 32767f).roundToInt()
                            )
                        }
                        update(down.position.x, down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) {
                                knobX = 0f
                                knobY = 0f
                                latestOnAxisChanged(0, 0)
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
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF2D333E), Color(0xFF161B22))
                    )
                )
                .border(1.5.dp, palette.primary.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
