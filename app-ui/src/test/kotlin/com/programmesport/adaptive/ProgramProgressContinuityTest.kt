package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.copilot.CopilotReadings
import com.programmesport.programme.ProgramProgress
import com.programmesport.programme.ProgramSheet
import java.time.ZoneId
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ProgramProgressContinuityTest {
    private val zone = ZoneId.of("UTC")
    private val now = 1_000_000L
    private val runGoal = ProgramSheet.Goal(ProgramSheet.Kind.PACE, "Allure de course", targets = listOf(250.0), exercise = "run")
    private val pack = Pack("synthetic", "1", 1, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    private fun run(id: String, at: Long, duration: Long = 1500) = Activity(id, "run", at, "UTC", duration = duration,
        distanceM = 5000.0, sources = listOf(Source(Origin.MANUAL, "Source synthétique", at = at)))
    private fun input(activities: List<Activity>, sessions: List<Session> = emptyList()) =
        Input(activities, emptyList(), emptyList(), emptyList(), Settings(), sessions = sessions)
    private fun read(activities: List<Activity>, owner: String = "ambition-a") = ProgramProgressBinding.read(
        ProgramProgress.read(ProgramSheet.Sheet(listOf(runGoal), null, null), input(activities), emptyList(), now, zone = zone), zone, owner).single()
    private inline fun <reified T> head(kind: String, id: String, value: T) =
        Entry("head-$kind-$id", id, kind, 100, 100, "UTC", Codec.json.encodeToString(value))
    private fun snapshot(activities: List<Activity> = emptyList(), sessions: List<Session> = emptyList(),
        tests: List<TestResult> = emptyList(), observations: List<Observation> = emptyList()) = Snapshot(
        activities.map { head("activity", it.id, it) } + sessions.map { head("session", it.id, it) } +
            tests.map { head("test", it.id, it) } + observations.map { head("observation", it.id, it) }, true)

    @Test fun selectedSourceSurvivesBackfillDateCorrectionAndPresentationRecreation() {
        val initial = read(listOf(run("chosen", 10_000)))
        val memory = ProgressPointSelectionMemory()
        memory.select(initial.key, initial.points.single().id)
        val fresh = read(listOf(run("backfill", 1_000), run("chosen", 20_000, duration = 1400)))
        val restored = ProgressPointSelection.resolve(fresh, memory.state.value[fresh.key])!!
        assertEquals(ProgressSource.RecordedActivity("chosen"), restored.source)
        assertEquals(20_000L, restored.at)
        assertEquals(280.0, restored.value, .001)
        assertEquals(initial.points.single().id, restored.id)
        assertTrue(restored.readingFr.contains("4:40/km"))
        val destination = ProgressSources.resolve(restored.source!!, snapshot(listOf(run("chosen", 20_000, 1400))))!!
        assertEquals("chosen", destination.navigation.id)
        assertEquals(AssistantContextSelection("activity", "chosen"), destination.question!!.selection)
        assertFalse(destination.question.prompt.contains("280"))
    }

    @Test fun removingASelectedSourceDoesNotSelectItsReplacementAtTheSameInstant() {
        val initial = read(listOf(run("removed", 10_000)))
        val selected = initial.points.single().id
        val replaced = read(listOf(run("replacement", 10_000)))
        assertNull(ProgressPointSelection.resolve(replaced, selected))
        assertNull(ProgressPointSelection.neighbor(replaced, selected, 1))
        assertEquals(ProgressSource.RecordedActivity("replacement"), ProgressPointSelection.resolve(replaced, null)!!.source)
        assertNull(ProgressSources.resolve(initial.points.single().source!!, snapshot(listOf(run("replacement", 10_000)))))
    }

    @Test fun ambitionAndUnitChangesCannotReuseTheOtherSeriesSelection() {
        val first = read(listOf(run("earlier", 1_000), run("latest", 10_000)), owner = "ambition-a")
        val other = read(listOf(run("earlier", 1_000), run("latest", 10_000)), owner = "ambition-b")
        val memory = ProgressPointSelectionMemory()
        memory.select(first.key, first.points.first().id)
        assertNotEquals(first.key, other.key)
        assertNull(memory.state.value[other.key])
        assertEquals(ProgressSource.RecordedActivity("latest"), ProgressPointSelection.resolve(other, memory.state.value[other.key])!!.source)
        val raw = ProgramProgress.read(ProgramSheet.Sheet(listOf(runGoal), null, null), input(listOf(run("latest", 10_000))), emptyList(), now, zone = zone)
        val changedUnit = ProgramProgressBinding.read(raw.map { it.copy(unitFr = "unité corrigée") }, zone, "ambition-a").single()
        assertNotEquals(first.key, changedUnit.key)
        assertNull(memory.state.value[changedUnit.key])
    }

    @Test fun setContextRequiresExactCanonicalSetMembershipAndUsesItsRealValues() {
        val set = SetResult("set-source", "step", "bench", Block.MAIN, 1, 200,
            Load(LoadKind.BAR_TOTAL, 50.0, tare = 20.0), reps = 5, rir = 2, techniqueOk = true)
        val activity = Activity("activity-parent", "strength", 100, "UTC", sources = emptyList(), sets = listOf(set))
        val session = Session("session-source", Plan("plan", "Séance", "strength", emptyList()), 100, null,
            stage = Stage.COMPLETE, actual = listOf(set), finished = 300)
        val goal = ProgramSheet.Goal(ProgramSheet.Kind.LIFT, "Développé couché", exercise = "bench")
        val raw = ProgramProgress.read(ProgramSheet.Sheet(listOf(goal), null, null), input(listOf(activity)), emptyList(), now)
        val point = ProgramProgressBinding.read(raw, zone, "ambition-a").single().points.single()
        assertEquals(ProgressSource.RecordedSet(set.id, activity.id), point.source)
        val resolved = ProgressSources.resolve(point.source!!, snapshot(listOf(activity), listOf(session)))!!
        assertEquals(AssistantNavigation("session", session.id), resolved.navigation)
        val selection = resolved.question!!.selection!!
        assertEquals("set", selection.kind)
        assertEquals("${session.id}/${set.id}", selection.id)
        assertEquals("set-load", selection.reading)
        val world = AssistantWorld(pack, input(listOf(activity), listOf(session)), emptyList(), activities = listOf(activity),
            now = now, zone = zone, objectReader = CopilotReadings(null))
        val evidence = world.objectReader!!.read(selection, world)!!
        assertTrue(evidence.entities.contains("set:${session.id}/${set.id}"))
        assertTrue(evidence.figures.any { it.value.contains("50") })
        val staleSession = session.copy(actual = listOf(set.copy(reps = 3)))
        val corrected = ProgressSources.resolve(point.source!!, snapshot(listOf(activity), listOf(staleSession)))!!
        assertEquals(AssistantNavigation("activity", activity.id), corrected.navigation)
        assertEquals("activity", corrected.question!!.selection!!.kind)
        assertNull(ProgressSources.resolve(point.source!!, snapshot(sessions = listOf(session))))
    }

    @Test fun testAndSetWithTheSameIdAndTimeRemainDifferentSources() {
        val set = SetResult("shared-id", "step", "pullup", Block.MAIN, 1, 200, Load(LoadKind.BODYWEIGHT), reps = 5, rir = 2)
        val activity = Activity("parent", "strength", 100, "UTC", sources = emptyList(), sets = listOf(set))
        val test = TestResult("shared-id", "pullup_max", 6.0, 200, warmupDone = true, respected = true,
            context = "standardized", attempt = "shared-id",
            conditions = BenchmarkConditions("Pronation stricte", WeightContext(80.0, 200, false, "mesuré"), warmupDose = 1))
        assertTrue(ResultValidation.valid(set))
        assertTrue(BenchmarkReducer.validResult(test))
        val goal = ProgramSheet.Goal(ProgramSheet.Kind.REPS, "Tractions", exercise = "pullup")
        val raw = ProgramProgress.read(ProgramSheet.Sheet(listOf(goal), null, null), input(listOf(activity)), listOf(test), now)
        val points = ProgramProgressBinding.read(raw, zone, "ambition-a").single().points
        assertEquals(2, points.size)
        assertEquals(2, points.map { it.id }.distinct().size)
        val source = points.single { it.source is ProgressSource.RecordedTest }.source!!
        val resolved = ProgressSources.resolve(source, snapshot(listOf(activity), tests = listOf(test)))!!
        assertEquals(AssistantContextSelection("test", test.id), resolved.question!!.selection)
        assertEquals(AssistantNavigation("test", test.id), resolved.navigation)
    }

    @Test fun observationOpensItsExactRecordWithoutInventingAnArchiveContext() {
        val observation = Observation("weight-source", "weight", 80.0, "kg", 200, "UTC", Source(Origin.MANUAL, "Saisie", at = 200))
        val goal = ProgramSheet.Goal(ProgramSheet.Kind.BODY_WEIGHT, "Poids", targets = listOf(75.0))
        val raw = ProgramProgress.read(ProgramSheet.Sheet(listOf(goal), null, null), input(emptyList()), emptyList(), now, listOf(observation))
        val point = ProgramProgressBinding.read(raw, zone, "ambition-a").single().points.single()
        val resolved = ProgressSources.resolve(point.source!!, snapshot(observations = listOf(observation)))!!
        assertEquals(AssistantNavigation("observation", observation.id), resolved.navigation)
        assertNull(resolved.question)
        assertNull(ProgressSources.resolve(point.source!!, snapshot()))
    }

    @Test fun changingFromTotalBarLoadToPerHandLoadDoesNotRelabelTheOlderCurve() {
        val bar = SetResult("bar-source", "bench", "bench", Block.MAIN, 1, 200, Load(LoadKind.BAR_TOTAL, 50.0, tare = 20.0),
            reps = 5, rir = 2, techniqueOk = true)
        val pair = bar.copy(id = "pair-source", at = 500, load = Load(LoadKind.PAIR, 20.0))
        val before = Activity("bar-parent", "strength", 100, "UTC", sources = emptyList(), sets = listOf(bar))
        val after = before.copy(id = "pair-parent", at = 400, sets = listOf(pair))
        val sheet = ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.LIFT, "Développé couché", exercise = "bench")), null, null)
        fun bind(activities: List<Activity>) = ProgramProgressBinding.read(
            ProgramProgress.read(sheet, input(activities), emptyList(), now), zone, "ambition-a")
        val original = bind(listOf(before)).single()
        val updated = bind(listOf(before, after))
        assertEquals(2, updated.size)
        val barCurve = updated.single { it.points.single().source == ProgressSource.RecordedSet(bar.id, before.id) }
        val pairCurve = updated.single { it.points.single().source == ProgressSource.RecordedSet(pair.id, after.id) }
        assertEquals(original.key, barCurve.key)
        assertTrue(barCurve.points.single().readingFr.contains("kg au total"))
        assertFalse(barCurve.points.single().readingFr.contains("par main"))
        assertTrue(pairCurve.points.single().readingFr.contains("kg par main"))
        assertFalse(barCurve.reviewRecommended)
        assertEquals("Aucune projection sous cette convention.", barCurve.forecastFr)
    }

    @Test fun sourceCivilDateStaysTheSameAsItsActivitySheetAfterTravel() {
        val at = Instant.parse("2026-10-07T00:30:00Z").toEpochMilli()
        val source = run("source-zone", at).copy(zone = "Europe/Paris", context = "Date déclarée ; heure inconnue")
        val display = ZoneId.of("America/Los_Angeles")
        val raw = ProgramProgress.read(ProgramSheet.Sheet(listOf(runGoal), null, null), input(listOf(source)), emptyList(),
            at + 1000, zone = display)
        val point = ProgramProgressBinding.read(raw, display, "ambition-zone").single().points.single()
        assertTrue(point.readingFr.startsWith("7 oct. 2026"))
        assertFalse(point.readingFr.startsWith("6 oct. 2026"))
        assertFalse(point.readingFr.contains("00:00"))
        assertEquals(ProgressSource.RecordedActivity(source.id), point.source)
    }
}
