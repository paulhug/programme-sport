package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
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
 * Cas minimal de la clé `planning-row-course-*`.
 *
 * Le parcours `PlanningUndoReceiptJourneyTest` cherche le minuit du 4 novembre 2026 à Paris
 * sans écrire `Settings.timeZoneId`. Ici, la clé attendue est calculée, pas figée.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningUndoZoneKeyProbeTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    private val paris = ZoneId.of("Europe/Paris")
    private val now = LocalDate.of(2026, 11, 2).atTime(8, 0).atZone(paris).toInstant().toEpochMilli()

    @After fun clear() { compose.runOnIdle { models.clear() } }

    @Test fun nullSettingsFollowTheProcessZoneAndStampIt() {
        val vm = open(declared = null)
        addWednesday(vm)
        val added = engagement(vm)
        val settings = settingsZone(vm)
        val process = ZoneId.systemDefault().id
        println("PROBE-NULL process=$process engagement=${added.zoneId} settings=$settings")
        assertEquals(process, added.zoneId)
        assertEquals(process, settings)
        val tag = "planning-row-course-${added.id}-${midnight(process)}"
        compose.awaitOrDump(tag, 20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).performScrollTo()
        println("PROBE-NULL-KEY $tag")
        assertTrue(activities(vm).isEmpty())
    }

    @Test fun declaredParisKeyStaysParisUnderAnyProcessZone() {
        val vm = open(declared = paris.id)
        addWednesday(vm)
        val added = engagement(vm)
        val settings = settingsZone(vm)
        println("PROBE-PARIS process=${ZoneId.systemDefault().id} engagement=${added.zoneId} settings=$settings")
        assertEquals(paris.id, added.zoneId)
        assertEquals(paris.id, settings)
        val tag = "planning-row-course-${added.id}-${midnight(paris.id)}"
        compose.awaitOrDump(tag, 20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).performScrollTo()
        println("PROBE-PARIS-KEY $tag")
        assertTrue(activities(vm).isEmpty())
    }

    @Test fun aLaterZoneArgumentDoesNotRewriteTheStampedZoneOrTheCourse() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("probe-stamp", vm)
        val first = course("Europe/Paris", 1110)
        val shifted = first.copy(startMinute = 1140)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.replaceSportEngagements(emptyList(), listOf(first), "Europe/Paris")
            vm.repo.replaceSportEngagements(listOf(first), listOf(shifted), "America/New_York")
        }
        val stored = engagement(vm)
        println("PROBE-STAMP process=${ZoneId.systemDefault().id} engagement=${stored.zoneId} settings=${settingsZone(vm)} minute=${stored.startMinute}")
        assertEquals("Europe/Paris", stored.zoneId)
        assertEquals(1140, stored.startMinute)
        assertEquals("Europe/Paris", settingsZone(vm))
        assertTrue(activities(vm).isEmpty())
    }

    private fun open(declared: String?): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("probe", vm)
        compose.repositoryFixture {
            vm.repo.reset()
            if (declared != null) vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = declared)), now)
        }
        compose.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { now }) } }
        compose.awaitOrDump("agenda calculé", 20_000) { compose.onAllNodesWithTag("planning-add").fetchSemanticsNodes().isNotEmpty() }
        return vm
    }

    private fun addWednesday(vm: AppModel) {
        compose.onNodeWithTag("planning-add").performScrollTo().performClick()
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-name").performScrollTo().performTextReplacement("SYNTHETIC club")
        compose.onNodeWithTag("planning-form-sport-swim").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-day-3").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("18:30")
        compose.onNodeWithTag("planning-form-minutes-60").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-submit").performScrollTo().performClick()
        compose.awaitOrDump("cours écrit", 20_000) { engagementCount(vm) == 1 }
    }

    private fun course(zone: String, minute: Int) = SportEngagement(
        "synthetic-course", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
        dayIso = 3, startMinute = minute, minutes = 60, zoneId = zone,
    )

    private fun midnight(zone: String) = LocalDate.of(2026, 11, 4).atStartOfDay(ZoneId.of(zone)).toInstant().toEpochMilli()
    private fun engagement(vm: AppModel) = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements.single() }
    private fun engagementCount(vm: AppModel) = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements.size }
    private fun settingsZone(vm: AppModel) = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.settings.timeZoneId }
    private fun activities(vm: AppModel) = compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind == "activity" } }
}
