package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.*
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Real C2/C4/held codec and placement comparator; synthetic canonical facts, no mocked writer. */
class D41HeldMetadataBoundaryTest {
    private val pack = ContentPack.load()
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val phrase = "Finir la Diagonale des Fous"
    private val spec = AmbitionUnderstanding.understand(phrase)
    private val requirement = CheminProjector.requirements(listOf(spec), pack)
        .single { it.selection.capacityId == "energy.ultra_endurance" }

    private fun activity(id: String, days: Int, minutes: Int, planned: Boolean = false) = Activity(id, "run",
        at - days * day, "UTC", duration = minutes * 60L, rpe = 3.0, sources = emptyList(),
        state = if (planned) ActivityState.PLANNED else ActivityState.COMPLETED)
    private fun row(a: Activity) = Entry("revision-${a.id}", a.id, "activity", a.at, at - 500,
        "UTC", Codec.json.encodeToString(a))
    private fun facts(entries: List<Entry>, now: Long = at) =
        AmbitionAdoption.facts(pack, entries, now).copy(understandingConfirmed = true)
    private fun project(goal: Goal, facts: PathFacts) =
        CheminProjector.project(spec, facts, AmbitionProtocols.selections(goal, facts))

    @Test fun aHeldPathOnlyAdoptionKeepsTheD41PrescriptionPlaceableWithImmutableWitnesses() {
        val fields = mapOf("scope_id" to UltraRunning.SCOPE, "cycle_start" to "2026-10-26",
            "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false", "fatigue_current_week" to "false",
            "race_distance_m" to "165000", "race_duration_hours" to null)
        val configured = AmbitionProtocols.configure(phrase, pack,
            listOf(AmbitionProtocolChoice(requirement.id, conditions = fields)))
        val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174001", phrase, null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, at - 1000, at - 1000, ambitionConfiguration = configured)
        val goalHead = Entry("SYNTHETIC-ultra-goal-head", goal.id, "goal", at - 1000, at - 1000,
            "UTC", Codec.json.encodeToString(goal))
        val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 180,
            weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
        val otherHeads = listOf(activity("prior-long-a", 7, 90), activity("prior-long-b", 4, 90),
            activity("prior-easy-a", 5, 60), activity("prior-easy-b", 1, 60),
            activity("support-a", -1, 60, true), activity("support-b", -2, 60, true),
            activity("support-c", -3, 60, true)).map(::row) +
            Entry("SYNTHETIC-settings", "settings", "settings", at - 1000, at - 1000, "UTC",
                Codec.json.encodeToString(settings)) + pack.equipment.map { e ->
                Entry("SYNTHETIC-${e.id}", e.id, "equipment", at - 1000, at - 1000, "UTC",
                    Codec.json.encodeToString(e.copy(confirmed = true))) }
        val before = facts(otherHeads + goalHead)
        val original = project(goal, before)
        val originalCandidate = original.sessions.single { it.methodId == UltraRunning.METHOD }
        assertTrue(D41UltraMethods.placementBlockers(originalCandidate, before, at + 60_000).isEmpty())
        val decision = HeldPathDecision("SYNTHETIC-ultra-adopt", "SYNTHETIC-ultra-proposal", PathDecision.ADOPT,
            at, JournalFingerprint.of(before.journal), AmbitionProtocols.packFingerprint(pack), "Adoption volontaire synthétique.")
        val held = HeldPathCodec.capture(original, before.journal, pack, at, decision)
        val currentGoal = goal.copy(heldPath = held)
        val currentHead = goalHead.copy(id = "SYNTHETIC-ultra-held-head", recorded = at + 10,
            payload = Codec.json.encodeToString(currentGoal))
        val after = facts(otherHeads + currentHead, at + 10)
        val fresh = project(currentGoal, after)
        val historical = HeldPathCodec.readBefore(held, otherHeads + goalHead)
        assertEquals(JournalFingerprint.of(historical), JournalFingerprint.of(after.journal))
        assertEquals(original.sessions.map { it.plan }, fresh.sessions.map { it.plan })
        val freshCandidate = fresh.sessions.single { it.methodId == UltraRunning.METHOD }
        assertTrue(originalCandidate.sources.any { it.kind == "goal" && it.revision == goalHead.id && it.at == goalHead.at })
        assertTrue(freshCandidate.sources.any { it.kind == "goal" && it.revision == currentHead.id && it.at == currentHead.at })
        assertTrue(HeldPathPlacement.review(original, historical, fresh, after,
            AmbitionProtocols.packFingerprint(pack)).candidates.isEmpty())
        val review = HeldPathPlacement.review(original, historical, fresh, after,
            AmbitionProtocols.packFingerprint(pack), held, otherHeads + goalHead)
        assertTrue(review.reasonsFr.toString(), review.candidates.any { it.methodId == UltraRunning.METHOD })
        assertEquals(original, HeldPathCodec.readProject(held))

        // A missing original row, a forged sporting timestamp, or a changed business Goal is not adoption metadata.
        assertTrue(HeldPathPlacement.review(original, historical, fresh, after,
            AmbitionProtocols.packFingerprint(pack), held, otherHeads).candidates.isEmpty())
        val forged = fresh.copy(sessions = fresh.sessions.map { c -> c.copy(sources = c.sources.map {
            if (it.kind == "goal") it.copy(at = currentHead.recorded) else it }) })
        assertTrue(HeldPathPlacement.review(original, historical, forged, after,
            AmbitionProtocols.packFingerprint(pack), held, otherHeads + goalHead).candidates.isEmpty())
        val changedGoal = currentGoal.copy(modified = currentGoal.modified + 1)
        val changedFacts = facts(otherHeads + currentHead.copy(payload = Codec.json.encodeToString(changedGoal)), at + 10)
        assertTrue(HeldPathPlacement.review(original, historical, project(changedGoal, changedFacts), changedFacts,
            AmbitionProtocols.packFingerprint(pack), held, otherHeads + goalHead).candidates.isEmpty())
        val changedHeld = currentGoal.copy(heldPath = held.copy(lastDecision = held.lastDecision.copy(whyFr = "Autre décision")))
        val changedHeldFacts = facts(otherHeads + currentHead.copy(payload = Codec.json.encodeToString(changedHeld)), at + 10)
        assertTrue(HeldPathPlacement.review(original, historical, fresh, changedHeldFacts,
            AmbitionProtocols.packFingerprint(pack), held, otherHeads + goalHead).candidates.isEmpty())
    }
}
