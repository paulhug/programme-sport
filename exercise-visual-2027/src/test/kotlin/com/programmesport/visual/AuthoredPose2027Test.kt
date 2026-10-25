package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Postures rédigées (L-CL-22). Prouvé : un angle hors des limites humaines est refusé (jamais corrigé en silence) ;
 * le genou et le coude ne plient que dans leur sens ; les appuis déclarés touchent le sol par le contour dessiné, et
 * un appui qui flotte est rapporté ; un pied planté ne glisse pas d'une image à l'autre ; rien ne passe sous le sol ;
 * chaque planche rédigée du dépôt se construit sans écart bloquant. Ces preuves sont nécessaires, jamais suffisantes :
 * la revue visuelle de chaque étape décide de ce qui est montré.
 */
class AuthoredPose2027Test {
    private fun spec(vararg frames: FrameSpec, setting: String = "floor") = AuthoredSpec("t", setting, frames.toList())
    private val stand = FrameSpec(near = LimbSpec(hip = 5f, knee = 10f, ankle = 6f))

    @Test fun anglesBeyondHumanLimitsAreRefusedNotClamped() {
        val bad = spec(FrameSpec(near = LimbSpec(knee = -15f)), FrameSpec(near = LimbSpec(elbow = 170f), neck = 90f))
        val issues = AuthoredPose2027.limitViolations(bad)
        assertTrue(issues.any { it.frame == 0 && it.detailFr.contains("knee") && it.blocking })
        assertTrue(issues.any { it.frame == 1 && it.detailFr.contains("elbow") })
        assertTrue(issues.any { it.frame == 1 && it.detailFr.contains("neck") })
        assertTrue(AuthoredPose2027.build(bad).blocking.isNotEmpty())
    }

    @Test fun kneesAndElbowsBendOnlyTheHumanWay() {
        val p = AuthoredPose2027.fk(FrameSpec(near = LimbSpec(hip = 60f, knee = 90f, shoulder = 0f, elbow = 90f)))
        // Personnage tourné vers la droite : le tibia part vers l'arrière (talon vers la fesse), l'avant-bras vers l'avant.
        val knee = p.knee(Near.NEAR); val ankle = p.ankle(Near.NEAR); val hip = p.hip
        val cross = (knee.x - hip.x) * (ankle.y - knee.y) - (knee.y - hip.y) * (ankle.x - knee.x)
        assertTrue("genou fléchi dans son sens : $cross", cross > 0)
        assertTrue("avant-bras devant le coude", p.wrist(Near.NEAR).x > p.elbow(Near.NEAR).x)
        assertEquals(90f, p.jointAngle(Joint.KNEE), 1f)
        assertEquals(90f, p.jointAngle(Joint.ELBOW), 1f)
    }

    @Test fun declaredSupportsTouchTheFloorAndAFloatingOneIsReported() {
        val ok = AuthoredPose2027.build(spec(stand, stand))
        assertTrue(ok.issues.toString(), ok.issues.isEmpty())
        ok.poses.forEach { p -> assertEquals(AuthoredPose2027.FLOOR_Y, AuthoredPose2027.outline(p, "near_foot").maxOf { it.y }, 1f) }
        // Un genou déclaré au sol alors que le corps est debout : il flotte, et c'est dit.
        val floating = AuthoredPose2027.build(spec(stand.copy(contacts = listOf("near_foot", "near_knee"))))
        assertTrue(floating.blocking.any { it.code == "CONTACT_GAP" && it.detailFr.startsWith("near_knee") })
        // Rien sous le sol : une jambe tendue vers le bas sous un pied d'appui s'y enfoncerait.
        val sunk = AuthoredPose2027.build(spec(FrameSpec(near = LimbSpec(hip = 0f, knee = 0f), far = LimbSpec(hip = 80f, knee = 120f), contacts = listOf("far_foot"))))
        assertTrue(sunk.issues.toString(), sunk.blocking.any { it.code == "PENETRATION" })
    }

    @Test fun aPlantedFootDoesNotSlideBetweenImages() {
        val f = AuthoredPose2027.build(spec(stand, FrameSpec(trunk = 50f, near = LimbSpec(hip = 78f, knee = 30f, ankle = 6f))))
        val a = AuthoredPose2027.outline(f.poses[0], "near_foot").minOf { it.x }
        val b = AuthoredPose2027.outline(f.poses[1], "near_foot").minOf { it.x }
        assertEquals(a, b, 0.5f)
    }

    @Test fun aSupineBodyLiesHeadLeftChestUp() {
        val p = AuthoredPose2027.fk(FrameSpec(trunk = -90f, near = LimbSpec(hip = 45f, knee = 90f)))
        assertTrue("tête à gauche", p.shoulder.x < p.hip.x)
        assertTrue("poitrine vers le haut", p.trunkFront.y < 0)
    }

    /** Toutes les planches rédigées du dépôt : construites, sans écart bloquant, étapes distinctes, scène sans texte. */
    @Test fun everyAuthoredSpecBuildsWithoutBlockingIssues() {
        val dir = File("src/main/resources/poses2027").takeIf { it.isDirectory } ?: File("exercise-visual-2027/src/main/resources/poses2027")
        val files = dir.listFiles { f -> f.extension == "json" }.orEmpty()
        assertTrue("au moins une planche rédigée", files.isNotEmpty())
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        files.forEach { file ->
            val spec = AuthoredPose2027.parse(file.readText()) { File(dir, AuthoredPose2027.specPath(it)).takeIf { f -> f.exists() }?.readText() }
            assertEquals(file.nameWithoutExtension, spec.id)
            val fig = AuthoredPose2027.build(spec)
            assertTrue("${spec.id} : ${fig.blocking}", fig.blocking.isEmpty())
            val steps = spec.sequence?.size ?: spec.frames.size
            val traditionalChange = spec.frames.size >= 2 &&
                spec.frames.zipWithNext().any { (x, y) -> AuthoredPose2027.change(x, y) >= 10f }
            // L-CL-36 / FrontRig : abduction/rotation peuvent différer sans que change() (profil) les voie.
            val frontChange = fig.front.size >= 2 &&
                fig.front.zipWithNext().any { (a, b) ->
                    Near.entries.sumOf { s ->
                        (abs(a.shoulder.getValue(s).x - b.shoulder.getValue(s).x) +
                            abs(a.shoulder.getValue(s).y - b.shoulder.getValue(s).y) +
                            abs(a.wrist.getValue(s).x - b.wrist.getValue(s).x) +
                            abs(a.wrist.getValue(s).y - b.wrist.getValue(s).y)).toDouble()
                    } >= 20.0
                }
            assertTrue("${spec.id} : au moins deux images différentes", traditionalChange || frontChange)
            (0 until steps).forEach { i ->
                val scene = AuthoredPose2027.scene(visual, FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT)), fig, spec.id, AnatomyTheme.LIGHT, i, false)
                assertTrue(scene.labels.isEmpty())
                assertEquals(4f / 3f, scene.viewBox.width / scene.viewBox.height, 0.01f)
                assertTrue(scene.contentDescriptionFr.contains("pas validée par un professionnel"))
            }
            if (fig.poses.isNotEmpty()) assertFalse(abs(fig.poses.first().hip.y) > 5000f)
            if (fig.front.isNotEmpty()) assertFalse(abs(fig.front.first().hip.getValue(Near.NEAR).y) > 5000f)
        }
    }
}
