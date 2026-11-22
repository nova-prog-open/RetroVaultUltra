package com.superretro.ultra.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.superretro.ultra.domain.model.AppPreferences
import com.superretro.ultra.domain.model.AspectRatioMode
import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.ControlOrientation
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.domain.model.TouchControlLayout
import com.superretro.ultra.domain.model.VideoFilterMode
import com.superretro.ultra.engine.EmulationRunner
import com.superretro.ultra.engine.EmulationStatus
import com.superretro.ultra.engine.LibretroNativeBridge
import com.superretro.ultra.netplay.NetplayTelemetry
import com.superretro.ultra.ui.cheats.AddManualCheatDialog
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import kotlinx.coroutines.delay

@Composable
fun EmulatorPlayerScreen(
    rom: GameRom,
    cheats: List<CheatEntry>,
    emulationStatus: EmulationStatus,
    netplayTelemetry: NetplayTelemetry,
    preferences: AppPreferences,
    runner: EmulationRunner,
    loadTouchLayout: (String, ControlOrientation) -> TouchControlLayout,
    saveTouchLayout: (TouchControlLayout) -> Unit,
    onAutoFetchCheats: (GameRom) -> Unit,
    onToggleCheat: (CheatEntry, Boolean) -> Unit,
    onAddManualCheat: (GameRom, String, String) -> Unit,
    onChangeFilter: (VideoFilterMode) -> Unit,
    onChangeAspect: (AspectRatioMode) -> Unit,
    onHostLan: (GameRom) -> Unit,
    onExitGame: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val configuration = LocalConfiguration.current
    val orientation = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        ControlOrientation.LANDSCAPE
    } else {
        ControlOrientation.PORTRAIT
    }

    var touchLayout by remember(rom.console.id, orientation) {
        mutableStateOf(loadTouchLayout(rom.console.id, orientation))
    }
    var showPauseMenu by remember { mutableStateOf(false) }
    var isEditingControls by remember { mutableStateOf(false) }
    var showManualCheatDialog by remember { mutableStateOf(false) }

    var touchMask by remember { mutableIntStateOf(0) }
    var gamepadMask by remember { mutableIntStateOf(0) }
    var touchAxes by remember { mutableStateOf(intArrayOf(0, 0, 0, 0)) }
    var gamepadAxes by remember { mutableStateOf(intArrayOf(0, 0, 0, 0)) }
    var physicalControllerActive by remember { mutableStateOf(hasPhysicalGameController()) }
    val touchScreenActive by rememberUpdatedState(
        (rom.console == ConsoleSystem.NDS ||
            rom.console == ConsoleSystem.N3DS ||
            rom.console == ConsoleSystem.WII_U) &&
            !isEditingControls &&
            !showPauseMenu
    )
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current

    DisposableEffect(view) {
        var ctx = view.context
        while (ctx is ContextWrapper && ctx !is Activity) {
            ctx = ctx.baseContext
        }
        val window = (ctx as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(view.context) {
        val inputManager = view.context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                physicalControllerActive = hasPhysicalGameController()
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                physicalControllerActive = hasPhysicalGameController()
                if (!physicalControllerActive) {
                    gamepadMask = 0
                    gamepadAxes = intArrayOf(0, 0, 0, 0)
                }
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                physicalControllerActive = hasPhysicalGameController()
            }
        }
        inputManager.registerInputDeviceListener(listener, null)
        onDispose { inputManager.unregisterInputDeviceListener(listener) }
    }

    fun pushMergedInput() {
        val axes = if (physicalControllerActive) gamepadAxes else touchAxes
        runner.updateLocalInput(
            buttonMask = touchMask or gamepadMask,
            lx = axes[0],
            ly = axes[1],
            rx = axes[2],
            ry = axes[3]
        )
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(emulationStatus.toastMessage) {
        if (emulationStatus.toastMessage != null) {
            delay(2400)
            runner.clearToast()
        }
    }

    BackHandler {
        if (isEditingControls) {
            isEditingControls = false
        } else {
            val next = !showPauseMenu
            showPauseMenu = next
            runner.setPaused(next)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { composeKeyEvent ->
                val native = composeKeyEvent.nativeKeyEvent
                val bit = mapAndroidKeyToLibretroBit(native.keyCode)
                if (bit != 0) {
                    if (native.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
                        native.isFromSource(InputDevice.SOURCE_JOYSTICK)
                    ) {
                        physicalControllerActive = true
                    }
                    gamepadMask = when (native.action) {
                        KeyEvent.ACTION_DOWN -> gamepadMask or bit
                        KeyEvent.ACTION_UP -> gamepadMask and bit.inv()
                        else -> gamepadMask
                    }
                    pushMergedInput()
                    true
                } else {
                    false
                }
            }
    ) {
        // Native Video SurfaceView
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    setOnGenericMotionListener { _, event ->
                        if (event.action == MotionEvent.ACTION_MOVE &&
                            event.isFromSource(InputDevice.SOURCE_JOYSTICK)
                        ) {
                            physicalControllerActive = true
                            val axX = axisToInt16(event.getAxisValue(MotionEvent.AXIS_X))
                            val axY = axisToInt16(event.getAxisValue(MotionEvent.AXIS_Y))
                            val rawRx = event.getAxisValue(MotionEvent.AXIS_Z).takeUnless { it == 0f }
                                ?: event.getAxisValue(MotionEvent.AXIS_RX)
                            val rawRy = event.getAxisValue(MotionEvent.AXIS_RZ).takeUnless { it == 0f }
                                ?: event.getAxisValue(MotionEvent.AXIS_RY)
                            val axRx = axisToInt16(rawRx)
                            val axRy = axisToInt16(rawRy)
                            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
                            val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
                            var hatMask = gamepadMask and (
                                LibretroNativeBridge.BTN_LEFT or LibretroNativeBridge.BTN_RIGHT or
                                    LibretroNativeBridge.BTN_UP or LibretroNativeBridge.BTN_DOWN
                                ).inv()
                            if (hatX < -0.5f) hatMask = hatMask or LibretroNativeBridge.BTN_LEFT
                            if (hatX > 0.5f) hatMask = hatMask or LibretroNativeBridge.BTN_RIGHT
                            if (hatY < -0.5f) hatMask = hatMask or LibretroNativeBridge.BTN_UP
                            if (hatY > 0.5f) hatMask = hatMask or LibretroNativeBridge.BTN_DOWN
                            gamepadMask = hatMask
                            gamepadAxes = intArrayOf(axX, axY, axRx, axRy)
                            pushMergedInput()
                            true
                        } else {
                            false
                        }
                    }
                    setOnTouchListener { v, event ->
                        if (!touchScreenActive) {
                            runner.updatePointer(false, 0f, 0f)
                            return@setOnTouchListener false
                        }
                        if (v.width <= 0 || v.height <= 0) return@setOnTouchListener false
                        val nx = (event.x / v.width.toFloat()).coerceIn(0f, 1f)
                        val ny = (event.y / v.height.toFloat()).coerceIn(0f, 1f)
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                                runner.updatePointer(true, nx, ny)
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                runner.updatePointer(false, nx, ny)
                                true
                            }
                            else -> false
                        }
                    }
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            runner.attachSurface(holder.surface)
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            runner.attachSurface(holder.surface)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            runner.attachSurface(null)
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Customizable Multi-Touch Controls
        if (!physicalControllerActive || isEditingControls) {
            TouchControlsOverlay(
                profile = rom.console.controllerProfile,
                layout = touchLayout,
                isEditMode = isEditingControls,
                onUpdateLayout = { touchLayout = it },
                onSaveEdit = { saved ->
                    saveTouchLayout(saved)
                    isEditingControls = false
                    runner.setPaused(false)
                },
                onResetEdit = {
                    touchLayout = TouchControlLayout(
                        consoleId = rom.console.id,
                        orientation = orientation
                    )
                },
                onInputChanged = { mask, lx, ly, rx, ry ->
                    touchMask = mask
                    touchAxes = intArrayOf(lx, ly, rx, ry)
                    pushMergedInput()
                }
            )
        }

        // Top HUD Strip
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 12.dp, start = 14.dp, end = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (preferences.showHudTelemetry) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.62f)
                ) {
                    val activeCheatsCount = cheats.count { it.enabled }
                    val netStr = if (netplayTelemetry.connected) {
                        " • LAN ${netplayTelemetry.pingMs}ms"
                    } else ""
                    Text(
                        text = "${rom.console.shortTag} • ${emulationStatus.currentFps} FPS • Cheats $activeCheatsCount$netStr",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { runner.toggleFastForward() },
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (emulationStatus.fastForward) palette.tertiary else Color.Black.copy(alpha = 0.65f),
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Icon(
                        Icons.Rounded.FastForward,
                        contentDescription = "Avance rápido",
                        tint = if (emulationStatus.fastForward) Color.Black else Color.White
                    )
                }
                IconButton(
                    onClick = {
                        showPauseMenu = true
                        runner.setPaused(true)
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(palette.primary.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = "Pausa", tint = Color.White)
                }
            }
        }

        // Toast Feedback
        emulationStatus.toastMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .border(1.dp, palette.tertiary, RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.tertiary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (showPauseMenu) {
        PauseSuperRetroDialog(
            rom = rom,
            cheats = cheats,
            preferences = preferences,
            onResume = {
                showPauseMenu = false
                runner.setPaused(false)
            },
            onSaveSlot = { runner.saveStateSlot(it) },
            onLoadSlot = {
                runner.loadStateSlot(it)
                showPauseMenu = false
                runner.setPaused(false)
            },
            onAutoFetchCheats = { onAutoFetchCheats(rom) },
            onToggleCheat = onToggleCheat,
            onOpenManualCheat = { showManualCheatDialog = true },
            onOpenTouchEditor = {
                showPauseMenu = false
                isEditingControls = true
                runner.setPaused(true)
            },
            onChangeFilter = onChangeFilter,
            onChangeAspect = onChangeAspect,
            onResetCore = {
                runner.resetGame()
                showPauseMenu = false
                runner.setPaused(false)
            },
            onHostLan = { onHostLan(rom) },
            onExit = {
                showPauseMenu = false
                onExitGame()
            }
        )
    }

    if (showManualCheatDialog) {
        AddManualCheatDialog(
            rom = rom,
            onDismiss = { showManualCheatDialog = false },
            onSave = { desc, code ->
                onAddManualCheat(rom, desc, code)
                showManualCheatDialog = false
            }
        )
    }
}

