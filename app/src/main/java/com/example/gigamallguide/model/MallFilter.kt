package com.example.gigamallguide.model

import java.text.Normalizer

// Multi-criteria filter state for booths across category, floor, zone, status, and favorites.
data class MallFilterCriteria(
    val categories: Set<BoothCategory> = emptySet(),
    val floors: Set<MallFloor> = emptySet(),
    val zones: Set<FloorZone> = emptySet(),
    val statuses: Set<BoothStatus> = emptySet(),
    val favoritesOnly: Boolean = false
) {
    val isActive: Boolean
        get() = categories.isNotEmpty() ||
            floors.isNotEmpty() ||
            zones.isNotEmpty() ||
            statuses.isNotEmpty() ||
            favoritesOnly

    val selectedFilterCount: Int
        get() = categories.size + floors.size + zones.size + statuses.size + if (favoritesOnly) 1 else 0

    fun matches(booth: Booth, favoriteIds: Set<String>): Boolean {
        if (categories.isNotEmpty() && booth.category !in categories) return false
        if (floors.isNotEmpty() && booth.floor !in floors) return false
        if (zones.isNotEmpty() && booth.zone !in zones) return false
        if (statuses.isNotEmpty() && booth.status !in statuses) return false
        if (favoritesOnly && booth.id !in favoriteIds) return false
        return true
    }

    fun activeLabels(): List<String> = buildList {
        if (favoritesOnly) add("Yêu thích")
        categories.forEach { add(it.displayName) }
        floors.forEach { add(it.code) }
        zones.forEach { add(it.title) }
        statuses.forEach { add(it.displayName) }
    }
}

// Accent-insensitive Vietnamese search and relevance ranking across booth names, codes, and keywords.
object MallSearchEngine {

    private val DIACRITIC_REGEX = Regex("\\p{Mn}+")
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalize(input: String): String {
        val noMarks = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(DIACRITIC_REGEX, "")
            .replace('\u0111', 'd')
            .replace('\u0110', 'd')
        return noMarks.lowercase().trim().replace(WHITESPACE_REGEX, " ")
    }

    fun filterAndRank(
        allBooths: List<Booth>,
        rawQuery: String,
        criteria: MallFilterCriteria,
        favoriteIds: Set<String>
    ): List<Booth> {
        val normQuery = normalize(rawQuery)
        val filtered = allBooths.filter { criteria.matches(it, favoriteIds) }
        if (normQuery.isEmpty()) {
            return filtered.sortedWith(compareBy<Booth> { it.floor.ordinal }.thenBy { it.code })
        }

        val tokens = normQuery.split(" ").filter { it.isNotEmpty() }
        val scored = ArrayList<Pair<Booth, Int>>(filtered.size)
        for (booth in filtered) {
            val score = scoreBooth(booth, normQuery, tokens)
            if (score > 0) {
                scored.add(booth to score)
            }
        }
        scored.sortWith(
            compareByDescending<Pair<Booth, Int>> { it.second }
                .thenBy { it.first.floor.ordinal }
                .thenBy { it.first.code }
        )
        return scored.map { it.first }
    }

    private fun scoreBooth(booth: Booth, normQuery: String, tokens: List<String>): Int {
        val normName = normalize(booth.name)
        val normCode = normalize(booth.code)
        val normKeywords = booth.keywords.map { normalize(it) }
        val normMeta = "${normalize(booth.category.displayName)} ${normalize(booth.zone.title)} ${normalize(booth.floor.code)}"
        val nameWords = normName.split(" ")

        var score = 0
        if (normName == normQuery || normCode == normQuery) score += 1000
        if (normName.startsWith(normQuery)) score += 500
        if (normCode.startsWith(normQuery)) score += 420
        if (normName.contains(normQuery)) score += 300
        if (normKeywords.any { it == normQuery }) score += 260
        if (normKeywords.any { it.contains(normQuery) }) score += 180

        var matchedTokens = 0
        for (token in tokens) {
            var tokenMatched = false
            if (nameWords.any { it.startsWith(token) }) {
                score += 90
                tokenMatched = true
            } else if (normName.contains(token)) {
                score += 60
                tokenMatched = true
            }
            if (normCode.contains(token)) {
                score += 70
                tokenMatched = true
            }
            if (normKeywords.any { it == token }) {
                score += 80
                tokenMatched = true
            } else if (normKeywords.any { it.contains(token) }) {
                score += 45
                tokenMatched = true
            }
            if (!tokenMatched && normMeta.contains(token)) {
                score += 20
            }
            if (tokenMatched) {
                matchedTokens++
            }
        }

        if (tokens.size > 1 && matchedTokens == tokens.size) {
            score += 150
        }
        return score
    }
}
