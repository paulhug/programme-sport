package com.programmesport.visual

import kotlin.math.abs
import kotlin.math.acos
import org.junit.Assert.*
import org.junit.Test
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyPalette2027

/** Contact checks supplement the mandatory independent visual reviews; they do not admit a figure. */
class D35SketchGeometryTest {
    private fun figure(id: String): AuthoredFigure {
        val text=requireNotNull(javaClass.getResourceAsStream("/poses2027/$id.json")).bufferedReader().use { it.readText() }
        return AuthoredPose2027.build(AuthoredPose2027.parse(text))
    }

    @Test fun allThreeAuthoredStretchesRespectHumanLimitsAndTheFloor() {
        for (id in listOf("hamstring_stretch", "adductor_straddle_stretch", "couch_stretch")) {
            val f = figure(id)
            assertTrue("$id: ${f.blocking}", f.blocking.isEmpty())
            assertEquals(4, f.spec.sequence!!.size)
        }
    }

    @Test fun theRenderedKneeContourActuallyTouchesTheCushionInEveryPhase() {
        val f = figure("couch_stretch")
        for (p in f.spec.sequence!!) {
            val skinBottom = AuthoredPose2027.outline(f.poses[p], "near_knee").maxOf { it.y }
            val pad = f.world.props[p].single { it.id == "knee_pad" }
            assertEquals("The skin must touch; a 10-unit accepted gap is visually wrong",skinBottom,pad.pts.first().y-pad.h,.01f)
        }
    }

    @Test fun downhillUsesAnActualInclineWithTwoFootContactsAndVerticalGravity() {
        assertTrue(D35DownhillWalk2027.SLOPE > 0 && D35DownhillWalk2027.SLOPE <= .10f)
        for (i in 0..2) {
            val p = D35DownhillWalk2027.poseAt(i)
            assertEquals("No rolled camera or globally rotated person", -Math.PI.toFloat()/2f,p.trunk,.00001f)
            for (side in Near.entries) {
                val foot = AuthoredPose2027.outline(p, if (side==Near.NEAR) "near_foot" else "far_foot")
                assertEquals(0f,foot.minOf { D35DownhillWalk2027.groundAt(it.x)-it.y },.001f)
                assertEquals(Bones.THIGH,(p.knee(side)-p.hipOf(side)).length,.001f)
                assertEquals(Bones.SHANK,(p.ankle(side)-p.knee(side)).length,.001f)
            }
            assertTrue(AuthoredPose2027.outline(p,"all").all { it.y <= D35DownhillWalk2027.groundAt(it.x)+.001f })
        }
        val stride = D35DownhillWalk2027.poseAt(1)
        assertTrue("The front foot is actually farther downhill",stride.ankle(Near.NEAR).y>stride.ankle(Near.FAR).y)
        assertTrue(D35DownhillWalk2027.poseAt(2).hip.y>D35DownhillWalk2027.poseAt(0).hip.y)
    }

    @Test fun elevatedAdductorCameraPreservesThePoseAndShowsTheLegOpening() {
        val f = figure("adductor_straddle_stretch")
        for (body in f.bodies) {
            val camera = D35AdductorSketch2027.camera(body)
            for (side in Near.entries) {
                assertEquals((body.knee.getValue(side)-body.hip.getValue(side)).length,
                    (camera.knee.getValue(side)-camera.hip.getValue(side)).length,.001f)
                assertEquals((body.ankle.getValue(side)-body.knee.getValue(side)).length,
                    (camera.ankle.getValue(side)-camera.knee.getValue(side)).length,.001f)
            }
            val p=FrontRig2027.project(camera,FigureView.FRONT)
            val a=p.ankle.getValue(Near.NEAR)-p.hip.getValue(Near.NEAR)
            val b=p.ankle.getValue(Near.FAR)-p.hip.getValue(Near.FAR)
            val angle=Math.toDegrees(acos(((a.x*b.x+a.y*b.y)/(a.length*b.length)).coerceIn(-1f,1f)).toDouble())
            assertTrue("A complete-looking split was the actual visual defect ($angle)",angle in 45.0..140.0)
        }
    }

    @Test fun downhillFrameContainsTheHeadAndBothFeetInBothThemesAndThumbnails() {
        val a=AnatomyV2.default; val visual=ExerciseVisual2027(a.taxonomy,a.exercises)
        for(theme in listOf(AnatomyTheme.LIGHT,AnatomyTheme.DARK)) for(thumb in listOf(false,true)) for(step in 0..3) {
            val painter=FigurePainter(a.taxonomy,AnatomyPalette2027.of(theme))
            val scene=D35DownhillWalk2027.scene(visual,painter,theme,step,thumb)
            val index=if(thumb)1 else listOf(0,1,1,2)[step]
            assertTrue("The actual head was cropped in the first render",AuthoredPose2027.outline(D35DownhillWalk2027.poseAt(index),"all")
                .all { scene.viewBox.contains(it.toPoint()) })
        }
    }

    @Test fun downhillAuthoredDocumentSelectsTheSlopeAndRefusesAFlatOrAlteredAlias() {
        val spec=D35DownhillWalk2027.spec()
        val built=AuthoredPose2027.build(spec)
        assertTrue(built.blocking.toString(),built.blocking.isEmpty())
        assertEquals((0..2).map(D35DownhillWalk2027::poseAt),built.poses)
        for (forged in listOf(spec.copy(setting="floor"),spec.copy(frames=spec.frames.reversed()))) {
            assertTrue("A flat or altered document must not inherit the reviewed terrain",runCatching { AuthoredPose2027.build(forged) }.isFailure)
        }
    }
}
