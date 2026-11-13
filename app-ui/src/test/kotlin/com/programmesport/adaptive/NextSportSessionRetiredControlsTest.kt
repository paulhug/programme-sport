package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.training.NextSportSessionBinding
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SDK tests written for CI. Real solver scenes, including disposal while the parent lease stays current. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = TestSportApplication::class)
class NextSportSessionRetiredControlsTest {
    @get:Rule val compose = createComposeRule()
    private fun scene() = NextSportSessionBinding.of(ContentPack.load(),
        Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings()),
        1_800_000_000_000, null, 45, zone = ZoneOffset.UTC)
    private fun action(tag: String): () -> Boolean {
        val raw = requireNotNull(compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        return { try { raw() } catch (_: IllegalStateException) { false } }
    }

    @Test fun pendingRecalculationRetiresTheOldPreviewEvenWithTheSameParentGestureLease() {
        val scene = scene()
        val visible = mutableStateOf(true)
        var opened = 0
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalTrainingGestureCurrent provides { true }) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (visible.value) NextSportSession2027(scene, onPreview = { _, _ -> opened++ })
                }
            }
        } }
        compose.onNodeWithTag("next-sport-session-preview").performScrollTo()
        val oldPreview = action("next-sport-session-preview")
        compose.runOnIdle { visible.value = false }
        compose.onNodeWithTag("next-sport-session-preview").assertDoesNotExist()
        compose.runOnIdle { oldPreview() }
        assertEquals(0, opened)
        compose.runOnIdle { visible.value = true }
        compose.onNodeWithTag("next-sport-session-preview").performScrollTo().performClick()
        assertEquals(1, opened)
        compose.runOnIdle { oldPreview() }
        assertEquals(1, opened)
    }

    @Test fun aPreviouslyEnabledCallbackCannotOpenOrChangeTheDurationWhileBusy() {
        val scene = scene()
        val busy = mutableStateOf(false)
        val opened = mutableListOf<Int>()
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalTrainingGestureCurrent provides { true }) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    NextSportSession2027(scene, busy = busy.value, onPreview = { _, minutes -> opened += minutes })
                }
            }
        } }
        val oldChoice = action("next-sport-session-choice-30")
        compose.onNodeWithTag("next-sport-session-preview").performScrollTo()
        val oldPreview = action("next-sport-session-preview")
        compose.runOnIdle { busy.value = true }
        compose.runOnIdle { oldChoice(); oldPreview() }
        assertTrue(opened.isEmpty())
        compose.runOnIdle { busy.value = false }
        compose.onNodeWithTag("next-sport-session-preview").performScrollTo().performClick()
        assertEquals(listOf(45), opened)
    }
}
