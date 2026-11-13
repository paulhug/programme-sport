package com.programmesport.adaptive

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
import org.robolectric.annotation.GraphicsMode

/** Real Jour → shared NextSession review. A card click and preview never record a workout. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProactiveCoachJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun present(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 60_000) { present(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun dailyProposalOpensTheActualDurationAndDomainPreviewWithNoAutomaticWorkout() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val plan = model.pack.templates.first { it.id == "foundation" }
        val step = plan.steps.first { it.block == Block.MAIN }
        val performed = SetResult("SYNTHETIC-proactive-result", step.id, step.exercise, step.block,
            1, now - 30_000, Load(LoadKind.BODYWEIGHT), reps = 3, rir = 2)
        val source = SessionReducer.start("SYNTHETIC-proactive-source", plan, now - 60_000).copy(
            stage = Stage.ABORTED, actual = listOf(performed), finished = now - 1_000,
            corrections = listOf(SessionCorrection("SYNTHETIC-proactive-correction", "replace_set", now - 2_000, performed.id)))
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("session", source.id, Codec.json.encodeToString(Session.serializer(), source))
        }
        compose.awaitOrDump("navigation Jour", 20_000) { present("nav-today") }
        compose.onNodeWithTag("nav-today").performClick()
        compose.awaitOrDump("coach lit le réalisé synthétique", 60_000) {
            model.state.value.sessions.any { it.id == source.id } && present("proactive-daily-coach")
        }
        fun sports() = compose.repositoryFixture { model.repo.backup().entries.filter {
            it.kind in setOf("session", "activity", "decision", "goal", "test", "observation", "pain", "engagement", "equipment")
        } }
        val before = sports()
        tap("proactive-coach-review")
        compose.awaitOrDump("revue commune sans écran chat", 60_000) { present("assistant-next-session-sheet") }
        assertFalse(present("assistant-input"))
        assertEquals(before, sports())
        tap("assistant-next-duration-30")
        tap("next-sport-session-preview")
        compose.awaitOrDump("proposition moteur de la prochaine séance", 60_000) { present("assistant-next-preview") }
        assertEquals(before, sports())
        assertNull(compose.repositoryFixture { Snapshot(model.repo.current(), true).live })
        assertEquals(source, compose.repositoryFixture { Snapshot(model.repo.current(), true).sessions.single { it.id == source.id } })
        // Starting remains a separate explicit gesture on the shared domain confirmation.
        compose.onNodeWithTag("assistant-next-session-start").assertExists()
    }
}
