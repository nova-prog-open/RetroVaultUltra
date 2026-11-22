package com.superretro.ultra.ui.navigation

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.superretro.ultra.domain.model.RetroThemePreset
import com.superretro.ultra.ui.SuperRetroViewModel
import com.superretro.ultra.ui.cheats.CheatsHubScreen
import com.superretro.ultra.ui.donate.DonationDialog
import com.superretro.ultra.ui.cores.CoresCatalogScreen
import com.superretro.ultra.ui.library.LibraryScreen
import com.superretro.ultra.ui.multiplayer.MultiplayerScreen
import com.superretro.ultra.ui.player.EmulatorPlayerScreen
import com.superretro.ultra.ui.settings.CustomizeScreen
import com.superretro.ultra.ui.theme.LocalSuperRetroPalette
import com.superretro.ultra.ui.theme.SuperRetroTheme

enum class AppTab(val label: String, val icon: ImageVector) {
    LIBRARY("Biblioteca", Icons.Rounded.SportsEsports),
    CHEATS("Auto-Cheats", Icons.Rounded.AutoAwesome),
    MULTIPLAYER("Multiplayer", Icons.Rounded.Wifi),
    CORES("Consolas", Icons.Rounded.Memory),
    CUSTOMIZE("Personalizar", Icons.Rounded.Palette)
}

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

    var currentTab by remember { mutableStateOf(AppTab.LIBRARY) }
    var cheatSelectedRomId by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val combinedBanner = bannerMessage ?: donationStatus.lastMessage

    LaunchedEffect(combinedBanner) {
        if (!combinedBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(combinedBanner)
            viewModel.clearBanner()
        }
    }

    val themePreset = RetroThemePreset.fromId(preferences.themeId)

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
                val useSideRail = maxWidth >= 640.dp

                Scaffold(
                    containerColor = palette.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useSideRail) {
                            NavigationBar(containerColor = palette.surface) {
                                AppTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useSideRail) {
                            NavigationRail(containerColor = palette.surface) {
                                AppTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (currentTab) {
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
                                    onOpenDonate = viewModel::openDonationDialog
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
                                    onDeleteCheat = viewModel::deleteCheat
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
                                    onStopSession = viewModel::stopLanSession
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
                                    onImportBios = viewModel::importBiosUri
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
                                    onOpenDonate = viewModel::openDonationDialog
                                )
                            }
                        }
                    }

        if (isLaunchingRom) {
            Dialog(onDismissRequest = {}) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surfaceElevated,
                    tonalElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = palette.primary
                        )
                        Text(
                            text = "Preparando el juego… Los archivos grandes pueden tardar.",
                            color = palette.textPrimary
                        )
                    }
                }
            }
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
