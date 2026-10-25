package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.DrawOp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Vues de face, de dos, de flanc et tronc courbé (25 octobre 2026). Prouvé : chaque nouvelle vue se construit sur ses
 * appuis et se dessine en thème clair et en thème sombre, avec les muscles de sa face (pectoraux de face, dorsaux de
 * dos) ; une abduction écarte vraiment le membre dans le plan de l'image ; un corps sur le flanc repose sur l'avant-bras
 * et le pied du dessous ; un dos arrondi monte et un dos creusé descend entre les mêmes appuis ; ce que la vue de face
 * ne sait pas dessiner est refusé. La revue visuelle reste juge : ces planches de démonstration ne sont pas des postures.
 *
 * Les SVG de chaque test sont écrits dans `build/front-views/` pour la relecture.
 */
class FrontRig2027Test {
    private val a = AnatomyV2.default
    private val visual = ExerciseVisual2027(a.taxonomy, a.exercises)

    private fun parse(json: String) = AuthoredPose2027.parse(json.trimIndent())

    /** Bras écartés à l'horizontale, jambes écartées (élévation latérale vue de face ou de dos). */
    private fun spread(view: String, id: String) = parse("""
        {"id":"$id","view":"$view","frames":[
          {"near":{"shoulderAbduction":12,"hipAbduction":4},"contacts":["near_foot","far_foot"]},
          {"near":{"shoulderAbduction":88,"hipAbduction":14,"elbow":8},"contacts":["near_foot","far_foot"]}]}
    """)

    /** Gainage latéral : sur l'avant-bras et le pied du dessous, corps aligné, bras du dessus le long du corps. */
    private val sidePlank = parse("""
        {"id":"side_plank","view":"flank","setting":"mat","frames":[
          {"trunkSide":72,"near":{"shoulderAbduction":72,"elbow":90},"far":{"shoulderAbduction":4},
           "contacts":["near_forearm","near_foot"],"solveTrunk":true}]}
    """)

    /**
     * Chat et vache à quatre pattes : la colonne s'arrondit puis se creuse entre les mêmes appuis. Le bassin bascule avec
     * elle (rétroversion du chat, antéversion de la vache) : cuisses verticales (hanche = bassin) et bras verticaux
     * (épaule = bassin + flexion de la colonne), mains sous les épaules et genoux sous les hanches.
     */
    private fun catCow(trunk: Float, lumbar: Float, thoracic: Float) = parse("""
        {"id":"cat_cow","setting":"mat","frames":[
          {"trunk":$trunk,"lumbar":$lumbar,"thoracic":$thoracic,
           "near":{"hip":$trunk,"knee":95,"ankle":-70,"shoulder":${trunk + lumbar + thoracic}},
           "contacts":["near_hand","far_hand","near_knee","far_knee"],"flatHands":true,"free":["trunk:-12..12","near.shoulder:-12..12"]}]}
    """)

    private fun out(name: String) = File(File("build/front-views").apply { mkdirs() }, name)

