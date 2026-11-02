package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.experience.timeline.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AmbitionPathTimelineTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 11, 2)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun decision(day: LocalDate): AmbitionPathDecisionScene {
        val at = day.atStartOfDay(zone).toInstant().toEpochMilli()
        return AmbitionPathFeedScenes.decisions("goal", "SYNTHETIC · ambition", listOf(AmbitionPathDecisionFact("canonical-goal-event", at,
            HeldPathDecision("decision", "proposal", PathDecision.ADOPT, at, "facts", "a".repeat(64), "SYNTHETIC · décision"))), zone).single()
    }

    @Test fun anOldCanonicalAdoptionAloneIsNavigableWithoutInventingAnySportOrHealthFact() {
        val old = decision(today.minusYears(4))
        val input = TimelineInput(emptyList(), nowAt = now, zone = zone)
        val scene = AmbitionPathTimeline.scene(input, TimeScale.DAYS, listOf(old))
        assertTrue("La décision canonique ancienne doit rester sélectionnable dans le Fil.", scene.bucketOf(old.day) >= 0)
        assertTrue(scene.buckets.all { it.events.isEmpty() && it.doneTotalSeconds == 0L && it.intendedTotalSeconds == 0L })
        assertEquals(LifeTimeline.scene(input, TimeScale.DAYS).summary, scene.summary)
        assertNull(scene.healthOrigin); assertNull(scene.sportSince)
    }

    @Test fun documentaryOriginKeepsSportingTotalsAndTheActualHealthOriginExactlyUnchanged() {
        val input = TimelineInput(listOf(Activity("SYNTHETIC-walk", "walk", now - 86_400_000L, "UTC", duration = 600,
            distanceM = 700.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · déclaré", at = now - 86_400_000L)))),
            nowAt = now, zone = zone, healthOrigin = today.minusYears(2))
        val base = LifeTimeline.scene(input, TimeScale.MONTHS)
        val scene = AmbitionPathTimeline.scene(input, TimeScale.MONTHS, listOf(decision(today.minusYears(4))))
        assertEquals(base.summary, scene.summary)
        assertEquals(base.healthOrigin, scene.healthOrigin); assertEquals(base.sportSince, scene.sportSince)
        assertEquals(base.buckets.flatMap { it.events }, scene.buckets.flatMap { it.events })
        assertEquals(base.buckets.sumOf { it.doneTotalSeconds }, scene.buckets.sumOf { it.doneTotalSeconds })
        assertEquals(base.buckets.sumOf { it.unknownDuration }, scene.buckets.sumOf { it.unknownDuration })
        val days = AmbitionPathTimeline.scene(input, TimeScale.DAYS, listOf(decision(today.minusYears(4))))
        fun bucket(day: LocalDate) = days.buckets[days.bucketOf(day)]
        assertFalse("Un jour documentaire avant l’archive n’est pas attribué à la Santé.", days.beforeSportJournal(bucket(today.minusYears(4))))
        assertFalse(days.beforeSportJournal(bucket(requireNotNull(input.healthOrigin).minusDays(1))))
        assertTrue(days.beforeSportJournal(bucket(requireNotNull(input.healthOrigin))))
        assertTrue(days.beforeSportJournal(bucket(requireNotNull(days.sportSince).minusDays(1))))
        assertFalse(days.beforeSportJournal(bucket(requireNotNull(days.sportSince))))
    }

    @Test fun futureOrInconsistentDatesDoNotExtendThePastOrFuture() {
        val input = TimelineInput(emptyList(), nowAt = now, zone = zone)
        val base = LifeTimeline.scene(input, TimeScale.DAYS)
        val forgedDay = decision(today).copy(day = today.minusYears(20))
        val scene = AmbitionPathTimeline.scene(input, TimeScale.DAYS, listOf(decision(today.plusYears(2)), forgedDay))
        assertEquals(base, scene)
        assertEquals(base, LifeTimeline.scene(input, TimeScale.DAYS, documentaryOrigin = LocalDate.MIN))
        assertEquals(base, LifeTimeline.scene(input, TimeScale.DAYS, documentaryOrigin = today.plusYears(2)))
    }
}
