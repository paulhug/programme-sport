package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.Instant
import java.time.ZoneId

/** Annotates exactly one easy C4 prescription. No new run, time reservation or inference from prose. */
object D38LoadedProjection {
    data class KitOption(val candidateId: String, val planId: String, val baseHash: String,
        val labelFr: String, val envelope: PathTimeEnvelope)

    fun baseHash(candidate: PathSessionCandidate): String = D37PracticeProjection.baseHash(candidate)

    private fun baseProject(goal: Goal, facts: PathFacts): PathProject = CheminProjector.project(
        AmbitionUnderstanding.understand(goal.name), facts, AmbitionProtocols.selections(goal, facts).filterValues {
            !D38LoadedMethods.handles(it) && !D37PracticeDeclaration.handles(it)
        })

    fun options(goal: Goal, facts: PathFacts): List<KitOption> {
        val head = facts.journal.entries.singleOrNull { it.kind == "goal" && !it.deleted && it.entity == goal.id }
            ?: return emptyList()
        if (runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() != goal) return emptyList()
        val base = runCatching { baseProject(goal, facts) }.getOrNull() ?: return emptyList()
        return base.sessions.mapNotNull { candidate ->
            val envelope = candidate.envelope ?: return@mapNotNull null
            if (candidate.carriedKg != null || D37ExistingEasyOuting.fromCandidate(candidate, base, facts) == null) return@mapNotNull null
            KitOption(candidate.id, candidate.plan.id, baseHash(candidate),
                "${candidate.plan.name} · ${envelope.estimatedMinutes} min · ${envelope.civilDay}", envelope)
        }
    }

    fun project(base: PathProject, facts: PathFacts): PathProject {
        val requested = base.requirements.filter { it.selection.scopeId == D38LoadedMethods.KIT_SCOPE &&
            D38LoadedMethods.handles(it.selection) }
        if (requested.isEmpty()) return base
        fun refused(reasons: List<String>): PathProject {
            val coverage = base.coverage.map { coverage -> if (coverage.requirement.id in requested.map { it.id })
                coverage.copy(seal = PathSeal.OUT_OF_SCOPE, reasonsFr = reasons) else coverage }
            return base.copy(reasonsFr = (base.reasonsFr + reasons).distinct(), coverage = coverage,
                seal = CheminProjector.coverageCeiling(coverage.map { it.requirement to it.seal }, base.ambitions))
        }
        if (requested.size != 1) return refused(listOf("Choisis un seul sac de course et une seule sortie pour cette proposition."))
        val resolved = D38LoadedMethods.resolve(requested.single(), facts)
            ?: return refused(listOf("La déclaration du sac manque ou a changé : relis-la."))
        val conditions = resolved.fields
        val selected = base.sessions.singleOrNull { it.id == conditions["candidate_id"] }
            ?: return refused(listOf("La sortie choisie n'est plus présente : relis la proposition."))
        val envelope = selected.envelope ?: return refused(listOf("Relis le jour et la durée de cette sortie."))
        if (selected.carriedKg != null || selected.plan.id != conditions["base_plan_id"] || baseHash(selected) != conditions["base_hash"] ||
            resolved.civilDay?.toString() != envelope.civilDay)
            return refused(listOf("La sortie facile ou son jour a changé : choisis à nouveau le sac."))
        val existing = D37ExistingEasyOuting.fromCandidate(selected, base, facts)
            ?: return refused(listOf("Il faut d'abord une sortie facile prévue."))
        val start = D38LoadedMethods.start(resolved, facts) ?: return refused(listOf("Choisis le jour de cette sortie."))
        val report = RaceKitRun.apply(facts.pack, existing, facts.journal, facts.at, start,
            RaceKitRequest(resolved.carriedKg, resolved.source, resolved.heat), ZoneId.of(envelope.zoneId))
        if (!report.applied || report.plan != selected.plan || report.carriedKg == null)
            return refused(report.blockers.ifEmpty { listOf("Cette sortie ne peut pas recevoir le sac déclaré.") })
        val changed = selected.copy(carriedKg = report.carriedKg,
            requirementIds = selected.requirementIds + requested.single().id,
            sources = (selected.sources + resolved.source + report.sources).distinct(),
            reasonsFr = (selected.reasonsFr + report.notes).distinct())
        check(changed.id == selected.id && changed.methodId == selected.methodId && changed.plan == selected.plan &&
            changed.envelope == selected.envelope && changed.startAt == selected.startAt)
        return base.copy(sessions = base.sessions.map { if (it.id == selected.id) changed else it },
            limitsFr = (base.limitsFr + report.notes).distinct())
    }

    internal fun kitPlacementBlockers(candidate: PathSessionCandidate, facts: PathFacts, startAt: Long,
        resolved: D38LoadedMethods.Resolved): List<String> {
        val base = runCatching { baseProject(resolved.goal, facts) }.getOrNull()
            ?: return listOf("Relis la sortie facile de base et ses faits.")
        val selected = base.sessions.singleOrNull { it.id == resolved.fields["candidate_id"] }
            ?: return listOf("La sortie facile n'est plus disponible.")
        // Replay the actual C4 projection, including any subsequent D37 replacement.
        // No physical or explanatory field supplied by a caller is silently discarded.
        val projected = runCatching { CheminProjector.project(AmbitionUnderstanding.understand(resolved.goal.name), facts,
            AmbitionProtocols.selections(resolved.goal, facts)) }.getOrNull()
        if (projected?.sessions?.singleOrNull { it.id == candidate.id } != candidate)
            return listOf("La sortie ou le sac a changé : recompose le chemin.")
        val existing = D37ExistingEasyOuting.fromCandidate(selected, base, facts)
            ?: return listOf("Il faut d'abord une sortie facile prévue.")
        val zone = runCatching { ZoneId.of(requireNotNull(facts.journal.input.settings.timeZoneId)) }.getOrNull()
            ?: return listOf("Vérifie le fuseau de ta sortie.")
        if (Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate() != resolved.civilDay)
            return listOf("Relis la chaleur pour le jour choisi.")
        val report = RaceKitRun.apply(facts.pack, existing, facts.journal, facts.at, startAt,
            RaceKitRequest(resolved.carriedKg, resolved.source, resolved.heat), zone)
        return report.blockers + if (!report.applied || report.plan != selected.plan || report.carriedKg != candidate.carriedKg)
            listOf("Les conditions de ton sac ont changé.") else emptyList()
    }
}
