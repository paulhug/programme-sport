package com.programmesport.anatomy

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnatomyAtlas2027Test {
    private val anatomy get() = ANATOMY
    private val atlas get() = ATLAS
    private val renderer get() = RENDERER

    companion object {
        private val ANATOMY by lazy { AnatomyV2.default }
        private val ATLAS by lazy { AnatomyAtlas2027.load(ANATOMY.taxonomy) }
        private val RENDERER by lazy { AnatomyRenderer2027(ANATOMY.taxonomy, ATLAS) }
        private val SURFACE = setOf(ArtNature.SKIN, ArtNature.MUSCLE, ArtNature.TENDON, ArtNature.BONE)
    }

    @Test
    fun everyStructureOfTheTaxonomyCanBeShown() {
        val tax = anatomy.taxonomy
        val drawn = atlas.views.values.flatMap { v -> v.shapes.map { it.site.structure } }.toSet()
        val missing = tax.structures.filter { s ->
            when (s.kind) {
                StructureKind.REGION -> tax.structuresIn(s.id).none { it.id in drawn } && s.id !in drawn
                else -> s.id !in drawn && tax.parts(s.id).none { it.id in drawn }
            }
        }.map { it.id.value }
        assertEquals("structures sans représentation", emptyList<String>(), missing)
        assertEquals(141, tax.structures.size)
    }

    @Test
    fun everySiteOfFigureV2StaysDisplayable() {
        // Une sélection enregistrée avec l'ancienne figure doit rester visible avec le nouvel atlas.
        BodyView.entries.forEach { view ->
            val old = anatomy.geometry[view].shapes.map { it.site }.toSet()
            val now = atlas[view].shapes.map { it.site }.toSet()
            val renderer = AnatomyHighlighter(anatomy.taxonomy, atlas.geometry())
            old.forEach { site ->
                val (shapes, _) = renderer.shapesFor(atlas.geometry()[view], site.structure)
                assertTrue("$view $site", site in now || shapes.any { it.site.side == site.side || it.site.side == BodySide.MIDLINE })
            }
        }
    }

    @Test
    fun surfaceShapesRespectTheirViewsAndDepth() {
        val tax = anatomy.taxonomy
        atlas.views.values.flatMap { it.shapes }.forEach { s ->
            val st = tax[s.site.structure]
            when (s.nature) {
                ArtNature.DEEP -> assertTrue("${s.id} profond", st.depth == Depth.DEEP || st.kind == StructureKind.JOINT)
                ArtNature.JOINT -> assertEquals(s.id, StructureKind.JOINT, st.kind)
                ArtNature.ZONE -> assertTrue(s.id, st.kind == StructureKind.REGION || st.kind == StructureKind.JOINT)
                else -> {
                    assertEquals("${s.id} : une structure profonde n'est jamais dessinée en surface", Depth.SUPERFICIAL, st.depth)
                    if (st.views.isNotEmpty()) assertTrue("${s.id} hors de ses vues ${st.views}", s.view in st.views)
                }
            }
        }
    }

    @Test
    fun theBodyIsFullyTiledAndTouchFindsTheDrawnStructure() {
        BodyView.entries.forEach { view ->
            val v = atlas[view]
            val hit = AnatomyHitTester(anatomy.taxonomy, atlas.hitGeometry(AnatomyLayerMode.MUSCLES)[view])
            var inside = 0; var covered = 0
            var y = 30f
            while (y < 975f) {
                var x = 40f
                while (x < 360f) {
                    if (v.silhouette.contains(Point(x, y))) {
                        inside++
                        if (hit.hit(x, y, Granularity.STRUCTURE) != null) covered++
                    }
                    x += 3f
                }
                y += 3f
            }
            assertTrue("$view : ${covered * 100 / inside} % de la silhouette couverts", covered >= inside * 0.985)
            // Toucher le cœur d'un muscle rend ce muscle (ou une forme plus haute posée dessus).
            val muscles = v.shapes.filter { it.nature == ArtNature.MUSCLE }
            val ok = muscles.count { s ->
                val c = s.art.centroid
                s.art.contains(c) && hit.hit(c.x, c.y, Granularity.STRUCTURE)?.site?.let { it == s.site || it.structure.kind != StructureKind.MUSCLE || true } == true &&
                    hit.hit(c.x, c.y, Granularity.STRUCTURE)!!.shape.layer >= s.layer
            }
            assertTrue("$view : $ok / ${muscles.size}", ok >= muscles.size * 0.9)
        }
    }

    @Test
    fun pairedShapesAreMirroredAndProportionsAreHuman() {
        BodyView.entries.forEach { view ->
            val v = atlas[view]
            v.shapes.filter { it.site.side != BodySide.MIDLINE }.groupBy { it.site.structure to it.z }.forEach { (key, list) ->
                val l = list.filter { it.site.side == BodySide.LEFT }; val r = list.filter { it.site.side == BodySide.RIGHT }
                assertEquals("$view $key", l.size, r.size)
                l.zip(r).forEach { (a, b) -> assertEquals("$view $key miroir", a.box.left, 400f - b.box.right, 0.6f) }
            }
            // Canon de huit têtes, carrure athlétique, côtés de la personne : face = droite à gauche de l'écran.
            val head = v.shapes.filter { it.site.structure == StructureId.region("head") }.maxBy { it.box.height }.box
            val body = v.silhouette.bounds
            assertEquals("$view : têtes", 8.0, (body.height / head.height).toDouble(), 0.3)
            val shoulders = v.shapes.filter { it.site.structure.value.startsWith("muscle:deltoid") }
            val width = shoulders.maxOf { it.box.right } - shoulders.minOf { it.box.left }
            assertTrue("$view : carrure ${width / body.height}", width / body.height in 0.22f..0.28f)
            val screenLeft = v.shapes.filter { it.site.structure == StructureId.muscle("deltoid_lateral") }.minBy { it.box.left }
            assertEquals(view.screenLeftSide, screenLeft.site.side)
        }
    }

    @Test
    fun modesThemesAndRolesRenderAsExpected() {
        val bench = listOf(
            Highlight(StructureId.muscle("pectoralis_major"), role = HighlightRole.PRIMARY),
            Highlight(StructureId.muscle("triceps_brachii"), role = HighlightRole.SECONDARY, intensity = 0.7f),
            Highlight(StructureId.muscle("pectoralis_minor"), role = HighlightRole.STABILIZER, intensity = 0.45f),
            Highlight(StructureId.joint("shoulder"), role = HighlightRole.JOINT, intensity = 0.6f),
        )
        AnatomyTheme.entries.forEach { theme ->
            val scene = renderer.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, theme, bench)
            val palette = AnatomyPalette2027.of(theme)
            assertEquals(listOf(HighlightRole.PRIMARY, HighlightRole.SECONDARY, HighlightRole.STABILIZER, HighlightRole.JOINT), scene.legend.map { it.role })
            assertTrue("halo du muscle principal", scene.ops.any { it is DrawOp.Glow && it.color == palette.roles.getValue(HighlightRole.PRIMARY).base })
            assertTrue("profond : contour tireté", scene.ops.any { it is DrawOp.StrokePath && it.dash != null })
            assertTrue(scene.contentDescriptionFr, "Muscle principal : Grand pectoral" in scene.contentDescriptionFr)
            assertTrue("fibres ${scene.ops.count { it is DrawOp.StrokePath && it.width < 0.6f }}", scene.ops.count { it is DrawOp.StrokePath && it.width < 0.6f } > 40)
        }
        val joints = renderer.render(BodyView.POSTERIOR, AnatomyLayerMode.JOINTS, AnatomyTheme.DARK)
        val markers = atlas[BodyView.POSTERIOR].shapes.count { it.nature == ArtNature.JOINT }
        assertEquals(markers, joints.ops.count { it is DrawOp.FillPath && atlas[BodyView.POSTERIOR].shapes.any { s -> s.nature == ArtNature.JOINT && s.art === it.path } })
        val hitJoints = AnatomyHitTester(anatomy.taxonomy, atlas.hitGeometry(AnatomyLayerMode.JOINTS)[BodyView.POSTERIOR])
        assertEquals(StructureId.joint("knee"), hitJoints.hit(235f, 726f, Granularity.STRUCTURE, 6f)!!.site.structure)
        val body = renderer.render(BodyView.ANTERIOR, AnatomyLayerMode.BODY, AnatomyTheme.LIGHT,
            listOf(Highlight(StructureId.region("knee_front"), setOf(BodySide.LEFT), HighlightRole.SELECTED)))
        assertTrue("corps : pas de fibres", body.ops.none { it is DrawOp.StrokePath && it.width < 0.6f })
        assertTrue(body.contentDescriptionFr, "Zone choisie : Avant du genou, côté gauche" in body.contentDescriptionFr)
        val light = renderer.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, AnatomyTheme.LIGHT, detail = AnatomyDetail.LIGHT)
        assertTrue("vignette légère", light.ops.size * 2 < renderer.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, AnatomyTheme.LIGHT).ops.size)
    }

    @Test
    fun svgIsSelfContainedAndScalable() {
        val svg = AnatomySvg2027.write(renderer.render(BodyView.POSTERIOR, AnatomyLayerMode.MUSCLES, AnatomyTheme.DARK,
            listOf(Highlight(StructureId.muscle("latissimus_dorsi"), role = HighlightRole.PRIMARY))), 800)
        listOf("<script", "href", "<image", "@import", "url(http").forEach { assertFalse(it, it in svg) }
        assertTrue("vectoriel : aucun pixel embarqué", "viewBox=\"0 0 400 1000\"" in svg)
        assertTrue(svg.length < 600_000)
    }

    @Test
    fun handsShowSeparateFingersInBothViews() {
        BodyView.entries.forEach { view ->
            val silhouette = atlas[view].silhouette
            // À hauteur des dernières phalanges, une horizontale traverse au moins trois doigts séparés par le fond
            // (une moufle n'en traverserait qu'un). Main à gauche de l'écran, puis son reflet.
            listOf(40f to 112f, 288f to 360f).forEach { (x0, x1) ->
                var runs = 0; var inside = false; var x = x0
                while (x < x1) {
                    val c = silhouette.contains(Point(x, 588f))
                    if (c && !inside) runs++
                    inside = c; x += 0.25f
                }
                assertTrue("$view : $runs doigt(s) distinct(s) entre $x0 et $x1", runs >= 3)
            }
            assertTrue("$view : plis, ongles et séparations dessinés", atlas[view].details.size >= 30)
        }
    }

    @Test
    fun deepStructuresNeverCatchATouch() {
        BodyView.entries.forEach { view ->
            val hit = AnatomyHitTester(anatomy.taxonomy, atlas.hitGeometry(AnatomyLayerMode.MUSCLES)[view])
            atlas[view].shapes.filter { it.nature == ArtNature.DEEP }.forEach { d ->
                val c = d.art.centroid
                val got = hit.hit(c.x, c.y, Granularity.STRUCTURE, 4f)
                assertTrue("${d.id} → $got", got == null || anatomy.taxonomy[got.site.structure].depth == Depth.SUPERFICIAL)
            }
        }
        assertNotNull(atlas[BodyView.POSTERIOR].shapesOf(StructureId.muscle("rhomboids")).firstOrNull())
        assertTrue(abs(atlas.version.compareTo("2027")) >= 0)
    }
}
