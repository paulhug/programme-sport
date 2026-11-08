package com.programmesport.physiology

import com.programmesport.ActivityState
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Robustesse (PROMPT-GLM-3 §5) : trois ans de journal synthétique, cas limites,
 * déterminisme. Les seuils de durée sont mesurés sur le banc JVM (pas un
 * téléphone) et consignés dans ETAT.md ; le moteur lui-même reste pur et sans
 * horloge — la mesure du temps vit dans ce test, jamais dans le moteur.
 */
class RobustnessTest {
    private val day = LocalDate.of(2026, 11, 7)

    /** Trois ans de journal : séances lun/mar/jeu/ven, santé et pas quotidiens,
     *  quelques siestes et doublons de sources pour la variété. */
    private fun threeYears(): PhysiologyInputs {
        val days = 3L * 365
        val sessions = (1..days).mapNotNull { i ->
            val d = day.minusDays(i)
            if (d.dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
                SessionLogInput("s-$d", d, 3600, 6.0)
            } else null
        }
        val nights = (0..days).flatMap { i ->
            val d = day.minusDays(i)
            val main = SleepNightInput(d, 7L * 3600 + 30 * 60)
            // Un doublon de source un jour sur dix, une sieste un jour sur vingt.
            val duplicate = if (i % 10 == 0L) listOf(SleepNightInput(d, 7L * 3600 + 20 * 60)) else emptyList()
            val nap = if (i % 20 == 0L) listOf(SleepNightInput(d, 45 * 60)) else emptyList()
            listOf(main) + duplicate + nap
        }
        val rhr = (0..days).map { RestingHrInput(day.minusDays(it), 54.0, 6) }
        val hrv = (0..days).map { HrvInput(day.minusDays(it), 48.0, 6) }
        val steps = (0..days).map { StepsInput(day.minusDays(it), 9000.0) }
        return PhysiologyInputs(sessions, nights, rhr, hrv, steps)
    }

    @Test(timeout = 2000)
    fun threeYearsFullDayStaysFast() {
        val inputs = threeYears()
        val start = System.nanoTime()
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("SONDE trois ans : évaluation complète en $elapsedMs ms")
        // Le résultat reste juste : tout est publié, rien ne plante.
        assertTrue(evaluation.balance.chronic != null)
        assertEquals(RecoveryLabel.NORMAL, evaluation.fusion.state)
        assertTrue(evaluation.fusion.contributions.size == 4)
        assertTrue(elapsedMs < 1500) // marge large ; le mesuré va dans ETAT.md
    }

    @Test(timeout = 120000)
    fun threeYearsCalibrationReplayCompletes() {
        val inputs = threeYears()
        val start = System.nanoTime()
        val report = Calibration.report(inputs, day)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("SONDE trois ans : calibration complète en $elapsedMs ms")
        assertTrue(report.daysEvaluated > 300)
        assertTrue(report.adjustmentReason.isNotEmpty())
    }

    @Test
    fun emptyJournalNeverCrashesAndSaysNothing() {
        val evaluation = PhysiologyTwin.evaluate(PhysiologyInputs(), PhysiologyMoment(day))
        assertEquals(RecoveryLabel.UNKNOWN, evaluation.fusion.state)
        assertEquals(ConfidenceLevel.INSUFFICIENT, evaluation.confidence.level)
        val proposition = SessionProposition.propose(evaluation, PlannedSession(day, 60, 5.0), listOf(PlannedSession(day, 60, 5.0)), null)
        assertEquals(PropositionOption.NONE, proposition.option)
    }

    @Test
    fun singleSessionIsHonestEverywhere() {
        val inputs = PhysiologyInputs(sessions = listOf(SessionLogInput("s", day.minusDays(1), 3600, 6.0)))
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        // Un seul signal connu (la charge, sans équilibre relatif) : tout reste inconnu.
        assertEquals(RecoveryLabel.UNKNOWN, evaluation.fusion.state)
        assertTrue(evaluation.balance.acute != null)
        assertTrue(evaluation.missing.any { it.contains("séance à charge connue") })
    }

