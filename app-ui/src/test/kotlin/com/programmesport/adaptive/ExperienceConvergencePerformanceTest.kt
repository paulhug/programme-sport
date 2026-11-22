package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.outdoor.OutdoorScenes
import com.programmesport.experience.pedagogy.EssentialGuides
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Actual resource/scene/JSON paths on the host JVM; no Galaxy, frame-rate or Android memory claim. */
class ExperienceConvergencePerformanceTest {
    @Test fun boundedPedagogyCacheAndLongRoutePreparationAreMeasuredWithoutTimingThresholds() {
        fun ms(block: () -> Unit): Double { val t=System.nanoTime();block();return (System.nanoTime()-t)/1e6 }
        fun median(block: () -> Unit) = List(5) { ms(block) }.sorted()[2]
        val indexMs=ms {
            assertEquals(190, EssentialGuides.IDS.size) // same catalogue size as PedagogyTest
            assertTrue(EssentialGuides.IDS.containsAll(setOf("hamstring_stretch", "adductor_straddle_stretch", "couch_stretch", "downhill_walk")))
        }
        val coldSheetMs=ms { assertNotNull(EssentialGuides.of("kb_swing")) }
        val warmSheetMs=median { repeat(100) { assertNotNull(EssentialGuides.of("kb_swing")) } }/100
        System.gc()
        val runtime=Runtime.getRuntime()
        val before=runtime.totalMemory()-runtime.freeMemory()
        val allMs=ms { EssentialGuides.IDS.forEach { assertEquals(it,EssentialGuides.of(it)!!.exerciseId) } }
        System.gc()
        val heapDelta=runtime.totalMemory()-runtime.freeMemory()-before
        val points=List(20_000) { i -> GeoPoint(45+i*.0000005,6.0,1000.0+(i%100)) }
        val route=RunningRoute("convergence-dense", "SYNTHETIC",points.first(),points,1110.0,null,null,
            mode=RunMode.TRAIL,computedAt=1,closed=false,elevationProfile=points)
        var samples=0
        val profileMs=median { samples=OutdoorScenes.profile(route)!!.samples.size }
        assertEquals(points.size,samples)
        val alternatives=List(12) { i -> route.copy(id="alternative-$i",points=points.take(2000).map { it.copy(lon=6.0+i*.0001) },elevationProfile=emptyList()) }
        var styleBytes=0
        val styleMs=median { styleBytes=routeMapStyle(emptyList(),route,alternatives,route.origin,null,emptyList(),null,false).toByteArray().size }
        val data=buildJsonObject {
            put("level","JVM source preparation")
            put("java",System.getProperty("java.version"));put("repetitions",5)
            put("essential_count",EssentialGuides.IDS.size);put("index_cold_ms",indexMs);put("sheet_cold_ms",coldSheetMs)
            put("sheet_warm_ms",warmSheetMs);put("all_essential_load_ms",allMs);put("heap_delta_approx_bytes",heapDelta)
            put("profile_points",20_000);put("profile_median_ms",profileMs)
            put("alternatives",12);put("points_per_alternative",2000);put("style_bytes",styleBytes);put("style_median_ms",styleMs)
            put("limits","Host JVM, GC estimate, no timing gate; excludes native View/JNI/GPU/battery and Galaxy.")
        }
        File("build/convergence-performance.json").apply { parentFile.mkdirs();writeText(data.toString()+"\n") }
    }

}