    private fun render(figure: AuthoredFigure, theme: AnatomyTheme, step: Int = 1, thumbnail: Boolean = false, tag: String = ""): ExerciseScene {
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme))
        val s = AuthoredPose2027.scene(visual, painter, figure, figure.spec.id, theme, step, thumbnail)
        val svg = AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, figure.spec.id)
        out("${figure.spec.id}$tag-${figure.spec.view ?: "profile"}-${theme.name.lowercase()}${if (thumbnail) "-thumb" else "-$step"}.svg").writeText(svg)
        return s
    }

    private fun fills(s: ExerciseScene) = s.ops.count { it is DrawOp.FillPath }

    @Test fun frontViewRendersInLightAndDarkWithFrontMuscles() {
        val figure = AuthoredPose2027.build(spread("front", "lateral_raise"))
        assertTrue(figure.issues.toString(), figure.blocking.isEmpty())
        assertTrue(figure.poses.isEmpty())
        assertEquals(2, figure.front.size)
        val light = render(figure, AnatomyTheme.LIGHT)
        val dark = render(figure, AnatomyTheme.DARK)
        render(figure, AnatomyTheme.LIGHT, thumbnail = true)
        assertNotEquals(light.background, dark.background)
        assertTrue(light.contentDescriptionFr.contains("vue de face"))
        assertTrue(fills(light) > 40 && fills(light) == fills(dark))
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT))
        FrontRig2027.paint(painter, figure.front[1], emptyMap(), FigureStyle(), mutableListOf())
        val bands = painter.touchBands.map { it.first }.toSet()
        assertTrue("pectoraux et abdominaux vus de face", "muscle:pectoralis_major_sternal" in bands && "muscle:rectus_abdominis" in bands)
        assertFalse("pas de dorsaux de face", "muscle:latissimus_dorsi" in bands)
    }

    @Test fun backViewRendersInLightAndDarkWithBackMuscles() {
        val figure = AuthoredPose2027.build(spread("back", "reverse_fly"))
        assertTrue(figure.issues.toString(), figure.blocking.isEmpty())
        val light = render(figure, AnatomyTheme.LIGHT)
        val dark = render(figure, AnatomyTheme.DARK)
        assertNotEquals(light.background, dark.background)
        assertTrue(light.contentDescriptionFr.contains("vue de dos"))
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.DARK))
        FrontRig2027.paint(painter, figure.front[1], emptyMap(), FigureStyle(), mutableListOf())
        val bands = painter.touchBands.map { it.first }.toSet()
        assertTrue("dorsaux, trapèzes et fessiers vus de dos", listOf("muscle:latissimus_dorsi", "muscle:trapezius_middle", "muscle:gluteus_maximus").all { it in bands })
        assertFalse("pas de pectoraux de dos", "muscle:pectoralis_major_sternal" in bands)
        // De dos, le côté gauche du sujet passe à gauche de l'image.
        val front = AuthoredPose2027.build(spread("front", "lateral_raise")).front[1]
        val back = figure.front[1]
        assertTrue(front.wrist.getValue(Near.NEAR).x > front.pelvis.x && back.wrist.getValue(Near.NEAR).x < back.pelvis.x)
    }

    @Test fun abductionSpreadsTheLimbInThePlaneOfTheImage() {
        val f = AuthoredPose2027.build(spread("front", "lateral_raise")).front
        val (down, out) = f[0] to f[1]
        Near.entries.forEach { s ->
            // Bras à 88° : le poignet à hauteur de l'épaule, loin sur le côté ; à 12°, sous l'épaule, près du corps.
            assertEquals(out.shoulder.getValue(s).y, out.wrist.getValue(s).y, 40f)
            assertTrue(abs(out.wrist.getValue(s).x - out.pelvis.x) > abs(down.wrist.getValue(s).x - down.pelvis.x) + 200f)
            // L'os ne s'allonge jamais : bras + avant-bras ≤ longueurs canoniques.
            val reach = FrontRig2027.distance(out.shoulder.getValue(s), out.elbow.getValue(s)) + FrontRig2027.distance(out.elbow.getValue(s), out.wrist.getValue(s))
            assertTrue(reach <= Bones.UPPER_ARM + Bones.FOREARM + 0.5f)
        }
        // Les deux pieds au sol, plus écartés quand la hanche s'ouvre.
        f.forEach { p -> Near.entries.forEach { s -> assertEquals(FrontRig2027.FLOOR_Y, FrontRig2027.outline(p, if (s == Near.NEAR) "near_foot" else "far_foot").maxOf { it.y }, 1f) } }
        assertTrue(abs(out.ankle.getValue(Near.NEAR).x - out.ankle.getValue(Near.FAR).x) > abs(down.ankle.getValue(Near.NEAR).x - down.ankle.getValue(Near.FAR).x) + 40f)
    }

    @Test fun flexionTowardTheViewerIsForeshortenedNeverLengthened() {
        // Bras tendus devant à l'horizontale, vus de face : le bras se raccourcit vers le spectateur.
        val p = FrontRig2027.fk(FrameSpec(near = LimbSpec(shoulder = 90f)), FigureView.FRONT)
        val upper = FrontRig2027.distance(p.shoulder.getValue(Near.NEAR), p.elbow.getValue(Near.NEAR))
        assertTrue("bras vers le spectateur raccourci : $upper", upper < 0.1f * Bones.UPPER_ARM)
        assertTrue("devant le tronc", p.armDepth.getValue(Near.NEAR) > 100f)
        // Assis, genoux à 90° tournés en rotation externe : les tibias basculent vers l'intérieur (rotations de hanche).
        val sit = FrontRig2027.fk(FrameSpec(near = LimbSpec(hip = 90f, knee = 90f, hipRotation = 35f)), FigureView.FRONT)
        Near.entries.forEach { s ->
            val inward = (sit.ankle.getValue(s).x - sit.knee.getValue(s).x) * sit.side.getValue(s)
            assertTrue("$s : la cheville passe vers l'axe du corps ($inward)", inward < -60f)
        }
    }

    @Test fun flankViewRestsOnTheLowerForearmAndFootInLightAndDark() {
        val figure = AuthoredPose2027.build(sidePlank)
        assertTrue(figure.issues.toString(), figure.blocking.isEmpty())
        val p = figure.front.single()
        // Corps allongé sur le côté : la tête loin à droite des pieds, le bassin décollé du sol.
        assertTrue(p.headPivot.x - p.ankle.getValue(Near.NEAR).x > 600f)
        assertTrue(FrontRig2027.FLOOR_Y - p.pelvis.y > 60f)
        listOf("near_forearm", "near_foot").forEach { assertEquals(it, FrontRig2027.FLOOR_Y, FrontRig2027.outline(p, it).maxOf { q -> q.y }, AuthoredPose2027.CONTACT_TOLERANCE) }
        val light = render(figure, AnatomyTheme.LIGHT, step = 0)
        val dark = render(figure, AnatomyTheme.DARK, step = 0)
        assertNotEquals(light.background, dark.background)
        assertTrue(light.contentDescriptionFr.contains("flanc"))
    }

    @Test fun aCurvedSpineRoundsAndHollowsTheBackBetweenTheSameSupports() {
        val flat = AuthoredPose2027.build(catCow(82f, 0f, 0f))
        val cat = AuthoredPose2027.build(catCow(64f, 22f, 18f))
        val cow = AuthoredPose2027.build(catCow(96f, -18f, -12f))
        for (theme in AnatomyTheme.entries) { render(cat, theme, step = 0, tag = "-cat"); render(cow, theme, step = 0, tag = "-cow") }
        render(flat, AnatomyTheme.LIGHT, step = 0, tag = "-flat")
        listOf(flat, cat, cow).forEach { assertTrue(it.issues.toString(), it.blocking.isEmpty()) }
        // Hauteur du milieu du dos (face arrière du tronc, à mi-hauteur) : plus haute arrondie, plus basse creusée.
        fun midBack(f: AuthoredFigure) = f.poses.single().torsoFrame().at(0.5f, -1f).y
        assertTrue("dos rond plus haut que le dos plat : ${midBack(cat)} / ${midBack(flat)} / ${midBack(cow)}", midBack(cat) < midBack(flat) - 12f)
        assertTrue("dos creusé plus bas que le dos plat", midBack(cow) > midBack(flat) + 8f)
        // La colonne plie sans s'allonger : bassin → base du cou ≤ longueur droite.
        listOf(cat, cow).forEach { f -> val p = f.poses.single(); assertTrue((p.neckBase - p.hip).length <= (flat.poses.single().neckBase - flat.poses.single().hip).length + 0.5f) }
        // Les limites de la colonne sont refusées, jamais corrigées en silence.
        assertTrue(AuthoredPose2027.build(catCow(82f, 70f, 0f)).blocking.any { it.detailFr.startsWith("colonne") })
    }

    @Test fun whatTheFrontViewCannotDrawIsRefused() {
        // La barre olympique, les accessoires dessinés et le mur restent du profil.
        val withGear = parse("""{"id":"x","view":"front","held":[{"kind":"barbell","at":"hands"}],"frames":[{}]}""")
        assertTrue(AuthoredPose2027.build(withGear).blocking.any { it.code == "DECLARATION" })
        val unknown = parse("""{"id":"x","view":"isometric","frames":[{}]}""")
        assertTrue(AuthoredPose2027.build(unknown).blocking.any { it.detailFr.contains("vue inconnue") })
        val beyond = parse("""{"id":"x","view":"front","frames":[{"near":{"hipAbduction":80}}]}""")
        assertTrue(AuthoredPose2027.build(beyond).blocking.any { it.detailFr.contains("hipAbduction") })
    }
}
