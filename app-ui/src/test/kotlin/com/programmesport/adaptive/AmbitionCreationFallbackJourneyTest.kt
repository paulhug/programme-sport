package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import java.util.concurrent.CopyOnWriteArrayList
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** Rendered atelier + real controller/Room. Synthetic model availability, no model quality/Android process-death claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 1.5f, application = TestSportApplication::class)
class AmbitionCreationFallbackJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun offlineRetryAndRecreationKeepThePhraseThreeQuestionBudgetAndDeterministicPreview() {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val repo = Repository(db)
        val pack = ContentPack.load()
        val calls = AtomicInteger()
        val errors = CopyOnWriteArrayList<String>()
        val controller = AmbitionAtelierController(scope, repo, pack, object : AmbitionDraftPersistence {
            @Volatile var value: AmbitionDraft? = null
            override fun load() = value
            override fun save(draft: AmbitionDraft) { value = draft }
            override fun clear() { value = null }
        }, {}, { synchronized(errors) { errors += it } }, {
            if (calls.incrementAndGet() == 1) throw IOException("SYNTHETIC offline model")
            "{\"goals\":[]}"
        }, modelDebounceMillis = 0)
        try {
            compose.repositoryFixture {
                repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                    weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))))
                pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
            }
            val restoration = StateRestorationTester(compose)
            restoration.setContent { MaterialTheme {
                val scene by controller.presentation.collectAsState()
                val model by controller.modelState.collectAsState()
                val modelReading by controller.modelReading.collectAsState()
                val busy by controller.busy.collectAsState()
                var open by rememberSaveable { mutableStateOf(true) }
                var answered by rememberSaveable { mutableStateOf(emptyList<String>()) }
                val creationState = rememberSaveableStateHolder()
                if (open) creationState.SaveableStateProvider("creation") { AmbitionAtelier2027(scene, controller::edit, controller::confirmUnderstanding, controller::showStep,
                    { controller.closeEditor(); open = false }, {}, controller::prepareAdoption, compactCreation = true,
                    modelReading = modelReading, creationBusy = busy, localReadState = model, onRetryLocalRead = controller::retryModelRead,
                    creationQuestionIds = answered, onCreationQuestionAnswered = { answered = answered + it }) }
                else TextButton({ controller.openCreation(); open = true }) { Text("Créer") }
            } }
            val phrase = "Je veux faire 140 kg au développé couché ; 25 tractions ; 100 pompes ; améliorer mon grip"
            compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
            compose.awaitOrDump("optional offline status") { compose.onAllNodesWithTag("ambition-model-unavailable").fetchSemanticsNodes().isNotEmpty() }
            repeat(3) { compose.onNodeWithText("Passer cette question").performScrollTo().performClick() }
            compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
            compose.onNodeWithTag("ambition-model-retry").performScrollTo().performClick()
            compose.awaitOrDump("owned model retry") { controller.modelState.value == AmbitionLocalReadState.READY }
            assertEquals(2, calls.get())
            compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
            compose.onNodeWithTag("ambition-creation-advanced").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-steps").assertExists()
            compose.onNodeWithTag("ambition-close").performScrollTo().performClick()
            compose.onNodeWithText("Créer").performClick()
            compose.awaitOrDump("Create returns to its phrase, not the saved advanced tab") {
                compose.onAllNodesWithTag("ambition-phrase").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("ambition-steps").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("ambition-phrase").performScrollTo().assertTextContains(phrase)
            compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
            compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().assertIsEnabled().performClick()
            compose.awaitOrDump("deterministic preview stays available") {
                !controller.busy.value && compose.onAllNodesWithTag("ambition-path-summary").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(phrase, controller.presentation.value.phrase)
            assertNull(controller.action.value)
            compose.repositoryFixture {
                assertTrue(repo.currentKinds(setOf("goal", "activity", "test", "session", "observation")).isEmpty())
            }
            assertTrue(errors.toString(), synchronized(errors) { errors.isEmpty() })
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            db.close()
        }
    }
}
