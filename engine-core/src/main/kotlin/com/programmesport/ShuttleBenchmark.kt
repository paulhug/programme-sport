package com.programmesport

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Independent, explicitly versioned cadence. Not a recording or regulatory scoring table. */
object ShuttleBenchmark {
    const val VERSION = BenchmarkDefinitions.SHUTTLE_VERSION
    const val COUNTDOWN_MS = 3000L
    const val STAGES = 21

    data class Leg(
        val stage: Int,
        val shuttle: Int,
        val total: Int,
        val speed: Double,
        val endMs: Long,
    )

    fun speed(stage: Int): Double {
        require(stage in 1..STAGES)
        return 8.0 + stage * .5
    }

    fun count(stage: Int): Int = (speed(stage) * 60 / 72).roundToInt()

    val legs: List<Leg> = buildList {
        var time = COUNTDOWN_MS.toDouble()
        for (stage in 1..STAGES) {
            for (n in 1..count(stage)) {
                time += 72000.0 / speed(stage)
                add(Leg(stage, n, size + 1, speed(stage), time.roundToLong()))
            }
        }
    }
    val endMs: Long
        get() = legs.last().endMs

    fun result(stage: Int, shuttle: Int): ShuttleScore {
        if (stage == 0 && shuttle == 0) return ShuttleScore(0, 0, 0)
        require(stage in 1..STAGES && shuttle in 1..count(stage)) {
            "Indiquez le palier et la dernière navette entièrement réussie à temps. 0 et 0 = aucune."
        }
        return legs
            .first { it.stage == stage && it.shuttle == shuttle }
            .let {
                ShuttleScore(stage, shuttle, it.total)
            }
    }

    fun result(total: Int): ShuttleScore {
        require(total in 0..legs.size) { "Nombre de navettes hors de cette version." }
        return if (total == 0) ShuttleScore(0, 0, 0)
        else legs[total - 1].let { ShuttleScore(it.stage, it.shuttle, total) }
    }

    fun warmup(c: BenchmarkCourse): List<BenchmarkWarmup> =
        RunningBenchmark.warmup(c) +
            BenchmarkWarmup(
                "turns",
                "run",
                "4 changements de direction progressifs sur 20 m · poser le pied à la ligne puis repartir sans précipitation",
                distanceM = 80.0,
                paceLow = c.easyPace,
                paceHigh = c.easyPace + 20,
            )

    fun score(run: BenchmarkRun, a: BenchmarkAction): TestResult {
        val value = requireNotNull(a.value) { "Renseignez les navettes réellement réussies." }
        require(value.isFinite() && value % 1.0 == 0.0 && value in 0.0..legs.size.toDouble())
        val s = result(value.toInt())
        require(a.reps60 == null)
        require(a.distanceM == null || a.distanceM == s.total * 20.0)
        require(a.seconds?.let { it.isFinite() && it in 0.0..86400.0 } != false)
        require(a.rpe?.let { it.isFinite() && it in 0.0..10.0 } != false)
        require(a.heartRate?.let { it in 30..260 } != false)
        require((a.note?.length ?: 0) <= 500)
        val c = requireNotNull(run.conditions.course)
        val warm =
            run.warmup.size == run.warmupFacts.size &&
                run.warmup.zip(run.warmupFacts).all { (step, fact) ->
                    step.reps == fact.reps &&
                        step.seconds == fact.seconds &&
                        step.distanceM == fact.distanceM &&
                        fact.easy
                }
        val issues = mutableListOf<String>()
        if (!warm || run.warmupElapsedMs?.let { it in 900000..1200000 } != true)
            issues += "Préparation de 15 à 20 minutes modifiée ou non confirmée."
        if (!a.respected) issues += "Critères d’exécution et d’arrêt non confirmés."
        if (!c.measured || !c.flat || c.surface == "treadmill")
            issues += "Les 20 m mesurés sur sol plat ne sont pas confirmés."
        if (run.interrupted) issues += "Test interrompu."
        if (!run.clockReliable) issues += "Chronométrage indisponible ou redémarrage."
        val offset =
            run.effortClock?.let { start ->
                run.audioClock?.let { BenchmarkReducer.elapsed(start, it) }
            }
        val audioElapsed = offset?.let { run.elapsedMs?.minus(it) }
        if (
            offset == null ||
                offset > 5000 ||
                run.conditions.audioVersion != VERSION ||
                !run.conditions.sound
        )
            issues += "Départ de la cadence audio de cette version non confirmé."
        val minimum = if (s.total == 0) COUNTDOWN_MS else legs[s.total - 1].endMs
        if (audioElapsed == null || audioElapsed < minimum - 250)
            issues += "Le comptage déclaré dépasse les signaux atteints."
        if (
            a.seconds == null ||
                a.seconds!! <= 0 ||
                run.elapsedMs == null ||
                a.seconds!! * 1000 > run.elapsedMs!! + 1500 ||
                a.seconds!! * 1000 < minimum - COUNTDOWN_MS - 1500
        )
            issues += "Durée réellement courue non confirmée par le chronométrage."
        if (!a.note.isNullOrBlank()) issues += "Écart déclaré : ${a.note}"
        return TestResult(
            run.id,
            run.protocol.id,
            value,
            requireNotNull(run.effortClock).wall,
            warm,
            a.respected,
            audio = VERSION,
            context = if (issues.isEmpty()) "standardized" else "free",
            version = run.protocol.version,
            attempt = run.id,
            conditions = run.conditions,
            seconds = a.seconds,
            rpe = a.rpe,
            deviations = issues,
            distanceM = s.total * 20.0,
            heartRate = a.heartRate,
            shuttle = s,
        )
    }
}
