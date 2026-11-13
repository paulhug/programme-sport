package com.programmesport

import kotlin.math.ceil
import kotlin.math.roundToInt

/** Internal CDC §43 profiles; no conversion from cycling, estimated VO2 or old records. */
object RunningBenchmark {
    val distances = BenchmarkDefinitions.distances
    const val MAX_DISTANCE = 100000.0

    fun parseTime(text: String): Double? {
        val parts = text.trim().replace(',', '.').split(':')
        if (parts.size !in 1..3 || parts.any { !it.matches(Regex("[0-9]+(?:\\.[0-9]+)?")) })
            return null
        val values = parts.map { it.toDoubleOrNull() ?: return null }
        if (
            parts.size > 1 &&
                (values.drop(1).any { it >= 60 } || values.dropLast(1).any { it % 1.0 != 0.0 })
        )
            return null
        return values
            .fold(0.0) { total, v -> total * 60 + v }
            .takeIf { it.isFinite() && it in 0.0..86400.0 }
    }

    fun minimumReferenceDistance(protocol: TestProtocol): Double =
        if (protocol.guided!!.mode == BenchmarkMode.RUN_TIME)
            requireNotNull(protocol.guided!!.distanceM)
        else 1500.0

    data class Reference(val activity: String, val at: Long, val pace: Int)

    fun reference(protocol: TestProtocol, input: Input, now: Long): Reference? =
        input.activities
            .asSequence()
            .filter {
                it.sport == "run" && it.context == "normal" && now - it.at in 0 until 28L * 86400000
            }
            .filter { it.rpe?.let { r -> r in 1.0..6.0 } == true && it.carriedKg == null }
            .filter {
                it.sets.isEmpty()
            } // summaries have known continuous duration/distance; no mixed blocks
            .filter {
                referenceSeconds(it)?.let { d -> d in 720..86400 } == true &&
                    it.distanceM?.let { d ->
                        d >= minimumReferenceDistance(protocol) && d <= MAX_DISTANCE
                    } == true
            }
            .sortedWith(compareByDescending<Activity> { it.at }.thenBy { it.id })
            .map { Reference(it.id, it.at, (referenceSeconds(it)!! * 1000.0 / it.distanceM!!).roundToInt()) }
            .firstOrNull { it.pace in 120..900 }

    /** A test entry reference needs a completed admissible run; partial effort still remains
     * available to fatigue and volume engines. Legacy unspecified continuity keeps its old rule. */
    private fun referenceSeconds(activity: Activity): Long? {
        if (!ActivityFacts.isCompleted(activity) || !ActivityFacts.isTrainingInput(activity) ||
            activity.reviewState != ReviewState.VERIFIED || activity.conflicts.isNotEmpty() ||
            activity.effortContinuity == EffortContinuity.PAUSES_DECLARED) return null
        return ActiveDuration.admissibleSeconds(activity)
    }

    /**
     * Pourquoi [reference] est nulle. Null lorsque la référence est retenue.
     * Les filtres sont ceux de [reference] : une course qui ne les passe pas
     * n'est pas transformée en distance observée.
     */
    fun miss(protocol: TestProtocol, input: Input, now: Long): RunReferenceMiss? {
        if (reference(protocol, input, now) != null) return null
        val minimum = minimumReferenceDistance(protocol)
        val window = 28L * 86400000
        val rows = input.activities.mapNotNull { activity ->
            if (activity.sport != "run" || activity.context != "normal" || activity.carriedKg != null) return@mapNotNull null
            if (activity.rpe?.let { it in 1.0..6.0 } != true || activity.sets.isNotEmpty()) return@mapNotNull null
            val duration = referenceSeconds(activity) ?: return@mapNotNull null
            if (duration !in 720..86400) return@mapNotNull null
            val distance = activity.distanceM ?: return@mapNotNull null
            if (!distance.isFinite() || distance <= 0.0 || distance > MAX_DISTANCE) return@mapNotNull null
            val pace = (duration * 1000.0 / distance).roundToInt()
            RunRow(activity, distance, pace, now - activity.at)
        }
        fun newest(list: List<RunRow>) =
            list.sortedWith(compareByDescending<RunRow> { it.activity.at }.thenBy { it.activity.id }).firstOrNull()
        val stale = newest(rows.filter { it.age >= window && it.distance >= minimum && it.pace in 120..900 })
        val short = newest(rows.filter { it.age in 0 until window && it.distance < minimum && it.pace in 120..900 })
        val unusable = newest(rows.filter { it.age in 0 until window && it.pace !in 120..900 })
        val chosen = when {
            stale != null && (short == null || stale.activity.at >= short.activity.at) -> stale to RunReferenceKind.STALE
            short != null -> short to RunReferenceKind.SHORT
            unusable != null -> unusable to RunReferenceKind.UNUSABLE
            else -> null
        }
        return if (chosen == null) RunReferenceMiss(RunReferenceKind.ABSENT, minimum, window, null, null, null)
        else RunReferenceMiss(chosen.second, minimum, window, chosen.first.distance, chosen.first.activity.at, chosen.first.age)
    }

