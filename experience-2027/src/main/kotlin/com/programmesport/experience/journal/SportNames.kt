package com.programmesport.experience.journal

/**
 * Le nom affiché d'un sport, le même partout : journal, « Changer ma séance », Outdoor, Progrès, Coach et Assistant
 * (décision CV-COMMUN-4, convergence du 18 octobre 2026). Avant elle, un même sport portait trois noms selon l'univers
 * (« Marche lestée », « Marche avec charge (ruck) », « hike » brut). L'identifiant n'est jamais affiché.
 */
object SportNames {
    const val UNKNOWN_FR = "Activité sportive"

    private val NAMES = mapOf(
        "run" to "Course", "trail" to "Trail", "walk" to "Marche", "hike" to "Randonnée", "ruck" to "Marche chargée",
        "bike" to "Vélo", "mtb" to "VTT", "swim" to "Natation", "row" to "Rameur", "hyrox" to "HYROX", "climb" to "Escalade",
        "mobility" to "Mobilité", "strength" to "Musculation", "other" to "Autre activité",
    )

    /** Identifiants connus, dans l'ordre d'un sélecteur de sport. */
    val ids: List<String> get() = NAMES.keys.toList()

    fun fr(id: String?): String = id?.trim()?.lowercase()?.let(NAMES::get) ?: UNKNOWN_FR

    fun isKnown(id: String?): Boolean = id?.trim()?.lowercase() in NAMES
}
