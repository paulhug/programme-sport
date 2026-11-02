package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Synthetic canonical facts, actual C2/C3/C4 solvers and P4 replay. No provider or Health read. */
class D37PracticeProjectionTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
    private val running = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes.")
    private val night = AmbitionUnderstanding.understand("Je veux courir un trail de nuit.")
    private fun entry(kind: String, id: String, payload: String, revision: String = "head-$id") =
        Entry(revision, id, kind, now, now, "UTC", payload)
    private fun heads(): List<Entry> {
        val p = pack.tests.single { it.id == "run_10k" }
        val test = TestResult("SYNTHETIC-reference", p.id, 3600.0, now - 172800000, true, true,
            context = "standardized", version = p.version, attempt = "SYNTHETIC-reference",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-easy", "run", now - 345600000, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "synthetic", at = now - 345600000)))
        return listOf(entry("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
            timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59")))),
            entry("test", test.id, Codec.json.encodeToString(test)), entry("activity", easy.id, Codec.json.encodeToString(easy)))
    }
    private data class Fixture(val facts: PathFacts, val base: PathProject, val project: PathProject,
        val selected: PathSessionCandidate, val choice: AmbitionProtocolChoice, val goal: Goal)
    private fun fixture(): Fixture {
        val initial = AmbitionAdoption.facts(pack, heads(), now)
        val plain = CheminProjector.project(running, initial)
        assertEquals(5, plain.sessions.size)
        val chosen = plain.sessions.firstOrNull { it.plan.id.startsWith("custom-running-easy-") }
            ?: error("Actual solver plans: ${plain.sessions.map { it.plan.id }}")
        val day = LocalDate.parse(chosen.envelope!!.civilDay)
        val sourceRequirement = CheminProjector.requirements(listOf(night), pack).singleOrNull { it.selection.capacityId == "terrain.night" }
            ?: error("Actual C2 requirements: ${night.capacities}")
        val request = NightRehearsal.Request(day.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli(), "UTC",
            "SYNTHETIC-known-route", day, true, NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN)
        val choice = D37PracticeDeclaration.nightChoice(sourceRequirement.id, chosen, request, now)
        val goal = AmbitionAdoption.goal(CheminProjector.project(night, initial), 0, now).copy(
            ambitionConfiguration = AmbitionConfiguration(night.phrase, pack.version, AmbitionProtocols.packFingerprint(pack), listOf(choice)))
        val goalHead = entry("goal", goal.id, Codec.json.encodeToString(goal))
        val facts = AmbitionAdoption.facts(pack, heads() + goalHead, now).copy(practiceRuntime =
            D37PracticeRuntime("SYNTHETIC-live-privacy", now, D37PracticeRuntime.Mode.NOT_READ))
        val selection = D37PracticeDeclaration.selection(goalHead, goal, choice)!!
        val selected = mapOf("a1/terrain.night" to selection)
        val requirements = CheminProjector.requirements(listOf(running, night), pack, selected)
        val projected = CheminProjector.project(listOf(running, night), facts, selected)
        val capacities = projected.capacities
        val base = PathComposer.compose(listOf(running, night), requirements, facts, capacities,
            PathMethods.evaluate(requirements, facts), applyDeclaredPractices = false)
        return Fixture(facts, base, projected, chosen, choice, goal)
    }

    @Test fun postpassChangesOneOfFiveExistingCandidatesAndCriticRejectsFiveCopies() {
        val f = fixture()
        assertEquals(5, f.base.sessions.size)
        assertEquals(1, f.project.sessions.zip(f.base.sessions).count { it.first != it.second })
        val applied = f.project.sessions.single { it.plan.steps.any { s -> s.id.startsWith(D37PracticeHistory.NIGHT) } }
        val original = f.base.sessions.single { it.id == applied.id }
        assertEquals(original.envelope, applied.envelope)
        assertEquals(original.plan.steps.map { it.seconds }, applied.plan.steps.map { it.seconds })
        assertEquals(Coach.estimateMinutes(original.plan), Coach.estimateMinutes(applied.plan))
        assertTrue(PathPrescriptionCritic.violations(f.project, f.facts).toString(), PathPrescriptionCritic.violations(f.project, f.facts).isEmpty())
        val forged = f.project.copy(sessions = f.project.sessions.map { it.copy(plan = applied.plan) })
        assertTrue(PathPrescriptionCritic.violations(forged, f.facts).isNotEmpty())
        assertFalse(f.project.writes)
    }

    @Test fun missingExpiredAndRemovedCanonicalDeclarationCannotReplayThePractice() {
        val f = fixture()
        val altered = listOf(f.facts.copy(journal = f.facts.journal.copy(entries = f.facts.journal.entries.filterNot { it.kind == "goal" })),
            f.facts.copy(at = now + AmbitionAdoption.REVIEW_MILLIS + 1),
            f.facts.copy(journal = f.facts.journal.copy(entries = f.facts.journal.entries.map { if (it.kind == "goal") it.copy(deleted = true) else it })))
        altered.forEach { facts ->
            assertTrue(D37PracticeProjection.placementBlockers(f.project.sessions.first(), facts,
                f.choice.conditions.getValue("start_at")!!.toLong()).isNotEmpty())
            assertTrue(D37PracticeProjection.project(f.base, facts).sessions.none { c -> c.plan.steps.any { it.id.startsWith(D37PracticeHistory.NIGHT) } })
        }
    }

    @Test fun unreadSleepStaysUnknownAndRevocationOrClockChangeBlocksP4() {
        val f = fixture()
        val applied = f.project.sessions.single { it.plan.steps.any { s -> s.id.startsWith(D37PracticeHistory.NIGHT) } }
        val start = f.choice.conditions.getValue("start_at")!!.toLong()
        assertTrue(D37PracticeProjection.placementBlockers(applied, f.facts, start).isEmpty())
        assertTrue(f.project.limitsFr.any { "inconnu" in it })
        val changed = f.facts.copy(practiceRuntime = f.facts.practiceRuntime!!.copy(livePrivacyRevision = "SYNTHETIC-revoked"))
        assertTrue(D37PracticeProjection.placementBlockers(applied, changed, start).isNotEmpty())
        assertTrue(D37PracticeProjection.placementBlockers(applied, f.facts.copy(practiceRuntime = null), start).isNotEmpty())
        assertTrue(D37PracticeProjection.placementBlockers(applied, f.facts, start + 60000).isNotEmpty())
        val choice = PathPlacement.Choice(LocalDate.parse(applied.envelope!!.civilDay), LocalTime.of(20, 17), "UTC", now)
        val ready = PathPlacement.prepare(f.project, f.facts, applied.id, choice, f.facts.journal.entries.map { it.id })
        assertTrue(ready.toString(), ready is PathPlacement.Result.Ready)
        assertEquals(applied.plan.steps, (ready as PathPlacement.Result.Ready).review.adoption.activities.single().targets)
        assertEquals(ActivityState.PLANNED, ready.review.adoption.activities.single().state)
        val refused = PathPlacement.prepare(f.project, changed, applied.id, choice, changed.journal.entries.map { it.id })
        assertTrue(refused is PathPlacement.Result.Rejected)
    }
}
