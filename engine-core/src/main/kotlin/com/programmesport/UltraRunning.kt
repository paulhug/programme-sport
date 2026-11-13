package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

/** D41 inputs are voluntary declarations, not inferred fitness, fatigue or a second calendar. */
object UltraRunning {
    const val VERSION = "d41-ultra-v1"
    const val SCOPE = "energy.ultra_endurance:long_run_progression"
    const val METHOD = "method:ultra_long_run_v1"
    const val MAX_SECONDS = 4 * 3600
    const val WEEKLY_INCREMENT_SECONDS = 15 * 60
    const val LONG_MIN_SECONDS = 90 * 60
    const val BACK_TO_BACK_MIN_SECONDS = 3 * 3600
    const val BACK_TO_BACK_INTERVAL_DAYS = 21L
    private const val DAY = 86_400_000L

    data class Context(
        val cycleStart: LocalDate?,
        val fatigueWeek: LocalDate?,
        val strongFatiguePreviousWeek: Boolean?,
        val strongFatigueCurrentWeek: Boolean?,
        val raceDistanceM: Double?,
        val raceDurationHours: Double?,
    )
    enum class Stage { BASE, PROGRESSION, DELOAD, UNKNOWN }
    enum class Ceiling { ADAPTED, ACCOMPANIED, UNKNOWN }
    data class Report(val running: RunningProgramReport, val stage: Stage,
        val longestActual: Activity?, val context: Context?, val ceiling: Ceiling,
        val weekStart: LocalDate?, val weeklyLongRunCeilingSeconds: Long?,
        val weeklyTotalCeilingSeconds: Long?, val backToBack: Boolean,
        val notices: List<String>) {
        val writes: Boolean get() = false
    }

    val limitsFr = listOf(
        "Règle de prudence de Claude ; aucune dose individualisée scientifiquement validée pour l’ultra.",
        "Dénivelé, descente, nuit et portage se placent dans ces durées, sans les rallonger.",
        "Ce que le chemin ne prépare pas : nutrition en course, sommeil en course et gestion des barrières horaires.",
        "Je t’aide à construire la base et les sorties longues ; pour une course de cette taille, un entraîneur ou un club de trail est le bon complément.",
    )

