package com.programmesport

/** D-36 : une question qui porte sur le chemin commun des ambitions (hors ligne, sans outils). */
object CheminQuestion {
    private val patterns = listOf(
        Regex("\\b(mon|ton|notre) chemin\\b"),
        Regex("\\bmes ambitions\\b"),
        Regex("\\bcompos\\w* (mon|un|le) (chemin|plan|programme)\\b"),
        Regex("\\b(plan|programme|préparation) pour (mon|mes) (ambition|objectif)s?\\b"),
        Regex("\\bcomment (atteindre|réaliser|préparer) (mon|mes) (ambition|objectif)s?\\b"),
    )
    private val why = Regex("\\bpourquoi\\b.*\\b(chemin|programme|plan)\\b.*\\b(chang|modifi|bougé|révis)|\\b(chemin|programme|plan)\\b.*\\b(a changé|a été modifié|révis)")
    /** « Pourquoi mon chemin a changé ? » : outil pourquoi_chemin_change plutôt que composer_chemin. */
    fun asksWhyChanged(text: String): Boolean = why.containsMatchIn(text.lowercase().replace('’', '\''))

    fun matches(text: String): Boolean {
        if (asksWhyChanged(text) && Regex("\\b(mon|ton|le|mes) (chemin|programme|plan)").containsMatchIn(text.lowercase())) return true
        val t = text.lowercase().replace('’', '\'')
        if (Regex("\\bchemin (de randonnée|de terre|forestier|côtier)|\\bitinéraire|\\bsentier").containsMatchIn(t)) return false
        return patterns.any { it.containsMatchIn(t) }
    }
}

