package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class BatteryRealHostJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun model(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitOrDump("journal neuf chargé") { vm.state.value.loaded && vm.state.value.emptyExceptTodayEditorial }
        return vm
    }
    private fun await(tag: String) = compose.awaitOrDump(tag, 30_000) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    @Test fun realProgrammesCardKeepsTheChosenBatteryAndReturnsToProgrammes() {
        val vm = model()
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.saveAssessmentBattery(vm.pack, AssessmentBattery("first", "SYNTHETIC première", listOf(BatteryItem("one", "pullup_max", 1)), createdAt = now))
            vm.repo.saveAssessmentBattery(vm.pack, AssessmentBattery("second", "SYNTHETIC seconde", listOf(BatteryItem("two", "plank_120", 1)), createdAt = now))
        }
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        await("battery-card-second")
        compose.onNodeWithTag("battery-card-second").performScrollTo().performClick()
        await("battery-title")
        compose.onNodeWithTag("battery-title", useUnmergedTree = true).assertTextEquals("SYNTHETIC seconde")
        compose.onNodeWithTag("battery-back").performScrollTo().performClick()
        await("space-tab-programs")
        await("battery-card-first")
        compose.onNodeWithTag("battery-card-first").performScrollTo().assertExists()
        val snapshot = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        assertEquals(setOf("first", "second"), snapshot.batteries.map { it.id }.toSet())
        assertTrue(snapshot.tests.isEmpty()); assertTrue(snapshot.input.activities.isEmpty())
        assertTrue(Journal.validate(compose.repositoryFixture { vm.repo.backup().entries }).isEmpty())
    }
    @Test fun claudeComposerCreatesOnlyTheExplicitBatteryAndNoScore() {
        val vm = model()
        compose.activity.setContent { MaterialTheme { AssessmentBatteryScreen(vm, {}, { _, _ -> }) } }
        await("batteries-compose")
        compose.onNodeWithTag("batteries-compose").performScrollTo().performClick()
        compose.onNodeWithTag("battery-form-submit").performScrollTo().performClick()
        compose.onNodeWithTag("battery-form-name-error", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        assertTrue(compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).batteries.isEmpty() })
        compose.onNodeWithTag("battery-form-name").performScrollTo().performTextInput("SYNTHETIC composée")
        compose.onNodeWithTag("battery-form-pick-pushup_120").performScrollTo().performClick()
        compose.onNodeWithTag("battery-form-submit").performScrollTo().performClick()
        await("battery-title")
        compose.onNodeWithTag("battery-title", useUnmergedTree = true).assertTextEquals("SYNTHETIC composée")
        val snapshot = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        assertEquals(listOf("pushup_120"), snapshot.batteries.single().items.map { it.protocolId })
        assertEquals(AssessmentBattery.Status.PLANNED, snapshot.batteries.single().status)
        assertTrue(snapshot.tests.isEmpty()); assertTrue(snapshot.input.activities.isEmpty())
    }
    @Test fun typedMissingMarkerOpensTheExistingAssessmentWithoutStartingATest() {
        val vm = model()
        compose.repositoryFixture { vm.repo.saveAssessmentBattery(vm.pack, AssessmentBattery("b", "SYNTHETIC tractions",
            listOf(BatteryItem("one", "pullup_max", 1)), createdAt = System.currentTimeMillis())) }
        compose.activity.setContent { MaterialTheme {
            val state by vm.state.collectAsState()
            BenchmarkHub(vm, state, {}, {}, {}, request = "batteries", started = {})
        } }
        await("battery-card-b")
        compose.onNodeWithTag("battery-card-b").performScrollTo().performClick()
        compose.onNodeWithTag("battery-prepare").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Faire ma première prise de repères").performScrollTo().performClick()
        await("benchmark-first-assessment")
        compose.onNodeWithTag("benchmark-first-assessment").performScrollTo().performClick()
        compose.onNodeWithTag("first-pullup-strict").performScrollTo().assertIsNotSelected()
        val snapshot = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        assertTrue(snapshot.tests.isEmpty()); assertTrue(snapshot.benchmarks.isEmpty()); assertTrue(snapshot.input.activities.isEmpty())
    }
    @Test fun interruptionAndUndoKeepTheOnlyRealResultAndTheMissingTrial() {
        val vm = model()
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.saveAssessmentBattery(vm.pack, AssessmentBattery("b", "SYNTHETIC reprise", listOf(
                BatteryItem("one", "pullup_max", 1), BatteryItem("two", "plank_120", 2)), createdAt = now))
            vm.repo.recordBatteryResult(vm.pack, "b", "one", TestResult("score", "pullup_max", 5.0, now, true, true))
        }
        compose.activity.setContent { MaterialTheme { AssessmentBatteryScreen(vm, {}, { _, _ -> }) } }
        await("battery-card-b"); compose.onNodeWithTag("battery-card-b").performScrollTo().performClick()
        compose.onNodeWithTag("battery-interrupt").performScrollTo().performClick()
        await("battery-receipt")
        compose.awaitOrDump("interruption relue", 20_000) { vm.sportState.value?.batteries?.singleOrNull()?.status == AssessmentBattery.Status.PARTIAL }
        compose.awaitOrDump("annulation disponible après la fin de l’interruption", 20_000) { !vm.busy.value }
        compose.onNodeWithText("Annuler").performScrollTo().assertIsEnabled().performClick()
        compose.awaitOrDump("annulation relue", 20_000) { vm.sportState.value?.batteries?.singleOrNull()?.status == AssessmentBattery.Status.IN_PROGRESS }
        compose.awaitOrDump("reprise rendue", 20_000) {
            compose.onAllNodes(hasTestTag("battery-state") and hasText("En cours", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("battery-review-value-one", useUnmergedTree = true).performScrollTo().assertTextEquals("5 répétitions")
        compose.onNodeWithTag("battery-review-missing-two", useUnmergedTree = true).performScrollTo().assertTextEquals("Pas faite : ni échec, ni zéro.")
        assertEquals(1, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).tests.size })
        compose.onNodeWithTag("battery-review-progress-one").performScrollTo().performClick()
        await("progress-battery-context")
        compose.onNodeWithTag("progress-battery-context", useUnmergedTree = true).assertTextEquals("Fait dans la batterie « SYNTHETIC reprise »")
        compose.onNodeWithTag("progress-detail-back").performScrollTo().performClick()
        await("battery-title")
        compose.onNodeWithTag("battery-review-value-one", useUnmergedTree = true).performScrollTo().assertTextEquals("5 répétitions")
        assertEquals(1, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).tests.size })
    }
    @Test fun currentBatteryAppearsOnceTodayAndAnInterruptionRemovesTheLine() {
        val vm = model()
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.saveAssessmentBattery(vm.pack, AssessmentBattery("today-b", "SYNTHETIC aujourd'hui", listOf(
                BatteryItem("one", "pullup_max", 1), BatteryItem("two", "plank_120", 2)), createdAt = now))
            vm.repo.recordBatteryResult(vm.pack, "today-b", "one", TestResult("today-score", "pullup_max", 5.0, now, true, true))
        }
        compose.onNodeWithTag("nav-today").performClick()
        await("today-battery-line")
        assertEquals(1, compose.onAllNodesWithTag("today-battery-line").fetchSemanticsNodes().size)
        compose.onNodeWithTag("today-battery-line").performScrollTo().assertTextContains("Batterie en cours : épreuve 2 sur 2", substring = true)
        compose.repositoryFixture { vm.repo.setAssessmentBatteryStatus("today-b", AssessmentBattery.Status.PARTIAL) }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("ligne retirée après interruption") { compose.onAllNodesWithTag("today-battery-line").fetchSemanticsNodes().isEmpty() }
        assertEquals(1, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).tests.size })
    }
    @Test fun realBatteryContextAndHistoricalResumeSurviveActivityRecreation() {
        val vm = model()
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.saveAssessmentBattery(vm.pack, AssessmentBattery("resume-b", "SYNTHETIC reprise", listOf(
                BatteryItem("one", "pullup_max", 1), BatteryItem("two", "plank_120", 2)), createdAt = now))
            vm.repo.recordBatteryResult(vm.pack, "resume-b", "one", TestResult("resume-score", "pullup_max", 5.0, now, true, true))
            vm.repo.setAssessmentBatteryStatus("resume-b", AssessmentBattery.Status.PARTIAL)
            vm.repo.setAssessmentBatteryStatus("resume-b", AssessmentBattery.Status.IN_PROGRESS)
        }
        val before = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        val resumed = requireNotNull(before.batteryResumedAt["resume-b"])
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick(); await("battery-card-resume-b")
        compose.onNodeWithTag("battery-card-resume-b").performScrollTo().performClick(); await("battery-notice")
        compose.activityRule.scenario.recreate()
        await("battery-title")
        compose.onNodeWithTag("battery-title", useUnmergedTree = true).assertTextEquals("SYNTHETIC reprise")
        compose.onNodeWithTag("battery-notice", useUnmergedTree = true).assertTextContains("Reprise le", substring = true)
        val current = ViewModelProvider(compose.activity)[AppModel::class.java]
        val after = compose.repositoryFixture { current.repo.sportSnapshot(current.pack) }
        assertEquals(resumed, after.batteryResumedAt["resume-b"])
        assertEquals(before.tests, after.tests); assertEquals(before.links, after.links)
        assertTrue(after.input.activities.isEmpty())
    }

}
