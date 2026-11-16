package com.programmesport.cerveau

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Origin
import com.programmesport.Pain
import com.programmesport.Plan
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.Step
import java.time.ZoneId

/** Fixtures entièrement synthétiques : aucun journal réel, aucune donnée de santé. */
object CoachingFixtures {
    const val DAY = 86_400_000L
    const val HOUR = 3_600_000L
    /** 2026-06-15T12:00:00Z, un lundi. */
    const val NOW = 1_781_524_800_000L
    val UTC: ZoneId = ZoneId.of("UTC")

    val ATLAS = MapRegionAtlas(
        exerciseShares = mapOf(
            "squat" to mapOf("thigh_front" to 1.0, "glute" to 0.5, "lower_back" to 0.25),
            "deadlift" to mapOf("thigh_back" to 1.0, "glute" to 1.0, "lower_back" to 0.5),
            "bench" to mapOf("chest" to 1.0, "shoulder" to 0.5, "upper_arm" to 0.5),
            "pull_up" to mapOf("upper_back" to 1.0, "upper_arm" to 0.5, "forearm" to 0.25),
            "plank" to mapOf("abdomen" to 1.0, "shoulder" to 0.25),
            "run" to mapOf("calf" to 1.0, "thigh_front" to 0.5, "thigh_back" to 0.5, "glute" to 0.5),
        ),
        painZones = mapOf(
            "genou" to setOf("knee"),
            "coude" to setOf("elbow"),
            "epaule" to setOf("shoulder"),
            "dos" to setOf("upper_back", "lower_back"),
        ),
        joints = mapOf("squat" to setOf("knee", "hip"), "run" to setOf("knee"), "bench" to setOf("elbow")),
        names = mapOf("thigh_front" to "Avant de cuisse", "glute" to "Fessiers", "chest" to "Poitrine"),
    )

    fun set(id: String, exercise: String, at: Long, rpe: Double? = 8.0, rir: Int? = null, reps: Int? = 8,
        seconds: Int? = null, block: Block = Block.MAIN, step: String = "s-$exercise") =
        SetResult(id, step, exercise, block, 1, at, Load(LoadKind.BODYWEIGHT), reps = reps, seconds = seconds, rir = rir, rpe = rpe)

    /** Une séance de [sets] séries de [exercise] à [at], effort [rpe]. */
    fun session(id: String, at: Long, exercise: String, sets: Int, rpe: Double? = 8.0,
        state: ActivityState = ActivityState.COMPLETED, planned: Int? = null, targets: List<Step> = emptyList()) =
        Activity(id, "strength", at, "UTC", sources = listOf(Source(Origin.MANUAL, "fixture", id, at)),
            sets = (1..sets).map { set("$id-$exercise-$it", exercise, at, rpe) },
            planned = planned?.let { mapOf(exercise to it) } ?: emptyMap(), state = state, targets = targets)

    fun outing(id: String, at: Long, sport: String, minutes: Int, rpe: Double? = 5.0) =
        Activity(id, sport, at, "UTC", duration = minutes * 60L, rpe = rpe, sources = listOf(Source(Origin.MANUAL, "fixture", id, at)))

    fun step(id: String, exercise: String, sets: Int, hard: Boolean = false, rir: Int? = 2, reps: Int? = 8,
        block: Block = Block.MAIN, kg: Double? = null) =
        Step(id, exercise, block, sets, reps = reps, load = kg?.let { Load(LoadKind.OBJECT, it) } ?: Load(LoadKind.BODYWEIGHT),
            rest = 90, rir = rir, instruction = "fixture", purpose = "fixture", hard = hard)

    fun plan(id: String, vararg steps: Step) = Plan(id, "Séance $id", "strength", steps.toList())

    fun pain(id: String, zone: String, at: Long, rules: Set<String> = emptySet(), status: String = "active",
        redFlag: Boolean = false, until: Long? = null) =
        Pain(id, zone, "gauche", 4, at, "fixture", rules, status = status, redFlag = redFlag, until = until)

    /** Une séance tous les [everyDays] jours pendant [weeks] semaines, terminée [lastDaysAgo] jours avant NOW. */
    fun regular(exercise: String, sets: Int, weeks: Int, everyDays: Int = 3, lastDaysAgo: Int = 3, rpe: Double? = 8.0, prefix: String = "a"): List<Activity> {
        val out = mutableListOf<Activity>()
        var daysAgo = lastDaysAgo
        var n = 0
        while (daysAgo <= weeks * 7) { out += session("$prefix-$exercise-${n++}", NOW - daysAgo * DAY, exercise, sets, rpe); daysAgo += everyDays }
        return out
    }
}
