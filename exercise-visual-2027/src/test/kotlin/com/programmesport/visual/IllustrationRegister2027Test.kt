package com.programmesport.visual

import com.programmesport.ContentPack
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Registre de revue des illustrations (L-CL-22). Prouvé : chaque exercice courant est revu historiquement ou explicitement déclaré sans image ;
 * chaque posture rédigée admise se construit sans écart bloquant ; aucune posture rédigée n'est embarquée sans avoir
 * été admise ; le registre se dit revue visuelle, pas validation professionnelle. Ces tests ne valident pas les
 * images : la revue visuelle de chaque étape l'a fait (planche de contrôle).
 *
 * L-CL-34/36/39 (Grokbot) : specs + admissions JSON livrés ; CHAINED_ADMISSIONS (moteur = Code) encore requis.
 * L-CL-38 n'est pas une spec vivante : le hip90 embarqué est celui de L-CL-39. Tant qu'ils ne sont pas
 * dans effectiveEntries, ils restent une exception documentée « pendingAdmission ».
 */
class IllustrationRegister2027Test {
    private val register = IllustrationReview2027.register
    private val verdicts = setOf("CORRECT", "MINOR", "MISLEADING", "INCORRECT", "UNVERIFIABLE")
    /** Specs livrées avec admissions lcl34/lcl36/lcl39, en attente du branchement Code. */
    private val pendingLcl34Admission = setOf("combat_shadow", "swim_freestyle")
    private val pendingLcl36Admission = setOf(
        "arm_circle", "reverse_fly", "side_plank", "cat_cow", "cable_crunch",
        "lateral_raise", "cossack", "lateral_lunge", "wall_slide",
    )
    private val pendingLcl39Admission = setOf(
        "hip90", "arnold_press", "cable_fly", "cable_lateral", "pec_deck", "reverse_pec_deck",
        "hip_abduction", "hip_adduction", "db_fly", "pallof", "woodchop", "turkish_getup",
    )
    private val pendingAdmission = pendingLcl34Admission + pendingLcl36Admission + pendingLcl39Admission

    @Test fun lcl24HasExactlyTheAdmittedDistribution() {
        assertEquals(mapOf(IllustrationShow.AUTHORED to 80, IllustrationShow.GUIDE to 5,
            IllustrationShow.LEGACY to 40, IllustrationShow.NONE to 76),
            register.entries.values.groupingBy { it.show }.eachCount())
    }

    @Test fun everyExerciseOfTheCatalogueHasAnEntryAndAReason() {
        val pack = ContentPack.load()
        val issues = IllustrationCoverage2027.issues(pack.exercises.map { it.id }.toSet())
        val admitted = IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
        val pendingGaps = pendingAdmission.filter { it !in admitted }.toSet()
        val unexpected = issues.map { it.substringBefore(" :") }.toSet() - pendingGaps
        assertTrue(unexpected.joinToString(" ; "), unexpected.isEmpty())
        pack.exercises.forEach { e ->
            val coverage = IllustrationCoverage2027.resolve(e.id)
            when {
                // L-CL-34 : absents du snapshot historique → UNDECLARED tant que Code n'a pas branché.
                e.id in pendingLcl34Admission && e.id !in admitted ->
                    assertEquals("${e.id} : en attente du branchement L-CL-34", IllustrationCoverageOrigin.UNDECLARED, coverage.origin)
                // L-CL-36/39 : déjà dans le snapshot (NONE/LEGACY) ; pending = specs + admissions hors CHAINED.
                e.id in (pendingLcl36Admission + pendingLcl39Admission) && e.id !in admitted -> {
                    assertTrue("${e.id} : couverture non déclarée", coverage.origin != IllustrationCoverageOrigin.UNDECLARED)
                    assertTrue("${e.id} : raison", coverage.reasonFr.isNotBlank())
                }
                else -> {
                    assertTrue("${e.id} : couverture non déclarée", coverage.origin != IllustrationCoverageOrigin.UNDECLARED)
                    assertTrue("${e.id} : raison", coverage.reasonFr.isNotBlank())
                }
            }
        }
        register.entries.forEach { (id, e) ->
            assertTrue("$id : raison", e.reasonFr.isNotBlank())
            assertTrue("$id : verdict 0.47 « ${e.verdict047} »", e.verdict047 in verdicts)
            assertTrue("$id : livré 0.47 « ${e.shipped047} »", e.shipped047 in setOf("legacy", "rig", "guide"))
        }
        assertTrue(register.methodFr.contains("pas une validation biomécanique professionnelle"))
    }

    @Test fun everyAdmittedAuthoredFigureBuildsAndNoUnreviewedSpecIsShipped() {
        val dir = File("src/main/resources/poses2027").takeIf { it.isDirectory } ?: File("exercise-visual-2027/src/main/resources/poses2027")
        val specs = dir.listFiles { f -> f.extension == "json" }.orEmpty().map { it.nameWithoutExtension }.toSet()
        val admitted = IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
        admitted.forEach { id -> assertTrue("$id : posture admise absente ou bloquée", IllustrationReview2027.authored(id) != null) }
        val pending = (specs - admitted).toSet()
        assertTrue(
            "specs hors admission effective (attendu ∅ ou exactement L-CL-34/36/39 pending) : $pending",
            pending.isEmpty() || pending == pendingAdmission,
        )
        assertEquals("postures embarquées = postures admises (+ L-CL-34/36/39 pending)", admitted + pending, specs)
        pending.forEach { id ->
            assertTrue("$id : spec L-CL-34/36/39 absente ou bloquée", IllustrationReview2027.authored(id) != null)
        }
    }

    @Test fun everyExerciseWithoutAnAuthoredFigureSaysWhyAndNoOtherDoes() {
        val without = IllustrationReview2027.effectiveEntries.filterValues { it.show in setOf(IllustrationShow.LEGACY, IllustrationShow.NONE) }
        // L-CL-36/39 pending remplacent des NONE/LEGACY : retirés des déclarations, encore visibles dans le snapshot.
        val expected = without.keys - pendingAdmission
        assertEquals("une raison par exercice sans posture rédigée (hors pending L-CL-34/36/39)", expected, IllustrationReview2027.declarations.entries.keys)
        IllustrationReview2027.declarations.entries.forEach { (id, reason) ->
            assertTrue("$id : la raison commence par son statut", reason.startsWith(without.getValue(id).show.name + " — "))
        }
    }
}
