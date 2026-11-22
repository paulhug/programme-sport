package com.programmesport.chemin.c4.reception

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c6.AmbitionAdoption
import org.junit.Assert.*
import org.junit.Test

class PathStructureCriticTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val ambition = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes.")
    private fun facts(withReference: Boolean = false): PathFacts {
        val p = pack.tests.single { it.id == "run_10k" }
        val reference = TestResult("SYNTHETIC-run", p.id, 3600.0, now - 1000, true, true,
            context = "standardized", version = p.version, attempt = "SYNTHETIC-run",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)),
            seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-easy", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "synthetic", at = now - 4 * 86_400_000L)))
        return PathFacts(pack, SelfJournal(Input(listOf(easy), emptyList(), emptyList(),
            pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390, timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 })), tests = if (withReference) listOf(reference) else emptyList()),
            now, "synthetic-canonical", true)
    }
    private fun codes(project: PathProject, facts: PathFacts = facts()) = PathStructureCritic.check(project, facts).map { it.code }.toSet()
    private fun project(facts: PathFacts = facts()) = CheminProjector.project(ambition, facts)

    @Test fun c6FiveAmbitionsFromARealEmptyRepositorySnapshotPassTheStructuralCritic() {
        val f = AmbitionAdoption.facts(pack, emptyList(), now)
        for (phrase in listOf("Courir un marathon en 3 h 30 l'an prochain", "Réussir le grand écart",
            "Terminer la Diagonale des Fous dans deux ans", "Tenir une minute en apnée", "Me mettre au kitesurf cet été")) {
            val p = CheminProjector.project(AmbitionUnderstanding.understand(phrase), f)
            val findings = PathStructureCritic.check(p, f)
            assertEquals("$phrase => $findings; requirements=${p.requirements}; coverage=${p.coverage}",
                emptyList<PathStructureCritic.Finding>(), findings)
        }
    }

    @Test fun aDeclaredTargetNeverExcusesAnInjectedChapterWithoutMeasurementCriteria() {
        val f = AmbitionAdoption.facts(pack, emptyList(), now)
        val p = CheminProjector.project(AmbitionUnderstanding.understand("Courir un marathon en 3 h 30 l'an prochain"), f)
        assertTrue(p.sessions.isEmpty())
        assertTrue(p.chapters.all { it.entryCriteriaFr.isNotEmpty() && it.exitCriteriaFr.isNotEmpty() })
        assertTrue("run_10k" in p.measurementProtocolIds)
        val forged = p.copy(chapters = listOf(PathChapter("injected", "Construire", p.requirements.map { it.id }.toSet(),
            listOf("Compréhension confirmée"), emptyList(), true)))
        assertTrue("CHAPTER_CRITERIA" in codes(forged, f))
    }

    @Test fun canonicalProjectsPassWithAndWithoutPrescriptionsAndKeepTheirSources() {
        for (present in listOf(false, true)) {
            val f = facts(present)
            val before = f.journal
            val p = project(f)
            assertEquals(emptyList<PathStructureCritic.Finding>(), PathStructureCritic.check(p, f))
            assertEquals(emptyList<String>(), PathPrescriptionCritic.violations(p, f))
            assertEquals(before, f.journal)
            if (present) assertTrue(p.sessions.isNotEmpty()) else assertTrue(p.sessions.isEmpty())
        }
    }

    @Test fun anEmptyPrescriptionListDoesNotHideInventedCoverage() {
        val f = facts()
        // D43 now covers all determining road requirements with the same running method.
        // Keep a genuinely unsupported determining requirement for this forgery counterproof.
        val p = CheminProjector.project(listOf(ambition,
            AmbitionUnderstanding.understand("Je veux faire 15 tractions strictes.")), f)
        val unknown = p.coverage.first { it.seal == PathSeal.OUT_OF_SCOPE &&
            it.requirement.importance == RequirementImportance.DETERMINING }
        val forged = p.copy(seal = PathSeal.BUILT, coverage = p.coverage.map {
            if (it == unknown) it.copy(seal = PathSeal.BUILT, methodIds = listOf("invented-solver")) else it
        })
        assertTrue(forged.sessions.isEmpty())
        assertTrue(PathPrescriptionCritic.violations(forged, f).isEmpty())
        assertTrue(codes(forged).containsAll(setOf("COVERAGE_SEAL", "COVERAGE_METHOD", "PROJECT_SEAL")))
    }

    @Test fun missingDuplicateUnknownAndRewrittenRequirementsAreRejected() {
        val p = project()
        val row = p.coverage.first()
        assertTrue("COVERAGE_MISSING" in codes(p.copy(coverage = p.coverage.drop(1))))
        assertTrue("COVERAGE_DUPLICATE" in codes(p.copy(coverage = p.coverage + row)))
        assertTrue("COVERAGE_UNKNOWN" in codes(p.copy(coverage = p.coverage + row.copy(requirement = row.requirement.copy(id = "unknown")))))
        assertTrue("COVERAGE_REQUIREMENT" in codes(p.copy(coverage = p.coverage.map {
            if (it == row) it.copy(requirement = it.requirement.copy(reasonFr = "rewritten")) else it
        })))
        assertTrue("REQUIREMENT_DUPLICATE" in codes(p.copy(requirements = p.requirements + p.requirements.first())))
        assertTrue("REQUIREMENT_AMBITION" in codes(p.copy(requirements = p.requirements.map { it.copy(ambitionIndex = 99) })))
    }

    @Test fun guardAndTheWeakestDisplayedDeterminingRequirementCapTheGlobalSeal() {
        val p = project()
        val built = p.coverage.first { it.seal == PathSeal.BUILT }
        val minimal = p.copy(requirements = listOf(built.requirement), coverage = listOf(built),
            chapters = emptyList(), milestones = emptyList(), seal = PathSeal.BUILT,
            ambitions = listOf(ambition.copy(capacities = listOf(built.requirement.id.substringAfter('/')))))
        assertTrue(codes(minimal).isEmpty())
        assertTrue("PROJECT_SEAL" in codes(minimal.copy(coverage = listOf(built.copy(seal = PathSeal.OUT_OF_SCOPE)))))
        for (disposition in listOf(Qualification.Disposition.ACCOMPANIED, Qualification.Disposition.REFUSE)) {
            val guarded = minimal.copy(ambitions = listOf(ambition.copy(qualification = Qualification(disposition, "test", "garde"))))
            assertTrue("PROJECT_SEAL" in codes(guarded))
        }
        assertTrue("PROJECT_SEAL" in codes(minimal, facts().copy(understandingConfirmed = false)))
    }

    @Test fun chaptersMilestonesAndSnapshotsCannotReferToOtherRequirements() {
        val p = project()
        assertTrue(p.chapters.isNotEmpty()); assertTrue(p.milestones.isNotEmpty())
        val forged = p.copy(chapters = p.chapters.map { it.copy(requirementIds = setOf("unknown"), entryCriteriaFr = emptyList()) },
            milestones = p.milestones.map { it.copy(requirementIds = emptySet(), criterionFr = "") }, canonicalRevision = "other")
        assertTrue(codes(forged).containsAll(setOf("SNAPSHOT", "CHAPTER_REQUIREMENT", "CHAPTER_CRITERIA", "MILESTONE_REQUIREMENT", "MILESTONE_CRITERION")))
    }

    @Test fun removingBothRequirementAndCoverageCannotHideAC2Capacity() {
        val p = project()
        val omitted = p.requirements.last().id
        val removed = p.copy(requirements = p.requirements.filterNot { it.id == omitted },
            coverage = p.coverage.filterNot { it.requirement.id == omitted }, chapters = emptyList(), milestones = emptyList())
        assertTrue("REQUIREMENT_SET" in codes(removed))
        val changed = p.copy(requirements = p.requirements.map { it.copy(importance = RequirementImportance.USEFUL, target = null) },
            coverage = p.coverage.map { it.copy(requirement = it.requirement.copy(importance = RequirementImportance.USEFUL, target = null)) })
        assertTrue("REQUIREMENT_SET" in codes(changed))
    }
}
