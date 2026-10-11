package com.programmesport.visual.rig3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le mouvement inspectable (EXERCISE-VISUALS-2027 §12.7) : une lecture suivie d'une phase à l'autre du
 * guide, sur le gréement. Ce qui est vérifié ici est la cohérence du gréement, pas une biomécanique.
 */
class ReadingCourseTest {
    @Test fun aCourseFollowsTheGuideOrderAndSaysItsRange() {
        val bench = Readings3D.course(Motions3D.of("bench")!!, "elbow")!!
        assertEquals(33, bench.values.size)
        // Départ bras tendus (presque 0°), contact en bas (coude bien plié) : l'amplitude se lit d'un bout à l'autre.
        assertTrue(bench.values.first()!! < 15f && bench.values.last()!! > 70f)
        assertTrue(bench.rangeFr, bench.rangeFr.startsWith("Entre ") && bench.rangeFr.endsWith("de « Départ » à « Contact »"))
        // Le soulevé de terre part du sol : la courbe aussi (phase 1 du gréement à gauche).
        val dl = Readings3D.course(Motions3D.of("deadlift")!!, "knee")!!
        assertEquals(1f, dl.start, 0f); assertEquals(0f, dl.end, 0f)
        assertTrue("genou plié au départ, tendu au verrouillage", dl.values.first()!! > dl.values.last()!! + 30f)
        assertEquals(0f, dl.along(1f), 1e-6f); assertEquals(1f, dl.along(0f), 1e-6f); assertEquals(0.25f, dl.phaseAt(0.75f), 1e-6f)
        assertEquals(listOf(0f to "Départ au sol", 0.5f to "Passage des genoux", 1f to "Verrouillage"), dl.marks)
        assertTrue(bench.descriptionFr, bench.descriptionFr.startsWith("Flexion du coude au fil du mouvement : entre "))
        assertNull(Readings3D.course(Motions3D.of("bench")!!, "knee"))
    }

    @Test fun theFaultIsDrawnBesideTheGuideAndAReadingThatStartsLateSaysSo() {
        val m = Motions3D.of("bench")!!
        val c = Readings3D.course(m, "flare", Fault3.ELBOWS_FLARED)!!
        // L'écartement ne se lit pas bras tendus : la courbe commence plus tard, et la description le dit.
        assertNull(c.values.first()); assertTrue(c.values.last() != null)
        assertTrue(c.descriptionFr, c.descriptionFr.contains("ne se lit qu'à partir de"))
        assertEquals("Ne se lit qu'à partir de « Descente ».", c.gapFr)
        assertNull(Readings3D.course(m, "elbow")!!.gapFr)
        // En bas : le gréement juste reste dans la consigne (45 à 70°), coudes ouverts en T nettement au-delà.
        assertTrue("${c.values.last()}", c.values.last()!! in 45f..70f)
        assertTrue("${c.faultValues!!.last()}", c.faultValues!!.last()!! > 80f)
        // Coudes en T : 90° dès que l'écartement se lit ; une valeur constante est dite comme telle, jamais « entre 90° et 90° ».
        assertEquals("Avec la faute : 90° tout du long", c.faultRangeFr)
        // Le genou dans l'axe : 0° tout du long ; la lecture ne commence pas tout au début (jambe presque tendue).
        val tracking = Readings3D.course(Motions3D.of("back_squat")!!, "tracking", Fault3.KNEES_IN)!!
        assertTrue(tracking.rangeFr, tracking.rangeFr.startsWith("0° tout du long"))
        assertTrue(tracking.descriptionFr, tracking.descriptionFr.contains("ne se lit pas tout au début"))
        assertTrue(c.descriptionFr, c.descriptionFr.endsWith("(coudes ouverts en T)."))
        val squat = Readings3D.course(Motions3D.of("back_squat")!!, "knee")!!
        assertNull(squat.faultValues); assertNull(squat.faultRangeFr)
        assertTrue(squat.values.filterNotNull().max() > 90f)
        // Ligne du corps en millimètres, pas en degrés.
        assertTrue(Readings3D.course(Motions3D.of("pushup")!!, "line")!!.rangeFr.contains(" mm"))
    }
}
