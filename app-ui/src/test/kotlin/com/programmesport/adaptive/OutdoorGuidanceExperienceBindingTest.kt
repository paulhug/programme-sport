package com.programmesport.adaptive

import com.programmesport.experience.outdoor.*
import com.programmesport.nav.LiveGuidance
import com.programmesport.nav.CourseCues
import com.programmesport.outing.OutdoorKind
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

/** Le vrai runtime Grok nourrit la scène Claude ; l'adaptateur n'appelle jamais les sorties. */
class OutdoorGuidanceExperienceBindingTest {
    @Test fun realRuntimeFeedsTheSceneAndKeepsOneAnnouncementPerKeyAcrossPause() {
        val dir = Files.createTempDirectory("SYNTHETIC-guidance-experience").toFile()
        val output = mutableListOf<String>()
        val runtime = OutdoorGuidanceRuntime(dir)
        runtime.output = object : GuidanceOutput {
            override fun speak(cue: CourseCues.Cue) { output += cue.key }
            override fun haptic(motif: CourseCues.Haptic) { }
            override fun silence() { }
        }
        try {
            val route = com.programmesport.RunningRoute("fixture", "SYNTHETIC", com.programmesport.GeoPoint(48.0, 2.0),
                listOf(com.programmesport.GeoPoint(48.0, 2.0), com.programmesport.GeoPoint(48.01, 2.0)),
                1112.0, null, null, mode = com.programmesport.RunMode.EASY, computedAt = 1,
                travel = com.programmesport.TravelMode.WALK)
            assertTrue(runtime.open(route, OutdoorKind.WALK))
            runtime.onFix(48.0, 2.0, 100_000, 5.0)
            val first = requireNotNull(OutdoorGuidanceBinding.input(runtime.state.value))
            assertEquals(runtime.state.value.update?.alongM, first.alongM)
            assertEquals(runtime.state.value.lengthM, first.lengthM)
            assertEquals(100_000L, first.fixTimeMs)
            val scene = GuidanceSession2027().feed(first).scene(100_000, true)
            assertNotNull(scene)
            val count = output.size
            runtime.pauseGuidance()
            runtime.onFix(48.001, 2.0, 110_000, 5.0)
            assertEquals(100_000L, runtime.state.value.lastFixTimeMs)
            assertEquals(count, output.size)
            runtime.resumeGuidance()
            runtime.onFix(48.001, 2.0, 120_000, 5.0)
            val resumed = requireNotNull(OutdoorGuidanceBinding.input(runtime.state.value))
            assertEquals(120_000L, resumed.fixTimeMs)
            assertEquals(output.size, output.distinct().size)
            runtime.close()
            assertFalse(runtime.state.value.active)
        } finally { runtime.close(); dir.deleteRecursively() }
    }
}
