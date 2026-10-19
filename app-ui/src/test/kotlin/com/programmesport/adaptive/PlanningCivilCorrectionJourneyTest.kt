package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningCivilCorrectionJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    @After fun clear() { compose.runOnIdle { models.clear() } }

    @Test fun existingAmbiguousCourseCanBeCorrectedWithoutChoosingAnOffsetOrCreatingAnActivity() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("planning", vm)
        val zone = ZoneId.of("Europe/Paris")
        val date = LocalDate.of(2026, 10, 25)
        val at = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val course = SportEngagement("synthetic-course", "SYNTHETIC", "swim", SportEngagement.Recurrence.ONE_OFF,
            dayAt = at, startMinute = 150, minutes = 60, zoneId = zone.id)
        compose.repositoryFixture { vm.repo.reset(); vm.repo.saveSportEngagement(course) }
        compose.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { at }) } }
        compose.awaitOrDump("horaire ambigu visible") {
            compose.onAllNodesWithTag("planning-unresolved-reason").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("planning-unresolved-reason").assertTextContains("heure répétée", substring = true)
        val before = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        assertEquals(listOf(course), before.engagements)
        assertTrue(before.input.activities.isEmpty())
        compose.onNodeWithTag("planning-correct-unresolved").performScrollTo().performClick()
        // D-824-01 : à 82461af4, le formulaire vivait dans un ModalBottomSheet sans conteneur défilant, où performScrollTo()
        // n'avait pas de cible. La feuille s'ouvre partiellement : on la développe par sa vraie action sémantique, on fait
        // défiler le formulaire (rendu défilant par l'hôte) et on exige que chaque champ soit affiché avant d'agir.
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-time").performScrollTo().assertIsDisplayed().performTextReplacement("03:30")
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().assertHasClickAction().performClick()
        compose.awaitOrDump("correction engagée, aucune occurrence ambiguë") {
            !vm.busy.value && compose.onAllNodesWithTag("planning-unresolved-reason").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("planning-receipt").fetchSemanticsNodes().isNotEmpty()
        }
        val after = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        assertEquals(210, after.engagements.single().startMinute)
        assertEquals(course.id, after.engagements.single().id)
        assertEquals(course.zoneId, after.engagements.single().zoneId)
        assertTrue(after.input.activities.isEmpty())
        val plan = SportPlanningBinding.input(vm.pack, after, at, zone.id).second
        assertTrue(plan.unresolved.isEmpty())
        assertEquals(3, java.time.Instant.ofEpochMilli(plan.occurrences.single().startAt).atZone(zone).hour)
    }
}
