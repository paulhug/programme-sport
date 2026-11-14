package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK written only: whole phrase rejection -> original text after rotation -> preview -> separate real write. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class QuickPhraseAdmissionMainJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    private val app get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestSportApplication>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 45000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.assertIsEnabled().performClick()
    }
    private fun click(tag: String): () -> Boolean {
        val raw = requireNotNull(compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        return { try { raw() } catch (_: IllegalStateException) { false } }
    }
    private fun entries() = compose.repositoryFixture { app.repo.backup().entries }

    @Test fun invalidNumericSuffixAndCompositeRestCannotReuseAnOlderPreviewOrDeclareAnythingAcrossRotation() {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val step = Step("SYNTHETIC-phrase-work", "bench", Block.MAIN, 3, reps = 8, rest = 90,
            load = Load(LoadKind.BAR_TOTAL, 55.125, "bar20", 20.125), instruction = "", purpose = "")
        val plan = Plan("SYNTHETIC-phrase-plan", "Saisie exacte", "strength", listOf(step), calibration = true)
        val source = SessionReducer.start("SYNTHETIC-phrase-source", plan, clock.wall, clock)
        compose.repositoryFixture {
            model.repo.reset()
            val gear = model.pack.equipment.single { it.id == "bar20" }.copy(confirmed = true, tare = 20.125,
                values = listOf(20.125, 50.125, 55.125, 60.125))
            model.repo.put("equipment", gear.id, Codec.json.encodeToString(gear), clock.wall)
            model.repo.start(source, Decision("SYNTHETIC-phrase-start", clock.wall, plan.id, emptyList()))
        }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.openProductDestination("training")
        compose.awaitOrDump("séance visible") { has("training-live") || has("live-session-bar") }
        if (!has("training-live")) tap("live-session-bar")
        await("training-validate")
        val oldValidate = click("training-validate")
        tap("training-phrase-open")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextReplacement("8 à 60,125 kg, RPE 7")
        await("training-phrase-preview")
        val oldReport = click("training-phrase-apply")
        compose.onNodeWithTag("training-validate").assertIsNotEnabled()
        val before = entries()
        val bad = listOf("7,5 répétitions à 60 kg", "8 à 50,0625 kg, RPE 7,5", "8 à 60 kg, repos 1 min 30 s",
            "8 à 60 kg, RPE 7 à 8", "8 à 60 kg, pas RPE 7", "8 à 60 kg, RPE 7,5, RIR 2")
        for (phrase in bad) {
            compose.onNodeWithTag("training-phrase-input").performScrollTo().performTextReplacement(phrase)
            compose.onNodeWithTag("training-phrase-refused").performScrollTo().assertExists()
            compose.onNodeWithTag("training-phrase-preview").assertDoesNotExist()
            compose.onNodeWithTag("training-phrase-apply").assertIsNotEnabled()
            compose.onNodeWithTag("training-validate").assertIsNotEnabled()
            compose.runOnUiThread { oldReport(); oldValidate() }
            compose.waitForIdle()
            assertEquals(before, entries())
            assertTrue(model.state.value.live!!.actual.isEmpty())
            compose.onNodeWithTag("training-phrase-input").performScrollTo().assertTextContains(phrase)
        }
        compose.activityRule.scenario.recreate()
        await("training-phrase-input")
        compose.onNodeWithTag("training-phrase-input").performScrollTo().assertTextContains(bad.last())
        compose.onNodeWithTag("training-phrase-refused").assertExists()
        compose.onNodeWithTag("training-phrase-apply").assertIsNotEnabled()
        assertEquals(before, entries())
        compose.onNodeWithTag("training-phrase-input").performScrollTo()
            .performTextReplacement("7 à 50,125 kg, RPE 7,5, repos 1,5 min")
        compose.onNodeWithTag("training-phrase-preview").performScrollTo()
            .assertTextContains("Répétitions : 7", substring = true)
            .assertTextContains("50,125 kg", substring = true)
            .assertTextContains("RPE : 7,5", substring = true)
            .assertTextContains(HumanDuration.seconds(90, HumanDuration.Precision.SECONDS), substring = true)
        compose.runOnUiThread { oldReport(); oldValidate() }
        compose.waitForIdle()
        assertEquals(before, entries())
        tap("training-phrase-apply")
        val modelAfterRotation = vm()
        assertEquals(before, entries())
        assertTrue(modelAfterRotation.state.value.live!!.actual.isEmpty())
        compose.onNodeWithTag("training-load-input").performScrollTo().assertTextContains("50,125")
        tap("training-validate")
        compose.awaitOrDump("une seule déclaration réelle") { !modelAfterRotation.busy.value && modelAfterRotation.state.value.live?.actual?.size == 1 }
        val saved = compose.repositoryFixture { Snapshot(app.repo.current(), true).sessions.single { it.id == source.id } }
        val actual = saved.actual.single()
        assertEquals(step.id, actual.step); assertEquals(step.exercise, actual.exercise)
        assertEquals(step.load.copy(kg = 50.125), actual.load)
        assertEquals(7, actual.reps); assertEquals(7.5, actual.rpe!!, 0.0); assertEquals(90, actual.realRest)
        assertNull(actual.rir); assertNull(actual.seconds); assertNull(actual.distanceM)
        assertEquals(1, saved.timelineActions.count { it.kind == ActionKind.VALIDATE })
        assertEquals(plan, saved.plan)
    }
}
