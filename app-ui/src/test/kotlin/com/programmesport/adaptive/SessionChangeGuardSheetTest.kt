package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.programmesport.Block
import com.programmesport.ContentPack
import com.programmesport.OnDemandLocalFacts
import com.programmesport.SessionKind
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w400dp-h2400dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionChangeGuardSheetTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L

    @Test fun theSheetShowsTheBodyweightSessionBeforeStart() {
        val facts = OnDemandLocalFacts()
        val view = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, 45, true)
        val preview = SessionChange.preview(pack, view)!!
        val warm = preview.sections.first { it.block == Block.WARMUP }.steps.first().nameFr
        val cool = preview.sections.first { it.block == Block.COOLDOWN }.steps.first().nameFr
        var started = 0
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = facts,
                    bodyweightOnly = true,
                    onClose = {},
                    onStart = { _, _, _ -> started++ },
                    now = { now },
                )
            }
        }
        chooseStrength(45)
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-preview")).fetchSemanticsNodes().isNotEmpty()
        }
        assertText(warm)
        assertText(cool)
        assertText("Échauffement")
        assertText("Retour au calme")
        assertText("poids du corps")
        assertText("Charge :")
        compose.onNodeWithTag("session-change-block-WARMUP").assertExists()
        compose.onNodeWithTag("session-change-block-COOLDOWN").assertExists()
        compose.onNodeWithTag("session-change-estimated").assertExists()
        if (preview.estimatedMinutes != 45) {
            compose.onNodeWithTag("session-change-budget").assertTextContains("45", substring = true)
        }
        assertEquals(0, started)
    }

    @Test fun aRunSheetShowsThePaceBand() {
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, _ -> },
                    now = { now },
                )
            }
        }
        compose.onNodeWithTag("session-change-sport-run").performClick()
        compose.onNodeWithTag("session-change-minutes").performTextReplacement("30")
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) { textExists("km/h") }
        assertText("/km")
        assertText("Allure")
    }

    @Test fun changingDurationDropsThePendingResultAndALateAnswerCannotReplaceIt() {
        val hold = CompletableDeferred<Unit>()
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, _ -> },
                    now = { now },
                    propose = { proposalPack, proposalFacts, at, kind, minutes, bodyweight ->
                        if (minutes == 45) hold.await()
                        SessionChange.consult(proposalPack, proposalFacts, at, kind, minutes, bodyweight)
                    },
                )
            }
        }
        chooseStrength(45)
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { textExists("Préparation…") }
        compose.onNodeWithTag("session-change-minutes").performTextReplacement("20")
        compose.waitUntil(timeoutMillis = 5_000) { textExists("Voir la séance") }
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-estimated")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) { textExists("20 min") }
        hold.complete(Unit)
        compose.waitForIdle()
        assertText("20 min")
        assertTrue(compose.onAllNodesWithText("26 min", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Budget demandé : 45", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun closingTheSheetCancelsTheConsultationAndWritesNothing() {
        var open by mutableStateOf(true)
        val entered = AtomicInteger()
        val cancelled = AtomicInteger()
        val started = AtomicInteger()
        val hold = CompletableDeferred<Unit>()
        compose.setContent {
            if (open) {
                MaterialTheme {
                    SessionChangeSheetContent(
                        pack = pack,
                        facts = OnDemandLocalFacts(),
                        bodyweightOnly = false,
                        onClose = {},
                        onStart = { _, _, _ -> started.incrementAndGet() },
                        now = { now },
                        propose = { proposalPack, proposalFacts, at, kind, minutes, bodyweight ->
                            entered.incrementAndGet()
                            try {
                                hold.await()
                            } catch (cancelledJob: CancellationException) {
                                cancelled.incrementAndGet()
                                throw cancelledJob
                            }
                            SessionChange.consult(proposalPack, proposalFacts, at, kind, minutes, bodyweight)
                        },
                    )
                }
            }
        }
        try {
            compose.onNodeWithTag("session-change-sport-run").performClick()
            compose.onNodeWithTag("session-change-shortcut-45").performClick()
            compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
            compose.awaitOrDump("consultation réellement suspendue",10_000) { entered.get() == 1 }
            // The consultation is still suspended. Applying the close on the UI thread disposes the
            // sheet without waiting for that coroutine to become idle.
            compose.runOnUiThread { open = false }
            compose.awaitOrDump("fermeture recomposée et coroutine réellement annulée",10_000) { cancelled.get() == 1 }
            hold.complete(Unit)
            compose.waitForIdle()
            assertEquals(0, started.get())
            open = true
            compose.waitForIdle()
            assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-estimated")).fetchSemanticsNodes().size)
        } finally {
            compose.runOnUiThread {open=false}
            hold.complete(Unit)
            compose.waitForIdle()
        }
    }

    @Test fun aCalculationErrorLeavesTheSheetUsableAndARetryCanSucceed() {
        val fail = java.util.concurrent.atomic.AtomicBoolean(true)
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, _ -> },
                    now = { now },
                    propose = { proposalPack, proposalFacts, at, kind, minutes, bodyweight ->
                        if (fail.get()) throw IllegalStateException("calcul interrompu")
                        SessionChange.consult(proposalPack, proposalFacts, at, kind, minutes, bodyweight)
                    },
                )
            }
        }
        compose.onNodeWithTag("session-change-sport-run").performClick()
        compose.onNodeWithTag("session-change-shortcut-45").performClick()
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-error")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("session-change-error").assertTextContains("calcul interrompu", substring = true)
        compose.onNodeWithTag("session-change-consult").assertTextContains("Voir la séance", substring = true)
        fail.set(false)
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-estimated")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-error")).fetchSemanticsNodes().size)
    }

    @Test fun aSecondTapDoesNotStartTwiceAndAContextChangeClearsTheProposal() {
        var facts by mutableStateOf(OnDemandLocalFacts())
        val started = AtomicInteger()
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = facts,
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, _ -> started.incrementAndGet() },
                    now = { now },
                )
            }
        }
        chooseStrength(45)
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-start")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("session-change-start").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(1, started.get())
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-start")).fetchSemanticsNodes().size)
        facts = OnDemandLocalFacts(liveBenchmark = true)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-start")).fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-preview")).fetchSemanticsNodes().isEmpty()
        }
        assertEquals(1, started.get())
    }

    @Test fun keepingThePlannedSessionStillWritesNothing() {
        var started = 0
        var closed = 0
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = { closed++ },
                    onStart = { _, _, _ -> started++ },
                    now = { now },
                )
            }
        }
        compose.onNodeWithTag("session-change-sport-run").performClick()
        compose.onNodeWithTag("session-change-keep").performClick()
        assertEquals(0, started)
        assertEquals(1, closed)
    }

    @Test fun anExistingPainBecomingAnAlertRemovesTheDisplayedSessionBeforeAnotherGesture() {
        val pain = com.programmesport.Pain("SYNTHETIC-alert", "main", "central", 1, now - 60_000,
            "SYNTHETIC", emptySet(), until = now + 86_400_000)
        var facts by mutableStateOf(OnDemandLocalFacts(pain = listOf(pain),
            settings = com.programmesport.Settings(easyPace = 390)))
        var started = 0
        compose.setContent { MaterialTheme {
            SessionChangeSheetContent(pack, facts, false, {}, { _, _, _ -> started++ }, now = { now })
        } }
        compose.onNodeWithTag("session-change-sport-run").performClick()
        compose.onNodeWithTag("session-change-minutes").performTextReplacement("30")
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.awaitOrDump("proposition réelle avant le signe d'alerte", 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-preview")).fetchSemanticsNodes().size == 1 &&
                compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-start")).fetchSemanticsNodes().size == 1
        }
        compose.runOnIdle { facts = facts.copy(pain = listOf(pain.copy(redFlag = true))) }
        compose.awaitOrDump("la modification du journal retire l'ancien aperçu et son départ", 5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-preview")).fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-start")).fetchSemanticsNodes().isEmpty()
        }
        assertEquals(0, started)
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.awaitOrDump("nouvelle consultation refusée par le vrai moteur", 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-blockers")).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("session-change-blockers").assertTextContains("signe d'alerte", substring = true)
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-start")).fetchSemanticsNodes().isEmpty())
        assertEquals(0, started)
    }

    private fun chooseStrength(minutes: Int) {
        compose.onNodeWithTag("session-change-sport-strength").performClick()
        compose.onNodeWithTag("session-change-kind-STRENGTH").performClick()
        compose.onNodeWithTag("session-change-minutes").performTextReplacement(minutes.toString())
    }

    private fun assertText(value: String) {
        assertTrue("texte absent : $value", textExists(value))
    }

    private fun textExists(value: String) =
        compose.onAllNodesWithText(value, substring = true).fetchSemanticsNodes().isNotEmpty()
}
