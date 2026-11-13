package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantErrorAnnouncementTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lateFailureAnnouncesOnlyGenericStatusAndKeepsComposerFocusAndRetry() {
        val failed = mutableStateOf(false)
        var retries = 0
        compose.setContent {
            MaterialTheme {
                val focus = remember { FocusRequester() }
                Column {
                    BasicTextField("synthetic private draft", {}, Modifier.testTag("composer").focusRequester(focus))
                    if (failed.value) ErrorBubble { retries++ }
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
        }
        compose.onNodeWithTag("composer").assertIsFocused()
        compose.runOnIdle { failed.value = true }
        val announced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onAllNodes(announced).assertCountEquals(1)
        compose.onNode(announced).assertTextEquals("Message non traité. Il est conservé.")
        compose.onNodeWithTag("composer").assertIsFocused()
        compose.onNodeWithTag("assistant-retry").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }
}
