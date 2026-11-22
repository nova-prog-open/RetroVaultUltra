package com.superretro.ultra.data.scanner

import com.superretro.ultra.domain.model.ConsoleSystem
import java.io.InputStream
import kotlin.math.min

object RomHeaderReader {

    fun extractInternalTitle(input: InputStream, fileSize: Long, console: ConsoleSystem): String? {
        val maxRead = min(fileSize.coerceAtLeast(0L), 68_000L).toInt()
        if (maxRead < 512) return null
        val buf = readUpTo(input, maxRead)
        val total = buf.size
        return when (console) {
            ConsoleSystem.SNES -> extractSnesTitle(buf, total, fileSize)
            ConsoleSystem.MEGA_DRIVE -> extractMegaDriveTitle(buf, total)
            else -> null
        }
    }

    fun extractDiscGameId(input: InputStream, fileName: String, console: ConsoleSystem): String? {
        if (console != ConsoleSystem.GAMECUBE && console != ConsoleSystem.WII) return null
        val buf = readUpTo(input, 0x220)
        val total = buf.size
        val magic = if (total >= 4) String(buf, 0, 4, Charsets.US_ASCII) else ""

        val headerId = when {
            magic == "WBFS" && total >= 0x206 ->
                String(buf, 0x200, 6, Charsets.US_ASCII)
            (magic.startsWith("RVZ") || magic.startsWith("WIA")) && total >= 0x5E ->
                String(buf, 0x58, 6, Charsets.US_ASCII)
            total >= 6 ->
                String(buf, 0, 6, Charsets.US_ASCII)
            else -> ""
        }.uppercase()
        if (isValidNintendoGameId(headerId)) return headerId

        return extractGameIdFromFileName(fileName)
    }

    fun extractGameIdFromFileName(fileName: String): String? {
        val rawStem = fileName.substringAfterLast('/').substringAfterLast('\\')
            .substringBeforeLast('.')
        val stem = rawStem.uppercase()
        // Bare ID filename (e.g. USB Loader / WiiFlow "SVME01.wbfs" or lowercase "svme01.wbfs"):
        // reject TitleCase game titles like "Mario6.iso" or "Sonic2.iso".
        val uniformCase = rawStem == stem || rawStem == rawStem.lowercase()
        if (uniformCase && stem.firstOrNull() in DISC_SYSTEM_PREFIXES && isValidNintendoGameId(stem)) {
            return stem
        }
        val tagged = Regex("""[\[(]([A-Z][A-Z0-9]{2}[A-Z][A-Z0-9]{2})[])]""").find(stem)
        return tagged?.groupValues?.getOrNull(1)?.takeIf(::isValidNintendoGameId)
    }

    private val DISC_SYSTEM_PREFIXES = setOf('G', 'D', 'P', 'U', 'R', 'S', 'W')

    private fun isValidNintendoGameId(candidate: String): Boolean {
        if (candidate.length != 6) return false
        return candidate[0] in 'A'..'Z' &&
            candidate[3] in 'A'..'Z' &&
            candidate.all { it in 'A'..'Z' || it in '0'..'9' }
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val buf = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val n = input.read(buf, total, maxBytes - total)
            if (n <= 0) break
            total += n
        }
        return if (total == maxBytes) buf else buf.copyOf(total)
    }

    private fun extractSnesTitle(buf: ByteArray, len: Int, fileSize: Long): String? {
        val baseOffset = if (fileSize > 512L && fileSize % 1024L == 512L) 512 else 0
        val candidates = listOf(baseOffset + 0x7FC0, baseOffset + 0xFFC0)
        var bestTitle: String? = null
        var bestScore = -1

        for (offset in candidates) {
            if (offset + 32 > len) continue
            val complement = ((buf[offset + 28].toInt() and 0xFF) or ((buf[offset + 29].toInt() and 0xFF) shl 8))
            val checksum = ((buf[offset + 30].toInt() and 0xFF) or ((buf[offset + 31].toInt() and 0xFF) shl 8))
            val validSum = ((complement xor checksum) and 0xFFFF) == 0xFFFF

            val titleBytes = buf.sliceArray(offset until offset + 21)
            val asciiCount = titleBytes.count { b -> (b.toInt() and 0xFF) in 0x20..0x7E }
            if (asciiCount < 10) continue

            val score = asciiCount + if (validSum) 25 else 0
            if (score > bestScore) {
                bestScore = score
                val raw = String(titleBytes, Charsets.US_ASCII).trim()
                bestTitle = normalizeHeaderTitle(raw)
            }
        }
        return bestTitle?.takeIf { it.length >= 3 }
    }

    private fun extractMegaDriveTitle(buf: ByteArray, len: Int): String? {
        if (len < 0x190) return null
        val segaMarker = String(buf, 0x100, 4, Charsets.US_ASCII)
        if (!segaMarker.contains("SEGA", ignoreCase = true)) return null

        val overseas = String(buf, 0x150, 48, Charsets.US_ASCII).trim()
        val domestic = String(buf, 0x120, 48, Charsets.US_ASCII).trim()
        val chosen = if (overseas.count { it.isLetterOrDigit() } >= 3) overseas else domestic
        return normalizeHeaderTitle(chosen).takeIf { it.length >= 3 }
    }

    private fun normalizeHeaderTitle(raw: String): String {
        val cleaned = raw
            .replace('_', ' ')
            .replace(Regex("[^\\x20-\\x7E]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return ""
        return cleaned.split(" ").joinToString(" ") { word ->
            if (word.length <= 1) word else word.lowercase().replaceFirstChar { it.uppercase() }
        }
    }
}
