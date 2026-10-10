package com.programmesport

import java.text.Normalizer
import java.util.Locale

/** Search only supplied content; no private-data discovery or fabricated results.
 * Short terms stay strict; longer words tolerate a small, bounded edit distance. */
object ContentSearch {
    private fun words(text: String) = Normalizer.normalize(text.take(4000), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).replace("œ", "oe")
        .split(Regex("[^\\p{L}\\p{N}]+" )).filter { it.isNotEmpty() }.map { it.take(64) }

    fun matches(query: String, content: Iterable<String>): Boolean {
        val sought = words(query.take(200)).take(16)
        if (sought.isEmpty()) return true
        val available = content.flatMap(::words)
        return sought.all { term -> available.any { word ->
            word.startsWith(term) || (term.length >= 5 && word.first() == term.first() && close(term, word, if (term.length >= 9) 2 else 1))
        } }
    }

    private fun close(a: String, b: String, limit: Int): Boolean {
        if (kotlin.math.abs(a.length - b.length) > limit) return false
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val row = IntArray(b.length + 1); row[0] = i + 1
            for (j in b.indices) row[j + 1] = minOf(row[j] + 1, previous[j + 1] + 1, previous[j] + if (a[i] == b[j]) 0 else 1)
            if (row.minOrNull()!! > limit) return false
            previous = row
        }
        return previous[b.length] <= limit
    }
}
