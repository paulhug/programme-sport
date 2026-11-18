package com.programmesport

import java.time.DayOfWeek
import java.time.Instant
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.min

internal data class QualityExposure(
    val amount: Double,
    val activityIds: List<String>,
    val firstAt: Long,
    val lastAt: Long,
) {
    /** Même contenu que [activityIds], pour un test d'appartenance en temps constant. */
    val activityIdSet: Set<String> = activityIds.toHashSet()
}

internal data class Prepared(
    val pack: Pack,
    val now: Long,
    val zone: DeclaredZone,
    val journal: SelfJournal,
    val activities: List<Activity>,
    val observations: List<Observation>,
    val tests: List<TestResult>,
    val duplicates: List<DuplicateRecord>,
    val withheldHealth: Int,
    val inventory: SelfInventory,
    val limits: List<String>,
    val trajectory: CoachTrajectory?,
    val exposure: Map<String, QualityExposure>,
    val entries: List<Entry>,
    val revisionByEntity: Map<String, String>,
)

internal object SelfCompute {
    private const val DAY = 86_400_000L

    private data class PacePoint(
        val at: Long,
        val id: String,
        val kind: String,
        val distance: Double,
        val pace: Double,
        val seconds: Double,
    )

    /**
     * Entrée passée à Coach.build et à AnatomicalLoad : activités déjà admises à [now],
     * notes retirées. Le rafraîchissement d'indice réutilise exactement cette entrée.
     */
    fun filteredInput(journal: SelfJournal, activities: List<Activity>): Input {
        val pain = journal.input.pain.map { it.copy(note = null, medicalAdvice = null, perceivedKind = null, trigger = null) }
        return journal.input.copy(activities = activities, pain = pain)
    }

    /**
     * [coach] faux : le débrief n'a pas besoin de Coach.build. La trajectoire reste absente
     * et COACH_UNAVAILABLE n'est pas ajouté, car le Coach n'a pas été demandé.
     */
    fun prepare(pack: Pack, journal: SelfJournal, now: Long, coach: Boolean = true): Prepared {
        val zone = declaredZone(journal.input.settings)
        val gate = HealthGate.gate(journal)
        val dedup = SelfDedup.keep(gate.activities.filter { it.at <= now })
        val future = gate.activities.count { it.at > now }
        val activities = dedup.kept.map { it.copy(notes = null) }.sortedBy { it.id }
        val tests = journal.tests.filter { it.at <= now }.map { it.copy(heartRate = null) }.sortedBy { it.id }
        val observations = gate.observations.filter { it.at <= now }.sortedBy { it.id }
        val limits = mutableListOf("NOT_A_CAUSE", "NO_FITNESS_SCORE")
        if (zone.fellBackToUtc) limits += "ZONE_DEFAUT_UTC"
        if (gate.withheldHealth > 0) limits += "HEALTH_NOT_READ"
        if (future > 0) limits += "FUTURE_EXCLUDED"
        val input = filteredInput(journal, activities)
        val trajectory = if (coach) runCatching { Coach.build(pack, input, tests, now, zone = zone.id) }.getOrNull() else null
        if (coach && trajectory == null) limits += "COACH_UNAVAILABLE"
        val exposure = expose(pack, activities, now)
        val inventory = inventory(activities, tests, observations, journal, gate.withheldHealth, future)
        return Prepared(
            pack, now, zone, journal, activities, observations, tests, dedup.duplicates, gate.withheldHealth,
            inventory, limits.distinct().sorted(), trajectory, exposure, journal.entries, revisionIndex(journal.entries),
        )
    }

    private fun Prepared.rev(entity: String): String? = revisionByEntity[entity]

    fun findings(prepared: Prepared): List<SelfFinding> = buildList {
        add(frequency(prepared))
        addAll(strength(prepared))
        addAll(running(prepared))
        addAll(goals(prepared))
        addAll(constraints(prepared))
        addAll(qualities(prepared))
        addAll(arbitrations(prepared))
        addAll(admittedHealth(prepared))
        preference(prepared)?.let { add(it) }
        addAll(sleep(prepared))
    }

    fun debrief(pack: Pack, journal: SelfJournal, now: Long, activityId: String): SelfReview {
        val prepared = prepare(pack, journal, now, coach = false)
        val zone = prepared.zone.id
        val duplicate = prepared.duplicates.find { activityId in it.droppedIds }
        val activity = prepared.activities.find { it.id == activityId }
        val finding = when {
            duplicate != null -> finding(
                "SESSION_DEBRIEF", "session:$activityId", now, now, zone.id, emptyList(),
                listOf(SourceRef("activity", duplicate.keptId, prepared.rev(duplicate.keptId), null)),
                emptySample(), listOf("DUPLICATE_OF"), EvidenceStatus.INSUFFISANT,
                "Cette fiche est un doublon de ${duplicate.keptId} (${duplicate.rule}). Elle n'est pas comptée une seconde fois.",
                "Deduplication",
            )
            activity == null -> finding(
                "SESSION_DEBRIEF", "session:$activityId", now, now, zone.id, emptyList(), emptyList(),
                emptySample(), listOf("SESSION_ABSENT"), EvidenceStatus.INSUFFISANT,
                "Aucune séance enregistrée ne porte cet identifiant dans le journal lisible.",
                "journal",
            )
            else -> sessionFinding(prepared, activity)
        }
        val extras = if (duplicate != null || activity == null) emptyList() else notable(prepared, activity).sortedBy { it.id }
        return SelfReview(
            "DEBRIEF", activity?.at ?: now, activity?.at ?: now,
            civilDate(activity?.at ?: now, zone), civilDate(activity?.at ?: now, zone), zone.id,
            listOf(finding) + extras, cautious = finding.sample.repetition == RepetitionLevel.ISOLATED || finding.status != EvidenceStatus.CONSTAT, refused = finding.status == EvidenceStatus.INSUFFISANT,
            whyFr = "Débrief à la demande de la séance enregistrée. $NOT_A_CAUSE",
        )
    }

    fun week(pack: Pack, journal: SelfJournal, now: Long): SelfReview {
        val prepared = prepare(pack, journal, now)
        val zone = prepared.zone.id
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val start = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = monday.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val inWeek = prepared.activities.filter { it.at in start until end && ActivityFacts.isObserved(it) }
        val families = inWeek.map { it.sport }.distinct().sorted()
        val stimulated = expose(prepared.pack, inWeek, now).keys.sorted()
        val engagements = engagementReadings(prepared, start, end)
        val values = mutableListOf(
            UsedValue("activities", inWeek.size.toDouble(), "count", null),
            UsedValue("qualities", stimulated.size.toDouble(), "count", null),
        )
        families.forEach { values += UsedValue("family", null, "sport", it) }
        stimulated.forEach { values += UsedValue("quality", null, "quality", it) }
        values += engagements
        val trends = findings(prepared).filter { supported(it) && it.sources.any { source -> source.at != null && source.at in start until end } }
        val limits = mutableListOf("WEEK_IS_NOT_A_PROGRESS")
        if (engagements.none { it.code == "engagement" }) limits += "ENGAGEMENTS_UNKNOWN"
        val finding = finding(
            "WEEK_REVIEW", "week:${monday}", start, end, zone.id, values,
            inWeek.map { SourceRef("activity", it.id, prepared.rev(it.id), it.at) },
            sample(inWeek.size, inWeek.size, if (inWeek.isEmpty()) CoverageLevel.ABSENT else CoverageLevel.COMPLETE, freshness(inWeek.maxOfOrNull { it.at }, now), ComparabilityLevel.MIXED, CoherenceLevel.UNKNOWN, if (inWeek.size >= SelfCriteria.HABIT_MIN_WEEKS) RepetitionLevel.REPEATED else SelfCriteria.repetition(inWeek.size)),
            limits, if (inWeek.isEmpty() && engagements.isEmpty()) EvidenceStatus.INSUFFISANT else EvidenceStatus.CONSTAT,
            "Semaine civile du $monday au ${monday.plusDays(7)}, fuseau ${zone.id}. ${inWeek.size} activités enregistrées. Qualités sollicitées par Engine.contribution : ${stimulated.ifEmpty { listOf("aucune") }.joinToString()}. Les engagements ne sont jugés que lorsqu'une occurrence et une activité sont toutes deux datées. $NOT_A_CAUSE",
            "SportPlanner",
        )
        return SelfReview(
            "WEEK", start, end, monday.toString(), monday.plusDays(7).toString(), zone.id,
            listOf(finding) + trends, cautious = trends.none { it.status == EvidenceStatus.CONSTAT }, refused = false,
            whyFr = "Revue de la semaine civile demandée. Pas une conclusion de progrès.",
        )
    }

