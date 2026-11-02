package com.programmesport

import com.programmesport.chemin.c5.D37ExistingEasyOuting

/** D38: annotate a real existing easy prescription with the chosen carried mass, never create a run. */
object RaceKitRun {
    const val VERSION = "d38-race-kit-v1"
    const val MAX_KG = 3.0
    private const val DAY = LoadedCarryFacts.DAY

    fun apply(pack: Pack, existing: D37ExistingEasyOuting, journal: SelfJournal, now: Long, startAt: Long,
        request: RaceKitRequest): RaceKitReport {
        val original = existing.plan
        val notes = listOf("Sac de course réel seulement ; aucune moyenne avec farmer ou suitcase.",
            "Même durée et même intensité que la sortie facile déjà prescrite ; aucun volume ajouté.",
            "La charge doit être conservée dans Activity.carriedKg lors d’une éventuelle adoption explicite ; ce lecteur n’écrit rien.")
        fun refused(reasons: List<String>) = RaceKitReport(original, null, null, false, reasons, emptyList(), notes)
        val blockers = LoadedCarryFacts.commonBlockers(journal, now, startAt, request.heat, running = true)
        if (blockers.isNotEmpty()) return refused(blockers)
        val kg = request.carriedKg?.takeIf { it.isFinite() && it > 0 && it <= MAX_KG }
            ?: return refused(listOf("Déclare le sac de course réel, strictement positif et au plus 3 kg ; courir avec plus de 3 kg n’est pas proposé."))
        val state = LoadedCarryFacts.state(journal, now)
            ?: return refused(listOf("Les têtes canoniques et les références de la sortie doivent être cohérentes."))
        val source = request.deadline ?: return refused(listOf("Choisis une échéance canonique explicite ; aucun horizon n’est transformé en date."))
        val head = state.heads[source.kind to source.id]
        if (source.kind != "goal" || head == null || head.deleted || source.revision != head.id ||
            source.at?.let { it != head.at } == true)
            return refused(listOf("La référence exacte de l’échéance a changé ou n’est pas disponible."))
        val goal = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull()
            ?: return refused(listOf("L’échéance choisie n’est pas une référence canonique valide."))
        val deadline = goal.deadline
        if (goal.id != source.id || !Coach.active(goal) || goal.modified !in 0..now || deadline == null ||
            deadline <= startAt || deadline - startAt >= 12 * 7 * DAY)
            return refused(listOf("Le sac de course se prépare à moins de 12 semaines d’une échéance future explicitement déclarée."))
        if (!LoadedCarryFacts.cadence(state.activities, now, startAt, 7, LoadedCarryFacts::loadedRun))
            return refused(listOf("Il faut au moins 7 jours entre sorties avec sac de course, réalisées ou déjà prévues."))
        if (original.sport != "run" || original.calibration || original.steps.any { it.hard } ||
            original.steps.any { step -> RestrictionGate.matching(step, pack.exercises.singleOrNull { it.id == step.exercise }, journal.input.pain, now).isNotEmpty() })
            return refused(listOf("Le kit demande une sortie facile déjà prescrite et encore compatible avec les restrictions."))
        val safeInput = journal.input.copy(activities = state.activities.filter { ActivityFacts.isObserved(it) && it.at <= now },
            pain = journal.input.pain.filter { RestrictionGate.isOpen(it, now) })
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val errors = Validator(pack).errors(original, safeInput.equipment) +
            original.steps.flatMap { engine.stepSafetyErrors(it, safeInput, false) }
        if (errors.isNotEmpty()) return refused(errors.distinct())
        val sources = listOf(SourceRef("goal", source.id, head.id, head.at)) +
            state.activities.filter { ActivityFacts.isObserved(it) && it.at <= now }
                .mapNotNull { state.source("activity", it.id, it.at) }
        return RaceKitReport(original, original, kg, true, emptyList(), sources, notes)
    }

}
