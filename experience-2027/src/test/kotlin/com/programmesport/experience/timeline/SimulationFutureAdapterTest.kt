package com.programmesport.experience.timeline

import com.programmesport.BundleHypothesis
import com.programmesport.CalendarReading
import com.programmesport.ContentPack
import com.programmesport.FilItem
import com.programmesport.FilItemKind
import com.programmesport.Goal
import com.programmesport.Input
import com.programmesport.RunningGoalRequest
import com.programmesport.RunningGoals
import com.programmesport.SetDeadlineHypothesis
import com.programmesport.Settings
import com.programmesport.ShiftDeadlineHypothesis
import com.programmesport.SimulationArm
import com.programmesport.SimulationReport
import com.programmesport.SimulationRequest
import com.programmesport.SimulationTimeline
import com.programmesport.SportEngagement
import com.programmesport.TrajectorySimulator
import com.programmesport.TrajectoryTimeline
import com.programmesport.TravelWeekHypothesis
import com.programmesport.UserTrajectoryFacts
import com.programmesport.ValueStanding
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Production adapter exercised against real simulator outputs, including refusals and partial calendars. */
class SimulationFutureAdapterTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val now = at("2026-11-02", "09:00")

    @Test
    fun chaqueChampDeFutureArmSeRemplitDepuisLeRapport() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = TrajectorySimulator.simulate(pack, SimulationRequest(world, emptyList(), now, 7))
        val arm = report.baseline
        val timeline = TrajectoryTimeline.read(arm, world, paris, 7)
        val future = correspondance(arm, timeline, now)

        assertEquals(arm.hypothesisId, future.id)
        assertEquals(arm.label, future.labelFr)
        assertEquals("Engagements datés", future.calendarFr)
        assertEquals(arm.calendarPhraseFr, future.calendarFr)
        assertNull(future.refusedFr)
        assertNull(arm.calendarGapFr)
        assertEquals(arm.provenance.lineFr, future.provenanceFr)
        assertTrue(future.provenanceFr.contains("Coach.build"))
        assertTrue(future.provenanceFr.contains("CoachPeriodization.review"))
        assertEquals(arm.conditionalPairs(), future.conditional)
        assertEquals(arm.goalsFr(), future.goalsFr)
        assertTrue(future.goalsFr.all { it.second in COACH_COVERAGE })
        assertTrue(future.conditional.size == arm.conditionalSessionCount)
        assertTrue(timeline.items.filter { it.kind == FilItemKind.CONDITIONAL_PROPOSAL }.all { it.day == null })

        val today = Instant.ofEpochMilli(now).atZone(paris).toLocalDate()
        assertTrue(future.dated.isNotEmpty())
        assertTrue(future.dated.all { it.nature == Nature.PLANNED || it.nature == Nature.PROPOSED })
        val planned = future.dated.filter { it.nature == Nature.PLANNED }
        assertEquals(4, planned.size)
        planned.forEach { event ->
            val ref = event.ref as TimelineRef.PlannedRef
            assertEquals(3_600L, event.seconds)
            assertEquals(Lane.RUN, event.lane)
            assertEquals("SportPlanner.plan", event.sourceFr)
            assertTrue(!event.day.isBefore(LocalDate.of(2026, 11, 2)))
            assertTrue(ref.engagementId.isNotBlank())
            assertNull(event.distanceM)
        }
        val proposed = future.dated.filter { it.nature == Nature.PROPOSED }
        assertTrue(proposed.isNotEmpty())
        proposed.forEach { event ->
            val ref = event.ref as TimelineRef.ProposalRef
            assertEquals(event.day == today, ref.startable)
            assertTrue(event.caveatFr!!.contains("Estimation"))
            assertNull(event.distanceM)
            assertTrue(event.seconds != null && event.seconds!! > 0)
        }
        assertTrue(future.dated.none { it.id.startsWith("echeance-") || it.id.startsWith("indispo-") || it.id.startsWith("annule-") })

        val refusedArm = TrajectorySimulator.simulate(pack, SimulationRequest(world, listOf(BundleHypothesis(
            "conflit", "Contradictoire", listOf(
                ShiftDeadlineHypothesis("a", "Déplacer", "marathon", 28),
                SetDeadlineHypothesis("b", "Fixer", "marathon", now + 3 * day),
            ),
        )), now, 7)).arms.single()
        val refusedTimeline = TrajectoryTimeline.read(refusedArm, world, paris, 7)
        val refused = correspondance(refusedArm, refusedTimeline, now)
        assertEquals("Hypothèse refusée : aucun calendrier calculé.", refused.calendarFr)
        assertTrue(refused.refusedFr!!.contains("à la fois déplacée et fixée"))
        assertTrue(refused.dated.isEmpty())
        assertTrue(refused.conditional.isEmpty())
        assertTrue(refused.goalsFr.isEmpty())

        val longArm = TrajectorySimulator.simulate(pack, SimulationRequest(world, emptyList(), now, 100)).baseline
        val longTimeline = TrajectoryTimeline.read(longArm, world, paris, 100)
        val long = correspondance(longArm, longTimeline, now)
        assertEquals(CalendarReading.COMMITMENTS_ONLY.phraseFr, long.calendarFr)
        assertNull(long.refusedFr)
        assertEquals(longArm.calendarReason, long.calendarGapFr)
        assertTrue(long.dated.isNotEmpty())
        assertTrue(long.dated.all { it.nature == Nature.PLANNED })
        assertTrue(long.conditional.isNotEmpty())
        assertEquals(longArm.conditionalPairs(), long.conditional)

        val awayArm = TrajectorySimulator.simulate(pack, SimulationRequest(world, listOf(
            TravelWeekHypothesis("voyage", "Semaine de voyage", now, 7),
        ), now, 7)).arms.single()
        val awayTimeline = TrajectoryTimeline.read(awayArm, world, paris, 7)
        val away = correspondance(awayArm, awayTimeline, now)
        assertTrue(awayTimeline.items.any { it.kind == FilItemKind.UNAVAILABILITY })
        assertTrue(away.dated.none { event ->
            val ref = event.ref
            ref is TimelineRef.PlannedRef && ref.engagementId.startsWith(TrajectorySimulator.TRAVEL_PREFIX)
        })
        assertTrue(away.dated.none { it.id.startsWith("annule-") || it.id.startsWith("indispo-") })
        assertNull(away.refusedFr)
    }

    private fun correspondance(arm: SimulationArm, timeline: SimulationTimeline, now: Long): FutureArm =
        SimulationFutureAdapter.read(arm, timeline, now)

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()

    private fun marathon(deadline: Long) =
        RunningGoals.timedGoal(pack, RunningGoalRequest(42_000.0, null, deadline), now, "marathon", 1.5)
            .copy(name = "Marathon de synthèse")

    private fun facts(goals: List<Goal>, engagements: List<SportEngagement>) = UserTrajectoryFacts(
        Input(
            emptyList(), goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, coachMaxMinutes = 60, windows = listOf("15:00", "23:00"), timeZoneId = "Europe/Paris"),
        ),
        emptyList(), engagements,
    )

    private fun course(id: String, iso: java.time.DayOfWeek) = SportEngagement(
        id, "Course $iso", "run", SportEngagement.Recurrence.RECURRENT, dayIso = iso.value,
        startMinute = 18 * 60, minutes = 60, zoneId = "Europe/Paris",
    )

    private fun fourRuns() = listOf(
        course("run-lun", java.time.DayOfWeek.MONDAY),
        course("run-mer", java.time.DayOfWeek.WEDNESDAY),
        course("run-ven", java.time.DayOfWeek.FRIDAY),
        course("run-dim", java.time.DayOfWeek.SUNDAY),
    )

    private companion object {
        val COACH_COVERAGE = setOf(
            "Couverture complète disponible",
            "Couverture complète partielle",
            "Non couvert maintenant",
            "Prescription incomplète écartée",
        )
    }
}
