package com.programmesport.experience.training

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.SessionAmbitionContributions
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SessionContributionAttributionTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020",
        "Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio",
        null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, now-10000, now-10000)
    private fun activity(id: String = "source", kg: Double = 20.0): Activity {
        val step = Step("bench", "bench", Block.MAIN, 1, reps = 5, load = Load(LoadKind.PAIR, kg, "pair"), rest = 0, instruction = "", purpose = "")
        var s = SessionReducer.start(id, Plan("plan-$id", "Source", "strength", listOf(step)), now-5000)
        s = SessionReducer.apply(s, Action("set-$id", id, ActionKind.VALIDATE, now-4000, 1000, "boot",
            SetResult("actual-$id", step.id, step.exercise, step.block, 1, now-4000, step.load, reps = 5, rir = 4, techniqueOk = true)))
        s = SessionReducer.apply(s, Action("finish-$id", id, ActionKind.FINISH, now-2000, 3000, "boot"))
        return SessionReducer.activity(s, zone.id)
    }
    private val hang = TestResult("hang-reference", "hang_max", 22.125, now-4000, true, true, context = "standardized",
        version = pack.tests.single { it.id == "hang_max" }.version, attempt = "hang-reference",
        conditions = BenchmarkConditions("pronation", WeightContext(80.0, now-4100, false, "declared-measurement"), 1), seconds = 22.125)
    private fun heads(activities: List<Activity>): List<Entry> {
        fun e(kind: String, id: String, payload: String) = Entry("head-$kind-$id", id, kind, now-1000, now, zone.id, payload)
        return listOf(e("goal", goal.id, Codec.json.encodeToString(goal)),
            e("settings", "settings", Codec.json.encodeToString(Settings(timeZoneId = zone.id))),
            e("test", hang.id, Codec.json.encodeToString(hang))) + activities.map { e("activity", it.id, Codec.json.encodeToString(it)) }
    }
    private fun read(before: List<Entry>, after: List<Entry>, id: String) = SessionAmbitionContributions.read(
        AmbitionAdoption.facts(pack, before, now), AmbitionAdoption.facts(pack, after, now), id, zone)

    @Test fun anotherCanonicalGripTestInsideTheSessionTimeWindowIsNotAnAfterContributionOfBenchWork() {
        assertTrue(BenchmarkReducer.validResult(hang))
        val a = activity()
        val reading = read(heads(emptyList()), heads(listOf(a)), a.id)
        val row = reading.ambitions.single().rows.single { it.goal.kind == ProgramSheet.Kind.GRIP }
        assertEquals(hang.id, row.afterReference!!.sourceId)
        assertTrue(row.work.isEmpty()); assertTrue(row.changes.isEmpty())
        val scene = SessionContributionScenes.read(reading)
        val shown = scene.sections.single().rows.single { it.key.startsWith("GRIP:") }
        assertTrue(shown.afterFr, shown.afterFr.contains("autre source"))
        assertEquals("Non mesuré dans cette séance.", shown.statusFr)
        assertTrue(shown.sources.any { it.source.kind == "test" && it.source.id == hang.id })
        assertEquals(a.at + 1000, hang.at)
    }

    @Test fun exactMeasuredGripPrecisionIsPreservedAndDoesNotBecomeARoundedNewMeasurement() {
        val a = activity()
        val scene = SessionContributionScenes.read(read(heads(emptyList()), heads(listOf(a)), a.id))
        val shown = scene.sections.single().rows.single { it.key.startsWith("GRIP:") }
        assertTrue(shown.afterFr, shown.afterFr.contains("22,125 s"))
        assertFalse(shown.afterFr, shown.afterFr.contains("22,13 s"))
        assertEquals(22.125, hang.value, 0.0)
    }

    @Test fun removingBenchCanRevealAnotherBenchSourceWithoutCallingItRestorationOrAContributionOfTheRemovedWorkout() {
        val old = activity("other", 18.625)
        val current = activity()
        val before = heads(listOf(old, current))
        val after = before.map { if (it.kind == "activity" && it.entity == current.id) it.copy(id = "deleted-source", deleted = true) else it }
        val scene = SessionContributionScenes.read(read(before, after, current.id))
        val bench = scene.sections.single().rows.single { it.key.endsWith(":bench") }
        assertEquals("Repère retiré, pas une baisse de capacité.", bench.statusFr)
        assertTrue(bench.afterFr, bench.afterFr.contains("autre source"))
        assertTrue(bench.sources.any { it.parent?.id == old.id })
        assertTrue(scene.outcomeFr.contains("retirée"))
    }

    @Test fun ownStrengthSourceAndTheOtherFiveTargetsKeepTheirSeparateEvidence() {
        val a = activity()
        val reading = read(heads(emptyList()), heads(listOf(a)), a.id)
        val shown = SessionContributionScenes.read(reading).sections.single().rows
        assertEquals(6, shown.size)
        val bench = shown.single { it.key.endsWith(":bench") }
        assertTrue(bench.afterFr, bench.afterFr.contains("cette source"))
        assertTrue(bench.afterFr.contains("kg par main"))
        assertTrue(bench.afterFr.contains("estimation"))
        assertTrue(shown.single { it.key.endsWith(":pullup") }.statusFr.contains("Non mesuré"))
        assertTrue(shown.single { it.key.endsWith(":pushup") }.statusFr.contains("Non mesuré"))
        assertTrue(shown.single { it.key.startsWith("BODY_WEIGHT:") }.statusFr.contains("Non mesuré"))
        assertTrue(shown.single { it.key.startsWith("CARDIO:") }.statusFr.contains("capacité non établie"))
        assertEquals(1, reading.ambitions.single().rows.sumOf { it.work.size })
    }
}
