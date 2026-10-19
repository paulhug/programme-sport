package com.programmesport

/**
 * CW-ENGINES-002 (CV-MOTEURS-1 §4, décision D1) — adaptateur `HyroxPrograms.Report` → phases enchaînées.
 *
 * Aucun second système de composition : les phases sont LUES dans le plan déjà construit et
 * validé par [HyroxPrograms] (même ordre, mêmes étapes, aucune étape ajoutée ni retirée).
 * Le moteur ne produit aucun libellé : Experience (Claude) écrit `titleFr`, `metricFr`,
 * `chainedNoteFr` à partir des faits typés ci-dessous. Les transitions n'ont AUCUNE durée
 * prescrite par le moteur hybride (« enchaîner sans pause longue » n'est pas un nombre) :
 * `plannedSeconds` reste `null`, jamais remplacé par une valeur.
 *
 * Mêmes invariants que `experience.training.ChainedPlan` (≥ 2 phases, ordres 1..N sans trou,
 * ids uniques, une étape dans une seule phase, transitions entre phases successives, une
 * durée exige sa base) : vérifiés à la construction, et contre une copie verbatim de
 * `ChainedSession.kt` dans les tests.
 */
object HyroxChain {
    enum class PhaseKind { WARMUP, RUN, STATION, COOLDOWN }

    data class Phase(
        val id: String,
        /** 1 … N, sans trou. */
        val order: Int,
        /** Sport du pack pour l'icône : `run` pour une course, `hyrox` sinon. */
        val sportKey: String,
        val kind: PhaseKind,
        val stepIds: List<String>,
        /** Exercice de la station (ou `run`), `null` pour échauffement et retour au calme. */
        val exerciseId: String?,
        /** Rang 1…N parmi les phases de même nature (« Course 2 », « Station 3 »). */
        val indexInKind: Int,
        /** Allure prescrite de la course (s/km, plage), avec sa base ; `null` hors course. */
        val pace: StepPrescriptions.Pace?,
    )

    data class Transition(
        val fromId: String,
        val toId: String,
        /** `null` : durée inconnue. Le moteur hybride ne prescrit pas de durée de transition. */
        val plannedSeconds: Int? = null,
        /** Base de la durée, obligatoire quand elle existe. */
        val basis: String? = null,
    )

    data class Chain(val planId: String, val phases: List<Phase>, val transitions: List<Transition>) {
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
                require(t.plannedSeconds == null || (t.plannedSeconds > 0 && !t.basis.isNullOrBlank())) {
                    "Une durée de transition exige sa base ; sans base, elle reste inconnue."
                }
            }
            require(transitions.map { it.fromId }.distinct().size == transitions.size) { "Transition en double." }
        }
    }

    /** Le plan hybride en phases ; `null` si le rapport est un refus (aucune séance à enchaîner). */
    fun of(report: HyroxPrograms.Report): Chain? = report.plan?.let(::of)

    /** Variante qui transmet aussi la base d'allure exposée par [HyroxPrograms.explain]. */
    fun of(explained: HyroxPrograms.Explained): Chain? = explained.report.plan?.let { of(it, explained.intents) }

    fun of(plan: Plan, intents: Map<String, StepPrescriptions.Intent> = emptyMap()): Chain {
        require(plan.sport == "hyrox") { "Adaptateur réservé aux séances hybrides (sport ${plan.sport})." }
        fun kindOf(s: Step) = when {
            s.block == Block.WARMUP -> PhaseKind.WARMUP
            s.block == Block.MAIN && s.exercise == "run" -> PhaseKind.RUN
            s.block == Block.MAIN -> PhaseKind.STATION
            else -> PhaseKind.COOLDOWN
        }
        // Échauffement et retour au calme : une phase chacun (étapes contiguës) ;
        // chaque course et chaque station du bloc principal : une phase.
        val groups = mutableListOf<MutableList<Step>>()
        plan.steps.forEach { s ->
            val k = kindOf(s)
            val last = groups.lastOrNull()
            if (last != null && (k == PhaseKind.WARMUP || k == PhaseKind.COOLDOWN) && kindOf(last.first()) == k) last += s
            else groups += mutableListOf(s)
        }
        val counters = mutableMapOf<PhaseKind, Int>()
        val phases = groups.mapIndexed { i, steps ->
            val k = kindOf(steps.first())
            val n = (counters[k] ?: 0) + 1
            counters[k] = n
            val head = steps.first()
            Phase(
                id = "${plan.id}-phase-${i + 1}",
                order = i + 1,
                sportKey = if (k == PhaseKind.RUN) "run" else "hyrox",
                kind = k,
                stepIds = steps.map { it.id },
                exerciseId = if (k == PhaseKind.RUN || k == PhaseKind.STATION) head.exercise else null,
                indexInKind = n,
                pace = if (k == PhaseKind.RUN) head.paceLow?.let { low ->
                    StepPrescriptions.Pace(low, head.paceHigh ?: low, intents[head.id]?.paceBasis, intents[head.id]?.paceBasisAt, intents[head.id]?.zone)
                } else null,
            )
        }
        // Transitions : uniquement entre phases du bloc principal (course ↔ station, station ↔ station),
        // durée inconnue — le moteur ne la prescrit pas.
        val main = setOf(PhaseKind.RUN, PhaseKind.STATION)
        val transitions = phases.zipWithNext()
            .filter { (a, b) -> a.kind in main && b.kind in main }
            .map { (a, b) -> Transition(a.id, b.id) }
        return Chain(plan.id, phases, transitions)
    }
}
