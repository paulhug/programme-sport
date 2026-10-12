package com.programmesport.experience.progress

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Origin
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.experience.training.TrainingDemo
import java.time.DayOfWeek
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Régularité dessinée (Progrès 2027) : jours actifs datés et lisibles, jours vides jamais présentés comme repos. */
class ProgressRhythmTest {
    private val day = 86_400_000L
    private val now = TrainingDemo.START
    private val zone = TrainingDemo.zone
    private fun act(id: String, sport: String, daysAgo: Int, km: Double? = null, seconds: Long? = null, sets: Boolean = false, state: ActivityState = ActivityState.COMPLETED) =
        Activity(id, sport, now - daysAgo * day, "Europe/Paris", duration = seconds, distanceM = km?.let { it * 1000 },
            sources = listOf(Source(Origin.MANUAL, "Démonstration", at = now)), state = state,
            sets = if (sets) listOf(SetResult("$id-1", "m1", "bench", Block.MAIN, 1, now - daysAgo * day, Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), reps = 8)) else emptyList())
    private fun inputs(a: List<Activity>, period: ProgressPeriod) =
        ProgressInputs(a, emptyList(), TrainingDemo.pack.tests, emptyList(), emptyMap(), TrainingDemo.exercises, period, Instant.ofEpochMilli(now), zone)

    @Test fun activeDaysAreDatedColouredByNatureAndReadable() {
        val list = listOf(act("r1", "run", 2, 5.0, 1560), act("b1", "strength", 2, sets = true, seconds = 2760), act("m1", "mobility", 9, seconds = 900),
            act("p1", "run", 1, state = ActivityState.PLANNED), act("r0", "run", 200, 5.0, 1700))
        val r = ProgressRhythm.of(inputs(list, ProgressPeriod.WEEKS4))!!
        // 4 semaines → 4 à 5 colonnes commençant un lundi, jamais de case dans le futur.
        assertTrue(r.weeks.size in 4..5)
        assertTrue(r.weeks.all { it.monday.dayOfWeek == DayOfWeek.MONDAY && it.days.size == 7 })
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        assertTrue(r.weeks.flatMap { it.days }.none { it.shown && it.date.isAfter(today) })
        // Deux activités le même jour : deux natures, deux lignes lisibles ; la séance prévue n'est pas comptée ; l'ancienne est hors période.
        val twoAgo = r.activeDays.single { it.count == 2 }
        assertEquals(listOf(RhythmKind.ENDURANCE, RhythmKind.STRENGTH), twoAgo.kinds)
        assertTrue(twoAgo.itemsFr.toString(), twoAgo.itemsFr.contains("Course · 5 km · 26 min"))
        assertEquals(2, r.activeDays.size)
        assertTrue(r.summaryFr, r.summaryFr.startsWith("2 jours actifs sur 28"))
        assertEquals(listOf(RhythmKind.ENDURANCE, RhythmKind.STRENGTH, RhythmKind.MOBILITY), r.legend)
        // Un jour vide n'est jamais un repos inventé.
        assertTrue(r.descriptionFr.contains("Un jour sans activité enregistrée reste vide"))
        assertNull(r.scopeFr)
    }

    @Test fun longHistoriesShowTheLastYearAndSaySo() {
        val list = (0..700 step 9).map { act("r$it", "run", it, 5.0, 1600) }
        val all = ProgressRhythm.of(inputs(list, ProgressPeriod.ALL))!!
        assertEquals(ProgressRhythm.MAX_WEEKS, all.weeks.size)
        assertEquals("Les 53 dernières semaines de la période.", all.scopeFr)
        // Le mois est écrit une fois, à la première semaine qui l'ouvre.
        assertTrue(all.weeks.count { it.monthFr != null } in 12..14)
        assertNull(ProgressRhythm.of(inputs(emptyList(), ProgressPeriod.ALL)))
        assertTrue(ProgressUniverse.home(inputs(list, ProgressPeriod.YEAR)).rhythm != null)
    }
}
