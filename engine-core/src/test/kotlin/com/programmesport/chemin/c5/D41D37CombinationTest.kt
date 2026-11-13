package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Canonical synthetic facts, actual combined C4/D37/D41. No extra volume or Health authorization. */
class D41D37CombinationTest {
    private val pack = ContentPack.load()
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val phrase = "Finir la Diagonale des Fous et m'entraîner la nuit en descente technique"
    private val spec = AmbitionUnderstanding.understand(phrase)
    private val requirements = CheminProjector.requirements(listOf(spec), pack)
    private val ultra = requirements.single { it.selection.capacityId == "energy.ultra_endurance" }
    private val fields = mapOf("scope_id" to UltraRunning.SCOPE, "cycle_start" to "2026-10-26",
        "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false", "fatigue_current_week" to "false",
        "race_distance_m" to "165000", "race_duration_hours" to null)
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 180,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
    private fun run(id: String, days: Int, minutes: Int, planned: Boolean = false) = Activity(id, "run",
        at - days * day, "UTC", duration = minutes * 60L, rpe = 3.0, sources = emptyList(),
        state = if (planned) ActivityState.PLANNED else ActivityState.COMPLETED)
    private val otherHeads = listOf(run("prior-long-a", 7, 90), run("prior-long-b", 4, 90),
        run("prior-easy-a", 5, 60), run("prior-easy-b", 1, 60), run("support-a", -1, 60, true),
        run("support-b", -2, 60, true), run("support-c", -3, 60, true)).map { activity ->
            Entry("revision-${activity.id}", activity.id, "activity", activity.at, at - 500,
                "UTC", Codec.json.encodeToString(activity))
        } + Entry("revision-settings", "settings", "settings", at - 1000, at - 1000, "UTC",
            Codec.json.encodeToString(settings)) + pack.equipment.map { equipment ->
            Entry("revision-${equipment.id}", equipment.id, "equipment", at - 1000, at - 1000, "UTC",
                Codec.json.encodeToString(equipment.copy(confirmed = true))) }
    private val initialConfiguration = AmbitionProtocols.configure(phrase, pack,
        listOf(AmbitionProtocolChoice(ultra.id, conditions = fields)))
    private val initialGoal = Goal("ambition-123e4567-e89b-12d3-a456-426614174010", phrase, null, "free", null, "", 1.0,
        null, GoalStatus.ACTIVE, at - 1000, at - 1000, ambitionConfiguration = initialConfiguration)
    private fun head(goal: Goal, id: String, recorded: Long = at - 100) =
        Entry(id, goal.id, "goal", goal.modified, recorded, "UTC", Codec.json.encodeToString(goal))
    private fun facts(entry: Entry, now: Long = at) = AmbitionAdoption.facts(pack, otherHeads + entry, now).copy(
        practiceRuntime = D37PracticeRuntime("SYNTHETIC-sleep-not-read", now, D37PracticeRuntime.Mode.NOT_READ))
    private fun project(goal: Goal, facts: PathFacts) =
        CheminProjector.project(spec, facts, AmbitionProtocols.selections(goal, facts))
    private fun candidate(project: PathProject) = project.sessions.single { it.methodId == UltraRunning.METHOD }
    private fun runningSeconds(plan: Plan) = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds!! * it.sets }
    private data class Combined(val goal: Goal, val head: Entry, val facts: PathFacts,
        val base: PathSessionCandidate, val project: PathProject, val start: Long)
    private fun combined(kind: D37PracticeMarkers.Kind): Combined {
        val oldHead = head(initialGoal, "revision-before-practice")
        val initialFacts = facts(oldHead)
        val base = candidate(project(initialGoal, initialFacts))
        val outing = D37ExistingEasyOuting.fromCandidate(base, project(initialGoal, initialFacts), initialFacts)
        assertNotNull("The actual admitted ultra plan must be an existing easy outing", outing)
        val date = LocalDate.parse(base.envelope!!.civilDay)
        val start = date.atTime(if (kind == D37PracticeMarkers.Kind.NIGHT_REHEARSAL) 20 else 16, 0)
            .toInstant(ZoneOffset.UTC).toEpochMilli()
        val practice = if (kind == D37PracticeMarkers.Kind.NIGHT_REHEARSAL) {
            val requirement = requirements.single { it.selection.capacityId == "terrain.night" }
            D37PracticeDeclaration.nightChoice(requirement.id, base, NightRehearsal.Request(start, "UTC",
                "SYNTHETIC-known-loop", date, true, NightRehearsal.Checklist(true, true, true, true),
                NightRehearsal.Fatigue.UNKNOWN), at)
        } else {
            val requirement = requirements.single { it.selection.capacityId == "terrain.technical_descent" }
            D37PracticeDeclaration.technicalChoice(requirement.id, base, TechnicalDescent.Request(start, "UTC",
                base.plan.steps.single { it.block == Block.MAIN && it.exercise == "run" }.id,
                "SYNTHETIC-dry-marked-descent", true, true, true, TechnicalDescent.TerrainStage.DRY_ROLLING, true, false), at)
        }
        val goal = initialGoal.copy(ambitionConfiguration = AmbitionProtocols.configure(phrase, pack,
            initialConfiguration.choices + practice), modified = at + 1)
        val entry = head(goal, "revision-practice", at + 10)
        val current = facts(entry, at + 20)
        val result = project(goal, current)
        val modified = candidate(result)
        assertEquals(runningSeconds(base.plan), runningSeconds(modified.plan))
        assertEquals(base.envelope, modified.envelope)
        assertEquals(base.plan.steps.map { it.sets to it.seconds }, modified.plan.steps.map { it.sets to it.seconds })
        assertTrue(modified.plan.steps.any { D37PracticeMarkers.read(it.id)?.kind == kind })
        assertTrue(D41UltraMethods.placementBlockers(modified, current, start).toString(),
            D41UltraMethods.placementBlockers(modified, current, start).isEmpty())
        assertTrue(PathMethods.placementBlockers(modified, current, start).toString(),
            PathMethods.placementBlockers(modified, current, start).isEmpty())
        val selected = Instant.ofEpochMilli(start).atZone(ZoneOffset.UTC)
        val placement = PathPlacement.prepare(result, current, modified.id, PathPlacement.Choice(
            selected.toLocalDate(), selected.toLocalTime(), "UTC", current.at), current.journal.entries.map { it.id })
        assertTrue(placement.toString(), placement is PathPlacement.Result.Ready)
        val review = (placement as PathPlacement.Result.Ready).review
        assertTrue(D37PracticeProjection.replayPlacement(review, current,
            current.journal.entries.map { it.id }, AmbitionProtocols::selections).toString(),
            D37PracticeProjection.replayPlacement(review, current,
                current.journal.entries.map { it.id }, AmbitionProtocols::selections).isEmpty())
        assertTrue(D41UltraMethods.replayPlacement(review, current,
            current.journal.entries.map { it.id }, AmbitionProtocols::selections).toString(),
            D41UltraMethods.replayPlacement(review, current,
                current.journal.entries.map { it.id }, AmbitionProtocols::selections).isEmpty())
        return Combined(goal, entry, current, base, result, start)
    }

    @Test fun nightIsInsideTheExistingUltraDoseAndStaleOrAlteredPracticeCannotPassPlacement() {
        val combined = combined(D37PracticeMarkers.Kind.NIGHT_REHEARSAL)
        val modified = candidate(combined.project)
        assertTrue(D41UltraMethods.requiresPlacementReplay(listOf(run("planned", 0, 105, true)
            .copy(targets = modified.plan.steps))))
        val tampered = modified.copy(plan = modified.plan.copy(steps = modified.plan.steps.map {
            if (it.block == Block.MAIN && it.exercise == "run") it.copy(seconds = it.seconds!! + 60) else it }))
        assertTrue(D41UltraMethods.placementBlockers(tampered, combined.facts, combined.start).isNotEmpty())
        val removedPractice = combined.goal.copy(ambitionConfiguration = initialConfiguration)
        val staleFacts = facts(head(removedPractice, "revision-practice-removed", at + 30), at + 40)
        assertTrue(D41UltraMethods.placementBlockers(modified, staleFacts, combined.start).isNotEmpty())
        assertTrue(combined.facts.journal.observations.isEmpty())
        assertFalse(combined.facts.journal.health.granted)
    }

    @Test fun technicalDescentReplacesOneExistingSegmentAndNeverExtendsTheUltraOuting() {
        val combined = combined(D37PracticeMarkers.Kind.TECHNICAL_DESCENT)
        val changed = candidate(combined.project).plan.steps.single { D37PracticeMarkers.read(it.id) != null }
        assertNull(changed.paceLow)
        assertNull(changed.paceHigh)
        assertTrue(changed.id.endsWith(combined.base.plan.steps.single { it.block == Block.MAIN }.id))
    }

    @Test fun adoptingCombinedNightAndUltraKeepsBothImmutableGoalSourceInstantsComparable() {
        val c = combined(D37PracticeMarkers.Kind.NIGHT_REHEARSAL)
        val decision = HeldPathDecision("SYNTHETIC-combined-adopt", "SYNTHETIC-combined-proposal", PathDecision.ADOPT,
            c.facts.at, JournalFingerprint.of(c.facts.journal), AmbitionProtocols.packFingerprint(pack), "Adoption volontaire synthétique.")
        val held = HeldPathCodec.capture(c.project, c.facts.journal, pack, c.facts.at, decision)
        val adoptedGoal = c.goal.copy(heldPath = held)
        val adoptedHead = c.head.copy(id = "revision-combined-held", recorded = at + 50,
            payload = Codec.json.encodeToString(adoptedGoal))
        val currentFacts = facts(adoptedHead, at + 60)
        val fresh = project(adoptedGoal, currentFacts)
        assertEquals(c.project.sessions.map { it.plan }, fresh.sessions.map { it.plan })
        val before = HeldPathCodec.readBefore(held, otherHeads + c.head)
        val result = HeldPathPlacement.review(c.project, before, fresh, currentFacts,
            AmbitionProtocols.packFingerprint(pack), held, otherHeads + c.head)
        assertTrue(result.reasonsFr.toString(), result.candidates.any { it.methodId == UltraRunning.METHOD })
        val forged = fresh.copy(sessions = fresh.sessions.map { candidate -> candidate.copy(sources = candidate.sources.map {
            if (it.kind == "goal") it.copy(at = at - 99_000) else it }) })
        assertTrue(HeldPathPlacement.review(c.project, before, forged, currentFacts,
            AmbitionProtocols.packFingerprint(pack), held, otherHeads + c.head).candidates.isEmpty())
        assertEquals(c.project, HeldPathCodec.readProject(held))
    }
}
