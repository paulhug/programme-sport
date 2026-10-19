package com.programmesport.experience.journal

/*
 * Le statut d'une activité du journal, une seule fonction pour Aujourd'hui, le journal, la fiche, le calendrier, Progrès
 * et l'Assistant (décision CV-JOURNAL-6, convergence du 18 octobre 2026 ; révise CW-OUTDOOR-005 §2, §3 et §6 au titre
 * de sa réserve §7). Avant elle, une sortie non retenue et un conflit de sources portaient le même « À relire », étaient
 * comptés dans « Conflits à arbitrer », et le statut se calculait de deux façons selon l'univers.
 *
 * Règles :
 *  - une sortie non retenue n'est jamais une alerte : ni badge, ni « Conflits à arbitrer » ; elle reste consultable ;
 *  - « À relire » est réservé aux valeurs en conflit avec une autre source, avec l'action d'arbitrage existante ;
 *  - la qualification se lit de raisons typées, jamais du nom de source affiché (`OutdoorJournal.INCOMPLETE_SOURCE`,
 *    `ActivityFacts.kt:34`) : renommer l'affichage ne requalifie aucune sortie ; l'entrée ne contient d'ailleurs aucun nom ;
 *  - une raison inconnue n'est jamais devinée : sans raison persistée, la sortie est dite « hors comparaison », sans cause.
 *
 * ## Adaptateur Work / Codex (CW-OUTDOOR-006)
 *
 * [JournalStatusInput2027] depuis `Activity` et son `OutdoorActivityLink`, champ à champ :
 *  - `outdoor` = `activity.sources.any { it.recordId?.startsWith("outdoor:") == true }` ;
 *  - `notRetained` = raisons persistées par Work avec l'association (à ajouter : `OutdoorActivityLink.unqualified`), calculées
 *    là où `OutdoorJournal.publication` décide `qualified` : `!complete` (interruption, `SampleUse.GAP`, fenêtre non couverte)
 *    → [NotRetainedReason2027.DATA_GAPS] ; `!good.all { it.accuracyM != null }` → [NotRetainedReason2027.ACCURACY_UNKNOWN] ;
 *    `distance == null` → [NotRetainedReason2027.DISTANCE_NOT_MEASURED] ; `duration == null` →
 *    [NotRetainedReason2027.DURATION_NOT_RECORDED] ; sortie déjà liée sans raison persistée et `reviewState == TO_REVIEW` →
 *    [NotRetainedReason2027.UNSPECIFIED] (jamais une cause supposée) ; sortie qualifiée → ensemble vide ;
 *  - `conflicted` = `activity.conflicts.isNotEmpty()` ; pour une activité non Outdoor, `reviewState == TO_REVIEW` aussi
 *    (révision Santé à arbitrer). Pour une sortie Outdoor, `TO_REVIEW` seul n'est **pas** un conflit : c'est la marque
 *    actuelle d'une sortie non qualifiée.
 */

/** Pourquoi une sortie ne sert pas de repère : un champ typé, persisté par Work avec l'association. */
enum class NotRetainedReason2027 {
    /** Interruption, trous de positions, fenêtre de mesure non couverte (`EffortContinuity.DATA_GAPS`). */
    DATA_GAPS,
    /** Précision des positions inconnue. */
    ACCURACY_UNKNOWN,
    /** Pas assez de positions précises pour mesurer une distance. */
    DISTANCE_NOT_MEASURED,
    /** Aucune durée du départ à l'arrêt. */
    DURATION_NOT_RECORDED,
    /** Sortie liée avant la persistance des raisons : non retenue, cause non conservée. */
    UNSPECIFIED,
}

data class JournalStatusInput2027(
    val outdoor: Boolean,
    /** Vide : la sortie sert de repère. Ignoré hors Outdoor. */
    val notRetained: Set<NotRetainedReason2027> = emptySet(),
    /** Des valeurs diffèrent d'une autre source et attendent un arbitrage. */
    val conflicted: Boolean = false,
)

