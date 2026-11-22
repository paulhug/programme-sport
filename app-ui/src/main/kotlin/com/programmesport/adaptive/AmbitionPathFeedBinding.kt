package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathMethods
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c7.PathRevisionEngine
import com.programmesport.chemin.c7.PathRevisionKind
import com.programmesport.experience.ambition.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Read-only bridge. Rebuild from current Goal heads on every journal refresh; never append to old UI history. */
internal object AmbitionPathFeedBinding {
    suspend fun load(repo: Repository, pack: Pack, goalIds: List<String>): AmbitionPathFeedScene = withContext(Dispatchers.Default) {
        val events = mutableListOf<AmbitionPathDecisionScene>()
        val notices = mutableListOf<AmbitionPathNoticeScene>()
        val errors = mutableListOf<AmbitionPathFeedError>()
        for (id in goalIds.distinct()) {
            try {
                val scene = read(repo.readAmbitionPath(id, pack))
                events += scene.events.asReversed(); notices += scene.notices; errors += scene.unavailable
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                errors += AmbitionPathFeedError(id, "Je n'ai pas pu relire ce chemin. Ouvre l'ambition pour vérifier.")
            }
        }
        // Stable sort preserves supersedes order at equal timestamps; UUIDs never define chronology.
        AmbitionPathFeedScene(events.sortedByDescending { it.at },
            notices.toList(), errors.toList())
    }

    internal fun read(read: HeldPathRead): AmbitionPathFeedScene {
        val goal = read.goal
        val zone = AmbitionPathFeedClock.presentationZone(read.facts.journal.input.settings)
        val events = AmbitionPathFeedScenes.decisions(goal.id, goal.name,
            read.history.map { AmbitionPathDecisionFact(it.eventId, it.recordedAt, it.decision) }, zone)
        return try { current(read, events) } catch (error: Exception) {
            if (error is CancellationException) throw error
            AmbitionPathFeedScene(events, unavailable = listOf(AmbitionPathFeedError(goal.id,
                "Tes décisions restent visibles. Je n'ai pas pu relire le chemin.")))
        }
    }

    private fun current(read: HeldPathRead, events: List<AmbitionPathDecisionScene>): AmbitionPathFeedScene {
        val goal = read.goal
        val held = read.current ?: return AmbitionPathFeedScene(events)
        val before = requireNotNull(read.before)
        val zone = java.time.ZoneId.of(read.facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
        val canonicalContext = com.programmesport.programme.CanonicalProgramContext.read(goal.id, read.facts, zone)
        if (!canonicalContext.view.trainingEnabled) return AmbitionPathFeedScene(events)
        val ambitions = listOf(com.programmesport.programme.CanonicalProgramContext.understand(canonicalContext.view.effectiveGoal, zone))
        val selections = AmbitionProtocols.selections(goal, read.facts)
        val assessment = com.programmesport.programme.CanonicalProgramContext.assess(canonicalContext,
            held, before, read.facts, read.refusedProposalIds)
        if (assessment.kind == PathRevisionKind.UNAVAILABLE || assessment.criticFindings.isNotEmpty())
            return AmbitionPathFeedScene(events, unavailable = listOf(AmbitionPathFeedError(goal.id,
                "Je ne peux pas relire ce chemin pour l'instant.")))
        val safety = assessment.kind == PathRevisionKind.SAFETY_HOLD
        // KEEP suppresses the proposal, never the current safety restriction. This second read supplies
        // authenticated safety causes only; no adoption action or rejected proposal is reintroduced.
        val proposal = assessment.proposal ?: if (safety) com.programmesport.programme.CanonicalProgramContext.assess(canonicalContext,
            held, before, read.facts, emptySet()).takeIf { it.kind == PathRevisionKind.SAFETY_HOLD && it.criticFindings.isEmpty() }?.proposal else null
        if (proposal == null || assessment.kind == PathRevisionKind.STABLE) return AmbitionPathFeedScene(events)
        require(proposal.proposedCanonicalRevision == read.facts.canonicalRevision && proposal.current == held)
        // Withdrawn evidence may legitimately refer to the old immutable head. Protocol versions never stand in for event IDs.
        val canonical = (before.entries + read.facts.journal.entries).associateBy { it.id }
        val methods = PathMethods.evaluate(CheminProjector.requirements(ambitions, read.facts.pack, selections), read.facts)
            .mapNotNull { it.method?.takeIf(PathMethods::admits) }
        fun real(source: SourceRef): Boolean {
            if (source.kind == "method") return methods.any { it.id == source.id && it.version == source.revision }
            val entry = source.revision?.let(canonical::get) ?: return false
            return entry.kind == source.kind && entry.entity == source.id
        }
        val causes = proposal.causes.filter { it.references.isNotEmpty() && it.references.all(::real) }
        if (causes.isEmpty()) return AmbitionPathFeedScene(events, unavailable = listOf(AmbitionPathFeedError(goal.id,
            "La proposition attend une source consultable avant d’apparaître dans le brief.", visibleInFeed = false)))
        val references = causes.flatMap { it.references }.distinct().map { HeldPathSourceRef(it.kind, it.id, it.revision, it.at) }
        return AmbitionPathFeedScene(events, listOf(AmbitionPathNoticeScene(goal.id, goal.name, proposal.id,
            read.facts.canonicalRevision, safety,
            if (safety) "Par sécurité, les séances concernées sont suspendues tant que la douleur est là."
            else "Ton chemin pourrait changer : je te propose de le relire. Rien ne bouge sans ta validation.", references)))
    }
}
