package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual facts/atlas/scene UI boundaries, held independently. No phone timing claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodyKnownFactsContinuityJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val anatomy=AnatomyV2.default.exercises
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private val session=Session("SYNTHETIC-session",Plan("SYNTHETIC-plan","SYNTHETIC séance","strength",emptyList()),
        now-3_600_000,null,finished=now-1_800_000)
    private fun has(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(label:String,ready:()->Boolean)=compose.awaitOrDump(label,30_000,ready)
    private fun world(count:Int)=SelfWorld(sessions=List(count) {session.copy(id="SYNTHETIC-session-$it")},
        anatomy=anatomy,pack=pack,now=now,zone=ZoneOffset.UTC)
    private fun offMain()=assertNotSame(Looper.getMainLooper(),Looper.myLooper())

    @Test fun knownFactsDoNotDisappearBetweenColdAtlasCompletionAndTheStillBlockedScene() {
        val atlasEntered=CountDownLatch(1);val atlasRelease=CountDownLatch(1)
        val sceneEntered=CountDownLatch(1);val sceneRelease=CountDownLatch(1);val firstImages=AtomicInteger()
        val snapshot=Snapshot(listOf(Entry("SYNTHETIC-head",session.id,"session",now,now,"UTC",Codec.json.encodeToString(session))),true)
        val reader:suspend (SelfWorld,BodyLayer,BodyWindow,Boolean)->BodyLayerScene={source,layer,window,compare->
            offMain();sceneEntered.countDown();check(sceneRelease.await(30,TimeUnit.SECONDS))
            readBodyScene(source,layer,window,compare)
        }
        val coldAtlas={offMain();atlasEntered.countDown();check(atlasRelease.await(30,TimeUnit.SECONDS));anatomy}
        try {
            compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
                val facts=rememberBodyFactsRead(snapshot,pack,now={now},readAnatomy=coldAtlas)
                CompositionLocalProvider(LocalBodyAnatomyPending provides facts.anatomyPending,LocalBodySceneReader provides reader) {
                    DigitalBody2027(facts.world,null,{}, {},prepareFigure={null},onFirstImage={firstImages.incrementAndGet()},openPlan={})
                }
            }}}
            await("Known facts before atlas") {atlasEntered.count==0L && has("body-known-facts")}
            compose.onNodeWithTag("body-known-facts").assertTextContains("1 séance enregistrée", substring = true)
            atlasRelease.countDown()
            await("Atlas ready, actual Default scene still blocked") {sceneEntered.count==0L && !has("body-anatomy-preparing")}
            compose.onNodeWithTag("body-known-facts").assertTextContains("1 séance enregistrée", substring = true)
            compose.onNodeWithTag("body-summary").assertDoesNotExist()
            assertEquals("Known text never counts as first body image",0,firstImages.get())
            sceneRelease.countDown()
            await("Exact completed scene replaces the interim journal count") {has("body-summary") || has("body-empty")}
            compose.onNodeWithTag("body-known-facts").assertDoesNotExist()
        } finally {atlasRelease.countDown();sceneRelease.countDown()}
    }
    @Test fun sourceReplacementAndNullGapNeverKeepTheOldCountOrAcceptTheOldScene() {
        val first=world(1);val second=world(2)
        var source by mutableStateOf<SelfWorld?>(first,referentialEqualityPolicy())
        val oldEntered=CountDownLatch(1);val oldRelease=CountDownLatch(1)
        val newEntered=CountDownLatch(1);val newRelease=CountDownLatch(1)
        val reader:suspend (SelfWorld,BodyLayer,BodyWindow,Boolean)->BodyLayerScene={value,layer,window,compare->
            offMain()
            if(value===first) {oldEntered.countDown();check(oldRelease.await(30,TimeUnit.SECONDS))}
            else {assertSame(second,value);newEntered.countDown();check(newRelease.await(30,TimeUnit.SECONDS))}
            // Return deliberately without a cooperative check: the real UI continuation owns publication.
            BodyLayerScene(layer,window,emptyList(),emptyMap(),null,compare,
                if(value===first)"SYNTHETIC retired scene" else "SYNTHETIC current scene")
        }
        try {
            compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
                CompositionLocalProvider(LocalBodySceneReader provides reader) {
                    DigitalBody2027(source,null,{}, {},prepareFigure={null},openPlan={})
                }
            }}}
            await("First scene held") {oldEntered.count==0L}
            compose.onNodeWithTag("body-known-facts").assertTextContains("1 séance enregistrée", substring = true)
            compose.runOnIdle {source=null}
            compose.onNodeWithTag("body-known-facts").assertDoesNotExist()
            compose.onNodeWithTag("digital-body-loading").assertExists()
            compose.runOnIdle {source=second}
            await("New source count before its scene") {newEntered.count==0L}
            compose.onNodeWithTag("body-known-facts").assertTextContains("2 séances enregistrées", substring = true)
            oldRelease.countDown();compose.waitForIdle()
            compose.onAllNodesWithText("SYNTHETIC retired scene").assertCountEquals(0)
            compose.onNodeWithTag("body-known-facts").assertTextContains("2 séances enregistrées", substring = true)
            newRelease.countDown()
            await("Only current scene published") {compose.onAllNodesWithText("SYNTHETIC current scene").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("body-known-facts").assertDoesNotExist()
        } finally {oldRelease.countDown();newRelease.countDown()}
    }
    @Test fun sceneFailureDoesNotHideKnownJournalFactsOrExposeAnExceptionMessage() {
        val source=world(1)
        val reader:suspend (SelfWorld,BodyLayer,BodyWindow,Boolean)->BodyLayerScene={_,_,_,_->
            offMain();throw IllegalStateException("SYNTHETIC_PRIVATE_SCENE_MESSAGE")
        }
        compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
            CompositionLocalProvider(LocalBodySceneReader provides reader) {
                DigitalBody2027(source,null,{}, {},prepareFigure={null},openPlan={})
            }
        }}}
        await("Closed calculation failure") {has("digital-body-error")}
        compose.onNodeWithTag("body-known-facts").assertTextContains("1 séance enregistrée", substring = true)
        compose.onAllNodesWithText("SYNTHETIC_PRIVATE_SCENE_MESSAGE",substring=true).assertCountEquals(0)
        compose.onNodeWithTag("body-summary").assertDoesNotExist()
    }
    @Test fun atlasFailureKeepsTheKnownCountAlongsideTheHonestUnavailableScene() {
        val snapshot=Snapshot(listOf(Entry("SYNTHETIC-atlas-head",session.id,"session",now,now,"UTC",Codec.json.encodeToString(session))),true)
        val coldAtlas:()->com.programmesport.anatomy.ExerciseAnatomyCatalog={
            offMain();throw IllegalStateException("SYNTHETIC_PRIVATE_ATLAS_MESSAGE")
        }
        compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
            val facts=rememberBodyFactsRead(snapshot,pack,now={now},readAnatomy=coldAtlas)
            CompositionLocalProvider(LocalBodyAnatomyPending provides facts.anatomyPending) {
                DigitalBody2027(facts.world,null,{}, {},prepareFigure={null},openPlan={})
            }
        }}}
        await("Honest unavailable anatomy scene") {has("body-empty")}
        compose.onNodeWithTag("body-known-facts").assertTextContains("1 séance enregistrée", substring = true)
        compose.onNodeWithTag("body-anatomy-preparing").assertDoesNotExist()
        compose.onAllNodesWithText("SYNTHETIC_PRIVATE_ATLAS_MESSAGE",substring=true).assertCountEquals(0)
    }
    @Test fun immediateKnownCountDoesNotEnumerateTheAlreadyDecodedJournal() {
        val accesses=AtomicInteger();val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val sessions=object:AbstractList<Session>() {
            override val size=525_653
            override fun get(index:Int):Session {accesses.incrementAndGet();error("Interim count must not enumerate journal records")}
        }
        val source=world(0).copy(sessions=sessions)
        val reader:suspend (SelfWorld,BodyLayer,BodyWindow,Boolean)->BodyLayerScene={value,layer,window,compare->
            offMain();entered.countDown();check(release.await(30,TimeUnit.SECONDS))
            BodyLayerScene(layer,window,emptyList(),emptyMap(),null,compare,"SYNTHETIC done")
        }
        try {
            compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
                CompositionLocalProvider(LocalBodySceneReader provides reader) {
                    DigitalBody2027(source,null,{}, {},prepareFigure={null},openPlan={})
                }
            }}}
            await("Count available while worker held") {entered.count==0L && has("body-known-facts")}
            compose.onNodeWithTag("body-known-facts").assertTextContains("525653 séances enregistrées", substring = true)
            assertEquals(0,accesses.get())
        } finally {release.countDown()}
    }
}
