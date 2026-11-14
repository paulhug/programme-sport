package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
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

/** Actual D52 presentation/frame timer; no MapView, SDK callback, pixels or D50 admission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp-night", fontScale = 2f,
    application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapOpeningPresentationJourneyTest {
    @get:Rule val compose = createComposeRule()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    /** Observe the actual timer only. This collector never requests a frame or changes UI state. */
    private class TimingTrace(private val observerEnabled: Boolean) {
        private data class Bucket(var count: Long, val first: MapOpeningTimingSample, var last: MapOpeningTimingSample)
        private var phase = "LAYOUT"
        private val buckets = linkedMapOf<String, Bucket>()
        private val boundaries = mutableListOf<String>()
        private var dropped = 0L
        private data class AppliedInput(val visible: Boolean, val initialized: Boolean, val focused: Boolean)
        private var applied: AppliedInput? = null
        private var appliedCount = 0L
        @Synchronized fun begin(name: String) { phase = name }
        @Synchronized fun fixtureApplied(visible: Boolean, initialized: Boolean, focused: Boolean) {
            applied = AppliedInput(visible, initialized, focused)
            appliedCount++
        }
        @Synchronized fun inputsApplied(visible: Boolean, initialized: Boolean): Boolean =
            applied == AppliedInput(visible, initialized, true)
        @Synchronized fun observed(event: MapOpeningTimingEvent, visible: Boolean,
            lifecycle: Lifecycle.State, initialized: Boolean = false): Boolean {
            val sample = buckets["$phase/$event"]?.last ?: return false
            return sample.visible == visible && sample.lifecycle == lifecycle && sample.initialized == initialized &&
                sample.active == visible && sample.inWindow && sample.focused
        }
        @Synchronized fun mark(name: String, frameMs: Long, input: String) {
            phase = name
            if (boundaries.size < 16) boundaries += "$name frameMs=$frameMs $input"
        }
        @Synchronized fun record(sample: MapOpeningTimingSample) {
            val key = "$phase/${sample.event}"
            val old = buckets[key]
            if (old != null) { old.count++; old.last = sample }
            else if (buckets.size < 64) buckets[key] = Bucket(1, sample, sample)
            else dropped++
        }
        @Synchronized fun render(): String = buildString {
            appendLine("actualTimerObserverEnabled=$observerEnabled; fixtureSideEffects=$appliedCount; lastComposedInput=$applied")
            appendLine("VIRTUAL-FRAME INPUT BOUNDARIES: ${boundaries.joinToString("; ")}")
            appendLine("ACTUAL TIMER CALLBACKS, latest buckets first; dropped=$dropped")
            buckets.entries.toList().asReversed().forEach { (key, value) ->
                appendLine("$key count=${value.count} first=${value.first} last=${value.last}")
            }
        }.take(16_384)
    }

    private fun displayedWithGeometry(text: String, sibling: String) {
        val node = compose.onNodeWithText(text)
        try { node.performScrollTo().assertIsDisplayed() } catch (failure: AssertionError) {
            fun geometry(target: SemanticsNodeInteraction): String = runCatching {
                "clippedPx=${target.fetchSemanticsNode().boundsInRoot}, unclippedDp=${target.getUnclippedBoundsInRoot()}"
            }.getOrElse { "unavailable:${it.javaClass.simpleName}" }
            fun textLayout(target: SemanticsNodeInteraction): String = runCatching {
                val layouts = mutableListOf<TextLayoutResult>()
                target.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                layouts.take(2).joinToString { "size=${it.size}, lines=${it.lineCount}, overflow=${it.hasVisualOverflow}" }
            }.getOrElse { "unavailable:${it.javaClass.simpleName}" }
            val siblingNode = compose.onNodeWithText(sibling)
            val tree = runCatching {
                compose.onNodeWithTag("d52-viewport").printToString(maxDepth = 12).take(8_192)
            }.getOrElse { "unavailable:${it.javaClass.simpleName}" }
            throw AssertionError("D52 synthetic presentation at frameMs=${compose.mainClock.currentTime}: " +
                "text ${geometry(node)}, layout=${textLayout(node)}; " +
                "sibling ${geometry(siblingNode)}, layout=${textLayout(siblingNode)}; " +
                "viewport ${geometry(compose.onNodeWithTag("d52-viewport"))}; " +
                "overlay ${geometry(compose.onNodeWithTag("map-opening-unavailable"))}\n$tree", failure)
        }
    }

    @Test fun onlyVisibleResumedTimeRevealsTheMessageAndTheCurrentLateReadyClearsIt() = journey(observerEnabled = true)

    @Test fun defaultNullObserverUsesAppliedVisibleTimeAndClearsOnLateCurrentReadiness() = journey(observerEnabled = false)

    private fun journey(observerEnabled: Boolean) {
        val visible = mutableStateOf(true)
        val initialized = mutableStateOf(false)
        val owner = Owner()
        val notices = mutableListOf<Boolean>()
        var mounts = 0
        var disposals = 0
        var fontScale = 0f
        var focused = false
        val trace = TimingTrace(observerEnabled)
        fun mark(name: String) = trace.mark(name, compose.mainClock.currentTime,
            "visible=${visible.value}, focused=$focused, lifecycle=${owner.lifecycle.currentState}, initialized=${initialized.value}")
        fun appliedInputs(expectedVisible: Boolean, expectedLifecycle: Lifecycle.State, expectedInitialized: Boolean = false,
            event: MapOpeningTimingEvent? = null) {
            compose.runOnIdle {
                assertEquals("The actual lifecycle transition must complete before timing", expectedLifecycle, owner.lifecycle.currentState)
                assertTrue("The actual child arguments must be committed before timing",
                    trace.inputsApplied(expectedVisible, expectedInitialized))
                if (observerEnabled && event != null) assertTrue("Actual timer entry not observed before timing",
                    trace.observed(event, expectedVisible, expectedLifecycle, expectedInitialized))
            }
        }
        fun transition(name: String, expectedVisible: Boolean, expectedLifecycle: Lifecycle.State,
            expectedInitialized: Boolean = false, event: MapOpeningTimingEvent, change: () -> Unit) {
            trace.begin(name)
            compose.runOnUiThread {
                change()
                Snapshot.sendApplyNotifications()
            }
            // Reuse the single transition frame; never spend the segment before its input is applied.
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            appliedInputs(expectedVisible, expectedLifecycle, expectedInitialized, event)
            mark(name)
        }
        var outcome = "NOT_COMPLETED"
        var reportedFailure: Throwable? = null
        try {
            compose.mainClock.autoAdvance = false
            compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
            compose.setContent {
                val density = LocalDensity.current
                val windowFocused = LocalWindowInfo.current.isWindowFocused
                // These exact captured values also go to the real child below, never late state rereads.
                val renderedVisible = visible.value
                val renderedInitialized = initialized.value
                SideEffect {
                    fontScale = density.fontScale; focused = windowFocused
                    trace.fixtureApplied(renderedVisible, renderedInitialized, windowFocused)
                }
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                        Surface {
                            MapOpeningPresentation(renderedInitialized,
                                Modifier.fillMaxWidth().height(380.dp).testTag("d52-viewport"), visible = renderedVisible,
                                onUnavailableChanged = { notices += it },
                                onTimingSample = if (observerEnabled) trace::record else null) {
                                DisposableEffect(Unit) { mounts++; onDispose { disposals++ } }
                                Box(Modifier.fillMaxSize().testTag("d52-existing-map-content"))
                            }
                        }
                    }
                }
            }
            compose.runOnUiThread { Snapshot.sendApplyNotifications() }
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            compose.runOnUiThread { Snapshot.sendApplyNotifications() }
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            appliedInputs(true, Lifecycle.State.RESUMED, event = MapOpeningTimingEvent.RESUMED_ENTER)
            compose.onNodeWithTag("d52-viewport").assertWidthIsEqualTo(360.dp).assertHeightIsEqualTo(380.dp)
            compose.runOnIdle { assertEquals(2f, fontScale, 0f); assertTrue("fixture must have a focused window", focused) }
            val headline = "La carte ne s'affiche pas."
            val detail = "Ta sortie et ton parcours ne sont pas touchés."
            mark("VISIBLE_1")
            compose.mainClock.advanceTimeBy(2_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            transition("HIDDEN", false, Lifecycle.State.RESUMED, event = MapOpeningTimingEvent.EFFECT_ENTER) { visible.value = false }
            compose.mainClock.advanceTimeBy(20_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            transition("VISIBLE_2", true, Lifecycle.State.RESUMED, event = MapOpeningTimingEvent.RESUMED_ENTER) { visible.value = true }
            compose.mainClock.advanceTimeBy(1_500)
            compose.onNodeWithText(headline).assertDoesNotExist()
            transition("PAUSED", true, Lifecycle.State.STARTED, event = MapOpeningTimingEvent.RESUMED_EXIT) {
                owner.registry.currentState = Lifecycle.State.STARTED
            }
            compose.mainClock.advanceTimeBy(20_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            transition("VISIBLE_3", true, Lifecycle.State.RESUMED, event = MapOpeningTimingEvent.RESUMED_ENTER) {
                owner.registry.currentState = Lifecycle.State.RESUMED
            }
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            mark("CROSSING_THRESHOLD")
            compose.mainClock.advanceTimeBy(700)
            // Android measure/layout must settle after frame-driven state creates the new content.
            // The clock remains frozen: this does not add visible time to the five-second oracle.
            compose.waitForIdle()
            displayedWithGeometry(headline, detail)
            displayedWithGeometry(detail, headline)
            compose.onNodeWithText("Réessayer").assertDoesNotExist()
            compose.onNodeWithTag("map-opening-content").assertExists()
            compose.runOnIdle { assertEquals(1, mounts); assertEquals(0, disposals); assertTrue(notices.contains(true)) }
            // This represents the admitted current generation's readiness input, not a native callback claim.
            transition("LATE_CURRENT_READY", true, Lifecycle.State.RESUMED, true, MapOpeningTimingEvent.STATE) { initialized.value = true }
            compose.mainClock.advanceTimeBy(300)
            compose.waitForIdle()
            compose.onNodeWithText(headline).assertDoesNotExist()
            compose.onNodeWithText(detail).assertDoesNotExist()
            compose.onNodeWithTag("d52-existing-map-content").performScrollTo().assertIsDisplayed()
            compose.runOnIdle { assertEquals(1, mounts); assertEquals(0, disposals); assertFalse(notices.last()) }
            outcome = "ASSERTIONS_PASSED"
        } catch (failure: AssertionError) {
            outcome = "ASSERTION_FAILED"
            mark("FAILURE")
            val diagnostic = AssertionError("D52 instrumented actual timer; observer can alter scheduling.\n${trace.render()}", failure)
            reportedFailure = diagnostic
            throw diagnostic
        } catch (failure: Throwable) {
            reportedFailure = failure
            throw failure
        } finally {
            // Only after assertions/outcome: preserve a bounded trace even when this instrumented run passes.
            // No file access happens in the timer, its callback, or the measured frame intervals.
            val frozenTrace = ("assertions=$outcome; observer may alter scheduling\n${trace.render()}").take(16_384)
            try {
                // End the actual timer before file I/O; these cleanup samples are outside the frozen outcome.
                compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.DESTROYED }
                val file = java.io.File.createTempFile("d52-opening-timer-", ".txt")
                file.writeText(frozenTrace)
                println("D52_TIMER_TRACE_FILE=${file.absolutePath}")
            } catch (cleanupFailure: Throwable) {
                val original = reportedFailure
                if (original != null) {
                    if (original !== cleanupFailure) original.addSuppressed(cleanupFailure)
                } else throw cleanupFailure
            }
        }
    }
}
