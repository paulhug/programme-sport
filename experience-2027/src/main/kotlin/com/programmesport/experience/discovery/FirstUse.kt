package com.programmesport.experience.discovery

/*
 * R21 — découverte (décision D6, ARBITRAGES-UX-2027). La découverte passe d'abord par les états vides de chaque univers
 * (une phrase, une action réelle). Une indication de première fois ne vient qu'en complément, quand l'écran montre déjà
 * quelque chose qu'une personne sans historique ne peut pas comprendre seule :
 *  - au plus une par écran, en ligne (jamais une surcouche), fermable, retenue une fois fermée ;
 *  - jamais pendant une séance en cours ;
 *  - elle disparaît d'elle-même quand sa condition n'est plus vraie (une personne expérimentée ne la voit jamais) ;
 *  - aucune donnée inventée : le texte décrit l'application, pas la personne.
 * Pur : l'hôte fournit les faits et les identifiants fermés ; la mémoire est une capacité de l'hôte.
 */

enum class FirstUseScreen { TODAY, TRAINING, OUTDOOR, HEALTH, PROGRESS, PROGRAMS, ASSISTANT, LIBRARY }

/** Faits lus par l'hôte. Aucun n'est une donnée de santé ; aucun n'est écrit. */
data class FirstUseFacts(
    /** Activités terminées enregistrées au journal (toutes sources). */
    val activitiesRecorded: Int,
    /** Une séance est ouverte : aucune indication, nulle part. */
    val liveSession: Boolean,
    /** La première séance proposée est une prise de repères (`Plan.calibration`). */
    val firstSessionIsCalibration: Boolean = false,
)

data class FirstUseHint(val id: String, val screen: FirstUseScreen, val titleFr: String, val bodyFr: String) {
    /** Une seule action : fermer. Le libellé dit ce que fait le geste, sans culpabiliser. */
    val closeFr: String get() = "Compris"
}

class FirstUseRule(val hint: FirstUseHint, val applies: (FirstUseFacts) -> Boolean)

object FirstUse {
    /** Aujourd'hui, installation sans historique : pourquoi la première séance proposée est une prise de repères. */
    val TODAY_CALIBRATION = FirstUseHint(
        "today.first-calibration", FirstUseScreen.TODAY, "Pour commencer",
        "Sans historique, la séance proposée est une prise de repères : courte et facile, elle situe votre point de départ. " +
            "Rien n'est enregistré sans votre validation ; une autre activité reste possible.",
    )

    /** Règles du produit. Un autre écran ajoute la sienne ici (une par écran au plus), pas une seconde mécanique. */
    val rules: List<FirstUseRule> = listOf(
        FirstUseRule(TODAY_CALIBRATION) { it.activitiesRecorded == 0 && it.firstSessionIsCalibration },
    )

    /** L'indication à montrer sur [screen], ou null. */
    fun hint(screen: FirstUseScreen, facts: FirstUseFacts, closed: Set<String>, rules: List<FirstUseRule> = this.rules): FirstUseHint? {
        if (facts.liveSession) return null
        return rules.firstOrNull { it.hint.screen == screen && it.hint.id !in closed && it.applies(facts) }?.hint
    }
}
