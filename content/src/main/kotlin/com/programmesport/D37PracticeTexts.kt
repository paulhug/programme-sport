package com.programmesport

/** Owner-authored prudence rules: D-37, not a dose or a performance standard. */
object D37PracticeTexts {
    val technicalDescent: List<String> = listOf(
        "Regarde loin.",
        "Garde des pas courts.",
        "Utilise tes bras pour l’équilibre.",
        "Les bâtons sont permis si tu les as déclarés.",
        "Élargis le terrain par paliers déclarés : sec et roulant, puis racines et cailloux, puis raide ; jamais sans déclaration explicite.",
    )
    val nightChecklist: List<String> = listOf(
        "Frontale et éclairage de secours chargés.",
        "Itinéraire déjà parcouru de jour.",
        "Quelqu’un prévenu, avec l’heure de retour.",
        "Vêtement chaud.",
    )
    const val NIGHT_INCOMPLETE = "Si un point manque, la séance reste de jour."
    const val DESCENT_SAFETY = "Reste sur un sentier balisé ; hors sentier, renonce. Pas de premières expositions sur sol mouillé. En cas de douleur active de cheville ou de genou, mets la pratique en pause. Un stage ou un club de trail reste conseillé."
    const val PERSONAL_LIMIT = "Repère personnel facultatif, comparable uniquement à lui-même dans les mêmes conditions et la même version. Il ne donne jamais de niveau ni de percentile. Aucune vitesse cible n’est prescrite."
}
