package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class EnduranceProgressTest {
    private val day = 86_400_000L
    private val now = 100 * day

    private fun activity(
        id: String,
        ago: Int,
        sport: String = "run",
        distanceM: Double? = 5_000.0,
        duration: Long? = 1_500,
        carriedKg: Double? = null,
        context: String = "normal",
    ) =
        Activity(
            id = id,
            sport = sport,
            at = now - ago * day,
            zone = "UTC",
            duration = duration,
            distanceM = distanceM,
            carriedKg = carriedKg,
            sources = listOf(Source(Origin.MANUAL, "test", at = now - ago * day)),
            context = context,
        )

    @Test fun plannedAndCancelledRunsNeverCountAsProgress() {
        val done=activity("done",3)
        val planned=activity("planned",1,duration=900).copy(state=ActivityState.PLANNED)
        val cancelled=activity("cancelled",2,duration=800).copy(state=ActivityState.CANCELLED)
        assertEquals(listOf("done"),EnduranceProgress.build(listOf(done,planned,cancelled),"run",now).rows.map {it.activity})
    }

    @Test
    fun runningReviewKeepsRawLatestHistoricalRecentAndComparableFactsSeparate() {
        val rows =
            listOf(
                activity("old-fast", 60, duration = 1_300),
                activity("a", 6, duration = 1_520),
                activity("b", 4, distanceM = 5_050.0, duration = 1_500),
                activity("c", 2, distanceM = 4_900.0, duration = 1_410),
            )
        val review = EnduranceProgress.build(rows, "run", now)

        assertEquals("c", review.latest!!.activity)
        assertEquals("old-fast", review.fastestHistorical!!.activity)
        assertEquals("c", review.fastestRecent!!.activity)
        assertEquals(listOf("a", "b", "c"), review.comparable!!.points.map { it.activity })
        assertTrue(review.comparable!!.paceChangeSecondsPerKm < 0)
        assertEquals(review, EnduranceProgress.build(rows.reversed(), "run", now))
    }

    @Test
    fun incompleteLatestRemainsVisibleAndCannotBeSkippedToInventACurrentTrend() {
        val history =
            listOf(
                activity("a", 6),
                activity("b", 4, duration = 1_490),
                activity("c", 2, duration = 1_480),
                activity("latest", 1, duration = null),
            )
        val review = EnduranceProgress.build(history, "run", now)

        assertEquals("latest", review.latest!!.activity)
        assertNull(review.latest!!.paceSecondsPerKm)
        assertNull(review.fastestHistorical)
        assertNull(review.fastestRecent)
        assertNull(review.comparable)
        assertNotNull(review.longest)
    }

    @Test
    fun ruckComparisonsRequireTheSameKnownCarriedLoadAndComparableDistance() {
        val rows =
            listOf(
                activity("twenty-a", 6, "ruck", 10_000.0, 4_200, 20.0),
                activity("different-load", 5, "ruck", 10_000.0, 3_000, 25.0),
                activity("unknown-load", 4, "ruck", 10_000.0, 2_900, null),
                activity("different-distance", 3, "ruck", 15_000.0, 4_000, 20.0),
                activity("twenty-b", 2, "ruck", 9_800.0, 4_100, 20.0),
                activity("twenty-c", 1, "ruck", 10_100.0, 4_000, 20.0),
            )
        val review = EnduranceProgress.build(rows, "ruck", now)

        assertEquals("twenty-c", review.latest!!.activity)
        assertEquals(
            listOf("twenty-a", "twenty-b", "twenty-c"),
            review.comparable!!.points.map { it.activity },
        )
        assertEquals("twenty-c", review.fastestHistorical!!.activity)
        assertEquals("different-distance", review.longest!!.activity)
    }

    @Test
    fun unknownLatestRuckLoadAndModifiedContextsBlockComparison() {
        val base =
            listOf(
                activity("a", 6, "ruck", carriedKg = 20.0),
                activity("b", 4, "ruck", carriedKg = 20.0),
                activity("c", 2, "ruck", carriedKg = 20.0),
            )
        assertNull(
            EnduranceProgress.build(
                    base + activity("unknown", 1, "ruck", carriedKg = null),
                    "ruck",
                    now,
                )
                .comparable
        )
        assertNull(
            EnduranceProgress.build(
                    base + activity("pain", 1, "ruck", carriedKg = 20.0, context = "pain"),
                    "ruck",
                    now,
                )
                .comparable
        )
    }

    @Test
    fun futureOtherSportsAndDuplicateIdsDoNotChangeTheReview() {
        val rows =
            listOf(
                activity("run", 2),
                activity("run", 2),
                activity("future", -1, duration = 1),
                activity("bike", 1, sport = "bike", duration = 1),
            )
        val review = EnduranceProgress.build(rows, "run", now)

        assertEquals(listOf("run"), review.rows.map { it.activity })
        assertEquals("run", review.latest!!.activity)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unsupportedSportsCannotBePresentedAsRunningOrRuckProgress() {
        EnduranceProgress.build(emptyList(), "bike", now)
    }

    @Test
    fun knownDistanceRemainsAValidDistanceRecordWhenDurationIsUnknown() {
        val review = EnduranceProgress.build(
            listOf(activity("complete", 2), activity("distance-only", 1, distanceM = 15_000.0, duration = null)),
            "run", now,
        )
        assertEquals("distance-only", review.longest!!.activity)
        assertNull(review.longest!!.paceSecondsPerKm)
        assertNull(review.comparable)
    }

    @Test
    fun comparisonIncludesFivePercentBoundariesButNotOtherContexts() {
        val review = EnduranceProgress.build(
            listOf(
                activity("lower", 7, distanceM = 4_750.0),
                activity("upper", 6, distanceM = 5_250.0),
                activity("outside", 5, distanceM = 5_251.0, duration = 900),
                activity("test", 4, context = "test", duration = 800),
                activity("pain", 3, context = "pain", duration = 700),
                activity("latest", 1),
            ), "run", now,
        )
        assertEquals(listOf("lower", "upper", "latest"), review.comparable!!.points.map { it.activity })
    }

    @Test
    fun recentWindowIncludesDayTwentyEightAndRetainsOnlyFiveTrendPoints() {
        val review = EnduranceProgress.build(
            listOf(activity("old", 29, duration = 900), activity("boundary", 28, duration = 1_000)) +
                (1..6).map { activity("recent-$it", 7 - it) },
            "run", now,
        )
        assertEquals("old", review.fastestHistorical!!.activity)
        assertEquals("boundary", review.fastestRecent!!.activity)
        assertEquals((2..6).map { "recent-$it" }, review.comparable!!.points.map { it.activity })
        val stale = EnduranceProgress.build(listOf(activity("stale", 29)), "run", now)
        assertNotNull(stale.fastestHistorical)
        assertNull(stale.fastestRecent)
        assertNull(stale.comparable)
    }

    @Test
    fun invalidFactsNeverProduceAnAllureOrInventedCarriedLoad() {
        for (distance in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val review = EnduranceProgress.build(listOf(activity("invalid", 1, distanceM = distance)), "run", now)
            assertNull(review.latest!!.distanceM)
            assertNull(review.latest!!.paceSecondsPerKm)
        }
        for (load in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val review = EnduranceProgress.build(listOf(activity("ruck", 1, "ruck", carriedKg = load)), "ruck", now)
            assertNull(review.latest!!.carriedKg)
            assertNull(review.fastestHistorical)
        }
        assertNull(EnduranceProgress.build(listOf(activity("zero", 1, duration = 0)), "run", now).latest!!.paceSecondsPerKm)
        assertNull(EnduranceProgress.build(emptyList(), "run", now).latest)
    }
}
