package com.superretro.ultra.data.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.superretro.ultra.data.scanner.RomHeaderReader
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.GameRom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class BoxArtRepository(private val context: Context) {

    private val boxArtDir: File by lazy {
        File(context.filesDir, "boxart").apply { mkdirs() }
    }

    private val indexCacheDir: File by lazy {
        File(context.cacheDir, "boxart_index").apply { mkdirs() }
    }

    private val memoryCache = object : LruCache<String, Bitmap>(64) {}
    private val inFlightLocks = ConcurrentHashMap<String, Mutex>()
    private val indexLocks = ConcurrentHashMap<ConsoleSystem, Mutex>()
    private val failedRomIds = ConcurrentHashMap.newKeySet<String>()
    private val fetchSemaphore = Semaphore(4)

    private val _boxArtPaths = MutableStateFlow<Map<String, String>>(emptyMap())
    val boxArtPaths: StateFlow<Map<String, String>> = _boxArtPaths.asStateFlow()

    init {
        refreshCachedMap()
    }

    fun refreshCachedMap() {
        val map = mutableMapOf<String, String>()
        boxArtDir.listFiles()?.forEach { file ->
            if (file.isFile && file.extension == "png" && file.length() > 128L) {
                map[file.nameWithoutExtension] = file.absolutePath
            }
        }
        _boxArtPaths.value = map
    }

    fun clearFailedCache() {
        failedRomIds.clear()
    }

    fun getLocalFileForRom(romId: String): File =
        File(boxArtDir, "${safeKey(romId)}.png")

    suspend fun ensureBoxArtForRom(rom: GameRom, forceRetry: Boolean = false): String? =
        withContext(Dispatchers.IO) {
            if (rom.isBuiltin) return@withContext null
            val key = safeKey(rom.id)
            val localFile = getLocalFileForRom(rom.id)
            if (localFile.exists() && localFile.length() > 128L) {
                publishPath(rom.id, localFile.absolutePath)
                return@withContext localFile.absolutePath
            }
            if (!forceRetry && key in failedRomIds) return@withContext null

            val mutex = inFlightLocks.getOrPut(key) { Mutex() }
            mutex.withLock {
                if (localFile.exists() && localFile.length() > 128L) {
                    publishPath(rom.id, localFile.absolutePath)
                    return@withLock localFile.absolutePath
                }

                fetchSemaphore.withPermit {
                    val repo = BoxArtMatcher.libretroRepoName(rom.console) ?: return@withPermit null
                    val queryTitles = buildQueryTitles(rom)

                    // 1. Try direct candidate URLs first (fast path)
                    val directUrls = BoxArtMatcher.buildDirectCandidateUrls(rom.console, queryTitles)
                    for (url in directUrls) {
                        if (downloadAndSaveScaledPng(url, localFile)) {
                            publishPath(rom.id, localFile.absolutePath)
                            return@withPermit localFile.absolutePath
                        }
                    }

                    // 2. Fall back to cached GitHub tree index + fuzzy match (handles 8.3 & Spanish/PAL titles)
                    val indexNames = getOrFetchConsoleIndex(rom.console, repo)
                    val matchedFile = BoxArtMatcher.findBestFuzzyMatch(queryTitles, indexNames)
                    if (matchedFile != null) {
                        val url = BoxArtMatcher.buildBoxArtUrl(repo, matchedFile)
                        if (downloadAndSaveScaledPng(url, localFile)) {
                            publishPath(rom.id, localFile.absolutePath)
                            return@withPermit localFile.absolutePath
                        }
                    }

                    failedRomIds += key
                    null
                }
            }
        }

    suspend fun batchDownloadMissingBoxArt(
        roms: List<GameRom>,
        onProgress: (done: Int, total: Int) -> Unit
    ): Int = coroutineScope {
        clearFailedCache()
        val targets = roms.filter { !it.isBuiltin && !getLocalFileForRom(it.id).exists() }
        if (targets.isEmpty()) {
            onProgress(0, 0)
            return@coroutineScope 0
        }
        val total = targets.size
        val doneCounter = AtomicInteger(0)
        val successCounter = AtomicInteger(0)

        targets.map { rom ->
            async(Dispatchers.IO) {
                val path = ensureBoxArtForRom(rom, forceRetry = true)
                if (path != null) successCounter.incrementAndGet()
                val done = doneCounter.incrementAndGet()
                if (done % 4 == 0 || done == total) {
                    onProgress(done, total)
                }
            }
        }.awaitAll()

        // Reconcile the flow with disk after concurrent downloads so a late
        // writer cannot hide paths published by another coroutine.
        refreshCachedMap()
        successCounter.get()
    }

    private fun buildQueryTitles(rom: GameRom): List<String> {
        val titles = linkedSetOf<String>()
        titles += rom.cleanTitle
        titles += rom.title

        if (rom.cleanTitle.length <= 12 &&
            (rom.console == ConsoleSystem.SNES || rom.console == ConsoleSystem.MEGA_DRIVE) &&
            rom.uriOrPath.startsWith("content://")
        ) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(rom.uriOrPath))?.use { stream ->
                    RomHeaderReader.extractInternalTitle(stream, rom.fileSizeBytes, rom.console)
                }
            }.getOrNull()?.let { headerTitle ->
                titles += headerTitle
            }
        }
        return titles.filter { it.length >= 2 }
    }

    private suspend fun getOrFetchConsoleIndex(console: ConsoleSystem, repo: String): List<String> {
        val lock = indexLocks.getOrPut(console) { Mutex() }
        return lock.withLock {
            val cacheFile = File(indexCacheDir, "${console.id}.txt")
            if (cacheFile.exists() && cacheFile.length() > 32L) {
                return@withLock cacheFile.readLines().filter { it.isNotBlank() }
            }

            val names = mutableListOf<String>()
            // Ask for the Named_Boxarts tree alone. A recursive repository tree
            // includes screenshots/titles too and GitHub can truncate large
            // systems such as PS1/PS2 before all covers are returned.
            val rootUrl = "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/master"
            val rootText = downloadString(rootUrl)
            val boxArtTreeSha = rootText?.let { json ->
                runCatching {
                    val tree = JSONObject(json).optJSONArray("tree") ?: return@runCatching null
                    (0 until tree.length())
                        .asSequence()
                        .map { tree.getJSONObject(it) }
                        .firstOrNull { it.optString("path") == "Named_Boxarts" }
                        ?.optString("sha")
                }.getOrNull()
            }
            if (!boxArtTreeSha.isNullOrBlank()) {
                val treeText = downloadString(
                    "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/$boxArtTreeSha"
                )
                runCatching {
                    val tree = JSONObject(treeText ?: "").optJSONArray("tree") ?: return@runCatching
                    for (i in 0 until tree.length()) {
                        val path = tree.getJSONObject(i).optString("path", "")
                        if (path.endsWith(".png", ignoreCase = true)) names += path
                    }
                }
            }
            if (names.isNotEmpty()) {
                cacheFile.writeText(names.joinToString("\n"))
            }
            names
        }
    }

    private fun downloadString(urlStr: String): String? {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("User-Agent", "RetroVaultUltra/1.2 (Android)")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val result = if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
            conn.disconnect()
            result
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadAndSaveScaledPng(urlStr: String, targetFile: File): Boolean {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RetroVaultUltra/1.2 (Android)")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return false
            }
            val declaredLength = conn.contentLengthLong
            if (declaredLength > MAX_ART_BYTES) {
                conn.disconnect()
                return false
            }
            val rawBytes = conn.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count <= 0) break
                    total += count
                    if (total > MAX_ART_BYTES) return false
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            conn.disconnect()
            if (rawBytes.size < 128) return false

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return false

            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sample = 1
            while (maxDim / sample > 480) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return false

            val tmp = File(boxArtDir, ".tmp_${targetFile.name}")
            tmp.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            bmp.recycle()
            if (targetFile.exists()) targetFile.delete()
            if (!tmp.renameTo(targetFile)) {
                tmp.copyTo(targetFile, overwrite = true)
                tmp.delete()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun publishPath(romId: String, path: String) {
        _boxArtPaths.update { current ->
            if (current[romId] == path) current else current + (romId to path)
        }
    }

    fun decodeCachedBitmap(path: String): Bitmap? {
        memoryCache.get(path)?.let { return it }
        val bmp = BitmapFactory.decodeFile(path) ?: return null
        memoryCache.put(path, bmp)
        return bmp
    }

    private fun safeKey(romId: String): String =
        romId.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    companion object {
        private const val MAX_ART_BYTES = 8L * 1024L * 1024L
    }
}
