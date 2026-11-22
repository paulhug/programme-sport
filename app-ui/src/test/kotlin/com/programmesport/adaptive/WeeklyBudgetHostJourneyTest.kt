package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.LocalDate
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Vrai écran Work et Repository ; pas Planning2027Prototype. Données synthétiques. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
class WeeklyBudgetHostJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val now = LocalDate.of(2026, 11, 2).atTime(8, 0).atZone(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli()
    @After fun clear() { compose.runOnIdle { models.clear() } }
    private fun start(failure: Boolean = false, fontScale: Float = 1f): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("weekly", vm)
        compose.repositoryFixture { vm.repo.reset() }
        compose.setContent { MaterialTheme {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                if (failure) SportPlanningScreen(vm, {}, {}, nowMillis = { now }, commitBudget = { _, _ -> throw java.io.IOException("SYNTHETIC") })
                else SportPlanningScreen(vm, {}, {}, nowMillis = { now })
            }
        } }
        compose.awaitOrDump("temps disponibles", 20_000) { compose.onAllNodesWithTag("budget-section").fetchSemanticsNodes().isNotEmpty() }
        return vm
    }
    private fun entries(vm: AppModel) = compose.repositoryFixture { vm.repo.backup().entries }
    private fun minutes(vm: AppModel) = compose.repositoryFixture { vm.repo.weeklyBudgetState().minutes }
    private fun editTuesday45() {
        compose.onNodeWithTag("budget-edit").performScrollTo().performClick()
        compose.awaitOrDump("feuille des sept jours", 10_000) { compose.onAllNodesWithTag("budget-sheet").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("budget-edit-day-2").performScrollTo().performClick()
        compose.onNodeWithTag("budget-preset-45").performScrollTo().performClick()
    }
    private fun confirm() {
        compose.onNodeWithTag("budget-save").performScrollTo().performClick()
        compose.onNodeWithTag("budget-confirm").performScrollTo().assertIsDisplayed().performClick()
    }
    @Test fun sevenUnknownDaysThenConfirmedTuesday45AndUndoUseTheDurableJournal() {
        val vm = start()
        (1..7).forEach { compose.onNodeWithTag("budget-day-$it").assertContentDescriptionContains("non renseigné", substring = true) }
        assertNull(minutes(vm))
        val before = entries(vm)
        editTuesday45()
        assertEquals(before, entries(vm))
        confirm()
        compose.awaitOrDump("reçu après commit", 20_000) { compose.onAllNodesWithTag("budget-receipt").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(mapOf(2 to 45), minutes(vm))
        assertEquals(before.size + 1, entries(vm).size)
        compose.awaitOrDump("projection durable", 20_000) { compose.onAllNodesWithContentDescription("Mardi, 45 minutes").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("budget-day-2").performScrollTo().assertContentDescriptionEquals("Mardi, 45 minutes")
        compose.onNodeWithTag("budget-undo").performScrollTo().performClick()
        compose.awaitOrDump("annulation durable", 20_000) { minutes(vm) == null && compose.onAllNodesWithTag("budget-undo").fetchSemanticsNodes().isEmpty() }
        assertEquals(before.size + 2, entries(vm).size)
        assertTrue(entries(vm).none { it.kind == "activity" })
    }
    @Test fun cancellingConfirmationAndSheetWritesNothing() {
        val vm = start()
        val before = entries(vm)
        editTuesday45()
        compose.onNodeWithTag("budget-save").performScrollTo().performClick()
        compose.onNodeWithTag("budget-confirm-cancel").performClick()
        compose.onNodeWithTag("budget-cancel").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(before, entries(vm))
        compose.onAllNodesWithTag("budget-receipt").assertCountEquals(0)
    }
    @Test fun storageFailureHasAnErrorAndNoOptimisticReceiptOrJournalWrite() {
        val vm = start(failure = true)
        val before = entries(vm)
        editTuesday45(); confirm()
        compose.awaitOrDump("refus du stockage", 20_000) { compose.onAllNodesWithTag("budget-error").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("budget-error").assertTextContains("n'ont pas été confirmés", substring = true)
        compose.onAllNodesWithTag("budget-receipt").assertCountEquals(0)
        assertEquals(before, entries(vm))
    }
    @Test fun narrowWindowAtDoubleFontKeepsTheSevenDaysAndConfirmationReachable() {
        val vm = start(fontScale = 2f)
        compose.onNodeWithTag("budget-day-7").performScrollTo().assertIsDisplayed()
        editTuesday45(); confirm()
        compose.awaitOrDump("confirmation grande police", 20_000) { compose.onAllNodesWithTag("budget-receipt").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(mapOf(2 to 45), minutes(vm))
        compose.awaitOrDump("libellé accessible", 20_000) { compose.onAllNodesWithContentDescription("Mardi, 45 minutes").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("budget-day-2").performScrollTo().assertContentDescriptionEquals("Mardi, 45 minutes")
    }
}
