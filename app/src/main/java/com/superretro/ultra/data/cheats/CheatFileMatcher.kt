package com.superretro.ultra.data.cheats

import java.text.Normalizer

object CheatFileMatcher {
    fun findBest(queryTitles: List<String>, candidates: List<String>): String? {
        val queries = queryTitles.map(::normalizeTitle).filter { it.length >= 3 }.distinct()
        if (queries.isEmpty()) return null

        return candidates.asSequence()
            .map { candidate -> candidate to scoreCandidate(queries, normalizeTitle(candidate)) }
            .filter { (_, score) -> score >= 1_800 }
            .maxByOrNull { (_, score) -> score }
            ?.first
    }

    private fun scoreCandidate(queries: List<String>, candidate: String): Int {
        if (candidate.isBlank()) return Int.MIN_VALUE
        return queries.maxOf { query ->
            val lengthDifference = kotlin.math.abs(candidate.length - query.length)
            when {
                candidate == query -> 10_000
                candidate.startsWith(query) -> 7_000 - lengthDifference * 20
                query.startsWith(candidate) && candidate.length >= 4 -> 5_500 - lengthDifference * 20
                candidate.contains(query) && query.length >= 5 -> 4_500 - lengthDifference * 16
                else -> subsequenceScore(query, candidate)
            }
        }
    }

    private fun subsequenceScore(query: String, candidate: String): Int {
        if (query.length < 4 || candidate.length > query.length * 3) return Int.MIN_VALUE
        var queryIndex = 0
        var bestRun = 0
        var run = 0
        for (character in candidate) {
            if (queryIndex < query.length && character == query[queryIndex]) {
                queryIndex++
                run++
                bestRun = maxOf(bestRun, run)
            } else {
                run = 0
            }
        }
        if (queryIndex != query.length) return Int.MIN_VALUE
        val density = query.length * 1000 / candidate.length.coerceAtLeast(1)
        if (density < 420 && bestRun < 4) return Int.MIN_VALUE
        return 1_500 + density + bestRun * 100
    }

    private fun normalizeTitle(raw: String): String {
        val base = raw.substringBeforeLast('.', raw)
            .replace(Regex("\\s*\\([^)]*\\)"), "")
            .replace(Regex("\\s*\\[[^]]*]"), "")
        return Normalizer.normalize(base.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]"), "")
    }
}
