package com.programmesport

import com.programmesport.chemin.c5.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Real existing EASY solver and canonical heads; never infer effort from RPE or import provenance. */
class D37NightUnknownEffortTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-11-02T10:00:00Z").toEpochMilli()
    private val start = Instant.parse("2026-11-02T19:00:00Z").toEpochMilli()
    private val nightOf = LocalDate.of(2026, 11, 2)
    private fun journal() = SelfJournal(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = zone.id, easyPace = 390)))
    private fun base() = D37ExistingEasyOuting.from(RunSessionsOnDemand.explain(pack, journal().input,
        emptyList(), now, RunSessionsOnDemand.Kind.EASY, 45))!!
    private fun request() = NightRehearsal.Request(start, zone.id, "SYNTHETIC-known-route", nightOf, true,
        NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.NOT_STRONG)
    private fun activity(id: String, targets: List<Step> = emptyList(), at: Long = now - 1000, rpe: Double? = null) =
        Activity(id, "run", at, zone.id, duration = 1800, rpe = rpe, targets = targets, state = ActivityState.COMPLETED,
            sources = listOf(Source(Origin.IMPORTED, "SYNTHETIC imported activity", at = at)))
    private fun put(a: Activity): SelfJournal = journal().let { it.copy(input = it.input.copy(activities = listOf(a)),
        entries = listOf(Entry("SYNTHETIC-head-${a.id}", a.id, "activity", a.at, now, zone.id, Codec.json.encodeToString(a)))) }

    @Test fun anImportedActivityTodayWithoutClassifiedTargetsCannotBecomeAnImplicitEasyDay() {
        val base = base()
        // Neither a low nor high declared RPE supplies an existing classifier contract.
        for (rpe in listOf(null, 1.0, 9.0)) {
            val report = RunSessionsOnDemand.nightRehearsal(base, put(activity("unknown", rpe = rpe)), now, request())
            assertFalse("Unknown effort was treated as an easy/empty day at RPE=$rpe", report.applied)
            assertNull(report.plan)
            assertSame(base.plan, report.original)
            assertTrue(report.blockers.toString(), report.blockers.any { "effort" in it && "inconnu" in it })
            assertFalse(report.writes)
        }
        val planned = activity("unknown-planned", at = start - 3_600_000).copy(state = ActivityState.PLANNED)
        val canonicalOnly = put(planned).let { it.copy(input = it.input.copy(activities = emptyList())) }
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, canonicalOnly, now, request()).applied)
    }

    @Test fun anEmptyDayAndExistingClassifiedEasyTargetsKeepTheUnchangedOutingAdmissible() {
        val base = base()
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, journal(), now, request()).applied)
        val report = RunSessionsOnDemand.nightRehearsal(base, put(activity("classified-easy", base.plan.steps)), now, request())
        assertTrue(report.blockers.toString(), report.applied)
        assertEquals(Coach.estimateMinutes(base.plan), Coach.estimateMinutes(requireNotNull(report.plan)))
    }

    @Test fun knownHardTargetsStayRefusedAndTheDeclaredNightStillAppliesAfterMidnight() {
        val base = base()
        val hard = base.plan.steps.map { if (it.block == Block.MAIN) it.copy(hard = true) else it }
        val report = RunSessionsOnDemand.nightRehearsal(base, put(activity("classified-hard", hard)), now, request())
        assertFalse(report.applied)
        val afterMidnight = request().copy(startAt = nightOf.plusDays(1).atTime(0, 30).atZone(zone).toInstant().toEpochMilli())
        assertFalse(RunSessionsOnDemand.nightRehearsal(base, put(activity("unknown-after-midnight")), now, afterMidnight).applied)
    }

    @Test fun unknownEffortFromAnotherDayAndDeletedActivitiesDoNotInventABlockerForThisNight() {
        val base = base()
        val older = put(activity("yesterday", at = now - 86_400_000L))
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, older, now, request()).applied)
        val tombstone = journal().copy(entries = listOf(Entry("SYNTHETIC-tombstone", "removed", "activity", now,
            now, zone.id, "null", deleted = true)))
        assertTrue(RunSessionsOnDemand.nightRehearsal(base, tombstone, now, request()).applied)
    }
}
