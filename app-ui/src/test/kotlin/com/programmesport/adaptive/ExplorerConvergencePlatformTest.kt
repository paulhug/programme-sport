package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.*
import com.programmesport.*
import com.programmesport.visual.explorer.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Actual Claude host, SelectTarget, native drawing, nested page and real saveable-state registry. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExplorerConvergencePlatformTest {
    @get:Rule val compose=createComposeRule()
    private fun ready()=compose.awaitOrDump("Actual Explorer frame",20000) {
        compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().firstOrNull()?.config
            ?.getOrNull(SemanticsActions.CustomActions)?.any { it.label.startsWith("Voir : ") }==true
    }
    private fun invokeAction(node:SemanticsNodeInteraction,label:(String)->Boolean) {
        val action=node.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { label(it.label) }
        compose.runOnIdle { assertTrue(action.action()) }
    }
    @Test fun adoptedRuntimePausesOnDetachAndResumesWithNoCatchupOrEffectReplay() {
        val a=com.programmesport.anatomy.AnatomyV2.default
        val ex=ExerciseExplorer(com.programmesport.visual.guide.Guides.of("bench")!!,
            com.programmesport.visual.ExerciseMotions.of("bench")!!,a.taxonomy,a.exercises)
        val state=mutableStateOf(ExplorerState());val effects=mutableListOf<ExplorerEffect>()
        val runtime=ClaudeExplorerRuntime(ex,state,effects::add)
        runtime.lifecycle(true);runtime.dispatch(ExplorerEvent.Play)
        runtime.frame(1_000_000_000);runtime.frame(1_016_000_000)
        val position=state.value.t;assertTrue(position>0f)
        runtime.lifecycle(false);val count=effects.size
        runtime.dispatch(ExplorerEvent.NextStep);runtime.frame(90_000_000_000)
        assertEquals(position,state.value.t,0f);assertFalse(state.value.playing);assertEquals(count,effects.size)
        runtime.lifecycle(true);runtime.dispatch(ExplorerEvent.Play);runtime.frame(90_000_000_000)
        assertEquals(position,state.value.t,0f)
        runtime.reduced(true);runtime.dispatch(ExplorerEvent.Play)
        assertFalse(state.value.playing);assertTrue(state.value.reducedMotion)
    }
    @Test fun actualHostRestoresTheScrubbedStatePausedWithoutReplayingSelection() {
        val restore=StateRestorationTester(compose)
        restore.setContent { MaterialTheme { ExerciseDetailScreen(ContentPack.load().exercises.first { it.id=="bench" },"Retour") {} } }
        ready()
        val strip=compose.onNodeWithTag("exercise-explorer-timeline").performScrollTo()
        strip.performSemanticsAction(SemanticsActions.SetProgress) { it(1.5f) }
        val before=strip.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        restore.emulateSavedInstanceStateRestore();ready()
        val after=compose.onNodeWithTag("exercise-explorer-timeline").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals(before,after,0.001f)
        val restored=compose.onNodeWithTag("exercise-explorer")
        restored.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"En pause · Repères 1 sur 2"))
        val actions=restored.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertTrue("The restored explorer must offer Play", "Lire" in actions)
        assertFalse("The restored explorer must not be playing", "Pause" in actions)
    }
    @Test fun selectionZoomScrubAndParentScrollUseTheActualAndroidHierarchy() {
        compose.setContent { MaterialTheme { ExerciseDetailScreen(ContentPack.load().exercises.first { it.id=="pushup" },"Retour") {} } }
        ready()
        val canvas=compose.onNodeWithTag("exercise-explorer").performScrollTo()
        invokeAction(canvas) { it.startsWith("Voir : ") }
        compose.onNodeWithTag("exercise-explorer-card").performScrollTo().assertExists()
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        invokeAction(canvas.performScrollTo()) { it=="Zoomer" }
        canvas.performTouchInput { swipe(center,center.copy(x=center.x+30f),300) }
        invokeAction(canvas) { it=="Vue entière" }
        compose.onNodeWithTag("exercise-explorer-timeline").performScrollTo().performTouchInput { swipeLeft() }
        compose.onNodeWithTag("exercise-explorer-next").performScrollTo().performClick()
        compose.onNodeWithTag("exercise-explorer-previous").performScrollTo().performClick()
        canvas.performScrollTo().performTouchInput { swipeUp() }
        compose.onNodeWithTag("exercise-explorer-tempo").performScrollTo().assertIsDisplayed()
    }
    @Test
    @Config(qualifiers="fr-rFR-w600dp-h891dp")
    fun admittedGuidesAndWithdrawalsKeepActionSemanticsAtThreeFontScalesInBothThemes() {
        var id by mutableStateOf("bench");var scale by mutableFloatStateOf(1f);var dark by mutableStateOf(false);var width by mutableIntStateOf(280)
        val pack=ContentPack.load()
        compose.setContent {
            val density=LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density,scale)) {
                MaterialTheme(colorScheme=sportColors(dark),typography=SportTypography) {
                    Box(Modifier.width(width.dp)) { key(id,scale,dark,width) { ExerciseDetailScreen(pack.exercises.first { it.id==id },"Retour") {} } }
                }
            }
        }
        val heapStart=Runtime.getRuntime().let { it.totalMemory()-it.freeMemory() }
        for(theme in listOf(false,true)) for(font in listOf(1f,1.5f,2f)) for(viewport in listOf(280,600)) for(guide in listOf("bench","pushup","back_squat","deadlift","pullup")) {
            val started=System.nanoTime()
            compose.runOnIdle { id=guide;scale=font;dark=theme;width=viewport }
            if (ExerciseIllustration2027.kind(guide) != IllustrationKind.GUIDE) {
                compose.onNodeWithTag("exercise-explorer").assertDoesNotExist()
                compose.onNodeWithTag("m3d-entry").assertDoesNotExist()
                compose.onNodeWithTag("sketch-phase-1").performScrollTo().assertHasClickAction()
                if (ExerciseIllustration2027.kind(guide) == IllustrationKind.NONE) {
                    compose.onNodeWithTag("exercise-sketch").assertDoesNotExist()
                    compose.onNodeWithText(ExerciseIllustration2027.WITHDRAWN_FR).performScrollTo().assertExists()
                } else compose.onNodeWithTag("exercise-sketch").performScrollTo().assertIsDisplayed()
                continue
            }
            ready()
            println("CONVERGENCE_ROBOLECTRIC explorer_open_ready_ms="+(System.nanoTime()-started)/1_000_000+" guide=$guide font=$font dark=$theme width=$viewport")
            for(tag in listOf("exercise-explorer-previous","exercise-explorer-play","exercise-explorer-next")) {
                val node=compose.onNodeWithTag(tag).performScrollTo().assertHasClickAction().assertIsDisplayed().fetchSemanticsNode()
                assertTrue("$guide $font $theme $tag",node.size.height>=48*compose.density.density && node.size.width>=48*compose.density.density)
            }
            compose.onNodeWithTag("exercise-explorer-timeline").performScrollTo().assert(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        }
        println("CONVERGENCE_ROBOLECTRIC explorer_60_configurations_heap_delta_bytes="+(Runtime.getRuntime().let { it.totalMemory()-it.freeMemory() }-heapStart))
    }

    @Test fun postedBindDoesNotAttachAfterDispose() {
        val owner = RegistryOwner()
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val observer = androidx.lifecycle.LifecycleEventObserver { _, _ -> calls.incrementAndGet() }
        val attach = ExplorerLifecycleAttach(owner.lifecycle, observer) { }
        val posted = java.util.concurrent.CountDownLatch(1)
        Thread { attach.start(); posted.countDown() }.start()
        assertTrue(posted.await(2, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals(0, owner.registry.observerCount)
        attach.dispose()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("A bind posted before dispose must not attach", 0, owner.registry.observerCount)
        owner.registry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_CREATE)
        owner.registry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_START)
        owner.registry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_RESUME)
        assertEquals(0, calls.get())
    }

    @Test fun postedBindAttachesOnTheMainLooperUntilDispose() {
        val owner = RegistryOwner()
        val observer = androidx.lifecycle.LifecycleEventObserver { _, _ -> }
        val attach = ExplorerLifecycleAttach(owner.lifecycle, observer) { }
        val posted = java.util.concurrent.CountDownLatch(1)
        Thread { attach.start(); posted.countDown() }.start()
        assertTrue(posted.await(2, java.util.concurrent.TimeUnit.SECONDS))
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(1, owner.registry.observerCount)
        attach.dispose()
        assertEquals(0, owner.registry.observerCount)
    }

    private class RegistryOwner : androidx.lifecycle.LifecycleOwner {
        val registry = androidx.lifecycle.LifecycleRegistry(this)
        override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
    }
}
