package com.programmesport.chemin.c7

import com.programmesport.SelfJournal
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionProtocols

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
        adoptedPackFingerprint: String): Review {
        fun refuse(reason: String) = Review(emptyList(), listOf(reason))
        if (adoptedPackFingerprint != AmbitionProtocols.packFingerprint(facts.pack) ||
            held.capacities.registryVersion != fresh.capacities.registryVersion)
            return refuse("Le pack ou le registre du chemin tenu a changé : examiner une vraie révision avant placement.")
        if (JournalFingerprint.of(before) != JournalFingerprint.of(facts.journal))
            return refuse("Les faits canoniques ont changé (preuves, douleur, charge, budget, matériel ou ambition) : relire le chemin avant placement.")
        if (held.ambitions != fresh.ambitions || held.requirements != fresh.requirements)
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
            val index = remaining.indexOfFirst { sameContentForFreshEnvelope(it, candidate) }
            if (index < 0) null else Match(remaining.removeAt(index).id, candidate)
        }
        return Review(matches, if (matches.isEmpty()) listOf(
            "Aucune prescription fraîche ne correspond exactement au chemin tenu ; examiner une révision, sans déplacer une ancienne candidate.")
        else listOf("Seule l’enveloppe civile fraîche est proposée : dose, méthode et preuves conservées. Choisir une heure puis revoir les contraintes actuelles dans P4 avant toute écriture."))
    }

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
