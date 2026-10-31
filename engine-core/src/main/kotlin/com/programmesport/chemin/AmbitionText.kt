package com.programmesport.chemin

import java.text.Normalizer

/** Outils de lecture : la phrase repliée (minuscules, sans accents, apostrophes droites) sert à reconnaître ; l'originale à citer. */
internal object AmbitionText {
    private val marks = Regex("\\p{M}+")

    fun fold(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "")
        .lowercase().replace('’', '\'').replace('×', 'x').replace(' ', ' ').replace(' ', ' ')

    fun has(folded: String, pattern: String): Boolean = Regex(pattern).containsMatchIn(folded)
    fun any(folded: String, vararg patterns: String): Boolean = patterns.any { has(folded, it) }
}
