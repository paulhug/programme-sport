package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalFormGestureJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun aRenderedSubmitCannotReviveAfterPauseButAnAlreadyStartedReceiptRemainsValid() {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }.also { it.registry.currentState = Lifecycle.State.RESUMED }
        var submit: ((String) -> Unit)? = null
        var accepted: (() -> Unit)? = null
        var writes = 0
        var closes = 0
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { MaterialTheme {
            JournalFormHost("synthetic", "Cette donnée", "source", "source", "source", { it },
                { closes++ }, {}, receiptSave = { expected, value, _, done ->
                    assertEquals("source", expected); assertEquals("source", value)
                    writes++; accepted = done
                }) { _, _, save -> SideEffect { submit = save }; Text("SYNTHETIC form") }
        } } }
        var old: ((String) -> Unit)? = null
        compose.runOnIdle { old = submit; owner.registry.currentState = Lifecycle.State.STARTED }
        compose.waitForIdle()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        compose.runOnIdle { old!!.invoke("source"); assertEquals(0, writes); submit!!.invoke("source"); assertEquals(1, writes) }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.runOnIdle { accepted!!.invoke() }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, closes); owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, closes); assertEquals(1, writes) }
    }
}