    fun longReview(pack: Pack, journal: SelfJournal, now: Long, from: Long, until: Long, earlier: SelfJournal? = null): SelfReview {
        val zone = declaredZone(journal.input.settings).id
        if (from > until) {
            val finding = finding(
                "LONG_REVIEW", "long", from, until, zone.id, emptyList(), emptyList(), emptySample(),
                listOf("PERIOD_INVALID"), EvidenceStatus.INSUFFISANT,
                "La période demandée est illisible. Aucune conclusion.",
                "journal",
            )
            return SelfReview("LONG", from, until, civilDate(from, zone), civilDate(until, zone), zone.id, listOf(finding), true, true, finding.whyFr)
        }
        val report = SelfModel.read(pack, journal, now)
        val transitions = if (earlier == null) emptyList() else {
            SelfLife.chronicle(pack, listOf(earlier, journal), now).transitions.filter { it.kind != TransitionKind.UNCHANGED }
        }
        val transitionNote = if (transitions.isEmpty()) "" else " Transitions : " + transitions.groupBy { it.kind }.entries.sortedBy { it.key.name }.joinToString(", ") { "${it.key.name}:${it.value.size}" } + "."
        val supported = report.findings.filter { finding ->
            supported(finding) &&
                finding.sample.repetition in setOf(RepetitionLevel.REPEATED, RepetitionLevel.HABIT) &&
                finding.sources.any { it.at != null && it.at in from..until }
        }
        if (supported.isEmpty()) {
            val finding = finding(
                "LONG_REVIEW", "long:$from:$until", from, until, zone.id, emptyList(), emptyList(), emptySample(),
                listOf("REFUSAL_TO_CONCLUDE"), EvidenceStatus.INSUFFISANT,
                "Aucune tendance répétée et soutenue sur cette période. Refus de conclure.",
                "journal",
            )
            return SelfReview(
                "LONG", from, until, civilDate(from, zone), civilDate(until, zone), zone.id,
                listOf(finding), cautious = true, refused = true, whyFr = finding.whyFr + transitionNote,
                transitions = transitions,
            )
        }
        val cautious = supported.none { it.status == EvidenceStatus.CONSTAT }
        return SelfReview(
            "LONG", from, until, civilDate(from, zone), civilDate(until, zone), zone.id, supported, cautious, false,
            whyFr = (if (cautious) "Seules des tendances conditionnelles sont soutenues. Conclusion prudente. $NOT_A_CAUSE"
            else "Constats soutenus par des séries comparables répétées. $NOT_A_CAUSE") + transitionNote,
            transitions = transitions,
        )
    }

    private fun supported(finding: SelfFinding) =
        finding.status == EvidenceStatus.CONSTAT || finding.status == EvidenceStatus.TENDANCE_CONDITIONNELLE

