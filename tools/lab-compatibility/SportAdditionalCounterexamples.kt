package com.programmesport.labreview.additional

import com.programmesport.*
import kotlinx.serialization.json.*

/** Review further occurrences of invalidation and comparison defects; synthetic facts only. */
fun main() {
    val pack = ContentPack.load()
    val now = 1_800_000_000_000L
    val day = 86_400_000L
    val goal = Goal("g", "10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2,
        now + 60 * day, GoalStatus.ACTIVE, now - 90 * day, now - 90 * day, lowerIsBetter = true)
    val step = Step("bench-work", "bench", Block.MAIN, 3, reps = 8, load = Load(LoadKind.BODYWEIGHT),
        rest = 60, rir = 3, instruction = "Fixture", purpose = "Fixture")
    val row = SetResult("row", step.id, step.exercise, Block.MAIN, 1, now - day, step.load,
        reps = 8, rir = 3, techniqueOk = true)
    val activity = Activity("a", "strength", now - day, "UTC", duration = 900, sources = emptyList(),
        sets = listOf(row), targets = listOf(step))
    val input = Input(listOf(activity), listOf(goal), emptyList(), emptyList(), Settings(easyPace = 390))
    val checks = mutableListOf<JsonObject>()
    fun record(id: String, passed: Boolean, observed: String) {
        checks += buildJsonObject { put("id", id); put("passed", passed); put("observed", observed) }
    }
    fun digest(i: Input) = SportDecisions.inputsDigest(pack, i, emptyList(), now)
    val initial = digest(input)
    fun changed(id: String, i: Input) = record(id, initial != digest(i), "digestChanged=" + (initial != digest(i)))
    val cancelled = activity.copy(state = ActivityState.CANCELLED)
    val originalExposures = ExerciseProgress.exposures(listOf(activity), step.exercise, now)
    val cancelledExposures = ExerciseProgress.exposures(listOf(cancelled), step.exercise, now)
    record("control.cancelled_activity_changes_work_exposures", originalExposures.isNotEmpty() && cancelledExposures.isEmpty(),
        "completedCount=" + originalExposures.size + ", cancelledCount=" + cancelledExposures.size)
    changed("digest.activity_state", input.copy(activities = listOf(cancelled)))
    val restChanged = activity.copy(targets = listOf(step.copy(rest = 90)))
    record("control.target_rest_changes_prescription_fact",
        originalExposures != ExerciseProgress.exposures(listOf(restChanged), step.exercise, now), "prescriptionFactChanged")
    changed("digest.target_rest", input.copy(activities = listOf(restChanged)))
    changed("digest.target_rir", input.copy(activities = listOf(activity.copy(targets = listOf(step.copy(rir = 1))))))
    changed("digest.goal_direction", input.copy(goals = listOf(goal.copy(lowerIsBetter = false))))
    changed("digest.goal_creation", input.copy(goals = listOf(goal.copy(created = now - 30 * day))))
    changed("digest.coach_max_minutes", input.copy(settings = input.settings.copy(coachMaxMinutes = 20)))
    val collisionA = digest(input.copy(goals = listOf(goal.copy(id = "Aa"))))
    val collisionB = digest(input.copy(goals = listOf(goal.copy(id = "BB"))))
    record("digest.distinct_goal_identity_must_not_collide", collisionA != collisionB, "digestsEqual=" + (collisionA == collisionB))
    // SHA-256 cannot repair ambiguity in the bytes being hashed: a delimiter in
    // two different identity/name fields must not make those goals interchangeable.
    val joinedA = digest(input.copy(goals = listOf(goal.copy(id = "g§label", name = "name"))))
    val joinedB = digest(input.copy(goals = listOf(goal.copy(id = "g", name = "label§name"))))
    record("digest.field_boundaries_must_not_collide", joinedA != joinedB, "digestsEqual=" + (joinedA == joinedB))
    val specA = ExerciseGoalSpec("bench", GoalMeasure.REPS, Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0))
    val specB = specA.copy(load = Load(LoadKind.BAR_TOTAL, 65.0, "bar20", 20.0))
    val exerciseA = goal.copy(name = "Bench synthétique", metric = "exercise_bench_reps", quality = "strength",
        target = 10.0, unit = GoalMeasure.REPS.unit, lowerIsBetter = false, exerciseTarget = specA)
    val exerciseB = exerciseA.copy(exerciseTarget = specB)
    record("control.exercise_goal_specs_are_valid", specA.valid() && specB.valid() && specA.acceptsTarget(10.0) && specB.acceptsTarget(10.0), "bothSpecsValid")
    record("digest.exercise_goal_load", digest(input.copy(goals = listOf(exerciseA))) != digest(input.copy(goals = listOf(exerciseB))),
        "goalReferenceLoadChanged")
    fun run(id: String, days: Long, distance: Double) =
        Activity(id, "run", now - days * day, "UTC", duration = 4000, distanceM = distance, sources = emptyList())
    val comparable = listOf(run("r1", 45, 10000.0), run("r2", 25, 10000.0), run("r3", 2, 10000.0))
    fun stagnation(activities: List<Activity>) = ProgressionStates.of(pack, goal, input.copy(activities = activities), now).stagnation
    val baseline = stagnation(comparable)
    record("control.same_distance_plateau_exists", baseline != null, "plateauPresent=" + (baseline != null))
    val withOutlier = stagnation(listOf(run("outlier", 60, 20000.0)) + comparable)
    record("progress.first_distance_outlier_keeps_comparable_plateau",
        baseline != null && withOutlier != null && withOutlier.evidence == baseline.evidence &&
            withOutlier.lastProgressAt == baseline.lastProgressAt,
        "baselinePresent=" + (baseline != null) + ", withOutlierPresent=" + (withOutlier != null))
    println(buildJsonObject {
        put("candidateOnly", true); put("notIntegrated", true)
        put("runtime", "Synthetic JVM against Work models and unchanged lab candidate; no Android or Galaxy")
        put("checked", checks.size); put("violations", checks.count { it["passed"] == JsonPrimitive(false) })
        put("cases", JsonArray(checks))
    })
}
