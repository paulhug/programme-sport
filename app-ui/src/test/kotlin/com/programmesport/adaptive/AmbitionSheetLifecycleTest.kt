@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import android.app.Application
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real Material sheet state and composition. This does not claim a physical IME/Back replay. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class AmbitionSheetLifecycleTest {
    @get:Rule val compose = createComposeRule()
    private var open by mutableStateOf(true)
    private var writing by mutableStateOf(false)
    private var phrase by mutableStateOf("Courir un marathon en 3 h 15")
    private var closed = 0
    private lateinit var state: SheetState
    private lateinit var scope: CoroutineScope
    private lateinit var dismiss: () -> Unit

    private fun show() = compose.setContent {
        MaterialTheme {
            if (open) {
                val writingNow by rememberUpdatedState(writing)
                state = rememberModalBottomSheetState(skipPartiallyExpanded = true,
                    confirmValueChange = { it != SheetValue.Hidden || !writingNow })
                scope = rememberCoroutineScope()
                dismiss = rememberAmbitionSheetDismissal(state, writing) { closed++; open = false }
                ModalBottomSheet(onDismissRequest = dismiss, sheetState = state) {
                    OutlinedTextField(phrase, { phrase = it }, Modifier.fillMaxWidth().testTag("sheet-draft"))
                }
            }
        }
    }

    private fun awaitOpen() {
        compose.waitForIdle() // Apply the new dialog's measure/layout before awaiting its animation.
        try {
            compose.waitUntil(10_000) { ::state.isInitialized && state.currentValue == SheetValue.Expanded }
        } catch (failure: ComposeTimeoutException) {
            throw AssertionError("Sheet did not open: open=$open, closed=$closed, writing=$writing, " +
                "current=${if (::state.isInitialized) state.currentValue else null}, " +
                "target=${if (::state.isInitialized) state.targetValue else null}, " +
                "expandedAnchor=${if (::state.isInitialized) state.hasExpandedState else null}\n" +
                compose.onAllNodes(isRoot(), useUnmergedTree = true).printToString(), failure)
        }
    }
    private fun hideWithoutMaterialDismissCallback() = compose.runOnIdle { scope.launch { state.hide() } }

    @Test fun hiddenSheetRemovesTheDialogOnceAndKeepsTheTypedDraftForReopening() {
        show()
        awaitOpen() // Initial Hidden must not dismiss the sheet before its first presentation.
        assertEquals(0, closed)
        compose.onNodeWithTag("sheet-draft").performClick().performTextReplacement("Marathon : brouillon conservé")
        hideWithoutMaterialDismissCallback()
        compose.waitUntil(10_000) { !open }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals("Marathon : brouillon conservé", phrase)
        assertEquals(1, closed)
        compose.runOnIdle { dismiss() }
        assertEquals(1, closed)
        compose.runOnIdle { open = true }
        awaitOpen()
        compose.onNodeWithTag("sheet-draft").assertTextContains("Marathon : brouillon conservé")
        assertEquals(1, closed)
    }

    @Test fun canonicalWriteKeepsTheSheetOpenUntilTheWritingGuardAllowsDismissal() {
        show()
        awaitOpen()
        compose.runOnIdle { writing = true }
        compose.waitForIdle()
        compose.runOnIdle { dismiss() }
        hideWithoutMaterialDismissCallback()
        compose.waitForIdle()
        assertTrue(open)
        assertEquals(SheetValue.Expanded, state.currentValue)
        assertEquals(0, closed)
        compose.runOnIdle { writing = false }
        hideWithoutMaterialDismissCallback()
        compose.waitUntil(10_000) { !open }
        assertEquals(1, closed)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }

}
