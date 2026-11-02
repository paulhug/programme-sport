package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionProtocols

/** Explicit P4 reconfirmation may renew a baseline after observed activity only. It cannot
 * replace a changed prescription, record progression, revise by the clock or place an activity.
 */
object HeldPathReconfirmation {
    data class Review(val admissible: Boolean, val reasonsFr: List<String>) {
        val writes: Boolean get() = false
        val requiresP4: Boolean get() = true
        override fun toString() = "HeldPathReconfirmation.Review(REDACTED)"
    }

    fun review(held: PathProject, before: SelfJournal, fresh: PathProject, facts: PathFacts,
        adoptedPackFingerprint: String): Review {
        fun refuse(reason: String) = Review(false, listOf(reason))
        if (adoptedPackFingerprint != AmbitionProtocols.packFingerprint(facts.pack) ||
            held.capacities.registryVersion != fresh.capacities.registryVersion)
            return refuse("Le pack ou le registre a changé : une reconfirmation ne remplace pas une révision.")
        if (JournalFingerprint.of(withoutActivities(before)) != JournalFingerprint.of(withoutActivities(facts.journal)))
            return refuse("Un fait autre qu’une activité réalisée a changé : relire les preuves, contraintes et conditions du chemin.")
        if (!onlyNewObservedActivities(before, facts.journal, facts.at))
            return refuse("La reconfirmation exige de nouvelles activités réellement observées ; aucune correction, suppression ou intention future n’est admise.")
        val assessment = PathRevisionEngine.assess(held, before, facts,
            fresh.requirements.associate { it.id to it.selection })
        if (assessment.kind != PathRevisionKind.STABLE)
            return refuse("Les faits demandent un réexamen C7 : la reconfirmation d’un contenu inchangé n’est pas applicable.")
        if (facts.at < held.at || held.ambitions != fresh.ambitions || held.requirements != fresh.requirements ||
            held.coverage != fresh.coverage || held.seal != fresh.seal || held.chapters != fresh.chapters ||
            held.milestones != fresh.milestones || held.unknownsFr != fresh.unknownsFr || held.limitsFr != fresh.limitsFr)
            return refuse("Le contenu du chemin a changé : aucune dose, preuve, couverture ou condition n’est remplacée par reconfirmation.")
        val issues = PathPrescriptionCritic.violations(fresh, facts) + PathStructureCritic.check(fresh, facts).map { it.textFr }
        if (issues.isNotEmpty()) return Review(false, issues.distinct())
        val replay = runCatching { CheminProjector.project(fresh.ambitions, facts,
            fresh.requirements.associate { it.id to it.selection }) }.getOrNull()
        if (replay != fresh) return refuse("Le contenu frais doit provenir intégralement du C4 courant.")
        val unmatched = held.sessions.toMutableList()
        for (candidate in fresh.sessions) {
            val index = unmatched.indexOfFirst { HeldPathPlacement.sameContentForFreshEnvelope(it, candidate) }
            if (index < 0) return refuse("La prescription, ses preuves ou son enveloppe ont changé : une vraie révision est nécessaire.")
            unmatched.removeAt(index)
        }
        if (unmatched.isNotEmpty()) return refuse("Une séance tenue a disparu : ce changement exige une révision explicite.")
        return Review(true, listOf("Activité réalisée relue, contenu du chemin inchangé : seule sa référence de faits pourra être renouvelée après validation P4. Aucun progrès, aucune séance ni dose nouvelle n’est enregistré."))
    }

    private fun withoutActivities(journal: SelfJournal) = journal.copy(
        input = journal.input.copy(activities = emptyList()), entries = journal.entries.filterNot { it.kind == "activity" })

    private fun onlyNewObservedActivities(before: SelfJournal, after: SelfJournal, now: Long): Boolean {
        val oldHeads = before.entries.filter { it.kind == "activity" }.associateBy { it.entity }
        val newHeads = after.entries.filter { it.kind == "activity" }.associateBy { it.entity }
        if (oldHeads.any { (id, head) -> newHeads[id] != head }) return false
        val addedHeads = newHeads.filterKeys { it !in oldHeads }.values
        if (addedHeads.isEmpty() || addedHeads.any { it.deleted || it.at !in 0..now || it.recorded !in 0..now }) return false
        val added = runCatching { addedHeads.map { Codec.json.decodeFromString(Activity.serializer(), it.payload) } }.getOrNull() ?: return false
        if (added.any { !ActivityFacts.isObserved(it) || it.at !in 0..now }) return false
        val old = before.input.activities.associateBy { it.id }
        val current = after.input.activities.associateBy { it.id }
        if (old.any { (id, activity) -> current[id] != activity }) return false
        return current.filterKeys { it !in old }.values.toSet() == added.toSet()
    }
}
