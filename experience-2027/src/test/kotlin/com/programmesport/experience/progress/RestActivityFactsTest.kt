package com.programmesport.experience.progress

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Origin
import com.programmesport.ReviewState
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.experience.health.SleepNightInput
import com.programmesport.experience.training.TrainingDemo
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * « Repos et activité » (PROGRESS-2027 §8) : deux lectures distinctes, un calendrier commun,
 * aucune causalité. Une nuit multi-sources compte une seule fois ; une durée absente n'est jamais
 * zéro ; une séance à relire est exclue du volume et dite ; les lacunes de sommeil sont dites.
 */
class RestActivityFactsTest {
    private val dayMs = 86_400_000L
    private val zone: ZoneId = TrainingDemo.zone
    private val now = TrainingDemo.START
    private val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

    private fun act(id: String, daysAgo: Long, seconds: Long?, state: ActivityState = ActivityState.COMPLETED,
                    review: ReviewState = ReviewState.VERIFIED) =
        Activity(id, "run", now - daysAgo * dayMs, zone.id, duration = seconds, distanceM = 5000.0,
            sources = listOf(Source(Origin.MANUAL, "Démonstration", at = now)), state = state, reviewState = review,
            sets = emptyList())

    /** Nuit du jour J−1 → J : couche à 23 h, se lève à 7 h ; durée fournie en secondes par la source. */
    private fun night(id: String, wakeDay: LocalDate, providedMinutes: Long? = 450, sources: Int = 1) =
        SleepNightInput(id, wakeDay.minusDays(1).atTime(23, 0).atZone(zone).toInstant(),
            wakeDay.atTime(7, 0).atZone(zone).toInstant(), null,
            providedSeconds = providedMinutes?.let { BigDecimal(it * 60) },
            providedSourceFr = if (providedMinutes != null) "Montre · Health Connect" else null,
            sourcesFr = (1..sources).map { if (it == 1) "Montre · Health Connect" else "Téléphone · Health Connect" },
            observations = sources)

    @Test fun twoProducersOfOneNightCountOnceAndPeriodsStayHonest() {
        val nights = listOf(
            night("n1", today, sources = 2),            // même nuit vue par deux sources
            night("n2", today.minusDays(1), sources = 1),
            night("n3", today.minusDays(40)),           // hors période 4 semaines
        )
        val read = RestActivityFacts.of(emptyList(), nights, ProgressPeriod.WEEKS4, today, zone, now)
        assertEquals(2, read.rest.nightsCount)
        assertEquals(1, read.rest.multiSourceNights)
        assertTrue(read.notesFr.any { it.contains("vue par plusieurs sources : comptée une seule fois") })
        assertEquals(2, read.rest.recordedNightsDays)
        assertEquals(2, read.rest.providedNights)
        assertEquals(setOf("n1", "n2"), read.rest.nights.map { it.id }.toSet())
        assertEquals(2, read.rest.nights.single { it.id == "n1" }.sourcesFr.size)
        assertEquals(0, read.activity.completedCount)
        assertTrue(read.activity.recordedSeconds == 0L)
        assertTrue(read.notesFr.any { it.startsWith("Aucune nuit") }.not()) // des nuits existent
    }

    @Test fun noNightAtAllSaysItAndSportStaysComplete() {
        val activities = listOf(act("a1", 1, 1800), act("a2", 3, null))
        val read = RestActivityFacts.of(activities, emptyList(), ProgressPeriod.WEEKS4, today, zone, now)
        assertEquals(0, read.rest.nightsCount)
        assertTrue(read.notesFr.any { it.startsWith("Aucune nuit reçue") })
        assertEquals(2, read.activity.completedCount)
        assertEquals(1800L, read.activity.recordedSeconds)
        assertEquals(1, read.activity.unknownDurationCount)
        assertTrue(read.notesFr.any { it.contains("sans durée renseignée : jamais comptée zéro") })
        assertEquals(1800L, read.activity.knownRecordedSeconds)
        val unknown = RestActivityFacts.of(listOf(act("unknown", 1, null)), emptyList(), ProgressPeriod.WEEKS4, today, zone, now)
        assertNull(unknown.activity.knownRecordedSeconds)
        assertEquals(1, unknown.activity.unknownDurationCount)
        val measuredZero = RestActivityFacts.of(listOf(act("zero", 1, 0)), emptyList(), ProgressPeriod.WEEKS4, today, zone, now)
        assertEquals(0L, measuredZero.activity.knownRecordedSeconds)
        val unread = RestActivityFacts.of(activities, emptyList(), ProgressPeriod.WEEKS4, today, zone, now, nightsComplete = false)
        assertFalse(unread.notesFr.any { it.startsWith("Aucune nuit reçue") })
    }

    @Test fun reviewExcludedFromVolumeAndGapsAreSaid() {
        val activities = listOf(
            act("ok1", 2, 1500), act("ok2", 9, 1200),
            act("rev", 4, 3600, review = ReviewState.TO_REVIEW),
        )
        val nights = listOf(night("n0", today.minusDays(1)), night("n9", today.minusDays(10)))
        val read = RestActivityFacts.of(activities, nights, ProgressPeriod.WEEKS4, today, zone, now)
        assertEquals(2, read.activity.completedCount)
        assertEquals(2700L, read.activity.recordedSeconds)
        assertEquals(1, read.activity.reviewCount)
        assertTrue(read.notesFr.any { it.contains("à relire · exclue") })
        // Neuf jours sans nuit reçue entre les deux réveils : une lacune dite, jamais une pente.
        assertEquals(1, read.rest.gaps.size)
        assertEquals(8, read.rest.gaps.single().days)
        // La fenêtre et la durée fournie restent deux dimensions distinctes.
        val latest = read.rest.latest!!
        assertEquals(8 * 3600, latest.windowSeconds)
        assertEquals(450 * 60L, latest.providedSeconds)
    }

    @Test fun weeklyVolumeSumsKnownDurationsOnlyAndCalendarCarriesBothSides() {
        val activities = listOf(
            act("w1a", 1, 1200), act("w1b", 1, 900),   // deux séances le même jour
            act("w2", 6, 2400),
        )
        val nights = listOf(night("n1", today), night("n2", today.minusDays(1)))
        val read = RestActivityFacts.of(activities, nights, ProgressPeriod.WEEKS4, today, zone, now)
        val thisWeek = read.activity.weeks.last()
        assertEquals(2100L, thisWeek.recordedSeconds)
        assertEquals(2, thisWeek.activities)
        assertEquals(2, read.activity.activeDays)
        val both = read.days.first { it.day == today.minusDays(1) }
        assertTrue(both.active && both.night)
        val onlyNight = read.days.first { it.day == today }
        assertTrue(!onlyNight.active && onlyNight.night)
        // La méthode annonce ce que « volume enregistré » signifie, sans score physiologique.
        assertTrue(read.methodFr.contains("somme des durées connues"))
    }
}
