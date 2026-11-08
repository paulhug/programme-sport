package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A toggle owns its field, even when a newer canonical revision precedes the next frame. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsPreferenceSnapshotContinuityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun localAiToggleCannotRestoreRevokedHealthAccessFromItsRenderedSnapshot() = preferenceSnapshotJourney(false)

    @Test fun assistantAiToggleCannotRestoreRevokedHealthAccessFromItsRenderedSnapshot() = preferenceSnapshotJourney(true)

    private fun preferenceSnapshotJourney(assistant: Boolean) {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-settings-owner", vm) }
        var rendered: Settings? = null
        try {
            compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = true)))
            }
            compose.setContent {
                val state by vm.state.collectAsState()
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    if (assistant) AssistantSettingsScreen(vm, state, back = {}, openRawModelSmokeTest = {})
                    else SettingsScreen(vm, state, dismiss = {}, openAssistantSettings = {}, openRawModelSmokeTest = {},
                        openGoals = {}, openPrograms = {}, openSync = {}, openDiagnostics = {}, openAdvancedPreferences = {},
                        openBackup = {}, openCsvExport = {}, openRestore = {}, openReset = {}, openDataManagement = {})
                }
                SideEffect { rendered = state.settings }
            }
            compose.awaitOrDump("settings frame reflects the initial canonical revision") {
                vm.state.value.loaded && rendered?.assistantHealthAccess == true
            }
            if (assistant) {
                compose.awaitOrDump("initial Nano service probe has completed") {
                    vm.nanoAssistant.availability.value != NanoAssistant.Availability.UNKNOWN
                }
                compose.runOnIdle { vm.nanoAssistant.availability.value = NanoAssistant.Availability.AVAILABLE }
                // An available Nano must not share the main screen with an uninstalled Gemma state.
                compose.onAllNodesWithText("Le modèle reste à installer").assertCountEquals(0)
                compose.onAllNodesWithText("Installation nécessaire").assertCountEquals(0)
                compose.onAllNodesWithText("Retour").assertCountEquals(0)
                compose.onAllNodesWithText("AICore", substring = true).assertCountEquals(0)
                compose.onNodeWithTag("nano-availability").assertTextEquals("Disponible")
            }
            val aiTag = if (assistant) "assistant-settings-local-ai" else "settings-local-ai"
            val toggle = requireNotNull(compose.onNodeWithTag(aiTag).performScrollTo().assertIsOn()
                .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            compose.mainClock.autoAdvance = false
            // Commit a real revision before another frame. No frozen snapshot or mocked repository:
            // the currently visible toggle must mutate only localAssistantEnabled.
            compose.repositoryFixture {
                vm.repo.updateCoach { it.copy(assistantHealthAccess = false, theme = "dark", coachMaxMinutes = 30) }
            }
            compose.runOnUiThread {
                assertTrue("The event belongs to the frame still visible to the person", rendered!!.assistantHealthAccess)
                assertTrue(toggle())
            }
            compose.mainClock.autoAdvance = true
            compose.awaitOrDump("local AI change is committed") {
                !vm.busy.value && !vm.state.value.settings.localAssistantEnabled
            }
            val saved = compose.repositoryFixture { Snapshot(vm.repo.current(), true).settings }
            assertFalse("A local AI toggle must never grant health access again", saved.assistantHealthAccess)
            assertEquals("dark", saved.theme)
            assertEquals(30, saved.coachMaxMinutes)

            // A subsequent ordinary control still commits, preserving both earlier choices.
            compose.onNodeWithTag(if (assistant) aiTag else "settings-developer-diagnostics").performScrollTo().performClick()
            compose.awaitOrDump("developer preference is committed") {
                !vm.busy.value && if (assistant) vm.state.value.settings.localAssistantEnabled
                    else vm.state.value.settings.developerDiagnosticsEnabled
            }
            val latest = compose.repositoryFixture { Snapshot(vm.repo.current(), true).settings }
            assertFalse(latest.assistantHealthAccess)
            assertEquals(assistant, latest.localAssistantEnabled)
            assertEquals("dark", latest.theme)
            assertEquals(30, latest.coachMaxMinutes)
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle { models.clear() }
        }
    }
}
