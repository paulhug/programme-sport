package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Prescriptions and unresolved records cannot become training evidence through their sets. */
class EngineContributionAdmissionTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val at = now - 7 * 86_400_000L
    private val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
    private val empty = Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))
    private val recorded = Activity("recorded", "strength", at, "UTC",
        sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = at)),
        sets = listOf(SetResult("recorded-set", "pull", "pullup", Block.MAIN, 1, at,
            Load(LoadKind.BODYWEIGHT), reps = 8, rir = 2, techniqueOk = true)),
        planned = mapOf("pullup" to 1))

    private fun inadmissible(): List<Activity> =
        ActivityState.entries.filterNot { it in setOf(ActivityState.COMPLETED, ActivityState.PARTIAL) }
            .map { recorded.copy(state = it) } + listOf(
                recorded.copy(reviewState = ReviewState.TO_REVIEW),
                recorded.copy(conflicts = mapOf("reps" to listOf(8.0, 12.0))),
                recorded.copy(state = ActivityState.PARTIAL,
                    sources = listOf(Source(Origin.MEASURED, "Outdoor GPS", "outdoor:synthetic", at))))

    @Test fun intentionsAndUnresolvedSeriesCannotCreditTrainingOrChangeTheReplayedState() {
        for (activity in inadmissible()) {
            assertEquals(activity.toString(), Contribution(emptyMap(), emptyMap(), emptySet()),
                engine.contribution(activity))
            assertEquals(activity.toString(), engine.replay(empty),
                engine.replay(empty.copy(activities = listOf(activity))))
        }
    }

    @Test fun unresolvedCanonicalRecordsRemainReadableButDoNotCreditFatigueUntilReviewed() {
        for (activity in listOf(recorded.copy(reviewState = ReviewState.TO_REVIEW),
            recorded.copy(conflicts = mapOf("reps" to listOf(8.0, 12.0))))) {
            val head = Entry("head", activity.id, "activity", at, now, "UTC", Codec.json.encodeToString(activity))
            val snapshot = SportJournalSnapshot.fromCurrent(pack, listOf(head))
            assertEquals(listOf(activity), snapshot.input.activities)
            assertEquals(engine.replay(empty), engine.replay(empty.copy(activities = snapshot.input.activities)))
            assertTrue(QualityReview.build(pack, snapshot.input, "pull", now).events.isEmpty())
            assertEquals(activity, Codec.json.decodeFromString<Activity>(head.payload))
        }
        assertTrue(engine.contribution(recorded).fatigue.values.any { it > 0 })
        assertEquals(listOf(recorded), QualityReview.build(pack,
            empty.copy(activities = listOf(recorded)), "pull", now).events.map { it.activity })
    }

    @Test fun realPartialWorkStillContributesWithoutBecomingACompletedSession() {
        val partial = recorded.copy(state = ActivityState.PARTIAL)
        assertFalse(ActivityFacts.isCompleted(partial))
        assertTrue(ActivityFacts.isTrainingInput(partial))
        assertEquals(engine.contribution(recorded), engine.contribution(partial))
        assertTrue(engine.contribution(partial).fatigue.values.any { it > 0 })
        assertEquals(recorded.sets, partial.sets)
    }

    @Test fun unadmittedSeriesCannotUnlockHardWorkOrSkipInitialCalibration() {
        val hard = pack.templates.flatMap { it.steps }.first { it.exercise == "pullup" }.copy(hard = true)
        val missing = BatteryCauseCode.SPECIFIC_REFERENCE_MISSING
        for (activity in inadmissible()) {
            val input = empty.copy(activities = listOf(activity))
            assertTrue(activity.toString(), engine.stepSafetyCauses(hard, input, false).any { it.code == missing })
            assertEquals(activity.toString(), engine.recommend(empty), engine.recommend(input))
        }
        assertFalse(engine.stepSafetyCauses(hard, empty.copy(activities = listOf(recorded)), false)
            .any { it.code == missing })
    }
}
