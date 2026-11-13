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
import com.programmesport.anatomy.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Decoded synthetic facts are immediate; only immutable public anatomy loads off Main. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class BodyFactsImmediateJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val pack=ContentPack.load()
    private val anatomy=AnatomyV2.default.exercises
    private val replacementAtlas=ExerciseAnatomyCatalog(AnatomyTaxonomy(anatomy.taxonomy.structures.toList()),anatomy.exerciseIds.map {anatomy[it]!!})
    private val now=1_800_000_000_000L
    private val session=Session("SYNTHETIC-body-source",Plan("SYNTHETIC-plan","SYNTHETIC séance","strength",emptyList()),
        now-3_600_000,null,stage=Stage.COMPLETE,finished=now-1_800_000)
    private fun state(weight:Double)=Snapshot(listOf(
        Entry("SYNTHETIC-settings-$weight","preferences","settings",now,now,"UTC",Codec.json.encodeToString(Settings(timeZoneId="UTC",assistantHealthAccess=true))),
        Entry("SYNTHETIC-session-$weight",session.id,"session",now,now,"UTC",Codec.json.encodeToString(session)),
        Entry("SYNTHETIC-weight-$weight","SYNTHETIC-weight","observation",now,now,"UTC",Codec.json.encodeToString(
            Observation("SYNTHETIC-weight","weight",weight,"kg",now,"UTC",Source(Origin.MANUAL,"SYNTHETIC",at=now))))),true)
    @Test fun knownDecodedFactsArePublishedAndShownWhileThePublicAtlasIsStillBlockedOffMain() {
        val snapshot=state(80.0);val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val displayed=AtomicReference<BodyFactsRead>()
        val read:()->ExerciseAnatomyCatalog={
            assertNotSame(Looper.getMainLooper(),Looper.myLooper())
            entered.countDown();check(release.await(30,TimeUnit.SECONDS));anatomy
        }
        try {
            compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
                val facts=rememberBodyFactsRead(snapshot,pack,now={now},readAnatomy=read)
                SideEffect {displayed.set(facts)}
                CompositionLocalProvider(LocalBodyAnatomyPending provides facts.anatomyPending) {
                    DigitalBody2027(facts.world,null,{}, {},prepareFigure={null},storyWorld=null,openPlan={})
                }
            }}}
            compose.awaitOrDump("known facts before cold anatomy",20_000) {entered.count==0L && displayed.get()?.world!=null}
            assertTrue(displayed.get().anatomyPending)
            assertSame(snapshot.sessions,displayed.get().world!!.sessions)
            assertEquals(80.0,displayed.get().world!!.observations.single().value,0.0)
            compose.onNodeWithTag("body-known-facts").assertTextContains("1 séance enregistrée")
            compose.onNodeWithTag("body-anatomy-preparing").assertExists()
            compose.onAllNodesWithText("Corps indisponible.").assertCountEquals(0)
            release.countDown()
            compose.awaitOrDump("exact facts enriched with ready atlas",20_000) {displayed.get()?.world?.anatomy===anatomy && !displayed.get().anatomyPending}
            compose.onNodeWithTag("body-anatomy-preparing").assertDoesNotExist()
        } finally {release.countDown()}
    }
    @Test fun lateColdAssetCannotRestoreAnOlderSameIdSnapshotOrOverrideAnExplicitNewerAtlas() {
        var snapshot by mutableStateOf(state(80.0),referentialEqualityPolicy())
        var supplied by mutableStateOf<ExerciseAnatomyCatalog?>(null)
        val displayed=AtomicReference<BodyFactsRead>();val entered=CountDownLatch(1);val release=CountDownLatch(1);val calls=AtomicInteger()
        val read:()->ExerciseAnatomyCatalog={calls.incrementAndGet();entered.countDown();check(release.await(30,TimeUnit.SECONDS));anatomy}
        try {
            compose.setContent {
                val facts=rememberBodyFactsRead(snapshot,pack,supplied,now={now},readAnatomy=read)
                SideEffect {displayed.set(facts)}
            }
            compose.awaitOrDump("cold public work entered",20_000) {entered.count==0L}
            val next=state(70.0)
            compose.runOnIdle {snapshot=next;supplied=replacementAtlas}
            compose.awaitOrDump("replacement snapshot and exact supplied atlas",20_000) {displayed.get()?.world?.anatomy===replacementAtlas}
            assertSame(next.observations,displayed.get().world!!.observations)
            release.countDown();compose.waitForIdle()
            assertSame(replacementAtlas,displayed.get().world!!.anatomy)
            assertEquals(70.0,displayed.get().world!!.observations.single().value,0.0)
            assertEquals(1,calls.get())
        } finally {release.countDown()}
    }
    @Test fun suppliedAtlasReplacementIsImmediateAndItsPublicCacheSurvivesThePlanningNullGap() {
        val snapshot=state(80.0);var supplied by mutableStateOf<ExerciseAnatomyCatalog?>(anatomy)
        val displayed=AtomicReference<BodyFactsRead>();val calls=AtomicInteger()
        val cold:()->ExerciseAnatomyCatalog={calls.incrementAndGet();error("SYNTHETIC unexpected asset read")}
        compose.setContent {val facts=rememberBodyFactsRead(snapshot,pack,supplied,now={now},readAnatomy=cold);SideEffect {displayed.set(facts)}}
        compose.awaitOrDump("initial supplied atlas") {displayed.get()?.world?.anatomy===anatomy}
        compose.runOnIdle {supplied=replacementAtlas}
        compose.awaitOrDump("new atlas wins without waiting for minute/repository update") {displayed.get()?.world?.anatomy===replacementAtlas}
        compose.runOnIdle {supplied=null}
        compose.waitForIdle()
        assertSame(replacementAtlas,displayed.get().world!!.anatomy);assertFalse(displayed.get().anatomyPending);assertEquals(0,calls.get())
    }
    @Test fun unloadedPurgeGapAndAnEmptyReplacementNeverShowTheRetiredKnownJournalWhileItsPublicAssetFinishes() {
        var snapshot by mutableStateOf(state(80.0),referentialEqualityPolicy())
        val displayed=AtomicReference<BodyFactsRead>();val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val read:()->ExerciseAnatomyCatalog={entered.countDown();check(release.await(30,TimeUnit.SECONDS));anatomy}
        try {
            compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,760.dp)) {
                val facts=rememberBodyFactsRead(snapshot,pack,now={now},readAnatomy=read)
                SideEffect {displayed.set(facts)}
                CompositionLocalProvider(LocalBodyAnatomyPending provides facts.anatomyPending) {
                    DigitalBody2027(facts.world,null,{}, {},prepareFigure={null},storyWorld=null,openPlan={})
                }
            }}}
            compose.awaitOrDump("original decoded journal before public asset") {entered.count==0L && displayed.get()?.world!=null}
            compose.onNodeWithTag("body-known-facts").assertTextContains("1 séance enregistrée")
            compose.runOnIdle {snapshot=Snapshot()}
            compose.onNodeWithTag("digital-body-loading").assertExists()
            compose.onNodeWithTag("body-known-facts").assertDoesNotExist()
            assertNull(displayed.get().world)
            val empty=Snapshot(emptyList(),true)
            compose.runOnIdle {snapshot=empty}
            compose.awaitOrDump("new empty decoded journal") {displayed.get()?.world!=null}
            assertTrue(displayed.get().world!!.sessions.isEmpty())
            assertTrue(displayed.get().world!!.observations.isEmpty())
            compose.onNodeWithTag("body-known-facts").assertTextContains("0 séances enregistrées")
            release.countDown()
            compose.awaitOrDump("current empty world with public anatomy") {displayed.get()?.world?.anatomy===anatomy}
            assertTrue(displayed.get().world!!.sessions.isEmpty())
            assertTrue(displayed.get().world!!.observations.isEmpty())
        } finally {release.countDown()}
    }
}