    private data class RunRow(val activity: Activity, val distance: Double, val pace: Int, val age: Long)

    fun valid(c: BenchmarkCourse): Boolean =
        c.surface in setOf("track", "road", "treadmill") &&
            c.targetPace in 120..960 &&
            c.easyPace in c.targetPace..1200 &&
            (c.weather?.length ?: 0) <= 300 &&
            c.elevationM?.let { it.isFinite() && it in 0.0..10000.0 } != false

    fun warmup(c: BenchmarkCourse): List<BenchmarkWarmup> {
        require(valid(c))
        fun run(
            id: String,
            label: String,
            seconds: Int? = null,
            distance: Double? = null,
            pace: Int = c.easyPace,
        ) =
            BenchmarkWarmup(
                id,
                "run",
                label,
                seconds = seconds,
                distanceM = distance,
                paceLow = pace,
                paceHigh = pace + 20,
            )
        val rows =
            mutableListOf(
                run(
                    "jog-1",
                    "Footing très facile · se mettre progressivement en mouvement",
                    300,
                    pace = c.easyPace + 30,
                ),
                run("jog-2", "Footing facile · respirer confortablement", 300),
                BenchmarkWarmup(
                    "ankles",
                    "ankle",
                    "Mobilité dynamique : avancer doucement le genou au-dessus du pied, talon posé · 10 de chaque côté",
                    reps = 20,
                ),
                BenchmarkWarmup(
                    "hips",
                    "hip90",
                    "Rotations de hanche assises et contrôlées · 10 alternances de chaque côté, sans forcer",
                    reps = 20,
                ),
                run(
                    "drill-knees",
                    "Gammes légères : 2 × 20 m de montées de genoux, contrôlées",
                    distance = 40.0,
                ),
                run(
                    "drill-heels",
                    "Gammes légères : 2 × 20 m de talons-fesses, sans forcer",
                    distance = 40.0,
                ),
                run(
                    "drill-strides",
                    "Gammes légères : 2 × 20 m de foulées bondissantes de faible amplitude",
                    distance = 40.0,
                ),
            )
        listOf(.75, .85, .95).forEachIndexed { index, speed ->
            rows +=
                run(
                    "stride-$index",
                    "Accélération progressive ${index + 1}/3 · ${ (speed * 100).toInt() } % de la vitesse repère",
                    20,
                    pace = ceil(c.targetPace / speed).toInt(),
                )
            rows +=
                BenchmarkWarmup(
                    "walk-$index",
                    "walk",
                    "Récupération en marchant · facile",
                    seconds = 60,
                )
        }
        return rows
    }

    fun score(run: BenchmarkRun, a: BenchmarkAction): TestResult {
        val p = requireNotNull(run.protocol.guided)
        val course = requireNotNull(run.conditions.course)
        val value = requireNotNull(a.value) { "Renseigne le résultat réellement relevé." }
        require(value.isFinite() && value in 0.0..86400.0) {
            "Résultat invalide : renseigne une valeur positive ou nulle."
        }
        val distance = if (p.mode == BenchmarkMode.RUN_DISTANCE) value else a.distanceM
        val seconds = if (p.mode == BenchmarkMode.RUN_TIME) value else a.seconds
        val maximum = if (p.mode == BenchmarkMode.RUN_DISTANCE) 20000.0 else MAX_DISTANCE
        require(distance?.let { it.isFinite() && it in 0.0..maximum } != false) {
            "Distance invalide : indique des mètres entre 0 et ${maximum.toInt()}."
        }
        require(seconds?.let { it.isFinite() && it in 0.0..86400.0 } != false) {
            "Durée invalide : indique des secondes entre 0 et 86 400."
        }
        require(a.reps60 == null)
        require(a.rpe?.let { it.isFinite() && it in 0.0..10.0 } != false) {
            "Le RPE doit être compris entre 0 et 10."
        }
        require(a.heartRate?.let { it in 30..260 } != false) {
            "La fréquence cardiaque doit être entre 30 et 260 bpm, ou rester vide."
        }
        require((a.note?.length ?: 0) <= 500) { "Limite les écarts à 500 caractères." }
        val warm =
            run.warmupFacts.size == run.warmup.size &&
                run.warmup.zip(run.warmupFacts).all { (s, f) ->
                    s.reps == f.reps &&
                        s.seconds == f.seconds &&
                        s.distanceM == f.distanceM &&
                        f.easy
                }
        val deviations = mutableListOf<String>()
        if (!warm) deviations += "Préparation modifiée ou incomplète."
        if (run.warmupElapsedMs?.let { it in 900000..1200000 } != true)
            deviations += "Les 15 à 20 minutes de préparation ne sont pas confirmées."
        if (!a.respected) deviations += "Critères d’exécution non confirmés."
        if (!course.measured) deviations += "Parcours ou distance non mesurés."
        if (!course.flat) deviations += "Parcours non déclaré plat."
        if (p.mode == BenchmarkMode.RUN_DISTANCE && course.surface == "treadmill")
            deviations += "Cooper sur tapis : catégorie libre distincte du protocole extérieur."
        if (run.interrupted) deviations += "Test interrompu."
        if (!run.clockReliable) deviations += "Chronométrage indisponible ou redémarrage."
        if (
            seconds == null ||
                seconds <= 0 ||
                run.elapsedMs == null ||
                seconds * 1000 > run.elapsedMs!! + 1500
        )
            deviations += "Durée effective non confirmée par le chronomètre."
        if (distance == null || distance <= 0)
            deviations += "Distance effective positive non confirmée."
        if (
            p.mode == BenchmarkMode.RUN_DISTANCE &&
                (seconds != 720.0 || (run.elapsedMs ?: 0) < 720000)
        )
            deviations += "Les 12 minutes continues ne sont pas confirmées."
        if (p.mode == BenchmarkMode.RUN_TIME && distance != p.distanceM)
            deviations +=
                if (p.distanceM == 5000.0) "Les 5 000 mètres ne sont pas confirmés."
                else "Les ${p.distanceM!!.toInt()} mètres ne sont pas confirmés."
        if (!a.note.isNullOrBlank()) deviations += "Écart déclaré : ${a.note}"
        return TestResult(
            run.id,
            run.protocol.id,
            value,
            requireNotNull(run.effortClock).wall,
            warm,
            a.respected,
            context = if (deviations.isEmpty()) "standardized" else "free",
            version = run.protocol.version,
            attempt = run.id,
            conditions = run.conditions,
            seconds = seconds,
            rpe = a.rpe,
            deviations = deviations,
            distanceM = distance,
            heartRate = a.heartRate,
            lowerIsBetter = p.mode == BenchmarkMode.RUN_TIME,
        )
    }

