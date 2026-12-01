package com.superretro.ultra.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import androidx.documentfile.provider.DocumentFile
import android.view.Surface
import com.superretro.ultra.domain.model.AspectRatioMode
import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.CheatFormat
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.GameRom
import com.superretro.ultra.domain.model.VideoFilterMode
import com.superretro.ultra.netplay.RollbackNetplayEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

data class SaveSlotInfo(
    val slot: Int,
    val exists: Boolean,
    val lastModifiedMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val thumbnailPath: String? = null
)

data class EmulationStatus(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val fastForward: Boolean = false,
    val currentFps: Int = 0,
    val coreMetaSummary: String = "",
    val errorMessage: String? = null,
    val toastMessage: String? = null
)

class EmulationRunner(
    private val context: Context,
    private val coreManager: CoreManager,
    private val netplayEngine: RollbackNetplayEngine
) {
    private val engine: EmulatorEngine = LibretroEngine()
    private val _status = MutableStateFlow(EmulationStatus())
    val status: StateFlow<EmulationStatus> = _status.asStateFlow()

    private val runningFlag = AtomicBoolean(false)
    private val pausedFlag = AtomicBoolean(false)
    private val fastForwardFlag = AtomicBoolean(false)

    private val localButtonMask = AtomicInteger(0)
    @Volatile private var localLx: Int = 0
    @Volatile private var localLy: Int = 0
    @Volatile private var localRx: Int = 0
    @Volatile private var localRy: Int = 0

    private var emuThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var activeRom: GameRom? = null

    suspend fun start(
        rom: GameRom,
        initialCheats: List<CheatEntry>,
        filterMode: VideoFilterMode,
        aspectMode: AspectRatioMode,
        preferredCoreId: String? = null
    ): Boolean {
        stop()

        val coreDescriptor = coreManager.resolveCoreForConsole(rom.console, preferredCoreId)
        val corePath = coreDescriptor.resolvedSoPath
        if (corePath == null) {
            _status.value = EmulationStatus(
                isRunning = false,
                errorMessage = "Motor ${rom.console.recommendedCoreName} no disponible aún: ${coreDescriptor.notes}"
            )
            return false
        }

        if ((rom.console == ConsoleSystem.GAMECUBE || rom.console == ConsoleSystem.WII) &&
            !coreManager.hasDolphinSysAssets()
        ) {
            _status.value = EmulationStatus(
                isRunning = false,
                toastMessage = "Descargando assets Dolphin Sys..."
            )
            val sysRes = coreManager.ensureDolphinSysAssets()
            if (sysRes.isFailure) {
                _status.value = EmulationStatus(
                    isRunning = false,
                    errorMessage = "Dolphin requiere assets Sys (${sysRes.exceptionOrNull()?.message})"
                )
                return false
            }
        }

        val resolvedRomPath = resolvePlayableRomPath(rom) ?: run {
            _status.value = EmulationStatus(
                isRunning = false,
                errorMessage = "No se pudo acceder al archivo ROM ${rom.fileName}"
            )
            return false
        }

        val sysDir = File(context.filesDir, "bios").apply { mkdirs() }.absolutePath
        val saveDir = File(context.filesDir, "saves/${rom.console.id}/${rom.crc32}")
            .apply { mkdirs() }
            .absolutePath
        stageFormatSpecificCheats(rom, initialCheats, File(sysDir), File(saveDir))

        val launch = engine.startSession(corePath, resolvedRomPath, sysDir, saveDir)
        if (!launch.success) {
            _status.value = EmulationStatus(
                isRunning = false,
                errorMessage = launch.errorMessage ?: "Fallo al iniciar core nativo"
            )
            return false
        }

        activeRom = rom
        LibretroNativeBridge.nativeSetVideoFilter(filterMode.nativeCode)
        LibretroNativeBridge.nativeSetAspectMode(aspectMode.nativeCode)
        engine.applyCheats(initialCheats)

        val sampleRate = parseSampleRate(launch.coreDisplayInfo)
        initAudioTrack(sampleRate)

        pausedFlag.set(false)
        fastForwardFlag.set(false)
        runningFlag.set(true)
        _status.value = EmulationStatus(
            isRunning = true,
            isPaused = false,
            coreMetaSummary = launch.coreDisplayInfo
        )

        emuThread = Thread({ runLoop(sampleRate) }, "SuperRetro-EmuLoop").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
        return true
    }

    fun attachSurface(surface: Surface?) {
        if (surface != null) {
            LibretroNativeBridge.nativeSetSurface(surface)
        } else {
            LibretroNativeBridge.nativeClearSurface()
        }
    }

    fun setPaused(paused: Boolean) {
        pausedFlag.set(paused)
        _status.value = _status.value.copy(isPaused = paused)
    }

    fun toggleFastForward(): Boolean {
        val next = !fastForwardFlag.get()
        fastForwardFlag.set(next)
        _status.value = _status.value.copy(fastForward = next)
        return next
    }

    fun setVideoFilter(filter: VideoFilterMode) {
        LibretroNativeBridge.nativeSetVideoFilter(filter.nativeCode)
    }

    fun setAspectMode(aspect: AspectRatioMode) {
        LibretroNativeBridge.nativeSetAspectMode(aspect.nativeCode)
    }

    fun updateLocalInput(buttonMask: Int, lx: Int = 0, ly: Int = 0, rx: Int = 0, ry: Int = 0) {
        localButtonMask.set(buttonMask)
        localLx = lx
        localLy = ly
        localRx = rx
        localRy = ry
    }

    fun updatePointer(pressed: Boolean, normX: Float, normY: Float) {
        if (runningFlag.get()) {
            LibretroNativeBridge.nativeSetPointer(pressed, normX, normY)
        }
    }

    fun applyCheats(cheats: List<CheatEntry>) {
        if (!runningFlag.get()) return
        engine.applyCheats(cheats)
        val count = cheats.count { it.enabled }
        _status.value = _status.value.copy(
            toastMessage = if (count > 0) "$count cheat(s) aplicados en vivo" else "Cheats desactivados"
        )
    }

    fun resetGame() {
        if (runningFlag.get()) {
            engine.reset()
            _status.value = _status.value.copy(toastMessage = "Consola reiniciada")
        }
    }

    fun saveStateSlot(slot: Int): Boolean {
        val rom = activeRom ?: return false
        val wasPaused = pausedFlag.getAndSet(true)
        return try {
            val bytes = LibretroNativeBridge.nativeSerializeState() ?: return false
            val dir = File(context.filesDir, "savestates/${rom.crc32}").apply { mkdirs() }
            File(dir, "slot_$slot.state").writeBytes(bytes)
            _status.value = _status.value.copy(toastMessage = "Estado guardado en Slot $slot")
            true
        } finally {
            pausedFlag.set(wasPaused)
        }
    }

    fun loadStateSlot(slot: Int): Boolean {
        val rom = activeRom ?: return false
        val file = File(context.filesDir, "savestates/${rom.crc32}/slot_$slot.state")
        if (!file.exists()) {
            _status.value = _status.value.copy(toastMessage = "Slot $slot vacío")
            return false
        }
        val wasPaused = pausedFlag.getAndSet(true)
        return try {
            val ok = LibretroNativeBridge.nativeUnserializeState(file.readBytes())
            _status.value = _status.value.copy(
                toastMessage = if (ok) "Slot $slot cargado" else "No se pudo restaurar Slot $slot"
            )
            ok
        } finally {
            pausedFlag.set(wasPaused)
        }
    }

    fun listSaveSlots(rom: GameRom, maxSlots: Int = 6): List<SaveSlotInfo> {
        val dir = File(context.filesDir, "savestates/${rom.crc32}")
        return (1..maxSlots).map { slot ->
            val stateFile = File(dir, "slot_$slot.state")
            val thumbFile = File(dir, "slot_$slot.png")
            if (stateFile.exists()) {
                SaveSlotInfo(
                    slot = slot,
                    exists = true,
                    lastModifiedMs = stateFile.lastModified(),
                    sizeBytes = stateFile.length(),
                    thumbnailPath = thumbFile.takeIf { it.exists() }?.absolutePath
                )
            } else {
                SaveSlotInfo(slot = slot, exists = false)
            }
        }
    }

    fun saveSlotThumbnail(rom: GameRom, slot: Int, pngBytes: ByteArray) {
        if (pngBytes.isEmpty()) return
        runCatching {
            val dir = File(context.filesDir, "savestates/${rom.crc32}").apply { mkdirs() }
            File(dir, "slot_$slot.png").writeBytes(pngBytes)
        }
    }

    fun deleteSaveSlot(slot: Int): Boolean {
        val rom = activeRom ?: return false
        val dir = File(context.filesDir, "savestates/${rom.crc32}")
        val stateDeleted = File(dir, "slot_$slot.state").delete()
        File(dir, "slot_$slot.png").delete()
        if (stateDeleted) {
            _status.value = _status.value.copy(toastMessage = "Slot $slot eliminado")
        }
        return stateDeleted
    }

    fun showToast(message: String) {
        if (runningFlag.get() && message.isNotBlank()) {
            _status.value = _status.value.copy(toastMessage = message)
        }
    }

    fun clearToast() {
        _status.value = _status.value.copy(toastMessage = null)
    }

    fun stop() {
        runningFlag.set(false)
        val thread = emuThread
        if (thread != null) {
            thread.join(3500)
            emuThread = null
        } else {
            engine.stop()
        }
        releaseAudioTrack()
        LibretroNativeBridge.nativeClearSurface()
        activeRom = null
        _status.value = EmulationStatus()
    }

    private fun runLoop(sampleRate: Int) {
        val audioBuf = ShortArray(4096)
        val frameNanos = 16_666_667L
        var nextFrameTime = System.nanoTime()
        var fpsCounter = 0
        var fpsTimer = System.nanoTime()

        try {
            while (runningFlag.get()) {
                if (pausedFlag.get()) {
                    Thread.sleep(16)
                    nextFrameTime = System.nanoTime()
                    continue
                }

                val mask = localButtonMask.get()
                val lx = localLx
                val ly = localLy
                val rx = localRx
                val ry = localRy

                if (netplayEngine.isSessionActive()) {
                    netplayEngine.stepSynchronizedFrame(
                        localButtons = mask,
                        lx = lx,
                        ly = ly,
                        rx = rx,
                        ry = ry,
                        applyPortInput = { port, b, plx, ply, prx, pry ->
                            LibretroNativeBridge.nativeSetInput(port, b, plx, ply, prx, pry)
                        },
                        stepNativeFrame = { LibretroNativeBridge.nativeStepFrame() },
                        serializeNative = { LibretroNativeBridge.nativeSerializeState() },
                        unserializeNative = { LibretroNativeBridge.nativeUnserializeState(it) }
                    )
                } else {
                    LibretroNativeBridge.nativeSetInput(0, mask, lx, ly, rx, ry)
                    LibretroNativeBridge.nativeSetInput(1, 0, 0, 0, 0, 0)
                    LibretroNativeBridge.nativeStepFrame()
                }

                val drained = LibretroNativeBridge.nativeDrainAudio(audioBuf, audioBuf.size)
                if (drained > 0) {
                    audioTrack?.write(audioBuf, 0, drained, AudioTrack.WRITE_NON_BLOCKING)
                }

                ++fpsCounter
                val now = System.nanoTime()
                if (now - fpsTimer >= 1_000_000_000L) {
                    _status.value = _status.value.copy(currentFps = fpsCounter)
                    fpsCounter = 0
                    fpsTimer = now
                }

                val stepNanos = if (fastForwardFlag.get()) frameNanos / 2 else frameNanos
                nextFrameTime += stepNanos
                val remaining = nextFrameTime - System.nanoTime()
                if (remaining > 2_000_000L) {
                    Thread.sleep((remaining - 1_500_000L) / 1_000_000L)
                }
                while (runningFlag.get() && !pausedFlag.get() && System.nanoTime() < nextFrameTime) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Thread.onSpinWait()
                    } else {
                        Thread.yield()
                    }
                }
                if (System.nanoTime() - nextFrameTime > frameNanos * 3) {
                    nextFrameTime = System.nanoTime()
                }
            }
        } finally {
            // Desmontar el core y EGL en el mismo hilo que invocó context_reset().
            engine.stop()
        }
    }

    private fun resolvePlayableRomPath(rom: GameRom): String? {
        if (rom.isBuiltin || rom.uriOrPath.startsWith("builtin://")) {
            return rom.uriOrPath
        }
        if (!rom.uriOrPath.startsWith("content://")) {
            return rom.uriOrPath
        }
        return try {
            val ext = rom.fileName.substringAfterLast('.', "").lowercase()
            if (ext != "zip" || rom.console == ConsoleSystem.NEO_GEO) {
                val directPath = extractCandidatePrimaryStoragePath(rom.uriOrPath)
                if (directPath != null) {
                    val directFile = File(directPath)
                    if (directFile.isFile && directFile.canRead()) {
                        return directFile.absolutePath
                    }
                }
            }

            val activeRoot = File(context.cacheDir, "active_roms").apply { mkdirs() }
            val romCacheDir = File(activeRoot, rom.crc32).apply { mkdirs() }
            pruneActiveRomCache(activeRoot, keepDirName = rom.crc32, maxBytes = MAX_ROM_CACHE_BYTES)

            val safeName = rom.fileName.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            val romUri = Uri.parse(rom.uriOrPath)

            if (ext == "zip" && rom.console != ConsoleSystem.NEO_GEO) {
                val existingExtracted = romCacheDir.listFiles()?.firstOrNull {
                    it.isFile && it.length() > 0L && it.extension.lowercase() !in setOf("txt", "nfo", "png", "jpg")
                }
                if (existingExtracted != null) return existingExtracted.absolutePath

                context.contentResolver.openInputStream(romUri)?.use { rawIn ->
                    ZipInputStream(rawIn.buffered()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val entryName = File(entry.name).name
                            val entryExt = entryName.substringAfterLast('.', "").lowercase()
                            if (!entry.isDirectory && entryName.isNotBlank() &&
                                entryExt !in setOf("txt", "nfo", "diz", "png", "jpg")
                            ) {
                                val outFile = File(romCacheDir, entryName)
                                outFile.outputStream().use { out -> copyStreamBuffered(zis, out) }
                                return outFile.absolutePath
                            }
                            entry = zis.nextEntry
                        }
                    }
                }
                return null
            }

            val dest = File(romCacheDir, safeName)
            if (!dest.exists() || dest.length() == 0L) {
                context.contentResolver.openInputStream(romUri)?.use { input ->
                    dest.outputStream().use { output -> copyStreamBuffered(input, output) }
                } ?: return null
            }

            if (rom.console == ConsoleSystem.NEO_GEO && rom.parentDirUri.isNotBlank()) {
                stageNeoGeoBios(rom.parentDirUri, romCacheDir)
            } else if (ext == "cue" && rom.parentDirUri.isNotBlank()) {
                stageCueSiblingTracks(dest, rom.parentDirUri, romCacheDir)
            } else if (ext == "wbfs" && rom.parentDirUri.isNotBlank()) {
                stageWbfsSplitParts(dest, rom.parentDirUri, romCacheDir)
            }

            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun openParentDocumentDir(parentDirRef: String): DocumentFile? {
        val parts = parentDirRef.split("|", limit = 2)
        val treeUri = runCatching { Uri.parse(parts[0]) }.getOrNull() ?: return null
        var dir = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val relPath = parts.getOrNull(1).orEmpty()
        if (relPath.isNotBlank()) {
            for (seg in relPath.split("/").filter { it.isNotBlank() }) {
                dir = dir.findFile(seg) ?: return null
            }
        }
        return dir
    }

    private fun stageCueSiblingTracks(cueFile: File, parentDirRef: String, targetDir: File) {
        val dir = openParentDocumentDir(parentDirRef) ?: return
        val cueText = runCatching { cueFile.readText() }.getOrNull() ?: return
        val quotedRegex = Regex("""FILE\s+"([^"]+)"""", RegexOption.IGNORE_CASE)
        val bareRegex = Regex("""FILE\s+(\S+)""", RegexOption.IGNORE_CASE)
        val referencedNames = mutableSetOf<String>()
        for (line in cueText.lines()) {
            val m = quotedRegex.find(line) ?: bareRegex.find(line)
            val fileRef = m?.groupValues?.getOrNull(1)?.trim()
            if (!fileRef.isNullOrBlank()) {
                referencedNames += File(fileRef).name
            }
        }
        for (trackName in referencedNames) {
            val outTrack = File(targetDir, trackName)
            if (outTrack.exists() && outTrack.length() > 0L) continue
            val docTrack = dir.findFile(trackName) ?: continue
            context.contentResolver.openInputStream(docTrack.uri)?.use { input ->
                outTrack.outputStream().use { output -> copyStreamBuffered(input, output) }
            }
        }
    }

    private fun stageWbfsSplitParts(wbfsFile: File, parentDirRef: String, targetDir: File) {
        val dir = openParentDocumentDir(parentDirRef) ?: return
        val stem = wbfsFile.nameWithoutExtension
        for (idx in 1..4) {
            val partName = "$stem.wbf$idx"
            val docPart = dir.findFile(partName) ?: break
            val outPart = File(targetDir, partName)
            if (outPart.exists() && outPart.length() > 0L) continue
            context.contentResolver.openInputStream(docPart.uri)?.use { input ->
                outPart.outputStream().use { output -> copyStreamBuffered(input, output) }
            }
        }
    }

    private fun stageNeoGeoBios(parentDirRef: String, targetDir: File) {
        val romDirBios = File(targetDir, "neogeo.zip")
        val sysDirBios = File(context.filesDir, "bios/neogeo.zip").also { it.parentFile?.mkdirs() }
        if (romDirBios.exists() && romDirBios.length() > 0L &&
            sysDirBios.exists() && sysDirBios.length() > 0L
        ) return

        val dir = openParentDocumentDir(parentDirRef) ?: return
        val docBios = dir.findFile("neogeo.zip") ?: return
        if (!romDirBios.exists() || romDirBios.length() == 0L) {
            context.contentResolver.openInputStream(docBios.uri)?.use { input ->
                romDirBios.outputStream().use { output -> copyStreamBuffered(input, output) }
            }
        }
        if ((!sysDirBios.exists() || sysDirBios.length() == 0L) && romDirBios.isFile) {
            runCatching { romDirBios.copyTo(sysDirBios, overwrite = true) }
        }
    }

    private fun copyStreamBuffered(input: InputStream, output: OutputStream) {
        val buf = ByteArray(COPY_BUFFER_BYTES)
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            output.write(buf, 0, n)
        }
    }

    private fun pruneActiveRomCache(rootDir: File, keepDirName: String, maxBytes: Long) {
        val siblings = rootDir.listFiles()?.filter { it.isDirectory && it.name != keepDirName }.orEmpty()
        if (siblings.isEmpty()) return
        fun dirSize(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        var total = siblings.sumOf { dirSize(it) }
        if (total <= maxBytes) return
        val sortedOldest = siblings.sortedBy { it.lastModified() }
        for (dir in sortedOldest) {
            if (total <= maxBytes) break
            val sz = dirSize(dir)
            if (dir.deleteRecursively()) {
                total -= sz
            }
        }
    }

    private fun parseSampleRate(meta: String): Int {
        val parts = meta.split("|")
        return parts.getOrNull(4)?.toIntOrNull()?.coerceIn(22050, 48000) ?: 44100
    }

    private fun initAudioTrack(sampleRate: Int) {
        releaseAudioTrack()
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)
            .build()
            .apply { play() }
    }

    private fun releaseAudioTrack() {
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }

    private fun stageFormatSpecificCheats(
        rom: GameRom,
        cheats: List<CheatEntry>,
        systemDir: File,
        saveDir: File
    ) {
        val enabled = cheats.filter { it.enabled }
        when (rom.console) {
            ConsoleSystem.PS2 -> {
                val patchText = enabled
                    .filter { it.format == CheatFormat.PS2_PNACH }
                    .joinToString("\n\n") { cheat ->
                        "comment=${cheat.description}\n${cheat.code}"
                    }
                val targets = listOf(
                    File(saveDir, "cheats/${rom.crc32.uppercase()}.pnach"),
                    File(systemDir, "Play!/cheats/${rom.crc32.uppercase()}.pnach")
                )
                targets.forEach { target ->
                    if (patchText.isBlank()) {
                        target.delete()
                    } else {
                        target.parentFile?.mkdirs()
                        target.writeText(patchText)
                    }
                }
            }

            ConsoleSystem.WII_U -> {
                val generatedRoot = File(systemDir, "Cemu/customGraphicPacks/SuperRetroAuto")
                generatedRoot.deleteRecursively()
                enabled.filter {
                    it.format == CheatFormat.WIIU_GRAPHIC_PACK &&
                        it.code.contains("[Definition]", ignoreCase = true)
                }.forEachIndexed { index, cheat ->
                    val target = File(generatedRoot, "${rom.crc32}_$index/rules.txt")
                    target.parentFile?.mkdirs()
                    target.writeText(cheat.code)
                }
            }

            else -> Unit
        }
    }

    companion object {
        private const val COPY_BUFFER_BYTES = 1024 * 1024
        private const val MAX_ROM_CACHE_BYTES = 256L * 1024L * 1024L

        fun extractCandidatePrimaryStoragePath(uriString: String): String? {
            if (!uriString.startsWith("content://com.android.externalstorage.documents/")) return null
            val rawPath = runCatching { URI(uriString).rawPath }.getOrNull() ?: return null
            val encodedDocId = rawPath.substringAfter("/document/", "").ifBlank {
                rawPath.substringAfterLast('/')
            }
            if (encodedDocId.isBlank()) return null
            val decoded = runCatching {
                URLDecoder.decode(encodedDocId.replace("+", "%2B"), "UTF-8")
            }.getOrNull() ?: return null
            if (!decoded.startsWith("primary:")) return null
            val rel = decoded.removePrefix("primary:").trimStart('/')
            if (rel.isBlank()) return null
            val segments = rel.split('/')
            if (segments.any { it.isBlank() || it == "." || it == ".." }) return null
            return "/storage/emulated/0/$rel"
        }
    }
}
