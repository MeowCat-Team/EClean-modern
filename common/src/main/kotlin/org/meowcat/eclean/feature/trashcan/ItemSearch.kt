package org.meowcat.eclean.feature.trashcan

import java.text.Normalizer
import java.util.Locale
import java.util.TreeSet
import kotlin.math.abs

data class ItemSearchCandidate(val id: String, val translationKey: String)

sealed interface ItemSearchResult {
    data object Empty : ItemSearchResult
    data class Matches(val items: List<ItemSearchCandidate>) : ItemSearchResult
    data class Suggestions(val items: List<ItemSearchCandidate>) : ItemSearchResult
    data object NotFound : ItemSearchResult
}

object ItemSearch {
    const val MAX_QUERY_LENGTH = 128
    const val MAX_MATCHES = 50
    const val MAX_SUGGESTIONS = 5

    private const val DEFAULT_NAMESPACE = "minecraft"
    private const val EXACT_QUALIFIED_ID = 0
    private const val EXACT_ALIAS = 1
    private const val PREFIX = 2
    private const val SUBSTRING = 3

    private val namespacePattern = Regex("[a-z0-9_.-]+")
    private val latinMarks = Regex("""(\p{IsLatin})\p{M}+""")
    private val separators = Regex("""[\p{P}\p{Z}\p{Cc}\p{Cf}\p{Cs}]+""")
    private val candidateOrder = compareBy<RankedCandidate>({ it.rank }, { it.item.id }, { it.item.translationKey })

    /** A qualified query searches only ID paths in that namespace; a bare query also searches both name maps. */
    fun find(
        query: String,
        items: Collection<ItemSearchCandidate>,
        names: Map<String, String>,
        englishNames: Map<String, String> = emptyMap(),
    ): ItemSearchResult {
        // Reject oversized input rather than accidentally matching an exact ID by truncating it.
        if (query.length > MAX_QUERY_LENGTH * 2 || query.codePointCount(0, query.length) > MAX_QUERY_LENGTH) {
            return ItemSearchResult.NotFound
        }
        val canonicalQuery = canonical(query)
        val namespace = canonicalQuery.substringBefore(':').takeIf { ':' in canonicalQuery && namespacePattern.matches(it) }
        val typedPath = if (namespace == null) canonicalQuery else canonicalQuery.substringAfter(':').trim()
        val term = fold(typedPath)
        if (term.isEmpty() && (namespace == null || typedPath.isEmpty())) return ItemSearchResult.Empty
        if (term.codePointCount(0, term.length) > MAX_QUERY_LENGTH) return ItemSearchResult.NotFound

        val matches = TreeSet(candidateOrder)
        for (item in items) {
            val id = canonical(item.id)
            if (namespace != null && id.substringBefore(':', DEFAULT_NAMESPACE) != namespace) continue
            val path = id.substringAfter(':')
            val rank = if (namespace != null && path == typedPath) {
                EXACT_QUALIFIED_ID
            } else {
                if (term.isEmpty()) continue
                matchRank(term, aliases(item, path, namespace, names, englishNames)) ?: continue
            }
            matches.consider(item, rank, MAX_MATCHES)
        }
        if (matches.isNotEmpty()) {
            val bestRank = matches.first().rank
            return ItemSearchResult.Matches(matches.asSequence()
                .takeWhile { bestRank > EXACT_ALIAS || it.rank == bestRank }
                .map { it.item }
                .toList())
        }

        val queryPoints = term.codePoints().toArray()
        val queryLength = queryPoints.count { it != ' '.code }
        if (queryLength < 2) return ItemSearchResult.NotFound
        val suggestions = TreeSet(candidateOrder)
        for (item in items) {
            val id = canonical(item.id)
            if (namespace != null && id.substringBefore(':', DEFAULT_NAMESPACE) != namespace) continue
            val distance = aliases(item, id.substringAfter(':'), namespace, names, englishNames)
                .minOfOrNull { typoDistance(queryPoints, queryLength, it.codePoints().toArray()) ?: Int.MAX_VALUE }
            if (distance != null && distance != Int.MAX_VALUE) suggestions.consider(item, distance, MAX_SUGGESTIONS)
        }
        return if (suggestions.isEmpty()) ItemSearchResult.NotFound
        else ItemSearchResult.Suggestions(suggestions.map { it.item })
    }

    private fun canonical(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .trim()

    private fun fold(value: String): String {
        // Accent-insensitive Latin search must not erase Japanese voicing or Indic vowel signs.
        val unaccented = Normalizer.normalize(value, Normalizer.Form.NFD).replace(latinMarks, "$1")
        return Normalizer.normalize(unaccented, Normalizer.Form.NFC).replace(separators, " ").trim()
    }

    private fun aliases(
        item: ItemSearchCandidate,
        path: String,
        namespace: String?,
        names: Map<String, String>,
        englishNames: Map<String, String>,
    ): Set<String> = buildSet {
        add(fold(path))
        if (namespace == null) {
            names[item.translationKey]?.let { add(fold(canonical(it))) }
            englishNames[item.translationKey]?.let { add(fold(canonical(it))) }
        }
        remove("")
    }

    private fun matchRank(term: String, aliases: Set<String>): Int? {
        var bestRank: Int? = null
        for (alias in aliases) {
            when {
                alias == term -> return EXACT_ALIAS
                alias.startsWith(term) -> bestRank = PREFIX
                bestRank == null && term in alias -> bestRank = SUBSTRING
            }
        }
        return bestRank
    }

    private data class RankedCandidate(val item: ItemSearchCandidate, val rank: Int)

    private fun TreeSet<RankedCandidate>.consider(item: ItemSearchCandidate, rank: Int, limit: Int) {
        val ranked = RankedCandidate(item, rank)
        if (size == limit && candidateOrder.compare(ranked, last()) >= 0) return
        if (add(ranked) && size > limit) pollLast()
    }

    private fun typoDistance(query: IntArray, queryLength: Int, alias: IntArray): Int? {
        val limit = when (minOf(queryLength, alias.count { it != ' '.code })) {
            in 0..2 -> {
                // For short names, only a reversal of the two characters is strong enough evidence.
                return 1.takeIf { query.size == 2 && alias.size == 2 && query[0] == alias[1] && query[1] == alias[0] }
            }
            in 3..6 -> 1
            in 7..11 -> 2
            else -> 3
        }
        return boundedEditDistance(query, alias, limit)
    }

    /** Optimal string alignment distance over Unicode code points, with adjacent transposition as one edit. */
    private fun boundedEditDistance(query: IntArray, alias: IntArray, limit: Int): Int? {
        if (abs(query.size - alias.size) > limit) return null
        val outside = limit + 1
        var twoBack = IntArray(alias.size + 1)
        var previous = IntArray(alias.size + 1) { minOf(it, outside) }
        var current = IntArray(alias.size + 1)
        for (i in 1..query.size) {
            // A cell outside the band already needs more insertions/deletions than allowed.
            val start = maxOf(1, i - limit)
            val end = minOf(alias.size, i + limit)
            current[start - 1] = if (start == 1) minOf(i, outside) else outside
            if (end < alias.size) current[end + 1] = outside
            for (j in start..end) {
                val substitution = if (query[i - 1] == alias[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + substitution)
                if (i > 1 && j > 1 && query[i - 1] == alias[j - 2] && query[i - 2] == alias[j - 1]) {
                    current[j] = minOf(current[j], twoBack[j - 2] + 1)
                }
            }
            val next = twoBack
            twoBack = previous
            previous = current
            current = next
        }
        return previous[alias.size].takeIf { it <= limit }
    }
}
