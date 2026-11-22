package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w360dp-h900dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AutomaticJournalRecoveryPanelTest {
    @get:Rule val compose = createComposeRule()

    private val points = listOf(
        JournalRecoveryPointView("/private/SYNTHETIC-first-secret.backup", "3 novembre 2026 à 09 h 14", "18 activités et 3 objectifs."),
        JournalRecoveryPointView("content://SYNTHETIC-private/second-secret", "2 novembre 2026 à 18 h 42", "16 activités et 2 objectifs."),
    )

    private fun show(
        points: () -> List<JournalRecoveryPointView>?,
        busy: () -> Boolean = { false },
        error: () -> String? = { null },
        fontScale: Float = 1f,
        onLoad: () -> Unit,
        onInspect: (String) -> Unit,
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                MaterialTheme {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        AutomaticJournalRecoveryPanel(points(), busy(), error(), onLoad, onInspect)
                    }
                }
            }
        }
    }

    @Test fun consultationRequiresAGestureAndOnlyTheChosenOpaqueIdReachesInspection() {
        var shown by mutableStateOf<List<JournalRecoveryPointView>?>(null)
        var loads = 0
        val inspected = mutableListOf<String>()
        show(points = { shown }, onLoad = { loads++; shown = points }, onInspect = inspected::add)
        compose.runOnIdle { assertEquals(0, loads); assertTrue(inspected.isEmpty()) }
        compose.onNodeWithText("Examiner cet état").assertDoesNotExist()
        compose.onNodeWithTag("journal-recovery-load").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText(points[1].whenFr).performScrollTo().assertIsDisplayed()
        points.forEach { compose.onNodeWithText(it.id, substring = true).assertDoesNotExist() }
        compose.onNodeWithTag("journal-recovery-inspect-1").performScrollTo().assertIsEnabled().assertHasClickAction()
            .assertContentDescriptionEquals("Examiner cet état : ${points[1].whenFr}").performClick()
        compose.runOnIdle { assertEquals(1, loads); assertEquals(listOf(points[1].id), inspected) }
        compose.onNodeWithText("Restaurer cet état").assertDoesNotExist()
    }

    @Test fun busyDisablesConsultationAndInspectionUntilTheCallerCompletesItsOperation() {
        var busy by mutableStateOf(true)
        var loads = 0
        val inspected = mutableListOf<String>()
        show(points = { points.take(1) }, busy = { busy }, onLoad = { loads++ }, onInspect = inspected::add)
        compose.onNodeWithTag("journal-recovery-busy").assertExists()
        compose.onNodeWithTag("journal-recovery-load").performScrollTo().assertIsNotEnabled().performClick()
        compose.onNodeWithTag("journal-recovery-inspect-0").performScrollTo().assertIsNotEnabled().performClick()
        compose.runOnIdle { assertEquals(0, loads); assertTrue(inspected.isEmpty()); busy = false }
        compose.onNodeWithTag("journal-recovery-inspect-0").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf(points[0].id), inspected); assertEquals(0, loads) }
    }

    @Test fun emptyAndErrorStatesStayReadableAndRetryNeverDisplaysTechnicalDiagnostics() {
        var error by mutableStateOf<String?>(null)
        var loads = 0
        val secret = "C:\\private\\SYNTHETIC-key-token\\journal.backup"
        show(points = { emptyList() }, error = { error }, onLoad = { loads++; error = null },
            onInspect = { fail("An empty or failed list cannot inspect an identity") })
        compose.onNodeWithTag("journal-recovery-empty").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Examiner cet état").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, loads); error = secret }
        compose.onNodeWithTag("journal-recovery-error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(secret, substring = true).assertDoesNotExist()
        compose.onNodeWithTag("journal-recovery-retry").performScrollTo().assertIsEnabled().assertHasClickAction().performClick()
        compose.onNodeWithTag("journal-recovery-empty").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, loads) }
    }

    @Test fun twiceTheTextSizeKeepsTheActionsWholeAndReachable() {
        val inspected = mutableListOf<String>()
        show(points = { points.take(1) }, fontScale = 2f, onLoad = {}, onInspect = inspected::add)
        for (label in listOf("Consulter les états précédents", "Examiner cet état")) {
            val node = compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue("$label has its actual layout", layouts.isNotEmpty())
            assertTrue("$label is not clipped: " + layouts.joinToString { "size=${it.size}, paragraph=${it.multiParagraph.width}x${it.multiParagraph.height}, lines=${it.lineCount}, width=${it.didOverflowWidth}, height=${it.didOverflowHeight}" },
                layouts.all { !it.didOverflowWidth && !it.didOverflowHeight })
        }
        compose.onNodeWithTag("journal-recovery-inspect-0").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf(points[0].id), inspected) }
    }
}
