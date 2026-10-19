// COPIE VERBATIM (tests seulement) de paulhug/programme-sport@06429c10 experience-2027/src/main/kotlin/com/programmesport/experience/training/ChainedSession.kt — CW-ENGINES-002. Ne pas modifier ici.
package com.programmesport.experience.training

import com.programmesport.HumanDuration

/**
 * Une séance enchaînée (HYROX, multisport — décision D1, `docs/design/ARBITRAGES-UX-2027.md`) : des **phases** successives,
 * chacune faite d'étapes ordinaires du plan et gardant **sa** métrique, reliées par des **transitions** dont la durée est
 * fondée (avec sa base) ou inconnue. Ce n'est pas un autre produit : l'aperçu, la partition et la séance vivante la lisent
 * en plus du plan, sans rien changer à ce que le plan prescrit.
 *
 * Contrat de présentation : les moteurs (Mistral Lab : `HyroxPrograms`, `MultisportContract`) fournissent les phases par un
 * adaptateur ; aucune durée n'est inventée ici, aucune métrique n'est convertie d'une discipline à l'autre.
 */
data class ChainedPhase(
    val id: String,
    /** 1 … N, sans trou. */
    val order: Int,
    /** Sport du pack (`run`, `bike`, `swim`, `hyrox`…), pour l'icône. */
    val sportKey: String,
    /** « Course 1 · 1 km », « Station · Wall ball ». */
    val titleFr: String,
    /** Étapes du plan qui forment la phase, dans l'ordre du plan. */
    val stepIds: List<String>,
    /** La métrique prescrite de **cette** discipline (« 5:10/km », « 2:05/100 m », « 32 km/h »), sinon `null`. */
    val metricFr: String? = null,
    /** Mention neutre d'enchaînement (« après plus d'une heure d'effort : endurance seulement »), sinon `null`. */
    val chainedNoteFr: String? = null,
)

data class ChainedTransition(
    val fromId: String,
    val toId: String,
    /** `null` : durée inconnue — jamais remplacée par une valeur. */
    val plannedSeconds: Int? = null,
    /** Base de la durée (« objectif explicite », « référence du 12 mars »), obligatoire quand elle existe. */
    val basisFr: String? = null,
)

data class ChainedPlan(val phases: List<ChainedPhase>, val transitions: List<ChainedTransition> = emptyList()) {
    init {
        require(phases.size >= 2) { "Une séance enchaînée a au moins deux phases." }
        require(phases.map { it.id }.distinct().size == phases.size) { "Identifiant de phase en double." }
        require(phases.sortedBy { it.order }.map { it.order } == (1..phases.size).toList()) { "Ordres de phase : 1 à N, sans trou ni doublon." }
        require(phases.all { it.stepIds.isNotEmpty() }) { "Une phase sans étape ne se dessine pas." }
        val steps = phases.flatMap { it.stepIds }
        require(steps.distinct().size == steps.size) { "Une étape appartient à une seule phase." }
        val byId = phases.associateBy { it.id }
        transitions.forEach { t ->
            val from = requireNotNull(byId[t.fromId]) { "Transition depuis une phase inconnue : ${t.fromId}" }
            val to = requireNotNull(byId[t.toId]) { "Transition vers une phase inconnue : ${t.toId}" }
            require(to.order == from.order + 1) { "Une transition relie deux phases successives." }
            require(t.plannedSeconds == null || (t.plannedSeconds > 0 && !t.basisFr.isNullOrBlank())) {
                "Une durée de transition exige sa base ; sans base, elle reste inconnue."
            }
        }
        require(transitions.map { it.fromId }.distinct().size == transitions.size) { "Transition en double." }
    }

    val ordered: List<ChainedPhase> get() = phases.sortedBy { it.order }

    fun phaseOf(stepId: String): ChainedPhase? = phases.firstOrNull { stepId in it.stepIds }

    /** La transition qui suit [phaseId] ; absente du plan = durée inconnue. */
    fun after(phaseId: String): ChainedTransition? {
        val phase = phases.firstOrNull { it.id == phaseId } ?: return null
        val next = phases.firstOrNull { it.order == phase.order + 1 } ?: return null
        return transitions.firstOrNull { it.fromId == phaseId } ?: ChainedTransition(phaseId, next.id)
    }

    /** « Phase 2 sur 4 · Vélo 40 km » */
    fun positionFr(phase: ChainedPhase): String = "Phase ${phase.order} sur ${phases.size} · ${phase.titleFr}"
}

object ChainedPlans {
    const val UNKNOWN_FR = "durée inconnue"

    /** « Transition vélo → course · 2 min (objectif explicite) » ou « … · durée inconnue ». */
    fun transitionFr(plan: ChainedPlan, t: ChainedTransition): String {
        val from = plan.phases.first { it.id == t.fromId }.titleFr
        val to = plan.phases.first { it.id == t.toId }.titleFr
        return "Transition $from → $to · " + durationFr(t)
    }

    fun durationFr(t: ChainedTransition): String = t.plannedSeconds?.let {
        "${HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS)} (${t.basisFr})"
    } ?: UNKNOWN_FR
}
