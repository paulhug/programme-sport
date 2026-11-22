package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnifiedBackupEntryJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun backupAndRestoreIsTheFirstSettingsActionAndOpensOneEntry() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models = ViewModelStore().apply { put("SYNTHETIC-unified-backup", vm) }
        var opened = 0
        try {
            compose.repositoryFixture { vm.repo.reset() }
            compose.setContent {
                val state by vm.state.collectAsState()
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    SettingsScreen(vm, state, dismiss = {}, openAssistantSettings = {}, openRawModelSmokeTest = {},
                        openGoals = {}, openPrograms = {}, openSync = {}, openDiagnostics = {}, openAdvancedPreferences = {},
                        openBackup = { opened++ }, openCsvExport = {}, openRestore = {}, openReset = {}, openDataManagement = {})
                }
            }
            compose.awaitOrDump("settings are loaded") { vm.state.value.loaded }
            val entry = compose.onNodeWithText("Sauvegarde et restauration").performScrollTo().assertIsDisplayed()
            val training = compose.onNodeWithText("Ton entraînement").fetchSemanticsNode().boundsInRoot
            assertTrue("The single backup entry precedes the training settings", entry.fetchSemanticsNode().boundsInRoot.top < training.top)
            entry.performClick()
            compose.runOnIdle { assertEquals(1, opened) }
        } finally {
            compose.runOnIdle { models.clear() }
        }
    }
}
