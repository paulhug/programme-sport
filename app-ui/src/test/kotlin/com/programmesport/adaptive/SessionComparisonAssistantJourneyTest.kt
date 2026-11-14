package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Vrai SportApp : bilan → contexte Assistant → durée explicite → revue moteur → départ confirmé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionComparisonAssistantJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun present(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 60_000) { present(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun aCorrectedPartialSessionLeadsToAReviewedNextSessionWithoutRewritingTheSource() {
        val model = vm()
        val zone = ZoneId.systemDefault()
        val start = LocalDate.now(zone).minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val step = Step("SYNTHETIC-work", "squat", Block.MAIN, 3, reps = 8, rest = 120, instruction = "", purpose = "")
        val body = Step("SYNTHETIC-body", "wall_pushup", Block.MAIN, 2, reps = 10, rest = 60, instruction = "", purpose = "")
        val plan = Plan("SYNTHETIC-plan", "Force partielle synthétique", "strength", listOf(step, body))
        val records = listOf(
            SetResult("SYNTHETIC-loaded", step.id, step.exercise, step.block, 1, start,
                Load(LoadKind.BAR_TOTAL, 40.0, tare = 20.0), reps = 6, rpe = 9.0),
            SetResult("SYNTHETIC-bodyweight", body.id, body.exercise, body.block, 1, start + 180_000,
                Load(LoadKind.BODYWEIGHT), reps = 10, rir = 2),
        )
        val source = Session("SYNTHETIC-comparison-source", plan, start, null, stage = Stage.ABORTED,
            actual = records, finished = start + 1_800_000,
            corrections = listOf(SessionCorrection("SYNTHETIC-edit", ActionKind.EDIT_RESULT.name, start + 1_700_000, records.first().id)))
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("session", source.id, Codec.json.encodeToString(source))
            model.repo.put("activity", source.id, Codec.json.encodeToString(Activity(source.id, "strength", start, zone.id,
                duration = 1_800, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)), sets = records,
                targets = plan.steps, state = ActivityState.PARTIAL, corrected = true)))
        }
        compose.awaitOrDump("source synthétique rendue", 20_000) { model.state.value.sessions.any { it.id == source.id } }
        fun sports() = compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "goal", "test", "observation", "pain", "engagement", "equipment")
        } }
        val before = sports()
        compose.openProductDestination("training")
        tap("training-home-recent-${source.id}")
        tap("session-comparison-ask-${step.id}")
        await("assistant-input")
        compose.onNodeWithTag("assistant-selected-context").assertExists()
        compose.onNodeWithTag("assistant-input").assertTextContains("À partir de cette séance, prépare une prochaine séance", substring = true)
        // Le retour mène au bilan exact, pas à une autre séance ni à un écran vide.
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        await("training-recap")
        assertEquals(before, sports())
        tap("session-comparison-ask-${step.id}")
        tap("assistant-send")
        tap("assistant-action-review")
        await("assistant-next-session-sheet")
        assertEquals(before, sports())
        compose.onNodeWithTag("assistant-next-session-start").assertDoesNotExist()
        tap("assistant-next-duration-45")
        tap("next-sport-session-preview")
        await("assistant-next-preview")
        assertEquals(before, sports())
        val turn = compose.repositoryFixture { model.repo.conversation(model.assistantConversation.value).last() }
        assertEquals(AssistantContextSelection(kind = "session", id = source.id, reading = "exercise:${step.exercise}"), turn.selectedContext)
        tap("assistant-next-session-start")
        compose.awaitOrDump("nouvelle séance confirmée", 30_000) { model.state.value.live?.id?.let { it != source.id } == true && !model.busy.value }
        val retained = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
        assertEquals(source, retained.sessions.single { it.id == source.id })
        assertEquals(records, retained.activities.single { it.id == source.id }.sets)
        assertTrue(requireNotNull(retained.live).actual.isEmpty())
        assertNull(requireNotNull(retained.live).finished)
    }
}
