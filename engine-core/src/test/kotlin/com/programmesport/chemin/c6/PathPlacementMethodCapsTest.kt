package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.chemin.c5.D35HipRom
import com.programmesport.chemin.c5.D35Methods
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Entry-point replay: a real admitted C4 prescription cannot be booked beyond D35's position cap. */
class PathPlacementMethodCapsTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-04T10:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private fun entry(kind: String, id: String, payload: String) = Entry("head-$kind-$id", id, kind, now, now, "UTC", payload)
    private val selection = CapacitySelection("mechanics.hip_mobility", mapOf("axis" to "flexion"),
        D35Methods.hipScope("flexion"), D35HipRom.protocol("flexion"), mapOf(
            "protocol" to D35HipRom.protocol("flexion")!!, "protocol_version" to D35HipRom.VERSION,
            "side" to "left", "surface" to "parquet",
            "measure_description" to D35HipRom.conditionsDescription("flexion", "left", "parquet")))
    private val spec = AmbitionUnderstanding.understand("Réussir le grand écart")
    private val overrides = mapOf("a0/mechanics.hip_mobility[axis=flexion]" to selection)
    private fun facts(extra: List<Entry> = emptyList()): PathFacts {
        val settings = Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))
        val tests = listOf("left", "right").flatMap { side -> (0..2).map { n ->
            val id = "SYNTHETIC-$side-$n"
            val test = TestResult(id, D35HipRom.protocol("flexion")!!, 30.0 - 5 * n, now - (56 - 28 * n) * day,
                true, true, context = "standardized", version = D35HipRom.VERSION,
                conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(D35HipRom.protocol("flexion")!!,
                    axis = "flexion", side = side, surface = "parquet")), lowerIsBetter = true)
            entry("test", id, Codec.json.encodeToString(test))
        } }
        return AmbitionAdoption.facts(pack, listOf(entry("settings", "preferences", Codec.json.encodeToString(settings))) +
            pack.equipment.map { entry("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) } + tests + extra, now)
    }
    @Test fun oneFullPositionDoseCanBePlacedButASecondCanonicalBookingCannotExceedTheCap() {
        val f = facts()
        val project = CheminProjector.project(spec, f, overrides)
        val candidate = project.sessions.first { it.plan.id == "d35-hip-flexion" }
        assertTrue(candidate.plan.steps.filter { it.block == Block.MAIN }.all { it.sets * it.seconds!! == 180 })
        val choice = PathPlacement.Choice(LocalDate.parse(candidate.envelope!!.civilDay), LocalTime.of(12, 17), "UTC", now)
        val first = PathPlacement.prepare(project, f, candidate.id, choice, f.journal.entries.map { it.id }) as PathPlacement.Result.Ready
        val planned = first.review.adoption.activities.single()
        assertEquals(ActivityState.PLANNED, planned.state)
        assertEquals(candidate.plan.steps, planned.targets)
        val nextFacts = facts(listOf(entry("activity", planned.id, Codec.json.encodeToString(planned))))
        assertTrue(nextFacts.journal.input.activities.none { it.id == planned.id })
        val next = CheminProjector.project(spec, nextFacts, overrides)
        assertTrue(next.sessions.none { it.plan.id == candidate.plan.id })
        val second = PathPlacement.prepare(next, nextFacts, candidate.id, choice.copy(localTime = LocalTime.of(16, 17)),
            nextFacts.journal.entries.map { it.id })
        assertTrue(second is PathPlacement.Result.Rejected)
        // Even with 180 minutes available, the entry point creates no second WeekAdoption or reduced dose.
        assertEquals(PathPlacement.Code.UNKNOWN_CANDIDATE, (second as PathPlacement.Result.Rejected).code)
        assertEquals(listOf(planned), nextFacts.journal.entries.filter { it.kind == "activity" }.map {
            Codec.json.decodeFromString<Activity>(it.payload) })
    }
    @Test fun futureCanonicalDebtIsReplayedAtTheActuallySelectedInstantBeforeWeekAdoption() {
        val f = facts()
        val original = CheminProjector.project(spec, f, overrides).sessions.first { it.plan.id == "d35-hip-flexion" }
        val tomorrow = now + day
        val pending = Activity("SYNTHETIC-future-debt", original.plan.sport, tomorrow, "UTC", sources = emptyList(),
            targets = original.plan.steps, state = ActivityState.PLANNED)
        val fresh = facts(listOf(entry("activity", pending.id, Codec.json.encodeToString(pending))))
        val project = CheminProjector.project(spec, fresh, overrides)
        val date = Instant.ofEpochMilli(tomorrow).atZone(java.time.ZoneId.of("UTC")).toLocalDate()
        val candidate = project.sessions.first { it.plan.id == original.plan.id && it.envelope!!.civilDay == date.toString() }
        val choice = PathPlacement.Choice(date, LocalTime.of(16, 17), "UTC", now)
        val result = PathPlacement.prepare(project, fresh, candidate.id, choice, fresh.journal.entries.map { it.id })
        assertTrue(result is PathPlacement.Result.Rejected)
        assertEquals(PathPlacement.Code.METHOD_PLACEMENT_LIMIT, (result as PathPlacement.Result.Rejected).code)
        assertTrue(result.reasonsFr.any { it.contains("180") })
        assertTrue(fresh.journal.input.activities.isEmpty())
    }

}
