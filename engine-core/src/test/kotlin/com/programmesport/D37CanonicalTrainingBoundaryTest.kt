package com.programmesport

import com.programmesport.chemin.c5.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Canonical completeness is distinct from intentional exclusion of planned/unqualified work. */
class D37CanonicalTrainingBoundaryTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-11-02T10:00:00Z").toEpochMilli()
    private val date = LocalDate.of(2026, 11, 2)
    private val start = date.atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
    private fun empty() = SelfJournal(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = zone.id, easyPace = 390)))
    private fun base() = D37ExistingEasyOuting.from(RunSessionsOnDemand.explain(pack, empty().input,
        emptyList(), now, RunSessionsOnDemand.Kind.EASY, 45))!!
    private fun request() = NightRehearsal.Request(start, zone.id, "SYNTHETIC-known-route", date, true,
        NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.NOT_STRONG)
    private fun activity(id: String, state: ActivityState, steps: List<Step>) = Activity(id, "run", now - 4 * 86_400_000L,
        zone.id, duration = 2700, distanceM = 6000.0, targets = steps, state = state,
        sources = listOf(Source(Origin.MANUAL, "SYNTHETIC activity", at = now - 4 * 86_400_000L)))
    private fun journal(a: Activity, included: Boolean) = empty().let { it.copy(
        input = it.input.copy(activities = if (included) listOf(a) else emptyList()),
        entries = listOf(Entry("SYNTHETIC-head-${a.id}", a.id, "activity", a.at, now, zone.id, Codec.json.encodeToString(a)))) }

    @Test fun aCompletedCanonicalTrainingActivityCannotBeSilentlyOmittedFromInput() {
        val base = base()
        val completed = activity("missing-completed", ActivityState.COMPLETED, base.plan.steps)
        assertTrue(ActivityFacts.isTrainingInput(completed))
        val incoherent = journal(completed, false)
        val report = RunSessionsOnDemand.nightRehearsal(base, incoherent, now, request())
        assertFalse("A canonical completed training activity was missing from Input but night practice was admitted", report.applied)
        assertNull(report.plan)
        assertNull(D37PracticeHistory.canonical(incoherent, now))
        assertSame(base.plan, report.original)
    }

    @Test fun plannedAndProposedHeadsStayOutsideTrainingInputButStillReserveNightCadence() {
        val base = base()
        val marked = RunSessionsOnDemand.nightRehearsal(base, empty(), now, request()).plan!!
        val priorDate = date.minusDays(13)
        val steps = marked.steps.map { if (it.id.startsWith("d37-night-v1/"))
            it.copy(id = it.id.replace(date.toString(), priorDate.toString())) else it }
        for (state in listOf(ActivityState.PLANNED, ActivityState.PROPOSED)) {
            val planned = activity("intent-${state.name}", state, steps).copy(
                at = priorDate.atTime(20, 0).atZone(zone).toInstant().toEpochMilli())
            assertFalse(ActivityFacts.isTrainingInput(planned))
            val canonicalOnly = journal(planned, false)
            assertEquals(listOf(planned), D37PracticeHistory.canonical(canonicalOnly, now))
            val report = RunSessionsOnDemand.nightRehearsal(base, canonicalOnly, now, request())
            assertFalse(report.applied)
            assertTrue(report.blockers.toString(), report.blockers.any { "14 jours" in it })
            assertEquals(0, NightRehearsal.completedCount(canonicalOnly, now))
        }
    }

    @Test fun theCompletenessRequirementUsesExactlyTheExistingTrainingInputPredicate() {
        val base = base()
        val completed = activity("coherent-completed", ActivityState.COMPLETED, base.plan.steps)
        assertEquals(listOf(completed), D37PracticeHistory.canonical(journal(completed, true), now))
        val altered = journal(completed, true).let { it.copy(input = it.input.copy(activities = listOf(completed.copy(duration = 999)))) }
        assertNull(D37PracticeHistory.canonical(altered, now)) // Original Input subset guard remains strict.
        val unqualifiedOutdoor = completed.copy(id = "outdoor-awaiting-review", reviewState = ReviewState.TO_REVIEW,
            sources = listOf(Source(Origin.MEASURED, "SYNTHETIC GPS", recordId = "outdoor:SYNTHETIC", at = completed.at)))
        assertFalse(ActivityFacts.isTrainingInput(unqualifiedOutdoor))
        assertEquals(listOf(unqualifiedOutdoor), D37PracticeHistory.canonical(journal(unqualifiedOutdoor, false), now))
    }
}
