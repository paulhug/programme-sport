package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * L-CL-39 : les douze exercices encore sans figure, plus hip90 relu en trois quarts.
 * Construit sans écart bloquant, vérifie le geste (pas seulement que le moteur accepte),
 * et écrit les SVG de relecture dans `build/lcl39/`.
 */
class Lcl39PostureReviewTest {
    private val ids = listOf(
        "hip90", "arnold_press", "cable_fly", "cable_lateral", "pec_deck", "reverse_pec_deck",
        "hip_abduction", "hip_adduction", "db_fly", "pallof", "woodchop", "turkish_getup",
    )
    private val a = AnatomyV2.default
    private val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
    private val dir = File("src/main/resources/poses2027").takeIf { it.isDirectory }
        ?: File("exercise-visual-2027/src/main/resources/poses2027")

    private fun load(id: String): AuthoredFigure {
        val spec = AuthoredPose2027.parse(File(dir, "$id.json").readText())
        assertEquals(id, spec.id)
        val figure = AuthoredPose2027.build(spec)
        assertTrue("$id : ${figure.blocking}", figure.blocking.isEmpty())
        return figure
    }

    private fun write(figure: AuthoredFigure) {
        val out = File("build/lcl39").apply { mkdirs() }
        val steps = figure.spec.sequence?.size ?: figure.spec.frames.size
        for (theme in AnatomyTheme.entries) {
            val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme))
            for (i in 0 until steps) {
                val s = AuthoredPose2027.scene(visual, painter, figure, figure.spec.id, theme, i, thumbnail = false)
                File(out, "${figure.spec.id}-${theme.name.lowercase()}-$i.svg").writeText(
                    AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, figure.spec.id),
                )
            }
            val thumbAt = figure.spec.thumb ?: 1.coerceAtMost(steps - 1)
            val th = AuthoredPose2027.scene(visual, painter, figure, figure.spec.id, theme, thumbAt, thumbnail = true)
            File(out, "${figure.spec.id}-${theme.name.lowercase()}-thumb.svg").writeText(
                AnatomySvg2027.ops(listOf(th.ops), listOf(0f to 0f), th.viewBox, th.background, 320, 320, figure.spec.id),
            )
        }
    }

    @Test fun everyCandidateBuildsAndTheGestureIsTheOneInTheCatalogue() {
        val figures = ids.associateWith { load(it) }
        figures.values.forEach { write(it) }

        fun spread(f: AuthoredFigure, i: Int) =
            abs(f.bodies[i].knee.getValue(Near.NEAR).x - f.bodies[i].knee.getValue(Near.FAR).x)
        val abd = figures.getValue("hip_abduction")
        val add = figures.getValue("hip_adduction")
        assertTrue("abducteurs : genoux qui s'écartent", spread(abd, 1) > spread(abd, 0) + 120f)
        assertTrue("adducteurs : genoux qui se rapprochent", spread(add, 1) < spread(add, 0) - 120f)

        val hip = figures.getValue("hip90")
        fun mid(i: Int) = (hip.bodies[i].knee.getValue(Near.NEAR).x + hip.bodies[i].knee.getValue(Near.FAR).x) / 2f - hip.bodies[i].pelvis.x
        assertTrue("bascule d'un côté : ${mid(0)} → ${mid(1)}", abs(mid(1) - mid(0)) > 50f)
        assertTrue("bascule de l'autre : ${mid(1)} → ${mid(2)}", (mid(1) - mid(0)) * (mid(2) - mid(0)) < 0f)

        val fly = figures.getValue("db_fly")
        val open0 = abs(fly.front[0].wrist.getValue(Near.NEAR).x - fly.front[0].wrist.getValue(Near.FAR).x)
        val open1 = abs(fly.front[1].wrist.getValue(Near.NEAR).x - fly.front[1].wrist.getValue(Near.FAR).x)
        assertTrue("écarté : bras qui s'ouvrent $open0 → $open1", open1 > open0 + 300f)

        val wood = figures.getValue("woodchop")
        val g0 = (wood.bodies[0].grip(Near.NEAR) + wood.bodies[0].grip(Near.FAR)) * 0.5f
        val g1 = (wood.bodies[1].grip(Near.NEAR) + wood.bodies[1].grip(Near.FAR)) * 0.5f
        assertTrue("diagonale vers le bas : $g0 → $g1", g1.y - g0.y > 250f)

        val press = figures.getValue("arnold_press")
        assertTrue(press.bodies[2].grip(Near.NEAR).y < press.bodies[2].headPivot.y - 80f)
        val startAxis = FrontKit2027.handleAxis(press.bodies[0], Near.NEAR, "neutral")
        val topAxis = FrontKit2027.handleAxis(press.bodies[2], Near.NEAR, "neutral")
        assertTrue("manche de départ en travers $startAxis", abs(startAxis.x) > 0.7f)
        assertTrue("manche en haut encore lisible $topAxis", abs(topAxis.x) > 0.5f)

        val up = figures.getValue("turkish_getup")
        assertEquals(FigureView.FRONT, FrontRig2027.frameView(up.spec, 1))
        assertEquals(FigureView.FRONT, FrontRig2027.frameView(up.spec, 3))
        // Départ : le bras chargé est au-dessus de la tête dans l'image (plafond), le corps est allongé.
        val head = up.front[0].headPivot
        val feet = up.front[0].ankle.getValue(Near.FAR)
        val hand = up.front[0].wrist.getValue(Near.NEAR)
        val shoulder = up.front[0].shoulder.getValue(Near.NEAR)
        assertTrue("corps allongé dans l'image : tête ${head.x} pieds ${feet.x}", abs(head.x - feet.x) > 250f)
        assertTrue("haltère au-dessus de l'épaule : main ${hand.y} épaule ${shoulder.y}", hand.y < shoulder.y - 80f)
        assertTrue(up.bodies[3].grip(Near.NEAR).y < up.bodies[3].headPivot.y - 120f)

        ids.forEach { id ->
            val steps = figures.getValue(id).spec.sequence?.size ?: figures.getValue(id).spec.frames.size
            assertTrue("$id : au moins deux étapes", steps >= 2)
            assertTrue("$id : note non relue", figures.getValue(id).spec.noteFr?.contains("SYNTHESIS_UNREVIEWED") == true)
        }
        val ghosts = figures.getValue("turkish_getup").spec.ghosts
        assertEquals(listOf(0, 0, 1, 2), ghosts)
    }

    /**
     * Rotation thoracique couchée (livre ouvert). Le scénario moteur, vue de dessus, se construit
     * sans écart bloquant mais se lit comme une personne agenouillée, pas comme un flanc avec les
     * genoux superposés. Essais de caméra de face écrits à côté, non embarqués.
     */
    @Test fun thoracicOpenBookIsNotShippedWhenTheCeilingViewReadsAsKneeling() {
        val angles = """
            {"trunk":-90,"trunkSide":90,"near":{"hip":90,"knee":90,"hipHorizontal":-10,"shoulder":90},
             "far":{"hip":90,"knee":90,"shoulder":90},
             "contacts":["near_knee","near_forearm"],
             "free":["trunkSide:-20..20","near.hipHorizontal:-25..25","near.shoulderHorizontal:-30..30"]}
        """.trim()
        val open = """
            {"trunk":-90,"trunkSide":90,"trunkTwist":-40,
             "near":{"hip":90,"knee":90,"hipHorizontal":-10,"shoulder":90},
             "far":{"hip":90,"knee":90,"shoulder":90,"shoulderHorizontal":110},
             "contacts":["near_knee","near_forearm"],
             "free":["trunkSide:-20..20","near.hipHorizontal:-25..25","near.shoulderHorizontal:-20..60"]}
        """.trim()
        val boards = listOf(
            "top" to """{"id":"thoracic","view":"top","setting":"mat","frames":[$angles,$open],"sequence":[0,1]}""",
            "yaw90" to """{"id":"thoracic","view":"front","setting":"mat","frames":[${angles.trimEnd('}')},"yaw":90},${open.trimEnd('}')},"yaw":90}],"sequence":[0,1]}""",
            "front" to """{"id":"thoracic","view":"front","setting":"mat","frames":[$angles,$open],"sequence":[0,1]}""",
        )
        val out = File("build/lcl39-thoracic").apply { mkdirs() }
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT))
        boards.forEach { (name, json) ->
            val spec = AuthoredPose2027.parse(json)
            val figure = AuthoredPose2027.build(spec)
            File(out, "$name-blocking.txt").writeText(figure.blocking.joinToString("\n") { "${it.code} ${it.detailFr}" })
            if (figure.blocking.isNotEmpty()) return@forEach
            for (i in 0 until 2) {
                val s = AuthoredPose2027.scene(visual, painter, figure, "thoracic", AnatomyTheme.LIGHT, i, thumbnail = false)
                File(out, "$name-light-$i.svg").writeText(
                    AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, "thoracic-$name-$i"),
                )
            }
        }
        val top = AuthoredPose2027.build(AuthoredPose2027.parse(boards[0].second))
        assertTrue("le scénario moteur se construit : ${top.blocking}", top.blocking.isEmpty())
        assertTrue("aucune posture thoracic embarquée", !File(dir, "thoracic.json").exists())
    }
}
