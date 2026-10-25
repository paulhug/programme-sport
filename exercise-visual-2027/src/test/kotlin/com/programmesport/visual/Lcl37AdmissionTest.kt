package com.programmesport.visual

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.rig3d.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Reception of the two complete L-CL-37 proposals; renders are evidence, not pixel locks. */
class Lcl37AdmissionTest {
    @Test fun rowAndRdlKeepContactsThroughoutMotionAndExposeVisibleFaults() {
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val out = File("build/lcl37-reception").apply { mkdirs() }
        for (m in listOf(BarRow3D, BarRdl3D)) {
            val guide = ExerciseGuide2027.parse(requireNotNull(javaClass.getResourceAsStream("/guides/${m.exerciseId}.json"))
                .bufferedReader().use { it.readText() })
            for (i in 0..100) {
                val frame = m.frame(i / 100f)
                val check = Invariants3.check(frame.pose, frame.contacts)
                assertTrue("${m.exerciseId} phase $i: $check", check.boneErrorMm < .05f &&
                    check.contactErrorMm < 1.5f && check.symmetryErrorMm < .5f && check.breaches.isEmpty())
            }
            val faults = guide.errors.mapNotNull { e -> e.fault?.let { Fault3.of(it, e.titleFr, e.id) } }
            assertTrue("${m.exerciseId}: drawable faults", faults.isNotEmpty())
            for (theme in AnatomyTheme.entries) {
                val fig = Figure3D(theme)
                fun write(name: String, scene: ExerciseScene) {
                    File(out, "${m.exerciseId}-${theme.name}-$name.svg").writeText(AnatomySvg2027.ops(
                        listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, 480, 360, name))
                }
                for (phase in listOf(0f, .5f, 1f)) {
                    write("2d-$phase", visual.render(m.motion, theme, VisualOptions(focusPhase = phase,
                        ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false)))
                    for (view in NamedView.entries) {
                        val scene = fig.render(m, phase, view.view)
                        assertTrue(scene.ops.isNotEmpty())
                        File(out, "${m.exerciseId}-${theme.name}-${view.name}-$phase.svg")
                            .writeText(Rig3DPreviews.svg(scene, 480, theme, 360))
                    }
                }
                for (fault in faults) {
                    val phase = FaultStudies.of(m, fault).phase
                    val good = m.frame(phase).pose.joints()
                    val bad = m.frame(phase, fault).pose.joints()
                    assertTrue("${m.exerciseId} ${fault.name}: visible 3D difference",
                        good.keys.maxOf { (bad.getValue(it) - good.getValue(it)).length } > 12f)
                    File(out, "${m.exerciseId}-${theme.name}-fault-${fault.name}.svg").writeText(
                        Rig3DPreviews.svg(fig.render(m, phase, NamedView.PROFILE.view,
                            Figure3D.Options(fault = fault, guideGhost = true)), 480, theme, 360))
                }
                write("thumb", requireNotNull(GuideThumbnails.scene(visual, m.exerciseId, theme)))
            }
        }
    }
}
