package com.programmesport.anatomy

import com.programmesport.ContentPack
import java.security.MessageDigest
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
        // 201 entrées historiques + swim_freestyle + combat_shadow + les quatre exercices D35.
        // L'égalité des identifiants reste exacte : aucune entrée du catalogue n'est exclue.
        assertEquals(207, anatomy.exercises.exerciseIds.size)
        assertTrue("swim_freestyle" in anatomy.exercises.exerciseIds)
        assertTrue("combat_shadow" in anatomy.exercises.exerciseIds)
        assertTrue(CatalogueDiscrepancies.compute(anatomy, pack).none { it.exerciseId == "combat_shadow" })
    }

    @Test
    fun `les quatre fiches D35 ciblent les muscles nommes et reprennent les schemas existants`() {
        val hamstring = checkNotNull(anatomy.exercises["hamstring_stretch"])
        assertEquals(MovementPattern.MOBILITY, hamstring.pattern)
        assertEquals(mapOf(StructureId.muscle("hamstrings") to MuscleRole.PRIMARY), hamstring.muscles)
        assertEquals(setOf(StructureId.joint("hip"), StructureId.joint("knee")), hamstring.joints)
        val adductor = checkNotNull(anatomy.exercises["adductor_straddle_stretch"])
        assertEquals(MovementPattern.MOBILITY, adductor.pattern)
        assertEquals(mapOf(StructureId.muscle("adductors") to MuscleRole.PRIMARY), adductor.muscles)
        assertEquals(setOf(StructureId.joint("hip")), adductor.joints)
        assertEquals(checkNotNull(anatomy.exercises["hip_stretch"]).copy(exerciseId = "couch_stretch"),
            anatomy.exercises["couch_stretch"])
        val downhill = checkNotNull(anatomy.exercises["downhill_walk"])
        assertEquals(checkNotNull(anatomy.exercises["walk"]).copy(exerciseId = "downhill_walk"), downhill)
        assertTrue(StructureId.joint("foot") in downhill.joints)
        assertEquals("cheville", taxonomy[StructureId.joint("foot")].legacyZone)
        assertEquals(setOf("hanche", "genou", "cheville"), pack.exercises.single { it.id == "downhill_walk" }.zones.toSet())
        val added = setOf("hamstring_stretch", "adductor_straddle_stretch", "couch_stretch", "downhill_walk")
        assertTrue(CatalogueDiscrepancies.compute(anatomy, pack).none { it.exerciseId in added })
    }

    @Test
    fun `swim_freestyle est un cardio cyclique, roles et articulations nommes une seule fois`() {
        val swim = checkNotNull(anatomy.exercises["swim_freestyle"])
        assertEquals(MovementPattern.CYCLICAL_CARDIO, swim.pattern)
        assertEquals(listOf("pectoralis_major", "latissimus_dorsi"), swim.withRole(MuscleRole.PRIMARY).map { muscle -> muscle.key })
        assertEquals(
            listOf("deltoid_anterior", "deltoid_lateral", "deltoid_posterior", "biceps_brachii", "triceps_brachii", "rectus_femoris", "biceps_femoris"),
            swim.withRole(MuscleRole.SECONDARY).map { muscle -> muscle.key },
        )
        assertEquals(
            listOf("serratus_anterior", "rhomboids", "trapezius_upper", "infraspinatus", "rectus_abdominis", "forearm_flexors", "forearm_extensors"),
            swim.withRole(MuscleRole.STABILIZER).map { muscle -> muscle.key },
        )
        assertEquals(
            setOf("shoulder", "scapulothoracic", "elbow", "wrist", "thoracic_spine", "lumbar_spine", "hip", "knee"),
            swim.joints.map { joint -> joint.key }.toSet(),
        )
        val named = (swim.withRole(MuscleRole.PRIMARY) + swim.withRole(MuscleRole.SECONDARY) + swim.withRole(MuscleRole.STABILIZER)).map { muscle -> muscle.key }
        assertEquals(named.distinct().size, named.size)
        assertEquals(swim.muscles.size, named.size)
        assertTrue(swim.muscles.keys.all { muscle -> taxonomy.contains(muscle) && muscle.kind == StructureKind.MUSCLE })
        assertTrue(swim.joints.all { joint -> taxonomy.contains(joint) && joint.kind == StructureKind.JOINT })
        assertEquals(MuscleRole.PRIMARY, swim.muscles[StructureId.muscle("latissimus_dorsi")])
        assertEquals(MuscleRole.PRIMARY, swim.muscles[StructureId.muscle("pectoralis_major")])
    }

    @Test
    fun `swim_freestyle laisse paraitre les zones legacy absentes sans corriger le catalogue`() {
        val exercise = pack.exercises.single { it.id == "swim_freestyle" }
        assertEquals(setOf("dos", "epaule"), exercise.zones.toSet())
        val gaps = CatalogueDiscrepancies.compute(anatomy, pack).filter { it.exerciseId == "swim_freestyle" }
        assertEquals(setOf("coude", "genou", "hanche", "poignet"), gaps.map { it.missingZone }.toSet())
        assertEquals(
            mapOf("coude" to listOf("elbow"), "genou" to listOf("knee"), "hanche" to listOf("hip"), "poignet" to listOf("wrist")),
            gaps.associate { it.missingZone to it.joints.map { joint -> joint.key } },
        )
    }

    @Test
    fun `les 201 entrees anterieures a swim_freestyle restent identiques`() {
        val lines = ExerciseAnatomyCatalogV2.entries
            .filter { it.exerciseId !in setOf("swim_freestyle", "combat_shadow", "hamstring_stretch",
                "adductor_straddle_stretch", "couch_stretch", "downhill_walk") }
            .map { canonical(it) }
            .sorted()
        assertEquals(201, lines.size)
        val expected = checkNotNull(javaClass.getResourceAsStream("/anatomy-entries-except-swim-freestyle.txt"))
            .bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(expected, lines)
        assertEquals("c521487f5d88767080fbe91058fa90fa9814e7a7991ce0892c8b5679c24fbd63", sha256(lines.joinToString("\n")))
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

    private fun canonical(entry: ExerciseAnatomy): String {
        fun role(role: MuscleRole) = entry.withRole(role).joinToString(",") { it.key }
        val joints = entry.joints.map { it.key }.sorted().joinToString(",")
        return listOf(entry.exerciseId, entry.pattern.name, role(MuscleRole.PRIMARY), role(MuscleRole.SECONDARY), role(MuscleRole.STABILIZER), joints)
            .joinToString("|")
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
