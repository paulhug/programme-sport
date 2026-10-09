package com.programmesport.anatomy

import com.programmesport.ContentPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseAnatomyTest {
    private val anatomy = AnatomyV2.default
    private val taxonomy = anatomy.taxonomy
    private val pack = ContentPack.load()

    @Test
    fun `chaque exercice du catalogue de Work a son anatomie, et rien d autre`() {
        assertEquals(pack.exercises.map { it.id }.toSet(), anatomy.exercises.exerciseIds)
        assertEquals(201, anatomy.exercises.exerciseIds.size)
    }

    @Test
    fun `les ecarts avec les zones du catalogue sont ceux documentes`() {
        // Le mapping est anatomique ; quand il nomme une articulation dont la zone legacy manque au
        // catalogue, l'écart est un signal pour Work (restriction possiblement trop étroite), pas une
        // erreur à masquer. Cette liste doit rester identique au rapport publié.
        val documented = checkNotNull(javaClass.getResourceAsStream("/catalogue-discrepancies-v2.txt")).bufferedReader().readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.toSet()
        assertEquals(documented, CatalogueDiscrepancies.compute(anatomy, pack).map { it.line() }.toSet())
    }

    @Test
    fun `requetes exercice-structure dans les deux sens, groupes et parties compris`() {
        val quad = anatomy.exercises.exercisesInvolving(StructureId.muscle("quadriceps"), setOf(MuscleRole.PRIMARY)).map { it.first }
        assertTrue(quad.containsAll(listOf("back_squat", "leg_extension", "leg_press", "split_squat")))
        val vl = anatomy.exercises.exercisesInvolving(StructureId.muscle("vastus_lateralis")).map { it.first }
        assertTrue("une partie trouve les exercices de son groupe", "back_squat" in vl)
        val calf = anatomy.exercises.exercisesLoading(StructureId.region("calf"))
        assertTrue(calf.containsAll(listOf("calf", "double_calf", "run")))
        assertTrue("bench" !in calf)
        val bench = anatomy.exercises["bench"]!!
        assertEquals(MovementPattern.HORIZONTAL_PUSH, bench.pattern)
        assertEquals(MuscleRole.PRIMARY, bench.muscles[StructureId.muscle("pectoralis_major_sternal")])
        assertNull(anatomy.exercises["inexistant"])
    }

    @Test
    fun `surbrillance d un exercice - parties de groupe, structure profonde par sa zone, priorite de la selection`() {
        val squat = anatomy.highlighter.forExercise(anatomy.exercises["back_squat"]!!)
        val front = anatomy.highlighter.paint(BodyView.ANTERIOR, squat)
        val byStructure = front.associateBy { id -> anatomy.geometry[BodyView.ANTERIOR].shapes.first { it.id == id.shapeId }.site.structure.value }
        assertEquals(HighlightRole.PRIMARY, byStructure.getValue("muscle:rectus_femoris").role)
        assertEquals(HighlightRole.PRIMARY, byStructure.getValue("muscle:vastus_medialis").role)
        // Le transverse (profond) s'affiche par la forme qui le recouvre, signalée « via ».
        val deep = anatomy.highlighter.paint(BodyView.ANTERIOR, listOf(Highlight(StructureId.muscle("transversus_abdominis"), role = HighlightRole.STABILIZER)))
        assertTrue(deep.isNotEmpty() && deep.all { it.via == StructureId.muscle("transversus_abdominis") })
        // Une zone choisie l'emporte sur un rôle d'exercice.
        val knee = AnatomySelection.EMPTY.bothSides(taxonomy, StructureId.region("knee_front"))
        val mixed = anatomy.highlighter.paint(BodyView.ANTERIOR, squat + anatomy.highlighter.forSelection(knee) +
            anatomy.highlighter.forExercise(anatomy.exercises["back_squat"]!!, includeJoints = true))
        val kneeShapes = anatomy.geometry[BodyView.ANTERIOR].shapesOf(StructureId.region("knee_front")).map { it.id }.toSet()
        assertTrue(mixed.filter { it.shapeId in kneeShapes }.all { it.role == HighlightRole.SELECTED })
        // Le côté est respecté.
        val left = anatomy.highlighter.paint(BodyView.POSTERIOR, listOf(Highlight(StructureId.region("calf"), setOf(BodySide.LEFT), HighlightRole.SYMPTOM_ACTIVE)))
        val sides = left.map { p -> anatomy.geometry[BodyView.POSTERIOR].shapes.first { it.id == p.shapeId }.site.side }.toSet()
        assertEquals(setOf(BodySide.LEFT), sides)
    }

    @Test
    fun `charge legacy de Work traduite en zones V2`() {
        val load = anatomy.highlighter.forLegacyLoad(mapOf("genou" to 1.5, "epaule" to 3.0, "inconnue" to 2.0))
        assertEquals(2, load.size)
        assertEquals(0.5f, load.first { it.structure == StructureId.region("knee") }.intensity, 1e-4f)
    }

    @Test
    fun `historique par endroit - recurrence au seuil du triage et tendance`() {
        val day = 86_400_000L
        val now = 100 * day
        fun report(id: String, at: Long, site: BodySite, intensity: Int?) =
            SymptomReport(id, AnatomySelection.of(taxonomy, site), SymptomKind.PAIN, intensity, at = at)
        val calfL = BodySite(StructureId.region("calf"), BodySide.LEFT)
        val soleusL = BodySite(StructureId.muscle("soleus"), BodySide.LEFT)
        val history = AnatomyHistory.summarize(taxonomy, listOf(
            report("a", now - 20 * day, calfL, 2),
            report("b", now - 10 * day, soleusL, 4),
            report("c", now - 2 * day, calfL, 6),
            report("old", now - 60 * day, calfL, 9),
        ), now)
        val calf = history.single()
        assertEquals(calfL, calf.site)
        assertEquals(3, calf.reports)
        assertTrue(calf.recurring)
        assertEquals(AnatomyHistory.Trend.RISING, calf.trend)
        assertEquals(6, calf.maxIntensity)
        assertEquals("SiteHistory(REDACTED)", calf.toString())
        assertEquals("SymptomReport(REDACTED)", report("x", now, calfL, 3).toString())
    }

    @Test
    fun `export SVG accessible et complet`() {
        val figure = anatomy.geometry[BodyView.POSTERIOR]
        val paints = anatomy.highlighter.paint(BodyView.POSTERIOR, anatomy.highlighter.forExercise(anatomy.exercises["deadlift"]!!))
        val svg = AnatomySvg.render(figure, paints, AnatomySvg.DARK, "Soulevé de terre : muscles sollicités")
        assertTrue(svg.startsWith("<svg") && svg.endsWith("</svg>"))
        assertTrue(svg.contains("aria-label=\"Soulevé de terre : muscles sollicités\""))
        assertEquals(1 + figure.shapes.size + paints.count { it.via != null } + figure.details.size, Regex("<path ").findAll(svg).count())
        assertTrue(!svg.contains("NaN"))
    }
}
