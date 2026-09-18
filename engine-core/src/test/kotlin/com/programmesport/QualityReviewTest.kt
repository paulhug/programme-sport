package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class QualityReviewTest {
    private val pack = ContentPack.load()
    private val now = 100 * 86400000L

    private fun input(a: List<Activity>) =
        Input(a, emptyList(), emptyList(), pack.equipment, Settings())

    private fun activity(id: String, at: Long = now - 86400000) =
        Activity(
            id,
            "run",
            at,
            "UTC",
            duration = 3600,
            rpe = 7.0,
            sources = listOf(Source(Origin.MANUAL, "test", at = at)),
        )

    @Test
    fun displayedIndicesReplayTheActualEngineAndNeverCountCopiesTwice() {
        val a = activity("a")
        val i = input(listOf(a))
        val r = QualityReview.build(pack, i, "run", now)
        assertEquals(
            Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
                .replay(i)
                .getValue("run"),
            r.state,
        )
        assertEquals(
            r,
            QualityReview.build(pack, input(listOf(a, a, activity("future", now + 1))), "run", now),
        )
        assertEquals(1, r.events.size)
        assertTrue(r.events.single().direct)
    }

    @Test
    fun noActivityIsRepresentedAsNoEvidenceRatherThanMeasuredRecovery() {
        val r = QualityReview.build(pack, input(emptyList()), "run", now)
        assertTrue(r.events.isEmpty())
        assertNull(r.state.directAt)
        assertTrue(r.exercises.isEmpty())
    }

    @Test
    fun plannedOrWarmupOnlyActivityCannotBecomeAWorkReference() {
        val work = pack.templates.flatMap { it.steps }.first { it.exercise == "squat" }
        val a =
            activity("warmup")
                .copy(
                    sport = "strength",
                    planned = mapOf("squat" to 2),
                    sets =
                        listOf(
                            SetResult(
                                "s",
                                work.id,
                                "squat",
                                Block.WARMUP,
                                1,
                                now - 1,
                                work.load,
                                reps = 4,
                            )
                        ),
                )
        for (q in pack.qualities) {
            val r = QualityReview.build(pack, input(listOf(a)), q.id, now)
            assertTrue(r.events.isEmpty())
            assertTrue(r.exercises.isEmpty())
        }
    }
}