    @Test
    fun sixMonthsOfSilenceLeavesRecoveryReadableAndSaysTheGap() {
        // Séances il y a six mois, santé présente : la charge est inconnue (trop
        // vieille), les signaux du matin se lisent, le trou est nommé.
        val old = (150..183L).map { i ->
            val d = day.minusDays(i)
            if (d.dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)) SessionLogInput("s-$d", d, 3600, 6.0) else null
        }.filterNotNull()
        val health = (0..55L).map { i ->
            val d = day.minusDays(i)
            Triple(SleepNightInput(d, 7L * 3600 + 30 * 60), RestingHrInput(d, 54.0, 6), HrvInput(d, 48.0, 6))
        }
        val inputs = PhysiologyInputs(
            sessions = old,
            nights = health.map { it.first },
            restingHeartRates = health.map { it.second },
            hrv = health.map { it.third },
        )
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(RecoveryLabel.NORMAL, evaluation.fusion.state)
        assertTrue(evaluation.balance.chronic == null)
        assertTrue(evaluation.balance.missing.any { it.contains("Pas de séance réalisée depuis") })
    }

    @Test
    fun returningDataAreHonestAtTheComeback() {
        // Après trois mois de silence, la santé revient : au 10ᵉ jour les références
        // sont trop courtes (tout est dit inconnu), au 30ᵉ elles se lisent.
        val base = PhysiologyInputs(
            nights = (0..10L).map { SleepNightInput(day.minusDays(it), 7L * 3600 + 30 * 60) },
            restingHeartRates = (0..10L).map { RestingHrInput(day.minusDays(it), 54.0, 6) },
            hrv = (0..10L).map { HrvInput(day.minusDays(it), 48.0, 6) },
        )
        val early = PhysiologyTwin.evaluate(base, PhysiologyMoment(day))
        assertEquals(RecoveryLabel.UNKNOWN, early.recovery.state)
        assertTrue(early.missing.any { it.contains("pas assez d'historique") })

        val full = PhysiologyInputs(
            nights = (0..30L).map { SleepNightInput(day.minusDays(it), 7L * 3600 + 30 * 60) },
            restingHeartRates = (0..30L).map { RestingHrInput(day.minusDays(it), 54.0, 6) },
            hrv = (0..30L).map { HrvInput(day.minusDays(it), 48.0, 6) },
        )
        val later = PhysiologyTwin.evaluate(full, PhysiologyMoment(day))
        assertEquals(RecoveryLabel.NORMAL, later.recovery.state)
    }

    @Test
    fun sameInputsAlwaysGiveSameResult() {
        val inputs = threeYears()
        val a = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        val b = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        val c = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        assertEquals(a, b)
        assertEquals(b, c)
        val calibrationA = Calibration.report(inputs, day)
        val calibrationB = Calibration.report(inputs, day)
        assertEquals(calibrationA, calibrationB)
    }

    @Test
    fun aberrantSessionsDoNotBreakAnything() {
        val inputs = PhysiologyInputs(
            sessions = listOf(
                SessionLogInput("ok", day.minusDays(1), 3600, 6.0),
                SessionLogInput("zero-duration", day.minusDays(2), 0, 6.0),
                SessionLogInput("huge", day.minusDays(3), 100L * 3600, 10.0),
                SessionLogInput("no-rpe", day.minusDays(4), 3600, null),
                SessionLogInput("abandoned", day.minusDays(5), 3600, 7.0, status = ActivityState.ABANDONED),
            ),
            nights = listOf(SleepNightInput(day, 30L * 3600)), // hors bornes
            restingHeartRates = listOf(RestingHrInput(day, 250.0, 6), RestingHrInput(day, 54.0, 6)),
            hrv = listOf(HrvInput(day, 48.0, 6)),
        )
        val evaluation = PhysiologyTwin.evaluate(inputs, PhysiologyMoment(day))
        assertTrue(evaluation.loads.isNotEmpty())
        assertTrue(evaluation.signals.signal(BodySignalKind.SLEEP).position == ZonePosition.UNKNOWN)
    }
}
