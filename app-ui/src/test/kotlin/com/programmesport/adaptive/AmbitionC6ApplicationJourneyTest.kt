package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.chemin.c6.AmbitionAdoption
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.crypto.KeyGenerator

/** Software fixture key only; hardware Keystore and process kill remain native qualifications. */
class AmbitionJourneyApplication : TestSportApplication() {
    private val draftKey by lazy { KeyGenerator.getInstance("AES").apply { init(256) }.generateKey() }
    internal override fun createAmbitionDraftPersistence(): AmbitionDraftPersistence = EncryptedAmbitionDraftStore(this) { draftKey }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class AmbitionC6ApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun freelyExpressedAmbitionReachesCanonicalAdoptionAndItsFreshPageThroughTheRealApplication() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        // repositoryFixture stops pumping Main as soon as IO completes. Always synchronize
        // the UI first: a false loaded flag must not short-circuit the semantics/looper drain.
        compose.awaitOrDump("journal loaded and Today navigation visible after reset", 20_000) {
            vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo()
            .performTextReplacement("Courir un marathon en 3 h 30 l'an prochain")
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("compréhension confirmée et chemin courant", 20_000) {
            vm.ambitionAtelier.presentation.value.path.canRequestAdoption
        }
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("carte P4 préparée sans écriture", 20_000) {
            vm.ambitionAtelier.action.value?.phase == com.programmesport.experience.actions.ActionPhase.PREPARED
        }
        assertTrue("Preparing the P4 card writes no goal", vm.state.value.goals.isEmpty())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("ambition-detail").fetchSemanticsNodes().isNotEmpty() }
        val goal = vm.state.value.goals.single()
        assertTrue(AmbitionAdoption.isAmbition(goal))
        assertEquals("Courir un marathon en 3 h 30 l'an prochain", goal.name)
        assertNull(goal.target)
        assertTrue("No future activity is manufactured", vm.state.value.activities.isEmpty())
        assertTrue("The real page is recomputed from canonical facts", vm.ambitionPage.value?.isCurrent == true)
        assertEquals(goal, vm.ambitionPage.value?.goal)
        compose.onNodeWithTag("ambition-detail-title").assertExists()
        compose.onNodeWithTag("ambition-atelier").assertDoesNotExist()
        assertNotNull("Canonical undo remains available outside the closed sheet", vm.journalUndo.value)
    }
}
