package com.superretro.ultra.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.superretro.ultra.BuildConfig
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.CoreAvailability
import com.superretro.ultra.domain.model.CoreDescriptor
import com.superretro.ultra.domain.model.EngineArchitecture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

class CoreManager(private val context: Context) {

    private val downloadedCoresDir: File by lazy {
        File(context.filesDir, "cores").apply { mkdirs() }
    }

    private val externalCoresDir: File by lazy {
        File(context.filesDir, "external_cores").apply { mkdirs() }
    }

    private val biosDir: File by lazy {
        File(context.filesDir, "bios").apply { mkdirs() }
    }

    fun inspectAllConsoles(selectedCores: Map<String, String> = emptyMap()): List<CoreDescriptor> {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val corePackLibs = discoverCorePackLibraries()

        return ConsoleSystem.entries.map { console ->
            inspectSingleConsole(console, selectedCores[console.id], nativeDir, corePackLibs)
        }
    }

    fun resolveCoreForConsole(console: ConsoleSystem, preferredCoreId: String? = null): CoreDescriptor {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val corePackLibs = discoverCorePackLibraries()
        return inspectSingleConsole(console, preferredCoreId, nativeDir, corePackLibs)
    }

    private fun inspectSingleConsole(
        console: ConsoleSystem,
        preferredCoreId: String?,
        nativeDir: File,
        corePackLibs: Map<String, String>
    ): CoreDescriptor {
        // 1. User-selected downloaded core
        val preferredSpec = preferredCoreId?.let { DownloadableCoreCatalog.findById(it) }
            ?.takeIf { console in it.consoles }
        if (BuildConfig.DYNAMIC_CORES_ENABLED && preferredSpec != null) {
            val file = File(downloadedCoresDir, preferredSpec.libFileName)
            if (file.exists() && file.length() > 1024L) {
                return CoreDescriptor(
                    console = console,
                    availability = CoreAvailability.DOWNLOADED_READY,
                    resolvedSoPath = file.absolutePath,
                    activeCoreId = preferredSpec.id,
                    notes = "Core activo descargado: ${preferredSpec.displayName}"
                )
            }
        }

        // 2. Any downloaded core matching this console (recommended first)
        val consoleSpecs = DownloadableCoreCatalog.specsForConsole(console)
        val orderedSpecs = consoleSpecs.sortedByDescending { console in it.isRecommendedFor }
        for (spec in orderedSpecs) {
            if (!BuildConfig.DYNAMIC_CORES_ENABLED) break
            val file = File(downloadedCoresDir, spec.libFileName)
            if (file.exists() && file.length() > 1024L) {
                return CoreDescriptor(
                    console = console,
                    availability = CoreAvailability.DOWNLOADED_READY,
                    resolvedSoPath = file.absolutePath,
                    activeCoreId = spec.id,
                    notes = "Core descargado listo: ${spec.displayName}"
                )
            }
        }

        // 3. Embedded in nativeLibraryDir (MIT / commercial cores)
        val candidates = console.acceptedCoreLibs
        val embeddedFile = candidates.map { File(nativeDir, it) }.firstOrNull { it.exists() }
        if (embeddedFile != null) {
            return CoreDescriptor(
                console = console,
                availability = CoreAvailability.EMBEDDED_READY,
                resolvedSoPath = embeddedFile.absolutePath,
                activeCoreId = embeddedFile.name,
                notes = "Core nativo listo dentro del APK (${embeddedFile.name})"
            )
        }

        // 4. Installed Core-Pack APK
        val packMatch = candidates.firstNotNullOfOrNull { libName ->
            corePackLibs[libName]?.let { libName to it }
        }
        if (packMatch != null) {
            return CoreDescriptor(
                console = console,
                availability = CoreAvailability.CORE_PACK_INSTALLED,
                resolvedSoPath = packMatch.second,
                activeCoreId = packMatch.first,
                notes = "Core detectado desde Core-Pack (${packMatch.first})"
            )
        }

        // 5. Manually imported .so
        val externalFile = if (BuildConfig.DYNAMIC_CORES_ENABLED) {
            candidates.map { File(externalCoresDir, it) }.firstOrNull { it.exists() }
        } else null
        if (externalFile != null) {
            return CoreDescriptor(
                console = console,
                availability = CoreAvailability.IMPORTED_EXTERNAL,
                resolvedSoPath = externalFile.absolutePath,
                activeCoreId = externalFile.name,
                notes = "Core importado manualmente (${externalFile.name})"
            )
        }

        // 6. Available for download or Heavy module roadmap
        val downloadable = DownloadableCoreCatalog.recommendedSpecFor(console)
        if (downloadable != null) {
            return CoreDescriptor(
                console = console,
                availability = CoreAvailability.MISSING_INSTALL,
                resolvedSoPath = null,
                notes = if (BuildConfig.DYNAMIC_CORES_ENABLED) {
                    "Descarga '${downloadable.displayName}' desde la tienda de cores con 1 toque."
                } else {
                    "Instala un Core-Pack APK firmado que incluya '${downloadable.displayName}'."
                }
            )
        }

        val spec = HeavyModuleRegistry.specs[console]
        return CoreDescriptor(
            console = console,
            availability = CoreAvailability.HEAVY_MODULE_PLANNED,
            resolvedSoPath = null,
            notes = spec?.roadmapNote ?: "Módulo nativo ARM64/Vulkan en roadmap"
        )
    }

