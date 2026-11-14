package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Real Studio/VM/repository. Existing repository contention delays the explicit close write. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class StudioCloseDraftOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun typingDuringTheRequestedCloseWriteKeepsTheNewDraftOpenAndDurable() {
        val model = AppModel(ApplicationProvider.getApplicationContext<Application>())
        val models = ViewModelStore().apply { put("studio-close", model) }
        val gateOwner = Any()
        var gate: Mutex? = null
        var shown by mutableStateOf(true)
        var dismissals = 0
        val original = WorkoutDraft(name = "SYNTHETIC before close", steps = listOf(
            Step("synthetic-close-push", "pushup", Block.MAIN, 2, reps = 6, rest = 30, rir = 4,
                instruction = "Geste contrôlé.", purpose = "Choix personnel.")))
        val newerName = "SYNTHETIC typed while closing"
        try {
            compose.repositoryFixture {
                model.repo.reset()
                model.repo.put(WorkoutStudio.DRAFT, WorkoutStudio.CURRENT, Codec.json.encodeToString(WorkoutDraft.serializer(), original))
                model.state.first { it.loaded && it.values<WorkoutDraft>(WorkoutStudio.DRAFT).singleOrNull() == original }
            }
            compose.setContent { MaterialTheme {
                val state by model.state.collectAsState()
                if (shown) Builder(model, state, { dismissals++; shown = false }, preview = { fail("Closing must not prepare a session") })
            } }
            compose.awaitOrDump("real Studio has the seeded independent draft") {
                !model.busy.value && compose.onAllNodesWithTag("studio-close").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithText("Nom de la séance").performScrollTo().assertTextContains(original.name)
            gate = ReflectionHelpers.getField<Mutex>(model.repo, "mutex")
            compose.repositoryFixture { requireNotNull(gate).lock(gateOwner) }
            // Close is a fixed header action, not a descendant of the content scroller.
            compose.onNodeWithTag("studio-close").performScrollTo().assertIsDisplayed().assertIsEnabled()
                .performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.awaitOrDump("the actual close persistence is admitted and waiting") { model.busy.value }
            compose.onNodeWithText("Nom de la séance").performScrollTo().performTextReplacement(newerName)
            compose.onNodeWithText("Nom de la séance").assertTextContains(newerName)
            compose.runOnIdle { assertTrue("The new text must be accepted while the original close is still pending", model.busy.value); assertEquals(0, dismissals) }
            requireNotNull(gate).unlock(gateOwner)
            compose.awaitOrDump("the original close callback has finished") { !model.busy.value }
            compose.waitForIdle()
            compose.onNodeWithTag("studio").assertExists()
            compose.runOnIdle { assertEquals("An old close acknowledgement cannot discard newer typing", 0, dismissals); assertTrue(shown) }
            compose.onNodeWithText("Nom de la séance").assertTextContains(newerName)
            compose.awaitOrDump("the retained newer draft is automatically saved by the actual Studio") {
                !model.busy.value && model.state.value.values<WorkoutDraft>(WorkoutStudio.DRAFT).singleOrNull()?.name == newerName
            }
            val saved = compose.repositoryFixture {
                model.repo.currentKinds(setOf(WorkoutStudio.DRAFT)).single { it.entity == WorkoutStudio.CURRENT }
            }
            assertEquals(original.copy(name = newerName), Codec.json.decodeFromString(WorkoutDraft.serializer(), saved.payload))
            compose.onNodeWithTag("studio-close").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            compose.awaitOrDump("a new explicit close succeeds after the newer draft is saved") { !shown && !model.busy.value }
            compose.onNodeWithTag("studio").assertDoesNotExist()
            assertEquals(1, dismissals)
            assertTrue(compose.repositoryFixture { model.repo.current().none { it.kind in setOf("session", "activity") } })
        } finally {
            gate?.let { if (it.holdsLock(gateOwner)) it.unlock(gateOwner) }
            compose.runOnIdle { models.clear() }
        }
    }
}
