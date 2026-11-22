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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IndependentPreferenceSnapshotWritersTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var vm: AppModel
    private lateinit var models: ViewModelStore
    private var rendered: Settings? = null
    private val point = GeoPoint(44.668, 6.777)

    private fun application(test: () -> Unit) {
        vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        models = ViewModelStore().apply { put("SYNTHETIC-independent-preferences", vm) }
        try {
            compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(
                    assistantHealthAccess = true, departure = point, departureLabel = "SYNTHETIC départ")))
            }
            compose.setContent {
                val state by vm.state.collectAsState()
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    SportApp(vm, state)
                }
                SideEffect { rendered = state.settings }
            }
            compose.awaitOrDump("initial settings rendered") { rendered?.assistantHealthAccess == true && vm.state.value.loaded }
            test()
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle { models.clear() }
        }
    }

    private fun clickFromVisibleFrame(node: SemanticsNodeInteraction, concurrentHomeChange: Boolean = false): Settings {
        val action = node.capturedClick()
        compose.mainClock.autoAdvance = false
        compose.repositoryFixture {
            vm.repo.updateSettings { current -> current.copy(assistantHealthAccess = false,
                haptics = false, coachMaxMinutes = 30,
                homeSections = if (concurrentHomeChange) current.homeSections - "trajectory" else current.homeSections) }
        }
        compose.runOnUiThread {
            assertTrue("The handler still belongs to the visible frame before revocation", rendered!!.assistantHealthAccess)
            vm.message.value = null
            assertTrue(action())
        }
        compose.mainClock.autoAdvance = true
        compose.awaitOrDump("preference action saved") { !vm.busy.value && vm.message.value == "Enregistré sur cet appareil" }
        val saved = compose.repositoryFixture { Snapshot(vm.repo.current(), true).settings }
        assertFalse("An independent preference must not grant revoked health access", saved.assistantHealthAccess)
        assertFalse("The new haptic preference must survive", saved.haptics)
        assertEquals(30, saved.coachMaxMinutes)
        return saved
    }

    @Test fun homeSectionToggleKeepsRevocationAndAnotherNewerHomeChoice() = application {
        compose.onNodeWithTag("home-personalize").performScrollTo().performClick()
        // L'interrupteur de la personnalisation, pas l'en-tête repliable d'un bloc de l'Accueil (« today-fold-* »).
        val fold = SemanticsMatcher("en-tête de repli") { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null }?.startsWith("today-fold-") == true }
        val toggle = compose.onAllNodes(isToggleable() and hasAnySibling(hasText("Ma semaine")) and !fold and !hasAnyAncestor(fold)).onFirst().performScrollTo().assertIsOn()
        val saved = clickFromVisibleFrame(toggle, concurrentHomeChange = true)
        assertFalse("week" in saved.homeSections)
        assertFalse("trajectory" in saved.homeSections)
        assertTrue("recent" in saved.homeSections)
    }

    private fun planner() {
        compose.onNodeWithTag("nav-map").performClick()
        compose.awaitOrDump("Outdoor entered") { compose.outdoorEntered() }
        openOutdoorPlannerForTest(compose)
    }

    @Test fun retainingDepartureKeepsTheNewerConsent() = application {
        planner()
        val saved = clickFromVisibleFrame(compose.onNodeWithText("Conserver ce départ sur l’appareil").performScrollTo())
        assertEquals(point, saved.departure)
        assertEquals("SYNTHETIC départ", saved.departureLabel)
    }

    @Test fun forgettingDepartureKeepsTheNewerConsent() = application {
        planner()
        val saved = clickFromVisibleFrame(compose.onNodeWithText("Oublier le départ mémorisé").performScrollTo())
        assertNull(saved.departure)
        assertNull(saved.departureLabel)
    }

    @Test fun advancedPreferencesSaveOnlyTheirFields() = application {
        compose.onNodeWithTag("top-settings").performClick()
        compose.onNodeWithTag("settings-preferences").performScrollTo().performClick()
        compose.onNodeWithTag("choice-Apparence").performScrollTo().performClick()
        compose.onNodeWithText("Sombre", substring = false).performClick()
        val saved = clickFromVisibleFrame(compose.onNode(hasText("Enregistrer") and hasAnyAncestor(isDialog())))
        assertEquals("dark", saved.theme)
    }
}
