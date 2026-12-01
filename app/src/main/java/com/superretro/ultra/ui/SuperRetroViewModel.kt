package com.superretro.ultra.ui

import android.app.Activity
import android.app.Application
import android.net.Uri
import com.superretro.ultra.BuildConfig
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.superretro.ultra.billing.DonationManager
import com.superretro.ultra.billing.DonationStatus
import com.superretro.ultra.data.artwork.BoxArtRepository
import com.superretro.ultra.data.cheats.AutoCheatRepository
import com.superretro.ultra.data.db.SuperRetroDbHelper
import com.superretro.ultra.data.prefs.PreferencesRepository
import com.superretro.ultra.data.scanner.RomLibraryScanner
import com.superretro.ultra.domain.model.AppPreferences
import com.superretro.ultra.domain.model.AspectRatioMode
import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.ControlOrientation
import com.superretro.ultra.domain.model.CoreDescriptor
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.domain.model.LibraryViewMode
import com.superretro.ultra.domain.model.RetroThemePreset
import com.superretro.ultra.domain.model.TouchControlLayout
import com.superretro.ultra.domain.model.VideoFilterMode
import com.superretro.ultra.engine.CoreDownloader
import com.superretro.ultra.engine.CoreManager
import com.superretro.ultra.engine.DownloadProgress
import com.superretro.ultra.engine.DownloadableCoreSpec
import com.superretro.ultra.engine.EmulationRunner
import com.superretro.ultra.engine.EmulationStatus
import com.superretro.ultra.netplay.LanDiscoveryManager
import com.superretro.ultra.netplay.LanRoomInfo
import com.superretro.ultra.netplay.NetplayTelemetry
import com.superretro.ultra.netplay.RollbackNetplayEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class SuperRetroViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SuperRetroDbHelper(application)
    private val scanner = RomLibraryScanner(application, db)
    private val cheatRepo = AutoCheatRepository(application, db)
    private val autoCheatAttemptedRomIds = ConcurrentHashMap.newKeySet<String>()
    private val prefsRepo = PreferencesRepository(application, db)
    private val coreManager = CoreManager(application)
    private val coreDownloader = CoreDownloader(application)
    val boxArtRepo = BoxArtRepository(application)
    private val lanDiscovery = LanDiscoveryManager(application)
    private val netplayEngine = RollbackNetplayEngine(application, lanDiscovery)
    val emulationRunner = EmulationRunner(application, coreManager, netplayEngine)
    private val donationManager = DonationManager(application)

    private val _roms = MutableStateFlow<List<GameRom>>(emptyList())
    val roms: StateFlow<List<GameRom>> = _roms.asStateFlow()

    private val _activeRom = MutableStateFlow<GameRom?>(null)
    val activeRom: StateFlow<GameRom?> = _activeRom.asStateFlow()

    private val _activeRomCheats = MutableStateFlow<List<CheatEntry>>(emptyList())
    val activeRomCheats: StateFlow<List<CheatEntry>> = _activeRomCheats.asStateFlow()

    private val _allCheats = MutableStateFlow<List<CheatEntry>>(emptyList())
    val allCheats: StateFlow<List<CheatEntry>> = _allCheats.asStateFlow()

    private val _cores = MutableStateFlow<List<CoreDescriptor>>(emptyList())
    val cores: StateFlow<List<CoreDescriptor>> = _cores.asStateFlow()

    private val _showDonationDialog = MutableStateFlow(false)
    val showDonationDialog: StateFlow<Boolean> = _showDonationDialog.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isFetchingCheats = MutableStateFlow(false)
    val isFetchingCheats: StateFlow<Boolean> = _isFetchingCheats.asStateFlow()

    private val _isScanningLibrary = MutableStateFlow(false)
    val isScanningLibrary: StateFlow<Boolean> = _isScanningLibrary.asStateFlow()

    private val _isLaunchingRom = MutableStateFlow(false)
    val isLaunchingRom: StateFlow<Boolean> = _isLaunchingRom.asStateFlow()

    private val _scanProgressCount = MutableStateFlow(0)
    val scanProgressCount: StateFlow<Int> = _scanProgressCount.asStateFlow()

    private val _installedBios = MutableStateFlow<List<String>>(emptyList())
    val installedBios: StateFlow<List<String>> = _installedBios.asStateFlow()

    private val _installedCoreIds = MutableStateFlow<Set<String>>(emptySet())
    val installedCoreIds: StateFlow<Set<String>> = _installedCoreIds.asStateFlow()

    private val _isFetchingBoxArt = MutableStateFlow(false)
    val isFetchingBoxArt: StateFlow<Boolean> = _isFetchingBoxArt.asStateFlow()

    private val _boxArtProgress = MutableStateFlow(0 to 0)
    val boxArtProgress: StateFlow<Pair<Int, Int>> = _boxArtProgress.asStateFlow()

    private val _isBatchDownloadingCores = MutableStateFlow(false)
    val isBatchDownloadingCores: StateFlow<Boolean> = _isBatchDownloadingCores.asStateFlow()

    private val _hasDolphinSys = MutableStateFlow(false)
    val hasDolphinSys: StateFlow<Boolean> = _hasDolphinSys.asStateFlow()

    private val _isDownloadingDolphinSys = MutableStateFlow(false)
    val isDownloadingDolphinSys: StateFlow<Boolean> = _isDownloadingDolphinSys.asStateFlow()

    private val _hasOfflineCheatPack = MutableStateFlow(false)
    val hasOfflineCheatPack: StateFlow<Boolean> = _hasOfflineCheatPack.asStateFlow()

    private val _isDownloadingCheatPack = MutableStateFlow(false)
    val isDownloadingCheatPack: StateFlow<Boolean> = _isDownloadingCheatPack.asStateFlow()

    private val _cheatPackProgress = MutableStateFlow(0)
    val cheatPackProgress: StateFlow<Int> = _cheatPackProgress.asStateFlow()

    val selectedCoresByConsole: StateFlow<Map<String, String>> = prefsRepo.selectedCoresFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyMap()
    )

    val coreDownloads: StateFlow<Map<String, DownloadProgress>> = coreDownloader.downloads
    val boxArtPaths: StateFlow<Map<String, String>> = boxArtRepo.boxArtPaths

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppPreferences()
    )

    val donationStatus: StateFlow<DonationStatus> = donationManager.status
    val emulationStatus: StateFlow<EmulationStatus> = emulationRunner.status
    val netplayTelemetry: StateFlow<NetplayTelemetry> = netplayEngine.telemetry
    val discoveredRooms: StateFlow<List<LanRoomInfo>> = lanDiscovery.discoveredRooms
    val isScanningLan: StateFlow<Boolean> = lanDiscovery.isScanning
    val isOnlineRelayConfigured: Boolean = BuildConfig.RELAY_URL.isNotBlank()

    init {
        donationManager.startConnection()
        viewModelScope.launch(Dispatchers.IO) {
            scanner.ensureBuiltinDemoSeeded()
            cheatRepo.ensureBuiltinCheatsSeeded()
            _hasOfflineCheatPack.value = cheatRepo.hasOfflineCheatPack()
            refreshLibraryAndCheats()
            refreshCores()
            prefsRepo.selectedCoresFlow.collect { map ->
                _cores.value = coreManager.inspectAllConsoles(map)
            }
        }
    }

    fun refreshLibraryAndCheats() {
        _roms.value = db.getAllRoms()
        _allCheats.value = cheatRepo.getAllCheats()
        _activeRom.value?.let { rom ->
            _activeRomCheats.value = cheatRepo.getCheatsForRom(rom.id)
        }
    }

    fun refreshCores() {
        _installedCoreIds.value = coreDownloader.listInstalledCoreIds()
        _cores.value = coreManager.inspectAllConsoles(selectedCoresByConsole.value)
        _installedBios.value = coreManager.listInstalledBios()
        _hasDolphinSys.value = coreManager.hasDolphinSysAssets()
    }

    fun scanSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isScanningLibrary.value = true
            _scanProgressCount.value = 0
            val count = scanner.scanSafFolder(treeUri) { progress ->
                _scanProgressCount.value = progress
            }
            _isScanningLibrary.value = false
            refreshLibraryAndCheats()
            _bannerMessage.value = if (count > 0) {
                "Se escanearon e indexaron $count juego(s) retro. Descargando carátulas..."
            } else {
                "No se detectaron ROMs compatibles en esa carpeta."
            }
            if (count > 0) {
                downloadAllBoxArt()
            }
        }
    }

    fun launchRom(rom: GameRom) {
        if (_isLaunchingRom.value) return
        _isLaunchingRom.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.updateRomLastPlayed(rom.id, System.currentTimeMillis())
                val cheats = cheatRepo.getCheatsForRom(rom.id)
                _activeRomCheats.value = cheats
                val prefs = preferences.value
                val started = emulationRunner.start(
                    rom = rom,
                    initialCheats = cheats,
                    filterMode = prefs.videoFilter,
                    aspectMode = prefs.aspectMode,
                    preferredCoreId = selectedCoresByConsole.value[rom.console.id]
                )
                if (started) {
                    _activeRom.value = rom
                    refreshLibraryAndCheats()
                    if (cheats.isEmpty() && !rom.isBuiltin && autoCheatAttemptedRomIds.add(rom.id)) {
                        viewModelScope.launch(Dispatchers.IO) {
                            val res = cheatRepo.autoFetchCheatsForRom(rom)
                            refreshLibraryAndCheats()
                            if (res.retrievedCount > 0 && _activeRom.value?.id == rom.id) {
                                _activeRomCheats.value = res.cheats
                                emulationRunner.showToast("${res.retrievedCount} cheats recuperados automáticamente")
                            }
                        }
                    }
                } else {
                    _bannerMessage.value = emulationRunner.status.value.errorMessage
                        ?: "No se pudo iniciar ${rom.cleanTitle}"
                }
            } finally {
                _isLaunchingRom.value = false
            }
        }
    }

    fun exitGame() {
        viewModelScope.launch(Dispatchers.IO) {
            emulationRunner.stop()
            _activeRom.value = null
        }
    }

    fun toggleFavorite(rom: GameRom) {
        viewModelScope.launch(Dispatchers.IO) {
            db.updateRomFavorite(rom.id, !rom.isFavorite)
            refreshLibraryAndCheats()
        }
    }

    fun requestAutoFetchCheats(rom: GameRom) {
        viewModelScope.launch {
            _isFetchingCheats.value = true
            val result = cheatRepo.autoFetchCheatsForRom(rom)
            _isFetchingCheats.value = false
            refreshLibraryAndCheats()
            if (_activeRom.value?.id == rom.id) {
                _activeRomCheats.value = result.cheats
                emulationRunner.applyCheats(result.cheats)
            }
            _bannerMessage.value = result.message
        }
    }

    fun ensureAutoCheatsForSelection(rom: GameRom) {
        if (rom.isBuiltin || _isFetchingCheats.value) return
        if (cheatRepo.getCheatsForRom(rom.id).isNotEmpty()) return
        if (!autoCheatAttemptedRomIds.add(rom.id)) return
        viewModelScope.launch {
            _isFetchingCheats.value = true
            val result = cheatRepo.autoFetchCheatsForRom(rom)
            _isFetchingCheats.value = false
            refreshLibraryAndCheats()
            if (result.retrievedCount > 0) {
                _bannerMessage.value = result.message
            }
        }
    }

    fun downloadOfflineCheatPack() {
        if (_isDownloadingCheatPack.value) return
        viewModelScope.launch {
            _isDownloadingCheatPack.value = true
            _cheatPackProgress.value = 0
            val res = cheatRepo.downloadOfflineCheatPack { pct ->
                _cheatPackProgress.value = pct
            }
            _isDownloadingCheatPack.value = false
            _hasOfflineCheatPack.value = cheatRepo.hasOfflineCheatPack()
            _bannerMessage.value = res.getOrElse {
                "Error al descargar base de cheats: ${it.message}"
            }
        }
    }

    fun addManualCheat(rom: GameRom, description: String, code: String) {
        if (code.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            cheatRepo.addManualCheat(rom, description, code)
            refreshLibraryAndCheats()
            if (_activeRom.value?.id == rom.id) {
                val updated = cheatRepo.getCheatsForRom(rom.id)
                _activeRomCheats.value = updated
                emulationRunner.applyCheats(updated)
            }
            _bannerMessage.value = "Cheat manual guardado para ${rom.cleanTitle}"
        }
    }

    fun importCheatUri(rom: GameRom, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = getApplication<Application>().contentResolver
                .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (raw.isNullOrBlank()) {
                _bannerMessage.value = "No se pudo leer el archivo de cheats."
                return@launch
            }
            val imported = cheatRepo.importCheatFileText(rom, raw)
            refreshLibraryAndCheats()
            if (_activeRom.value?.id == rom.id) {
                val updated = cheatRepo.getCheatsForRom(rom.id)
                _activeRomCheats.value = updated
                emulationRunner.applyCheats(updated)
            }
            _bannerMessage.value = if (imported.isNotEmpty()) {
                "Se importaron ${imported.size} cheats (${rom.console.cheatFormat.extension})."
            } else {
                "No se encontraron códigos válidos en el archivo."
            }
        }
    }

    fun toggleCheat(cheat: CheatEntry, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            cheatRepo.toggleCheat(cheat.id, enabled)
            refreshLibraryAndCheats()
            val current = _activeRom.value
            if (current != null && current.id == cheat.romId) {
                val updated = cheatRepo.getCheatsForRom(current.id)
                _activeRomCheats.value = updated
                emulationRunner.applyCheats(updated)
            }
        }
    }

    fun deleteCheat(cheat: CheatEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            cheatRepo.deleteCheat(cheat.id)
            refreshLibraryAndCheats()
            val current = _activeRom.value
            if (current != null && current.id == cheat.romId) {
                val updated = cheatRepo.getCheatsForRom(current.id)
                _activeRomCheats.value = updated
                emulationRunner.applyCheats(updated)
            }
        }
    }

    fun selectTheme(preset: RetroThemePreset) {
        viewModelScope.launch { prefsRepo.setTheme(preset.id) }
    }

    fun setViewMode(mode: LibraryViewMode) {
        viewModelScope.launch { prefsRepo.setViewMode(mode) }
    }

    fun setGridColumns(cols: Int) {
        viewModelScope.launch { prefsRepo.setGridDensityColumns(cols) }
    }

    fun setVideoFilter(filter: VideoFilterMode) {
        emulationRunner.setVideoFilter(filter)
        viewModelScope.launch { prefsRepo.setVideoFilter(filter) }
    }

    fun setAspectMode(mode: AspectRatioMode) {
        emulationRunner.setAspectMode(mode)
        viewModelScope.launch { prefsRepo.setAspectMode(mode) }
    }

    fun setShowHud(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowHudTelemetry(show) }
    }

    fun setPlayerName(name: String) {
        viewModelScope.launch { prefsRepo.setPlayerName(name) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setHapticFeedback(enabled) }
    }

    fun loadTouchLayout(consoleId: String, orientation: ControlOrientation): TouchControlLayout =
        prefsRepo.loadTouchLayout(consoleId, orientation)

    fun saveTouchLayout(layout: TouchControlLayout) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.saveTouchLayout(layout)
        }
    }

    fun importCoreUri(uri: Uri, targetConsole: ConsoleSystem) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = coreManager.importCoreFromUri(uri, targetConsole)
            refreshCores()
            _bannerMessage.value = res.message
        }
    }

    fun importBiosUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val fileName = DocumentFile.fromSingleUri(app, uri)?.name ?: "scph1001.bin"
            val res = coreManager.importBiosFromUri(uri, fileName)
            refreshCores()
            _bannerMessage.value = res.message
        }
    }

    fun downloadCore(spec: DownloadableCoreSpec) {
        viewModelScope.launch {
            val res = coreDownloader.downloadCore(spec)
            if (res.isSuccess) {
                spec.consoles.forEach { console ->
                    prefsRepo.setSelectedCore(console.id, spec.id)
                }
                refreshCores()
                _bannerMessage.value = "${spec.displayName} descargado y activado."
            } else {
                _bannerMessage.value = "Error al descargar ${spec.displayName}: ${res.exceptionOrNull()?.message}"
            }
        }
    }

    fun deleteDownloadedCore(spec: DownloadableCoreSpec) {
        viewModelScope.launch(Dispatchers.IO) {
            coreDownloader.deleteCore(spec)
            refreshCores()
            _bannerMessage.value = "${spec.displayName} eliminado."
        }
    }

    fun selectActiveCore(console: ConsoleSystem, coreId: String) {
        viewModelScope.launch {
            prefsRepo.setSelectedCore(console.id, coreId)
            refreshCores()
            _bannerMessage.value = "Core activo actualizado para ${console.shortTag}."
        }
    }

    fun downloadCoresForMyLibrary() {
        if (_isBatchDownloadingCores.value) return
        viewModelScope.launch {
            _isBatchDownloadingCores.value = true
            val consolesInLibrary = _roms.value
                .filterNot { it.isBuiltin }
                .map { it.console }
                .toSet()
                .ifEmpty {
                    setOf(
                        ConsoleSystem.NES,
                        ConsoleSystem.SNES,
                        ConsoleSystem.GBA,
                        ConsoleSystem.N64,
                        ConsoleSystem.MEGA_DRIVE,
                        ConsoleSystem.MASTER_SYSTEM,
                        ConsoleSystem.PS1
                    )
                }
            val (ok, fail) = coreDownloader.downloadRecommendedForConsoles(consolesInLibrary)
            _isBatchDownloadingCores.value = false
            refreshCores()
            _bannerMessage.value = when {
                ok == 0 && fail == 0 -> "Todos los cores recomendados para tus ROMs ya están listos."
                fail == 0 -> "Se descargaron $ok core(s) recomendados para tu biblioteca."
                else -> "Descargados $ok core(s), $fail con error."
            }
        }
    }

    fun downloadDolphinSys() {
        if (_isDownloadingDolphinSys.value) return
        viewModelScope.launch {
            _isDownloadingDolphinSys.value = true
            val res = coreManager.ensureDolphinSysAssets(forceRefresh = true)
            _isDownloadingDolphinSys.value = false
            refreshCores()
            _bannerMessage.value = res.getOrElse {
                "Error al descargar Dolphin Sys: ${it.message}"
            }
        }
    }

    fun requestBoxArtForRom(rom: GameRom) {
        viewModelScope.launch {
            boxArtRepo.ensureBoxArtForRom(rom)
        }
    }

    fun downloadAllBoxArt() {
        if (_isFetchingBoxArt.value) return
        viewModelScope.launch {
            _isFetchingBoxArt.value = true
            val count = boxArtRepo.batchDownloadMissingBoxArt(_roms.value) { done, total ->
                _boxArtProgress.value = done to total
            }
            _isFetchingBoxArt.value = false
            _boxArtProgress.value = 0 to 0
            if (count > 0) {
                _bannerMessage.value = "Se descargaron $count carátulas para tu biblioteca."
            }
        }
    }

    fun startLanDiscovery() {
        lanDiscovery.startDiscovery()
    }

    fun stopLanDiscovery() {
        lanDiscovery.stopDiscovery()
    }

    fun hostLanGame(rom: GameRom, launchImmediately: Boolean = true) {
        netplayEngine.startHostSession(rom, preferences.value.playerName)
        if (launchImmediately) {
            launchRom(rom)
        }
    }

    fun joinLanRoom(room: LanRoomInfo) {
        val matchingRom = _roms.value.firstOrNull {
            it.crc32.equals(room.romHash, ignoreCase = true) ||
                it.console.id == room.consoleId
        } ?: _roms.value.firstOrNull() ?: return

        netplayEngine.joinRoom(room.hostAddress, room.port, matchingRom, preferences.value.playerName)
        launchRom(matchingRom)
    }

    fun joinLanByIp(hostIp: String, port: Int, rom: GameRom) {
        if (hostIp.isBlank()) return
        netplayEngine.joinRoom(hostIp.trim(), port, rom, preferences.value.playerName)
        launchRom(rom)
    }

    fun hostOnlineGame(roomCode: String, rom: GameRom) {
        if (BuildConfig.RELAY_URL.isBlank()) {
            _bannerMessage.value = "Las salas online estarán disponibles próximamente. El modo LAN Wi-Fi funciona sin servidor."
            return
        }
        val result = netplayEngine.startOnlineHost(
            relayUrl = BuildConfig.RELAY_URL,
            roomCode = roomCode,
            rom = rom,
            playerName = preferences.value.playerName
        )
        if (result.isSuccess) {
            launchRom(rom)
        } else {
            _bannerMessage.value = result.exceptionOrNull()?.message ?: "No se pudo crear la sala online."
        }
    }

    fun joinOnlineGame(roomCode: String, rom: GameRom) {
        if (BuildConfig.RELAY_URL.isBlank()) {
            _bannerMessage.value = "Las salas online estarán disponibles próximamente. El modo LAN Wi-Fi funciona sin servidor."
            return
        }
        val result = netplayEngine.joinOnlineRoom(
            relayUrl = BuildConfig.RELAY_URL,
            roomCode = roomCode,
            rom = rom,
            playerName = preferences.value.playerName
        )
        if (result.isSuccess) {
            launchRom(rom)
        } else {
            _bannerMessage.value = result.exceptionOrNull()?.message ?: "No se pudo unir a la sala online."
        }
    }

    fun stopLanSession() {
        netplayEngine.stopSession()
    }

    fun openDonationDialog() {
        _showDonationDialog.value = true
    }

    fun dismissDonationDialog() {
        _showDonationDialog.value = false
    }

    fun donate(activity: Activity, sku: String) {
        donationManager.launchDonation(activity, sku)
    }

    fun clearBanner() {
        _bannerMessage.value = null
        donationManager.clearMessage()
    }

    override fun onCleared() {
        super.onCleared()
        emulationRunner.stop()
        netplayEngine.stopSession()
        lanDiscovery.stopDiscovery()
        donationManager.endConnection()
    }
}
