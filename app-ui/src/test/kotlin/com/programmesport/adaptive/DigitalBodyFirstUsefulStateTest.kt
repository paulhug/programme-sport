package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toPixelMap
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

    @Test fun minuteRefreshKeepsTheViewportOfTheCurrentBodySelection() {
        val sample=world.copy(pains=listOf(Pain("viewport","genou","both",2,world.now,"",emptySet())))
        val snapshot=mutableStateOf<SelfWorld?>(sample)
        compose.setContent {MaterialTheme {Box(Modifier.size(360.dp,480.dp)) {
            DigitalBody2027(snapshot.value,null,{}, {},prepareFigure={null},openPlan={})
        }}}
        compose.awaitOrDump("commandes avant défilement") {has("body-details")}
        compose.revealBodyTag("body-open-thread")
        compose.onNodeWithTag("body-open-thread").performScrollTo().assertIsDisplayed()
        fun position()=compose.onNodeWithTag("digital-body").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
        val before=position()
        assertTrue("Le parcours doit réellement quitter le début",before>0f)
        for (minute in 1..2) {
            compose.runOnIdle {snapshot.value=null}
            compose.onNodeWithTag("digital-body-loading").performScrollTo().assertIsDisplayed()
            compose.runOnIdle {snapshot.value=sample.copy(now=sample.now+minute*60_000)}
            compose.awaitOrDump("nouvelle lecture après rafraîchissement") {has("body-details")}
            compose.waitForIdle()
            // No reveal/scroll helper here: only the product can restore the reading position.
            assertEquals("Le rafraîchissement minute ne doit pas ramener au début",before,position(),1f)
            compose.onNodeWithTag("body-open-thread").performScrollTo().assertIsDisplayed()
        }
        compose.revealBodyTag("body-layer-PAIN")
        compose.onNodeWithTag("body-layer-PAIN").performScrollTo().performClick()
        val selectedPain=hasTestTag("body-layer-PAIN") and SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"affichée")
        compose.awaitOrDump("première image de la couche choisie") {
            has("body-details") && compose.onAllNodes(selectedPain,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("body-layer-PAIN",useUnmergedTree=true).assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"affichée"))
        assertEquals("Un changement volontaire repart de la figure",0f,position(),1f)
    }

    @Test fun firstSceneFrameContainsTheSilhouetteAndNoDetails() = minimalFrame(null)

    @Test fun touchingARegionPaintsItsHighlightBeforeSelectedFigureAndHistoryFinish() = immediateRegionPaint(false)

    @Test fun touchingTheKneePaintsItsKnownRegionBeforeSelectedFigureAndHistoryFinish() = immediateRegionPaint(true)

    @Test fun changingARestoredRegionPaintsTheNextSelectionBeforeItsFigureAndHistoryFinish() = immediateRegionPaint(false, restored = true)

    private fun immediateRegionPaint(pain: Boolean, restored: Boolean = false) {
        val anatomy = requireNotNull(world.anatomy)
        val exercise = requireNotNull(world.pack).exercises.first { anatomy[it.id]?.muscles?.containsValue(com.programmesport.anatomy.MuscleRole.PRIMARY) == true && !it.type.lowercase().contains("mobil") && it.families.none { family -> family.lowercase().contains("mobil") } }
        val at = world.now - 86_400_000L
        val sets = listOf(SetResult("immediate-set", "step", exercise.id, Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), reps = 8))
        val sample = if (pain) world.copy(pains = listOf(Pain("immediate-knee", "region:knee", "both", 3, at, "", emptySet()))) else world.copy(
            sessions = listOf(Session("immediate", Plan("immediate-plan", "Synthétique", "strength", emptyList()), at, null,
                stage = Stage.COMPLETE, actual = sets, finished = at + 600_000L)),
            activities = listOf(Activity("immediate", "strength", at, "UTC", duration = 600,
                sources = listOf(Source(Origin.MANUAL, "SYNTHÉTIQUE", at = at)), sets = sets)))
        val target = DigitalBody.scene(sample, if (pain) com.programmesport.experience.body.BodyLayer.PAIN else com.programmesport.experience.body.BodyLayer.LOAD,
            com.programmesport.experience.body.BodyWindow.ending(com.programmesport.experience.body.BodySpan.WEEK, sample.today, null), false).readings.first().id
        val initialRegion = if (restored) anatomy.taxonomy.broadRegions.first { region ->
            region.id.value != target && anatomy.taxonomy.structuresIn(region.id).any { it.id.value.startsWith("muscle:") }
        }.id.value else null
        val selection = mutableStateOf(initialRegion)
        val selectedFigureEntered = AtomicBoolean()
        val selectedRegionWithoutMuscles = AtomicBoolean()
        val blockSelectedFigure = AtomicBoolean(!restored)
        val releaseFigure = CountDownLatch(1)
        val releaseHistory = CountDownLatch(1)
        val wasAuto = compose.mainClock.autoAdvance
        val prepare: (List<Highlight>) -> NativeDrawOps? = { highlights ->
            if (blockSelectedFigure.get() && (selectedRegionWithoutMuscles.get() || highlights.any { it.role == com.programmesport.anatomy.HighlightRole.SELECTED })) {
                selectedFigureEntered.set(true)
                check(releaseFigure.await(30, TimeUnit.SECONDS))
            }
            compileHolo(highlights)
        }
        try {
            if (restored) compose.mainClock.autoAdvance = false
            compose.setContent { MaterialTheme { DigitalBody2027(sample, selection.value, {
                if (pain && it != null) selectedRegionWithoutMuscles.set(true)
                selection.value = it
            }, {},
                prepareFigure = prepare, readRegion = { w, r -> check(releaseHistory.await(30, TimeUnit.SECONDS)); DigitalBody.story(w, r) }, openPlan = {}) } }
            if (restored) {
                compose.waitUntil(30_000) {
                    compose.mainClock.advanceTimeByFrame(); compose.waitForIdle(); has("body-silhouette")
                }
                compose.onNodeWithTag("region-sheet").assertDoesNotExist()
            } else compose.awaitOrDump("silhouette initiale avant toucher") { has("body-details") && has("body-silhouette") }
            if (pain) {
                compose.revealBodyTag("body-layer-PAIN")
                compose.onNodeWithTag("body-layer-PAIN").performScrollTo().performClick()
                compose.awaitOrDump("couche douleurs avant toucher") { has("body-details") && has("body-silhouette") }
                compose.revealBodyTag("body-region-$target")
                compose.onNodeWithTag("body-region-$target").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("digital-body").performScrollToIndex(0)
            }
            val before = compose.onNodeWithTag("digital-body-figure").captureToImage().toPixelMap()
            if (restored) {
                // Existing host/navigation state, before the restored sheet opens. Physical
                // row taps are exercised separately; no interaction is invented behind a modal.
                compose.runOnIdle { blockSelectedFigure.set(true); selection.value = target }
            } else {
                val tag = "body-region-$target"
                compose.onNodeWithTag("digital-body").performScrollToNode(hasTestTag(tag))
                compose.mainClock.autoAdvance = false
                compose.onNodeWithTag(tag).performTouchInput { click() }
            }
            compose.waitUntil(30_000) {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                selectedFigureEntered.get()
            }
            // This is an ordering witness, not a physical-device latency measurement.
            compose.onNodeWithTag("body-silhouette").performScrollTo().assertIsDisplayed()
            val after = compose.onNodeWithTag("digital-body-figure").captureToImage().toPixelMap()
            var litPixels = 0
            for (y in 0 until minOf(before.height, after.height)) for (x in 0 until minOf(before.width, after.width)) {
                val a = after[x, y]; val b = before[x, y]
                if (a.blue > b.blue + .08f && a.blue - a.red > b.blue - b.red + .08f) litPixels++
            }
            assertTrue("La région touchée doit réellement s'éclairer pendant que son calcul est bloqué", litPixels > 20)
            assertEquals(1L, releaseFigure.count)
            assertEquals(1L, releaseHistory.count)
        } finally {
            releaseFigure.countDown(); releaseHistory.countDown(); compose.mainClock.autoAdvance = wasAuto
        }
    }

    @Test fun firstRegionFrameContainsTheSelectedSilhouetteAndTitleBeforeTheSheet() =
        minimalFrame(world.anatomy!!.taxonomy.let { taxonomy ->
            taxonomy.broadRegions.first { region -> taxonomy.structuresIn(region.id).any { it.id.value.startsWith("muscle:") } }.id.value
        })

    private fun minimalFrame(region: String?) {
        val selected=AtomicBoolean()
        val selection=mutableStateOf<String?>(null)
        val auto=compose.mainClock.autoAdvance
        compose.mainClock.autoAdvance=false
        try {
            compose.setContent {MaterialTheme {DigitalBody2027(world,selection.value,{selection.value=it}, {},
                prepareFigure={highlights->
                    selected.set(highlights.any {it.role==com.programmesport.anatomy.HighlightRole.SELECTED})
                    compileHolo(highlights)
                },openPlan={})}}
            if (region != null) {
                compose.mainClock.autoAdvance=true
                compose.awaitOrDump("scène complète avant sélection") {has("body-details")}
                compose.mainClock.autoAdvance=false
                compose.runOnIdle {selection.value=region}
            }
            compose.waitUntil(30_000) {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                has("body-silhouette") && (region==null || selected.get())
            }
            compose.onNodeWithTag("digital-body-figure").performScrollTo().assertIsDisplayed()
            // Force an actual native Canvas drawing in the host, which normally skips traversals.
            // Pixels prove the first image contains anatomy rather than a tagged empty container.
            val image=compose.onNodeWithTag("digital-body-figure").captureToImage()
            val pixels=image.toPixelMap()
            var anatomyPixels=0
            for(y in 0 until image.height step 3) for(x in 0 until image.width step 3) {
                val pixel=pixels[x,y]
                if(pixel.blue>.2f && pixel.red>.08f && pixel.alpha>.5f) anatomyPixels++
            }
            assertTrue("La première image doit contenir la silhouette dessinée",anatomyPixels>100)
            compose.onNodeWithTag("body-empty").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("body-details").assertDoesNotExist()
            compose.onNodeWithTag("region-sheet").assertDoesNotExist()
            if (region!=null) {
                assertTrue("La silhouette doit contenir la sélection réelle",selected.get())
                compose.onNodeWithTag("body-region-first-title").performScrollTo().assertIsDisplayed()
            }
            compose.mainClock.autoAdvance=true
            compose.awaitOrDump("détails après première image") {has("body-details")}
            if(region!=null) compose.awaitOrDump("fiche après première image") {has("region-sheet")}
        } finally {compose.mainClock.autoAdvance=auto}
    }

    @Test fun automaticVoyageKeepsPlayingAcrossTwoDeferredPeriodChanges() {
        val sample=world.copy(pains=listOf(
            Pain("voyage-old","genou","both",2,world.now-100*86_400_000L,"",emptySet()),
            Pain("voyage-now","genou","both",2,world.now,"",emptySet())))
        val periods=com.programmesport.experience.body.BodyVoyage.periods(sample,
            com.programmesport.experience.body.VoyageUnit.MONTH)
        assertTrue(periods.size>=4)
        fun click(tag:String) {
            compose.revealBodyTag(tag)
            compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) {it()}
        }
        fun label()=compose.onAllNodesWithTag("body-voyage-label",useUnmergedTree=true).fetchSemanticsNodes()
            .singleOrNull()?.config?.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) {null}
            ?.joinToString {it.text}
        compose.setContent {MaterialTheme {DigitalBody2027(sample,null,{}, {},prepareFigure={null},openPlan={})}}
        compose.awaitOrDump("commandes initiales") {has("body-details")}
        click("body-voyage-MONTH")
        compose.awaitOrDump("mois en cours") {label()==periods.last().labelFr}
        for(index in periods.lastIndex-1 downTo 0) {
            click("body-voyage-previous")
            compose.awaitOrDump("mois précédent $index") {label()==periods[index].labelFr}
        }
        click("body-voyage-play")
        compose.onNodeWithTag("body-voyage-play").assertTextEquals("Pause")
        for(index in 1..2) {
            compose.mainClock.advanceTimeBy(1_620L)
            compose.awaitOrDump("lecture automatique $index") {label()==periods[index].labelFr}
            compose.onNodeWithTag("body-voyage-play").assertTextEquals("Pause")
        }
        click("body-voyage-play")
        compose.onNodeWithTag("body-voyage-play").assertTextEquals("Lire")
    }

    @Test fun minuteRefreshKeepsTheChosenPeriodAndComparisonThroughTheLoadingGap() {
        val sample=world.copy(pains=listOf(Pain("refresh-pain","genou","both",2,world.now,"",emptySet())))
        val snapshot=mutableStateOf<SelfWorld?>(sample)
        compose.setContent {MaterialTheme {DigitalBody2027(snapshot.value,null,{}, {},prepareFigure={null},openPlan={})}}
        compose.awaitOrDump("commandes initiales") {has("body-details")}
        compose.onNodeWithTag("body-span-MONTH").performSemanticsAction(SemanticsActions.OnClick) {it()}
        compose.revealBodyTag("body-compare")
        compose.onNodeWithTag("body-compare").performSemanticsAction(SemanticsActions.OnClick) {it()}
        compose.revealBodyTag("body-compare")
        compose.onNodeWithTag("body-span-MONTH").assertIsSelected()
        compose.onNodeWithTag("body-compare").assertIsOn()
        compose.runOnIdle {snapshot.value=null}
        compose.awaitOrDump("rafraîchissement de l’hôte") {has("digital-body-loading")}
        compose.runOnIdle {snapshot.value=sample.copy(now=sample.now+60_000L)}
        compose.awaitOrDump("nouveau monde lisible") {has("body-details")}
        compose.onNodeWithTag("body-span-MONTH").assertIsSelected()
        compose.onNodeWithTag("body-compare").assertIsOn()
    }

    @Test fun nothingExceptKnownFactsIsComposedBeforeTheFirstSilhouette() {
        val release=CountDownLatch(1);val entered=AtomicBoolean()
        try {
            compose.setContent {MaterialTheme {DigitalBody2027(world,null,{}, {},
                prepareFigure={entered.set(true);check(release.await(10,TimeUnit.SECONDS));null},openPlan={})}}
            compose.awaitOrDump("faits connus avant silhouette") {entered.get() && has("body-empty")}
            compose.onNodeWithTag("body-layer-LOAD").assertDoesNotExist()
            compose.onNodeWithTag("body-first-test").assertDoesNotExist()
            compose.onNodeWithTag("body-honesty").assertDoesNotExist()
            compose.onNodeWithTag("region-sheet").assertDoesNotExist()
        } finally {release.countDown()}
    }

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
        compose.awaitOrDump("lecture connue et liste différée") {has("body-summary") && has("body-details")}
        val tag="body-region-${target.id}"
        compose.onNodeWithTag(tag).assertDoesNotExist()
        compose.onNodeWithTag("digital-body").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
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
            compose.awaitOrDump("sept jours lisibles sans parcours de dates") {has("body-empty") && has("body-details")}
            assertEquals(0,calls.get())
            compose.onNodeWithTag("body-span-ALL").performSemanticsAction(SemanticsActions.OnClick) {it()}
            compose.awaitOrDump("borne historique hors Main") {has("digital-body") && calls.get()==1}
            assertFalse(main.get());assertFalse(has("body-empty"))
            release.countDown()
            compose.awaitOrDump("historique complet prêt") {has("body-empty") && has("body-window-label")}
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
            compose.awaitOrDump("lecture initiale") {(has("body-empty") || has("body-summary")) && has("body-details")}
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
        compose.onNodeWithTag("region-exercise-synthetic-199").performScrollTo().assertIsDisplayed().performClick()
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
            compose.onNodeWithTag("body-empty",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
                .assertTextEquals("Ton corps s'allumera après ta première séance.")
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
            compose.awaitOrDump("fiche différée avant lecture de l’histoire",10_000) {
                has("region-title") && has("region-reading") && calls.get()==1
            }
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
