package com.programmesport

/** Descriptive goal tracking only. Never creates a score, a session, a forecast or a completion. */
object RunningGoals {
    private val ids = listOf("cooper_720", "leger_20m", "run_5k", "run_10k", "run_15k", "run_21k", "run_30k", "run_42k")
    fun protocols(pack: Pack): List<TestProtocol> = ids.mapNotNull { id -> pack.tests.find { it.id == id && it.guided?.mode?.isRun == true } }
    fun unit(p: TestProtocol): String = when (p.guided!!.mode) {
        BenchmarkMode.RUN_TIME -> "s"
        BenchmarkMode.RUN_DISTANCE -> "m"
        BenchmarkMode.SHUTTLE -> "navettes"
        else -> error("Épreuve de course requise")
    }
    fun customDistance(goal: Goal): Double? = goal.metric.removePrefix("run_custom_").removeSuffix("_seconds")
        .takeIf { goal.metric.startsWith("run_custom_") && goal.metric.endsWith("_seconds") && goal.unit == "s" }
        ?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 100.0..200000.0 }
    fun customProtocol(pack: Pack, distance: Double): TestProtocol {
        require(distance.isFinite() && distance in 100.0..200000.0) { "Distance attendue entre 0,1 et 200 km." }
        val metres = java.math.BigDecimal.valueOf(distance).stripTrailingZeros().toPlainString()
        val km = java.math.BigDecimal.valueOf(distance / 1000).stripTrailingZeros().toPlainString().replace('.', ',')
        val base = protocols(pack).first { it.id == "run_5k" }
        return base.copy(id="custom-distance-$metres", name="Course libre · $km km", metric="run_custom_${metres}_seconds",
            guided=base.guided!!.copy(distanceM=distance))
    }
    /** "5:13/km". One implementation, shared by the roadmap, the assistant review and the
     *  goal drafts, so a pace is never formatted two different ways in the product. */
    fun paceLabel(secondsPerKm: Double): String {
        require(secondsPerKm.isFinite() && secondsPerKm > 0)
        val rounded = Math.round(secondsPerKm).toInt()
        return "${rounded / 60}:${(rounded % 60).toString().padStart(2, '0')}/km"
    }

    /** "1 h 45 min" / "48 min 30 s". */
    fun durationLabel(totalSeconds: Double): String {
        require(totalSeconds.isFinite() && totalSeconds > 0)
        val total = Math.round(totalSeconds).toInt()
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        val seconds = total % 60
        return when {
            hours > 0 && minutes > 0 -> "$hours h $minutes min"
            hours > 0 -> "$hours h"
            minutes > 0 && seconds > 0 -> "$minutes min $seconds s"
            minutes > 0 -> "$minutes min"
            else -> "$seconds s"
        }
    }

    /** The catalogue protocol for this exact distance, or a custom one. Single place where a
     *  distance becomes a metric, so a goal built here is always resolvable by [protocol]. */
    fun protocolForDistance(pack: Pack, distanceM: Double): TestProtocol =
        protocols(pack).find { it.guided?.mode == BenchmarkMode.RUN_TIME && it.guided?.distanceM == distanceM }
            ?: customProtocol(pack, distanceM)

    /**
     * Builds the canonical timed running [Goal] for a request.
     *
     * This is the piece the conversational layer was missing: it produces a goal whose
     * `metric`/`unit` [protocol] can resolve, which is what lets [AdaptiveRoadmapEngine] show a
     * real plan with a figured pace. Creating such a goal with `metric = "custom_progress"`
     * — as the assistant did until 0.33 — silently produced a goal with no reachable roadmap.
     */
    fun timedGoal(pack: Pack, request: RunningGoalRequest, now: Long, id: String, priority: Double = 1.0): Goal {
        val protocol = protocolForDistance(pack, request.distanceM)
        require(validTarget(protocol, request.targetSeconds)) { "Temps cible hors des valeurs acceptées pour cette distance." }
        val km = java.math.BigDecimal.valueOf(request.distanceM / 1000).stripTrailingZeros().toPlainString().replace('.', ',')
        return Goal(
            id = id,
            name = "Course · $km km" + (request.targetSeconds?.let { " en ${durationLabel(it)}" } ?: ""),
            quality = "run",
            metric = protocol.metric,
            target = request.targetSeconds,
            unit = "s",
            priority = priority,
            deadline = request.deadline,
            status = GoalStatus.ACTIVE,
            created = now,
            modified = now,
            lowerIsBetter = true,
        )
    }

    fun protocol(pack: Pack, goal: Goal): TestProtocol? = customDistance(goal)?.let { customProtocol(pack,it) } ?: protocols(pack).find {
        it.metric == goal.metric && goal.unit in when (unit(it)) {
            "s" -> setOf("s", "secondes")
            "m" -> setOf("m", "mètres")
            else -> setOf("navettes")
        }
    }
    fun validTarget(p: TestProtocol, value: Double?): Boolean = value == null || value.isFinite() && when (p.guided!!.mode) {
        BenchmarkMode.RUN_TIME -> value > 0 && value <= 86400
        BenchmarkMode.RUN_DISTANCE -> value > 0 && value <= RunningBenchmark.MAX_DISTANCE
        BenchmarkMode.SHUTTLE -> value % 1.0 == 0.0 && value in 1.0..ShuttleBenchmark.legs.size.toDouble()
        else -> false
    }
    fun target(p: TestProtocol, text: String, shuttle: String = ""): Double? {
        if (text.isBlank() && shuttle.isBlank()) return null
        val v = when (p.guided!!.mode) {
            BenchmarkMode.RUN_TIME -> requireNotNull(RunningBenchmark.parseTime(text)) { "Temps attendu : h:mm:ss, mm:ss ou secondes." }
            BenchmarkMode.RUN_DISTANCE -> requireNotNull(text.trim().replace(',', '.').toDoubleOrNull()) { "Distance attendue en mètres." }
            BenchmarkMode.SHUTTLE -> ShuttleBenchmark.result(
                requireNotNull(text.trim().toIntOrNull()) { "Indiquez un palier entier et sa navette." },
                requireNotNull(shuttle.trim().toIntOrNull()) { "Indiquez la dernière navette entièrement réussie dans ce palier." },
            ).total.toDouble()
            else -> error("Épreuve de course requise")
        }
        require(validTarget(p, v)) { "Cible hors des valeurs acceptées pour cette épreuve." }
        return v
    }
    fun eligible(p: TestProtocol, r: TestResult, now: Long): Boolean {
        if (p.id.startsWith("custom-distance-")) return false
        if (r.protocol != p.id || r.version != p.version || r.at !in 0..now ||
            r.attempt != r.id || !BenchmarkReducer.validResult(r) || r.context != "standardized" ||
            !r.warmupDone || !r.respected || r.deviations.isNotEmpty()) return false
        val c = r.conditions?.course ?: return false
        if (!c.measured || !c.flat) return false
        return when (p.guided!!.mode) {
            BenchmarkMode.RUN_TIME -> r.lowerIsBetter && r.value > 0 && r.seconds == r.value && r.distanceM == p.guided!!.distanceM
            BenchmarkMode.RUN_DISTANCE -> !r.lowerIsBetter && r.value > 0 && r.distanceM == r.value && r.seconds == p.guided!!.capSeconds?.toDouble()
            BenchmarkMode.SHUTTLE -> !r.lowerIsBetter && c.surface != "treadmill" && r.shuttle != null && r.audio == ShuttleBenchmark.VERSION &&
                r.conditions!!.audioVersion == ShuttleBenchmark.VERSION && r.conditions!!.sound && r.seconds?.let { it > 0 } == true
            else -> false
        }
    }
    data class Review(val latest: TestResult?, val best: TestResult?, val remaining: Double?, val comparableCount: Int)
    fun review(pack: Pack, goal: Goal, results: List<TestResult>, now: Long): Review {
        val p = protocol(pack, goal) ?: return Review(null, null, null, 0)
        val eligible = results.filter { eligible(p, it, now) }.distinctBy { it.id }
        val latest = eligible.maxWithOrNull(compareBy<TestResult> { it.at }.thenBy { it.id }) ?: return Review(null, null, null, 0)
        val comparison = BenchmarkReview.compare(eligible, latest.id, now)
        val remaining = goal.target?.takeIf { validTarget(p, it) }?.let {
            (if (latest.lowerIsBetter) latest.value - it else it - latest.value).coerceAtLeast(0.0)
        }
        return Review(latest, comparison.best, remaining, comparison.count)
    }
}
