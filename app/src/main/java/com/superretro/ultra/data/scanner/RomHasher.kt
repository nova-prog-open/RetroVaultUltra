package com.superretro.ultra.data.scanner

import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.CRC32

data class RomHashResult(
    val crc32: String,
    val sha1: String,
    val strippedHeaderBytes: Int
)

object RomHasher {

    private val smcExtensions = setOf("smc", "sfc", "fig", "swc")

    fun detectHeaderStripSize(firstBytes: ByteArray, totalSize: Long, extension: String): Int {
        val ext = extension.lowercase().trimStart('.')
        if (ext in smcExtensions && totalSize > 512 && (totalSize % 1024L == 512L)) {
            return 512
        }
        if (ext == "nes" && firstBytes.size >= 4 &&
            firstBytes[0] == 'N'.code.toByte() &&
            firstBytes[1] == 'E'.code.toByte() &&
            firstBytes[2] == 'S'.code.toByte() &&
            firstBytes[3] == 0x1A.toByte() &&
            totalSize > 16
        ) {
            return 16
        }
        return 0
    }

    fun computeHashes(bytes: ByteArray, extension: String): RomHashResult {
        val strip = detectHeaderStripSize(bytes, bytes.size.toLong(), extension)
        val crc = CRC32()
        val sha = MessageDigest.getInstance("SHA-1")
        crc.update(bytes, strip, bytes.size - strip)
        sha.update(bytes, strip, bytes.size - strip)
        return RomHashResult(
            crc32 = "%08X".format(crc.value),
            sha1 = sha.digest().joinToString("") { "%02x".format(it) },
            strippedHeaderBytes = strip
        )
    }

    fun computeHashesStreaming(
        inputStream: InputStream,
        totalSize: Long,
        extension: String,
        maxBytesToHash: Long = 16L * 1024L * 1024L
    ): RomHashResult {
        val headerProbe = ByteArray(512)
        val firstRead = inputStream.read(headerProbe)
        if (firstRead <= 0) {
            return RomHashResult("00000000", "0".repeat(40), 0)
        }
        val probeSlice = if (firstRead == headerProbe.size) headerProbe else headerProbe.copyOf(firstRead)
        val strip = detectHeaderStripSize(probeSlice, totalSize, extension)

        val crc = CRC32()
        val sha = MessageDigest.getInstance("SHA-1")

        var hashed = 0L
        if (firstRead > strip) {
            val len = firstRead - strip
            crc.update(headerProbe, strip, len)
            sha.update(headerProbe, strip, len)
            hashed += len
        } else if (strip > firstRead) {
            var remainingSkip = (strip - firstRead).toLong()
            while (remainingSkip > 0) {
                val skipped = inputStream.skip(remainingSkip)
                if (skipped <= 0) break
                remainingSkip -= skipped
            }
        }

        val buffer = ByteArray(65536)
        while (hashed < maxBytesToHash) {
            val toRead = minOf(buffer.size.toLong(), maxBytesToHash - hashed).toInt()
            val n = inputStream.read(buffer, 0, toRead)
            if (n <= 0) break
            crc.update(buffer, 0, n)
            sha.update(buffer, 0, n)
            hashed += n
        }

        return RomHashResult(
            crc32 = "%08X".format(crc.value),
            sha1 = sha.digest().joinToString("") { "%02x".format(it) },
            strippedHeaderBytes = strip
        )
    }

    fun cleanNoIntroTitle(fileName: String): String {
        val withoutExt = fileName.substringBeforeLast('.')
        return withoutExt
            .replace(Regex("\\s*\\([^)]*\\)"), "")
            .replace(Regex("\\s*\\[[^\\]]*\\]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { withoutExt }
    }
}
