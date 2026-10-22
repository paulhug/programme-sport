package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.planning.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Raccords réels UI → AppModel → Repository → moteurs, sans journal simulé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class SportConvergenceJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun multiplePersistedGoalsDriveAWholePrescribedSessionThenOneActivityAndANewTrajectory() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.activity.setContent { MaterialTheme { androidx.compose.material3.Text("SYNTHETIC réception Sport") } }
        compose.repositoryFixture {
            val now = System.currentTimeMillis()
            vm.repo.createGoals(listOf(
                Goal("run-fixture", "SYNTHETIC course", "run", "run_5k_seconds", 1500.0, "s", 1.2,
                    now + 60L * 86_400_000, GoalStatus.ACTIVE, now, now, lowerIsBetter = true),
                Goal("pull-fixture", "SYNTHETIC force", "pull", "exercise_pullup_reps", null, GoalMeasure.REPS.unit, 1.0,
                    now + 90L * 86_400_000, GoalStatus.ACTIVE, now, now,
                    exerciseTarget = ExerciseGoalSpec("pullup", GoalMeasure.REPS))))
            vm.repo.updateCoach { it.copy(easyPace = 390, coachMaxMinutes = 45) }
            vm.pack.equipment.forEach { e -> vm.repo.put("equipment", e.id, Codec.json.encodeToString(Equipment.serializer(), e.copy(confirmed = true)), now) }
            val before = vm.repo.sportSnapshot(vm.pack)
            val overview = before.overview(vm.pack, now)
            assertEquals(2, before.input.goals.size)
            val plan = overview.trajectory.candidates.first { candidate ->
                candidate.steps.all { it.load.kind == LoadKind.BODYWEIGHT } && candidate.steps.any { it.block == Block.MAIN }
            }
            assertTrue(plan.steps.any { it.block == Block.WARMUP })
            assertTrue(plan.steps.any { it.block == Block.COOLDOWN })
            var clock = now
            val session = SessionReducer.start("fixture-full-session", plan, clock, BenchmarkClock(clock, clock, "SYNTHETIC-boot"))
            vm.repo.start(session, Decision("fixture-decision", clock, plan.id, listOf("SYNTHETIC")), before.entries.filterNot { it.deleted }.map { it.id }.toSet())
            var sequence = 0
            suspend fun send(kind: ActionKind, result: SetResult? = null) {
                clock += 120_000
                assertEquals(SessionCommit.APPLIED, vm.repo.act(Action("fixture-action-${++sequence}", session.id, kind,
                    clock, clock, "SYNTHETIC-boot", result)))
            }
            // Chaque série de la prescription complète traverse le vrai réducteur et le vrai dépôt.
            while (true) {
                val active = requireNotNull(vm.repo.activeSession())
                val current = active.plan.steps.firstOrNull { it.id == active.current } ?: break
                val ordinal = active.actual.count { it.step == current.id } + 1
                val result = requireNotNull(com.programmesport.experience.training.SetDraft.seed(current, ordinal, null)
                    .withTechnique(true).build("fixture-set-${sequence}", clock))
                send(ActionKind.VALIDATE, result)
                send(ActionKind.READY)
                require(sequence <= plan.steps.sumOf { it.sets } * 2 + 2) { "La séance ne progresse pas." }
            }
            send(ActionKind.FINISH)
            val after = vm.repo.sportSnapshot(vm.pack)
            assertEquals(1, after.input.activities.size)
            assertEquals(ActivityState.COMPLETED, after.input.activities.single().state)
            assertEquals(plan.steps.sumOf { it.sets }, after.input.activities.single().sets.size)
            assertEquals(before.input.goals.map { it.id }, after.input.goals.map { it.id })
            val adapted = after.overview(vm.pack, clock + 1)
            assertFalse(after.input.live)
            assertTrue(adapted.trajectory.qualities.values.any { it.coverage > 0 || it.fatigue > 0 })
            assertTrue(Journal.validate(vm.repo.backup().entries).isEmpty())
        }
    }

    @Test fun persistedCourseReachesClaudeAgendaAndExceptionReturnsToTheSameJournal() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        val course = SportEngagement("fixture-course", "SYNTHETIC club", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = 1,
            startMinute = 1080, minutes = 60, zoneId = "Europe/Paris")
        compose.repositoryFixture { vm.repo.replaceSportEngagements(emptyList(), listOf(course), "Europe/Paris") }
        compose.activity.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}) } }
        compose.awaitOrDump("agenda réel", 20_000) { compose.onAllNodesWithTag("sport-planning-live").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("SYNTHETIC club").onFirst().performScrollTo().assertIsDisplayed()
        val before = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        val input = SportPlanningBinding.input(vm.pack, before, System.currentTimeMillis(), "Europe/Paris").first
        val row = PlanningAgenda.scene(input).days.flatMap { it.rows }.filterIsInstance<PlannedRow>().first()
        val intent = PlanningIntent.CancelOn(course.id, row.occurrenceDay, "fixture-exception")
        val updated = PlanningWrites.apply(input.engagements, intent).map(SportPlanningBinding::domain)
        compose.repositoryFixture { vm.repo.replaceSportEngagements(before.engagements, updated, "Europe/Paris") }
        compose.awaitOrDump("exception du journal affichée", 20_000) {
            vm.sportState.value?.engagements?.singleOrNull()?.exceptions?.singleOrNull()?.id == "fixture-exception"
        }
        val after = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        assertTrue(after.input.activities.isEmpty())
        val scene = PlanningAgenda.scene(SportPlanningBinding.input(vm.pack, after, System.currentTimeMillis(), "Europe/Paris").first)
        assertTrue(scene.days.flatMap { it.rows }.filterIsInstance<PlannedRow>().any { it.state == PlannedState.CANCELLED })
    }

    @Test fun batteryUiReadsCanonicalCorrectionsAndNeverFillsTheMissingTrial() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        val now = System.currentTimeMillis()
        val battery = AssessmentBattery("fixture-battery", "SYNTHETIC battery", listOf(
            BatteryItem("one", "pullup_max", 1), BatteryItem("two", "plank_120", 2)), createdAt = now)
        val score = TestResult("fixture-score", "pullup_max", 5.0, now, true, true)
        compose.repositoryFixture { vm.repo.saveAssessmentBattery(vm.pack, battery); vm.repo.recordBatteryResult(vm.pack, battery.id, "one", score) }
        compose.activity.setContent { MaterialTheme { AssessmentBatteryScreen(vm, {}, { _, _ -> }) } }
        compose.awaitOrDump("batterie persistée et rendue", 20_000) {
            compose.onAllNodesWithTag("battery-card-fixture-battery").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("battery-card-fixture-battery").performScrollTo().performClick()
        compose.onNodeWithTag("battery-review-value-one", useUnmergedTree = true).performScrollTo().assertTextEquals("5 répétitions")
        compose.onNodeWithTag("battery-review-missing-two", useUnmergedTree = true).performScrollTo().assertTextEquals("Pas faite : ni échec, ni zéro.")
        compose.repositoryFixture { vm.repo.put("test", score.id, Codec.json.encodeToString(TestResult.serializer(), score.copy(value = 8.0)), now) }
        compose.awaitOrDump("correction canonique rendue dans la batterie", 20_000) {
            compose.onAllNodes(hasTestTag("battery-review-value-one") and hasText("8 répétitions"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("battery-review-value-one", useUnmergedTree = true).performScrollTo().assertTextEquals("8 répétitions")
        assertEquals(1, compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).tests.size })
        assertTrue(compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.activities.isEmpty() })
    }
    @Test fun actualPlanningShowsExaminedGoalsInEngineOrderAndOpensTheirTypedRefusals() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = java.time.Instant.parse("2026-10-20T07:00:00Z").toEpochMilli()
        val goals = listOf(
            Goal("z-run", "SYNTHETIC course", "run", "run_5k_seconds", 1500.0, "s", 1.5, now + 30 * 86_400_000L, GoalStatus.ACTIVE, now, now),
            Goal("a-pull", "SYNTHETIC tractions", "pull", "pullup_max", 10.0, "reps", 0.5, now + 30 * 86_400_000L, GoalStatus.ACTIVE, now, now))
        compose.repositoryFixture {
            vm.repo.reset()
            goals.forEach { vm.repo.put("goal", it.id, Codec.json.encodeToString(Goal.serializer(), it), now) }
            assertTrue(vm.repo.replaceWeeklyBudgets(vm.repo.weeklyBudgetState(), (1..7).associateWith { 10 }).accepted)
        }
        compose.activity.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { now }) } }
        compose.awaitOrDump("bande réelle des objectifs") { compose.onAllNodesWithTag("planning-goal-a-pull").fetchSemanticsNodes().isNotEmpty() }
        val before = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        val bound = SportPlanningBinding.input(vm.pack, before, now, before.input.settings.timeZoneId ?: "Europe/Paris")
        assertEquals(listOf("a-pull", "z-run"), bound.second.examinedGoalIds)
        assertEquals(bound.second.examinedGoalIds, bound.first.goals!!.map { it.id })
        assertEquals(mapOf("z-run" to 1.5, "a-pull" to 0.5), before.input.goals.associate { it.id to it.priority })
        compose.onNodeWithTag("planning-goal-a-pull").performScrollTo().performClick()
        compose.awaitOrDump("refus typé dans la feuille") { compose.onAllNodesWithTag("planning-goal-sheet-why").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("planning-goal-sheet-unplaced").performScrollTo().performClick()
        compose.awaitOrDump("section des refus réellement ouverte") { compose.onAllNodesWithTag("planning-unplaced-reason-0").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("planning-unplaced-reason-0").performScrollTo().assertIsDisplayed()
        val after = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }
        assertEquals(before.entries, after.entries)
        assertTrue(after.input.activities.isEmpty()); assertTrue(after.input.sessions.isEmpty())
    }

}
