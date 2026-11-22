package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AmbitionPageSceneTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val revision = "synthetic-page-r1"
    private val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private fun project(measured: Boolean = true, specs: List<AmbitionSpec> = listOf(spec)): PathProject {
        val protocol = pack.tests.single { it.id == "hang_max" }
        val tests = if (!measured) emptyList() else listOf(TestResult("synthetic-page-hang", protocol.id, 40.0,
            at - 86_400_000L, true, true, context = "standardized", version = protocol.version,
            attempt = "synthetic-page-hang", conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0))
        val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))
        return CheminProjector.project(specs, PathFacts(pack, SelfJournal(input, tests = tests), at, revision, true),
            mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
                metric = protocol.metric, conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version,
                    "load" to "bodyweight", "grip" to "pronation"))))
    }
    private fun page(goal: Goal, project: PathProject?) = AmbitionPageScenes.read(goal, revision, at,
        project?.let { AmbitionPageProjection(goal, it) })

    @Test fun exactFreshGoalDisplaysRealFortySecondProofAndConditionalPath() {
        val project = project()
        val goal = AmbitionAdoption.goal(project, 0, at - 1)
        val scene = page(goal, project)
        assertTrue(scene.isCurrent)
        assertEquals(goal, scene.goal)
        assertEquals(goal.name, scene.titleFr)
        val proof = scene.proofs.single { it.valueFr != null }
        assertEquals("40 secondes", proof.valueFr)
        assertEquals(CapacityNature.MEASUREMENT, proof.nature)
        assertEquals(at - 86_400_000L, proof.observedAt)
        assertEquals("synthetic-page-hang", proof.sources.single().id)
        assertEquals(project.seal.name, scene.seal!!.name)
        assertNull(scene.sharedProjectSeal)
        assertTrue(scene.path.sessions.isNotEmpty())
        assertEquals(project.sessions.map { it.plan }, scene.path.sessions.map { it.candidate.plan })
        assertFalse(scene.path.canRequestAdoption)
        assertEquals("Écart à la cible non évalué.", scene.cap.gapFr)
        assertTrue(scene.cap.trajectoryFr.contains("Données insuffisantes"))
        assertEquals("Étape proposée, sans durée annoncée.", scene.cap.chapterPositionFr)
        assertFalse(scene.writes)
    }

    @Test fun changedFactsOrTimeNeverLeaveAnOldSealProofOrPlanningVisible() {
        val project = project()
        val goal = AmbitionAdoption.goal(project, 0, at - 1)
        val variants = listOf(project.copy(canonicalRevision = "stale"),
            project.copy(capacities = project.capacities.copy(canonicalRevision = "stale")),
            project.copy(at = at - 1), project.copy(capacities = project.capacities.copy(at = at - 1)))
        variants.forEach { old ->
            val scene = page(goal, old)
            assertFalse(scene.isCurrent)
            assertNull(scene.seal)
            assertTrue(scene.proofs.isEmpty())
            assertTrue(scene.path.sessions.isEmpty())
            assertTrue(scene.path.chapters.isEmpty())
            assertEquals(goal, scene.goal) // The stored receipt remains exact even when the projection is stale.
            assertTrue(requireNotNull(scene.savedNotesFr).contains(goal.name))
            assertFalse(scene.savedNotesFr.contains("OUT_OF_SCOPE"))
            assertEquals("Reçu de l'adoption", scene.notesLabelFr)
        }
        val later = AmbitionPageScenes.read(goal, revision, at + 28 * 86_400_000L, AmbitionPageProjection(goal, project))
        assertFalse(later.isCurrent)
        assertNull(later.cap.nextSession)
    }

    @Test fun anyCanonicalGoalEditRequiresTheExactNewSnapshot() {
        val project = project()
        val original = AmbitionAdoption.goal(project, 0, at - 1)
        val edits = listOf(original.copy(notes = "synthetic edited notes"), original.copy(priority = 2.0),
            original.copy(deadline = at + 1), original.copy(status = GoalStatus.PAUSED))
        edits.forEach { current ->
            val scene = AmbitionPageScenes.read(current, revision, at, AmbitionPageProjection(original, project))
            assertFalse(scene.isCurrent)
            assertEquals(current, scene.goal)
            assertNull(scene.seal)
            assertTrue(scene.path.sessions.isEmpty())
        }
    }

    @Test fun storedNotesCannotBecomeAPlanningSealMeasureOrRevision() {
        val project = project(false)
        val goal = AmbitionAdoption.goal(project, 0, at - 1).copy(notes = "SYNTHETIC old BUILT · 99 séances · 90 secondes · semaine 8", modified = at)
        val absent = page(goal, null)
        assertFalse(absent.isCurrent)
        assertNull(absent.seal)
        assertTrue(absent.proofs.isEmpty())
        assertTrue(absent.path.sessions.isEmpty())
        val fresh = page(goal, project)
        assertTrue(fresh.isCurrent)
        assertTrue(fresh.proofs.all { it.nature == CapacityNature.UNKNOWN && it.valueFr == null })
        assertTrue(fresh.path.sessions.isEmpty())
        assertEquals(goal.notes, fresh.savedNotesFr)
        assertTrue(fresh.revisions.isEmpty())
        assertEquals("Pas encore de révision.", fresh.revisionsNoticeFr)
    }

    @Test fun differentPhraseAndOrdinaryGoalCannotReuseAnAmbitionProjection() {
        val project = project()
        val adopted = AmbitionAdoption.goal(project, 0, at - 1)
        listOf(adopted.copy(name = "SYNTHETIC different phrase"), adopted.copy(id = "ordinary-goal")).forEach { goal ->
            val scene = page(goal, project)
            assertFalse(scene.isCurrent)
            assertNull(scene.seal)
            assertTrue(scene.proofs.isEmpty())
        }
    }

    @Test fun pausedOrFinishedAmbitionKeepsProofsButHasNoNextActiveSession() {
        val project = project()
        val adopted = AmbitionAdoption.goal(project, 0, at - 1)
        for (status in listOf(GoalStatus.PAUSED, GoalStatus.COMPLETE, GoalStatus.ABANDONED, GoalStatus.ARCHIVED)) {
            val scene = page(adopted.copy(status = status), project)
            assertTrue(scene.isCurrent)
            assertTrue(scene.proofs.any { it.valueFr == "40 secondes" })
            assertTrue(scene.path.sessions.isEmpty())
            assertNull(scene.cap.nextSession)
            assertFalse(scene.canRequestPause)
        }
    }

    @Test fun compositeCoverageRemainsExplicitlyGlobalAndProofsBelongToThisGoal() {
        val other = AmbitionUnderstanding.understand("Je veux réussir le grand écart.")
        val project = project(specs = listOf(spec, other))
        val goal = AmbitionAdoption.goal(project, 1, at - 1)
        val scene = page(goal, project)
        assertTrue(scene.isCurrent)
        assertNull(scene.seal)
        assertEquals(project.seal.name, scene.sharedProjectSeal!!.name)
        assertEquals("Ce verdict vaut pour toutes tes ambitions ensemble.", scene.sealExplanationFr)
        assertTrue(scene.proofs.all { it.nature == CapacityNature.UNKNOWN })
        assertTrue(scene.proofs.none { it.valueFr == "40 secondes" })
        assertTrue(scene.demands.rows.all { it.id.startsWith("a1/") })
        assertTrue(scene.path.sessions.isEmpty())
        assertTrue(scene.path.coverage.all { it.requirementId.startsWith("a1/") })
    }

    @Test fun aCurrentGuardRefusalIsShownWithoutReusingPreviouslyProposedSessions() {
        val previous = project()
        val goal = AmbitionAdoption.goal(previous, 0, at - 1)
        val refused = previous.copy(ambitions = listOf(spec.copy(qualification = Qualification(
            Qualification.Disposition.REFUSE, "synthetic-refusal", "SYNTHETIC garde actuelle"))), seal = PathSeal.REFUSED)
        val scene = page(goal, refused)
        assertTrue(scene.isCurrent)
        assertEquals(CoverageSeal.REFUSED, scene.seal)
        assertEquals("SYNTHETIC garde actuelle", scene.sealExplanationFr)
        assertTrue(scene.path.sessions.isEmpty())
        assertNull(scene.cap.nextSession)
        assertFalse(scene.path.canRequestAdoption)
    }

    @Test fun canonicalDeadlineIsShownWithoutInventingOneFromThePhraseOrNotes() {
        val project = project(false)
        val goal = AmbitionAdoption.goal(project, 0, at - 1)
        assertNull(goal.deadline)
        assertEquals("Sans date d'échéance enregistrée", page(goal, project).destinationFr)
        val dated = goal.copy(deadline = at)
        val scene = AmbitionPageScenes.read(dated, revision, at, AmbitionPageProjection(dated, project), ZoneId.of("Pacific/Auckland"))
        assertTrue(scene.destinationFr.startsWith("Échéance enregistrée : "))
        assertTrue(scene.destinationFr.endsWith(instantDate(at, ZoneId.of("Pacific/Auckland"))))
        assertTrue(scene.targetFr!!.contains(spec.target!!.raw))
    }
    private fun instantDate(at: Long, zone: ZoneId) = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString()
}
