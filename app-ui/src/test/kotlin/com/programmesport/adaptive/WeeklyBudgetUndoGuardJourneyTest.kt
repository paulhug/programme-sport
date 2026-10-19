package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Contre-épreuve de la garde d'écran, absente des parcours déjà verts.
 *
 * Attente documentée : le bouton « Annuler » ne restaure les anciens budgets que si la révision
 * issue du reçu est encore courante (`SportPlanningScreen`, comparaison de la tête `settings` /
 * `preferences` et de la carte). Une modification concurrente le rend inapplicable
 * (`docs/contracts/SPORTPLANNER-BUDGETS-HEBDO-HOTE-RECEPTION.md`, `17-BUDGETS-HEBDOMADAIRES.md`).
 * Le dépôt refuse déjà une révision périmée ; ce parcours regarde l'écran.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
class WeeklyBudgetUndoGuardJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val now = LocalDate.of(2026, 11, 2).atTime(8, 0).atZone(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli()
    private val activity = Activity(
        "synthetic-run", "run", 1_800_000_000_000, "Europe/Paris", duration = 1_800,
        distanceM = 4_000.0, rpe = 3.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = 1_800_000_000_000)),
    )

    @After fun clear() { compose.runOnIdle { models.clear() } }

    @Test fun concurrentSettingsRevisionWithdrawsUndoAndKeepsThatWrite() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("weekly-guard", vm)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at)
        }
        compose.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { now }) } }
        compose.awaitOrDump("temps disponibles", 20_000) { compose.onAllNodesWithTag("budget-section").fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithTag("budget-edit").performScrollTo().performClick()
        compose.awaitOrDump("feuille des sept jours", 10_000) { compose.onAllNodesWithTag("budget-sheet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("budget-edit-day-2").performScrollTo().performClick()
        compose.onNodeWithTag("budget-preset-45").performScrollTo().performClick()
        compose.onNodeWithTag("budget-save").performScrollTo().performClick()
        compose.onNodeWithTag("budget-confirm").assertExists().performClick()
        compose.awaitOrDump("reçu et Annuler", 20_000) { compose.onAllNodesWithTag("budget-undo").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(mapOf(2 to 45), minutes(vm))
        // `Entry.id` est la révision du journal. L'activité déposée est `Entry.entity`.
        val activitiesBefore = activities(vm)
        assertEquals(listOf(activity.id), activitiesBefore.map { it.first })

        val confirmed = compose.repositoryFixture { vm.repo.weeklyBudgetState() }
        val settingsBeforeConcurrent = settingsCount(vm)
        val concurrent = compose.repositoryFixture { vm.repo.replaceWeeklyBudgets(confirmed, mapOf(4 to 60)) }
        assertTrue(concurrent.accepted)
        assertTrue(concurrent.changed)
        assertEquals(mapOf(4 to 60), concurrent.after.minutes)
        assertEquals(settingsBeforeConcurrent + 1, settingsCount(vm))

        compose.awaitOrDump("Annuler retiré une fois la révision concurrente affichée", 20_000) {
            settingsHead(vm) == concurrent.after.revision &&
                compose.onAllNodesWithTag("budget-undo").fetchSemanticsNodes().isEmpty()
        }
        compose.onAllNodesWithTag("budget-undo").assertCountEquals(0)
        assertEquals(mapOf(4 to 60), minutes(vm))
        assertEquals(settingsBeforeConcurrent + 1, settingsCount(vm))
        assertEquals(activitiesBefore, activities(vm))
        val shown = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.settings }
        assertEquals(mapOf(4 to 60), shown.weeklyMinutes)
        assertEquals(listOf(activity), compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.activities })
    }

    private fun minutes(vm: AppModel) = compose.repositoryFixture { vm.repo.weeklyBudgetState().minutes }
    private fun settingsCount(vm: AppModel) = compose.repositoryFixture { vm.repo.backup().entries.count { it.kind == "settings" } }
    private fun activities(vm: AppModel) = compose.repositoryFixture {
        vm.repo.backup().entries.filter { it.kind == "activity" }.map { it.entity to it.payload }
    }
    private fun settingsHead(vm: AppModel) =
        vm.sportState.value?.entries?.firstOrNull { it.kind == "settings" && it.entity == "preferences" }?.id
}
