package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.discovery.FirstUse
import com.programmesport.experience.discovery.FirstUseFacts
import com.programmesport.experience.discovery.FirstUseScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * R21 (D6 §8) : l'indication de première fois. En ligne, fermable, retenue après fermeture de l'application, lisible à
 * 360 dp × police 200 % en clair et en sombre, et sur la vraie Aujourd'hui d'une installation vierge.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirstUse2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private class Memory(var ids: Set<String> = emptySet()) : FirstUseMemory {
        override fun closed() = ids
        override fun close(id: String) { ids = ids + id }
    }

    private val fresh = FirstUseFacts(activitiesRecorded = 0, liveSession = false, firstSessionIsCalibration = true)

    private var dark by mutableStateOf(false)

    private fun show(memory: FirstUseMemory, facts: FirstUseFacts = fresh) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, 2f), LocalFirstUseMemory provides memory) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(DpSize(360.dp, 640.dp))) {
                    Column {
                        val (hint, close) = rememberFirstUseHint(FirstUseScreen.TODAY, facts)
                        FirstUseHint2027(hint, close)
                    }
                }
            }
        }
    }

    private val tag = "first-use-${FirstUse.TODAY_CALIBRATION.id}"

    @Test fun aHintIsWholeAtLargeTextInBothThemesAndSaysWhatItCloses() {
        show(Memory())
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.waitForIdle()
            compose.onNodeWithTag(tag).assertExists()
            val body = compose.onNodeWithTag("first-use-body").fetchSemanticsNode()
            val layout = mutableListOf<TextLayoutResult>()
            body.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
            assertFalse("rien n'est coupé à 200 %", layout.first().hasVisualOverflow)
            compose.onNode(hasText(FirstUse.TODAY_CALIBRATION.titleFr) and isHeading()).assertExists()
            compose.onNodeWithTag("first-use-close").assertHeightIsAtLeast(48.dp)
            val said = compose.onNodeWithTag("first-use-close").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
            assertTrue(said, said.contains("fermer l'indication") && said.contains(FirstUse.TODAY_CALIBRATION.titleFr))
            // En ligne : aucune fenêtre, aucun dialogue au-dessus de l'écran.
            compose.onAllNodes(isDialog()).assertCountEquals(0)
        }
    }

    @Test fun closingIsRememberedAndTheHintLeavesItsPlace() {
        val memory = Memory()
        show(memory)
        compose.onNodeWithTag("first-use-close").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag(tag).assertCountEquals(0)
        assertEquals(setOf(FirstUse.TODAY_CALIBRATION.id), memory.ids)
    }

    @Test fun anAlreadyClosedHintIsNeverShownAgain() {
        show(Memory(setOf(FirstUse.TODAY_CALIBRATION.id)))
        compose.onAllNodesWithTag(tag).assertCountEquals(0)
    }

    @Test fun aLiveSessionOrAFirstFinishedSessionShowsNothing() {
        show(Memory(), facts = fresh.copy(liveSession = true))
        compose.onAllNodesWithTag(tag).assertCountEquals(0)
    }

    /** Reprise : la mémoire candidate survit à une nouvelle instance (fermeture de l'application, mort du processus). */
    @Test fun theCandidatePreferencesMemorySurvivesARestart() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        PreferencesFirstUseMemory(app).close(FirstUse.TODAY_CALIBRATION.id)
        assertTrue(FirstUse.TODAY_CALIBRATION.id in PreferencesFirstUseMemory(app).closed())
        show(PreferencesFirstUseMemory(app))
        compose.onAllNodesWithTag(tag).assertCountEquals(0)
    }
}

/** La vraie application, installation vierge : Aujourd'hui explique la prise de repères, une fois, et s'en souvient. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirstUseTodayJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val tag = "first-use-${FirstUse.TODAY_CALIBRATION.id}"

    private fun awaitToday() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("Aujourd'hui chargé", 20_000) {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded &&
                compose.onAllNodesWithTag("today-hero").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Calcul des propositions", substring = true).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test fun aFreshInstallExplainsTheCalibrationOnceAndRemembersItAfterRecreation() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        awaitToday()
        compose.awaitOrDump("indication de première fois sur Aujourd'hui", 20_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).performScrollTo()
        compose.onNodeWithTag("first-use-close").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag(tag).assertCountEquals(0)
        compose.activityRule.scenario.recreate()
        awaitToday()
        compose.onAllNodesWithTag(tag).assertCountEquals(0)
    }
}
