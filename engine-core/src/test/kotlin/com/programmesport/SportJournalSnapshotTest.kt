package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SportJournalSnapshotTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun entry(kind: String, entity: String, payload: String, revision: Int = 1,
        deleted: Boolean = false, supersedes: String? = null) =
        Entry("$kind-$entity-$revision", entity, kind, now, now + revision, "UTC", payload, supersedes, deleted)
    private fun battery(status: AssessmentBattery.Status = AssessmentBattery.Status.PLANNED) =
        AssessmentBattery("battery", "SYNTHETIC", listOf(BatteryItem("one", "pullup_max", 1)), status, now)
    private fun result(value: Double = 5.0) = TestResult("measure", "pullup_max", value, now, true, true)
    private fun batteryHead(status: AssessmentBattery.Status = AssessmentBattery.Status.PLANNED) =
        entry("assessment_battery", "battery", Codec.json.encodeToString(battery(status)))
    private fun linkHead(testId: String = "measure") = entry("battery_result_link", "battery:one",
        Codec.json.encodeToString(BatteryResultLink("battery", "one", testId, now)))

    @Test fun canonicalCorrectionChangesTheReviewWithoutDuplicatingTheMeasure() {
        val original = entry("test", "measure", Codec.json.encodeToString(result()))
        val corrected = entry("test", "measure", Codec.json.encodeToString(result(8.0)), 2, supersedes = original.id)
        val history = listOf(batteryHead(), linkHead(), original, corrected)
        assertEquals(emptyList<String>(), Journal.validate(history))
        val snapshot = SportJournalSnapshot.fromCurrent(pack, Journal.visible(history))
        assertEquals(1, snapshot.tests.size)
        assertEquals(8.0, snapshot.resultsFor("battery").single().result.value, 0.0)
        val report = AssessmentBatteryEngine.build(pack, snapshot.input, snapshot.tests, snapshot.batteries.single(), snapshot.resultsFor("battery"), now)
        assertFalse(report.reviews.single().missing)
    }

    @Test fun deletedCanonicalResultStaysMissingAndCompletedBatteryBecomesPartial() {
        val removed = entry("test", "measure", "null", 2, deleted = true)
        val heads = listOf(batteryHead(AssessmentBattery.Status.COMPLETED), linkHead(), removed)
        val snapshot = SportJournalSnapshot.fromCurrent(pack, heads)
        assertTrue(snapshot.tests.isEmpty())
        assertTrue(snapshot.resultsFor("battery").isEmpty())
        assertEquals(AssessmentBattery.Status.PARTIAL, snapshot.batteries.single().status)
        assertEquals("measure", snapshot.missingResultLinks.single().testId)
        assertTrue(snapshot.revision.contains(removed.id))
        val report = AssessmentBatteryEngine.build(pack, snapshot.input, snapshot.tests, snapshot.batteries.single(), emptyList(), now)
        assertTrue(report.reviews.single().missing)
        assertNull(report.reviews.single().targetDelta)
    }

    @Test fun danglingReferenceIsRejectedButAnExplicitTestTombstoneIsReadable() {
        assertFalse(SportJournalValidation.referenceIssues(listOf(batteryHead(), linkHead())).isEmpty())
        assertTrue(SportJournalValidation.referenceIssues(listOf(batteryHead(), linkHead(), entry("test", "measure", "null", deleted = true))).isEmpty())
    }

    @Test fun existingSettingsRemainReadableAndClubPlanningNeverCreatesAnActivity() {
        val settings = Codec.json.decodeFromString<Settings>("{}")
        assertNull(settings.timeZoneId)
        val course = SportEngagement("club", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = 1, startMinute = 1080, minutes = 60, zoneId = "Europe/Paris")
        val snapshot = SportJournalSnapshot.fromCurrent(pack, listOf(entry("sport_engagement", "club", Codec.json.encodeToString(course))))
        assertTrue(snapshot.input.activities.isEmpty())
        assertTrue(snapshot.tests.isEmpty())
        assertNotNull(snapshot.overview(pack, now).planning)
        assertTrue(SportJournalValidation.engagement(course))
        assertFalse(SportJournalValidation.engagement(course.copy(zoneId = "Unknown/Zone")))
    }

    @Test fun revisedActivityContributesOnceAndAnIncompleteActivityDoesNotBecomeEvidence() {
        val original = Activity("activity", "run", now - 1000, "UTC", duration = 3600, activeDuration = 1800,
            effortContinuity = EffortContinuity.CONTINUOUS, rpe = 4.0,
            sources = listOf(Source(Origin.MEASURED, "SYNTHETIC GPS", "fixture:run", now - 1000)))
        val corrected = original.copy(activeDuration = 1200)
        val first = entry("activity", original.id, Codec.json.encodeToString(original))
        val second = entry("activity", original.id, Codec.json.encodeToString(corrected), 2, supersedes = first.id)
        val snapshot = SportJournalSnapshot.fromCurrent(pack, Journal.visible(listOf(first, second)))
        assertEquals(listOf(corrected), snapshot.input.activities)
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        assertEquals(engine.contribution(corrected), engine.contribution(snapshot.input.activities.single()))
        assertTrue(engine.contribution(corrected.copy(state = ActivityState.PARTIAL, sources = listOf(Source(Origin.MEASURED, "Outdoor GPS", "outdoor:synthetic", now)))).stimulus.isEmpty())
        assertTrue(engine.contribution(corrected.copy(reviewState = ReviewState.TO_REVIEW)).stimulus.isEmpty())
        val removed = entry("activity", original.id, "null", 3, true, second.id)
        assertTrue(SportJournalSnapshot.fromCurrent(pack, listOf(removed)).input.activities.isEmpty())
    }

    @Test fun longDistanceCalibrationUsesActiveDurationAndHandlesAnOldArchive() {
        val active = Activity("ride", "bike", now - 1000, "UTC", duration = 7200, activeDuration = 1800,
            effortContinuity = EffortContinuity.CONTINUOUS,
            sources = listOf(Source(Origin.MEASURED, "SYNTHETIC GPS", "fixture:bike", now - 1000)))
        val base = SportJournalSnapshot.fromCurrent(pack, emptyList()).input
        val current = LongDistanceCalibration.calibrate(pack, base.copy(activities = listOf(active)), now).calibrations.first { it.discipline == "bike" }
        assertEquals(1800L, current.recentExposureSeconds)
        val old = LongDistanceCalibration.calibrate(pack, base.copy(activities = listOf(active.copy(at = now - 100L * 86_400_000))), now)
        assertEquals(100, old.calibrations.first { it.discipline == "bike" }.weeklyVolumePercent)
        val uncertain = LongDistanceCalibration.calibrate(pack, base.copy(activities = listOf(active.copy(state = ActivityState.PARTIAL))), now)
        assertEquals(0, uncertain.calibrations.first { it.discipline == "bike" }.exposures)
    }
}
