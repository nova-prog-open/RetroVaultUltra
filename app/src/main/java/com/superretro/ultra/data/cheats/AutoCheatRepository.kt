package com.superretro.ultra.data.cheats

import android.content.Context
import android.net.Uri
import com.superretro.ultra.data.db.SuperRetroDbHelper
import com.superretro.ultra.data.scanner.RomHeaderReader
import com.superretro.ultra.data.scanner.RomLibraryScanner
import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.CheatFormat
import com.superretro.ultra.domain.model.CheatSource
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.GameRom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

data class AutoCheatFetchResult(
    val success: Boolean,
    val retrievedCount: Int,
    val message: String,
    val cheats: List<CheatEntry>
)

class AutoCheatRepository(
    private val context: Context,
    private val db: SuperRetroDbHelper
) {

    private data class GitTreeEntry(val path: String, val sha: String, val type: String)

    private val memoryIndexes = ConcurrentHashMap<String, List<String>>()

    private val offlinePackFile: File by lazy {
        File(context.filesDir, "cheats/libretro_cheats.zip")
    }

    private val indexCacheDir: File by lazy {
        File(context.cacheDir, "cheat_index").apply { mkdirs() }
    }

    fun hasOfflineCheatPack(): Boolean =
        offlinePackFile.isFile && offlinePackFile.length() > 1024L * 1024L

    fun ensureBuiltinCheatsSeeded() {
        val existing = db.getCheatsForRom(RomLibraryScanner.BUILTIN_ROM_ID)
        if (existing.isEmpty()) {
            db.upsertCheats(buildStarBlasterBuiltinCheats(CheatSource.BUILTIN))
        }
    }

    fun getCheatsForRom(romId: String): List<CheatEntry> = db.getCheatsForRom(romId)

    fun getAllCheats(): List<CheatEntry> = db.getAllCheats()

    fun toggleCheat(cheatId: String, enabled: Boolean) {
        db.setCheatEnabled(cheatId, enabled)
    }

    fun deleteCheat(cheatId: String) {
        db.deleteCheat(cheatId)
    }

    fun addManualCheat(rom: GameRom, description: String, code: String): CheatEntry {
        val entry = CheatEntry(
            id = "manual_${UUID.randomUUID()}",
            romId = rom.id,
            romHash = rom.crc32,
            description = description.trim().ifBlank { "Truco Personalizado" },
            code = code.trim(),
            format = rom.console.cheatFormat,
            enabled = true,
            source = CheatSource.MANUAL
        )
        db.upsertCheats(listOf(entry))
        return entry
    }

    fun importCheatFileText(rom: GameRom, rawText: String): List<CheatEntry> {
        val parsed = CheatParser.parseAuto(
            content = rawText,
            romId = rom.id,
            romHash = rom.crc32,
            preferredFormat = rom.console.cheatFormat,
            source = CheatSource.IMPORTED
        )
        if (parsed.isNotEmpty()) {
            db.upsertCheats(parsed)
        }
        return parsed
    }

    suspend fun downloadOfflineCheatPack(onProgress: (Int) -> Unit = {}): Result<String> =
        withContext(Dispatchers.IO) {
            offlinePackFile.parentFile?.mkdirs()
            val tmpFile = File(offlinePackFile.parentFile, ".tmp_libretro_cheats.zip")
            var conn: HttpURLConnection? = null
            try {
                val url = URL(LIBRETRO_CHEATS_PACK_URL)
                require(url.protocol.equals("https", ignoreCase = true)) {
                    "Solo se permiten descargas HTTPS"
                }
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "RetroVaultUltra/1.2 (Android)")
                }
                conn = connection
                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${connection.responseCode} al descargar cheats.zip")
                }
                if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                    throw IllegalStateException("Redirección no segura")
                }
                val total = connection.contentLengthLong.coerceAtLeast(0L)
                if (total > MAX_OFFLINE_PACK_BYTES) {
                    throw IllegalStateException("El paquete de cheats supera el límite seguro")
                }

                var downloaded = 0L
                var lastPct = -1
                connection.inputStream.use { input ->
                    tmpFile.outputStream().use { out ->
                        val buf = ByteArray(16384)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            downloaded += n
                            if (downloaded > MAX_OFFLINE_PACK_BYTES) {
                                throw IllegalStateException("El paquete descargado excede 80 MB")
                            }
                            if (total > 0L) {
                                val pct = ((downloaded * 95L) / total).toInt().coerceIn(0, 95)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }

                val chtCount = ZipFile(tmpFile).use { zip ->
                    var count = 0
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (!entry.isDirectory && entry.name.endsWith(".cht", ignoreCase = true)) {
                            ++count
                        }
                    }
                    count
                }
                if (chtCount < 100) {
                    throw IllegalStateException("Archivo cheats.zip inválido ($chtCount archivos)")
                }

                if (offlinePackFile.exists()) offlinePackFile.delete()
                if (!tmpFile.renameTo(offlinePackFile)) {
                    tmpFile.copyTo(offlinePackFile, overwrite = true)
                    tmpFile.delete()
                }
                onProgress(100)
                Result.success("Base Offline lista ($chtCount juegos de trucos sin internet).")
            } catch (e: Exception) {
                tmpFile.delete()
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun autoFetchCheatsForRom(rom: GameRom): AutoCheatFetchResult = withContext(Dispatchers.IO) {
        if (rom.isBuiltin) {
            val cloudPack = buildStarBlasterBuiltinCheats(CheatSource.CLOUD_AUTO)
            db.upsertCheats(cloudPack)
            return@withContext AutoCheatFetchResult(
                success = true,
                retrievedCount = cloudPack.size,
                message = "Se sincronizaron ${cloudPack.size} cheats oficiales desde la nube para ${rom.cleanTitle}.",
                cheats = db.getCheatsForRom(rom.id)
            )
        }

        if (rom.console == ConsoleSystem.PS2) {
            fetchPs2Patches(rom)?.let { return@withContext it }
        }
        if (rom.console == ConsoleSystem.WII_U) {
            fetchWiiUGraphicPacks(rom)?.let { return@withContext it }
        }
        if (rom.console == ConsoleSystem.GAMECUBE || rom.console == ConsoleSystem.WII) {
            fetchGameCubeOrWiiGecko(rom)?.let { return@withContext it }
        }

        val queryTitles = buildQueryTitles(rom)
        if (rom.console == ConsoleSystem.N3DS) {
            fetch3dsCtrpfCheats(rom, queryTitles)?.let { return@withContext it }
        }

        val systemDir = rom.console.cheatDbDirectory()
        lookupInOfflinePack(rom, systemDir, queryTitles)?.let { return@withContext it }

        val systemDirEnc = encodeUrlPathSegment(systemDir)
        for (titleVariant in queryTitles) {
            val fileEnc = encodeUrlPathSegment("$titleVariant.cht")
            val url = "https://raw.githubusercontent.com/libretro/libretro-database/master/cht/$systemDirEnc/$fileEnc"
            val text = downloadText(url)
            if (!text.isNullOrBlank()) {
                val parsed = CheatParser.parseLibretroCht(
                    content = text,
                    romId = rom.id,
                    romHash = rom.crc32,
                    source = CheatSource.CLOUD_AUTO
                )
                if (parsed.isNotEmpty()) {
                    db.upsertCheats(parsed)
                    return@withContext AutoCheatFetchResult(
                        success = true,
                        retrievedCount = parsed.size,
                        message = "Descargados ${parsed.size} cheats para ${rom.cleanTitle} (CRC ${rom.crc32}).",
                        cheats = db.getCheatsForRom(rom.id)
                    )
                }
            }
        }

        val indexedFiles = readOrFetchIndex("libretro_$systemDir") {
            fetchLibretroCheatIndex(systemDir)
        }
        val matchedFile = CheatFileMatcher.findBest(queryTitles, indexedFiles)
        if (matchedFile != null) {
            val fileEnc = encodeUrlPathSegment(matchedFile)
            val url = "https://raw.githubusercontent.com/libretro/libretro-database/master/cht/$systemDirEnc/$fileEnc"
            val text = downloadText(url)
            if (!text.isNullOrBlank()) {
                val parsed = CheatParser.parseLibretroCht(
                    content = text,
                    romId = rom.id,
                    romHash = rom.crc32,
                    source = CheatSource.CLOUD_AUTO
                )
                if (parsed.isNotEmpty()) {
                    db.upsertCheats(parsed)
                    return@withContext AutoCheatFetchResult(
                        success = true,
                        retrievedCount = parsed.size,
                        message = "Coincidencia inteligente '$matchedFile': ${parsed.size} cheats descargados.",
                        cheats = db.getCheatsForRom(rom.id)
                    )
                }
            }
        }

        val existing = db.getCheatsForRom(rom.id)
        if (existing.isNotEmpty()) {
            return@withContext AutoCheatFetchResult(
                success = true,
                retrievedCount = existing.size,
                message = "Mostrando ${existing.size} cheats cacheados localmente para ${rom.cleanTitle}.",
                cheats = existing
            )
        }

        AutoCheatFetchResult(
            success = false,
            retrievedCount = 0,
            message = "No se encontró coincidencia automática en la nube para '${rom.cleanTitle}' (${rom.console.shortTag}). Puedes importar un ${rom.console.cheatFormat.extension} manual gratis.",
            cheats = emptyList()
        )
    }

    private fun buildQueryTitles(rom: GameRom): List<String> {
        val headerTitle = if (rom.console == ConsoleSystem.SNES || rom.console == ConsoleSystem.MEGA_DRIVE) {
            runCatching {
                openRomInputStream(rom)?.use { stream ->
                    RomHeaderReader.extractInternalTitle(stream, rom.fileSizeBytes, rom.console)
                }
            }.getOrNull()
        } else null

        val seeds = listOfNotNull(rom.title, rom.cleanTitle, headerTitle)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val candidates = linkedSetOf<String>()
        seeds.forEach { base ->
            candidates += base
            candidates += "$base (USA)"
            candidates += "$base (USA, Europe)"
        }
        return candidates.toList()
    }

    private fun openRomInputStream(rom: GameRom): InputStream? {
        if (rom.isBuiltin || rom.uriOrPath.startsWith("builtin://")) return null
        return if (rom.uriOrPath.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(rom.uriOrPath))
        } else {
            File(rom.uriOrPath).takeIf { it.isFile }?.inputStream()
        }
    }

    private fun lookupInOfflinePack(
        rom: GameRom,
        systemDir: String,
        queryTitles: List<String>
    ): AutoCheatFetchResult? {
        if (!hasOfflineCheatPack()) return null
        return runCatching {
            ZipFile(offlinePackFile).use { zip ->
                val byFileName = mutableMapOf<String, String>()
                val prefixWithCht = "cht/$systemDir/"
                val prefixPlain = "$systemDir/"
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory || !entry.name.endsWith(".cht", ignoreCase = true)) continue
                    val normalized = entry.name.replace('\\', '/').trimStart('/')
                    val relName = when {
                        normalized.startsWith(prefixWithCht, ignoreCase = true) ->
                            normalized.substring(prefixWithCht.length)
                        normalized.startsWith(prefixPlain, ignoreCase = true) ->
                            normalized.substring(prefixPlain.length)
                        else -> null
                    } ?: continue
                    if (!relName.contains('/')) {
                        byFileName[relName] = entry.name
                    }
                }
                if (byFileName.isEmpty()) return@use null

                val directMatch = queryTitles
                    .map { "$it.cht" }
                    .firstOrNull { candidate -> byFileName.keys.any { it.equals(candidate, ignoreCase = true) } }
                    ?.let { wanted -> byFileName.keys.first { it.equals(wanted, ignoreCase = true) } }
                val matchedName = directMatch
                    ?: CheatFileMatcher.findBest(queryTitles, byFileName.keys.toList())
                    ?: return@use null

                val zipEntry = zip.getEntry(byFileName[matchedName]) ?: return@use null
                val rawText = zip.getInputStream(zipEntry).bufferedReader().use { it.readText() }
                val parsed = CheatParser.parseLibretroCht(
                    content = rawText,
                    romId = rom.id,
                    romHash = rom.crc32,
                    source = CheatSource.CLOUD_AUTO
                )
                if (parsed.isEmpty()) return@use null
                db.upsertCheats(parsed)
                AutoCheatFetchResult(
                    success = true,
                    retrievedCount = parsed.size,
                    message = "Base Offline '$matchedName': ${parsed.size} cheats cargados.",
                    cheats = db.getCheatsForRom(rom.id)
                )
            }
        }.getOrNull()
    }

    private fun fetchGameCubeOrWiiGecko(rom: GameRom): AutoCheatFetchResult? {
        val gameId = runCatching {
            openRomInputStream(rom)?.use { stream ->
                RomHeaderReader.extractDiscGameId(stream, rom.fileName, rom.console)
            }
        }.getOrNull() ?: RomHeaderReader.extractGameIdFromFileName(rom.fileName) ?: return null

        val url = "https://codes.rc24.xyz/txt.php?txt=${encodeUrlPathSegment(gameId)}"
        val text = downloadText(url) ?: return null
        val parsed = CheatParser.parseGeckoTxt(text, rom.id, rom.crc32, CheatSource.CLOUD_AUTO)
        if (parsed.isEmpty()) return null
        db.upsertCheats(parsed)
        return AutoCheatFetchResult(
            success = true,
            retrievedCount = parsed.size,
            message = "GeckoCodes ($gameId): ${parsed.size} cheats descargados.",
            cheats = db.getCheatsForRom(rom.id)
        )
    }

    private fun fetch3dsCtrpfCheats(rom: GameRom, queryTitles: List<String>): AutoCheatFetchResult? {
        val allPaths = readOrFetchIndex("3ds_ctrpf") {
            val root = fetchGitTree("JourneyOver/CTRPF-AR-CHEAT-CODES", "master")
            val cheatsSha = root.firstOrNull { it.type == "tree" && it.path == "Cheats" }?.sha
                ?: return@readOrFetchIndex emptyList()
            fetchGitTree("JourneyOver/CTRPF-AR-CHEAT-CODES", cheatsSha, recursive = true)
                .filter { it.type == "blob" && it.path.endsWith(".txt", ignoreCase = true) }
                .map { it.path }
        }
        if (allPaths.isEmpty()) return null
        val folderNames = allPaths.map { it.substringBefore('/') }.distinct()
        val matchedFolder = CheatFileMatcher.findBest(queryTitles, folderNames) ?: return null
        val targetPath = allPaths.firstOrNull { it.startsWith("$matchedFolder/") } ?: return null
        val encodedPath = targetPath.split('/').joinToString("/") { encodeUrlPathSegment(it) }
        val text = downloadText(
            "https://raw.githubusercontent.com/JourneyOver/CTRPF-AR-CHEAT-CODES/master/Cheats/$encodedPath"
        ) ?: return null
        val parsed = CheatParser.parse3dsCtrpfTxt(text, rom.id, rom.crc32, CheatSource.CLOUD_AUTO)
        if (parsed.isEmpty()) return null
        db.upsertCheats(parsed)
        return AutoCheatFetchResult(
            success = true,
            retrievedCount = parsed.size,
            message = "CTRPF 3DS ('$matchedFolder'): ${parsed.size} cheats descargados.",
            cheats = db.getCheatsForRom(rom.id)
        )
    }

    private fun fetchPs2Patches(rom: GameRom): AutoCheatFetchResult? {
        val crc = rom.crc32.uppercase()
        val index = readOrFetchIndex("pcsx2_patches") {
            val root = fetchGitTree("PCSX2/pcsx2_patches", "main")
            val patchesSha = root.firstOrNull { it.type == "tree" && it.path == "patches" }?.sha
                ?: return@readOrFetchIndex emptyList()
            fetchGitTree("PCSX2/pcsx2_patches", patchesSha)
                .map { it.path }
                .filter { it.endsWith(".pnach", ignoreCase = true) }
        }
        val fileName = index.firstOrNull {
            it.equals("$crc.pnach", ignoreCase = true) ||
                it.endsWith("_$crc.pnach", ignoreCase = true)
        } ?: return null
        val text = downloadText(
            "https://raw.githubusercontent.com/PCSX2/pcsx2_patches/main/patches/${encodeUrlPathSegment(fileName)}"
        ) ?: return null
        val parsed = CheatParser.parsePs2Pnach(
            text,
            rom.id,
            rom.crc32,
            CheatSource.CLOUD_AUTO
        )
        if (parsed.isEmpty()) return null
        db.upsertCheats(parsed)
        return AutoCheatFetchResult(
            success = true,
            retrievedCount = parsed.size,
            message = "Descargados ${parsed.size} parches PS2 oficiales para CRC $crc.",
            cheats = db.getCheatsForRom(rom.id)
        )
    }

    private fun fetchWiiUGraphicPacks(rom: GameRom): AutoCheatFetchResult? {
        val rules = readOrFetchIndex("cemu_rules") {
            val root = fetchGitTree("cemu-project/cemu_graphic_packs", "master")
            val srcSha = root.firstOrNull { it.type == "tree" && it.path == "src" }?.sha
                ?: return@readOrFetchIndex emptyList()
            fetchGitTree("cemu-project/cemu_graphic_packs", srcSha, recursive = true)
                .map { it.path }
                .filter { it.endsWith("/rules.txt", ignoreCase = true) }
        }
        val gameRoots = rules.map { it.substringBefore('/') }.distinct()
        val matchedRoot = CheatFileMatcher.findBest(listOf(rom.cleanTitle, rom.title), gameRoots)
            ?: return null
        val selectedRules = rules.filter { it.startsWith("$matchedRoot/") }.take(MAX_WIIU_RULE_FILES)
        val parsed = selectedRules.flatMap { path ->
            val encodedPath = path.split('/').joinToString("/") { encodeUrlPathSegment(it) }
            val text = downloadText(
                "https://raw.githubusercontent.com/cemu-project/cemu_graphic_packs/master/src/$encodedPath"
            ) ?: return@flatMap emptyList()
            CheatParser.parseWiiUGraphicPack(text, rom.id, rom.crc32, CheatSource.CLOUD_AUTO)
        }.distinctBy { it.id }
        if (parsed.isEmpty()) return null
        db.upsertCheats(parsed)
        return AutoCheatFetchResult(
            success = true,
            retrievedCount = parsed.size,
            message = "Descargados ${parsed.size} presets/mods Wii U para '$matchedRoot'.",
            cheats = db.getCheatsForRom(rom.id)
        )
    }

    private fun fetchLibretroCheatIndex(systemDirectory: String): List<String> {
        val root = fetchGitTree("libretro/libretro-database", "master")
        val cheatRootSha = root.firstOrNull { it.type == "tree" && it.path == "cht" }?.sha
            ?: return emptyList()
        val systems = fetchGitTree("libretro/libretro-database", cheatRootSha)
        val systemSha = systems.firstOrNull {
            it.type == "tree" && it.path.equals(systemDirectory, ignoreCase = true)
        }?.sha ?: return emptyList()
        return fetchGitTree("libretro/libretro-database", systemSha)
            .map { it.path }
            .filter { it.endsWith(".cht", ignoreCase = true) }
    }

    private fun readOrFetchIndex(cacheKey: String, loader: () -> List<String>): List<String> {
        memoryIndexes[cacheKey]?.takeIf { it.isNotEmpty() }?.let { return it }

        val safeName = cacheKey.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".txt"
        val cacheFile = File(indexCacheDir, safeName)
        if (cacheFile.isFile &&
            System.currentTimeMillis() - cacheFile.lastModified() < INDEX_CACHE_TTL_MS
        ) {
            val cached = runCatching { cacheFile.readLines() }.getOrDefault(emptyList())
                .filter { it.isNotBlank() }
            if (cached.isNotEmpty()) {
                memoryIndexes[cacheKey] = cached
                return cached
            }
        }

        val fetched = loader().filter { it.isNotBlank() }
        if (fetched.isNotEmpty()) {
            memoryIndexes[cacheKey] = fetched
            runCatching {
                val tmp = File(indexCacheDir, "$safeName.tmp")
                tmp.writeText(fetched.joinToString("\n"))
                if (cacheFile.exists()) cacheFile.delete()
                if (!tmp.renameTo(cacheFile)) {
                    tmp.copyTo(cacheFile, overwrite = true)
                    tmp.delete()
                }
            }
        }
        return fetched
    }

    private fun fetchGitTree(repository: String, tree: String, recursive: Boolean = false): List<GitTreeEntry> {
        val suffix = if (recursive) "?recursive=1" else ""
        val json = downloadText("https://api.github.com/repos/$repository/git/trees/$tree$suffix")
            ?: return emptyList()
        return runCatching {
            val array = JSONObject(json).optJSONArray("tree") ?: return@runCatching emptyList()
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        GitTreeEntry(
                            path = item.optString("path"),
                            sha = item.optString("sha"),
                            type = item.optString("type")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun downloadText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 12000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RetroVaultUltra/1.2 (Android)")
                if (urlStr.contains("api.github.com")) {
                    setRequestProperty("Accept", "application/vnd.github+json")
                }
            }
            if (conn.responseCode in 200..299 && conn.contentLengthLong <= MAX_CHEAT_BYTES) {
                conn.inputStream.bufferedReader().use { reader ->
                    val output = StringBuilder()
                    val buffer = CharArray(8192)
                    while (true) {
                        val count = reader.read(buffer)
                        if (count <= 0) break
                        output.append(buffer, 0, count)
                        if (output.length > MAX_CHEAT_CHARS) return null
                    }
                    output.toString()
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun encodeUrlPathSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8")
            .replace("+", "%20")
            .replace("%28", "(")
            .replace("%29", ")")
    }

    private fun buildStarBlasterBuiltinCheats(source: CheatSource): List<CheatEntry> {
        val romId = RomLibraryScanner.BUILTIN_ROM_ID
        val hash = RomLibraryScanner.BUILTIN_CRC32
        return listOf(
            CheatEntry(
                id = "${romId}_god_shield",
                romId = romId,
                romHash = hash,
                description = "Escudo Invencible (Aura Dorada)",
                code = "SR16-SHIELD-GOD",
                format = CheatFormat.LIBRETRO_CHT,
                enabled = false,
                source = source
            ),
            CheatEntry(
                id = "${romId}_rapid_fire",
                romId = romId,
                romHash = hash,
                description = "Láser Triple Rápido",
                code = "SR16-RAPID-FIRE",
                format = CheatFormat.LIBRETRO_CHT,
                enabled = false,
                source = source
            ),
            CheatEntry(
                id = "${romId}_lives_99",
                romId = romId,
                romHash = hash,
                description = "99 Vidas Infinitas",
                code = "SR16-LIVES-99",
                format = CheatFormat.LIBRETRO_CHT,
                enabled = false,
                source = source
            ),
            CheatEntry(
                id = "${romId}_score_10x",
                romId = romId,
                romHash = hash,
                description = "Multiplicador de Puntos x10",
                code = "SR16-SCORE-10X",
                format = CheatFormat.LIBRETRO_CHT,
                enabled = false,
                source = source
            ),
            CheatEntry(
                id = "${romId}_slow_mo",
                romId = romId,
                romHash = hash,
                description = "Enemigos en Cámara Lenta",
                code = "SR16-SLOW-MO",
                format = CheatFormat.LIBRETRO_CHT,
                enabled = false,
                source = source
            )
        )
    }

    companion object {
        private const val LIBRETRO_CHEATS_PACK_URL =
            "https://buildbot.libretro.com/assets/frontend/cheats.zip"
        private const val MAX_CHEAT_BYTES = 4L * 1024L * 1024L
        private const val MAX_CHEAT_CHARS = 4 * 1024 * 1024
        private const val MAX_OFFLINE_PACK_BYTES = 80L * 1024L * 1024L
        private const val INDEX_CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
        private const val MAX_WIIU_RULE_FILES = 20
    }
}
