package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c6.PathPlacement
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.encodeToString

/** Post-composition replacement of ONE existing candidate. Never emits another plan or edits the ledger. */
object D37PracticeProjection {
    fun requiresPlacementReplay(activities: List<Activity>): Boolean =
        activities.any { a -> a.targets.any { D37PracticeHistory.isPractice(it.id) } }

    /** Additional refusal gate for the owner's existing P4 transaction, never a write permit.
     * The original Review stays ephemeral. Current facts/protection and actual P4 heads must be reread
     * inside that transaction; the owner's canonical selection bridge is the sole declaration adapter.
     */
    fun replayPlacement(review: PathPlacement.Review, facts: PathFacts, p4CurrentIds: List<String>,
        selections: (Goal, PathFacts) -> Map<String, CapacitySelection>): List<String> {
        if (!requiresPlacementReplay(review.adoption.activities)) return emptyList()
        fun refuse() = listOf("La pratique ou ses protections ont changé : relis la sortie avant de la placer.")
        if (review.adoption.activities.size != 1 || review.adoption.activities.single().targets != review.candidate.plan.steps ||
            review.adoption.activities.single().at != review.startAt) return refuse()
        // A combined D41/D37 candidate can cite two instants of this same immutable Goal.
        // D37's declaration is witnessed by its actual recording instant, never a free source.
        val sources = review.candidate.sources.filter { it.kind == "goal" }
        val matches = sources.mapNotNull { source -> facts.journal.entries.singleOrNull {
            it.kind == "goal" && it.entity == source.id && !it.deleted &&
                it.id == source.revision && it.recorded == source.at
        } }
        val head = matches.singleOrNull() ?: return refuse()
        val goal = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() ?: return refuse()
        val project = runCatching { CheminProjector.project(AmbitionUnderstanding.understand(goal.name), facts, selections(goal, facts)) }
            .getOrNull() ?: return refuse()
        val replay = PathPlacement.prepare(project, facts, review.candidate.id, review.choice, p4CurrentIds)
        if (replay !is PathPlacement.Result.Ready || replay.review.candidate != review.candidate ||
            replay.review.startAt != review.startAt || replay.review.endAt != review.endAt) return refuse()
        return emptyList()
    }

    fun baseHash(candidate: PathSessionCandidate): String = AssistantGateway.digest(Codec.json.encodeToString(listOf(
        candidate.id, candidate.methodId, candidate.methodVersion, Codec.json.encodeToString(candidate.plan),
        candidate.envelope?.civilDay.orEmpty(), candidate.envelope?.zoneId.orEmpty(),
        candidate.envelope?.estimatedMinutes?.toString().orEmpty(), candidate.envelope?.declaredBudgetMinutes?.toString().orEmpty(),
        candidate.envelope?.committedMinutes?.toString().orEmpty(),
    ) + if (candidate.carriedKg == null) emptyList() else listOf("carried_kg", candidate.carriedKg.toString()))
        .toByteArray(Charsets.UTF_8))

    fun project(base: PathProject, facts: PathFacts): PathProject {
        val requested = base.requirements.filter { D37PracticeDeclaration.handles(it.selection) }
        if (requested.isEmpty()) return base
        fun refused(reason: String) = base.copy(reasonsFr = (base.reasonsFr + reason).distinct())
        if (requested.size != 1) return refused("Choisis une seule pratique et une seule sortie pour cette proposition.")
        val declaration = D37PracticeDeclaration.resolve(requested.single(), facts)
            ?: return refused("La déclaration de pratique manque, a changé ou a expiré. La sortie reste sans cette pratique.")
        val c = declaration.conditions
        val selected = base.sessions.singleOrNull { it.id == c["candidate_id"] }
            ?: return refused("La sortie choisie n'est plus présente : relis la proposition.")
        if (selected.plan.id != c["base_plan_id"] || baseHash(selected) != c["base_hash"] ||
            selected.envelope?.civilDay != c["civil_day"])
            return refused("La sortie ou son jour a changé : confirme à nouveau la pratique.")
        val zone = runCatching { ZoneId.of(selected.envelope!!.zoneId) }.getOrNull()
            ?: return refused("Le fuseau de cette sortie n'est pas disponible.")
        if (D37PracticeHistory.day(c.getValue("start_at").toLong(), zone) != LocalDate.parse(c.getValue("civil_day")))
            return refused("L'heure déclarée ne correspond pas au jour de la sortie.")
        val existing = D37ExistingEasyOuting.fromCandidate(selected, base, facts)
            ?: return refused("Cette pratique demande une sortie facile déjà prescrite et relue.")
        val report = D37PracticeDeclaration.apply(declaration, existing, facts)
        if (!report.applied || report.plan == null) return base.copy(reasonsFr = (base.reasonsFr + report.blockers).distinct(),
            limitsFr = (base.limitsFr + report.notes).distinct())
        val runtimeSource = if (requested.single().selection.scopeId == NightRehearsal.SCOPE)
            listOfNotNull(facts.practiceRuntime?.source(facts)) else emptyList()
        val changed = selected.copy(plan = report.plan,
            sources = (selected.sources + declaration.source + runtimeSource).distinct(),
            reasonsFr = (selected.reasonsFr + report.notes).distinct())
        // Dose/time envelope and candidate identity remain those reserved by the single existing ledger.
        check(changed.id == selected.id && changed.envelope == selected.envelope && changed.startAt == selected.startAt)
        check(Coach.estimateMinutes(changed.plan) == Coach.estimateMinutes(selected.plan))
        return base.copy(sessions = base.sessions.map { if (it.id == selected.id) changed else it },
            limitsFr = (base.limitsFr + report.notes + if (facts.practiceRuntime?.mode == D37PracticeRuntime.Mode.NOT_READ)
                listOf("Sommeil non lu : il reste inconnu, jamais supposé normal.") else emptyList()).distinct())
    }

    /** The actual P4 clock must remain the clock explicitly declared before the canonical replay. */
    fun placementBlockers(candidate: PathSessionCandidate, facts: PathFacts, startAt: Long): List<String> {
        if (candidate.plan.steps.none { D37PracticeHistory.isPractice(it.id) }) return emptyList()
        val declarations = facts.journal.entries.filter { it.kind == "goal" && !it.deleted }.flatMap { head ->
            val goal = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() ?: return@flatMap emptyList()
            goal.ambitionConfiguration?.choices.orEmpty().mapNotNull { choice ->
                val selection = D37PracticeDeclaration.selection(head, goal, choice) ?: return@mapNotNull null
                val requirement = PathRequirement("placement", 0, selection, null, RequirementImportance.DETERMINING, "D37")
                D37PracticeDeclaration.resolve(requirement, facts)?.takeIf {
                    it.conditions["candidate_id"] == candidate.id && it.source in candidate.sources
                }
            }
        }
        val declaration = declarations.singleOrNull() ?: return listOf("La déclaration de pratique a changé ou a expiré : relis la sortie.")
        if (startAt != declaration.conditions["start_at"]?.toLongOrNull())
            return listOf("L'heure de la pratique a changé : confirme à nouveau ses conditions.")
        if (declaration.requirement.selection.scopeId == NightRehearsal.SCOPE) {
            val current = facts.practiceRuntime?.source(facts)
            if (current == null || current !in candidate.sources)
                return listOf("Les autorisations ou la source du sommeil ont changé : relis les protections.")
        }
        return emptyList()
    }
}
