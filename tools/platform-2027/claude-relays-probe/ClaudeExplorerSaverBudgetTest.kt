package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.anatomy.*
import com.programmesport.visual.*
import com.programmesport.visual.explorer.*
import com.programmesport.visual.guide.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import java.io.File
import java.lang.management.ManagementFactory
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClaudeExplorerSaverBudgetTest {
    @get:Rule val compose=createComposeRule()
    private fun allocated():Long? {
        val bean=ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean ?: return null
        if(!bean.isThreadAllocatedMemorySupported)return null
        bean.isThreadAllocatedMemoryEnabled=true
        @Suppress("DEPRECATION") val thread=Thread.currentThread().id
        return bean.getThreadAllocatedBytes(thread).takeIf {it>=0}
    }
    private data class Sample(val ms:Double,val bytes:Long?)
    private fun sample(block:()->Unit):Sample {
        val a=allocated();val start=System.nanoTime();block();val ms=(System.nanoTime()-start)/1e6
        val b=allocated();return Sample(ms,if(a!=null && b!=null)b-a else null)
    }
    private fun Sample.json()=buildJsonObject {put("ms",ms);bytes?.let {put("jvmThreadAllocatedBytesApprox",it)}}
    @Test fun measureFormerSceneBasedRestoreAndWorkerValidatedRestoreForFiveGuides():Unit=runBlocking {
        compose.setContent {}
        val anatomy=AnatomyV2.default;val rows=mutableListOf<JsonObject>()
        for(id in Guides.IDS) for(detailed in listOf(false,true)) for(valid in listOf(false,true)) {
            val explorer=ExerciseExplorer(Guides.of(id)!!,ExerciseMotions.of(id)!!,anatomy.taxonomy,anatomy.exercises)
            val assets=prepareClaudeExplorerHost(explorer,anatomy.taxonomy,ClaudeCatalogSelectionPolicy(id,anatomy.taxonomy,anatomy.exercises))
            val old=ClaudeLegacySaverBaseline(explorer,anatomy.taxonomy);val fresh=assets.codec
            val muscle=explorer.scene(ExplorerState()).touch.mapNotNull {(it.target as? TouchTarget.Muscle)?.structure}.first()
            val state=ExplorerState(t=explorer.timeline.durationS*(if(detailed).75f else .25f),
                layers=if(valid) {if(detailed)Layer.DEFAULT else setOf(Layer.MUSCLES)} else emptySet(),
                selection=Selection.Muscle(muscle),zoom=2f,panX=12f,panY=9f,playing=true)
            val text=fresh.encode(state);var oldState:ExplorerState?=null;var newState:ExplorerState?=null
            var oldCold=Sample(0.0,null);var newCold=oldCold
            val oldWarm=mutableListOf<Sample>();val newWarm=mutableListOf<Sample>()
            compose.runOnIdle {
                assertSame("Saver measurements use the Robolectric main looper",Looper.getMainLooper(),Looper.myLooper())
                oldCold=sample {oldState=old.decode(text,false)}
                newCold=sample {newState=fresh.decode(text,false)}
                repeat(9) {
                    oldWarm+=sample {oldState=old.decode(text,false)}
                    newWarm+=sample {newState=fresh.decode(text,false)}
                }
            }
            assertNotNull(newState)
            var normalized:ClaudePreparedGuide?=null
            val worker=sample {normalized=runBlocking {prepareClaudeGuide(explorer,newState!!,AnatomyTheme.LIGHT,assets.referenceBounds,validateRestoredSelection=true,selectionAllowed=assets.selectionAllowed)}}
            // The former visibility check consulted raw scene.touch, which can contain unpainted muscles.
            // Compare conserved numeric/layer metadata; the intended invalid-selection correction is explicit.
            assertEquals(oldState?.copy(selection=null),normalized!!.state.copy(selection=null))
            if(valid)assertEquals(oldState?.selection,normalized!!.state.selection)
            assertFalse(normalized!!.state.playing);assertFalse(normalized!!.state.scrubbing)
            if(!valid)assertNull(normalized!!.state.selection)
            rows+=buildJsonObject {
                put("exercise",id);put("scene",if(!valid)"no-layers" else if(detailed)"detailed-layers" else "simple-layers")
                put("timelinePosition",if(detailed)"late" else "early")
                put("selection",if(valid)"visible" else "no-longer-visible")
                put("oldFirstDecode",oldCold.json());put("newFirstDecode",newCold.json())
                put("oldWarm",JsonArray(oldWarm.map {it.json()}));put("newWarm",JsonArray(newWarm.map {it.json()}))
                put("workerPrepareRoundTripIncludingDispatchAndNativeCompile",worker.json())
            }
        }
        val output=buildJsonObject {
            put("claude",System.getProperty("claudeProbeSha"));put("baselineWork","57467b9d0e0eca24cfe8b3ad6108391bfe796133")
            put("runtime","Robolectric SDK36 native Skia, JDK21; main-looper restore, worker scene/validation")
            put("coldDefinition","First decode for a fresh codec/explorer after common resource and host metadata preparation; NOT fresh JVM, process death, ART or Galaxy")
            put("warmSamples",9);put("limits","Descriptive samples, not a device latency target. JVM allocation is thread-local approximate. Worker wall time includes coroutine dispatch and Android Path/Paint compile; bytes on calling thread exclude worker allocations.")
            put("rows",JsonArray(rows))
        }
        File("build/reports/platform-2027-host/saver-restore.json").apply {parentFile.mkdirs();writeText(Json {prettyPrint=true}.encodeToString(JsonObject.serializer(),output))}
    }
}
