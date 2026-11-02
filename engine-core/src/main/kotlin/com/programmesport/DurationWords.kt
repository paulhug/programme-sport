package com.programmesport

/**
 * La durée d'une séance telle qu'une personne l'écrit, en minutes (D-24, défaut vu en recette :
 * « un programme de 90 min » devenu 90 s ou 15 min). Une seule lecture pour tout le moteur.
 *
 * Reconnaît : « 90 min », « 90min », « 45 minutes », « 1h30 », « 1 h 30 », « 1h », « 2 heures »,
 * « 1 heure 30 », « 1h et demie », « une heure et demie », « une demi-heure », « trois quarts d'heure »,
 * « une heure », « deux heures ». Le texte doit être replié (minuscules, sans accents) ; l'apostrophe
 * peut être droite, typographique ou remplacée par une espace.
 */
object DurationWords {
    private val WORD_NUM = mapOf("une" to 1, "un" to 1, "deux" to 2, "trois" to 3, "quatre" to 4)
    private val HM = Regex("\\b(\\d{1,2})\\s*h(?:eures?)?\\s*(\\d{2})\\b(?!\\s*(?:km|m\\b))")
    private val H_HALF = Regex("\\b(\\d{1,2}|une|un|deux|trois)\\s*(?:h|heures?)\\s*(?:et\\s*)?demie?\\b")
    private val H = Regex("\\b(\\d{1,2}|une|un|deux|trois|quatre)\\s*(?:h|heures?)\\b(?!\\s*\\d)")
    private val MIN = Regex("\\b(\\d{1,3})\\s*(?:min|mn|minutes?)\\b")
    private val HALF_HOUR = Regex("\\bdemi[- ]?heure\\b")
    private val THREE_QUARTERS = Regex("\\btrois quarts? d.?\\s?heure\\b")
    private val QUARTER = Regex("\\bun quart d.?\\s?heure\\b")

    fun minutes(flat: String): Int? {
        HM.find(flat)?.let { return it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
        H_HALF.find(flat)?.let { return number(it.groupValues[1]) * 60 + 30 }
        MIN.find(flat)?.let { return it.groupValues[1].toInt() }
        if (THREE_QUARTERS.containsMatchIn(flat)) return 45
        if (HALF_HOUR.containsMatchIn(flat)) return 30
        if (QUARTER.containsMatchIn(flat)) return 15
        H.find(flat)?.let { return number(it.groupValues[1]) * 60 }
        return null
    }

    private fun number(s: String) = WORD_NUM[s] ?: s.toInt()
}
