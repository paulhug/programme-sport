package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.Highlight
import com.programmesport.experience.body.DigitalBody
import com.programmesport.experience.body.RegionStory
import com.programmesport.experience.body.StoryExercise
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.copilot.AskAction
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Functional phase/thread witnesses only; these assert neither display timing nor physical performance. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34], application=TestSportApplication::class)
class DigitalBodyFirstUsefulStateTest {
    @get:Rule val compose=createComposeRule()
    private val world=SelfWorld(pack=ContentPack.load(),anatomy=AnatomyV2.default.exercises,
        now=1_800_000_000_000L,zone=ZoneId.of("UTC"))
    private fun has(tag:String)=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()

    @Test fun longRegionHistoryOnlyComposesVisibleRowsAndKeepsTheLastExerciseReachable() {
        val id=world.anatomy!!.taxonomy.broadRegions.first().id.value
        val base=requireNotNull(DigitalBody.story(world,id))
        val story=base.copy(exercises=(0 until 200).map {
            StoryExercise("synthetic-$it","Exercice synthétique $it","principal","hier",null,null)
        })
        val opened=mutableListOf<AskAction>()
        val reader:(SelfWorld,String)->RegionStory?={_,_->story}
        val noFigure:(List<Highlight>)->NativeDrawOps?={null}
        compose.setContent { MaterialTheme { DigitalBody2027(world,id,{},opened::add,
            readRegion=reader,prepareFigure=noFigure,openPlan={}) } }
        compose.awaitOrDump("histoire longue prête") {has("region-exposure")}
        // A long history must not lay out all off-screen exercises before the first useful frame.
        compose.onNodeWithTag("region-exercise-synthetic-199").assertDoesNotExist()
        compose.onNodeWithTag("region-history").performScrollToNode(hasTestTag("region-exercise-synthetic-199"))
        compose.onNodeWithTag("region-exercise-synthetic-199").assertIsDisplayed().performClick()
        assertEquals(listOf(AskAction.Open(com.programmesport.experience.copilot.SelfNode.Exercise("synthetic-199"))),opened)
    }

    @Test fun exactJournalAbsenceIsReadableWhileNativeFigurePreparationIsStillBlockedOffMain() {
        val release=CountDownLatch(1);val entered=AtomicBoolean();val main=AtomicBoolean(true)
        val prepare:(List<Highlight>)->NativeDrawOps? = {
            main.set(Looper.myLooper()==Looper.getMainLooper());entered.set(true)
            check(release.await(10,TimeUnit.SECONDS));null
        }
        try {
            compose.setContent { MaterialTheme { DigitalBody2027(world,null,{}, {},prepareFigure=prepare,openPlan={}) } }
            compose.waitUntil(10_000) { entered.get() && has("body-empty") }
            assertFalse(main.get())
            compose.onNodeWithTag("body-empty",useUnmergedTree=true).assertIsDisplayed()
                .assertTextContains("Aucune série",substring=true)
            assertEquals(1L,release.count)
        } finally { release.countDown() }
    }

    @Test fun regionOpensWithCanonicalNameAndCachesExactHistoryOnlyForItsSnapshot() {
        val id=world.anatomy!!.taxonomy.broadRegions.first().id.value
        val name=world.anatomy!!.taxonomy.find(com.programmesport.anatomy.StructureId(id))!!.let {it.commonFr ?: it.labelFr}
        val selected=mutableStateOf<String?>(id);val snapshot=mutableStateOf(world)
        val release=CountDownLatch(1);val calls=AtomicInteger();val main=AtomicBoolean(false)
        val reader:(SelfWorld,String)->RegionStory? = {w,r->
            calls.incrementAndGet();main.set(main.get() || Looper.myLooper()==Looper.getMainLooper())
            check(release.await(10,TimeUnit.SECONDS));DigitalBody.story(w,r)
        }
        val noFigure:(List<Highlight>)->NativeDrawOps? = {null}
        try {
            compose.setContent { MaterialTheme { DigitalBody2027(snapshot.value,selected.value,{selected.value=it},{},
                readRegion=reader,prepareFigure=noFigure,openPlan={}) } }
            compose.waitUntil(10_000) {calls.get()==1 && has("region-title") && has("region-reading")}
            compose.onNodeWithTag("region-title",useUnmergedTree=true).assertTextEquals(name)
            assertFalse(main.get());assertFalse(has("region-exposure"))
            release.countDown()
            compose.waitUntil(10_000) {has("region-exposure")}
            compose.runOnIdle {selected.value=null}
            compose.waitUntil(10_000) {!has("region-sheet")}
            compose.runOnIdle {selected.value=id}
            compose.waitUntil(10_000) {has("region-exposure")}
            assertEquals(1,calls.get())
            compose.runOnIdle {snapshot.value=world.copy(now=world.now+86_400_000L)}
            // Synchronize actual roots before the counter predicate; the counter alone
            // must not starve the recomposition which starts the next snapshot reader.
            try {
                compose.awaitOrDump("histoire de région du nouvel instantané",10_000) {
                    calls.get()==2 && has("region-exposure")
                }
            } catch (failure: AssertionError) {
                throw AssertionError("Synthetic snapshot reader calls=${calls.get()}, selected=${selected.value}, now=${snapshot.value.now}", failure)
            }
            assertFalse(main.get())
        } finally {release.countDown()}
    }
}
