package com.superretro.ultra.ui.navigation

import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.superretro.ultra.BuildConfig
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.CoreAvailability
import com.superretro.ultra.domain.model.RetroThemePreset
import com.superretro.ultra.ui.SuperRetroViewModel
import com.superretro.ultra.ui.cheats.CheatsHubScreen
import com.superretro.ultra.ui.cores.CoresCatalogScreen
import com.superretro.ultra.ui.donate.DonationDialog
import com.superretro.ultra.ui.home.HomeScreen
import com.superretro.ultra.ui.library.LibraryScreen
import com.superretro.ultra.ui.multiplayer.MultiplayerScreen
import com.superretro.ultra.ui.player.EmulatorPlayerScreen
import com.superretro.ultra.ui.settings.CustomizeScreen
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import com.superretro.ultra.ui.theme.SuperRetroTheme
import kotlinx.coroutines.launch

enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home),
    LIBRARY("Juegos", Icons.Rounded.SportsEsports),
    CORES("Consolas", Icons.Rounded.Memory),
    CHEATS("Cheats", Icons.Rounded.AutoAwesome),
    MULTIPLAYER("Red LAN", Icons.Rounded.Wifi),
    CUSTOMIZE("Ajustes", Icons.Rounded.Tune)
}

private val BOTTOM_BAR_TABS = listOf(
    AppTab.HOME,
    AppTab.LIBRARY,
    AppTab.CORES,
    AppTab.CUSTOMIZE
)

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun SuperRetroAppShell(viewModel: SuperRetroViewModel) {
    val preferences by viewModel.preferences.collectAsState()
    val roms by viewModel.roms.collectAsState()
    val activeRom by viewModel.activeRom.collectAsState()
    val activeRomCheats by viewModel.activeRomCheats.collectAsState()
    val allCheats by viewModel.allCheats.collectAsState()
    val cores by viewModel.cores.collectAsState()
    val donationStatus by viewModel.donationStatus.collectAsState()
    val emulationStatus by viewModel.emulationStatus.collectAsState()
    val netplayTelemetry by viewModel.netplayTelemetry.collectAsState()
    val discoveredRooms by viewModel.discoveredRooms.collectAsState()
    val isScanningLan by viewModel.isScanningLan.collectAsState()
    val showDonationDialog by viewModel.showDonationDialog.collectAsState()
    val bannerMessage by viewModel.bannerMessage.collectAsState()
    val isFetchingCheats by viewModel.isFetchingCheats.collectAsState()
    val isScanningLibrary by viewModel.isScanningLibrary.collectAsState()
    val isLaunchingRom by viewModel.isLaunchingRom.collectAsState()
    val scanProgressCount by viewModel.scanProgressCount.collectAsState()
    val installedBios by viewModel.installedBios.collectAsState()
    val installedCoreIds by viewModel.installedCoreIds.collectAsState()
    val coreDownloads by viewModel.coreDownloads.collectAsState()
    val isBatchDownloadingCores by viewModel.isBatchDownloadingCores.collectAsState()
    val hasDolphinSys by viewModel.hasDolphinSys.collectAsState()
    val isDownloadingDolphinSys by viewModel.isDownloadingDolphinSys.collectAsState()
    val hasOfflineCheatPack by viewModel.hasOfflineCheatPack.collectAsState()
    val isDownloadingCheatPack by viewModel.isDownloadingCheatPack.collectAsState()
    val cheatPackProgress by viewModel.cheatPackProgress.collectAsState()
    val boxArtPaths by viewModel.boxArtPaths.collectAsState()
    val isFetchingBoxArt by viewModel.isFetchingBoxArt.collectAsState()
    val boxArtProgress by viewModel.boxArtProgress.collectAsState()

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var librarySelectedConsole by remember { mutableStateOf<ConsoleSystem?>(null) }
    var libraryFocusSearch by remember { mutableStateOf(false) }
    var coresInitialConsole by remember { mutableStateOf<ConsoleSystem?>(null) }
    var cheatSelectedRomId by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val combinedBanner = bannerMessage ?: donationStatus.lastMessage

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.scanSafFolder(uri)
    }

    LaunchedEffect(combinedBanner) {
        if (!combinedBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(combinedBanner)
            viewModel.clearBanner()
        }
    }

    val themePreset = RetroThemePreset.fromId(preferences.themeId)

    val readyCoresCount = remember(cores) {
        cores.count {
            it.availability == CoreAvailability.EMBEDDED_READY ||
                it.availability == CoreAvailability.DOWNLOADED_READY ||
                it.availability == CoreAvailability.CORE_PACK_INSTALLED ||
                it.availability == CoreAvailability.IMPORTED_EXTERNAL
        }
    }

    SuperRetroTheme(preset = themePreset) {
        val palette = LocalSuperRetroPalette.current
        val playingRom = activeRom

        if (playingRom != null) {
            EmulatorPlayerScreen(
                rom = playingRom,
                cheats = activeRomCheats,
                emulationStatus = emulationStatus,
                netplayTelemetry = netplayTelemetry,
                preferences = preferences,
                runner = viewModel.emulationRunner,
                loadTouchLayout = viewModel::loadTouchLayout,
                saveTouchLayout = viewModel::saveTouchLayout,
                onAutoFetchCheats = viewModel::requestAutoFetchCheats,
                onToggleCheat = viewModel::toggleCheat,
                onAddManualCheat = viewModel::addManualCheat,
                onChangeFilter = viewModel::setVideoFilter,
                onChangeAspect = viewModel::setAspectMode,
                onHostLan = { viewModel.hostLanGame(it, launchImmediately = false) },
                onExitGame = viewModel::exitGame
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
            ) {
                val usePermanentSidebar = maxWidth >= 840.dp

                val openDrawerMenu: (() -> Unit)? = if (!usePermanentSidebar) {
                    { scope.launch { drawerState.open() } }
                } else {
                    null
                }

                @Composable
                fun renderScreenContent() {
                    when (currentTab) {
                        AppTab.HOME -> HomeScreen(
                            roms = roms,
                            cores = cores,
                            boxArtPaths = boxArtPaths,
                            isScanning = isScanningLibrary,
                            scanProgressCount = scanProgressCount,
                            decodeBoxArt = viewModel.boxArtRepo::decodeCachedBitmap,
                            onRequestBoxArt = viewModel::requestBoxArtForRom,
                            onLaunchRom = viewModel::launchRom,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onScanFolder = viewModel::scanSafFolder,
                            onSelectConsole = { console ->
                                librarySelectedConsole = console
                                libraryFocusSearch = false
                                currentTab = AppTab.LIBRARY
                            },
                            onOpenLibraryAll = {
                                librarySelectedConsole = null
                                libraryFocusSearch = true
                                currentTab = AppTab.LIBRARY
                            },
                            onOpenCheats = { rom ->
                                if (rom != null) cheatSelectedRomId = rom.id
                                currentTab = AppTab.CHEATS
                            },
                            onOpenMultiplayer = { currentTab = AppTab.MULTIPLAYER },
                            onOpenCores = {
                                coresInitialConsole = null
                                currentTab = AppTab.CORES
                            },
                            onOpenMenu = openDrawerMenu
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            roms = roms,
                            cores = cores,
                            preferences = preferences,
                            donationStatus = donationStatus,
                            isScanning = isScanningLibrary,
                            scanProgressCount = scanProgressCount,
                            boxArtPaths = boxArtPaths,
                            isFetchingBoxArt = isFetchingBoxArt,
                            boxArtProgress = boxArtProgress,
                            decodeBoxArt = viewModel.boxArtRepo::decodeCachedBitmap,
                            onRequestBoxArt = viewModel::requestBoxArtForRom,
                            onDownloadAllBoxArt = viewModel::downloadAllBoxArt,
                            onScanFolder = viewModel::scanSafFolder,
                            onLaunchRom = viewModel::launchRom,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onToggleViewMode = viewModel::setViewMode,
                            onOpenCheats = { rom ->
                                cheatSelectedRomId = rom.id
                                currentTab = AppTab.CHEATS
                            },
                            onHostLan = { rom ->
                                viewModel.hostLanGame(rom, launchImmediately = true)
                            },
                            onOpenDonate = viewModel::openDonationDialog,
                            initialConsoleFilter = librarySelectedConsole,
                            onConsoleFilterChanged = { librarySelectedConsole = it },
                            startWithSearchOpen = libraryFocusSearch,
                            onConsumeSearchTrigger = { libraryFocusSearch = false },
                            onOpenCoresForConsole = { console ->
                                coresInitialConsole = console
                                currentTab = AppTab.CORES
                            },
                            onOpenMenu = openDrawerMenu
                        )

                        AppTab.CORES -> CoresCatalogScreen(
                            cores = cores,
                            installedBios = installedBios,
                            installedCoreIds = installedCoreIds,
                            coreDownloads = coreDownloads,
                            isBatchDownloading = isBatchDownloadingCores,
                            hasDolphinSys = hasDolphinSys,
                            isDownloadingDolphinSys = isDownloadingDolphinSys,
                            onDownloadDolphinSys = viewModel::downloadDolphinSys,
                            onRefreshCores = viewModel::refreshCores,
                            onDownloadCore = viewModel::downloadCore,
                            onDeleteCore = viewModel::deleteDownloadedCore,
                            onSelectCore = viewModel::selectActiveCore,
                            onDownloadLibraryCores = viewModel::downloadCoresForMyLibrary,
                            onImportCoreSo = viewModel::importCoreUri,
                            onImportBios = viewModel::importBiosUri,
                            initialConsole = coresInitialConsole,
                            onOpenMenu = openDrawerMenu
                        )

                        AppTab.CHEATS -> CheatsHubScreen(
                            roms = roms,
                            allCheats = allCheats,
                            selectedRomId = cheatSelectedRomId,
                            isFetching = isFetchingCheats,
                            hasOfflineCheatPack = hasOfflineCheatPack,
                            isDownloadingCheatPack = isDownloadingCheatPack,
                            cheatPackProgress = cheatPackProgress,
                            onDownloadOfflinePack = viewModel::downloadOfflineCheatPack,
                            onAutoEnsureForRom = viewModel::ensureAutoCheatsForSelection,
                            onSelectRom = { cheatSelectedRomId = it },
                            onAutoFetch = viewModel::requestAutoFetchCheats,
                            onAddManual = viewModel::addManualCheat,
                            onImportFile = viewModel::importCheatUri,
                            onToggleCheat = viewModel::toggleCheat,
                            onDeleteCheat = viewModel::deleteCheat,
                            onOpenMenu = openDrawerMenu
                        )

                        AppTab.MULTIPLAYER -> MultiplayerScreen(
                            roms = roms,
                            playerName = preferences.playerName,
                            telemetry = netplayTelemetry,
                            discoveredRooms = discoveredRooms,
                            isScanning = isScanningLan,
                            isOnlineRelayConfigured = viewModel.isOnlineRelayConfigured,
                            onPlayerNameChange = viewModel::setPlayerName,
                            onStartScan = viewModel::startLanDiscovery,
                            onStopScan = viewModel::stopLanDiscovery,
                            onHostRoom = { viewModel.hostLanGame(it, launchImmediately = true) },
                            onJoinRoom = viewModel::joinLanRoom,
                            onJoinManualIp = viewModel::joinLanByIp,
                            onHostOnline = viewModel::hostOnlineGame,
                            onJoinOnline = viewModel::joinOnlineGame,
                            onStopSession = viewModel::stopLanSession,
                            onOpenMenu = openDrawerMenu
                        )

                        AppTab.CUSTOMIZE -> CustomizeScreen(
                            preferences = preferences,
                            donationStatus = donationStatus,
                            onSelectTheme = viewModel::selectTheme,
                            onSelectViewMode = viewModel::setViewMode,
                            onSelectGridCols = viewModel::setGridColumns,
                            onSelectVideoFilter = viewModel::setVideoFilter,
                            onSelectAspectMode = viewModel::setAspectMode,
                            onToggleHud = viewModel::setShowHud,
                            onToggleHaptic = viewModel::setHapticFeedback,
                            onOpenDonate = viewModel::openDonationDialog,
                            onOpenMenu = openDrawerMenu
                        )
                    }
                }

                @Composable
                fun SidebarContent(onAfterAction: () -> Unit) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Brand header lockup
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(palette.primary.copy(alpha = 0.18f), RoundedCornerShape(11.dp))
                                    .border(1.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "RetroVault",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "ULTRA v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onAfterAction()
                                folderPicker.launch(null)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Añadir ROMs", fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = palette.outline, modifier = Modifier.padding(vertical = 4.dp))

                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val badgeText = when (tab) {
                                AppTab.LIBRARY -> "${roms.size}"
                                AppTab.CORES -> "$readyCoresCount"
                                AppTab.CHEATS -> if (allCheats.isNotEmpty()) "${allCheats.size}" else null
                                else -> null
                            }

                            NavigationDrawerItem(
                                selected = selected,
                                onClick = {
                                    if (tab != AppTab.LIBRARY) libraryFocusSearch = false
                                    currentTab = tab
                                    onAfterAction()
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1
                                    )
                                },
                                badge = if (badgeText != null) {
                                    {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) palette.primary else palette.textSecondary
                                        )
                                    }
                                } else {
                                    null
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = palette.primary.copy(alpha = 0.16f),
                                    selectedIconColor = palette.primary,
                                    selectedTextColor = palette.textPrimary,
                                    unselectedIconColor = palette.textSecondary,
                                    unselectedTextColor = palette.textSecondary
                                ),
                                modifier = Modifier.height(46.dp)
                            )
                        }

                        Spacer(Modifier.weight(1f, fill = true))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, palette.outline, RoundedCornerShape(14.dp))
                                .clickable {
                                    onAfterAction()
                                    viewModel.openDonationDialog()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = Color(0xFFF472B6),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (donationStatus.isSupporter) "¡Gracias por apoyar!" else "Apoyar proyecto",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "100% gratis y sin anuncios",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (usePermanentSidebar) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Surface(
                            color = palette.surface,
                            modifier = Modifier
                                .width(228.dp)
                                .fillMaxHeight()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Start + WindowInsetsSides.Vertical
                                        )
                                    )
                            ) {
                                SidebarContent(onAfterAction = {})
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(palette.outline)
                        )
                        Scaffold(
                            containerColor = palette.background,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            modifier = Modifier.weight(1f)
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                renderScreenContent()
                            }
                        }
                    }
                } else {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = palette.surface,
                                drawerContentColor = palette.textPrimary,
                                modifier = Modifier.width(280.dp)
                            ) {
                                SidebarContent(
                                    onAfterAction = { scope.launch { drawerState.close() } }
                                )
                            }
                        }
                    ) {
                        Scaffold(
                            containerColor = palette.background,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                NavigationBar(
                                    containerColor = palette.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    BOTTOM_BAR_TABS.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                if (tab != AppTab.LIBRARY) libraryFocusSearch = false
                                                currentTab = tab
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = tab.icon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = palette.primary,
                                                selectedTextColor = palette.primary,
                                                indicatorColor = palette.primary.copy(alpha = 0.16f),
                                                unselectedIconColor = palette.textSecondary,
                                                unselectedTextColor = palette.textSecondary
                                            )
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                renderScreenContent()
                            }
                        }
                    }
                }
            }
        }

        if (isLaunchingRom) {
            Dialog(onDismissRequest = {}) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surfaceElevated,
                    modifier = Modifier.border(1.dp, palette.outline, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = palette.primary,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = "Preparando el juego… Los archivos grandes pueden tardar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        if (showDonationDialog) {
            DonationDialog(
                status = donationStatus,
                onDismiss = viewModel::dismissDonationDialog,
                onDonate = viewModel::donate
            )
        }
    }
}