    data class ImportCoreResult(
        val success: Boolean,
        val message: String,
        val targetPath: String? = null
    )

    fun importCoreFromUri(uri: Uri, targetConsole: ConsoleSystem): ImportCoreResult {
        if (!BuildConfig.DYNAMIC_CORES_ENABLED) {
            return ImportCoreResult(
                false,
                "La versión Play Store solo admite núcleos incluidos en APKs Core-Pack firmados."
            )
        }
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return ImportCoreResult(false, "No se pudo leer el archivo seleccionado.")

            if (bytes.size < 20 || bytes[0] != 0x7F.toByte() ||
                bytes[1] != 'E'.code.toByte() || bytes[2] != 'L'.code.toByte() || bytes[3] != 'F'.code.toByte()
            ) {
                return ImportCoreResult(false, "El archivo no es una librería ELF (.so) válida.")
            }

            val machine = (bytes[18].toInt() and 0xFF) or ((bytes[19].toInt() and 0xFF) shl 8)
            val deviceAbis = Build.SUPPORTED_ABIS.toList()
            val machineLabel = when (machine) {
                183 -> "arm64-v8a"
                40 -> "armeabi-v7a"
                62 -> "x86_64"
                else -> "desconocida ($machine)"
            }
            if (machineLabel !in deviceAbis && machine != 183) {
                return ImportCoreResult(
                    false,
                    "Arquitectura incompatible ($machineLabel). Este dispositivo requiere ${deviceAbis.firstOrNull()}."
                )
            }

            val dest = File(externalCoresDir, targetConsole.recommendedCoreLib)
            dest.writeBytes(bytes)
            dest.setExecutable(true, true)

            ImportCoreResult(
                success = true,
                message = "Core $machineLabel guardado en ${dest.name}.",
                targetPath = dest.absolutePath
            )
        } catch (e: Exception) {
            ImportCoreResult(false, "Error al importar core: ${e.message}")
        }
    }

    fun importBiosFromUri(uri: Uri, fileName: String): ImportCoreResult {
        return try {
            val safeName = File(fileName).name.ifBlank { "bios.bin" }
            val dest = File(biosDir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return ImportCoreResult(false, "No se pudo leer el archivo BIOS.")
            ImportCoreResult(true, "BIOS '$safeName' guardada en files/bios (${dest.length() / 1024} KB).", dest.absolutePath)
        } catch (e: Exception) {
            ImportCoreResult(false, "Error al importar BIOS: ${e.message}")
        }
    }

    fun listInstalledBios(): List<String> {
        val list = biosDir.listFiles()?.filter { it.isFile }?.map { it.name }?.sorted().orEmpty()
        return if (hasDolphinSysAssets()) list + "dolphin-emu/Sys ✓" else list
    }

    fun hasDolphinSysAssets(): Boolean {
        val gcDir = File(biosDir, "dolphin-emu/Sys/GC")
        return gcDir.isDirectory && File(gcDir, "dsp_coef.bin").isFile
    }

    fun biosRequirementHint(console: ConsoleSystem): String? =
        Companion.biosRequirementHint(console)

    suspend fun ensureDolphinSysAssets(forceRefresh: Boolean = false): Result<String> =
        withContext(Dispatchers.IO) {
            val targetSysDir = File(biosDir, "dolphin-emu/Sys")
            if (!forceRefresh && hasDolphinSysAssets()) {
                return@withContext Result.success(targetSysDir.absolutePath)
            }

            val zipTmp = File(biosDir, ".tmp_dolphin_sys.zip")
            var conn: HttpURLConnection? = null
            try {
                val url = URL(DOLPHIN_SYS_URL)
                require(url.protocol.equals("https", ignoreCase = true)) {
                    "Solo se permiten descargas HTTPS"
                }
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 25000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "SuperRetroUltra/1.2 (Android)")
                }
                conn = connection
                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${connection.responseCode} al descargar Dolphin Sys")
                }
                if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                    throw IllegalStateException("Redirección no segura al descargar Dolphin Sys")
                }

                var downloaded = 0L
                connection.inputStream.use { input ->
                    zipTmp.outputStream().use { output ->
                        val buf = ByteArray(16384)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            downloaded += n
                            if (downloaded > MAX_DOLPHIN_SYS_ZIP_BYTES) {
                                throw IllegalStateException("El paquete Dolphin Sys excede el límite seguro")
                            }
                            output.write(buf, 0, n)
                        }
                    }
                }

                targetSysDir.mkdirs()
                val canonicalRoot = targetSysDir.canonicalFile
                var extractedCount = 0
                ZipInputStream(zipTmp.inputStream().buffered()).use { zis ->
                    val buffer = ByteArray(16384)
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val relPath = normalizeDolphinSysEntryPath(entry.name)
                            if (relPath != null) {
                                val outFile = File(canonicalRoot, relPath).canonicalFile
                                if (!outFile.path.startsWith(canonicalRoot.path + File.separator)) {
                                    throw SecurityException("Ruta inválida en ZIP: ${entry.name}")
                                }
                                outFile.parentFile?.mkdirs()
                                outFile.outputStream().use { out ->
                                    while (true) {
                                        val count = zis.read(buffer)
                                        if (count <= 0) break
                                        out.write(buffer, 0, count)
                                    }
                                }
                                ++extractedCount
                            }
                        }
                        entry = zis.nextEntry
                    }
                }
                zipTmp.delete()

                if (extractedCount == 0 || !hasDolphinSysAssets()) {
                    throw IllegalStateException("No se encontraron assets válidos en Dolphin.zip")
                }
                Result.success("Dolphin Sys instalado ($extractedCount archivos en dolphin-emu/Sys).")
            } catch (e: Exception) {
                zipTmp.delete()
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    private fun discoverCorePackLibraries(): Map<String, String> {
        val discovered = mutableMapOf<String, String>()
        val pm = context.packageManager

        fun indexNativeDir(nativeLibDir: String?) {
            if (nativeLibDir.isNullOrBlank()) return
            val dir = File(nativeLibDir)
            dir.listFiles()?.filter { it.extension == "so" }?.forEach { soFile ->
                discovered[soFile.name] = soFile.absolutePath
            }
        }

        try {
            val services = pm.queryIntentServices(
                Intent(ACTION_COREPACK_PROVIDER),
                PackageManager.GET_META_DATA
            )
            for (info in services) {
                val pkgName = info.serviceInfo?.packageName ?: continue
                if (pkgName != context.packageName &&
                    pm.checkSignatures(context.packageName, pkgName) != PackageManager.SIGNATURE_MATCH
                ) {
                    continue
                }
                indexNativeDir(info.serviceInfo?.applicationInfo?.nativeLibraryDir)
            }
        } catch (_: Exception) {
        }

        return discovered
    }

    companion object {
        const val ACTION_COREPACK_PROVIDER = "com.superretro.corepack.PROVIDER"
        const val DOLPHIN_SYS_URL = "https://buildbot.libretro.com/assets/system/Dolphin.zip"
        private const val MAX_DOLPHIN_SYS_ZIP_BYTES = 24L * 1024L * 1024L

        fun normalizeDolphinSysEntryPath(rawEntryName: String): String? {
            val normalized = rawEntryName.replace('\\', '/').trimStart('/')
            if (normalized.isBlank() || normalized.endsWith('/')) return null
            val rel = when {
                normalized.startsWith("dolphin-emu/Sys/", ignoreCase = true) ->
                    normalized.substring("dolphin-emu/Sys/".length)
                normalized.startsWith("Sys/", ignoreCase = true) ->
                    normalized.substring("Sys/".length)
                else -> return null
            }
            if (rel.isBlank()) return null
            val segments = rel.split('/')
            if (segments.any { it.isBlank() || it == "." || it == ".." }) return null
            val fileName = segments.last().lowercase()
            if (fileName.endsWith(".so") || fileName.contains(".so.")) return null
            return rel
        }

        fun biosRequirementHint(console: ConsoleSystem): String? = when (console) {
            ConsoleSystem.PS1 ->
                "BIOS opcional: scph1001.bin / scph5501.bin (PCSX-ReARMed incluye HLE integrada; SwanStation requiere BIOS)."
            ConsoleSystem.SEGA_CD ->
                "Requiere BIOS Sega CD en 'Importar BIOS': bios_CD_U.bin, bios_CD_E.bin o bios_CD_J.bin."
            ConsoleSystem.SATURN ->
                "BIOS recomendada: sega_101.bin (JP) / mpr-17933.bin (US/EU) en 'Importar BIOS'."
            ConsoleSystem.DREAMCAST ->
                "BIOS opcional/recomendada: dc_boot.bin y dc_flash.bin (o HLE integrada en Flycast)."
            ConsoleSystem.NDS ->
                "BIOS opcional para DSi/arranque directo: bios7.bin, bios9.bin y firmware.bin."
            ConsoleSystem.GAMECUBE, ConsoleSystem.WII ->
                "Requiere carpeta dolphin-emu/Sys (fuentes/DSP abiertas; se descarga con 1 toque o al iniciar juego)."
            ConsoleSystem.WII_U ->
                "Archivos .wua/.rpx cargan directo; discos .wud/.wux requieren tus claves legales en cemu/keys.txt."
            else -> null
        }
    }
}