    fun week(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun ceiling(context: Context?): Ceiling {
        if (context == null || context.raceDistanceM?.let { !it.isFinite() || it <= 0 } == true ||
            context.raceDurationHours?.let { !it.isFinite() || it <= 0 } == true) return Ceiling.UNKNOWN
        if (context.raceDistanceM?.let { it > 100_000 } == true || context.raceDurationHours?.let { it > 24 } == true)
            return Ceiling.ACCOMPANIED
        return if (context.raceDistanceM != null && context.raceDurationHours != null) Ceiling.ADAPTED else Ceiling.UNKNOWN
    }

    /** Existing Sport50 admission plus actual reviewed facts only. Intent never demonstrates a duration. */
    fun actualRuns(input: Input, now: Long): List<Pair<Activity, Long>> = input.activities
        .filter { it.sport == "run" && it.at in 0..now && ActivityFacts.isTrainingInput(it) &&
            it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() && it.context == "normal" }
        .groupBy { it.id }.values.filter { it.distinct().size == 1 }.map { it.first() }
        .mapNotNull { a -> ActiveDuration.admissibleSeconds(a)?.takeIf { it in 60..86_400 }?.let { a to it } }

    fun longest(input: Input, now: Long): Activity? = actualRuns(input, now)
        .filter { now - it.first.at < 42 * DAY }.maxWithOrNull(compareBy<Pair<Activity, Long>> { it.second }
            .thenBy { it.first.at }.thenBy { it.first.id })?.first

    /** D37 wraps a machine step ID without changing its original ultra role or dose.
     * Decode its closed marker format only; free notes and malformed/nested markers are not identities.
     */
    fun originalStepId(stepId: String): String =
        com.programmesport.chemin.c5.D37PracticeMarkers.read(stepId)?.originalStepId ?: stepId

    fun isUltraStep(stepId: String): Boolean = originalStepId(stepId).let {
        it.startsWith("ultra-j1-") || it.startsWith("ultra-j2-")
    }

    fun isSecondDayStep(stepId: String): Boolean = originalStepId(stepId).startsWith("ultra-j2-")

    fun longRunVolume(activity: Activity, seconds: Long): Boolean = seconds >= LONG_MIN_SECONDS ||
        activity.targets.any { isUltraStep(it.id) }

    /** A planned session's mobility, rests and walking do not establish supporting running volume. */
    fun plannedRunningSeconds(activity: Activity): Long? {
        if (!ActivityFacts.isIntent(activity) || activity.sport != "run") return null
        if (activity.targets.isEmpty()) return activity.duration?.takeIf { it in 60..86_400 }
        val running = activity.targets.filter { it.exercise == "run" }
        if (running.isEmpty() || running.any { it.seconds?.let { s -> s > 0 } != true || it.sets <= 0 }) return null
        return running.sumOf { it.seconds!!.toLong() * it.sets }.takeIf { it in 60..86_400 }
    }

    /** D43: only completed civil weeks count; intent and the current incomplete week are not a baseline. */
    fun bestPreviousWeeklySeconds(input: Input, now: Long, zone: ZoneId): Long? {
        val current = week(now, zone)
        return actualRuns(input, now).filter { week(it.first.at, zone) in current.minusWeeks(3)..current.minusWeeks(1) }
            .groupBy { week(it.first.at, zone) }.values.maxOfOrNull { runs -> runs.sumOf { it.second } }
            ?.takeIf { it > 0 }
    }

    fun contextIssues(context: Context?, now: Long, zone: ZoneId): List<String> {
        val w = week(now, zone)
        if (context == null) return listOf("Déclare le cycle et les deux semaines de fatigue ; aucun format ultra n’est supposé.")
        return buildList {
            if (context.cycleStart == null || context.cycleStart.dayOfWeek != DayOfWeek.MONDAY || context.cycleStart > w)
                add("Début du cycle hebdomadaire inconnu ou invalide.")
            if (context.fatigueWeek != w || context.strongFatigueCurrentWeek == null || context.strongFatiguePreviousWeek == null)
                add("Deux déclarations de fatigue datées des semaines concernées sont requises ; inconnu n’est pas faux.")
            if (ceiling(context) == Ceiling.UNKNOWN) add("Distance ou durée de l’épreuve insuffisamment déclarée pour établir le plafond de préparation.")
        }
    }

    /** Four-week cycle is D41's permitted 3–4 week choice: three building weeks then −30%. */
    fun stage(context: Context, now: Long, zone: ZoneId): Stage {
        if (contextIssues(context, now, zone).isNotEmpty()) return Stage.UNKNOWN
        return if (context.strongFatiguePreviousWeek == true && context.strongFatigueCurrentWeek == true ||
            ChronoUnit.WEEKS.between(context.cycleStart, week(now, zone)) % 4 == 3L) Stage.DELOAD else Stage.PROGRESSION
    }

    internal fun resize(base: Plan, seconds: Int, day: Int): Plan {
        val otherRunning = base.steps.filter { it.exercise == "run" && it.block != Block.MAIN }.sumOf { (it.seconds ?: 0) * it.sets }
        require(seconds > otherRunning)
        return base.copy(id = "ultra-running-j$day-${base.id}", name = "Sortie longue ultra · J$day", steps = base.steps.map { s ->
            if (s.exercise != "run") s else s.copy(seconds = if (s.block == Block.MAIN) seconds - otherRunning else s.seconds,
                hard = false, instruction = "Course facile ; ralentir si la conversation devient difficile. " +
                    "Les expositions de terrain restent incluses dans la durée totale.",
                purpose = "Prolonger l’endurance facile du moteur RunningPrograms, sans séance supplémentaire.")
        }, reasons = listOf("$seconds secondes de course au total, échauffement couru et retour au calme inclus.",
            "J2 n’existe qu’après un vrai J1 confirmé ; aucune séance prévue ne prouve le prérequis.") + limitsFr)
    }
}
