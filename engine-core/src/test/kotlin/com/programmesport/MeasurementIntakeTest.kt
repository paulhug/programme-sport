package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * La couche qui protège le journal d'une valeur lue ailleurs — par un modèle, un fichier, un
 * appareil. Elle est écrite avant la vision, parce qu'elle n'en dépend pas : une valeur est
 * plausible ou non, et dans tous les cas elle n'est pas un fait tant que personne ne l'a
 * confirmée.
 */
class MeasurementIntakeTest {

    private val now = 1_764_000_000_000L
    private fun candidate(
        metric: String = "weight", value: Double = 78.4, unit: String = "kg",
        at: Long = now - 3600_000L, source: String = "Boditrax", confidence: Double? = null,
    ) = MeasurementCandidate(metric, value, unit, at, source, confidence)

    // ------------------------------------------------------------------------------------
    // La règle qui ne se négocie pas
    // ------------------------------------------------------------------------------------

    @Test fun `nothing is stored without an explicit confirmation`() {
        val proposal = MeasurementIntake.examine(candidate())
        assertTrue(proposal.plausible)
        assertNull("une lecture automatique n'entre jamais seule au journal",
            MeasurementIntake.accept(proposal, confirmedByUser = false, id = "m", zone = "Europe/Paris"))
        assertNotNull(
            MeasurementIntake.accept(proposal, confirmedByUser = true, id = "m", zone = "Europe/Paris"))
    }

    @Test fun `a confirmed automatic reading stays an estimate, never a measurement`() {
        // Une donnée inconnue ne devient jamais une mesure connue, même confirmée : ce qui est
        // confirmé, c'est la valeur, pas la qualité de sa lecture.
        val accepted = MeasurementIntake.accept(
            MeasurementIntake.examine(candidate()), true, "m", "Europe/Paris")!!
        assertEquals(Origin.ESTIMATED, accepted.source.origin)
        assertTrue(accepted.source.name.contains("Boditrax"))
        assertTrue(accepted.source.name.contains("confirmée"))
    }

    @Test fun `a manual entry is not disguised as an automatic reading`() {
        val accepted = MeasurementIntake.accept(
            MeasurementIntake.examine(candidate(source = "saisie manuelle")),
            true, "m", "Europe/Paris", automatic = false)!!
        assertEquals(Origin.MANUAL, accepted.source.origin)
        assertFalse(accepted.source.name.contains("lecture automatique"))
    }

    @Test fun `a doubt survives into the stored context, it is not swallowed on confirmation`() {
        val accepted = MeasurementIntake.accept(
            MeasurementIntake.examine(candidate(value = 480.0)), true, "m", "Europe/Paris")!!
        assertTrue(accepted.context.orEmpty().contains("bornes physiologiques"))
    }

    // ------------------------------------------------------------------------------------
    // Les doutes, un par un
    // ------------------------------------------------------------------------------------

    @Test fun `an implausible value is flagged and never corrected`() {
        val proposal = MeasurementIntake.examine(candidate(value = 480.0))
        assertTrue(MeasurementDoubt.OUT_OF_RANGE in proposal.doubts)
        // Corriger à la place de quelqu'un, c'est inventer une donnée.
        assertEquals(480.0, proposal.candidate.value, 0.0)
    }

    @Test fun `every metric the entry form offers is known to the intake`() {
        // Sinon l'application signalerait « mesure inconnue » sur ses propres mesures. Une
        // fausse alarme répétée est ce qui fait cesser de lire les vraies.
        val offered = listOf(
            "weight", "sleep", "rhr", "hrv", "steps", "spo2",
            "fat", "muscle", "water", "fat_pct", "muscle_pct", "water_pct", "waist",
            "run_5k_seconds", "pullup_reps", "pushup_reps", "plank_seconds",
        )
        offered.forEach { metric ->
            val doubts = MeasurementIntake.examine(
                candidate(metric = metric, value = 1.0, unit = "?", source = "saisie manuelle")
            ).doubts
            assertFalse("$metric inconnue de l'examen", MeasurementDoubt.UNKNOWN_METRIC in doubts)
        }
    }

    @Test fun `an unknown metric is flagged rather than guessed`() {
        assertTrue(MeasurementDoubt.UNKNOWN_METRIC in
            MeasurementIntake.examine(candidate(metric = "impedance_phase_angle")).doubts)
    }

    @Test fun `a future date is flagged`() {
        assertTrue(MeasurementDoubt.FUTURE_DATE in
            MeasurementIntake.examine(candidate(at = now + 86_400_000L), now = now).doubts)
    }

