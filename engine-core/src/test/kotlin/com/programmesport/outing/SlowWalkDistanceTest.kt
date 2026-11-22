package com.programmesport.outing

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Audit bêta : le service demande un point toutes les 2 s. Une marche ou une montée lente
 * (moins de 1,5 m/s) avance de moins de 3 m entre deux points : chaque point isolé ressemble
 * à de l'immobilité, mais la distance réellement parcourue doit s'accumuler.
 * Trajectoire synthétique, aucune donnée réelle.
 */
class SlowWalkDistanceTest {
    private val start = Instant.parse("2027-06-21T10:00:00Z")
    private val metresPerDegreeLat = 111_195.0

    private fun walk(kind: OutdoorKind, speedMps: Double, intervalS: Long, durationS: Long): RecordingSummary {
        val recorder = ActivityRecorder("synthetic-slow", kind)
        recorder.start(start)
        var t = 0L
        while (t <= durationS) {
            recorder.accept(45.0 + speedMps * t / metresPerDegreeLat, 6.0, start.plusSeconds(t), 5.0, 100.0)
            t += intervalS
        }
        return recorder.stop(start.plusSeconds(durationS))
    }

    @Test fun `replay and commentary read the same distance as the live recorder`() {
        val live = walk(OutdoorKind.HIKE, 3.0 / 3.6, 2, 600)
        val replay = ActivityRecorder(live.id, live.kind).also { it.restore(live.samples, RecorderPhase.STOPPED) }.summary()
        assertEquals(live.distanceM, replay.distanceM, 0.001)
        assertEquals(live.movingMs, replay.movingMs)
        val facts = requireNotNull(TraceCommentary.facts(live.samples, emptyList(), null))
        assertEquals(live.distanceM, facts.distanceM, 0.001)
    }

    @Test fun `a walker who stops then leaves again loses neither the stop nor the restart`() {
        val recorder = ActivityRecorder("synthetic-stop", OutdoorKind.WALK)
        recorder.start(start)
        var t = 0L; var position = 0.0
        fun fix() = recorder.accept(45.0 + position / metresPerDegreeLat, 6.0, start.plusSeconds(t), 5.0, 100.0)
        repeat(60) { fix(); t += 2; position += 2.5 }   // 150 m à 1,25 m/s
        repeat(60) { fix(); t += 2 }                     // 2 minutes à l'arrêt, sans dérive
        repeat(60) { fix(); t += 2; position += 2.5 }   // 150 m
        fix()
        val summary = recorder.stop(start.plusSeconds(t))
        assertEquals(300.0, summary.distanceM, 10.0)
        assertTrue("L'arrêt n'est pas du temps de mouvement", summary.movingMs in 230_000L..250_000L)
        assertTrue("Un arrêt n'est pas un trou de mesure", summary.samples.none { it.use == SampleUse.GAP })
    }

    @Test fun `a slow hike sampled every two seconds keeps its distance`() {
        // 3 km/h pendant 10 minutes = 500 m.
        val summary = walk(OutdoorKind.HIKE, 3.0 / 3.6, 2, 600)
        assertEquals(500.0, summary.distanceM, 25.0)
        assertTrue("La durée en mouvement suit la marche", summary.movingMs >= 540_000)
    }

    @Test fun `an ordinary walk sampled every two seconds keeps its distance`() {
        // 4,5 km/h pendant 10 minutes = 750 m.
        val summary = walk(OutdoorKind.WALK, 4.5 / 3.6, 2, 600)
        assertEquals(750.0, summary.distanceM, 25.0)
    }

    @Test fun `an easy run sampled every second keeps its distance`() {
        // 9 km/h (6:40/km) pendant 10 minutes = 1500 m, un point par seconde.
        val summary = walk(OutdoorKind.RUN, 9.0 / 3.6, 1, 600)
        assertEquals(1500.0, summary.distanceM, 40.0)
    }

    @Test fun `standing still with metre-scale drift still counts nothing`() {
        val recorder = ActivityRecorder("synthetic-still", OutdoorKind.WALK)
        recorder.start(start)
        // Dérive bornée de ±1 m autour d'un point fixe pendant 10 minutes.
        for (i in 0..300) {
            val drift = if (i % 2 == 0) 1.0 else -1.0
            recorder.accept(45.0 + drift / metresPerDegreeLat, 6.0, start.plusSeconds(i * 2L), 5.0, 100.0)
        }
        assertEquals(0.0, recorder.stop(start.plusSeconds(600)).distanceM, 0.0)
    }

    @Test fun `standing still indoors with poor accuracy counts nothing`() {
        // Recette S21+ : précision de 30 à 60 m en intérieur, dérive de ±8 m ; 18 m étaient comptés en 1 min 20.
        val recorder = ActivityRecorder("synthetic-still-indoor", OutdoorKind.WALK)
        recorder.start(start)
        for (i in 0..80) {
            val drift = listOf(8.0, -6.0, 4.0, -8.0, 6.0)[i % 5]
            recorder.accept(45.0 + drift / metresPerDegreeLat, 6.0, start.plusSeconds(i * 1L), 40.0, 100.0)
        }
        assertEquals(0.0, recorder.stop(start.plusSeconds(81)).distanceM, 0.0)
    }
}