    fun activity(r: BenchmarkRun, zone: String): Activity {
        val p = requireNotNull(r.protocol.guided)
        val c = requireNotNull(r.conditions.course)
        val warm =
            r.warmup.zip(r.warmupFacts).mapNotNull { (s, f) ->
                s.exercise?.let { id ->
                    SetResult(
                        "${r.id}-${s.id}",
                        s.id,
                        id,
                        Block.WARMUP,
                        1,
                        f.at,
                        Load(LoadKind.BODYWEIGHT),
                        reps = f.reps,
                        seconds = f.seconds,
                        distanceM = f.distanceM,
                        context = "test",
                    )
                }
            }
        val score = r.result
        val work =
            score
                ?.takeIf {
                    it.value > 0 && ((it.seconds ?: 0.0) >= 1.0 || (it.distanceM ?: 0.0) > 0.0)
                }
                ?.let {
                    SetResult(
                        "${r.id}-score",
                        "score",
                        "run",
                        Block.MAIN,
                        1,
                        it.at,
                        Load(LoadKind.BODYWEIGHT),
                        seconds = it.seconds?.toInt()?.takeIf { v -> v > 0 },
                        distanceM = it.distanceM?.takeIf { v -> v > 0 },
                        rpe = it.rpe,
                        techniqueOk = it.respected,
                        context = "test",
                    )
                }
        val target =
            Step(
                "score",
                "run",
                Block.MAIN,
                1,
                seconds = if (p.mode == BenchmarkMode.RUN_DISTANCE) 720 else null,
                distanceM = p.distanceM,
                rest = 0,
                paceLow = c.targetPace,
                paceHigh = c.targetPace + 20,
                instruction = r.protocol.instruction,
                purpose = "Test de course interne",
                hard = true,
            )
        return Activity(
            r.id,
            "run",
            score?.at ?: r.created,
            zone,
            duration = score?.seconds?.toLong()?.takeIf { it > 0 },
            distanceM = score?.distanceM?.takeIf { it > 0 },
            rpe = score?.rpe,
            sources = listOf(Source(Origin.MANUAL, "test guidé", r.id, r.created)),
            sets = warm + listOfNotNull(work),
            planned = mapOf("run" to 1),
            targets = listOf(target),
            context = "test",
            notes =
                "${r.protocol.name} · ${score?.context ?: "arrêt sans score"}. Le score et la préparation sont conservés séparément.",
        )
    }
}

/** Cue markers are elapsed-time reminders; no score, repetition or distance is inferred. */
object BenchmarkCues {
    fun due(p: BenchmarkProtocol, previous: Long?, current: Long): Int? {
        if (previous == null || current < previous) return null
        val cap = p.capSeconds
        val markers =
            when {
                p.mode == BenchmarkMode.RUN_DISTANCE -> (60..720 step 60).toList()
                p.mode == BenchmarkMode.RUN_TIME -> (300..86400 step 300).toList()
                p.mode == BenchmarkMode.FIXED_REPS -> listOf(60, 120)
                cap != null -> listOf(cap)
                else -> emptyList()
            }
        return markers.lastOrNull {
            it * 1000L > previous && it * 1000L <= current && current - it * 1000L <= 1000
        }
    }
}
