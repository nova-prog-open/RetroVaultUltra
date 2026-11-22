package com.superretro.ultra.engine

import android.content.Context
import com.superretro.ultra.BuildConfig
import com.superretro.ultra.domain.model.ConsoleSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

enum class DownloadState {
    IDLE,
    DOWNLOADING,
    EXTRACTING,
    DONE,
    ERROR
}

data class DownloadProgress(
    val coreId: String,
    val state: DownloadState = DownloadState.IDLE,
    val percent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val error: String? = null,
    val sha256: String? = null
)

class CoreDownloader(private val context: Context) {

    val downloadedCoresDir: File by lazy {
        File(context.filesDir, "cores").apply { mkdirs() }
    }

    private val _downloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadProgress>> = _downloads.asStateFlow()

    fun isInstalled(spec: DownloadableCoreSpec): Boolean {
        if (!BuildConfig.DYNAMIC_CORES_ENABLED) return false
        val f = File(downloadedCoresDir, spec.libFileName)
        return f.exists() && f.length() > 1024L
    }

    fun getInstalledPath(spec: DownloadableCoreSpec): String? {
        val f = File(downloadedCoresDir, spec.libFileName)
        return if (f.exists() && f.length() > 1024L) f.absolutePath else null
    }

    fun listInstalledCoreIds(): Set<String> =
        DownloadableCoreCatalog.allSpecs.filter { isInstalled(it) }.map { it.id }.toSet()

    fun deleteCore(spec: DownloadableCoreSpec): Boolean {
        val f = File(downloadedCoresDir, spec.libFileName)
        val deleted = if (f.exists()) f.delete() else false
        updateProgress(spec.id, DownloadProgress(coreId = spec.id, state = DownloadState.IDLE))
        return deleted
    }

    suspend fun downloadCore(spec: DownloadableCoreSpec): Result<String> = withContext(Dispatchers.IO) {
        if (!BuildConfig.DYNAMIC_CORES_ENABLED) {
            return@withContext Result.failure(
                IllegalStateException("La versión Play Store usa Core-Packs APK firmados; la descarga de código está desactivada.")
            )
        }
        val abi = DownloadableCoreCatalog.devicePrimaryAbi()
        val urlStr = spec.buildDownloadUrl(abi)
        val zipFile = File(downloadedCoresDir, ".tmp_${spec.id}.zip")
        val tmpSo = File(downloadedCoresDir, ".tmp_${spec.libFileName}")
        val finalSo = File(downloadedCoresDir, spec.libFileName)

        var conn: HttpURLConnection? = null
        try {
            val sourceUrl = URL(urlStr)
            require(sourceUrl.protocol.equals("https", ignoreCase = true)) {
                "Solo se permiten descargas HTTPS"
            }
            updateProgress(spec.id, DownloadProgress(spec.id, DownloadState.DOWNLOADING, 0))
            val connection = (sourceUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SuperRetroUltra/1.1 (Android)")
            }
            conn = connection
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code al descargar ${spec.displayName}")
            }
            if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                throw IllegalStateException("El servidor redirigió a una conexión no segura")
            }