    private fun frequency(prepared: Prepared): SelfFinding {
        val zone = prepared.zone.id
        val rows = prepared.activities.filter { ActivityFacts.isObserved(it) }.sortedBy { it.at }
        val from = rows.minOfOrNull { it.at } ?: readingStamp(prepared)
        val until = rows.maxOfOrNull { it.at } ?: readingStamp(prepared)
        val gaps = rows.zipWithNext().count { (a, b) -> b.at - a.at >= SelfCriteria.INTERRUPTION_GAP_DAYS * DAY }
        val weeksByFamily = rows.groupBy { it.sport }.mapValues { (_, items) ->
            items.map { Instant.ofEpochMilli(it.at).atZone(zone).let { date -> date.get(java.time.temporal.IsoFields.WEEK_BASED_YEAR) to date.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR) } }.distinct().size
        }
        val habit = weeksByFamily.any { it.value >= SelfCriteria.HABIT_MIN_WEEKS }
        val repetition = if (habit) RepetitionLevel.HABIT else SelfCriteria.repetition(rows.size)
        val values = mutableListOf(
            UsedValue("activities", rows.size.toDouble(), "count", null),
            UsedValue("interruptions", gaps.toDouble(), "count", null),
        )
        weeksByFamily.keys.sorted().forEach { values += UsedValue("family", weeksByFamily.getValue(it).toDouble(), "weeks", it) }
        val limits = mutableListOf("JOURNAL_SILENCE_IS_NOT_INACTIVITY", "NOT_A_CAUSE")
        if (!habit) limits += "NOT_A_HABIT"
        return finding(
            "FREQUENCY", "frequency:journal", from, until, zone.id, values,
            rows.map { SourceRef("activity", it.id, prepared.rev(it.id), it.at) },
            sample(rows.size, rows.size, if (rows.isEmpty()) CoverageLevel.ABSENT else CoverageLevel.COMPLETE, freshness(rows.maxOfOrNull { it.at }, prepared.now), ComparabilityLevel.MIXED, CoherenceLevel.COHERENT, repetition),
            limits,
            EvidenceStatus.CONSTAT,
            (if (rows.isEmpty()) "Aucune activité enregistrée. " else "Le journal contient ${rows.size} activités observées. ") +
                "Familles : ${weeksByFamily.keys.sorted().ifEmpty { listOf("aucune") }.joinToString()}. Interruptions d'au moins ${SelfCriteria.INTERRUPTION_GAP_DAYS} jours : $gaps. Une semaine sans enregistrement n'est pas une inactivité, et ce décompte n'est pas un jugement. ${if (repetition == RepetitionLevel.ISOLATED) "Une observation isolée ne prouve pas une habitude." else ""} $NOT_A_CAUSE",
            "journal",
        )
    }

    private fun strength(prepared: Prepared): List<SelfFinding> {
        data class Point(val at: Long, val activityId: String, val setId: String, val exercise: String, val kind: LoadKind, val reps: Int, val perSide: Boolean, val kg: Double?)
        val points = mutableListOf<Point>()
        var excludedTechnique = 0
        var excludedContext = 0
        prepared.activities.filter { ActivityFacts.setsAreFacts(it) }.sortedBy { it.id }.forEach { activity ->
            activity.sets.filter { it.block == Block.MAIN && it.at <= prepared.now }.forEach { set ->
                if (set.context != "normal") {
                    excludedContext += 1
                    return@forEach
                }
                if (set.techniqueOk != true) {
                    excludedTechnique += 1
                    return@forEach
                }
                if (set.load.kind in setOf(LoadKind.BAND, LoadKind.EQUIPMENT_UNKNOWN, LoadKind.ADDED_UNKNOWN_TARE)) return@forEach
                val reps = set.reps ?: return@forEach
                val kg = if (set.load.kind == LoadKind.BODYWEIGHT) null else set.load.kg ?: return@forEach
                points += Point(set.at, activity.id, set.id, set.exercise, set.load.kind, reps, set.perSide, kg)
            }
        }
        val kindsByExercise = points.groupBy { it.exercise }.mapValues { it.value.map { point -> point.kind }.toSet() }
        return points.groupBy { "${it.exercise}|${it.kind}|${it.reps}|${it.perSide}" }.map { (_, group) ->
            val ordered = group.sortedWith(compareBy({ it.at }, { it.setId }))
            val head = ordered.first()
            val numeric = ordered.map { it.kg ?: it.reps.toDouble() }
            val unit = if (head.kg == null) "repetitions" else "kg"
            val series = seriesOf(ordered.map { it.setId to (it.kg ?: it.reps.toDouble()) to it.at }, "load", unit, prepared)
            val coherent = monotonic(numeric)
            val comparable = if (series?.summary == null) 0 else ordered.size
            val comparability = ComparabilityLevel.SAME_PROTOCOL
            val fresh = freshness(ordered.last().at, prepared.now)
            val span = spanDays(ordered.first().at, ordered.last().at)
            val status = SelfCriteria.judge(comparable, span, fresh == FreshnessLevel.FRESH, coherent, comparability, series?.summary == null)
            val limits = mutableListOf("NOT_A_CAUSE", "E1RM_NOT_PUBLISHED")
            if (!coherent) limits += "CONTRADICTORY_SERIES"
            if (kindsByExercise[head.exercise].orEmpty().size > 1) limits += "LOAD_KINDS_DISTINCT"
            if (excludedTechnique > 0) limits += "TECHNIQUE_UNKNOWN"
            if (excludedContext > 0) limits += "CONTEXT_NOT_STANDARD"
            if (head.kind == LoadKind.MACHINE) limits += "MACHINE_KG_NOT_FREE_WEIGHT"
            val name = prepared.pack.exercises.find { it.id == head.exercise }?.fr ?: head.exercise
            val first = series?.summary?.first
            val last = series?.summary?.last
            val values = listOf(
                UsedValue("first", first, unit, ordered.first().setId),
                UsedValue("last", last, unit, ordered.last().setId),
                UsedValue("count", comparable.toDouble(), "count", null),
            )
            finding(
                "STRENGTH_SERIES",
                "exercise:${head.exercise}|load:${head.kind}|reps:${head.reps}|side:${head.perSide}",
                ordered.first().at, ordered.last().at, prepared.zone.id.id, values,
                ordered.map { SourceRef("set", it.setId, prepared.rev(it.activityId), it.at) } +
                    ordered.map { SourceRef("activity", it.activityId, prepared.rev(it.activityId), it.at) }.distinctBy { it.id },
                sample(ordered.size, comparable, CoverageLevel.COMPLETE, fresh, comparability, if (coherent) CoherenceLevel.COHERENT else CoherenceLevel.CONTRADICTORY),
                limits, status,
                "$name, charge ${head.kind}, ${head.reps} répétitions${if (head.perSide) ", par côté" else ""}. " +
                    (if (first != null && last != null) "Les valeurs comparables passent de ${canonicalNumber(first)} à ${canonicalNumber(last)} $unit sur $comparable séries." else "Série non résumée.") +
                    " Une machine et un poids libre ne sont pas les mêmes kilos. $NOT_A_CAUSE" +
                    (if (status == EvidenceStatus.HYPOTHESE && comparable <= 1) " Une observation isolée ne prouve pas une habitude." else ""),
                "ObservationAnalytics",
            )
        }
    }

    private fun running(prepared: Prepared): List<SelfFinding> {
        val out = mutableListOf<SelfFinding>()
        val easy = mutableListOf<PacePoint>()
        val recovery = mutableListOf<String>()
        prepared.activities.filter { it.sport == "run" && ActivityFacts.isObserved(it) }.sortedBy { it.id }.forEach { activity ->
            when (activity.context) {
                "recovery", "recup", "recuperation" -> recovery += activity.id
                "normal" -> {
                    val pace = paceOf(activity.distanceM, activity.duration)
                    val distance = activity.distanceM
                    if (pace != null && distance != null) easy += PacePoint(activity.at, activity.id, "activity", distance, pace, activity.duration!!.toDouble())
                }
            }
        }
        if (recovery.isNotEmpty()) {
            val recoveryAt = prepared.activities.filter { it.id in recovery }.map { it.at }
            out += finding(
                "RUN_EXCLUDED", "run:recovery", recoveryAt.minOrNull() ?: readingStamp(prepared), recoveryAt.maxOrNull() ?: readingStamp(prepared), prepared.zone.id.id,
                listOf(UsedValue("activities", recovery.size.toDouble(), "count", null)),
                recovery.map { SourceRef("activity", it, prepared.rev(it), null) },
                emptySample(), listOf("RECOVERY_NOT_A_TEST", "NOT_A_CAUSE"), EvidenceStatus.INSUFFISANT,
                "Des sorties de récupération sont enregistrées. Elles ne sont pas traitées comme un test.",
                "journal",
            )
        }
        cluster(easy).forEach { group ->
            val ordered = group.sortedBy { it.at }
            val series = seriesOf(ordered.map { (it.id to it.pace) to it.at }, "pace", "s/km", prepared)
            val numeric = ordered.map { it.pace }
            val coherent = monotonic(numeric)
            val fresh = freshness(ordered.last().at, prepared.now)
            val status = SelfCriteria.judge(ordered.size, spanDays(ordered.first().at, ordered.last().at), fresh == FreshnessLevel.FRESH, coherent, ComparabilityLevel.MIXED, series?.summary == null)
            out += paceFinding(prepared, "run:outing:${bucket(ordered.first().distance)}", ordered, series, status, listOf("TERRAIN_UNKNOWN", "SLOPE_UNKNOWN", "RECOVERY_NOT_A_TEST"), ComparabilityLevel.MIXED, coherent, "Sorties de course à distance compatible. La pente, le terrain et les conditions non renseignées limitent la comparaison. Une sortie n'est pas un test.")
        }
        val tests = prepared.tests.filterNot { PersonalBenchmarkRecords.excludes(it.protocol) }.groupBy { it.protocol }
        tests.forEach { (protocol, rows) ->
            val known = prepared.pack.tests.find { it.id == protocol }
            val good = mutableListOf<PacePoint>()
            val unmet = mutableListOf<String>()
            rows.sortedBy { it.id }.forEach { test ->
                val distance = test.distanceM ?: known?.guided?.distanceM
                val seconds = test.seconds ?: if (known?.unit == "secondes") test.value else null
                val pace = if (distance != null && seconds != null) paceOf(distance, seconds.toLong()) else null
                val course = test.conditions?.course
                val admitted = test.respected && test.warmupDone && course?.flat == true && course.measured && pace != null && distance != null
                if (admitted && distance != null && pace != null && seconds != null) good += PacePoint(test.at, test.id, "test", distance, pace, seconds)
                else unmet += test.id
            }
            if (unmet.isNotEmpty()) {
                val unmetAt = rows.filter { it.id in unmet }.map { it.at }
                out += finding(
                    "RUN_TEST", "run:test:$protocol:unmet", unmetAt.minOrNull() ?: readingStamp(prepared), unmetAt.maxOrNull() ?: readingStamp(prepared), prepared.zone.id.id,
                    listOf(UsedValue("count", unmet.size.toDouble(), "count", null)),
                    unmet.map { SourceRef("test", it, prepared.rev(it), null) },
                    emptySample(), listOf("TEST_CONDITIONS_UNMET", "PROTOCOL_${known?.id ?: "UNKNOWN"}"), EvidenceStatus.INSUFFISANT,
                    "Des résultats du protocole ${known?.name ?: protocol} ne respectent pas les conditions de comparaison. Ils ne sont pas mêlés aux tests admis.",
                    "journal",
                )
            }
            if (good.isNotEmpty()) {
                val ordered = good.sortedBy { it.at }
                val series = seriesOf(ordered.map { (it.id to it.pace) to it.at }, "pace", "s/km", prepared)
                val coherent = monotonic(ordered.map { it.pace })
                val fresh = freshness(ordered.last().at, prepared.now)
                val comparability = ComparabilityLevel.SAME_PROTOCOL
                val status = SelfCriteria.judge(ordered.size, spanDays(ordered.first().at, ordered.last().at), fresh == FreshnessLevel.FRESH, coherent, comparability, series?.summary == null)
                out += paceFinding(prepared, "run:test:$protocol", ordered, series, status, listOf("NOT_A_PROMISE"), comparability, coherent, "Tests ${known?.name ?: protocol} admis : échauffement fait, conditions respectées, parcours plat et mesuré. Les temps passent d'une mesure à l'autre. Ce n'est pas une promesse.")
            }
        }
        return out
    }

    private fun goals(prepared: Prepared): List<SelfFinding> {
        val trajectory = prepared.trajectory
        return prepared.journal.input.goals.sortedBy { it.id }.map { goal ->
            val exposed = if (goal.quality == null) emptySet() else prepared.exposure[goal.quality]?.activityIdSet.orEmpty()
            val linked = prepared.activities.filter { activity ->
                val targeted = goal.exerciseTarget?.exercise?.let { exercise -> activity.sets.any { it.exercise == exercise } } == true
                val quality = activity.id in exposed
                val sport = goal.quality != null && activity.sport == goal.quality
                targeted || quality || sport
            }
            val phase = trajectory?.periodization?.find { it.goal.id == goal.id }
            val coverage = trajectory?.coverage?.find { it.goal.id == goal.id }
            val tests = prepared.tests.filter { it.protocol == goal.metric || prepared.pack.tests.find { protocol -> protocol.id == it.protocol }?.metric == goal.metric }
            val comparable = tests.size
            val coherent = tests.size < 2 || monotonic(tests.sortedBy { it.at }.map { it.value })
            val fresh = freshness(tests.maxOfOrNull { it.at } ?: linked.maxOfOrNull { it.at }, prepared.now)
            val from = (linked.map { it.at } + tests.map { it.at } + listOf(goal.created)).minOrNull() ?: readingStamp(prepared)
            val until = (linked.map { it.at } + tests.map { it.at } + listOf(goal.modified)).filter { it <= prepared.now }.maxOrNull() ?: readingStamp(prepared)
            val comparability = if (tests.size >= 2 && tests.map { it.protocol }.distinct().size == 1) ComparabilityLevel.SAME_PROTOCOL else ComparabilityLevel.MIXED
            val status = if (linked.isEmpty() && tests.isEmpty()) EvidenceStatus.INSUFFISANT
            else SelfCriteria.judge(max(linked.size, comparable), spanDays(from, until), fresh == FreshnessLevel.FRESH, coherent, if (tests.size >= SelfCriteria.CONSTAT_MIN_COMPARABLE) comparability else ComparabilityLevel.MIXED, false)
            val limits = mutableListOf("NOT_A_PROMISE", "NOT_A_CAUSE")
            if (linked.size < SelfCriteria.TREND_MIN_COMPARABLE) limits += "LITTLE_EXPOSURE"
            if (goal.baseline != null) limits += "BASELINE_DECLARED"
            val values = mutableListOf(
                UsedValue("activities", linked.size.toDouble(), "count", null),
                UsedValue("tests", tests.size.toDouble(), "count", null),
            )
            phase?.let {
                values += UsedValue("phase", null, "phase", it.phase.name)
                it.daysToDeadline?.let { days -> values += UsedValue("days", days.toDouble(), "days", goal.id) }
            }
            coverage?.let { values += UsedValue("coverage", null, "coverage", it.status) }
            goal.baseline?.let { values += UsedValue("baseline_declared", it, goal.unit, goal.id) }
            goal.deadline?.let { values += UsedValue("deadline", null, "instant", it.toString()) }
            tests.sortedBy { it.at }.forEach { values += UsedValue("test", it.value, prepared.pack.tests.find { protocol -> protocol.id == it.protocol }?.unit ?: goal.unit, it.id) }
            finding(
                "GOAL_LINK", "goal:${goal.id}", from, until, prepared.zone.id.id, values,
                linked.map { SourceRef("activity", it.id, prepared.rev(it.id), it.at) } +
                    tests.map { SourceRef("test", it.id, prepared.rev(it.id), it.at) } +
                    listOf(SourceRef("goal", goal.id, prepared.rev(goal.id), goal.modified)),
                sample(linked.size + tests.size, max(linked.size, tests.size), if (linked.isEmpty()) CoverageLevel.ABSENT else CoverageLevel.PARTIAL, fresh, comparability, if (coherent) CoherenceLevel.COHERENT else CoherenceLevel.CONTRADICTORY),
                limits, status,
                "Objectif ${goal.name}. Activités reliées : ${linked.size}. Phase ${phase?.phase?.name ?: "absente"}, couverture « ${coverage?.status ?: "absente"} ». Aucune promesse de progrès. $NOT_A_CAUSE",
                "Coach.build",
            )
        }
    }

    internal fun constraints(prepared: Prepared): List<SelfFinding> =
        prepared.journal.input.pain.filter { it.at <= prepared.now }.sortedBy { it.id }.map { pain ->
            val until = pain.until
            val limits = mutableListOf("NOT_A_DIAGNOSIS", "DECLARED_RESTRICTION_ONLY")
            if (pain.status == "resolved" || (until != null && until <= prepared.now)) limits += "PERIOD_ENDED"
            finding(
                "CONSTRAINT_DECLARED", "constraint:${pain.id}", pain.at, until ?: readingStamp(prepared), prepared.zone.id.id,
                pain.rules.sorted().map { UsedValue("rule", null, "rule", it) } + listOf(UsedValue("open_ended", if (until == null) 1.0 else 0.0, "flag", pain.id)),
                listOf(SourceRef("pain", pain.id, prepared.rev(pain.id), pain.at)),
                sample(1, 1, CoverageLevel.COMPLETE, freshness(pain.at, prepared.now), ComparabilityLevel.SAME_PROTOCOL, CoherenceLevel.COHERENT, RepetitionLevel.ISOLATED),
                limits, EvidenceStatus.CONSTAT,
                "Restriction déclarée pour ${pain.zone} / ${pain.side}, règles ${pain.rules.sorted().joinToString().ifEmpty { "aucune" }}. " +
                    "Validité : ${civilDate(pain.at, prepared.zone.id)} → ${until?.let { civilDate(it, prepared.zone.id) } ?: "sans fin déclarée"}. Aucun diagnostic de fatigue, de blessure ou de récupération.",
                "journal",
            )
        }

    private fun qualities(prepared: Prepared): List<SelfFinding> {
        val needs = prepared.trajectory?.let { CoachInsights.needs(prepared.pack, prepared.journal.input.copy(activities = prepared.activities), it, prepared.now) }.orEmpty()
        val byId = prepared.activities.associateBy { it.id }
        return prepared.pack.qualities.sortedBy { it.id }.mapNotNull { quality ->
            val exposure = prepared.exposure[quality.id]
            val need = needs.find { it.quality.id == quality.id }
            val count = exposure?.activityIds?.size ?: 0
            if (count == 0 && need?.goalNames.isNullOrEmpty()) return@mapNotNull null
            val from = exposure?.firstAt ?: readingStamp(prepared)
            val until = exposure?.lastAt ?: readingStamp(prepared)
            val fresh = freshness(exposure?.lastAt, prepared.now)
            val status = when {
                count == 0 -> EvidenceStatus.INSUFFISANT
                count == 1 -> EvidenceStatus.HYPOTHESE
                count < SelfCriteria.CONSTAT_MIN_COMPARABLE -> EvidenceStatus.TENDANCE_CONDITIONNELLE
                fresh == FreshnessLevel.FRESH && spanDays(from, until) >= SelfCriteria.CONSTAT_MIN_SPAN_DAYS -> EvidenceStatus.CONSTAT
                else -> EvidenceStatus.TENDANCE_CONDITIONNELLE
            }
            val acts = exposure?.activityIds.orEmpty().mapNotNull { byId[it] }
            val limits = mutableListOf("ENGINE_STIMULUS_NOT_PHYSIOLOGY", "NOT_A_CAUSE")
            if (count < SelfCriteria.TREND_MIN_COMPARABLE) limits += "LITTLE_EXPOSURE"
            if (need?.status == "Récupération prioritaire selon le modèle") limits += "MODEL_BLOCK_NOT_QUOTED"
            if (acts.map { it.sport }.distinct().size > 1 || acts.flatMap { it.sets.map { set -> set.exercise } }.distinct().size > 1) limits += "SHARED_QUALITY"
            finding(
                "QUALITY_EXPOSURE", "quality:${quality.id}", from, until, prepared.zone.id.id,
                listOf(UsedValue("activities", count.toDouble(), "count", null), UsedValue("coach_need", null, "status", need?.status)),
                exposure?.activityIds.orEmpty().map { SourceRef("activity", it, prepared.rev(it), byId[it]?.at) },
                sample(count, count, if (count == 0) CoverageLevel.ABSENT else CoverageLevel.PARTIAL, fresh, ComparabilityLevel.MIXED, CoherenceLevel.UNKNOWN, if (count >= SelfCriteria.HABIT_MIN_WEEKS) RepetitionLevel.HABIT else SelfCriteria.repetition(count)),
                limits, status,
                "Qualité ${quality.name} : $count activités du journal contribuent selon Engine.contribution. " +
                    (need?.let { "Le Coach la situe : « ${if (it.status == "Récupération prioritaire selon le modèle") "blocage de modèle non repris comme diagnostic" else it.status} »." } ?: "") +
                    " Ce n'est pas une mesure physiologique. $NOT_A_CAUSE",
                "Engine.contribution",
            )
        }
    }

    private fun admittedHealth(prepared: Prepared): List<SelfFinding> =
        prepared.observations.filter { HealthGate.isHealth(it.source) }.sortedBy { it.id }.map { observation ->
            finding(
                "HEALTH_OBSERVATION", "observation:${observation.id}", observation.at, observation.at, prepared.zone.id.id,
                listOf(UsedValue(observation.metric, observation.value, observation.unit, observation.id)),
                listOf(SourceRef("observation", observation.id, prepared.rev(observation.id), observation.at)),
                sample(1, 1, CoverageLevel.COMPLETE, freshness(observation.at, prepared.now), ComparabilityLevel.NOT_COMPARABLE, CoherenceLevel.UNKNOWN, RepetitionLevel.ISOLATED),
                listOf("NOT_A_HABIT", "NOT_A_DIAGNOSIS", "WINDOW_ADMITTED"), EvidenceStatus.HYPOTHESE,
                "Mesure ${observation.metric} admise dans la fenêtre de consentement : ${canonicalNumber(observation.value)} ${observation.unit}. Une mesure isolée n'est pas une tendance et n'est pas un diagnostic.",
                "journal",
            )
        }

    private fun arbitrations(prepared: Prepared): List<SelfFinding> =
        prepared.trajectory?.arbitrations.orEmpty().map { item ->
            val marks = listOf(item.first.created, item.first.modified, item.second.created, item.second.modified)
            finding(
                "GOAL_ARBITRATION", "arbitration:${item.first.id}|${item.second.id}", marks.min(), marks.max(), prepared.zone.id.id,
                listOf(UsedValue("kind", null, "arbitration", item.kind.name), UsedValue("leader", null, "goal", item.leadingGoalId)),
                listOf(SourceRef("goal", item.first.id, prepared.rev(item.first.id), item.first.modified), SourceRef("goal", item.second.id, prepared.rev(item.second.id), item.second.modified)),
                sample(2, 2, CoverageLevel.COMPLETE, FreshnessLevel.FRESH, ComparabilityLevel.MIXED, CoherenceLevel.COHERENT, RepetitionLevel.REPEATED),
                listOf("NOT_A_PROMISE", "NOT_A_CAUSE"), EvidenceStatus.CONSTAT,
                "${item.label}. ${item.explanation}",
                "CoachPeriodization",
            )
        }

    private fun preference(prepared: Prepared): SelfFinding? {
        val settings = prepared.journal.input.settings
        if (settings.coachPreferredPlan == null && settings.coachPreferredQuality == null) return null
        val at = settings.coachPreferenceAt ?: readingStamp(prepared)
        val values = mutableListOf<UsedValue>()
        settings.coachPreferredQuality?.let { values += UsedValue("quality", null, "quality", it) }
        settings.coachPreferredPlan?.let { values += UsedValue("plan", null, "plan", it) }
        values += UsedValue("observed_habit", null, "flag", "false")
        return finding(
            "PREFERENCE_DECLARED", "preference:declared", at, at, prepared.zone.id.id, values,
            listOf(SourceRef("settings", "coach-preference", null, settings.coachPreferenceAt)),
            sample(1, 1, CoverageLevel.COMPLETE, FreshnessLevel.FRESH, ComparabilityLevel.NOT_COMPARABLE, CoherenceLevel.COHERENT, RepetitionLevel.ISOLATED),
            listOf("NOT_A_HABIT", "PREFERENCE_NOT_INFERRED"), EvidenceStatus.CONSTAT,
            "Préférence explicitement choisie. Une habitude observée ne devient pas une préférence durable et n'est pas écrite dans les réglages.",
            "settings",
        )
    }

    private fun sleep(prepared: Prepared): List<SelfFinding> =
        prepared.observations.filter { isSleepOrRecovery(it.metric) }.sortedBy { it.id }.map { observation ->
            finding(
                "SLEEP_RECORDED", "sleep:${observation.id}", observation.at, observation.at, prepared.zone.id.id,
                listOf(UsedValue(observation.metric, observation.value, observation.unit, observation.id)),
                listOf(SourceRef("observation", observation.id, prepared.rev(observation.id), observation.at)),
                sample(1, 1, CoverageLevel.COMPLETE, freshness(observation.at, prepared.now), ComparabilityLevel.NOT_COMPARABLE, CoherenceLevel.UNKNOWN, RepetitionLevel.ISOLATED),
                listOf("NOT_A_RECOVERY_DIAGNOSIS", "NOT_A_HABIT", "WINDOW_ADMITTED"), EvidenceStatus.HYPOTHESE,
                "Sommeil ou récupération enregistré dans la fenêtre autorisée : ${canonicalNumber(observation.value)} ${observation.unit}. Ceci n'est pas un diagnostic de récupération.",
                "journal",
            )
        }

    private fun isSleepOrRecovery(metric: String): Boolean =
        metric.lowercase() in setOf("sleep", "sleep_hours", "sleep_minutes", "recovery", "recovery_hours", "sommeil")

    private fun notable(prepared: Prepared, activity: Activity): List<SelfFinding> {
        val out = mutableListOf<SelfFinding>()
        val previous = previousComparable(prepared, activity)
        if (previous != null) {
            val delta = loadDelta(activity, previous)
            val values = mutableListOf(UsedValue("previous_activity", null, "activity", previous.id))
            if (delta != null) values += UsedValue("delta_kg", delta, "kg", previous.id)
            out += finding(
                "SESSION_DELTA", "session:${activity.id}:delta", activity.at, activity.at, prepared.zone.id.id, values,
                listOf(SourceRef("activity", activity.id, prepared.rev(activity.id), activity.at), SourceRef("activity", previous.id, prepared.rev(previous.id), previous.at)),
                sample(2, 2, CoverageLevel.PARTIAL, freshness(activity.at, prepared.now), ComparabilityLevel.MIXED, CoherenceLevel.UNKNOWN, RepetitionLevel.REPEATED),
                listOf("NOT_A_GLOBAL_PROGRESS", "NOT_A_CAUSE"), EvidenceStatus.HYPOTHESE,
                "Écart entre deux séances, pas une progression globale. Séance antérieure : ${previous.id}. $NOT_A_CAUSE",
                "journal",
            )
        }
        val exerciseKeys = activity.sets.map { it.exercise }.toSet()
        val mine = activity.sets.map { it.load.kind }.toSet()
        val earlierKinds = prepared.activities
            .filter { it.id != activity.id && it.at < activity.at }
            .flatMap { it.sets }
            .filter { it.exercise in exerciseKeys }
            .map { it.load.kind }
            .toSet()
        if (mine.isNotEmpty() && (earlierKinds - mine).isNotEmpty()) {
            out += finding(
                "SESSION_NOT_COMPARABLE", "session:${activity.id}:load-kind", activity.at, activity.at, prepared.zone.id.id,
                earlierKinds.map { UsedValue("earlier_kind", null, "load", it.name) } + mine.map { UsedValue("kind", null, "load", it.name) },
                listOf(SourceRef("activity", activity.id, prepared.rev(activity.id), activity.at)),
                emptySample(), listOf("LOAD_KINDS_DISTINCT", "NOT_COMPARABLE"), EvidenceStatus.INSUFFISANT,
                "Un enregistrement antérieur du même exercice n'utilise pas le même type de charge. Le résultat n'est pas comparable.",
                "journal",
            )
        }
        val earlier = prepared.activities.filter { it.id != activity.id && it.at < activity.at && ActivityFacts.isObserved(it) }
        if (earlier.isNotEmpty()) {
            val stimulated = prepared.exposure.filter { activity.id in it.value.activityIdSet }.keys
            val earlierIds = earlier.map { it.id }.toSet()
            val first = stimulated.filter { quality ->
                prepared.exposure[quality]?.activityIds.orEmpty().none { it in earlierIds }
            }.sorted()
            first.forEach { quality ->
                out += finding(
                    "QUALITY_FIRST", "quality:$quality:first:${activity.id}", activity.at, activity.at, prepared.zone.id.id,
                    listOf(UsedValue("quality", null, "quality", quality)),
                    listOf(SourceRef("activity", activity.id, prepared.rev(activity.id), activity.at)),
                    sample(1, 1, CoverageLevel.PARTIAL, freshness(activity.at, prepared.now), ComparabilityLevel.NOT_COMPARABLE, CoherenceLevel.UNKNOWN, RepetitionLevel.ISOLATED),
                    listOf("NEW_EXPOSURE", "NOT_A_HABIT", "NOT_A_CAUSE"), EvidenceStatus.HYPOTHESE,
                    "Première exposition enregistrée à la qualité $quality. Une séance ne prouve pas une progression globale. $NOT_A_CAUSE",
                    "Engine.contribution",
                )
            }
        }
        val goals = prepared.journal.input.goals.filter { goal ->
            (goal.quality != null && activity.id in prepared.exposure[goal.quality]?.activityIdSet.orEmpty()) || activity.sport == goal.quality
        }
        if (goals.isNotEmpty()) {
            out += finding(
                "SESSION_GOAL", "session:${activity.id}:goals", activity.at, activity.at, prepared.zone.id.id,
                goals.map { UsedValue("goal", null, "goal", it.id) },
                listOf(SourceRef("activity", activity.id, prepared.rev(activity.id), activity.at)) + goals.map { SourceRef("goal", it.id, prepared.rev(it.id), it.modified) },
                sample(goals.size, goals.size, CoverageLevel.PARTIAL, freshness(activity.at, prepared.now), ComparabilityLevel.MIXED, CoherenceLevel.UNKNOWN, RepetitionLevel.ISOLATED),
                listOf("NOT_A_PROMISE", "NOT_A_CAUSE"), EvidenceStatus.HYPOTHESE,
                "Objectifs concernés : ${goals.map { it.id }.sorted().joinToString()}. Aucune promesse.",
                "Coach.build",
            )
        }
        if (activity.planned.isNotEmpty()) {
            val done = activity.sets.groupingBy { it.exercise }.eachCount()
            val gaps = activity.planned.keys.sorted().filter { (done[it] ?: 0) == 0 }
            if (gaps.isNotEmpty()) {
                val names=gaps.take(3).map {id->prepared.pack.exercises.find {it.id==id}?.fr ?: "exercice non précisé"}
                out += finding(
                    "SESSION_PLAN_GAP", "session:${activity.id}:plan", activity.at, activity.at, prepared.zone.id.id,
                    gaps.map { key ->
                        UsedValue("planned", activity.planned[key]?.toDouble(), "prescribed", key)
                    } + gaps.map { key -> UsedValue("done_sets", (done[key] ?: 0).toDouble(), "count", key) },
                    listOf(SourceRef("activity", activity.id, prepared.rev(activity.id), activity.at)),
                    emptySample(), listOf("PLAN_GAP"), EvidenceStatus.CONSTAT,
                    "Moins que prévu sur : ${names.joinToString()}${if(gaps.size>3) "…" else "."}",
                    "journal",
                )
            }
        }
        val activePain = prepared.journal.input.pain.filter { pain ->
            val until = pain.until
            pain.at <= activity.at && pain.status != "resolved" && (until == null || until > activity.at)
        }
        if (activePain.isNotEmpty()) {
            out += finding(
                "SESSION_RESTRICTION", "session:${activity.id}:restriction", activity.at, activity.at, prepared.zone.id.id,
                activePain.flatMap { pain -> pain.rules.sorted().map { UsedValue("rule", null, "rule", it) } },
                activePain.map { SourceRef("pain", it.id, prepared.rev(it.id), it.at) },
                sample(activePain.size, activePain.size, CoverageLevel.COMPLETE, freshness(activity.at, prepared.now), ComparabilityLevel.SAME_PROTOCOL, CoherenceLevel.COHERENT, RepetitionLevel.ISOLATED),
                listOf("NOT_A_DIAGNOSIS", "DECLARED_RESTRICTION_ONLY"), EvidenceStatus.CONSTAT,
                "Restriction déclarée encore ouverte au moment de la séance : ${activePain.map { it.id }.sorted().joinToString()}. Aucun diagnostic.",
                "journal",
            )
        }
        return out
    }

    private fun loadDelta(current: Activity, previous: Activity): Double? {
        val currentPoint = current.sets.firstOrNull { it.load.kg != null && it.reps != null }
        val previousPoint = previous.sets.firstOrNull { set ->
            currentPoint != null && set.exercise == currentPoint.exercise && set.load.kind == currentPoint.load.kind && set.reps == currentPoint.reps && set.load.kg != null
        }
        val left = currentPoint?.load?.kg
        val right = previousPoint?.load?.kg
        if (left == null || right == null) return null
        return left - right
    }

    private fun sessionFinding(prepared: Prepared, activity: Activity): SelfFinding {
        val values = mutableListOf<UsedValue>()
        val limits = mutableListOf("NOT_A_CAUSE")
        values += UsedValue("duration_s", activity.duration?.toDouble(), "s", activity.id)
        if (activity.duration == null) limits += "DURATION_ABSENT"
        values += UsedValue("distance_m", activity.distanceM, "m", activity.id)
        if (activity.sport == "run" && activity.distanceM == null) limits += "DISTANCE_ABSENT"
        val pace = paceOf(activity.distanceM, activity.duration)
        values += UsedValue("pace_s_per_km", pace, "s/km", activity.id)
        if (activity.sport == "run" && pace == null) limits += "PACE_NOT_COMPUTABLE"
        activity.sets.filter { ActivityFacts.setsAreFacts(activity) }.forEach { set ->
            values += UsedValue("load_kg", set.load.kg, "kg", set.id)
            values += UsedValue("reps", set.reps?.toDouble(), "repetitions", set.id)
            if (set.reps == null) limits += "REPS_ABSENT"
            if (set.load.kind != LoadKind.BODYWEIGHT && set.load.kg == null) limits += "LOAD_KG_ABSENT"
        }
        val previous = previousComparable(prepared, activity)
        previous?.let { values += UsedValue("previous_activity", null, "activity", it.id) }
        val goals = prepared.journal.input.goals.filter { goal ->
            goal.quality != null && activity.id in prepared.exposure[goal.quality]?.activityIdSet.orEmpty() || activity.sport == goal.quality
        }
        goals.forEach { values += UsedValue("goal", null, "goal", it.id) }
        if (previous == null) limits += "COMPARABLE_SESSION_ABSENT"
        val status = if (ActivityFacts.isObserved(activity)) EvidenceStatus.CONSTAT else EvidenceStatus.INSUFFISANT
        return finding(
            "SESSION_DEBRIEF", "session:${activity.id}", activity.at, activity.at, activity.zone.ifBlank { prepared.zone.id.id },
            values,
            listOf(SourceRef("activity", activity.id, prepared.rev(activity.id), activity.at)) + activity.sets.map { SourceRef("set", it.id, prepared.rev(activity.id), it.at) },
            sample(1, if (previous == null) 1 else 2, CoverageLevel.PARTIAL, freshness(activity.at, prepared.now), if (previous == null) ComparabilityLevel.NOT_COMPARABLE else ComparabilityLevel.MIXED, CoherenceLevel.UNKNOWN, RepetitionLevel.ISOLATED),
            limits, status,
            "Séance ${activity.id}, ${activity.sport}, ${civilDate(activity.at, prepared.zone.id)}. Durée ${activity.duration?.let { "${it} s" } ?: "absente"}. " +
                "Distance ${activity.distanceM?.let { "${canonicalNumber(it)} m" } ?: "absente"}. " +
                "Allure ${pace?.let { "${canonicalNumber(it)} s/km" } ?: "non calculable"}. " +
                "Séries ${activity.sets.size}. Objectifs reliés : ${goals.map { it.id }.ifEmpty { listOf("aucun") }.joinToString()}. " +
                (previous?.let { "Séance comparable antérieure : ${it.id}." } ?: "Aucune séance comparable antérieure.") +
                " Une séance isolée ne prouve pas une habitude. $NOT_A_CAUSE",
            "journal",
        )
    }

    private fun previousComparable(prepared: Prepared, activity: Activity): Activity? {
        val exercises = activity.sets.map { it.exercise to it.load.kind to it.reps }.toSet()
        return prepared.activities
            .filter { it.id != activity.id && it.at < activity.at && ActivityFacts.isObserved(it) }
            .filter { other ->
                if (activity.sport == "run" && other.sport == "run") {
                    val left = activity.distanceM
                    val right = other.distanceM
                    left != null && right != null && left > 0 && right > 0 && max(left, right) / min(left, right) <= SelfCriteria.DISTANCE_COMPATIBLE_RATIO
                } else {
                    other.sets.any { set -> (set.exercise to set.load.kind to set.reps) in exercises }
                }
            }
            .maxByOrNull { it.at }
    }

    private fun engagementReadings(prepared: Prepared, start: Long, end: Long): List<UsedValue> {
        if (prepared.journal.engagements.isEmpty()) return emptyList()
        val plan = runCatching {
            SportPlanner.plan(prepared.pack, prepared.journal.input.copy(activities = prepared.activities, settings = prepared.journal.input.settings.copy(timeZoneId = prepared.zone.id.id)), prepared.journal.engagements, start, 7, commitmentsOnly = true)
        }.getOrNull() ?: return listOf(UsedValue("planner", null, "status", "PLANNER_UNAVAILABLE"))
        return plan.occurrences.flatMap { occurrence ->
            val effective = occurrence.movedTo ?: occurrence
            if (effective.startAt !in start until end && occurrence.startAt !in start until end) return@flatMap emptyList()
            val code = when {
                occurrence.cancelled && occurrence.movedTo == null -> "CANCELLED"
                prepared.activities.any { matches(it, effective) } -> "RESPECTED"
                effective.startAt > prepared.now -> "NOT_YET"
                else -> "UNRECORDED"
            }
            listOf(UsedValue("engagement", null, code, effective.engagementId))
        }
    }

    private fun matches(activity: Activity, occurrence: SportPlanner.EngagementOccurrence): Boolean {
        if (activity.sport != occurrence.sport || !ActivityFacts.isObserved(activity)) return false
        val start = occurrence.startAt
        val end = start + occurrence.minutes * 60_000L
        val slack = 2 * 3_600_000L
        return activity.at in (start - slack)..(end + slack)
    }

    private fun paceFinding(
        prepared: Prepared,
        subject: String,
        rows: List<PacePoint>,
        series: MeasureSeries?,
        status: EvidenceStatus,
        extraLimits: List<String>,
        comparability: ComparabilityLevel,
        coherent: Boolean,
        intro: String,
    ): SelfFinding {
        val fresh = freshness(rows.last().at, prepared.now)
        val first = series?.summary?.first
        val last = series?.summary?.last
        return finding(
            "RUN_SERIES", subject, rows.first().at, rows.last().at, prepared.zone.id.id,
            listOf(UsedValue("first", first, "s/km", rows.first().id), UsedValue("last", last, "s/km", rows.last().id), UsedValue("count", rows.size.toDouble(), "count", null)),
            rows.map { SourceRef(it.kind, it.id, prepared.rev(it.id), it.at) },
            sample(rows.size, rows.size, CoverageLevel.COMPLETE, fresh, comparability, if (coherent) CoherenceLevel.COHERENT else CoherenceLevel.CONTRADICTORY),
            extraLimits + listOf("NOT_A_CAUSE") + if (!coherent) listOf("CONTRADICTORY_SERIES") else emptyList(),
            status,
            "$intro ${if (first != null && last != null) "Allure comparable : ${canonicalNumber(first)} → ${canonicalNumber(last)} s/km." else ""} $NOT_A_CAUSE",
            "ObservationAnalytics",
        )
    }

    private fun expose(pack: Pack, activities: List<Activity>, now: Long): Map<String, QualityExposure> {
        val engine = Engine(pack, fixedClock(now))
        val amounts = linkedMapOf<String, Double>()
        val ids = linkedMapOf<String, MutableList<String>>()
        val first = linkedMapOf<String, Long>()
        val last = linkedMapOf<String, Long>()
        activities.sortedBy { it.id }.forEach { activity ->
            if (!ActivityFacts.isObserved(activity)) return@forEach
            val contribution = engine.contribution(activity)
            contribution.stimulus.forEach { (quality, amount) ->
                if (amount <= 0.0) return@forEach
                amounts[quality] = (amounts[quality] ?: 0.0) + amount
                ids.getOrPut(quality) { mutableListOf() }.add(activity.id)
                first[quality] = min(first[quality] ?: activity.at, activity.at)
                last[quality] = max(last[quality] ?: activity.at, activity.at)
            }
        }
        return amounts.mapValues { (quality, amount) ->
            QualityExposure(amount, ids.getValue(quality).distinct().sorted(), first.getValue(quality), last.getValue(quality))
        }
    }

    private fun inventory(
        activities: List<Activity>,
        tests: List<TestResult>,
        observations: List<Observation>,
        journal: SelfJournal,
        withheld: Int,
        future: Int,
    ): SelfInventory {
        val observed = activities.filter { ActivityFacts.isObserved(it) }
        val usable = listOf(
            UsableObservation("activities_observed", observed.size, listOf("id", "sport", "at", "zone")),
            UsableObservation("activities_completed", observed.count { ActivityFacts.isCompleted(it) }, listOf("state")),
            UsableObservation("sets", observed.sumOf { it.sets.size }, listOf("exercise", "load", "reps")),
            UsableObservation("tests", tests.size, listOf("protocol", "value", "respected", "warmupDone")),
            UsableObservation("goals", journal.input.goals.size, listOf("quality", "deadline", "status")),
            UsableObservation("pains", journal.input.pain.size, listOf("zone", "side", "rules", "until")),
            UsableObservation("engagements", journal.engagements.size, listOf("sport", "day", "zone")),
            UsableObservation("observations_admitted", observations.size, listOf("metric", "unit", "at")),
        )
        val missing = mutableListOf<MissingInformation>()
        val runs = observed.filter { it.sport == "run" }
        val noDistance = runs.count { it.distanceM == null }
        val noDuration = runs.count { it.duration == null }
        if (noDistance > 0) missing += MissingInformation("DISTANCE_ABSENT", "run", noDistance)
        if (noDuration > 0) missing += MissingInformation("DURATION_ABSENT", "run", noDuration)
        if (runs.isNotEmpty()) missing += MissingInformation("TERRAIN_UNKNOWN", "run", runs.size)
        val sets = observed.flatMap { it.sets }
        val noReps = sets.count { it.reps == null && it.block == Block.MAIN }
        val noKg = sets.count { it.block == Block.MAIN && it.load.kind != LoadKind.BODYWEIGHT && it.load.kind != LoadKind.BAND && it.load.kg == null }
        if (noReps > 0) missing += MissingInformation("REPS_ABSENT", "strength", noReps)
        if (noKg > 0) missing += MissingInformation("LOAD_KG_ABSENT", "strength", noKg)
        if (withheld > 0) missing += MissingInformation("HEALTH_NOT_READ", "health", withheld)
        if (future > 0) missing += MissingInformation("FUTURE_EXCLUDED", "journal", future)
        return SelfInventory(usable, missing.sortedBy { it.code })
    }

    private fun seriesOf(points: List<Pair<Pair<String, Double>, Long>>, metric: String, unit: String, prepared: Prepared): MeasureSeries? {
        if (points.isEmpty()) return null
        val observations = points.map { (idValue, at) ->
            Observation(idValue.first, metric, idValue.second, unit, at, prepared.zone.id.id, Source(Origin.CALCULATED, "SelfModel", null, at, SourceDataDomain.USER_FILE))
        }
        val from = points.minOf { it.second }
        val until = points.maxOf { it.second }
        return ObservationAnalytics.series(observations, metric, unit, from, until, prepared.zone.id.id, MeasureGrouping.RAW)
    }

    private fun cluster(points: List<PacePoint>): List<List<PacePoint>> {
        if (points.isEmpty()) return emptyList()
        val sorted = points.sortedWith(compareBy({ it.distance }, { it.at }, { it.id }))
        val out = mutableListOf<List<PacePoint>>()
        var group = mutableListOf(sorted.first())
        for (index in 1 until sorted.size) {
            val candidate = sorted[index]
            val anchor = group.first().distance
            if (anchor > 0.0 && candidate.distance / anchor <= SelfCriteria.DISTANCE_COMPATIBLE_RATIO) group += candidate
            else {
                out += group.sortedBy { it.at }
                group = mutableListOf(candidate)
            }
        }
        out += group.sortedBy { it.at }
        return out
    }

    private fun paceOf(distanceM: Double?, durationSeconds: Long?): Double? {
        if (distanceM == null || durationSeconds == null || distanceM <= 0.0 || durationSeconds <= 0L) return null
        return durationSeconds.toDouble() / (distanceM / 1000.0)
    }

    private fun bucket(distance: Double): Int = (distance / 500.0).toInt()

    /** Jour civil de la lecture. Sert aux constats qui n'ont pas d'intervalle observé, pas à tronquer une mesure. */
    private fun readingStamp(prepared: Prepared): Long {
        val zone = prepared.zone.id
        return Instant.ofEpochMilli(prepared.now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun freshness(lastAt: Long?, now: Long): FreshnessLevel = when {
        lastAt == null -> FreshnessLevel.UNKNOWN
        now - lastAt <= SelfCriteria.FRESH_DAYS * DAY -> FreshnessLevel.FRESH
        else -> FreshnessLevel.DATED
    }

    private fun spanDays(from: Long, until: Long): Long = (until - from) / DAY

    private fun emptySample() = SampleQuality(0, 0, CoverageLevel.ABSENT, RepetitionLevel.NONE, FreshnessLevel.UNKNOWN, ComparabilityLevel.NOT_COMPARABLE, CoherenceLevel.UNKNOWN)

    private fun sample(
        observations: Int,
        comparable: Int,
        coverage: CoverageLevel,
        freshness: FreshnessLevel,
        comparability: ComparabilityLevel,
        coherence: CoherenceLevel,
        repetition: RepetitionLevel = SelfCriteria.repetition(comparable),
        ) = SampleQuality(observations, comparable, coverage, repetition, freshness, comparability, coherence)
}
