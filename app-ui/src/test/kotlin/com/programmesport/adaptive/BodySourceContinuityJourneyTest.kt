package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.anatomy.*
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Source/gesture ownership, not hardware latency. All facts and gestures are synthetic. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodySourceContinuityJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val anatomy=AnatomyV2.default
    private val now=1_800_000_000_000L
    private val world=SelfWorld(pack=ContentPack.load(),anatomy=anatomy.exercises,now=now,zone=ZoneId.of("UTC"))
    private fun has(tag:String)=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(muscle:String,view:BodyView=BodyView.ANTERIOR,side:BodySide=BodySide.RIGHT) {
        compose.onNodeWithTag("digital-body").performScrollToIndex(0)
        val shape=TodayAnatomy.shared.renderer.atlas[view].shapes.first {
            it.site.structure==StructureId.muscle(muscle) && it.site.side==side
        }
        val figure=compose.onNodeWithTag("body-silhouette").performScrollTo().assertIsDisplayed()
        val size=figure.fetchSemanticsNode().size
        val box=compileHolo(emptyList()).viewBox
        val viewport=requireNotNull(AndroidSceneViewport.create(box.left,box.top,box.right,box.bottom,size.width.toFloat(),size.height.toFloat()))
        val point=requireNotNull(viewport.screen(shape.hit.centroid.x+if(view==BodyView.POSTERIOR)420f else 0f,shape.hit.centroid.y))
        figure.performTouchInput {click(Offset(point.first,point.second))}
    }

    @Test fun equalValuedReplacementOwnsANewHistorySlotAndCannotReuseTheRetiredWorld() {
        val first=world.copy()
        val next=first.copy()
        assertEquals(first,next);assertNotSame(first,next)
        var current by mutableStateOf(first,referentialEqualityPolicy())
        val seen=CopyOnWriteArrayList<SelfWorld>()
        val reader:(SelfWorld,String)->RegionStory?={source,id->
            assertNotSame(Looper.getMainLooper(),Looper.myLooper())
            seen+=source
            DigitalBody.story(source,id)?.copy(exposureFr=if(source===first)"SYNTHETIC première source" else "SYNTHETIC source courante")
        }
        compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
            DigitalBody2027(current,"region:upper_arm",{}, {},prepareFigure={null},readRegion=reader,openPlan={})
        }}}
        compose.awaitOrDump("first exact history") {has("region-exposure")}
        compose.assertTagShowsText("region-exposure", "SYNTHETIC première source", substring = false)
        compose.runOnIdle {current=next}
        compose.awaitOrDump("equal replacement has its own history") {seen.any {it===next} && has("region-exposure")}
        compose.assertTagShowsText("region-exposure", "SYNTHETIC source courante", substring = false)
        assertSame(next,seen.last())
    }

    @Test fun planningEnrichmentRequiresExactJournalListsAndCurrentPolicyZoneAndTime() {
        val session=Session("SYNTHETIC-source",Plan("SYNTHETIC-plan","SYNTHETIC","strength",emptyList()),now,null)
        val known=world.copy(sessions=listOf(session))
        val current=known.copy(now=now+1)
        assertSame(current,currentBodyStoryWorld(known,current))
        assertSame(known,currentBodyStoryWorld(known,known))
        assertNull(currentBodyStoryWorld(known,null))
        // Equal values from another decoded journal are insufficient identity evidence.
        val otherJournal=known.copy(sessions=ArrayList(known.sessions))
        assertEquals(known,otherJournal)
        assertNull(currentBodyStoryWorld(known,otherJournal))
        assertNull(currentBodyStoryWorld(known,known.copy(now=now-1)))
        assertNull(currentBodyStoryWorld(known,known.copy(now=now+2*86_400_000L)))
        assertNull(currentBodyStoryWorld(known,known.copy(zone=ZoneId.of("America/New_York"))))
        assertNull(currentBodyStoryWorld(known,known.copy(healthAllowed=!known.healthAllowed)))
    }

    @Test fun aNonCooperativeOldHistoryCannotPublishAfterAnEqualSourceReplacement() {
        val first=world.copy();val next=first.copy()
        var current by mutableStateOf(first,referentialEqualityPolicy())
        val entered=CountDownLatch(1);val release=CountDownLatch(1);val returned=CountDownLatch(1)
        val reader:(SelfWorld,String)->RegionStory?={source,id->
            if(source===first) {
                entered.countDown();check(release.await(30,TimeUnit.SECONDS));returned.countDown()
            }
            DigitalBody.story(source,id)?.copy(exposureFr=if(source===first)"SYNTHETIC retired result" else "SYNTHETIC current result")
        }
        try {
            compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
                DigitalBody2027(current,"region:upper_arm",{}, {},prepareFigure={null},readRegion=reader,openPlan={})
            }}}
            compose.awaitOrDump("old history in Default") {entered.count==0L}
            compose.runOnIdle {current=next}
            compose.awaitOrDump("new exact history can finish independently") {
                compose.onAllNodesWithText("SYNTHETIC current result").fetchSemanticsNodes().isNotEmpty()
            }
            release.countDown()
            compose.awaitOrDump("old uncooperative reader returned") {returned.count==0L}
            compose.waitForIdle()
            compose.assertTagShowsText("region-exposure", "SYNTHETIC current result", substring = false)
            compose.onAllNodesWithText("SYNTHETIC retired result").assertCountEquals(0)
        } finally {release.countDown()}
    }

    @Test fun latePlanningFromTheOldSameIdMeasurementCannotReplaceCurrentRegionHistory() {
        fun measure(value:Double)=Observation("SYNTHETIC-same-id","weight",value,"kg",now,"UTC",
            Source(Origin.MANUAL,"SYNTHETIC",at=now))
        val old=world.copy(healthAllowed=true,observations=listOf(measure(80.0)))
        val current=old.copy(observations=listOf(measure(70.0)))
        val seen=CopyOnWriteArrayList<SelfWorld>()
        val reader:(SelfWorld,String)->RegionStory?={source,id->
            seen+=source
            DigitalBody.story(source,id)?.copy(exposureFr="SYNTHETIC current ${source.observations.single().value}")
        }
        compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
            DigitalBody2027(current,"region:upper_arm",{}, {},prepareFigure={null},readRegion=reader,storyWorld=old,openPlan={})
        }}}
        compose.awaitOrDump("current known history while stale planning is refused") {has("region-exposure")}
        compose.assertTagShowsText("region-exposure", "SYNTHETIC current 70.0", substring = false)
        assertTrue(seen.isNotEmpty());assertTrue(seen.all {it===current})
        compose.onNodeWithTag("region-history").performScrollToNode(hasTestTag("region-pending-honesty"))
        compose.onNodeWithTag("region-pending-honesty").assertExists()
    }

    @Test fun twoPhysicalTouchesBeforeGeometryResolveOnlyTheLastActualRegionOnce() {
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val opened=CopyOnWriteArrayList<String?>();var selected by mutableStateOf<String?>(null)
        val prepare:(AnatomyTaxonomy,Bounds)->BodyFigureGeometry={taxonomy,bounds->
            assertNotSame(Looper.getMainLooper(),Looper.myLooper())
            entered.countDown();check(release.await(30,TimeUnit.SECONDS));compileBodyFigureGeometry(taxonomy,bounds)
        }
        try {
            compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
                DigitalBody2027(world,selected,{opened+=it;selected=it},{},prepareGeometry=prepare,openPlan={})
            }}}
            compose.awaitOrDump("actual silhouette before geometry") {entered.count==0L && has("body-silhouette")}
            tap("biceps_brachii")
            tap("gastrocnemius_lateral",BodyView.POSTERIOR,BodySide.LEFT)
            compose.runOnIdle {assertTrue(opened.isEmpty())}
            release.countDown()
            compose.awaitOrDump("last pending physical touch") {opened.isNotEmpty()}
            compose.runOnIdle {assertEquals(listOf("region:lower_leg"),opened)}
        } finally {release.countDown()}
    }

    @Test fun anEqualValuedNewSourceDiscardsAnOldPendingTouchWithoutRecompilingPublicGeometry() {
        pendingTouchRetirement("equal-source")
    }
    @Test fun epochDisposalCannotReplayAPendingTouchIntoTheNextJournal() {
        pendingTouchRetirement("epoch")
    }
    @Test fun restoredCompositionCannotReplayAPendingTouchFromSavedState() {
        pendingTouchRetirement("restore")
    }

    private fun pendingTouchRetirement(mode:String) {
        val entered=CountDownLatch(1);val release=CountDownLatch(1);val calls=AtomicInteger()
        val opened=CopyOnWriteArrayList<String?>();var selected by mutableStateOf<String?>(null)
        var current by mutableStateOf(world,referentialEqualityPolicy());var epoch by mutableIntStateOf(0)
        val prepare:(AnatomyTaxonomy,Bounds)->BodyFigureGeometry={taxonomy,bounds->
            assertNotSame(Looper.getMainLooper(),Looper.myLooper())
            calls.incrementAndGet();entered.countDown();check(release.await(30,TimeUnit.SECONDS));compileBodyFigureGeometry(taxonomy,bounds)
        }
        val restore=StateRestorationTester(compose)
        try {
            restore.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {key(epoch) {
                DigitalBody2027(current,selected,{opened+=it;selected=it},{},prepareGeometry=prepare,openPlan={})
            }}}}
            compose.awaitOrDump("retired source silhouette before geometry") {entered.count==0L && has("body-silhouette")}
            tap("biceps_brachii")
            compose.assertTagShowsText("body-touch-preparing", "Ton toucher")
            when(mode) {
                "equal-source"->compose.runOnIdle {current=world.copy()}
                "epoch"->compose.runOnIdle {current=world.copy(now=now+1);epoch++}
                else->restore.emulateSavedInstanceStateRestore()
            }
            compose.awaitOrDump("current source picture before geometry") {has("body-silhouette")}
            // New picture must own an empty gesture slot before old Default work returns.
            compose.assertTagShowsText("body-touch-preparing", "Préparation des zones")
            release.countDown()
            compose.awaitOrDump("current controls ready") {has("body-details") && !has("body-touch-preparing")}
            compose.runOnIdle {
                assertTrue("Retired source/epoch/restored state cannot select a region",opened.isEmpty())
                assertNull(selected)
                if(mode=="equal-source")assertEquals(1,calls.get())
            }
            tap("biceps_brachii")
            compose.awaitOrDump("fresh current gesture remains usable") {opened==listOf("region:upper_arm")}
        } finally {release.countDown()}
    }
}
