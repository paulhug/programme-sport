package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.copilot.AskAction
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import org.junit.Assert.*
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp")
class StoryRefreshChoiceTest {
    @get:Rule val compose=createComposeRule()

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun galleryViewportKeepsItsLowerSignatureAndFreshReportAcrossRefreshButResetsWhenLeaving() {
        val now=1_794_000_000_000L
        val pack=ContentPack.load()
        val anatomy=AnatomyV2.default.exercises
        val exercise=pack.exercises.first { anatomy[it.id]?.muscles?.containsValue(MuscleRole.PRIMARY)==true }
        // The closed Session/Plan/SetResult pattern is the one used by ChaptersJourneyTest.
        val sessions=(0..23).map { index ->
            // Chapters retain one load record per exercise and month: give every signature its month.
            val start=java.time.LocalDate.of(2026,11,4).minusMonths(index.toLong()).atTime(18,0)
                .atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
            val id="gallery-$index-${index*index*7919+13}"
            val step=Step("st",exercise.id,Block.MAIN,3,8,rest=120,instruction="",purpose="")
            val sets=(1..3).map { ordinal -> SetResult("$id-$ordinal",step.id,step.exercise,step.block,ordinal,
                start+ordinal*240_000,Load(LoadKind.BAR_TOTAL,40.0+(23-index)*.5,tare=20.0),reps=8,techniqueOk=true) }
            Session(id,Plan("p-$id","Séance synthétique $index","strength",listOf(step)),start,null,
                stage=Stage.COMPLETE,actual=sets,done=setOf(step.id),finished=start+2_400_000)
        }
        val activities=sessions.map { session -> Activity(session.id,"strength",session.started,"UTC",duration=2400,
            sources=listOf(Source(Origin.MEASURED,"Programme Sport",at=session.started)),sets=session.actual) }
        val initial=SelfWorld(now=now,zone=ZoneId.of("UTC"),pack=pack,anatomy=anatomy,sessions=sessions,activities=activities)
        val target=sessions[18]
        val refreshed=initial.copy(now=now+60_000,sessions=sessions.map {
            if(it.id==target.id) it.copy(plan=it.plan.copy(name="Bilan actualisé synthétique")) else it
        })
        val world=mutableStateOf<SelfWorld?>(initial)
        val revision=mutableStateOf("before")
        val opened=mutableListOf<String>()
        compose.setContent {
            val currentRevision=revision.value
            MaterialTheme(colorScheme=sportColors(false)) {
                Story2027(world.value,pack.exercises.associateBy {it.id},null,{}, {opened+="$currentRevision:$it"})
            }
        }
        compose.onNodeWithTag("story-view-gallery").performClick()
        fun awaitGallery()=compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("gallery").fetchSemanticsNodes().isNotEmpty()
        }
        fun grid()=compose.onNodeWithTag("gallery")
        fun tile()=compose.onNodeWithTag("gallery-tile-${target.id}",useUnmergedTree=true)
        fun position()=grid().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        awaitGallery()
        compose.onNodeWithTag("gallery-records").performClick().assertIsSelected()
        grid().performScrollToNode(hasTestTag("gallery-tile-${target.id}"))
        tile().assertIsDisplayed()
        val beforeTop=tile().fetchSemanticsNode().boundsInRoot.top
        val beforePosition=position()
        assertTrue("A lower signature must actually be visible",beforePosition>1f)
        compose.runOnIdle {world.value=null}
        compose.onNodeWithTag("story-loading").assertExists()
        grid().assertDoesNotExist()
        compose.runOnIdle {revision.value="after";world.value=refreshed}
        awaitGallery()
        // No reveal/scroll after refresh: this is the retained viewport on the fresh reports.
        assertEquals("Gallery viewport jumped during refresh",beforePosition.toDouble(),position().toDouble(),2.0)
        tile().assertIsDisplayed()
        assertEquals(beforeTop.toDouble(),tile().fetchSemanticsNode().boundsInRoot.top.toDouble(),2.0)
        assertTrue(tile().fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
            .any {it.contains("Bilan actualisé synthétique") && it.contains("record de charge")})
        tile().performClick()
        assertEquals(listOf("after:${target.id}"),opened)
        compose.onNodeWithTag("story-view-records").performClick()
        compose.onNodeWithTag("story-view-gallery").performClick()
        awaitGallery()
        assertEquals(0.0,position().toDouble(),0.0)
        compose.onNodeWithTag("gallery-all").assertIsSelected()
    }

    @Test fun recordsScrollAndOpenHistorySurviveRefreshWithFreshFactsButResetWhenLeavingRecords() {
        val now=1_794_000_000_000L
        val activities=listOf("run","walk","bike").flatMapIndexed { family,sport ->
            (0..11).map { mark ->
                val at=now-(family+11-mark)*86_400_000L
                Activity("$sport-$mark",sport,at,"UTC",duration=3600,distanceM=(mark+1)*1000.0,
                    sources=listOf(Source(Origin.MEASURED,"Synthetic",at=at)))
            }
        }
        val previousTop=activities.single {it.id=="bike-11"}
        val initial=SelfWorld(now=now,zone=ZoneId.of("UTC"),activities=activities)
        val refreshed=initial.copy(now=now+60_000,activities=activities.filterNot {it.id==previousTop.id}+
            previousTop.copy(id="fresh-bike-top",distanceM=14000.0))
        val world=mutableStateOf<SelfWorld?>(initial)
        val acted=mutableListOf<AskAction>()
        compose.setContent { MaterialTheme(colorScheme=sportColors(false)) {
            Story2027(world.value,emptyMap(),null,{ acted+=it },{})
        } }
        compose.onNodeWithTag("story-view-records").performClick()
        fun wall()=compose.onNodeWithTag("records-wall")
        fun awaitWall()=compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("records-wall").fetchSemanticsNodes().isNotEmpty()
        }
        fun position()=wall().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        fun reference()=compose.onNodeWithText("première référence",substring=true,useUnmergedTree=true)
        awaitWall()
        wall().performScrollToNode(hasTestTag("record-dist-BIKE"))
        compose.onNodeWithTag("record-history-toggle-dist-BIKE",useUnmergedTree=true).performScrollTo().performClick()
        reference().performScrollTo().assertIsDisplayed()
        val beforePosition=position()
        val beforeTop=reference().fetchSemanticsNode().boundsInRoot.top
        assertTrue("A lower record must really have been scrolled to",beforePosition>1f)
        compose.runOnIdle { world.value=null }
        compose.onNodeWithTag("story-loading").assertExists()
        wall().assertDoesNotExist()
        compose.runOnIdle { world.value=refreshed }
        awaitWall()
        // No scrolling or reveal helper after refresh: this must be the preserved viewport.
        assertEquals("Records viewport jumped during the refresh",beforePosition.toDouble(),position().toDouble(),2.0)
        reference().assertIsDisplayed()
        assertEquals(beforeTop.toDouble(),reference().fetchSemanticsNode().boundsInRoot.top.toDouble(),2.0)
        val record=compose.onNodeWithTag("record-dist-BIKE",useUnmergedTree=true)
        record.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Historique ouvert"))
        compose.onNodeWithTag("record-value-dist-BIKE",useUnmergedTree=true).assertTextEquals("14")
        val sourceAction=record.fetchSemanticsNode().config[SemanticsActions.CustomActions].single {it.label=="Ouvrir la source"}
        compose.runOnIdle {assertTrue(sourceAction.action())}
        assertEquals(listOf(AskAction.Open(SelfNode.Activity("fresh-bike-top"))),acted)
        compose.onNodeWithTag("story-view-gallery").performClick()
        compose.onNodeWithTag("story-view-records").performClick()
        awaitWall()
        assertEquals(0.0,position().toDouble(),0.0)
        compose.onNodeWithTag("records-rule").performScrollTo().assertIsDisplayed()
    }

    @Test fun openRecordHistorySurvivesRefreshWithFreshValuesAndSourceButResetsOnLeavingRecords() {
        val now=1_794_000_000_000L
        fun run(id:String,at:Long,distance:Double)=Activity(id,"run",at,"UTC",duration=3600,distanceM=distance,
            sources=listOf(Source(Origin.MEASURED,"Synthetic",at=at)))
        val reference=run("reference",now-86_400_000,5000.0)
        val initial=SelfWorld(now=now,zone=ZoneId.of("UTC"),activities=listOf(reference,run("previous-top",now,10000.0)))
        val refreshed=initial.copy(now=now+60_000,activities=listOf(reference,run("fresh-top",now,12000.0)))
        val world=mutableStateOf<SelfWorld?>(initial)
        val acted=mutableListOf<AskAction>()
        compose.setContent { MaterialTheme(colorScheme=sportColors(false)) {
            Story2027(world.value,emptyMap(),null,{ acted+=it },{})
        } }
        compose.onNodeWithTag("story-view-records").performClick()
        fun awaitRecord() = compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("record-dist-RUN",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
        }
        fun record()=compose.onNodeWithTag("record-dist-RUN",useUnmergedTree=true)
        awaitRecord()
        compose.onNodeWithTag("record-history-toggle-dist-RUN",useUnmergedTree=true).performScrollTo().performClick()
        record().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Historique ouvert"))
        compose.onNodeWithTag("record-history-dist-RUN",useUnmergedTree=true).assertExists()
        compose.runOnIdle { world.value=null }
        compose.onNodeWithTag("story-loading").assertExists()
        record().assertDoesNotExist()
        compose.runOnIdle { world.value=refreshed }
        awaitRecord()
        compose.onNodeWithTag("record-value-dist-RUN",useUnmergedTree=true).assertTextEquals("12")
        record().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Historique ouvert"))
        compose.onNodeWithTag("record-history-dist-RUN",useUnmergedTree=true).onChildren()
            .filter(hasText("12 km",substring=true)).assertCountEquals(1)
        val sourceAction=record().fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .single {it.label=="Ouvrir la source"}
        compose.runOnIdle { assertTrue(sourceAction.action()) }
        assertEquals(listOf(AskAction.Open(SelfNode.Activity("fresh-top"))),acted)
        compose.onNodeWithTag("story-view-gallery").performClick()
        compose.onNodeWithTag("story-view-records").performClick()
        awaitRecord()
        record().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Historique fermé"))
        compose.onNodeWithTag("record-history-dist-RUN",useUnmergedTree=true).assertDoesNotExist()
    }

    @Test fun galleryRecordFilterSurvivesAWorldRefreshButResetsWhenLeavingTheView() {
        val initial=SelfWorld(now=1_794_000_000_000,zone=ZoneId.of("UTC"))
        val world=mutableStateOf<SelfWorld?>(initial)
        compose.setContent { MaterialTheme(colorScheme=sportColors(false)) {
            Story2027(world.value,emptyMap(),null,{},{})
        } }
        compose.onNodeWithTag("story-view-gallery").performClick()
        fun awaitGallery() = compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("gallery-records").fetchSemanticsNodes().isNotEmpty()
        }
        awaitGallery()
        compose.onNodeWithTag("gallery-records").performClick().assertIsSelected()
        compose.runOnIdle { world.value=null }
        compose.onNodeWithTag("story-loading").assertExists()
        compose.onNodeWithTag("gallery-records").assertDoesNotExist()
        compose.runOnIdle { world.value=initial.copy(now=initial.now+60_000) }
        awaitGallery()
        compose.onNodeWithTag("story-view-gallery").assertIsSelected()
        compose.onNodeWithTag("gallery-records").assertIsSelected()
        compose.onNodeWithTag("gallery-all").assertIsNotSelected()
        compose.onNodeWithTag("story-view-chapters").performClick()
        compose.onNodeWithTag("story-view-gallery").performClick()
        awaitGallery()
        compose.onNodeWithTag("gallery-all").assertIsSelected()
        compose.onNodeWithTag("gallery-records").assertIsNotSelected()
    }
}