            val total = connection.contentLengthLong.coerceAtLeast(0L)
            if (total > MAX_ARCHIVE_BYTES) {
                throw IllegalStateException("El archivo excede el límite seguro de ${MAX_ARCHIVE_BYTES / (1024 * 1024)} MB")
            }
            var downloaded = 0L
            connection.inputStream.use { input ->
                zipFile.outputStream().use { output ->
                    val buf = ByteArray(16384)
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        if (downloaded > MAX_ARCHIVE_BYTES) {
                            throw IllegalStateException("La descarga excede el límite seguro")
                        }
                        if (downloaded - lastReport > 65536L || downloaded == total) {
                            lastReport = downloaded
                            val pct = if (total > 0L) ((downloaded * 90L) / total).toInt().coerceIn(0, 90) else 45
                            updateProgress(
                                spec.id,
                                DownloadProgress(spec.id, DownloadState.DOWNLOADING, pct, downloaded, total)
                            )
                        }
                    }
                }
            }

            updateProgress(spec.id, DownloadProgress(spec.id, DownloadState.EXTRACTING, 95, downloaded, total))

            var extracted = false
            val expectedEntryName = spec.archiveFileName.removeSuffix(".zip")
            ZipInputStream(zipFile.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val entryName = File(entry.name).name
                    if (!entry.isDirectory && entryName == expectedEntryName) {
                        var extractedBytes = 0L
                        tmpSo.outputStream().use { out ->
                            val buffer = ByteArray(16384)
                            while (true) {
                                val count = zis.read(buffer)
                                if (count <= 0) break
                                extractedBytes += count
                                if (extractedBytes > MAX_CORE_BYTES) {
                                    throw IllegalStateException("El core extraído excede el límite seguro")
                                }
                                out.write(buffer, 0, count)
                            }
                        }
                        extracted = true
                        break
                    }
                    entry = zis.nextEntry
                }
            }
            zipFile.delete()

            if (!extracted || !tmpSo.exists() || tmpSo.length() < 1024L) {
                tmpSo.delete()
                throw IllegalStateException("El archivo ZIP no contiene una librería .so válida")
            }

            // Validate ELF magic, word size, little-endian encoding and ABI.
            val header = ByteArray(20)
            tmpSo.inputStream().use { it.read(header) }
            if (header[0] != 0x7F.toByte() || header[1] != 'E'.code.toByte() ||
                header[2] != 'L'.code.toByte() || header[3] != 'F'.code.toByte()
            ) {
                tmpSo.delete()
                throw IllegalStateException("El binario descargado no es un ELF válido para Android")
            }
            val expectedClass = if (abi == "armeabi-v7a") 1 else 2
            val expectedMachine = when (abi) {
                "arm64-v8a" -> 183
                "armeabi-v7a" -> 40
                "x86_64" -> 62
                else -> error("ABI no compatible: $abi")
            }
            val elfMachine = (header[18].toInt() and 0xFF) or ((header[19].toInt() and 0xFF) shl 8)
            if ((header[4].toInt() and 0xFF) != expectedClass ||
                (header[5].toInt() and 0xFF) != 1 || elfMachine != expectedMachine
            ) {
                tmpSo.delete()
                throw IllegalStateException("Arquitectura ELF incompatible: se esperaba $abi")
            }

            // Force a complete read before installing and retain a digest for
            // diagnostics/reproducibility (the official Buildbot uses HTTPS).
            val sha256 = MessageDigest.getInstance("SHA-256")
            tmpSo.inputStream().use { input ->
                val buffer = ByteArray(16384)
                while (true) {
                    val count = input.read(buffer)
                    if (count <= 0) break
                    sha256.update(buffer, 0, count)
                }
            }
            val digest = sha256.digest().joinToString("") { "%02x".format(it) }

            if (finalSo.exists()) finalSo.delete()
            if (!tmpSo.renameTo(finalSo)) {
                tmpSo.copyTo(finalSo, overwrite = true)
                tmpSo.delete()
            }
            finalSo.setExecutable(true, true)
            finalSo.setReadable(true, true)

            updateProgress(
                spec.id,
                DownloadProgress(
                    coreId = spec.id,
                    state = DownloadState.DONE,
                    percent = 100,
                    downloadedBytes = finalSo.length(),
                    totalBytes = finalSo.length(),
                    sha256 = digest
                )
            )
            Result.success(finalSo.absolutePath)
        } catch (e: Exception) {
            zipFile.delete()
            tmpSo.delete()
            val msg = e.message ?: "Error al descargar core"
            updateProgress(spec.id, DownloadProgress(spec.id, DownloadState.ERROR, 0, error = msg))
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadRecommendedForConsoles(consoles: Set<ConsoleSystem>): Pair<Int, Int> {
        val specs = consoles
            .mapNotNull { DownloadableCoreCatalog.recommendedSpecFor(it) }
            .distinctBy { it.id }
            .filterNot { isInstalled(it) }
        var ok = 0
        var fail = 0
        for (spec in specs) {
            val res = downloadCore(spec)
            if (res.isSuccess) ++ok else ++fail
        }
        return ok to fail
    }

    private fun updateProgress(coreId: String, progress: DownloadProgress) {
        val next = _downloads.value.toMutableMap()
        next[coreId] = progress
        _downloads.value = next
    }

    companion object {
        private const val MAX_ARCHIVE_BYTES = 256L * 1024L * 1024L
        private const val MAX_CORE_BYTES = 512L * 1024L * 1024L
    }
}