enum class JournalStatusKind2027 { RETAINED, NOT_RETAINED, TO_REVIEW }

data class JournalStatus2027(
    val kind: JournalStatusKind2027,
    /** Pastille (« Trace incomplète · hors comparaison », « À relire ») ; null : rien à dire, l'activité compte. */
    val labelFr: String?,
    /** La phrase de la fiche ; dans une liste, la pastille suffit. */
    val sentenceFr: String?,
    /** L'action d'arbitrage existante, seulement pour un conflit. */
    val actionFr: String?,
    /** Compte dans les alertes, les badges et « Conflits à arbitrer » : seulement un conflit. */
    val alert: Boolean,
    /** Sert de repère de progression et de référence pour le Coach. */
    val countsAsReference: Boolean,
)

object JournalStatus {
    const val TO_REVIEW_FR = "À relire"
    const val TO_REVIEW_SENTENCE_FR = "Certaines valeurs diffèrent d'une autre source."
    /** Action d'arbitrage existante (`AssistantScreen.kt`), inchangée. */
    const val ARBITRATE_FR = "Choisissez la mesure à conserver"

    const val GAPS_FR = "Trace incomplète · hors comparaison"
    const val GPS_FR = "Mesure GPS insuffisante · hors comparaison"
    const val GPS_SENTENCE_FR = "Positions trop imprécises pour mesurer la distance : la sortie reste dans votre journal, sans servir de repère."
    const val OTHER_FR = "Hors comparaison"
    /** Phrase décidée en CW-OUTDOOR-005 §2, gardée pour le cas sans cause conservée. */
    const val OTHER_SENTENCE_FR = "Consultable dans le journal ; ne sert ni de repère de progression ni de référence pour le Coach."

    /** Sous « Reprise après interruption », au Coach, quand de telles sorties existent sur 28 jours. */
    const val COACH_INCOMPLETE_FR = "Sorties Outdoor incomplètes : visibles dans votre journal, non comptées par le Coach."

    /** La seule fonction de statut. Un conflit l'emporte : il demande un geste ; sinon, la première cause dans l'ordre de l'énumération. */
    fun of(input: JournalStatusInput2027): JournalStatus2027 {
        val reasons = if (input.outdoor) input.notRetained else emptySet()
        if (input.conflicted) return JournalStatus2027(JournalStatusKind2027.TO_REVIEW, TO_REVIEW_FR, TO_REVIEW_SENTENCE_FR, ARBITRATE_FR,
            alert = true, countsAsReference = false)
        if (reasons.isEmpty()) return JournalStatus2027(JournalStatusKind2027.RETAINED, null, null, null, alert = false, countsAsReference = true)
        val (label, sentence) = when {
            NotRetainedReason2027.DATA_GAPS in reasons -> GAPS_FR to ActivityDurations.lines(null, null, ActivityDurations.Case.DATA_GAPS).activeNoteFr!!
            NotRetainedReason2027.ACCURACY_UNKNOWN in reasons || NotRetainedReason2027.DISTANCE_NOT_MEASURED in reasons -> GPS_FR to GPS_SENTENCE_FR
            else -> OTHER_FR to OTHER_SENTENCE_FR
        }
        return JournalStatus2027(JournalStatusKind2027.NOT_RETAINED, label, sentence, null, alert = false, countsAsReference = false)
    }

    /** Ligne du Coach : null s'il n'y a aucune sortie Outdoor non retenue sur les 28 derniers jours. */
    fun coachLineFr(notRetainedOutdoorIn28Days: Int): String? = COACH_INCOMPLETE_FR.takeIf { notRetainedOutdoorIn28Days > 0 }

    /** Le nombre d'alertes d'une liste (badge, « Conflits à arbitrer ») : jamais une sortie non retenue. */
    fun alertCount(inputs: List<JournalStatusInput2027>): Int = inputs.count { of(it).alert }
}