    @Test fun `a unit that is not the expected one is flagged, not converted`() {
        val proposal = MeasurementIntake.examine(candidate(unit = "lb"))
        assertTrue(MeasurementDoubt.UNIT_MISMATCH in proposal.doubts)
        assertEquals("lb", proposal.candidate.unit)
    }

    @Test fun `a missing source is refused as a source`() {
        assertTrue(MeasurementDoubt.MISSING_SOURCE in
            MeasurementIntake.examine(candidate(source = "  ")).doubts)
    }

    @Test fun `a source that doubts itself says so`() {
        assertTrue(MeasurementDoubt.LOW_CONFIDENCE in
            MeasurementIntake.examine(candidate(confidence = 0.4)).doubts)
        assertFalse(MeasurementDoubt.LOW_CONFIDENCE in
            MeasurementIntake.examine(candidate(confidence = 0.95)).doubts)
    }

    @Test fun `high confidence never removes the need to confirm`() {
        val proposal = MeasurementIntake.examine(candidate(confidence = 1.0))
        assertTrue(proposal.plausible)
        assertNull(MeasurementIntake.accept(proposal, false, "m", "Europe/Paris"))
    }

    @Test fun `a large jump from the last known value is flagged`() {
        val known = listOf(Observation("o", "weight", 78.0, "kg", now - 7 * 86_400_000L,
            "Europe/Paris", Source(Origin.MANUAL, "Balance", at = now)))
        assertTrue(MeasurementDoubt.LARGE_JUMP in
            MeasurementIntake.examine(candidate(value = 91.0), known, now).doubts)
        assertFalse(MeasurementDoubt.LARGE_JUMP in
            MeasurementIntake.examine(candidate(value = 79.2), known, now).doubts)
    }

    // ------------------------------------------------------------------------------------
    // Le cas Boditrax : plusieurs valeurs lues d'un coup
    // ------------------------------------------------------------------------------------

    @Test fun `a body composition that does not add up is flagged across the whole reading`() {
        // 30 kg de masse grasse est plausible ; à côté d'un poids de 60 kg et de 40 kg de
        // muscle, ça ne l'est plus. Le doute ne se voit qu'à plusieurs.
        val reading = listOf(
            candidate("weight", 60.0), candidate("fat", 30.0), candidate("muscle", 40.0))
        val proposals = MeasurementIntake.examineAll(reading, now = now)
        assertTrue(proposals.all { MeasurementDoubt.INCOHERENT_COMPOSITION in it.doubts })
    }

    @Test fun `a coherent reading passes without invented doubts`() {
        val reading = listOf(
            candidate("weight", 78.0), candidate("fat", 14.0), candidate("muscle", 34.0))
        val proposals = MeasurementIntake.examineAll(reading, now = now)
        assertTrue(proposals.all { it.plausible })
    }

    @Test fun `a reading without a weight is not judged on coherence it cannot have`() {
        val proposals = MeasurementIntake.examineAll(listOf(candidate("fat", 14.0)), now = now)
        assertTrue(proposals.single().plausible)
    }

    @Test fun `the sentence shown before validation names the source and the doubts`() {
        val sentence = MeasurementIntake.examine(candidate(value = 480.0, confidence = 0.5)).sentence()
        assertTrue(sentence.contains("Boditrax"))
        assertTrue(sentence.contains("à vérifier"))
        assertTrue(sentence.contains("confiance annoncée 50 %"))
    }

    // ------------------------------------------------------------------------------------
    // Une remarque qui clignote est une remarque qu'on cesse de lire
    // ------------------------------------------------------------------------------------

    @Test fun `a prefix of a value being typed is not judged`() {
        // « 7 » puis « 78 » : tout préfixe d'un nombre positif est plus petit que le nombre
        // final, donc sous le minimum plausible.
        assertTrue(MeasurementIntake.looksIncomplete("weight", 7.0))
        assertFalse(MeasurementIntake.looksIncomplete("weight", 78.0))
    }

    @Test fun `a value that is too large is always a finished value`() {
        // Aucun préfixe ne peut dépasser le maximum : la remarque est immédiate, et juste.
        assertFalse(MeasurementIntake.looksIncomplete("weight", 780.0))
        assertTrue(MeasurementDoubt.OUT_OF_RANGE in
            MeasurementIntake.examine(candidate(value = 780.0)).doubts)
    }

    @Test fun `a metric without a range is never called incomplete`() {
        assertFalse(MeasurementIntake.looksIncomplete("impedance_phase_angle", 0.0))
    }
}