@Composable
private fun PauseSuperRetroDialog(
    rom: GameRom,
    cheats: List<CheatEntry>,
    preferences: AppPreferences,
    onResume: () -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onAutoFetchCheats: () -> Unit,
    onToggleCheat: (CheatEntry, Boolean) -> Unit,
    onOpenManualCheat: () -> Unit,
    onOpenTouchEditor: () -> Unit,
    onChangeFilter: (VideoFilterMode) -> Unit,
    onChangeAspect: (AspectRatioMode) -> Unit,
    onResetCore: () -> Unit,
    onHostLan: () -> Unit,
    onExit: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    var selectedSlot by remember { mutableIntStateOf(1) }

    Dialog(onDismissRequest = onResume) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .border(1.5.dp, palette.primary, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("MENÚ RETROVAULT", style = MaterialTheme.typography.titleLarge, color = palette.tertiary)
                        Text("${rom.cleanTitle} (${rom.console.shortTag})", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                    Button(onClick = onResume, colors = ButtonDefaults.buttonColors(containerColor = palette.primary)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reanudar")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Savestates 1..6
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surfaceElevated, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Savestates Rápidos (Slots 1–6)", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..6).forEach { slot ->
                                    FilterChip(
                                        selected = selectedSlot == slot,
                                        onClick = { selectedSlot = slot },
                                        label = { Text("Slot $slot") }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onSaveSlot(selectedSlot) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Guardar #$selectedSlot")
                                }
                                OutlinedButton(onClick = { onLoadSlot(selectedSlot) }, modifier = Modifier.weight(1f)) {
                                    Text("Cargar #$selectedSlot")
                                }
                            }
                        }
                    }

                    // Controls & Video
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surfaceElevated, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Filtro de Video & Aspecto", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VideoFilterMode.entries.forEach { f ->
                                    FilterChip(
                                        selected = preferences.videoFilter == f,
                                        onClick = { onChangeFilter(f) },
                                        label = { Text(f.label) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AspectRatioMode.entries.forEach { a ->
                                    FilterChip(
                                        selected = preferences.aspectMode == a,
                                        onClick = { onChangeAspect(a) },
                                        label = { Text(a.label) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onOpenTouchEditor, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Editar Controles")
                                }
                                OutlinedButton(onClick = onHostLan, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Abrir LAN P2")
                                }
                            }
                        }
                    }

                    // Live Cheats Section
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surfaceElevated, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Cheats en Vivo (${cheats.size})", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = onOpenManualCheat) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text("Manual")
                                    }
                                    Button(
                                        onClick = onAutoFetchCheats,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.primary
                                        )
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "Auto-Cheats",
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(cheats, key = { it.id }) { cheat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cheat.description, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                Text(cheat.code, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                            Switch(
                                checked = cheat.enabled,
                                onCheckedChange = { onToggleCheat(cheat, it) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onResetCore) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reiniciar")
                    }
                    Button(
                        onClick = onExit,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Salir a Biblioteca")
                    }
                }
            }
        }
    }
}

