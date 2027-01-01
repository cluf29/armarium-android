package ch.cluf.armarium.core

import java.text.Normalizer
import java.util.Locale

/**
 * Accent- and case-insensitive full-text matching. Every whitespace-separated
 * query token must match somewhere in the haystack (AND semantics).
 */
object Search {
    private val COMBINING_MARKS = Regex("\\p{M}+")
    private val WHITESPACE = Regex("\\s+")

    /** Lowercases, strips diacritics and collapses whitespace. */
    fun normalize(text: String): String {
        val lowered = text.trim().lowercase(Locale.ROOT)
        val decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD)
        return decomposed.replace(COMBINING_MARKS, "").replace(WHITESPACE, " ").trim()
    }

    /** Splits [query] on whitespace and normalizes each non-empty token. */
    fun tokenize(query: String): List<String> =
        normalize(query).split(' ').filter { it.isNotEmpty() }

    /** True when every token is contained in the normalized haystack fields. */
    fun matchesAll(haystack: List<String?>, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val joined = haystack.filterNotNull().joinToString(" ") { normalize(it) }
        return tokens.all { joined.contains(it) }
    }

    /** Single-field variant of [matchesAll]. */
    fun matchesAll(haystack: String?, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val normalized = normalize(haystack.orEmpty())
        return tokens.all { normalized.contains(it) }
    }

    /** Convenience: tokenizes [query] and applies [matchesAll]. */
    fun matchesText(haystack: List<String?>, query: String): Boolean =
        matchesAll(haystack, tokenize(query))
}
