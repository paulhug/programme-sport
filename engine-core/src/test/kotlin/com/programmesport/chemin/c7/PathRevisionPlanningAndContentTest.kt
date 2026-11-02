package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class PathRevisionPlanningAndContentTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val ambition = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes.")
    private val p = pack.tests.single { it.id == "run_10k" }
    private fun entry(kind: String, id: String, payload: String, at: Long = now - 1000, recorded: Long = now - 500) =
        Entry("event-$kind-$id-$recorded", id, kind, at, recorded, "UTC", payload)
    private fun run(id: String, at: Long) = Activity(id, "run", at, "UTC", duration = 2700,
        distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = at)))
    private val heads get() = listOf(
        entry("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
            weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59")))),
        entry("test", "reference", Codec.json.encodeToString(TestResult("reference", p.id, 3600.0, now - 2 * day,
            true, true, context = "standardized", version = p.version, attempt = "reference", seconds = 3600.0,
            distanceM = 10000.0, lowerIsBetter = true, conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)))), now - 2 * day),
        entry("activity", "prior", Codec.json.encodeToString(run("prior", now - 4 * day)), now - 4 * day)) +
        pack.equipment.map { entry("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
    private fun facts(entries: List<Entry>, at: Long = now) = AmbitionAdoption.facts(pack, entries, at)
    private fun project(f: PathFacts) = CheminProjector.project(ambition, f)

    @Test fun addedAmendedAndWithdrawnIntentsAreDatedPlanningConstraintsNeverPerformance() {
        val before = facts(heads); val held = project(before)
        val planned = run("planned", now + day).copy(state = ActivityState.PLANNED)
        val created = entry("activity", planned.id, Codec.json.encodeToString(planned), planned.at, now + 1000)
        val after = facts(heads + created, now + 2000)
        val added = PathRevisionEngine.assess(held, before.journal, after)
        assertEquals(added.reasonsFr.toString(), PathRevisionKind.RECOMPOSE, added.kind)
        assertTrue(added.proposal!!.causes.all { it.kind == RevisionChangeKind.ENGAGEMENT_CHANGED })
        assertEquals(SourceRef("activity", planned.id, created.id, created.recorded), added.proposal!!.causes.single().references.single())
        assertTrue(after.journal.input.activities.none { it.id == planned.id })
        val reference = project(after)
        val changed = created.copy(id = "changed-intent", recorded = now + 3000, supersedes = created.id,
            payload = Codec.json.encodeToString(planned.copy(duration = 1800)))
        val deleted = created.copy(id = "deleted-intent", recorded = now + 3000, supersedes = created.id, deleted = true, payload = "null")
        listOf(changed, deleted).forEach { head ->
            val current = facts(heads + head, now + 4000)
            val assessment = PathRevisionEngine.assess(reference, after.journal, current)
            assertEquals(assessment.reasonsFr.toString(), PathRevisionKind.RECOMPOSE, assessment.kind)
            assertEquals(head.id, assessment.proposal!!.causes.single().references.single().revision)
            assertEquals(head.recorded, assessment.proposal!!.causes.single().at)
            assertTrue(assessment.proposal!!.needsConfirmation)
            assertFalse(assessment.writes)
        }
    }

    @Test fun aCompletedRunThatActuallyChangesTheFullC4PlanRequiresSourcedVoluntaryReview() {
        val before = facts(heads); val held = project(before)
        val completed = run("new-observed", now - 3_600_000)
        val head = entry("activity", completed.id, Codec.json.encodeToString(completed), completed.at, now + 1000)
        val after = facts(heads + head, now + 2000); val fresh = project(after)
        assertTrue(held.sessions.isNotEmpty() && fresh.sessions.isNotEmpty())
        assertTrue("Fixture must expose a real changed C4 Plan", held.sessions.any { old -> fresh.sessions.any { it.plan.id == old.plan.id && it.plan != old.plan } })
        val assessment = PathRevisionEngine.assess(held, before.journal, after)
        assertEquals(assessment.reasonsFr.toString(), PathRevisionKind.REVIEW, assessment.kind)
        val proposal = assessment.proposal!!
        assertEquals(fresh, proposal.recomposed)
        assertSame(held, proposal.current)
        assertEquals(head.id, proposal.causes.single().references.single().revision)
        assertEquals(completed.id, proposal.causes.single().cause)
        assertTrue(proposal.needsConfirmation)
        assertFalse(proposal.writes)
        assertTrue(proposal.whyFr.any { it.contains("aucune progression") })
    }

    @Test fun timeAloneOrAnUnrelatedObservedWalkDoesNotClaimARevisionOrProgress() {
        val before = facts(heads); val held = project(before)
        assertNull(PathRevisionEngine.evaluate(held, before.journal, before.copy(at = now + day)))
        val walk = run("walk", now - 1000).copy(sport = "walk", duration = 600, distanceM = 700.0)
        val after = facts(heads + entry("activity", walk.id, Codec.json.encodeToString(walk), walk.at, now + 1000), now + 2000)
        assertEquals(PathRevisionKind.STABLE, PathRevisionEngine.assess(held, before.journal, after).kind)
        assertEquals("An unrelated fact must not turn clock-only differences into a causal revision", PathRevisionKind.STABLE,
            PathRevisionEngine.assess(held, before.journal, after.copy(at = now + day)).kind)
    }
}
