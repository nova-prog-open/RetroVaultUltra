package com.superretro.ultra.data.cheats

import com.superretro.ultra.domain.model.CheatEntry
import com.superretro.ultra.domain.model.CheatFormat
import com.superretro.ultra.domain.model.CheatSource
import java.util.UUID

object CheatParser {

    fun parseAuto(
        content: String,
        romId: String,
        romHash: String,
        preferredFormat: CheatFormat,
        source: CheatSource
    ): List<CheatEntry> {
        val trimmed = content.trim()
        return when {
            trimmed.contains("cheat0_code", ignoreCase = true) ||
                Regex("""(?m)^cheats\s*=""").containsMatchIn(trimmed) ->
                parseLibretroCht(trimmed, romId, romHash, source)
            trimmed.contains("[Definition]") || preferredFormat == CheatFormat.WIIU_GRAPHIC_PACK ->
                parseWiiUGraphicPack(trimmed, romId, romHash, source)
            trimmed.contains("patch=") || preferredFormat == CheatFormat.PS2_PNACH ->
                parsePs2Pnach(trimmed, romId, romHash, source)
            Regex("""(?m)^\[.+]\s*\r?\n[0-9A-Fa-f]{8}\s+[0-9A-Fa-fXx]{8}""").containsMatchIn(trimmed) ->
                parse3dsCtrpfTxt(trimmed, romId, romHash, source)
            Regex("""(?m)^[0-9A-Fa-f]{8}\s+[0-9A-Fa-fXxYyZz]{8}$""").containsMatchIn(trimmed) ->
                parseGeckoTxt(trimmed, romId, romHash, source)
            else -> parseLibretroCht(trimmed, romId, romHash, source)
        }
    }

    fun parseLibretroCht(
        content: String,
        romId: String,
        romHash: String,
        source: CheatSource
    ): List<CheatEntry> {
        val regex = Regex("""^cheat(\d+)_(desc|code|enable)\s*=\s*(.+)$""")
        val grouped = sortedMapOf<Int, MutableMap<String, String>>()

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            val match = regex.matchEntire(line) ?: continue
            val idx = match.groupValues[1].toIntOrNull() ?: continue
            val key = match.groupValues[2]
            val value = unquote(match.groupValues[3].trim())
            grouped.getOrPut(idx) { mutableMapOf() }[key] = value
        }

