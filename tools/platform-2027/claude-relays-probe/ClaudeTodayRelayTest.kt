package com.programmesport.adaptive

import android.provider.Settings
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.Density
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import com.programmesport.experience.today.*
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real Claude Canvas components plus the prepared SavedState adapter, not a full Activity/process/Galaxy test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class ClaudeTodayRelayTest {
    @get:Rule val compose=createComposeRule()
    private val plan=Plan("synthetic-plan","SYNTHETIC séance","strength",listOf(
        Step("synthetic-step","bench",Block.MAIN,4,reps=6,rest=120,instruction="",purpose="")))
    private val now=ZonedDateTime.parse("2026-10-08T07:30:00Z")
    private fun scene(p:Plan=plan)=TodayComposer().compose(TodayInputs(now,Trajectory.Ready(listOf(PlannedSession(p,40,"modérée","haute",emptyList()))),
        activities=listOf(DayActivity("synthetic-activity",now.toLocalDate().minusDays(1),"SYNTHETIC marche",1800)),exerciseNames=mapOf("bench" to "SYNTHETIC développé")))
    @Test fun versionedCheckpointKeepsReferencesButDoesNotBindSegmentToAnotherPlanOrDay() {
        val scene=scene();val ui=TodayUi.initial(scene).copy(why=true,segmentFocus=0,rhythmFocus=12,sheet="synthetic-quote",quickActions=true)
        val checkpoint=ClaudeTodayCheckpoint.of("today-v1-2026-10-08",scene,ui)
        val text=Codec.json.encodeToString(ClaudeTodayCheckpoint.serializer(),checkpoint)
        val restored=ClaudeTodayCheckpoint.decode(text,checkpoint.key)!!
        assertEquals(ui,restored.resolve(scene))
        assertNull(restored.resolve(scene(plan.copy(id="synthetic-other-plan"))).segmentFocus)
        assertNull(ClaudeTodayCheckpoint.decode(text,"today-v1-2026-10-09"))
        assertNull(ClaudeTodayCheckpoint.decode(text.replace("\"version\":1","\"version\":2"),checkpoint.key))
        assertNull(ClaudeTodayCheckpoint.decode("{broken",checkpoint.key))
        assertFalse(text.contains("SYNTHETIC séance"));assertFalse(text.contains("1800"));assertFalse(text.contains("modérée"))
    }
    @Test fun realCanvasGesturesHaveSemanticAlternativesAtLargeTextAndRestoreWithoutEffects() {
        val scene=scene();val hero=(scene.pages[scene.todayPage] as DayPage.Today).hero as Hero.Session
        val owner=object:LifecycleOwner {val registry=LifecycleRegistry.createUnsafe(this);override val lifecycle=registry}
        owner.registry.currentState=Lifecycle.State.RESUMED
        val restoration=StateRestorationTester(compose);val effects=mutableListOf<TodayEffect>()
        lateinit var saved:MutableState<ClaudeTodayCheckpoint>
        var motion=true
        restoration.setContent {CompositionLocalProvider(LocalLifecycleOwner provides owner,LocalDensity provides Density(1f,2f)) {MaterialTheme {
            val key="today-v1-2026-10-08"
            saved=rememberSaveable(key,stateSaver=ClaudeTodayCheckpoint.saver(key)) {mutableStateOf(ClaudeTodayCheckpoint.of(key,scene,TodayUi.initial(scene)))}
            val ui=saved.value.resolve(scene)
            motion=rememberForegroundMotion()
            fun dispatch(event:TodayEvent) {
                val (next,fx)=TodayReducer.reduce(scene,ui,event)
                saved.value=ClaudeTodayCheckpoint.of(key,scene,next);effects.addAll(fx)
            }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SessionStructure(hero.timeline,ui.segmentFocus,dawn(),::dispatch)
                RhythmBand(scene.rhythm!!,ui.rhythmFocus,motion,::dispatch)
            }
        } } }
        val structure=compose.onNodeWithTag("today-structure")
        val segmentActions=structure.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(hero.timeline.segments.size,segmentActions.size)
        compose.runOnIdle {segmentActions.first().action()}
        val rhythmActions=compose.onNodeWithTag("today-rhythm").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(scene.rhythm!!.days.size,rhythmActions.size)
        compose.runOnIdle {rhythmActions[12].action()}
        val before=saved.value;val count=effects.size
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(before,saved.value);assertEquals(count,effects.size)
        assertEquals(12,saved.value.resolve(scene).rhythmFocus);assertEquals(0,saved.value.resolve(scene).segmentFocus)
        compose.runOnIdle {owner.registry.currentState=Lifecycle.State.STARTED}
        compose.waitForIdle();assertFalse(motion)
        compose.runOnIdle {owner.registry.currentState=Lifecycle.State.RESUMED
            Settings.Global.putFloat(ApplicationProvider.getApplicationContext<Context>().contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,0f)}
        compose.waitForIdle();assertFalse(motion)
    }
    @Test fun savedNextPageWaitsForAsyncSceneAndRestorationDoesNotReplayPageEffects() {
        val ready=TodayComposer().compose(TodayInputs(now,Trajectory.Ready(listOf(
            PlannedSession(plan,40,"modérée","haute",emptyList()),
            PlannedSession(plan.copy(id="synthetic-next"),30,"légère","normale",emptyList())))))
        var current by mutableStateOf(TodayComposer().compose(TodayInputs(now,Trajectory.Computing)))
        val key="today-v1-2026-10-08"
        val restored=ClaudeTodayCheckpoint.of(key,ready,TodayUi(ready.pages.lastIndex))
        val restoration=StateRestorationTester(compose);val effects=mutableListOf<TodayEffect>()
        var page=-1;lateinit var request:(Int)->Unit
        restoration.setContent {MaterialTheme {
            var saved by rememberSaveable(key,stateSaver=ClaudeTodayCheckpoint.saver(key)) {mutableStateOf(restored)}
            val pager=rememberPagerState(initialPage=current.todayPage) {current.pages.size}
            request=bindClaudeTodayPager(pager,current,saved,false) {index->
                val (next,fx)=TodayReducer.reduce(current,saved.resolve(current),TodayEvent.SettlePage(index))
                saved=ClaudeTodayCheckpoint.of(key,current,next);effects.addAll(fx)
            }
            page=pager.currentPage
            HorizontalPager(pager) {i->Text("SYNTHETIC ${current.pages[i].key}")}
        } }
        compose.waitForIdle();assertEquals(current.todayPage,page)
        compose.runOnIdle {current=ready}
        compose.awaitOrDump("logical Next page restored") {page==ready.pages.lastIndex}
        assertTrue(effects.isEmpty())
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle();assertEquals(ready.pages.lastIndex,page);assertTrue(effects.isEmpty())
        compose.runOnIdle {request(ready.todayPage)}
        compose.awaitOrDump("explicit user page selection") {page==ready.todayPage}
        assertEquals(1,effects.count {it is TodayEffect.Announce})
        assertEquals(1,effects.count {it is TodayEffect.Haptic})
    }
}
