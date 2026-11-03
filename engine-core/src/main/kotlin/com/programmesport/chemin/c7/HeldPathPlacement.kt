package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.HeldPathCodec
import com.programmesport.chemin.c5.D37PracticeDeclaration
import com.programmesport.chemin.c5.D41UltraMethods
import com.programmesport.chemin.c5.D38LoadedMethods

/** A fresh placement proposal is not a revision of the held document and never a placement permit.
 * P4 must still review an explicit instant through PathPlacement, including the current method's
 * placementBlockers and all canonical-head guards. No historical candidate becomes executable.
 */
object HeldPathPlacement {
    data class Match(val heldCandidateId: String, val freshCandidate: PathSessionCandidate) {
        override fun toString() = "HeldPathPlacement.Match(REDACTED)"
    }
    data class Review(val matches: List<Match>, val reasonsFr: List<String>) {
        val candidates: List<PathSessionCandidate> get() = matches.map { it.freshCandidate }
        val writes: Boolean get() = false
        val requiresP4: Boolean get() = true
        override fun toString() = "HeldPathPlacement.Review(REDACTED)"
    }

    fun review(held: PathProject, before: SelfJournal, fresh: PathProject, facts: PathFacts,
        adoptedPackFingerprint: String, canonicalHeld: HeldAmbitionPath? = null,
        canonicalReferenceEntries: List<Entry> = emptyList()): Review {
        fun refuse(reason: String) = Review(emptyList(), listOf(reason))
        if (adoptedPackFingerprint != AmbitionProtocols.packFingerprint(facts.pack) ||
            held.capacities.registryVersion != fresh.capacities.registryVersion)
            return refuse("Le pack ou le registre du chemin tenu a changé : examiner une vraie révision avant placement.")
        if (JournalFingerprint.of(before) != JournalFingerprint.of(facts.journal))
            return refuse("Les faits canoniques ont changé (preuves, douleur, charge, budget, matériel ou ambition) : relire le chemin avant placement.")
        val metadata = adoptionMetadata(held, before, facts, canonicalHeld, canonicalReferenceEntries)
        if (held.ambitions != fresh.ambitions || !sameRequirements(held.requirements, fresh.requirements, metadata))
            return refuse("L’ambition ou ses exigences diffèrent du chemin tenu : une révision explicite est nécessaire.")
        if (facts.at < held.at)
            return refuse("Les faits de placement précèdent le chemin tenu ; aucun déplacement rétroactif n’est admis.")
        val issues = PathPrescriptionCritic.violations(fresh, facts) + PathStructureCritic.check(fresh, facts).map { it.textFr }
        if (issues.isNotEmpty()) return Review(emptyList(), issues.distinct())
        val replay = runCatching { CheminProjector.project(fresh.ambitions, facts,
            fresh.requirements.associate { it.id to it.selection }) }.getOrNull()
        if (replay != fresh)
            return refuse("La proposition et son enveloppe doivent être produites intégralement par le C4 courant.")
        val remaining = held.sessions.toMutableList()
        val matches = fresh.sessions.mapNotNull { candidate ->
            val index = remaining.indexOfFirst { sameContentForFreshEnvelope(it, candidate) || metadata?.sameCandidate(it, candidate) == true }
            if (index < 0) null else Match(remaining.removeAt(index).id, candidate)
        }
        return Review(matches, if (matches.isEmpty()) listOf(
            "Aucune prescription fraîche ne correspond exactement au chemin tenu ; examiner une révision, sans déplacer une ancienne candidate.")
        else listOf("Seule l’enveloppe civile fraîche est proposée : dose, méthode et preuves conservées. Choisir une heure puis revoir les contraintes actuelles dans P4 avant toute écriture."))
    }

