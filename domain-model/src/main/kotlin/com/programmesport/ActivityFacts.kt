package com.programmesport

import java.util.Locale

/**
 * Sémantique unique des états d'activité — traçabilité prévu/proposé/commencé/réalisé/
 * partiellement réalisé/abandonné/corrigé (L-ML-09, SHA 525746d).
 *
 * Lois :
 * - Une séance PARTIAL a des séries RÉELLEMENT validées avant abandon : ces séries
 *   sont des faits qui alimentent les volumes d'exposition, mais la séance ne compte
 *   JAMAIS comme une séance réussie (compteur de séances réalisées = COMPLETED).
 * - Une séance ABANDONED sans aucune série réalisée n'alimente aucun volume.
 * - `corrected` est un fait de traçabilité (une correction a été appliquée après
 *   enregistrement) ; il ne change jamais l'état ni les volumes.
 */
object ActivityFacts {

    /** La séance compte comme réalisation complète (compteurs de séances, records de séance). */
    fun isCompleted(a: Activity): Boolean = a.state == ActivityState.COMPLETED

    /** Les séries de cette activité alimentent les volumes d'exposition. */
    fun setsAreFacts(a: Activity): Boolean =
        a.state == ActivityState.COMPLETED || a.state == ActivityState.PARTIAL

    /** L'activité apparaît dans le journal réalisé (ligne consultable, volumes inclus). */
    fun isObserved(a: Activity): Boolean =
        a.state == ActivityState.COMPLETED || a.state == ActivityState.PARTIAL

    /** L'activité est une intention (prévue ou proposée), jamais un fait. */
    fun outdoorNeedsReview(a: Activity): Boolean = a.sources.any {
        it.recordId?.startsWith("outdoor:") == true
    } && (a.state != ActivityState.COMPLETED || a.reviewState != ReviewState.VERIFIED ||
        a.conflicts.isNotEmpty() || a.sources.any {it.name == "Outdoor GPS · trace incomplète ou non qualifiée"})

    /** Technical host boundary; ordinary partial strength sets keep their existing semantics. */
    fun isTrainingInput(a: Activity): Boolean = isObserved(a) && !outdoorNeedsReview(a)

    fun isIntent(a: Activity): Boolean =
        a.state == ActivityState.PLANNED || a.state == ActivityState.PROPOSED

    /**
     * Libellé de journal, minuscule, aligné sur les sept états de 525746d.
     * « prévue » conserve le mot déjà affiché pour PLANNED ; les quatre états nouveaux
     * ne retombent pas sur « annulée ».
     */
    fun sentenceFr(state: ActivityState): String = when (state) {
        ActivityState.PLANNED -> "prévue"
        ActivityState.PROPOSED -> "proposée"
        ActivityState.STARTED -> "commencée"
        ActivityState.COMPLETED -> "réalisée"
        ActivityState.PARTIAL -> "partiellement réalisée"
        ActivityState.ABANDONED -> "abandonnée"
        ActivityState.CANCELLED -> "annulée"
    }

    fun shortFr(state: ActivityState): String =
        sentenceFr(state).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRENCH) else it.toString() }
}
