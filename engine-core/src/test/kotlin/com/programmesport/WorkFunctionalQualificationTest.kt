package com.programmesport

import java.nio.file.Files
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Test

/** Independent user-path counterproofs. Synthetic JVM fixtures, NOT Android persistence proof. */
class WorkFunctionalQualificationTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun goal(id: String, quality: String) = Goal(id, id, quality,
        if (quality == "run") "run_21k_seconds" else "pullup_max", null, if (quality == "run") "s" else "répétitions", 1.0,
        null, GoalStatus.ACTIVE, now, now)
    private fun facts(equipment: List<Equipment> = emptyList()) = OnDemandLocalFacts(storedEquipment = equipment)
    private fun offer(f: OnDemandLocalFacts, minutes: Int = 45) = SessionOnDemandBridge.propose(
        pack, f, now, SessionOnDemandBridge.request(SessionKind.STRENGTH, minutes, at = now))
    private fun roundTrip(s: Session): Session {
        val file = Files.createTempFile("work-synthetic-session-", ".json")
        return try {
            Files.writeString(file, Codec.json.encodeToString(s))
            Codec.json.decodeFromString<Session>(Files.readString(file))
        } finally { Files.deleteIfExists(file) }
    }

    @Test fun firstUseWithoutGoalsHistoryOrLoadsCanConsultAndStartWithoutInventingResults() {
        val f = facts()
        val before = f.copy()
        val c = offer(f)
        assertTrue(c.proposal.blockers.joinToString(), c.canAccept())
        assertEquals(before, f)
        val session = roundTrip(requireNotNull(SessionOnDemandBridge.accept(c, now + 1).started))
        assertTrue(session.actual.isEmpty())
        assertNull(session.finished)
        assertTrue(f.activities.isEmpty())
        assertTrue(f.goals.isEmpty())
    }

    @Test fun equipmentAndBudgetsDoNotIntroduceUnavailableEquipmentOrFakeLoads() {
        val inventories = listOf(emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            pack.equipment.filter { it.id == "pullbar" }.map { it.copy(confirmed = true) })
        for (inventory in inventories) for (minutes in listOf(20, 30, 60, 90)) {
            val c = offer(facts(inventory), minutes)
            assertTrue("$minutes: ${c.proposal.blockers}", c.canAccept())
            val plan = c.proposal.plan!!
            assertTrue(plan.estimatedMinutes <= minutes)
            val allowed = inventory.filter { it.confirmed }.map { it.id }.toSet()
            plan.plan.steps.forEach { step ->
                val exercise = pack.exercises.first { it.id == step.exercise }
                assertTrue("Unavailable equipment: ${exercise.id}", allowed.containsAll(exercise.equipment))
                assertEquals(LoadKind.BODYWEIGHT, step.load.kind)
            }
            println("inventory=${allowed.sorted()} budget=$minutes actual=${plan.estimatedMinutes} main=${plan.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }}")
        }
    }

    @Test fun selectingSecondGoalAndPausingArchivingDeletingChangesCoachFocus() {
        val run = goal("a-21km", "run")
        val pull = goal("z-tractions", "pull")
        val f = facts().copy(goals = listOf(run, pull), settings = Settings(coachGoalIds = setOf(pull.id)))
        fun focus(goals: List<Goal>) = Coach.focusedGoals(SessionOnDemandBridge.input(pack, f.copy(goals = goals))).map { it.id }
        assertEquals(listOf(pull.id), focus(f.goals))
        assertTrue(focus(listOf(run, pull.copy(status = GoalStatus.PAUSED))).isEmpty())
        assertTrue(focus(listOf(run, pull.copy(status = GoalStatus.ARCHIVED))).isEmpty())
        assertTrue(focus(listOf(run)).isEmpty())
        assertEquals(GoalStatus.ACTIVE, run.status)
    }

    @Test fun deletingProgramPreservesOtherGoalAndRealActivityInSyntheticSnapshot() {
        val run = goal("a-21km", "run")
        val pull = goal("z-tractions", "pull").copy(programId = "trial")
        val real = Activity("real", "run", now - 100000, "UTC", duration = 600,
            sources = listOf(Source(Origin.MANUAL, "synthetic-confirmed", at = now - 100000)))
        val f = facts().copy(goals = listOf(run, pull), activities = listOf(real))
        val cleanup = GoalLifecycle.deletingProgram("trial", f.goals, now)
        val next = f.copy(goals = f.goals.map { g -> cleanup.goals.find { it.id == g.id } ?: g })
        assertEquals(run, next.goals.first())
        assertEquals(listOf(real), next.activities)
        assertNull(next.goals.last().programId)
        assertEquals(setOf(run.id, pull.id), Coach.focusedGoals(SessionOnDemandBridge.input(pack, next)).map { it.id }.toSet())
    }

    @Test fun cancelBeforeExecutionSurvivesCodecAndCannotFeedObservedActivities() {
        val s = requireNotNull(SessionOnDemandBridge.accept(offer(facts()), now).started)
        val aborted = SessionReducer.apply(s, Action("cancel", s.id, ActionKind.ABORT, now + 1000, 1000, "boot"))
        val activity = SessionReducer.activity(roundTrip(aborted), "UTC")
        assertEquals(ActivityState.ABANDONED, activity.state)
        assertTrue(activity.sets.isEmpty())
        assertTrue(SessionOnDemandBridge.input(pack, facts().copy(activities = listOf(activity))).activities.isEmpty())
    }

    @Test fun realSetThenPartialStopPreservesOnlyEnteredResult() {
        val step = pack.templates.flatMap { it.steps }.first { it.block == Block.MAIN && it.exercise == "squat" }
        val plan = Plan("synthetic", "Synthetic one exercise", "strength", listOf(step))
        val s = SessionReducer.start("partial", plan, now)
        val result = SetResult("actual", step.id, step.exercise, step.block, 1, now + 1000,
            step.load, reps = 5, rir = 4, techniqueOk = true, perSide = step.perSide)
        val entered = SessionReducer.apply(s, Action("enter", s.id, ActionKind.VALIDATE, now + 1000, 1000, "boot", result))
        val stopped = SessionReducer.apply(entered, Action("stop", s.id, ActionKind.ABORT, now + 2000, 2000, "boot"))
        val activity = SessionReducer.activity(roundTrip(stopped), "UTC")
        assertEquals(ActivityState.PARTIAL, activity.state)
        assertEquals(listOf(result), activity.sets)
        assertTrue(s.actual.isEmpty())
    }

    @Test fun firstPullupMaxIsBlockedByMissingReferenceAndMustHaveAnAccessibleBootstrapElsewhere() {
        val p = pack.tests.first { it.guided?.exercise == "pullup" }
        val input = SessionOnDemandBridge.input(pack, facts(pack.equipment.map { it.copy(confirmed = true) }))
        val planner = BenchmarkPlanning(pack, now)
        assertNull(planner.suggestedDose(p, input))
        val errors = planner.errors(p, input, emptyList())
        println("FIRST_PULLUP_BLOCKERS=$errors")
        assertTrue(errors.any { it.contains("repère facile complet") })
        // This is a characterization of the maximal-test guard, not a claim that onboarding works.
    }

    @Test fun pullupInstructionsMustNotRequireCentimetresForOrdinaryGripDescription() {
        val p = pack.tests.first { it.guided?.exercise == "pullup" }
        assertFalse("Owner contract: relative shoulder-width description is sufficient. Hint=${p.guided!!.conditionsHint}",
            p.guided!!.conditionsHint.contains("en cm"))
    }

    @Test fun syntheticSessionBackupRestorePreservesSessionAndRejectsWrongPassword() {
        val s = requireNotNull(SessionOnDemandBridge.accept(offer(facts()), now).started)
        val bytes = Codec.json.encodeToString(s).toByteArray()
        val encrypted = EncryptedBackup.encrypt(bytes, "Synthetic work fixture password".toCharArray())
        val restored = Codec.json.decodeFromString<Session>(String(EncryptedBackup.decrypt(encrypted,
            "Synthetic work fixture password".toCharArray())))
        assertEquals(s, restored)
        assertThrows(IllegalArgumentException::class.java) { EncryptedBackup.decrypt(encrypted, "Wrong synthetic password".toCharArray()) }
    }
}