    /** Local comparison witness only. Stored projects and SourceRefs are never rewritten. */
    private data class AdoptionMetadata(val old: Entry, val current: Entry) {
        private val oldSource get() = SourceRef("goal", old.entity, old.id, old.recorded)
        private val newSource get() = SourceRef("goal", current.entity, current.id, current.recorded)
        fun sameRequirement(a: PathRequirement, b: PathRequirement): Boolean {
            val conditions = a.selection.conditions
            if (conditions["declaration_id"] != old.entity || conditions["declaration_revision"] != old.id ||
                !(D37PracticeDeclaration.handles(a.selection) || D41UltraMethods.handles(a.selection) || D38LoadedMethods.handles(a.selection))) return false
            return a.copy(selection = a.selection.copy(conditions = conditions +
                ("declaration_revision" to current.id))) == b
        }
        fun sameCandidate(a: PathSessionCandidate, b: PathSessionCandidate): Boolean {
            // D41 cites the event's sporting instant; D37 cites when its declaration was recorded.
            // The immutable Goal witness above admits only this self-reference metadata change.
            val before = if (a.methodId == UltraRunning.METHOD || a.methodId == D38LoadedMethods.WALK_METHOD || a.carriedKg != null) oldSource.copy(at = old.at) else oldSource
            val after = if (a.methodId == UltraRunning.METHOD || a.methodId == D38LoadedMethods.WALK_METHOD || a.carriedKg != null) newSource.copy(at = current.at) else newSource
            if (before !in a.sources || after !in b.sources) return false
            val combinedPractice = (a.methodId == UltraRunning.METHOD || a.carriedKg != null) &&
                a.plan.steps.any { com.programmesport.chemin.c5.D37PracticeMarkers.read(it.id) != null } &&
                b.plan.steps.any { com.programmesport.chemin.c5.D37PracticeMarkers.read(it.id) != null }
            if (combinedPractice) {
                // Both declarations cite this same immutable Goal: D41 uses its business instant,
                // D37 its recording instant. An equal pair can become distinct after P4 metadata.
                // Normalize only these two witnessed event timestamps for the local comparison.
                val canonical = after
                val previous = a.copy(sources = a.sources.map {
                    if (it == before || it == oldSource) canonical else it
                }.distinct())
                val next = b.copy(sources = b.sources.map {
                    if (it == after || it == newSource) canonical else it
                }.distinct())
                return sameContentForFreshEnvelope(previous, next)
            }
            return sameContentForFreshEnvelope(a.copy(sources = a.sources.map { if (it == before) after else it }), b)
        }
    }

    private fun sameRequirements(old: List<PathRequirement>, current: List<PathRequirement>, metadata: AdoptionMetadata?): Boolean =
        old.size == current.size && old.zip(current).all { (a, b) -> a == b || metadata?.sameRequirement(a, b) == true }

    /** References must come from Repository's immutable rows, not the held document's declarations.
     * A self-reference event is admitted only when its entire business Goal is unchanged and its
     * newly written heldPath is exactly the historical document being placed. No modified clock,
     * choice, status, deadline or payload change is ignored. Existing critics/replay/P4 still run.
     */
    private fun adoptionMetadata(project: PathProject, before: SelfJournal, facts: PathFacts,
        canonical: HeldAmbitionPath?, references: List<Entry>): AdoptionMetadata? = runCatching {
        val held = requireNotNull(canonical)
        require(HeldPathCodec.readProject(held) == project)
        require(HeldPathCodec.readBefore(held, references) == before)
        val changed = references.filter { old ->
            val current = facts.journal.entries.singleOrNull { it.kind == old.kind && it.entity == old.entity }
            old.kind == "goal" && current != null && old.id != current.id
        }
        val old = changed.single()
        val current = facts.journal.entries.single { it.kind == "goal" && it.entity == old.entity }
        require(!old.deleted && !current.deleted && current.recorded >= old.recorded && current.recorded <= facts.at)
        val oldGoal = Codec.json.decodeFromString<Goal>(old.payload)
        val newGoal = Codec.json.decodeFromString<Goal>(current.payload)
        require(oldGoal.id == old.entity && newGoal.id == current.entity && newGoal.heldPath == held)
        require(oldGoal.copy(heldPath = null) == newGoal.copy(heldPath = null))
        // Preserve unknown additive business fields too; decoding alone would ignore them.
        require(Codec.json.parseToJsonElement(HeldPathCodec.strip(old).payload) ==
            Codec.json.parseToJsonElement(HeldPathCodec.strip(current).payload))
        AdoptionMetadata(old, current)
    }.getOrNull()

    /** Exhaustive candidate comparison. Only candidate.id, envelope.civilDay and the candidate-level explanatory lists
     * reasonsFr/constraintsFr may change. Those fresh lists are displayed unchanged, never parsed
     * as rules. Full Plan (including its own instructions/reasons) and all other fields stay exact.
     * samePrescription deliberately remains stricter and is never used to retime the held path.
     */
    internal fun sameContentForFreshEnvelope(held: PathSessionCandidate, fresh: PathSessionCandidate,
        requireKnownBudget: Boolean = true): Boolean {
        if (held.startAt != null || fresh.startAt != null) return false
        val old = held.envelope ?: return false
        val next = fresh.envelope ?: return false
        if (requireKnownBudget && next.declaredBudgetMinutes == null) return false
        return held.copy(id = fresh.id, envelope = old.copy(civilDay = next.civilDay),
            reasonsFr = fresh.reasonsFr, constraintsFr = fresh.constraintsFr) == fresh
    }
}
