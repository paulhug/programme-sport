package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.c4.*
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.encodeToString

/** Native P4 adoption of one freely expressed goal. This is not a planning tool. */
object AmbitionAdoption {
    /** V1.1 lot 9 : 60 s ne laissaient pas le temps de lire un programme ; la revue reste bornée (journal relu au-delà). */
    const val REVIEW_MILLIS = 15 * 60_000L
    const val NOTES_PREFIX = "Le Chemin · ambition confirmée"
    fun isAmbition(goal: Goal): Boolean = goal.id.matches(Regex("ambition-[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}"))

    /** Heads that never invalidate a projection or a review: conversation writes (a selected turn is
     * guarded separately) and the editorial display receipt, presentation metadata written in the
     * background (as in RevisionChange and AssistantActionSequences.heads). */
    val REVISION_EXCLUDED_KINDS = setOf("assistant_turn", "conversation_meta", "editorial_shown")

    /** v1: SHA-256 of UTF-8 JSON [kind,entity,eventId] triples sorted lexicographically.
     * All current heads, including tombstones, except [REVISION_EXCLUDED_KINDS].
     */
    fun revision(heads: List<Entry>): String = AssistantGateway.digest(
        Codec.json.encodeToString(heads.filterNot { it.kind in REVISION_EXCLUDED_KINDS }
            .sortedWith(compareBy<Entry> { it.kind }.thenBy { it.entity }.thenBy { it.id })
            .map { listOf(it.kind, it.entity, it.id) }).toByteArray(Charsets.UTF_8))

    fun facts(pack: Pack, heads: List<Entry>, at: Long): PathFacts {
        val relevant = heads.filterNot { it.kind in setOf("assistant_turn", "conversation_meta") }
        val snapshot = SportJournalSnapshot.fromCurrent(pack, relevant)
        val observations = relevant.filter { it.kind == "observation" && !it.deleted }
            .map { Codec.json.decodeFromString<Observation>(it.payload) }
        return PathFacts(pack, SelfJournal(snapshot.input, observations, snapshot.tests,
            relevant, snapshot.engagements), at, revision(relevant), true)
    }

    /** Only a unique explicitly written date is normalized; no relative deadline, target or baseline is inferred. */
    fun goal(project: PathProject, ambitionIndex: Int, now: Long): Goal {
        require(ambitionIndex in project.ambitions.indices) { "Choisissez une ambition dans le chemin relu." }
        val spec = project.ambitions[ambitionIndex]
        require(spec.phrase.isNotBlank() && spec.phrase.length <= 4000 && spec.qualification.proceeds &&
            project.seal != PathSeal.REFUSED) { "Cette ambition doit être clarifiée avant adoption." }
        val identity = spec.phrase.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        val id = "ambition-" + UUID.nameUUIDFromBytes(identity.toByteArray(Charsets.UTF_8))
        val requirements = project.requirements.filter { it.ambitionIndex == ambitionIndex }
        val coverage = project.coverage.filter { it.requirement.ambitionIndex == ambitionIndex }
        val notes = buildString {
            append(NOTES_PREFIX).append(" : ").append(spec.phrase)
            append("\nChemin conditionnel relu le ").append(java.time.Instant.ofEpochMilli(project.at))
            append("\nCouverture du projet : ").append(project.seal.name)
            append("\nAucune activité, séance ni jalon enregistré. Les créneaux restent à choisir explicitement.")
            spec.qualification.reasonFr?.let { append("\nCondition d’accompagnement : ").append(it) }
            if (spec.ambiguitiesFr.isNotEmpty()) append("\nÀ préciser : ").append(spec.ambiguitiesFr.joinToString(" ; "))
            spec.horizon?.let { append("\nHorizon exprimé, sans date inventée : ").append(it.text) }
            spec.target?.let { append("\nCible exprimée, non convertie en mesure canonique : ").append(it.raw) }
            if (requirements.isNotEmpty()) append("\nCapacités envisagées : ").append(requirements.joinToString { it.selection.capacityId })
            coverage.forEach { row ->
                append("\n").append(row.requirement.selection.capacityId).append(" : ").append(row.seal.name)
                if (row.methodIds.isNotEmpty()) append(" · ").append(row.methodIds.joinToString())
            }
            append("\nRévision de lecture : ").append(project.canonicalRevision)
        }
        val zone = java.time.ZoneId.of(project.capacities.zoneId)
        val deadline = com.programmesport.programme.ProgramSheet.citedDeadlines(spec.phrase).singleOrNull()
            ?.takeIf { it.year in 1..9999 }?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
        return Goal(id, spec.phrase, null, "free", null, "", 1.0, deadline, GoalStatus.ACTIVE,
            now, now, notes = notes)
    }
}
