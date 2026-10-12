package com.programmesport.media

import com.programmesport.ContentPack
import com.programmesport.DoseReference
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MuscleRole
import com.programmesport.media.figure.FigureSide
import com.programmesport.media.figure.FigureSvg
import com.programmesport.media.figure.PosedFigure
import com.programmesport.media.figure.Segment
import com.programmesport.media.figure.SegmentFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstructionAndFigureTest {
    private val anatomy = AnatomyV2.default
    private val pack = ContentPack.load()
    private val builder = InstructionBuilder(pack, anatomy, MediaCatalog(MediaCatalog.bundledManifest(), anatomy, emptySet(), pack.exercises.map { it.id }.toSet()))
    private fun ex(id: String) = pack.exercises.first { it.id == id }

    @Test
    fun `une fiche pour chacun des 201 exercices, sans champ invente`() {
        pack.exercises.forEach { e ->
            val sheet = builder.build(e)
            assertEquals(e.fr, sheet.titleFr)
            assertTrue("${e.id} sans muscles", sheet.muscles.isNotEmpty())
            assertNull("${e.id} : tempo sans prescription", sheet.tempo)
            assertNull("${e.id} : posture d'arrivée sans légende fournie", sheet.endPosture)
            assertTrue(sheet.loadLabelFr.isNotBlank())
            assertEquals(FieldProvenance.PATTERN_GUIDE, sheet.trajectory!!.provenance)
        }
        assertTrue(PatternGuides.covered.containsAll(anatomy.exercises.exerciseIds.mapNotNull { anatomy.exercises[it]?.pattern }.toSet()))
    }

    @Test
    fun `mode de charge - poids du corps explicite, charge prescrite au libelle de Work`() {
        assertEquals(LoadMode.BODYWEIGHT, builder.build(ex("pushup")).loadMode)
        assertEquals("Poids du corps", builder.build(ex("pushup")).loadLabelFr)
        assertEquals(LoadMode.BODYWEIGHT, builder.build(ex("pullup")).loadMode)
        assertEquals(LoadMode.EXTERNAL_LOAD, builder.build(ex("bench")).loadMode)
        assertEquals(LoadMode.MACHINE, builder.build(ex("leg_press")).loadMode)
        assertEquals(LoadMode.CARDIO_MACHINE, builder.build(ex("rower")).loadMode)
        val dose = DoseReference(4, 10, load = Load(LoadKind.PAIR, 12.0, "dumbbells"), rest = 90, tempo = "3-1-1-0")
        val sheet = builder.build(ex("db_bench"), dose)
        assertEquals("2 × 12 kg (12 kg/main)", sheet.loadLabelFr)
        assertEquals("3-1-1-0", sheet.tempo!!.notation)
        assertTrue(sheet.tempo!!.explanationFr.startsWith("3 s de freinage (phase excentrique), 1 s de pause"))
        assertEquals(null, TempoSpec.parse("lent"))
        assertEquals("2-0-X-1", TempoSpec.parse("20X1")!!.notation)
        // Écriture des séances, même sémantique (WC-PEDAGOGY-C02).
        assertEquals("2-1-2-0", TempoSpec.parse("2 / 1 / 2")!!.notation)
        assertEquals("3-1-X-1", TempoSpec.parse("3 / 1 / x / 1")!!.notation)
        assertEquals(null, TempoSpec.parse("2 / 1"))
    }

    @Test
    fun `provenance, erreurs scindees, legendes de poses et exercices proches`() {
        val sheet = builder.build(ex("squat"), poseCaptions = InstructionBuilder.PoseCaptions("Appuis répartis sur tout le pied.", "Hanches en arrière ; genoux dans la direction des orteils."))
        assertEquals(FieldProvenance.CATALOGUE, sheet.startPosture!!.provenance)
        assertEquals(FieldProvenance.POSE_CAPTION, sheet.endPosture!!.provenance)
        assertTrue(sheet.commonErrors.isNotEmpty() && sheet.commonErrors.all { it.provenance == FieldProvenance.CATALOGUE })
        assertEquals(MuscleRole.PRIMARY, sheet.muscles.first().role)
        val similar = builder.build(ex("bench")).similar.map { it.exerciseId }
        assertTrue("db_bench" in similar)
        assertTrue(similar.none { it == "bench" })
        assertTrue(builder.build(ex("bench"), mediaRequest = MediaRequest("bench", MediaPurpose.DETAIL_HERO, 720, false, false)).media!!.media is ResolvedMedia.MuscleMap)
    }

    @Test
    fun `figure posee - orientation des faces et surbrillance des vraies poses de Work`() {
        fun centroid(scene: com.programmesport.media.figure.FigureScene, seg: Segment, face: SegmentFace, side: FigureSide = FigureSide.CENTRE) =
            scene.parts.first { it.segment == seg && it.face == face && it.side == side }.path.centroid
        val standing = PosedFigure.build(WorkPoses.standing)
        assertTrue("debout : la poitrine regarde vers la droite", centroid(standing, Segment.TORSO_UPPER, SegmentFace.ANTERIOR).x > centroid(standing, Segment.TORSO_UPPER, SegmentFace.POSTERIOR).x)
        val pushup = PosedFigure.build(WorkPoses.pushupBottom)
        assertTrue("pompe : la poitrine regarde le sol", centroid(pushup, Segment.TORSO_UPPER, SegmentFace.ANTERIOR).y > centroid(pushup, Segment.TORSO_UPPER, SegmentFace.POSTERIOR).y)
        val bridge = PosedFigure.build(WorkPoses.bridgeDown)
        assertTrue("pont : allongé sur le dos, la poitrine regarde le ciel", centroid(bridge, Segment.TORSO_UPPER, SegmentFace.ANTERIOR).y < centroid(bridge, Segment.TORSO_UPPER, SegmentFace.POSTERIOR).y)
        val squat = PosedFigure.build(WorkPoses.squatBottom)
        val paints = PosedFigure.paint(squat, anatomy, anatomy.exercises["squat"])
        val nearQuads = squat.parts.indexOfFirst { it.segment == Segment.THIGH && it.side == FigureSide.NEAR && it.face == SegmentFace.ANTERIOR }
        val farQuads = squat.parts.indexOfFirst { it.segment == Segment.THIGH && it.side == FigureSide.FAR && it.face == SegmentFace.ANTERIOR }
        assertEquals(HighlightRole.PRIMARY, paints[nearQuads]!!.role)
        assertTrue(paints[farQuads]!!.intensity < paints[nearQuads]!!.intensity)
        listOf(WorkPoses.standing, WorkPoses.squatBottom, WorkPoses.pushupTop, WorkPoses.bridgeUp, WorkPoses.rowEnd, WorkPoses.plankEnd).forEach { pose ->
            val b = PosedFigure.build(pose).bounds
            assertTrue(b.left > -150f && b.right < 1150f && b.top > -150f && b.bottom < 1100f)
        }
        val front = PosedFigure.build(WorkPoses.pullupTop, PosedFigure.View.FRONT)
        assertTrue(front.parts.none { it.side == FigureSide.FAR })
        val svg = FigureSvg.render(anatomy, WorkPoses.standing, WorkPoses.squatBottom, anatomy.exercises["squat"], FigureSvg.LIGHT, "Squat")
        assertTrue(svg.contains("aria-label=\"Squat\"") && !svg.contains("NaN"))
    }
}
