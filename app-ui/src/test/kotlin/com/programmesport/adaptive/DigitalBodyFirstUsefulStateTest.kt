package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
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

    @Test fun offscreenBodyReadingsAreDeferredAndRemainReachableByScrolling() {
        val anatomy=requireNotNull(world.anatomy)
        val exercise=requireNotNull(world.pack).exercises.first {anatomy[it.id]?.muscles?.containsValue(com.programmesport.anatomy.MuscleRole.PRIMARY)==true && !it.type.lowercase().contains("mobil") && it.families.none {family->family.lowercase().contains("mobil")}}
        val at=world.now-86_400_000L
        val sets=listOf(SetResult("lazy-set","step",exercise.id,Block.MAIN,1,at,Load(LoadKind.BODYWEIGHT),reps=8))
        val sample=world.copy(
            sessions=listOf(Session("lazy",Plan("lazy-plan","Synthétique","strength",emptyList()),at,null,
                stage=Stage.COMPLETE,actual=sets,finished=at+600_000L)),
            activities=listOf(Activity("lazy","strength",at,"UTC",duration=600,
                sources=listOf(Source(Origin.MANUAL,"SYNTHÉTIQUE",at=at)),sets=sets)))
        val target=DigitalBody.scene(sample,com.programmesport.experience.body.BodyLayer.LOAD,
            com.programmesport.experience.body.BodyWindow.ending(com.programmesport.experience.body.BodySpan.WEEK,sample.today,null),false).readings.take(12).last()
        val opened=mutableListOf<String?>()
        compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,480.dp)) {
            DigitalBody2027(sample,null,opened::add,{},prepareFigure={null},openPlan={})
        }}}
        compose.awaitOrDump("lecture connue") {has("body-summary")}
        val tag="body-region-${target.id}"
        compose.onNodeWithTag(tag).assertDoesNotExist()
        compose.onNodeWithTag("digital-body").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).assertIsDisplayed().performClick()
        assertEquals(listOf(target.id),opened)
    }

    @Test fun regionKeepsItsViewportAndKnownTitlePositionWhenHistoryArrives() {
        val id=world.anatomy!!.taxonomy.broadRegions.first().id.value
        val release=CountDownLatch(1)
        val reader:(SelfWorld,String)->RegionStory?={w,r->
            check(release.await(10,TimeUnit.SECONDS));DigitalBody.story(w,r)
        }
        try {
            compose.setContent { MaterialTheme { DigitalBody2027(world,id,{}, {},
                readRegion=reader,prepareFigure={null},openPlan={}) } }
            compose.awaitOrDump("nom connu avant histoire") {has("region-title") && !has("region-exposure")}
            val before=compose.onNodeWithTag("region-sheet").getUnclippedBoundsInRoot()
            val titleBefore=compose.onNodeWithTag("region-title",useUnmergedTree=true).getUnclippedBoundsInRoot()
            release.countDown()
            compose.awaitOrDump("histoire arrivée") {has("region-exposure")}
            val after=compose.onNodeWithTag("region-sheet").getUnclippedBoundsInRoot()
            val titleAfter=compose.onNodeWithTag("region-title",useUnmergedTree=true).getUnclippedBoundsInRoot()
            assertEquals("Le calcul ne doit pas redimensionner la fiche déjà ouverte",before.bottom.value-before.top.value,after.bottom.value-after.top.value,.5f)
            assertEquals("Le nom connu doit rester à sa place",titleBefore.top.value,titleAfter.top.value,.5f)
        } finally {release.countDown()}
    }

    @Test fun fixedWindowDoesNotScanJournalDatesAndAllHistoryReadsItsExactStartOffMain() {
        val release=CountDownLatch(1);val calls=AtomicInteger();val main=AtomicBoolean(true)
        val sample=world.copy(pains=listOf(Pain("history-start","genou","both",2,world.now-10*86_400_000L,"",emptySet())))
        val actions=mutableListOf<AskAction>()
        val reader:(SelfWorld)->java.time.LocalDate? = {w->
            calls.incrementAndGet();main.set(Looper.myLooper()==Looper.getMainLooper())
            check(release.await(10,TimeUnit.SECONDS));DigitalBody.firstDay(w)
        }
        try {
            compose.setContent { MaterialTheme { DigitalBody2027(sample,null,{},actions::add,prepareFigure={null},readFirstDay=reader,openPlan={}) } }
            compose.awaitOrDump("sept jours lisibles sans parcours de dates") {has("body-empty")}
            assertEquals(0,calls.get())
            compose.onNodeWithTag("body-span-ALL").performSemanticsAction(SemanticsActions.OnClick) {it()}
            compose.awaitOrDump("borne historique hors Main") {has("digital-body") && calls.get()==1}
            assertFalse(main.get());assertFalse(has("body-empty"))
            release.countDown()
            compose.awaitOrDump("historique complet prêt") {has("body-empty")}
            compose.onNodeWithTag("body-window-label").assertTextEquals("Depuis le début")
            compose.onNodeWithTag("digital-body").performScrollToNode(hasTestTag("body-open-thread"))
            compose.onNodeWithTag("body-open-thread").performSemanticsAction(SemanticsActions.OnClick) {it()}
            assertEquals(listOf(AskAction.OpenTimeline(sample.day(sample.pains.single().at))),actions)
        } finally {release.countDown()}
    }

    @Test fun periodHistoryIsReadOffMainWithoutReplacingKnownFactsWithAnEmptyJournal() {
        val release=CountDownLatch(1);val entered=AtomicBoolean();val main=AtomicBoolean(true)
        val sample=world.copy(pains=listOf(Pain("period-pain","genou","both",2,world.now,"",emptySet())))
        val reader:(SelfWorld,com.programmesport.experience.body.VoyageUnit)->List<com.programmesport.experience.body.VoyagePeriod> = {w,u->
            main.set(Looper.myLooper()==Looper.getMainLooper());entered.set(true)
            check(release.await(10,TimeUnit.SECONDS));com.programmesport.experience.body.BodyVoyage.periods(w,u)
        }
        try {
            compose.setContent { MaterialTheme { DigitalBody2027(sample,null,{}, {},prepareFigure={null},readPeriods=reader,openPlan={}) } }
            compose.awaitOrDump("lecture initiale") {has("body-empty") || has("body-summary")}
            compose.onNodeWithTag("body-voyage-MONTH").performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.awaitOrDump("lecture des périodes hors Main",10_000) {has("body-voyage-reading") && entered.get()}
            assertFalse(main.get());assertFalse(has("body-voyage-empty"))
            assertTrue(has("body-empty") || has("body-summary"))
            release.countDown()
            compose.awaitOrDump("périodes calculées") {has("body-voyage-label")}
            compose.onNodeWithTag("body-voyage-label").assertTextEquals(
                com.programmesport.experience.body.BodyVoyage.periods(sample,com.programmesport.experience.body.VoyageUnit.MONTH).last().labelFr)
        } finally {release.countDown()}
    }

    @Test fun longRegionHistoryOnlyComposesVisibleRowsAndKeepsTheLastExerciseReachable() = longRegionHistoryJourney()

    @Test fun longRegionHistoryRemainsReachableWithReducedMotion() {
        val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val key=android.provider.Settings.Global.ANIMATOR_DURATION_SCALE
        val original=android.provider.Settings.Global.getFloat(context.contentResolver,key,1f)
        android.provider.Settings.Global.putFloat(context.contentResolver,key,0f)
        try {longRegionHistoryJourney()}
        finally {android.provider.Settings.Global.putFloat(context.contentResolver,key,original)}
    }

    private fun longRegionHistoryJourney() {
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
