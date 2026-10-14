package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Planches redessinées avec le personnage 2027 : planches SYNTHÉTIQUES de démonstration (mêmes coordonnées que les
 * planches « pompe au mur », « fente » et « crunch » de l'application). Prouvé : les os ne s'allongent jamais, un pied
 * au sol reste au sol, une main au mur reste au mur, un corps couché a son épaisseur au-dessus du sol, un corps dos au
 * sol a la poitrine vers le haut, la posture est reconnue, une tête en bas n'est pas convertie.
 */
class SketchRig2027Test {
    private fun p(x: Int, y: Int) = Vec(x / 100f, y / 100f)
    private fun pts(h: Vec, s: Vec, hip: Vec, e: Vec, hand: Vec, k: Vec, f: Vec, k2: Vec = k, f2: Vec = f) =
        SketchPoints(h, s, hip, e, hand, k, f, otherKnee = k2, otherFoot = f2)

    private val wallPushup = listOf(
        pts(p(54, 22), p(50, 34), p(42, 58), p(65, 36), p(81, 38), p(34, 73), p(26, 88)),
        pts(p(70, 34), p(64, 43), p(51, 62), p(70, 55), p(81, 38), p(39, 75), p(26, 88)),
    )
    private val lunge = listOf(
        pts(p(50, 14), p(50, 27), p(50, 50), p(52, 38), p(54, 50), p(52, 69), p(52, 88), p(46, 69), p(42, 88)),
        pts(p(50, 28), p(50, 41), p(50, 64), p(52, 52), p(54, 64), p(64, 66), p(64, 88), p(38, 84), p(28, 88)),
    )
    private val crunch = listOf(
        pts(p(22, 80), p(30, 80), p(52, 82), p(36, 70), p(30, 62), p(66, 64), p(76, 88)),
        pts(p(28, 68), p(34, 74), p(52, 82), p(40, 64), p(36, 56), p(66, 64), p(76, 88)),
    )
    private val handstand = listOf(pts(p(50, 80), p(50, 70), p(50, 45), p(50, 78), p(50, 88), p(50, 30), p(50, 12)),
        pts(p(52, 80), p(52, 70), p(52, 45), p(52, 78), p(52, 88), p(52, 30), p(52, 12)))

    private fun close(a: Float, b: Float, tol: Float = 0.5f) = abs(a - b) <= tol

    @Test fun bonesKeepTheirCanonicalLength() {
        for (frames in listOf(wallPushup, lunge)) SketchRig2027.poses(frames, SketchSetting.FLOOR, SketchRig2027.posture(frames, false)).forEach { pose ->
            Near.entries.forEach { s ->
                assertTrue(close((pose.knee(s) - pose.hip).length, Bones.THIGH))
                assertTrue(close((pose.ankle(s) - pose.knee(s)).length, Bones.SHANK))
                assertTrue(close((pose.elbow(s) - pose.shoulder).length, Bones.UPPER_ARM))
                assertTrue(close((pose.wrist(s) - pose.elbow(s)).length, Bones.FOREARM))
            }
        }
    }

    @Test fun groundedFeetStayOnTheFloorAndHandsStayOnTheWall() {
        val poses = SketchRig2027.poses(wallPushup, SketchSetting.WALL, SketchRig2027.posture(wallPushup, false))
        poses.forEach { pose -> assertTrue("pied au sol : ${pose.ankle(Near.NEAR)} hanche ${pose.hip}", close(pose.ankle(Near.NEAR).y, SketchRig2027.FLOOR_Y - Bones.ANKLE_HEIGHT, 1f)) }
        // Le mur est placé au contact réel : la main de chaque image est à la même abscisse (planche : main fixe).
        assertTrue("main au mur : ${poses.map { it.wrist(Near.NEAR) }}", close(poses[0].wrist(Near.NEAR).x, poses[1].wrist(Near.NEAR).x, 2f))
        assertEquals(SketchPosture.UPRIGHT, SketchRig2027.posture(wallPushup, false))
        val lungePoses = SketchRig2027.poses(lunge, SketchSetting.FLOOR, SketchPosture.UPRIGHT)
        lungePoses.forEach { pose -> Near.entries.forEach { s -> assertTrue("$s au sol : ${pose.ankle(s)}", close(pose.ankle(s).y, SketchRig2027.FLOOR_Y - Bones.ANKLE_HEIGHT, 1f)) } }
        // Bas de la fente : le genou avant plie vers l'avant (côté de la planche), jamais vers l'arrière.
        assertTrue("genou avant", lungePoses[1].knee(Near.NEAR).x > lungePoses[1].hip.x)
    }

    @Test fun aSupineBodyLiesChestUpAboveTheFloor() {
        assertEquals(SketchPosture.SUPINE, SketchRig2027.posture(crunch, supine = true))
        assertEquals(SketchPosture.PRONE, SketchRig2027.posture(crunch, supine = false))
        SketchRig2027.poses(crunch, SketchSetting.FLOOR, SketchPosture.SUPINE).forEach { pose ->
            assertTrue("poitrine vers le haut", pose.trunkFront.y < 0)
            assertTrue("tête à gauche (repère du développé couché)", pose.shoulder.x < pose.hip.x)
            assertTrue("bassin au-dessus du sol", pose.hip.y <= SketchRig2027.FLOOR_Y - 72f + 0.5f)
        }
    }

    @Test fun upsideDownIsNotConvertedAndOnlyKnownSettingsAre() {
        assertEquals(SketchPosture.INVERTED, SketchRig2027.posture(handstand, false))
        assertFalse(SketchPosture.INVERTED in SketchRig2027.CONVERTED)
        assertEquals(SketchSetting.WALL, SketchRig2027.settingOf("wall_pushup"))
        assertEquals(null, SketchRig2027.settingOf("barbell"))
    }

    @Test fun theSceneIsTheGuideLanguageWithoutAddedTeaching() {
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        for (theme in AnatomyTheme.entries) for (thumb in listOf(false, true)) {
            val scene = SketchRig2027.scene(visual, FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme)), "wall_pushup", "Pompe au mur",
                wallPushup, SketchSetting.WALL, theme, focus = 1, thumbnail = thumb)
            assertTrue("aucun texte, aucune amplitude, aucun repère", scene.labels.isEmpty() && scene.legend.isEmpty())
            assertTrue(scene.synthetic)
            assertTrue(scene.contentDescriptionFr.startsWith("Pompe au mur, vue de profil."))
            assertTrue(scene.contentDescriptionFr.endsWith("non relue par un professionnel."))
            if (thumb) assertEquals("vignette carrée", scene.viewBox.width, scene.viewBox.height, 0.01f)
            else assertEquals("fiche 4:3", 4f / 3f, scene.viewBox.width / scene.viewBox.height, 0.01f)
            SketchRig2027.poses(wallPushup, SketchSetting.WALL, SketchPosture.UPRIGHT).forEach { pose ->
                val b = BodyBounds.of(pose)
                assertTrue("le corps entier est dans le cadre", b.left >= scene.viewBox.left - 1f && b.right <= scene.viewBox.right + 1f && b.top >= scene.viewBox.top - 1f)
            }
        }
    }
}
