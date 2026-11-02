package com.programmesport

/** D-36 : une question qui porte sur le chemin commun des ambitions (hors ligne, sans outils). */
object CheminQuestion {
    private val patterns = listOf(
        Regex("\\b(mon|ton|le|un|notre) chemin\\b"),
        Regex("\\bmes ambitions\\b"),
        Regex("\\bcompos\\w* (mon|un|le) (chemin|plan|programme)\\b"),
        Regex("\\b(plan|programme|préparation) pour (mon|mes) (ambition|objectif)s?\\b"),
        Regex("\\bcomment (atteindre|réaliser|préparer) (mon|mes) (ambition|objectif)s?\\b"),
    )
    fun matches(text: String): Boolean {
        val t = text.lowercase().replace('’', '\'')
        if (Regex("\\bchemin (de randonnée|de terre|forestier|côtier)|\\bitinéraire|\\bsentier").containsMatchIn(t)) return false
        return patterns.any { it.containsMatchIn(t) }
    }
}
