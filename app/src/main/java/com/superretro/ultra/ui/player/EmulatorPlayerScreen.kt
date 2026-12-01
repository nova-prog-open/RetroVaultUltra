package com.superretro.ultra.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import com.superretro.ultra.engine.SaveSlotInfo
import com.superretro.ultra.netplay.NetplayTelemetry
import com.superretro.ultra.ui.cheats.AddManualCheatDialog
import com.superretro.ultra.ui.components.ConsoleArtBadge
import com.superretro.ultra.ui.components.StatusPill
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PauseOverlayTab(val label: String) {
    STATES("Estados"),
    VIDEO("Video"),
    CHEATS("Cheats"),
    CONTROLS("Controles")
}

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
    val scope = rememberCoroutineScope()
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
    var activeQuickSlot by remember { mutableIntStateOf(1) }
    var hudExpanded by remember { mutableStateOf(true) }
    var saveSlotsVersion by remember { mutableIntStateOf(0) }
    var surfaceViewRef by remember { mutableStateOf<SurfaceView?>(null) }

    val saveSlots = remember(rom.id, saveSlotsVersion, showPauseMenu) {
        runner.listSaveSlots(rom)
    }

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

    fun saveSlotWithThumbnail(slot: Int) {
        activeQuickSlot = slot
        captureSurfaceThumbnail(surfaceViewRef) { pngBytes ->
            scope.launch(Dispatchers.IO) {
                runner.saveSlotThumbnail(rom, slot, pngBytes)
                withContext(Dispatchers.Main) {
                    saveSlotsVersion++
                }
            }
        }
        runner.saveStateSlot(slot)
        saveSlotsVersion++
    }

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
            runner.setPaused(false)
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
                    surfaceViewRef = this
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

        // ClassicBoy Virtual Multi-Touch Controls
        if (!physicalControllerActive || isEditingControls) {
            TouchControlsOverlay(
                console = rom.console,
                profile = rom.console.controllerProfile,
                layout = touchLayout,
                hapticEnabled = preferences.hapticFeedback,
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

        // Unobtrusive Top-Center Translucent ClassicBoy Quick Bar
        if (!isEditingControls && !showPauseMenu) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0D1117).copy(alpha = 0.64f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            ) {
                if (hudExpanded) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (preferences.showHudTelemetry) {
                            val fpsLabel = if (netplayTelemetry.connected) {
                                "${emulationStatus.currentFps} FPS · ${netplayTelemetry.pingMs}ms"
                            } else {
                                "${emulationStatus.currentFps} FPS"
                            }
                            Text(
                                text = fpsLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }

                        IconButton(
                            onClick = { saveSlotWithThumbnail(activeQuickSlot) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = "Guardar rápido #$activeQuickSlot",
                                tint = palette.tertiary,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        IconButton(
                            onClick = { runner.loadStateSlot(activeQuickSlot) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = "Cargar rápido #$activeQuickSlot",
                                tint = palette.secondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        IconButton(
                            onClick = { runner.toggleFastForward() },
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    if (emulationStatus.fastForward) palette.primary else Color.Transparent,
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "Avance rápido",
                                tint = if (emulationStatus.fastForward) palette.onPrimary else Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                showPauseMenu = true
                                runner.setPaused(true)
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .background(palette.primary, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Menú de pausa",
                                tint = palette.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { hudExpanded = false },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Minimizar barra",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                showPauseMenu = true
                                runner.setPaused(true)
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .background(palette.primary, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Menú de pausa",
                                tint = palette.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { hudExpanded = true },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Expandir barra",
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Toast Feedback
        emulationStatus.toastMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface.copy(alpha = 0.94f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .border(1.dp, palette.primary, RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Full-Width Translucent ClassicBoy Pause Overlay
        if (showPauseMenu) {
            PauseClassicBoyOverlay(
                rom = rom,
                cheats = cheats,
                saveSlots = saveSlots,
                activeQuickSlot = activeQuickSlot,
                emulationStatus = emulationStatus,
                netplayTelemetry = netplayTelemetry,
                physicalControllerActive = physicalControllerActive,
                preferences = preferences,
                onSelectQuickSlot = { activeQuickSlot = it },
                onResume = {
                    showPauseMenu = false
                    runner.setPaused(false)
                },
                onSaveSlot = { saveSlotWithThumbnail(it) },
                onLoadSlot = {
                    if (runner.loadStateSlot(it)) {
                        showPauseMenu = false
                        runner.setPaused(false)
                    }
                },
                onDeleteSlot = {
                    runner.deleteSaveSlot(it)
                    saveSlotsVersion++
                },
                onToggleFastForward = { runner.toggleFastForward() },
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
private fun PauseClassicBoyOverlay(
    rom: GameRom,
    cheats: List<CheatEntry>,
    saveSlots: List<SaveSlotInfo>,
    activeQuickSlot: Int,
    emulationStatus: EmulationStatus,
    netplayTelemetry: NetplayTelemetry,
    physicalControllerActive: Boolean,
    preferences: AppPreferences,
    onSelectQuickSlot: (Int) -> Unit,
    onResume: () -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onToggleFastForward: () -> Unit,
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
    var activeTab by remember { mutableStateOf(PauseOverlayTab.STATES) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(enabled = false, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.surface.copy(alpha = 0.97f),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 680.dp)
                .heightIn(max = 600.dp)
                .border(1.5.dp, palette.primary.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ConsoleArtBadge(console = rom.console, size = 42.dp)
                        Column {
                            Text(
                                text = rom.cleanTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${rom.console.displayName} · ${emulationStatus.coreMetaSummary.ifBlank { "En pausa" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reanudar", fontWeight = FontWeight.Bold)
                    }
                }

                // ClassicBoy Quick Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PauseQuickActionChip(
                        icon = Icons.Rounded.Save,
                        label = "Guardar #$activeQuickSlot",
                        tint = palette.tertiary,
                        onClick = { onSaveSlot(activeQuickSlot) }
                    )
                    PauseQuickActionChip(
                        icon = Icons.Rounded.Restore,
                        label = "Cargar #$activeQuickSlot",
                        tint = palette.secondary,
                        onClick = { onLoadSlot(activeQuickSlot) }
                    )
                    PauseQuickActionChip(
                        icon = Icons.Rounded.FastForward,
                        label = if (emulationStatus.fastForward) "2x Activo" else "Avance 2x",
                        tint = palette.primary,
                        highlighted = emulationStatus.fastForward,
                        onClick = onToggleFastForward
                    )
                    PauseQuickActionChip(
                        icon = Icons.Rounded.Tune,
                        label = "Mandos",
                        tint = Color(0xFFC084FC),
                        onClick = onOpenTouchEditor
                    )
                    PauseQuickActionChip(
                        icon = Icons.Rounded.RestartAlt,
                        label = "Reiniciar",
                        tint = palette.textPrimary,
                        onClick = onResetCore
                    )
                    PauseQuickActionChip(
                        icon = Icons.AutoMirrored.Rounded.ExitToApp,
                        label = "Salir",
                        tint = Color(0xFFF87171),
                        onClick = onExit
                    )
                }

                // Segmented Tab Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.background, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PauseOverlayTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        val tabLabel = if (tab == PauseOverlayTab.CHEATS && cheats.isNotEmpty()) {
                            "${tab.label} (${cheats.size})"
                        } else {
                            tab.label
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) palette.primary else Color.Transparent)
                                .clickable { activeTab = tab }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.onPrimary else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Tab Body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    when (activeTab) {
                        PauseOverlayTab.STATES -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val cols = if (maxWidth >= 560.dp) 3 else 2
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(cols),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.heightIn(max = 360.dp)
                                ) {
                                    items(saveSlots, key = { it.slot }) { slotInfo ->
                                        SaveSlotCard(
                                            slotInfo = slotInfo,
                                            isQuickSlot = slotInfo.slot == activeQuickSlot,
                                            onSelectQuick = { onSelectQuickSlot(slotInfo.slot) },
                                            onSave = { onSaveSlot(slotInfo.slot) },
                                            onLoad = { onLoadSlot(slotInfo.slot) },
                                            onDelete = { onDeleteSlot(slotInfo.slot) }
                                        )
                                    }
                                }
                            }
                        }

                        PauseOverlayTab.VIDEO -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.surfaceElevated, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Filtro CRT y Renderizado",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VideoFilterMode.entries.forEach { f ->
                                        FilterChip(
                                            selected = preferences.videoFilter == f,
                                            onClick = { onChangeFilter(f) },
                                            label = { Text(f.label) }
                                        )
                                    }
                                }

                                HorizontalDivider(color = palette.outline)

                                Text(
                                    text = "Relación de Aspecto",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AspectRatioMode.entries.forEach { a ->
                                        FilterChip(
                                            selected = preferences.aspectMode == a,
                                            onClick = { onChangeAspect(a) },
                                            label = { Text(a.label) }
                                        )
                                    }
                                }
                            }
                        }

                        PauseOverlayTab.CHEATS -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onAutoFetchCheats,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.primary,
                                            contentColor = palette.onPrimary
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Auto-Cheats", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(onClick = onOpenManualCheat) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Manual")
                                    }
                                }

                                if (cheats.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.surfaceElevated,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "No hay cheats cargados aún. Toca 'Auto-Cheats' para buscar en Libretro DB o agrega uno manual.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.heightIn(max = 300.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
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
                                                    Text(
                                                        text = cheat.description,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = palette.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = cheat.code.lines().firstOrNull().orEmpty(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Switch(
                                                    checked = cheat.enabled,
                                                    onCheckedChange = { onToggleCheat(cheat, it) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        PauseOverlayTab.CONTROLS -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.surfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (physicalControllerActive) Icons.Rounded.Gamepad else Icons.Rounded.SportsEsports,
                                            contentDescription = null,
                                            tint = if (physicalControllerActive) palette.tertiary else palette.primary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (physicalControllerActive) "Gamepad físico activo" else "Controles táctiles ClassicBoy activos",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = "Perfil: ${rom.console.controllerProfile.label}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = onOpenTouchEditor,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary,
                                        contentColor = palette.onPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Abrir Editor Visual de Controles", fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = onHostLan,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (netplayTelemetry.connected) {
                                            "LAN Conectado (${netplayTelemetry.pingMs} ms)"
                                        } else {
                                            "Abrir Sala LAN Jugador 2"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseQuickActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(82.dp)
            .clip(shape)
            .background(if (highlighted) tint.copy(alpha = 0.22f) else palette.surfaceElevated)
            .border(
                width = 1.dp,
                color = if (highlighted) tint else palette.outline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SaveSlotCard(
    slotInfo: SaveSlotInfo,
    isQuickSlot: Boolean,
    onSelectQuick: () -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalSuperRetroPalette.current
    val thumb by produceState<ImageBitmap?>(initialValue = null, slotInfo.thumbnailPath, slotInfo.lastModifiedMs) {
        value = slotInfo.thumbnailPath?.let { path ->
            withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(path)?.asImageBitmap()
            }
        }
    }
    val timeText = remember(slotInfo.exists, slotInfo.lastModifiedMs) {
        if (!slotInfo.exists) {
            "Vacío"
        } else {
            val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
            val kb = (slotInfo.sizeBytes / 1024L).coerceAtLeast(1L)
            "${fmt.format(Date(slotInfo.lastModifiedMs))} · ${kb}KB"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated)
            .border(
                width = if (isQuickSlot) 1.5.dp else 1.dp,
                color = if (isQuickSlot) palette.primary else palette.outline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onSelectQuick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.background),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!,
                    contentDescription = "Slot ${slotInfo.slot}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    tint = palette.textSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(24.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
            ) {
                Text(
                    text = "Slot ${slotInfo.slot}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            if (isQuickSlot) {
                StatusPill(
                    text = "Rápido",
                    tint = palette.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = if (slotInfo.exists) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (slotInfo.exists) {
                IconButton(onClick = onDelete, modifier = Modifier.size(22.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar Slot ${slotInfo.slot}",
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                contentPadding = PaddingValues(vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).height(32.dp)
            ) {
                Text("Guardar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onLoad,
                enabled = slotInfo.exists,
                contentPadding = PaddingValues(vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).height(32.dp)
            ) {
                Text("Cargar", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun captureSurfaceThumbnail(
    surfaceView: SurfaceView?,
    onCaptured: (ByteArray) -> Unit
) {
    val sv = surfaceView ?: return
    if (sv.width <= 0 || sv.height <= 0 || !sv.holder.surface.isValid) return
    runCatching {
        val targetWidth = sv.width.coerceAtMost(320).coerceAtLeast(1)
        val targetHeight = ((sv.height.toFloat() / sv.width.toFloat()) * targetWidth)
            .toInt()
            .coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        PixelCopy.request(
            sv,
            bitmap,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    val out = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.PNG, 85, out)
                    bitmap.recycle()
                    onCaptured(out.toByteArray())
                } else {
                    bitmap.recycle()
                }
            },
            Handler(Looper.getMainLooper())
        )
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
