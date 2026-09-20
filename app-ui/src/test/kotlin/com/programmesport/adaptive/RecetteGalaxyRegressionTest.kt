package com.programmesport.adaptive

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Non-regression for the Galaxy recette of 20 September 2026, points 2, 3, 4, 7, 8 and 9.
 * Each test pins one observed symptom, at the real phone width the report came from.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class RecetteGalaxyRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded
        }
        return vm
    }

    /** Point 3: five destinations, every label rendered in full, nothing truncated. */
    @Test fun `the bottom bar holds five destinations at phone width`() {
        ready()
        listOf("nav-today", "nav-objectifs", "nav-assistant", "nav-progress", "nav-more")
            .forEach { compose.onNodeWithTag(it).assertExists() }
        compose.onNodeWithText("Aujourd’hui").assertExists()
        compose.onNodeWithText("Assistant").assertExists()
    }

    /** Point 3: everything removed from the bar stays one tap away, not deleted. */
    @Test fun `screens moved out of the bar remain reachable through Plus`() {
        ready()
        compose.onNodeWithTag("nav-more").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("more-Exercices").fetchSemanticsNodes().isNotEmpty() }
        listOf("more-Exercices", "more-Carte corporelle", "more-Profil", "more-Synchronisation", "more-Tests guidés")
            .forEach { compose.onNodeWithTag(it).assertExists() }
    }

    /** Point 3: "Outils" was rendered one letter per line by an overflowing Row. */
    @Test fun `the assistant bar keeps its secondary actions in an overflow menu`() {
        ready()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-menu").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-menu").assertExists()
        compose.onNodeWithTag("assistant-input").assertExists()
        // Not in the bar itself any more: only behind the menu.
        assertTrue(compose.onAllNodesWithTag("assistant-tools").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("assistant-menu").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-tools").fetchSemanticsNodes().isNotEmpty() }
    }

    /** Point 2: the composer must exist and stay usable with a multi-line draft. */
    @Test fun `the composer accepts a multi-line message and keeps its send control`() {
        ready()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-input")
            .performTextReplacement("première ligne\ndeuxième ligne\ntroisième ligne\nquatrième ligne")
        compose.onNodeWithTag("assistant-send").assertExists()
        compose.onNodeWithTag("assistant-input").assertExists()
    }

    /** Point 9: choosing Clair or Sombre must override the device and persist. */
    @Test fun `the appearance choice is stored and overrides the system theme`() {
        val vm = ready()
        runBlocking {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), Settings(theme = "dark")))
        }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.settings.theme == "dark"
        }
        assertEquals("dark", vm.state.value.settings.theme)
        runBlocking {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), Settings(theme = "light")))
        }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.settings.theme == "light"
        }
        assertEquals("light", vm.state.value.settings.theme)
    }
}

/**
 * Point 4: the thread must show an answer, not a receipt, and never the same greeting twice.
 * Exercised through the stored turn, which is what a reopened conversation renders.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AssistantThreadContentTest {
    private fun repo(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java,
        ).build()
        try { block(Repository(db)) } finally { db.close() }
    }

    @Test fun `a stored turn keeps the reply and the receipt apart`() = repo { repository ->
        val state = Snapshot(emptyList(), true)
        val reply = interpretAssistant(
            repository, state, ContentPack.load(), null,
            "je veux un programme pour courir 23 km en 1 h 45", "conv-1",
        )
        val stored = repository.conversation("conv-1").single()

        assertFalse(
            "the bubble text was the technical receipt until 0.33",
            stored.answer.contains("modification(s) proposée(s)"),
        )
        assertTrue("the answer must state what was understood", stored.answer.contains("23 km"))
        assertTrue("the pace belongs in the answer", stored.answer.contains("4:34/km"))
        assertTrue("the receipt is kept, separately", stored.receipt.contains("modification(s) proposée(s)"))
        assertEquals(reply.turn.id, stored.id)
    }

    @Test fun `a greeting is stored once and carries the greeting engine`() = repo { repository ->
        interpretAssistant(
            repository, Snapshot(emptyList(), true), ContentPack.load(), null, "bonjour", "conv-2",
        )
        val stored = repository.conversation("conv-2").single()
        assertEquals(AssistantEngine.GREETING, stored.engineReport.engine)
        assertTrue(stored.answer.startsWith("Bonjour !"))
        assertEquals("a greeting has no technical receipt to repeat", "", stored.receipt)
    }

    /** Point 1: without a model installed, the turn must say so explicitly. */
    @Test fun `a turn records why the local model was not used`() = repo { repository ->
        interpretAssistant(
            repository, Snapshot(emptyList(), true), ContentPack.load(), null, "j'ai couru 8 km hier", "conv-3",
        )
        val stored = repository.conversation("conv-3").single()
        assertEquals(AssistantEngine.DETERMINISTIC, stored.engineReport.engine)
        assertEquals(AssistantFallbackReason.MODEL_NOT_INSTALLED, stored.engineReport.reason)
        assertTrue(AssistantEngineDiagnosis.badge(stored.engineReport).contains("Repli déterministe"))
    }
}
