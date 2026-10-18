package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Témoin Grok (test seul, ne qualifie pas cc56fc68, aucun code Codex modifié).
 * Mêmes scénarios que deux cas en échec de #106. Seul le sélecteur change :
 * - le nœud Button porteur de l’état activé, au lieu de son Text interne ;
 * - assertTextContains(…, substring = true), au lieu d’une égalité exacte.
 * Le but est de séparer un défaut de test d’un défaut produit.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class GrokConvergenceSelectorWitnessTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val source = Source(Origin.MEASURED, "SYNTHETIC GPS", "outdoor:fixture", 1_760_000_000_123)
    private val old = Activity("fixture", "run", 1_760_000_000_123, "Europe/Paris", duration = 3601, distanceM = 8432.7,
        activeDuration = 2101, effortContinuity = EffortContinuity.PAUSES_DECLARED, sources = listOf(source),
        fieldSources = mapOf("duration" to source, "distanceM" to source, "activeDuration" to source))

    @Test fun unchangedFormSaveButtonNodeIsDisabledAndWritesNothing() {
        var writes = 0
        compose.activity.setContent { MaterialTheme { ActivityForm(old, listOf(old), {}, traceAvailable = false) { writes++ } } }
        compose.onNodeWithTag("action-Enregistrer").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Aucune modification").assertExists()
        compose.onNodeWithTag("action-Enregistrer").performClick()
        compose.runOnIdle { assertEquals(0, writes) }
    }

    @Test fun batteryResultShowsTheCanonicalValueThenItsCorrection() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        val now = System.currentTimeMillis()
        val battery = AssessmentBattery("fixture-battery", "SYNTHETIC battery", listOf(
            BatteryItem("one", "pullup_max", 1), BatteryItem("two", "plank_120", 2)), createdAt = now)
        val score = TestResult("fixture-score", "pullup_max", 5.0, now, true, true)
        compose.repositoryFixture { vm.repo.saveAssessmentBattery(vm.pack, battery); vm.repo.recordBatteryResult(vm.pack, battery.id, "one", score) }
        compose.activity.setContent { MaterialTheme { AssessmentBatteryScreen(vm, {}, { _, _ -> }) } }
        compose.awaitOrDump("batterie persistée", 20_000) { vm.sportState.value?.batteries?.isNotEmpty() == true }
        compose.onNodeWithText("SYNTHETIC battery").performScrollTo().performClick()
        compose.onNodeWithTag("battery-result-one").performScrollTo().assertTextContains("Résultat : 5 répétitions", substring = true)
        compose.onNodeWithTag("battery-result-two").performScrollTo().assertTextContains("Épreuve non réalisée", substring = true)
        compose.repositoryFixture { vm.repo.put("test", score.id, Codec.json.encodeToString(TestResult.serializer(), score.copy(value = 8.0)), now) }
        compose.awaitOrDump("correction canonique dans la batterie", 20_000) { vm.sportState.value?.tests?.singleOrNull()?.value == 8.0 }
        compose.onNodeWithTag("battery-result-one").performScrollTo().assertTextContains("Résultat : 8 répétitions", substring = true)
        assertEquals(1, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).tests.size })
        assertTrue(compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.activities.isEmpty() })
    }
}
