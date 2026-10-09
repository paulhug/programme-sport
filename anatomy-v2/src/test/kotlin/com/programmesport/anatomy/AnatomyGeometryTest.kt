package com.programmesport.anatomy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnatomyGeometryTest {
    private val anatomy = AnatomyV2.default
    private val taxonomy = anatomy.taxonomy
    private val geometry = anatomy.geometry

    @Test
    fun `face et dos chargent avec une silhouette et des formes valides`() {
        BodyView.entries.forEach { view ->
            val f = geometry[view]
            assertTrue(f.shapes.size > 40)
            assertTrue(f.silhouette.area > 0.25f * f.viewBox.width * f.viewBox.height * 0.35f)
            f.shapes.forEach { s ->
                assertTrue("${s.id} hors cadre", s.path.bounds.left >= 0f && s.path.bounds.right <= f.viewBox.right && s.path.bounds.bottom <= f.viewBox.bottom)
                assertTrue("${s.id} vide", s.path.area > 4f)
                assertTrue("${s.id} côté", AnatomySites.isCompatible(taxonomy, s.site))
            }
            assertEquals("identifiants de forme uniques", f.shapes.size, f.shapes.map { it.id }.toSet().size)
        }
    }

    @Test
    fun `toute structure dessinee l est dans chaque vue declaree, par elle ou ses parties`() {
        taxonomy.structures.filter { it.views.isNotEmpty() }.forEach { s ->
            s.views.forEach { view ->
                val f = geometry[view]
                val drawn = f.shapesOf(s.id).isNotEmpty() || taxonomy.parts(s.id).any { f.shapesOf(it.id).isNotEmpty() }
                assertTrue("${s.id} non dessinée en ${view.code}", drawn)
            }
        }
        // et réciproquement : aucune forme d'une structure déclarée invisible dans cette vue
        BodyView.entries.forEach { view ->
            geometry[view].shapes.forEach { shape ->
                val s = taxonomy[shape.site.structure]
                assertTrue("${shape.id} : vue non déclarée", s.kind == StructureKind.REGION || view in s.views)
            }
        }
    }

    @Test
    fun `les formes paires existent des deux cotes en miroir`() {
        BodyView.entries.forEach { view ->
            val f = geometry[view]
            val box = f.viewBox
            f.shapes.filter { it.site.side != BodySide.MIDLINE }.forEach { s ->
                val other = if (s.site.side == BodySide.LEFT) BodySide.RIGHT else BodySide.LEFT
                val twin = f.shapes.filter { it.site == BodySite(s.site.structure, other) && it.layer == s.layer }
                    .minByOrNull { kotlin.math.abs((box.left + box.right) - it.path.centroid.x - s.path.centroid.x) }
                assertNotNull("${s.id} sans jumeau", twin)
                assertEquals("${s.id} : miroir", s.path.area, twin!!.path.area, s.path.area * 0.01f)
            }
        }
    }

    @Test
    fun `convention des cotes - en face la droite de la personne est a gauche de l ecran`() {
        val front = anatomy.hitTester(BodyView.ANTERIOR)
        val back = anatomy.hitTester(BodyView.POSTERIOR)
        // Haut du bras sur la moitié gauche de l'écran.
        val leftScreenArm = geometry[BodyView.ANTERIOR].shapesOf(StructureId.muscle("biceps_brachii")).minBy { it.path.centroid.x }
        val p = leftScreenArm.path.centroid
        assertEquals(BodySide.RIGHT, front.hit(p.x, p.y, Granularity.STRUCTURE)!!.site.side)
        assertEquals(BodySide.LEFT, back.hit(p.x, p.y, Granularity.REGION_BROAD)!!.site.side)
        assertEquals(BodySide.RIGHT, BodyView.ANTERIOR.screenLeftSide)
        assertEquals(BodySide.LEFT, BodyView.POSTERIOR.screenLeftSide)
    }

    @Test
    fun `chaque forme se selectionne en touchant son centre, sauf si une forme plus haute la couvre`() {
        BodyView.entries.forEach { view ->
            val tester = anatomy.hitTester(view)
            var reachable = 0
            geometry[view].shapes.forEach { shape ->
                val c = shape.path.centroid
                if (!shape.path.contains(c)) return@forEach
                val hit = tester.hit(c.x, c.y, Granularity.STRUCTURE)!!
                assertTrue("${shape.id} masqué par ${hit.shape.id}", hit.shape.id == shape.id || hit.shape.layer >= shape.layer)
                if (hit.shape.id == shape.id) reachable++
            }
            assertTrue("$view : trop peu de formes atteignables ($reachable)", reachable >= geometry[view].shapes.size * 0.85)
        }
    }

    @Test
    fun `granularites - muscle, region fine, region large`() {
        val back = anatomy.hitTester(BodyView.POSTERIOR)
        val soleus = geometry[BodyView.POSTERIOR].shapesOf(StructureId.muscle("soleus")).minBy { it.path.centroid.x }
        val c = interior(soleus)
        assertEquals(BodySite(StructureId.muscle("soleus"), BodySide.LEFT), back.hit(c.x, c.y, Granularity.STRUCTURE)!!.site)
        assertEquals(BodySite(StructureId.region("calf"), BodySide.LEFT), back.hit(c.x, c.y, Granularity.REGION_FINE)!!.site)
        assertEquals(BodySite(StructureId.region("lower_leg"), BodySide.LEFT), back.hit(c.x, c.y, Granularity.REGION_BROAD)!!.site)
        // Un muscle pair dans une région médiane : le bas du dos est médian.
        val erector = geometry[BodyView.POSTERIOR].shapesOf(StructureId.muscle("erector_spinae")).first()
        val e = interior(erector)
        assertEquals(BodySite(StructureId.region("lower_back"), BodySide.MIDLINE), back.hit(e.x, e.y, Granularity.REGION_BROAD)!!.site)
    }

    @Test
    fun `un toucher dans le vide ne choisit rien, la tolerance rattrape le bord`() {
        val front = anatomy.hitTester(BodyView.ANTERIOR)
        assertNull(front.hit(5f, 5f, Granularity.STRUCTURE, tolerance = 12f))
        val knee = geometry[BodyView.ANTERIOR].shapesOf(StructureId.region("knee_front")).minBy { it.path.centroid.x }
        val b = knee.path.bounds
        val outside = Point(b.left - 4f, (b.top + b.bottom) / 2)
        assertNull(front.hit(outside.x, outside.y, Granularity.STRUCTURE))
        val near = front.hit(outside.x, outside.y, Granularity.REGION_BROAD, tolerance = 10f)
        assertNotNull(near)
        assertTrue(near!!.distance in 0f..10f)
    }

    @Test
    fun `lecteur de chemins SVG - commandes relatives, raccourcis et refus des arcs`() {
        val p = VectorPath.parse("m10 10 h20 v20 h-20 z")
        assertEquals(400f, p.area, 0.01f)
        assertTrue(p.contains(Point(15f, 15f)))
        assertFalse(p.contains(Point(35f, 15f)))
        val q = VectorPath.parse("M0 0 Q10 10 20 0 T40 0 L40 20 L0 20 Z")
        assertTrue(q.area > 0f)
        val s = VectorPath.parse("M0,0 C5,-5 15,-5 20,0 S35,5 40,0 L40,10 L0,10Z")
        assertTrue(s.contains(Point(20f, 5f)))
        assertTrue(runCatching { VectorPath.parse("M0 0 A5 5 0 0 1 10 10") }.isFailure)
        assertTrue(runCatching { VectorPath.parse("10 10") }.isFailure)
    }

    private fun interior(shape: AnatomyShape): Point {
        val c = shape.path.centroid
        if (shape.path.contains(c)) return c
        val b = shape.path.bounds
        for (i in 1..20) for (j in 1..20) {
            val p = Point(b.left + b.width * i / 21, b.top + b.height * j / 21)
            if (shape.path.contains(p)) return p
        }
        error("pas de point intérieur pour ${shape.id}")
    }
}
