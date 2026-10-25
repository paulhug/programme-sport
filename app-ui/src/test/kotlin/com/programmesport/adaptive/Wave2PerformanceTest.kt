package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Targeted local timings of real hosts, not Galaxy latency or a benchmark campaign. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@OptIn(ExperimentalTestApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class Wave2PerformanceTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private fun model() = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
    private fun history(): Snapshot {
        val now = System.currentTimeMillis()
        val activities = (0 until 1000).map { i -> Activity("SYNTHETIC-long-$i", "run", now - i * 86_400_000L, "UTC",
            duration = 1800 + i % 20L, distanceM = 5000.0, sources = listOf(Source(Origin.MANUAL, "Synthetic", at = now))) }
        val goals = (0 until 12).map { i -> Goal("SYNTHETIC-goal-$i", "Objectif $i", null, "run_5k", 1500.0, "s", 1.0,
            now + 90 * 86_400_000L, GoalStatus.ACTIVE, now, now) }
        return Snapshot(activities.map { Entry(it.id, it.id, "activity", it.at, it.at, "UTC", Codec.json.encodeToString(it)) } +
            goals.map { Entry(it.id, it.id, "goal", now, now, "UTC", Codec.json.encodeToString(it)) }, true)
    }
    private fun host(name: String, tag: String, content: @Composable (AppModel, Snapshot) -> Unit) {
        val vm = model(); val store = ViewModelStore().apply { put("model", vm) }
        val state = history(); var visible by mutableStateOf(true)
        try {
            val start = System.nanoTime()
            compose.setContent { MaterialTheme { if (visible) content(vm, state) } }
            compose.waitUntil(60_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
            println("WAVE2_TIMING path=$name activities=1000 goals=12 ready_ms=${(System.nanoTime() - start) / 1_000_000}")
        } finally { compose.runOnIdle { visible = false; store.clear() } }
    }
    @Test fun trainingOpening() = host("training", "training-home-next") { vm, state ->
        TrainingHomeHost(vm, state, {}, {}, {}, {}, {}, {}, {})
    }
    @Test fun programsWithLongHistory() = host("programs", "program-adaptive") { vm, state ->
        ProgramsHost(vm, state, {}, {}, {}, {})
    }
    @Test fun progressWithLongJournal() = host("progress", "progress-history") { vm, state ->
        Progress2027Host(vm.pack, state, {}, {}, {}, {})
    }
    @Test fun goalRoadmapWithLongJournal() {
        val vm = model(); val store = ViewModelStore().apply { put("model", vm) }
        val state = history(); var visible by mutableStateOf(true)
        try {
            val opened = System.nanoTime()
            compose.setContent { MaterialTheme { if (visible) CoachScreen(vm, state, {}, {}, {}, {}, {}, {}, state.goals.first().id) } }
            compose.waitUntil(60_000) { compose.onAllNodesWithText("VOTRE TRAJECTOIRE").fetchSemanticsNodes().isNotEmpty() }
            println("WAVE2_TIMING path=goal_roadmap activities=1000 goals=12 ready_ms=${(System.nanoTime() - opened) / 1_000_000}")
            compose.onNodeWithText("Cible visée").assertExists()
        } finally { compose.runOnIdle { visible = false; store.clear() } }
    }
    @Test fun calculationsRunOffMain() {
        var ready by mutableStateOf(false); var onMain: Boolean? = null
        compose.setContent { MaterialTheme {
            val result = computed("wave2-worker") { android.os.Looper.myLooper() == android.os.Looper.getMainLooper() }
            SideEffect { result.value?.let { onMain = it; ready = true } }
        } }
        compose.awaitOrDump("Résultat du calcul hors du fil principal", 10_000) { ready }
        assertEquals(false, onMain)
    }
    @Test fun runtimeAttachDetachAndAssistantLongThreadReconstruction() {
        val vm = model(); val store = ViewModelStore().apply { put("model", vm) }
        try {
            val runtime = vm.activeSession.runtime
            val baselineOwners = runtime.resourceCounts()["owners"]
            val start = System.nanoTime()
            repeat(1000) { runtime.detach(runtime.attach()) }
            println("WAVE2_TIMING path=runtime_attach_detach cycles=1000 elapsed_ms=${(System.nanoTime() - start) / 1_000_000}")
            assertEquals(baselineOwners, runtime.resourceCounts()["owners"])
            compose.repositoryFixture {
                vm.repo.reset()
                repeat(1000) { i ->
                    val turn = AssistantTurn("SYNTHETIC-long-turn-$i", "SYNTHETIC-long-thread", i.toLong() + 1000,
                        "Question ordinaire $i", "Réponse ordinaire de démonstration $i", "fixture", healthContextUsed = false)
                    vm.repo.put("assistant_turn", turn.id, Codec.json.encodeToString(turn), turn.at)
                }
            }
            val time = System.nanoTime()
            val reconstructed = compose.repositoryFixture { assistantConversation(vm.repo, Snapshot(vm.repo.current(), true), vm.pack, "SYNTHETIC-long-thread", System.currentTimeMillis()) }
            println("WAVE2_TIMING path=assistant_long_thread turns=1000 reconstruct_ms=${(System.nanoTime() - time) / 1_000_000}")
            assertEquals(1000, reconstructed.turnCount)
            assertTrue(reconstructed.replay.size <= AssistantConversationPrompt.REPLAYED_TURNS)
            assertTrue(reconstructed.replay.last().first.contains("Question ordinaire 999"))
            val snapshot = compose.repositoryFixture { Snapshot(vm.repo.current(), true) }
            compose.runOnIdle {
                vm.openAssistantConversation("SYNTHETIC-long-thread")
                vm.assistantViewports.save("SYNTHETIC-long-thread", AssistantViewport("SYNTHETIC-long-turn-980", 0, 40,
                    false, System.currentTimeMillis() - 3 * 86_400_000L))
            }
            val opened = System.nanoTime()
            compose.setContent { MaterialTheme { AssistantScreen(vm, snapshot, {}) } }
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Question ordinaire 999").fetchSemanticsNodes().isNotEmpty() }
            println("WAVE2_TIMING path=assistant_long_resume turns=1000 ready_ms=${(System.nanoTime() - opened) / 1_000_000}")
            compose.onNodeWithTag("assistant-return-to-reading").assertExists()
            repeat(2) { page ->
                compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText("Messages plus anciens"))
                compose.onNodeWithText("Messages plus anciens").performClick()
                val older="Question ordinaire ${940-page*20}"
                compose.waitUntil(20_000) { compose.onAllNodesWithText(older).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText(older))
                compose.onNodeWithText(older).assertIsDisplayed()
            }
        } finally { store.clear() }
    }
}
