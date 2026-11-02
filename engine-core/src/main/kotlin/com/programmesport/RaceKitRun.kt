package com.programmesport

import com.programmesport.chemin.c5.D37ExistingEasyOuting
import java.time.ZoneId

/** D38: annotate a real existing easy prescription with the chosen carried mass, never create a run. */
object RaceKitRun {
    const val VERSION = "d38-race-kit-v1"
    const val MAX_KG = 3.0
    private const val DAY = LoadedCarryFacts.DAY

    fun apply(pack: Pack, existing: D37ExistingEasyOuting, journal: SelfJournal, now: Long, startAt: Long,
        request: RaceKitRequest, defaultZone: ZoneId = ZoneId.systemDefault()): RaceKitReport {
        val original = existing.plan
        val notes = listOf("Utilise ton vrai sac de course.", "Garde la durée et l'intensité de ta sortie facile.")
        fun refused(reasons: List<String>, sources: List<SourceRef> = emptyList()) =
            RaceKitReport(original, null, null, false, reasons, sources, notes)
        val zone = LoadedCarryFacts.zone(journal, defaultZone) ?: return refused(listOf("Le fuseau indiqué n'est pas valide."))
        val blockers = LoadedCarryFacts.commonBlockers(journal, now, startAt, request.heat, running = true, zone = zone)
        if (blockers.isNotEmpty()) return refused(blockers)
        val kg = request.carriedKg?.takeIf { it.isFinite() && it > 0 && it <= MAX_KG }
            ?: return refused(listOf("Poids de ton sac de course (3 kg au plus)."))
        val state = LoadedCarryFacts.state(journal, now)
            ?: return refused(listOf("Ton journal a changé : relis ta sortie."))
        val source = request.deadline ?: return refused(listOf("Choisis une date d'échéance."))
        val head = state.heads[source.kind to source.id]
        if (source.kind != "goal" || head == null || head.deleted || source.revision != head.id ||
            source.at?.let { it != head.at } == true)
            return refused(listOf("Ton échéance a changé : relis-la."))
        val goal = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull()
            ?: return refused(listOf("Ton échéance a changé : relis-la."))
        val deadline = goal.deadline
        if (goal.id != source.id || !Coach.active(goal) || goal.modified !in 0..now || deadline == null ||
            deadline <= startAt || deadline - startAt >= 12 * 7 * DAY)
            return refused(listOf("Choisis une échéance à venir, dans moins de 12 semaines."))
        val cadence = LoadedCarryFacts.cadenceBlocker(state.activities, now, startAt, 7, zone, LoadedCarryFacts::loadedRun)
        if (cadence != null) return refused(listOf(cadence), state.activities.filter { LoadedCarryFacts.loadedRun(it) &&
            (ActivityFacts.isIntent(it) || ActivityFacts.isObserved(it) && it.at <= now) }
            .mapNotNull { state.source("activity", it.id, if (ActivityFacts.isIntent(it)) state.heads.getValue("activity" to it.id).recorded else it.at) })
        if (original.sport != "run" || original.calibration || original.steps.any { it.hard } ||
            original.steps.any { step -> RestrictionGate.matching(step, pack.exercises.singleOrNull { it.id == step.exercise }, journal.input.pain, now).isNotEmpty() })
            return refused(listOf("Il faut d'abord une sortie facile prévue et compatible avec tes restrictions."))
        val safeInput = journal.input.copy(settings = journal.input.settings.copy(timeZoneId = zone.id), activities = state.activities.filter { ActivityFacts.isObserved(it) && it.at <= now },
            pain = journal.input.pain.filter { RestrictionGate.isOpen(it, now) })
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val errors = Validator(pack).errors(original, safeInput.equipment) +
            original.steps.flatMap { engine.stepSafetyErrors(it, safeInput, false) }
        if (errors.isNotEmpty()) return refused(listOf("Cette sortie ne convient pas à tes restrictions ou à ton matériel."))
        val sources = listOf(SourceRef("goal", source.id, head.id, head.at)) +
            state.activities.filter { ActivityFacts.isObserved(it) && it.at <= now }
                .mapNotNull { state.source("activity", it.id, it.at) }
        return RaceKitReport(original, original, kg, true, emptyList(), sources, notes)
    }

}
