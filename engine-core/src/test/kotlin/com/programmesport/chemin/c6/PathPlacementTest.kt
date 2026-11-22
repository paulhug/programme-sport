package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class PathPlacementTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
    private val spec = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes.")
    private fun settings(zone: String = "UTC") = Settings(easyPace = 390, timeZoneId = zone,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))
    private fun entry(kind: String, id: String, payload: String, at: Long) =
        Entry("head-$kind-$id", id, kind, at, at, "UTC", payload)
    private fun heads(at: Long = now, settings: Settings = settings(), extras: List<Entry> = emptyList()): List<Entry> {
        val p = pack.tests.single { it.id == "run_10k" }
        val result = TestResult("SYNTHETIC-test", p.id, 3600.0, at - 2 * 86_400_000L, true, true,
            context = "standardized", version = p.version, attempt = "SYNTHETIC-test",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-easy", "run", at - 4 * 86_400_000L, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "synthetic", at = at - 4 * 86_400_000L)))
        return listOf(entry("settings", "preferences", Codec.json.encodeToString(settings), at),
            entry("test", result.id, Codec.json.encodeToString(result), at),
            entry("activity", easy.id, Codec.json.encodeToString(easy), at)) + extras
    }
    private fun facts(heads: List<Entry> = heads(), at: Long = now) = AmbitionAdoption.facts(pack, heads, at)
    private fun project(facts: PathFacts) = CheminProjector.project(spec, facts)
    private fun candidate(p: PathProject) = p.sessions.first { it.plan.sport == "run" && it.plan.steps.none { s -> s.hard } }
    private fun choice(p: PathProject, f: PathFacts, time: String = "10:17") = candidate(p).envelope!!.let {
        PathPlacement.Choice(LocalDate.parse(it.civilDay), LocalTime.parse(time), it.zoneId, f.at)
    }
    private fun prepare(p: PathProject, f: PathFacts, c: PathPlacement.Choice = choice(p, f), revisions: List<String>? = f.journal.entries.filterNot { it.deleted }.map { it.id }) =
        PathPlacement.prepare(p, f, candidate(p).id, c, revisions)
    private fun code(result: PathPlacement.Result) = (result as PathPlacement.Result.Rejected).code
    private fun intended(at: Long, duration: Long?) = Activity("SYNTHETIC-planned", "run", at, "UTC", duration = duration,
        sources = listOf(Source(Origin.MANUAL, "synthetic", at = now)), state = ActivityState.PLANNED)

    @Test fun oneExplicitOffGridTimeKeepsThePrescriptionAndIssuesOnlyOneP4PlannedActivity() {
        val f = facts(); val before = f.journal; val p = project(f); val chosen = choice(p, f)
        val ready = prepare(p, f) as PathPlacement.Result.Ready
        val review = ready.review
        val activity = review.adoption.activities.single()
        val expected = chosen.civilDate.atTime(chosen.localTime).atZone(ZoneId.of(chosen.zoneId)).toInstant().toEpochMilli()
        assertEquals(expected, activity.at); assertEquals(chosen, review.choice)
        assertEquals(ActivityState.PLANNED, activity.state)
        assertSame(candidate(p).plan.steps, activity.targets)
        assertEquals(candidate(p).plan.steps, WeekActions.adoptedPlan(activity).steps)
        assertEquals(candidate(p).sources, review.sources)
        assertTrue(activity.notes!!.contains(candidate(p).sources.first().id))
        assertEquals(f.journal.entries.map { it.id }.sorted(), review.adoption.journalRevisions)
        assertEquals(before, f.journal)
        assertEquals(review.startAt, review.adoption.from); assertEquals(review.endAt, review.adoption.until)
    }

    @Test fun staleSnapshotsMissingRevisionListsAndUnknownCandidatesFailClosed() {
        val f = facts(); val p = project(f); val c = choice(p, f)
        assertEquals(PathPlacement.Code.STALE_SNAPSHOT, code(prepare(p, f.copy(canonicalRevision = "other"), c)))
        assertEquals(PathPlacement.Code.MISSING_P4_REVISIONS, code(prepare(p, f, revisions = null)))
        assertEquals(PathPlacement.Code.INVALID_P4_REVISIONS, code(prepare(p, f, revisions = listOf("dummy"))))
        assertEquals(PathPlacement.Code.UNKNOWN_CANDIDATE, code(PathPlacement.prepare(p, f, "missing", c, f.journal.entries.map { it.id })))
    }

    @Test fun anotherDayAnotherZoneOrAPastTimeNeverMovesAnEnvelopeImplicitly() {
        val f = facts(); val p = project(f); val c = choice(p, f)
        assertEquals(PathPlacement.Code.RECOMPOSE_FOR_OTHER_DAY, code(prepare(p, f, c.copy(civilDate = c.civilDate.plusDays(1)))))
        assertEquals(PathPlacement.Code.INVALID_ZONE, code(prepare(p, f, c.copy(zoneId = "Europe/Paris"))))
        assertEquals(PathPlacement.Code.INVALID_CHOICE, code(prepare(p, f, c.copy(chosenAt = f.at + 1))))
        assertEquals(PathPlacement.Code.STALE_CHOICE, code(prepare(p, f, c.copy(chosenAt = f.at - AmbitionAdoption.REVIEW_MILLIS - 1))))
        val later = now + 12 * 3_600_000L
        val fresh = facts(heads(later), later); val current = project(fresh)
        assertEquals(PathPlacement.Code.PAST_CHOICE, code(prepare(current, fresh, choice(current, fresh, "10:17"))))
    }

    @Test fun springGapAndAutumnOverlapRequireAnActualCivilChoice() {
        for (civil in listOf("2026-03-29T00:00:00+01:00", "2026-10-25T00:00:00+02:00")) {
            val at = java.time.OffsetDateTime.parse(civil).toInstant().toEpochMilli()
            val f = facts(heads(at, settings("Europe/Paris")), at); val p = project(f)
            val c = choice(p, f, "02:30")
            val result = prepare(p, f, c) as PathPlacement.Result.Rejected
            if (civil.contains("03-29")) assertEquals(PathPlacement.Code.DST_GAP, result.code)
            else {
                assertEquals(PathPlacement.Code.DST_OVERLAP, result.code); assertEquals(2, result.candidateInstants.size)
                assertEquals(PathPlacement.Code.INVALID_OFFSET, code(prepare(p, f, c.copy(offsetSeconds = 0))))
                val starts = listOf(7200, 3600).map { offset ->
                    (prepare(p, f, c.copy(offsetSeconds = offset)) as PathPlacement.Result.Ready).review.startAt
                }
                assertEquals(result.candidateInstants, starts)
                assertEquals(3_600_000L, starts[1] - starts[0])
            }
        }
    }

    @Test fun plannedActivitiesAreCheckedInCanonicalHeadsEvenThoughTheyAreNotTrainingFacts() {
        val pending = intended(now + 10 * 3_600_000L, 3600)
        val f = facts(heads(extras = listOf(entry("activity", pending.id, Codec.json.encodeToString(pending), now))))
        assertTrue(f.journal.input.activities.none { ActivityFacts.isIntent(it) })
        assertEquals(PathPlacement.Code.OVERLAP, code(prepare(project(f), f)))
        val unknown = pending.copy(duration = null)
        val missing = facts(heads(extras = listOf(entry("activity", unknown.id, Codec.json.encodeToString(unknown), now))))
        assertEquals(PathPlacement.Code.UNKNOWN_INTENT_DURATION, code(prepare(project(missing), missing)))
    }

    @Test fun realEngagementsBlockTheChosenTimeAndOtherHoursRemainExplicitlySelectable() {
        val club = SportEngagement("club", "Club", "bike", SportEngagement.Recurrence.ONE_OFF,
            dayAt = now, startMinute = 10 * 60, minutes = 60, zoneId = "UTC")
        val f = facts(heads(extras = listOf(entry("sport_engagement", club.id, Codec.json.encodeToString(club), now))))
        val p = project(f)
        assertEquals(PathPlacement.Code.OVERLAP, code(prepare(p, f)))
        assertTrue(prepare(p, f, choice(p, f, "12:17")) is PathPlacement.Result.Ready)
        // Auckland's ambiguous Sunday occurs on Saturday UTC: localDate alone cannot debit this budget.
        val at = Instant.parse("2026-04-04T00:00:00Z").toEpochMilli()
        val local = LocalDate.parse("2026-04-05").atStartOfDay(ZoneId.of("Pacific/Auckland")).toInstant().toEpochMilli()
        val ambiguous = club.copy(dayAt = local, startMinute = 150, zoneId = "Pacific/Auckland")
        val crossZone = facts(heads(at, extras = listOf(entry("sport_engagement", ambiguous.id, Codec.json.encodeToString(ambiguous), at))), at)
        val current = project(crossZone)
        assertEquals("2026-04-04", candidate(current).envelope!!.civilDay)
        assertEquals(PathPlacement.Code.UNRESOLVED_COMMITMENT, code(prepare(current, crossZone)))
    }

    @Test fun missingBudgetsAndFullDayDebitsNeverInventTimeOrShrinkTheDose() {
        val unknown = facts(heads(settings = settings().copy(weeklyMinutes = null)))
        assertEquals(PathPlacement.Code.MISSING_BUDGET, code(prepare(project(unknown), unknown)))
        val base = facts(); val p = project(base); val minutes = Coach.estimateMinutes(candidate(p).plan)
        val pending = intended(now + 3_600_000L, (181 - minutes) * 60L)
        val f = facts(heads(extras = listOf(entry("activity", pending.id, Codec.json.encodeToString(pending), now))))
        assertEquals(PathPlacement.Code.BUDGET_EXCEEDED, code(prepare(project(f), f)))
        assertEquals(PathPlacement.Code.OUTSIDE_AVAILABILITY, code(prepare(p, base, choice(p, base, "23:58"))))
    }

    @Test fun aForgedDoseCannotBecomeACanonicalPlannedActivity() {
        val f = facts(); val p = project(f); val selected = candidate(p)
        val forged = selected.copy(plan = selected.plan.copy(steps = selected.plan.steps.map { it.copy(sets = 999) }))
        val changed = p.copy(sessions = p.sessions.map { if (it.id == selected.id) forged else it })
        assertEquals(PathPlacement.Code.INVALID_PROJECT, code(prepare(changed, f)))
    }
}
