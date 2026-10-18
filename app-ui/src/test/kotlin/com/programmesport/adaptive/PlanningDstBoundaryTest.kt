package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.planning.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Vrai moteur → binding Android → scène Experience ; aucun horaire calculé dans le test. */
class PlanningDstBoundaryTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private fun day(date: String, z: ZoneId = zone) = LocalDate.parse(date).atStartOfDay(z).toInstant().toEpochMilli()
    private fun course(date: String, minute: Int = 1080, z: ZoneId = zone) =
        SportEngagement("fixture", "SYNTHETIC", "swim", SportEngagement.Recurrence.ONE_OFF,
            dayAt = day(date, z), startMinute = minute, minutes = 60, zoneId = z.id)
    private fun snapshot(e: SportEngagement, at: Long, extra: List<Entry> = emptyList()): SportJournalSnapshot =
        SportJournalSnapshot.fromCurrent(pack, listOf(Entry("fixture-entry", e.id, "sport_engagement", at, at, "UTC",
            Codec.json.encodeToString(e))) + extra)

    @Test fun exact18hRemains18hOnBoth23And25HourDays() {
        for ((date, instant) in listOf("2026-10-25" to "2026-10-25T17:00:00Z", "2027-03-28" to "2027-03-28T16:00:00Z")) {
            val e = course(date)
            val saved = snapshot(e, day(date))
            val (experience, plan) = SportPlanningBinding.input(pack, saved, day(date), zone.id)
            assertEquals(Instant.parse(instant).toEpochMilli(), plan.occurrences.single().startAt)
            assertEquals(plan.occurrences.single().startAt, experience.occurrences.single().startAt)
            assertTrue(plan.unresolved.isEmpty())
            assertEquals(listOf(e), saved.engagements)
            assertTrue(saved.input.activities.isEmpty())
        }
    }
    @Test fun movedCourseKeepsItsDeclaredCivilTimeAndOriginalIdentity() {
        val date = "2026-10-25"
        val e = course(date).copy(exceptions = listOf(EngagementException("move", day(date), EngagementException.Kind.MOVED, 1110, day("2026-10-26"))))
        val (experience, plan) = SportPlanningBinding.input(pack, snapshot(e, day(date)), day(date), zone.id)
        assertEquals(Instant.parse("2026-10-26T17:30:00Z").toEpochMilli(), plan.occurrences.single().movedTo!!.startAt)
        assertEquals(plan.occurrences.single().movedTo!!.startAt, experience.occurrences.single().movedTo!!.startAt)
    }
    @Test fun ambiguousAndNonexistentHoursStayUnplacedWithTheirRealCauses() {
        for ((date, issue) in listOf("2026-10-25" to CivilInstant.Issue.AMBIGUOUS, "2027-03-28" to CivilInstant.Issue.NONEXISTENT)) {
            val e = course(date, 150)
            val saved = snapshot(e, day(date))
            val (experience, plan) = SportPlanningBinding.input(pack, saved, day(date), zone.id)
            assertTrue(plan.occurrences.isEmpty())
            assertTrue(experience.occurrences.isEmpty())
            assertEquals(issue, plan.unresolved.single().issue)
            assertTrue(experience.discarded.contains(plan.unresolved.single().reason))
            assertEquals(listOf(e), saved.engagements)
            val corrected = e.copy(startMinute = 210)
            assertNull(SportPlanningBinding.unresolvedChange(pack, saved, listOf(corrected),
                PlanningIntent.EditEngagement(SportPlanningBinding.experience(corrected)), day(date), zone.id))
            val exact = SportPlanningBinding.input(pack, snapshot(corrected, day(date)), day(date), zone.id).second
            assertTrue(exact.unresolved.isEmpty())
            assertEquals(210, Instant.ofEpochMilli(exact.occurrences.single().startAt).atZone(zone).let { it.hour * 60 + it.minute })
        }
    }
    @Test fun newUnresolvedDeclarationIsRejectedBeforeAnyJournalWrite() {
        val date = "2027-03-28"
        val existing = course(date)
        val saved = snapshot(existing, day(date))
        val invalid = existing.copy(startMinute = 150)
        val error = SportPlanningBinding.unresolvedChange(pack, saved, listOf(invalid),
            PlanningIntent.EditEngagement(SportPlanningBinding.experience(invalid)), day(date), zone.id)
        assertNotNull(error)
        assertTrue(error!!.contains("heure sautée"))
        assertEquals(listOf(existing), saved.engagements)
    }
    @Test fun actualProposalInstantSurvivesAndroidAndExperienceBindingsOnBothTransitions() {
        for (date in listOf("2026-10-25", "2027-03-28")) {
            val at = day(date)
            val goal = Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, at + 60L * 86_400_000, GoalStatus.ACTIVE, at, at)
            val settings = Settings(easyPace = 390, coachMaxMinutes = 45, windows = listOf("15:00", "23:00"), timeZoneId = zone.id)
            val extra = listOf(Entry("goal-entry", goal.id, "goal", at, at, "UTC", Codec.json.encodeToString(goal)),
                Entry("settings-entry", "settings", "settings", at, at, "UTC", Codec.json.encodeToString(settings)))
            val (experience, plan) = SportPlanningBinding.input(pack, snapshot(course(date), at, extra), at, zone.id)
            assertTrue(plan.proposals.isNotEmpty())
            val scene = PlanningAgenda.scene(experience)
            plan.proposals.forEach { p ->
                val projected = experience.proposals.single { it.slot.startAt == p.slot.startAt }
                assertEquals(p.slot.startAt, projected.slot.startAt)
                assertTrue(scene.days.flatMap { it.rows }.filterIsInstance<ProposedRow>().any { it.startAt == p.slot.startAt })
                val local = Instant.ofEpochMilli(p.slot.startAt).atZone(zone)
                assertEquals(p.slot.startMinute, local.hour * 60 + local.minute)
            }
        }
    }
    @Test fun originOutsideHorizonIsDisplayedAtItsMovedInstantAndKeepsItsOriginDay() {
        val today = "2026-11-01"
        val origin = "2026-11-16"
        val e = course(origin).copy(exceptions = listOf(EngagementException("incoming", day(origin),
            EngagementException.Kind.MOVED, 600, day(today))))
        val (experience, plan) = SportPlanningBinding.input(pack, snapshot(e, day(today)), day(today), zone.id)
        val occurrence = plan.occurrences.single()
        assertTrue(occurrence.startAt > day(today) + 14L * 86_400_000)
        assertEquals(Instant.parse("2026-11-01T09:00:00Z").toEpochMilli(), occurrence.movedTo!!.startAt)
        val row = PlanningAgenda.scene(experience).days.flatMap { it.rows }.filterIsInstance<PlannedRow>().single()
        assertEquals(occurrence.movedTo!!.startAt, row.startAt)
        assertEquals(day(origin), row.occurrenceDay)
    }
}
