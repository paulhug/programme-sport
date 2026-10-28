package com.programmesport

/**
 * Proposition pour Codex. [Coach.build] n'est pas modifié.
 *
 * Le fichier construit un [Engine] à la ligne 75, puis un second à la ligne 149
 * lorsque des séances enregistrées portent un objectif d'exercice :
 *
 * ```
 * val extra = if (relevant.isEmpty()) emptyList()
 *     else Engine(pack.copy(templates = relevant), clock).recommend(input).plans
 * ```
 *
 * Ce second [Engine] ne doit pas être fusionné avec le premier : son pack de
 * templates est différent. Quand `relevant` est vide, il n'est déjà pas créé.
 * À garder tel quel. Ne pas faire partager l'état des deux `recommend`.
 */
object CoachReception {
    const val FILE = "engine-core/src/main/kotlin/com/programmesport/Coach.kt"
    const val FIRST_ENGINE_LINE = 75
    const val SECOND_ENGINE_LINE = 149
    const val PROPOSAL_FR =
        "Garder les deux Engine lorsque les templates diffèrent. " +
            "Ne pas réutiliser l'Engine de la ligne 75 pour le recommend de la ligne 149. " +
            "Ne pas créer le second quand relevant est vide : c'est déjà le cas."

    const val COPILOT_CONTRACT_FR =
        "PR #220, commit ca9995f213b15dc08044f21da713a66105b7d65d. " +
            "Revue : SelfModel.sundayChapter, champ closure (WeekClosure), executes faux, sourceDigest à revérifier avant toute écriture. " +
            "Aperçu : com.programmesport.TomorrowPreview.loads (kilograms, loadKind, origin, incompatibleRules, sets, reps, equipmentId). " +
            "Le TomorrowPreview de experience.copilot ne porte pas ces champs : ne pas les inventer à l'écran. " +
            "Comparaisons P6 : HypothesisComparison.differences (minuteDelta, sessionDelta) et uncertainties, adoption fausse. " +
            "Unités : charges en kg selon LoadKind ; allures en s/km, et en min/km seulement comme secondes/60 de la même plage."
}
