package com.superretro.ultra.data.artwork

import com.superretro.ultra.domain.model.ConsoleSystem
import java.net.URLEncoder
import java.text.Normalizer

object BoxArtMatcher {

    private val invalidCharsRegex = Regex("""[&*/:`<>?\\|]""")

    fun libretroRepoName(console: ConsoleSystem): String? = when (console) {
        ConsoleSystem.SUPER_RETRO_16_DEMO -> null
        ConsoleSystem.NES -> "Nintendo_-_Nintendo_Entertainment_System"
        ConsoleSystem.SNES -> "Nintendo_-_Super_Nintendo_Entertainment_System"
        ConsoleSystem.GB -> "Nintendo_-_Game_Boy"
        ConsoleSystem.GBC -> "Nintendo_-_Game_Boy_Color"
        ConsoleSystem.GBA -> "Nintendo_-_Game_Boy_Advance"
        ConsoleSystem.N64 -> "Nintendo_-_Nintendo_64"
        ConsoleSystem.NDS -> "Nintendo_-_Nintendo_DS"
        ConsoleSystem.GAMECUBE -> "Nintendo_-_GameCube"
        ConsoleSystem.WII -> "Nintendo_-_Wii"
        ConsoleSystem.N3DS -> "Nintendo_-_Nintendo_3DS"
        ConsoleSystem.WII_U -> "Nintendo_-_Wii_U"
        ConsoleSystem.MASTER_SYSTEM -> "Sega_-_Master_System_-_Mark_III"
        ConsoleSystem.GAME_GEAR -> "Sega_-_Game_Gear"
        ConsoleSystem.MEGA_DRIVE -> "Sega_-_Mega_Drive_-_Genesis"
        ConsoleSystem.SEGA_CD -> "Sega_-_Mega-CD_-_Sega_CD"
        ConsoleSystem.SEGA_32X -> "Sega_-_32X"
        ConsoleSystem.SATURN -> "Sega_-_Saturn"
        ConsoleSystem.DREAMCAST -> "Sega_-_Dreamcast"
        ConsoleSystem.NEO_GEO -> "SNK_-_Neo_Geo"
        ConsoleSystem.PS1 -> "Sony_-_PlayStation"
        ConsoleSystem.PS2 -> "Sony_-_PlayStation_2"
    }

    fun sanitizeLibretroName(name: String): String =
        name.replace(invalidCharsRegex, "_").trim()

    fun buildBoxArtUrl(repoName: String, fileNameWithPng: String): String {
        val encoded = URLEncoder.encode(fileNameWithPng, "UTF-8")
            .replace("+", "%20")
            .replace("%28", "(")
            .replace("%29", ")")
        return "https://raw.githubusercontent.com/libretro-thumbnails/$repoName/master/Named_Boxarts/$encoded"
    }

    fun buildDirectCandidateUrls(console: ConsoleSystem, rawTitles: List<String>): List<String> {
        val repo = libretroRepoName(console) ?: return emptyList()
        val regions = listOf("(USA)", "(USA, Europe)", "(World)", "(Europe)", "(Japan)")
        val urls = linkedSetOf<String>()

        for (raw in rawTitles) {
            val base = sanitizeLibretroName(raw)
            if (base.length < 2) continue
            // Some thumbnail sets use no region suffix; this is also the exact
            // fast path when the ROM already has a No-Intro style title.
            urls += buildBoxArtUrl(repo, "$base.png")
            val stripped = sanitizeLibretroName(stripRegionTags(raw))
            if (stripped.length >= 2) {
                for (reg in regions) {
                    urls += buildBoxArtUrl(repo, "$stripped $reg.png")
                }
            }
        }
        return urls.toList()
    }

    fun findBestFuzzyMatch(queryTitles: List<String>, indexFileNames: List<String>): String? {
        if (queryTitles.isEmpty() || indexFileNames.isEmpty()) return null

        val cleanQueries = queryTitles
            .map { normalizeAlphaNum(stripRegionTags(it)) }
            .filter { it.length >= 3 }
            .distinct()
        if (cleanQueries.isEmpty()) return null

        var bestFile: String? = null
        var bestScore = Int.MIN_VALUE

        for (fileName in indexFileNames) {
            val stem = fileName.removeSuffix(".png")
            val candidateTitleOnly = stripRegionTags(stem)
            val candNorm = normalizeAlphaNum(candidateTitleOnly)
            if (candNorm.isEmpty()) continue

            val candWords = candidateTitleOnly.lowercase()
                .split(Regex("[^a-z0-9]+"))
                .filter { it.isNotEmpty() }

            var maxQueryScore = Int.MIN_VALUE
            for (q in cleanQueries) {
                val lenDiff = kotlin.math.abs(candNorm.length - q.length)
                val baseScore = when {
                    candNorm == q -> 10_000
                    candNorm.startsWith(q) -> 6_500 - (candNorm.length - q.length) * 18
                    q.startsWith(candNorm) && candNorm.length >= 4 -> 5_000 - lenDiff * 18
                    candNorm.contains(q) && q.length >= 5 -> 4_200 - lenDiff * 14
                    else -> subsequenceWordScore(q, candNorm, candWords)
                }
                if (baseScore > maxQueryScore) {
                    maxQueryScore = baseScore
                }
            }

            if (maxQueryScore < 1_800) continue
            val totalScore = maxQueryScore + regionBonus(stem)
            if (totalScore > bestScore) {
                bestScore = totalScore
                bestFile = fileName
            }
        }
        return bestFile
    }

    private fun subsequenceWordScore(query: String, candNorm: String, candWords: List<String>): Int {
        if (query.length < 4 || candNorm.length > query.length * 3) return Int.MIN_VALUE
        var qi = 0
        var consecutive = 0
        var bestRun = 0
        for (ch in candNorm) {
            if (qi < query.length && ch == query[qi]) {
                ++qi
                ++consecutive
                if (consecutive > bestRun) bestRun = consecutive
            } else {
                consecutive = 0
            }
        }
        if (qi < query.length) return Int.MIN_VALUE

        // Also reward matching prefixes of candidate words (e.g. ALINSTRM -> Alien Storm, Bombman5 -> Super Bomberman 5)
        var wordHits = 0
        for (w in candWords) {
            if (w.isNotEmpty() && query.contains(w.first())) {
                ++wordHits
            }
        }
        val density = (query.length * 1000) / candNorm.length.coerceAtLeast(1)
        if (density < 420 && bestRun < 4) return Int.MIN_VALUE
        return 1_600 + density + bestRun * 90 + wordHits * 60
    }

    private fun regionBonus(stem: String): Int = when {
        stem.contains("(USA)", ignoreCase = true) -> 80
        stem.contains("(USA, Europe)", ignoreCase = true) -> 70
        stem.contains("(World)", ignoreCase = true) -> 60
        stem.contains("(Europe)", ignoreCase = true) -> 40
        stem.contains("(Japan)", ignoreCase = true) -> 10
        else -> 20
    }

    private fun stripRegionTags(value: String): String = value
        .replace(Regex("\\s*\\([^)]*\\)"), "")
        .replace(Regex("\\s*\\[[^\\]]*]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun normalizeAlphaNum(value: String): String =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]"), "")
}
