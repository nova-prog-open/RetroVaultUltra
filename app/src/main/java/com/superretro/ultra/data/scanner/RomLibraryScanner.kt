package com.superretro.ultra.data.scanner

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.superretro.ultra.data.db.SuperRetroDbHelper
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.GameRom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RomLibraryScanner(
    private val context: Context,
    private val db: SuperRetroDbHelper
) {

    fun ensureBuiltinDemoSeeded() {
        val existing = db.getAllRoms()
        if (existing.none { it.id == BUILTIN_ROM_ID }) {
            db.upsertRom(
                GameRom(
                    id = BUILTIN_ROM_ID,
                    title = "Star Blaster 16 (Demo Nativo)",
                    cleanTitle = "Star Blaster 16",
                    fileName = "star_blaster_16.sr16",
                    uriOrPath = "builtin://star_blaster_16.sr16",
                    console = ConsoleSystem.SUPER_RETRO_16_DEMO,
                    crc32 = BUILTIN_CRC32,
                    sha1 = "5f9a816b1a57000000000000000000000000sr16",
                    fileSizeBytes = 65536L,
                    isBuiltin = true,
                    isFavorite = true
                )
            )
        }
    }

    suspend fun scanSafFolder(
        treeUri: Uri,
        onProgress: (Int) -> Unit = {}
    ): Int = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        }

        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
        val rootHint = root.name.orEmpty()
        var importedCount = 0

        scanDirectoryRecursive(
            dir = root,
            depth = 0,
            relSegments = emptyList(),
            rootHint = rootHint
        ) { file, folderHint, relPath ->
            val name = file.name ?: return@scanDirectoryRecursive
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext.isBlank()) return@scanDirectoryRecursive
            val console = ConsoleSystem.detectByExtension(ext, name, folderHint)
                ?: return@scanDirectoryRecursive

            val fileSize = file.length()
            val hashBudget = if (fileSize > LARGE_FILE_THRESHOLD_BYTES) {
                LARGE_FILE_HASH_BYTES
            } else {
                MAX_FULL_ROM_HASH_BYTES
            }

            val hashResult = context.contentResolver.openInputStream(file.uri)?.use { stream ->
                RomHasher.computeHashesStreaming(
                    inputStream = stream,
                    totalSize = fileSize,
                    extension = ext,
                    maxBytesToHash = hashBudget
                )
            } ?: RomHashResult("00000000", "0".repeat(40), 0)

            val rawTitle = name.substringBeforeLast('.')
            val clean = RomHasher.cleanNoIntroTitle(name)
            val stableId = "${console.id}_${hashResult.crc32}_${rawTitle.hashCode()}"
            val parentRef = "$treeUri|$relPath"

            db.upsertRom(
                GameRom(
                    id = stableId,
                    title = rawTitle,
                    cleanTitle = clean,
                    fileName = name,
                    uriOrPath = file.uri.toString(),
                    console = console,
                    crc32 = hashResult.crc32,
                    sha1 = hashResult.sha1,
                    fileSizeBytes = fileSize,
                    isBuiltin = false,
                    parentDirUri = parentRef
                )
            )
            ++importedCount
            if (importedCount % 10 == 0) {
                onProgress(importedCount)
            }
        }
        onProgress(importedCount)
        importedCount
    }

    private fun scanDirectoryRecursive(
        dir: DocumentFile,
        depth: Int,
        relSegments: List<String>,
        rootHint: String,
        onRomFile: (file: DocumentFile, folderHint: String, relPath: String) -> Unit
    ) {
        if (depth > MAX_SCAN_DEPTH || !dir.canRead()) return
        val children = dir.listFiles()
        val cueStems = children
            .filter { it.isFile && (it.name ?: "").endsWith(".cue", ignoreCase = true) }
            .mapNotNull { it.name?.substringBeforeLast('.')?.lowercase() }
            .toSet()

        val relPath = relSegments.joinToString("/")
        val folderHint = (listOf(rootHint) + relSegments).filter { it.isNotBlank() }.joinToString("/")

        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                scanDirectoryRecursive(
                    dir = child,
                    depth = depth + 1,
                    relSegments = relSegments + childName,
                    rootHint = rootHint,
                    onRomFile = onRomFile
                )
            } else if (child.isFile) {
                val ext = childName.substringAfterLast('.', "").lowercase()
                val stem = childName.substringBeforeLast('.').lowercase()
                if (ext == "bin" && stem in cueStems) {
                    continue
                }
                onRomFile(child, folderHint, relPath)
            }
        }
    }

    companion object {
        const val BUILTIN_ROM_ID = "builtin_star_blaster_16"
        const val BUILTIN_CRC32 = "SR16DEMO"
        private const val MAX_SCAN_DEPTH = 4
        private const val LARGE_FILE_THRESHOLD_BYTES = 32L * 1024L * 1024L
        private const val LARGE_FILE_HASH_BYTES = 1024L * 1024L
        private const val MAX_FULL_ROM_HASH_BYTES = 64L * 1024L * 1024L
    }
}
