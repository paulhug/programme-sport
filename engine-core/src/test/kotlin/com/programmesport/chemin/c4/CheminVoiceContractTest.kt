package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import org.junit.Assert.*
import org.junit.Test

/** Contract counterproofs against Claude CW041, kept separate from its three supplied tests.
 * A failure records a reception blocker; it is not permission to redesign the IA connector.
 */
class CheminVoiceContractTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private fun project(): PathProject = CheminProjector.project(AmbitionUnderstanding.understand("Courir 10 km en 50 minutes"),
        PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
            Settings(timeZoneId = "UTC"))), at, "synthetic-contract", true))

    @Test fun accompaniedAloneDoesNotAssertThatMeasurementsAreMissing() {
        // ACCOMPANIED also represents required human supervision, independently of missing measurements.
        val frame = CheminVoice.frame(PathSeal.ACCOMPANIED, firstTest = null, reason = "Encadrement humain requis")
        assertFalse("Le seul sceau ne prouve aucun manque : $frame",
            frame.contains("manque des mesures", ignoreCase = true))
        assertFalse("Le seul sceau ne prouve aucun manque : ${CheminVoice.sealFr(PathSeal.ACCOMPANIED)}",
            CheminVoice.sealFr(PathSeal.ACCOMPANIED).contains("mesures manquantes", ignoreCase = true))
    }

    @Test fun summaryDoesNotForwardDatesLoadsAndPacesThroughFreeTextFields() {
        val detail = "Rendez-vous prévu le 14/02/2027 à 08:45 ; charge 75 kg ; allure 4:30 min/km."
        val base = project()
        val outputs = listOf(
            CheminVoice.summary(base) { "Capacité" }, // Actual C4 measurement request also carries a lower-case test id/version.
            CheminVoice.summary(base.copy(unknownsFr = listOf(detail))) { "Capacité" },
            CheminVoice.summary(base.copy(seal = PathSeal.REFUSED, reasonsFr = listOf(detail), unknownsFr = emptyList())) { "Capacité" })
        val forbidden = Regex("14/02/2027|08:45|75\\s*kg|4:30|min/km|run_10k|ps-running-distances-1")
        assertFalse("Contrat D36 'jamais date/charge/allure/identifiant', sorties réelles :\n${outputs.joinToString("\n---\n")}",
            outputs.any { forbidden.containsMatchIn(it) })
    }

    @Test fun aFirstMeasurementRequiresATypedProtocolAndUsesOnlyItsPackLabel() {
        val base = project().copy(measurementProtocolIds = emptySet(),
            unknownsFr = listOf("Commence par PRIVATE-test le 14/02/2027 à 08:45."))
        val noTyped = CheminVoice.summary(base, { "Capacité" }) { "Test course 10 km" }
        assertFalse(noTyped, noTyped.contains("Mesure à faire d'abord"))
        assertFalse(noTyped, noTyped.contains("PRIVATE-test"))
        val typed = CheminVoice.summary(base.copy(measurementProtocolIds = setOf("run_10k")), { "Capacité" }) {
            if (it == "run_10k") "Test course 10 km" else null
        }
        assertTrue(typed, typed.contains("Mesure à faire d'abord : Test course 10 km."))
        assertFalse(typed, typed.contains("run_10k") || typed.contains("14/02/2027"))
    }
}

