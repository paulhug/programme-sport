package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import java.time.ZoneId
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** D-824-01 : les champs du formulaire d'engagement sont-ils réellement affichés et atteignables ? */
abstract class PlanningSheetReachability {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    @After fun clear() { compose.runOnIdle { models.clear() } }
    private val now = LocalDate.of(2026, 11, 2).atTime(8, 0).atZone(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli()

    @Test fun everyFieldOfTheAddFormIsDisplayedOnceTheSheetIsExpanded() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("planning", vm)
        compose.repositoryFixture { vm.repo.reset() }
        compose.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { now }) } }
        compose.awaitOrDump("agenda calculé", 20_000) { compose.onAllNodesWithTag("planning-add").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("planning-add").performScrollTo().performClick()
        val tags = listOf("planning-form-name", "planning-form-sport-swim", "planning-form-day-3", "planning-form-time",
            "planning-form-minutes-60", "planning-form-until", "planning-form-submit", "planning-form-close")
        println("D82401 ouverture : " + tags.joinToString { t -> "$t=" + runCatching { compose.onNodeWithTag(t).performScrollTo().assertIsDisplayed() }.isSuccess })
        compose.expandPlanningSheet(compose)
        println("D82401 après « Développer » : " + tags.joinToString { t -> "$t=" + runCatching { compose.onNodeWithTag(t).performScrollTo().assertIsDisplayed() }.isSuccess })
        // Chaque champ doit être atteignable par défilement de la feuille, puis réellement affiché.
        tags.forEach { compose.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningSheetReachabilityTest : PlanningSheetReachability()

/** Petit écran et texte agrandi : la feuille non défilante doit encore laisser atteindre « Enregistrer ». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", fontScale = 1.3f, application = TestSportApplication::class)
class PlanningSheetReachabilitySmallTest : PlanningSheetReachability()