private fun mapAndroidKeyToLibretroBit(keyCode: Int): Int = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP -> LibretroNativeBridge.BTN_UP
    KeyEvent.KEYCODE_DPAD_DOWN -> LibretroNativeBridge.BTN_DOWN
    KeyEvent.KEYCODE_DPAD_LEFT -> LibretroNativeBridge.BTN_LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> LibretroNativeBridge.BTN_RIGHT
    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z -> LibretroNativeBridge.BTN_B
    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> LibretroNativeBridge.BTN_A
    KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_A -> LibretroNativeBridge.BTN_Y
    KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_S -> LibretroNativeBridge.BTN_X
    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> LibretroNativeBridge.BTN_L
    KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E -> LibretroNativeBridge.BTN_R
    KeyEvent.KEYCODE_BUTTON_L2 -> LibretroNativeBridge.BTN_L2
    KeyEvent.KEYCODE_BUTTON_R2 -> LibretroNativeBridge.BTN_R2
    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> LibretroNativeBridge.BTN_START
    KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_DEL -> LibretroNativeBridge.BTN_SELECT
    else -> 0
}

private fun hasPhysicalGameController(): Boolean = InputDevice.getDeviceIds().any { deviceId ->
    val sources = InputDevice.getDevice(deviceId)?.sources ?: 0
    (sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) ||
        (sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK)
}

private fun axisToInt16(raw: Float): Int {
    val value = if (kotlin.math.abs(raw) < 0.12f) 0f else raw.coerceIn(-1f, 1f)
    return (value * 32767f).toInt()
}