        return grouped.values.mapNotNull { fields ->
            val code = fields["code"]?.trim().orEmpty()
            if (code.isEmpty()) return@mapNotNull null
            val desc = fields["desc"]?.ifBlank { "Cheat #$code" } ?: "Cheat $code"
            val enabled = fields["enable"].equals("true", ignoreCase = true)
            CheatEntry(
                id = "${romId}_${desc.hashCode()}_${code.hashCode()}",
                romId = romId,
                romHash = romHash,
                description = desc,
                code = code,
                format = CheatFormat.LIBRETRO_CHT,
                enabled = enabled,
                source = source
            )
        }
    }

    fun parsePs2Pnach(
        content: String,
        romId: String,
        romHash: String,
        source: CheatSource
    ): List<CheatEntry> {
        val entries = mutableListOf<CheatEntry>()
        var pendingComment: String? = null
        val pendingPatches = mutableListOf<String>()

        fun flushBlock() {
            if (pendingPatches.isNotEmpty()) {
                val desc = pendingComment?.ifBlank { null } ?: "Parche PS2 #${entries.size + 1}"
                val combinedCode = pendingPatches.joinToString("\n")
                entries += CheatEntry(
                    id = "${romId}_pnach_${desc.hashCode()}_${combinedCode.hashCode()}",
                    romId = romId,
                    romHash = romHash,
                    description = desc,
                    code = combinedCode,
                    format = CheatFormat.PS2_PNACH,
                    enabled = false,
                    source = source
                )
            }
            pendingComment = null
            pendingPatches.clear()
        }

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flushBlock()
                continue
            }
            if (line.startsWith("[") && line.endsWith("]")) {
                flushBlock()
                pendingComment = line.substring(1, line.length - 1)
                    .substringAfterLast('\\')
                    .trim()
                continue
            }
            if (line.startsWith("//") || line.startsWith("gametitle=") || line.startsWith("author=")) {
                continue
            }
            if (line.startsWith("comment=", ignoreCase = true) ||
                line.startsWith("description=", ignoreCase = true)
            ) {
                if (pendingPatches.isNotEmpty()) flushBlock()
                pendingComment = line.substringAfter('=').trim()
            } else if (line.startsWith("patch=", ignoreCase = true)) {
                pendingPatches += line
            }
        }
        flushBlock()
        return entries
    }

    fun parseWiiUGraphicPack(
        content: String,
        romId: String,
        romHash: String,
        source: CheatSource
    ): List<CheatEntry> {
        val entries = mutableListOf<CheatEntry>()
        var packName = "Wii U Mod"
        var currentSection = ""
        var presetName: String? = null
        val currentLines = mutableListOf<String>()

        fun flushPreset() {
            val name = presetName
            if (!name.isNullOrBlank() && currentLines.isNotEmpty()) {
                val code = currentLines.joinToString("\n")
                entries += CheatEntry(
                    id = "${romId}_wiiu_${name.hashCode()}_${code.hashCode()}",
                    romId = romId,
                    romHash = romHash,
                    description = "$packName: $name",
                    code = code,
                    format = CheatFormat.WIIU_GRAPHIC_PACK,
                    enabled = false,
                    source = source
                )
            }
            presetName = null
            currentLines.clear()
        }

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                flushPreset()
                currentSection = line.substring(1, line.length - 1).trim()
                if (currentSection.equals("Patch", ignoreCase = true) ||
                    currentSection.equals("Default", ignoreCase = true)
                ) {
                    presetName = currentSection
                }
                continue
            }
            when {
                currentSection.equals("Definition", ignoreCase = true) && line.startsWith("name") -> {
                    packName = line.substringAfter('=').trim().trim('"')
                }
                currentSection.equals("Preset", ignoreCase = true) && line.startsWith("name") -> {
                    presetName = line.substringAfter('=').trim().trim('"')
                }
                currentSection.equals("Preset", ignoreCase = true) ||
                    currentSection.equals("Patch", ignoreCase = true) ||
                    currentSection.equals("Default", ignoreCase = true) -> {
                    currentLines += line
                }
            }
        }
        flushPreset()

        if (entries.isEmpty() && content.isNotBlank()) {
            entries += CheatEntry(
                id = "${romId}_wiiu_def_${packName.hashCode()}",
                romId = romId,
                romHash = romHash,
                description = packName,
                code = content.trim(),
                format = CheatFormat.WIIU_GRAPHIC_PACK,
                enabled = false,
                source = source
            )
        }
        return entries
    }

    fun parseGeckoTxt(
        content: String,
        romId: String,
        romHash: String,
        source: CheatSource
    ): List<CheatEntry> {
        val codeLineRegex = Regex("""^[0-9A-Fa-f]{8}\s+[0-9A-Fa-fXxYyZz]{8}$""")
        val entries = mutableListOf<CheatEntry>()
        var currentTitle: String? = null
        val currentCodes = mutableListOf<String>()

        fun flushBlock() {
            if (currentCodes.isNotEmpty()) {
                val desc = currentTitle?.ifBlank { null } ?: "Gecko #${entries.size + 1}"
                val combined = currentCodes.joinToString("+")
                entries += CheatEntry(
                    id = "${romId}_gecko_${desc.hashCode()}_${combined.hashCode()}",
                    romId = romId,
                    romHash = romHash,
                    description = desc,
                    code = combined,
                    format = CheatFormat.LIBRETRO_CHT,
                    enabled = false,
                    source = source
                )
            }
            currentCodes.clear()
        }

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (currentCodes.isNotEmpty()) {
                    flushBlock()
                    currentTitle = null
                }
                continue
            }
            if (line.startsWith("*") || line.startsWith("#") || line.startsWith("//") ||
                line.startsWith("http://", ignoreCase = true) ||
                line.startsWith("https://", ignoreCase = true) ||
                line.startsWith("preview:", ignoreCase = true)
            ) {
                if (currentCodes.isNotEmpty()) {
                    flushBlock()
                    currentTitle = null
                }
                continue
            }
            if (codeLineRegex.matches(line)) {
                currentCodes += line.replace(Regex("\\s+"), " ").uppercase()
            } else {
                if (currentCodes.isNotEmpty()) {
                    flushBlock()
                }
                currentTitle = line
            }
        }
        flushBlock()
        return entries
    }

    fun parse3dsCtrpfTxt(
        content: String,
        romId: String,
        romHash: String,
        source: CheatSource
    ): List<CheatEntry> {
        val codeLineRegex = Regex("""^[0-9A-Fa-f]{8}\s+[0-9A-Fa-fXx]{8}$""")
        val entries = mutableListOf<CheatEntry>()
        var currentTitle: String? = null
        val currentCodes = mutableListOf<String>()

        fun flushBlock() {
            if (currentCodes.isNotEmpty()) {
                val desc = currentTitle?.ifBlank { null } ?: "3DS Cheat #${entries.size + 1}"
                val combined = currentCodes.joinToString("+")
                entries += CheatEntry(
                    id = "${romId}_3ds_${desc.hashCode()}_${combined.hashCode()}",
                    romId = romId,
                    romHash = romHash,
                    description = desc,
                    code = combined,
                    format = CheatFormat.LIBRETRO_CHT,
                    enabled = false,
                    source = source
                )
            }
            currentCodes.clear()
        }

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (currentCodes.isNotEmpty()) {
                    flushBlock()
                    currentTitle = null
                }
                continue
            }
            if (line.startsWith("[") && line.endsWith("]")) {
                flushBlock()
                currentTitle = line.substring(1, line.length - 1).trim()
                continue
            }
            if (line.startsWith("*") || line.startsWith("{") || line.startsWith("#") || line.startsWith("//")) {
                continue
            }
            if (codeLineRegex.matches(line)) {
                currentCodes += line.replace(Regex("\\s+"), " ").uppercase()
            }
        }
        flushBlock()
        return entries
    }

    private fun unquote(value: String): String {
        return if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value.substring(1, value.length - 1).replace("\\\"", "\"")
        } else {
            value
        }
    }
}
