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
        val added = newObservedActivities(before, facts.journal, facts.at)
            ?: return refuse("La reconfirmation exige de nouvelles activités réellement observées ; aucune correction, suppression ou intention future n’est admise.")
        val linkedRaw = newLinkedRawSources(before, facts.journal, added, facts.at)
            ?: return refuse("Une source brute est indépendante, modifiée, retirée ou non concordante avec la nouvelle activité observée.")
        if (JournalFingerprint.of(withoutActivities(before)) != JournalFingerprint.of(withoutActivities(facts.journal, linkedRaw)))
            return refuse("Un fait autre qu’une activité réalisée a changé : relire les preuves, contraintes et conditions du chemin.")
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

    private fun withoutActivities(journal: SelfJournal, linkedRaw: Set<String> = emptySet()) = journal.copy(
        input = journal.input.copy(activities = emptyList()), entries = journal.entries.filterNot {
            it.kind == "activity" || it.kind == "raw_activity" && it.entity in linkedRaw
        })

    /** Only new companion records may be discounted, never the raw family as a whole.
     * Repository.saveActivity adds canonical rawObservationIds to an otherwise identical Activity.
     * Multi-record fusion or reassociation needs its own review; it is not inferred here.
     */
    private fun newLinkedRawSources(before: SelfJournal, after: SelfJournal, added: List<Activity>, now: Long): Set<String>? {
        val oldRows = before.entries.filter { it.kind == "raw_activity" }
        val currentRows = after.entries.filter { it.kind == "raw_activity" }
        val old = oldRows.associateBy { it.entity }
        val current = currentRows.associateBy { it.entity }
        if (old.size != oldRows.size || current.size != currentRows.size) return null
        if (old.any { (id, head) -> current[id] != head }) return null
        val heads = current.filterKeys { it !in old }.values
        val ids = heads.map { it.entity }.toSet()
        if (added.any { activity -> activity.rawObservationIds.any { it !in ids } }) return null
        for (head in heads) {
            if (head.deleted || head.at !in 0..now || head.recorded !in 0..now) return null
            val raw = runCatching { Codec.json.decodeFromString(RawActivityObservation.serializer(), head.payload) }.getOrNull() ?: return null
            if (raw.id != head.entity || raw.receivedAt != head.at || raw.receivedAt !in 0..now) return null
            val owner = added.singleOrNull { raw.id in it.rawObservationIds } ?: return null
            if (raw.activity.rawObservationIds.any { it !in owner.rawObservationIds }) return null
            if (raw.activity.copy(rawObservationIds = emptySet()) != owner.copy(rawObservationIds = emptySet())) return null
        }
        return ids
    }

    private fun newObservedActivities(before: SelfJournal, after: SelfJournal, now: Long): List<Activity>? {
        val oldHeads = before.entries.filter { it.kind == "activity" }.associateBy { it.entity }
        val newHeads = after.entries.filter { it.kind == "activity" }.associateBy { it.entity }
        if (oldHeads.any { (id, head) -> newHeads[id] != head }) return null
        val addedHeads = newHeads.filterKeys { it !in oldHeads }.values
        if (addedHeads.isEmpty() || addedHeads.any { it.deleted || it.at !in 0..now || it.recorded !in 0..now }) return null
        val added = runCatching { addedHeads.map { Codec.json.decodeFromString(Activity.serializer(), it.payload) } }.getOrNull() ?: return null
        if (added.any { !ActivityFacts.isObserved(it) || it.at !in 0..now }) return null
        val old = before.input.activities.associateBy { it.id }
        val current = after.input.activities.associateBy { it.id }
        if (old.any { (id, activity) -> current[id] != activity }) return null
        return added.takeIf { current.filterKeys { it !in old }.values.toSet() == it.toSet() }
    }
}
