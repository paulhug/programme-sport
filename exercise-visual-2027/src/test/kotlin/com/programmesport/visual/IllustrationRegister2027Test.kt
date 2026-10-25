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
 * L-CL-34 (Grokbot) : combat_shadow et swim_freestyle ont leurs specs + admission JSON livrés, mais le branchement
 * CHAINED_ADMISSIONS (moteur = Code) est encore requis. Tant qu'ils ne sont pas dans effectiveEntries, ils restent
 * une exception documentée « pendingAdmission », et non des specs furtives.
 */
class IllustrationRegister2027Test {
    private val register = IllustrationReview2027.register
    private val verdicts = setOf("CORRECT", "MINOR", "MISLEADING", "INCORRECT", "UNVERIFIABLE")
    /** Specs livrées avec illustration-admissions-lcl34.json, en attente du branchement Code. */
    private val pendingLcl34Admission = setOf("combat_shadow", "swim_freestyle")

    @Test fun lcl24HasExactlyTheAdmittedDistribution() {
        assertEquals(mapOf(IllustrationShow.AUTHORED to 80, IllustrationShow.GUIDE to 5,
            IllustrationShow.LEGACY to 40, IllustrationShow.NONE to 76),
            register.entries.values.groupingBy { it.show }.eachCount())
    }

    @Test fun everyExerciseOfTheCatalogueHasAnEntryAndAReason() {
        val pack = ContentPack.load()
        val issues = IllustrationCoverage2027.issues(pack.exercises.map { it.id }.toSet())
        val admitted = IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
        val pendingGaps = pendingLcl34Admission.filter { it !in admitted }.toSet()
        val unexpected = issues.map { it.substringBefore(" :") }.toSet() - pendingGaps
        assertTrue(unexpected.joinToString(" ; "), unexpected.isEmpty())
        pack.exercises.forEach { e ->
            val coverage = IllustrationCoverage2027.resolve(e.id)
            if (e.id in pendingGaps) {
                assertEquals("${e.id} : en attente du branchement L-CL-34", IllustrationCoverageOrigin.UNDECLARED, coverage.origin)
            } else {
                assertTrue("${e.id} : couverture non déclarée", coverage.origin != IllustrationCoverageOrigin.UNDECLARED)
                assertTrue("${e.id} : raison", coverage.reasonFr.isNotBlank())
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
            "specs hors admission effective (attendu ∅ ou exactement L-CL-34 pending) : $pending",
            pending.isEmpty() || pending == pendingLcl34Admission,
        )
        assertEquals("postures embarquées = postures admises (+ L-CL-34 pending)", admitted + pending, specs)
        pending.forEach { id ->
            assertTrue("$id : spec L-CL-34 absente ou bloquée", IllustrationReview2027.authored(id) != null)
        }
    }

    @Test fun everyExerciseWithoutAnAuthoredFigureSaysWhyAndNoOtherDoes() {
        val without = IllustrationReview2027.effectiveEntries.filterValues { it.show in setOf(IllustrationShow.LEGACY, IllustrationShow.NONE) }
        assertEquals("une raison par exercice sans posture rédigée", without.keys, IllustrationReview2027.declarations.entries.keys)
        IllustrationReview2027.declarations.entries.forEach { (id, reason) ->
            assertTrue("$id : la raison commence par son statut", reason.startsWith(without.getValue(id).show.name + " — "))
        }
    }
}
