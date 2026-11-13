package com.programmesport.programme

import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** Read-only history. Declared levels never become dated measurements or forecast points. */
object ProgramProgress {
    data class Point(val at: Long, val value: Double, val sourceId: String, val estimated: Boolean,
        val comparisonKey: String, val readingFr: String, val sourceKind: String? = null,
        val sourceParentId: String? = null, val loadKind: LoadKind? = null,
        val sourceZoneId: String? = null)
    data class Reading(val goal: ProgramSheet.Goal, val points: List<Point>, val trendFr: String,
        val forecastFr: String, val explanationFr: List<String>, val unitFr: String = "",
        val lowerIsBetter: Boolean = false, val reviewRecommended: Boolean = false,
        val reviewReasonFr: String? = null)

    enum class ComparisonAdmission { ADMITTED, VOLUME_ONLY, UNKNOWN_EFFORT, UNCONFIRMED_QUALITY, UNCONFIRMED_WEIGHT }
    /** Admission of an existing point, independent from any desired target or declared level. */
    fun comparisonAdmission(point: Point): ComparisonAdmission = when {
        point.comparisonKey.startsWith("run:") && point.comparisonKey.endsWith(":volume") -> ComparisonAdmission.VOLUME_ONLY
        point.comparisonKey.contains(":effort:unknown") -> ComparisonAdmission.UNKNOWN_EFFORT
        point.comparisonKey.endsWith(":quality:unconfirmed") -> ComparisonAdmission.UNCONFIRMED_QUALITY
        point.comparisonKey.contains("weight-unconfirmed:") -> ComparisonAdmission.UNCONFIRMED_WEIGHT
        else -> ComparisonAdmission.ADMITTED
    }

    fun read(sheet: ProgramSheet.Sheet, input: Input, tests: List<TestResult>, now: Long,
        observations: List<Observation> = emptyList(), zone: ZoneId = ZoneId.systemDefault()): List<Reading> {
        if (sheet.goals.isEmpty()) return emptyList()
        val activities = input.activities.filter { it.at <= now && ActivityFacts.isCompleted(it) &&
            ActivityFacts.isTrainingInput(it) && it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() }
        val byProtocol = linkedMapOf<String, MutableList<TestResult>>()
        val firstById = hashMapOf<String, TestResult>()
        val contradictory = hashSetOf<String>()
        for(test in tests) {
            byProtocol.getOrPut(test.protocol) { mutableListOf() }.add(test)
            val previous = firstById.putIfAbsent(test.id,test)
            if(previous != null && previous != test) contradictory += test.id
        }
        return sheet.goals.map { goal ->
            val protocol = when(goal.exercise) { "pullup" -> "pullup_max"; "pushup" -> "pushup_max"; "dips" -> "dips_max"; "dead_hang" -> "hang_max"; else -> null }
            val points = points(goal,activities,byProtocol[protocol].orEmpty(),contradictory,observations,now,zone)
            val start = goal.start ?: points.firstOrNull()?.value
            val lower = goal.kind == ProgramSheet.Kind.PACE || goal.kind == ProgramSheet.Kind.BODY_WEIGHT &&
                goal.targets.firstOrNull()?.let { target -> start?.let { target < it } } != false
            val unit = when(goal.kind) {
                ProgramSheet.Kind.LIFT, ProgramSheet.Kind.BODY_WEIGHT -> "kg"
                ProgramSheet.Kind.REPS -> "répétitions"
                ProgramSheet.Kind.PACE -> "s/km"
                ProgramSheet.Kind.TIME, ProgramSheet.Kind.GRIP -> "s"
                ProgramSheet.Kind.DISTANCE -> "m"
                else -> ""
            }
            val conventionUnit = if(goal.kind != ProgramSheet.Kind.LIFT) unit else when(points.lastOrNull()?.loadKind) {
                LoadKind.PAIR -> "kg par main"
                LoadKind.BAR_TOTAL -> "kg au total"
                LoadKind.MACHINE -> "kg affichés"
                else -> unit
            }
            reading(goal, points, conventionUnit, lower, now, zone, sheet.deadline)
        }
    }

    private fun points(goal: ProgramSheet.Goal, activities: List<Activity>, tests: List<TestResult>,
        contradictory: Set<String>, observations: List<Observation>, now: Long, zone: ZoneId): List<Point> {
        fun point(at: Long, value: Double, id: String, estimated: Boolean, key: String, label: String,
            kind: String, parent: String? = null, loadKind: LoadKind? = null, sourceZone: String = zone.id) =
            Point(at, value, id, estimated, key, label, kind, parent, loadKind, sourceZone)
        val result = when(goal.kind) {
            ProgramSheet.Kind.BODY_WEIGHT -> observations.filter {
                it.metric == "weight" && it.unit == "kg" && it.source.origin != Origin.ESTIMATED && it.at <= now && it.value.isFinite() && it.value in 30.0..300.0
            }.map { point(it.at,it.value,it.id,false,"weight:kg","Pesée enregistrée : ${number(it.value)} kg","observation",
                sourceZone=runCatching { ZoneId.of(it.zone).id }.getOrDefault(zone.id)) }
            ProgramSheet.Kind.PACE -> activities.filter {
                it.sport == "run" && (it.distanceM ?: 0.0).isFinite() && (it.distanceM ?: 0.0) >= 3000
            }.mapNotNull { a ->
                val seconds=ActiveDuration.admissibleSeconds(a) ?: return@mapNotNull null
                val verdict=ActiveDuration.verdict(a)
                val value=seconds/(a.distanceM!!/1000)
                val basis=if(a.activeDuration!=null) "active" else "elapsed"
                val continuity=if(verdict.continuousEffortDemonstrated) "continuous" else "volume"
                // Distance and documented continuity are never transplanted to a different race/effort.
                point(a.at,value,a.id,false,"run:${kotlin.math.round(a.distanceM!!).toLong()}m:$basis:$continuity",
                    "Allure moyenne enregistrée : ${pace(value.toInt())} sur ${number(a.distanceM!!)} m, durée ${if(basis=="active") "active" else "écoulée"} de $seconds s.","activity",sourceZone=ActivityCivilTime.zone(a,zone).id)
            }
            ProgramSheet.Kind.LIFT, ProgramSheet.Kind.REPS, ProgramSheet.Kind.TIME, ProgramSheet.Kind.DISTANCE, ProgramSheet.Kind.GRIP -> {
                data class Best(val set: SetResult, val value: Double)
                val grouped = activities.flatMap { a ->
                    val best = linkedMapOf<String, Best>()
                    for (s in a.sets) {
                        if (!(s.exercise == goal.exercise && s.at <= now && s.at >= a.at &&
                            (goal.windowSeconds == null || s.seconds == goal.windowSeconds) &&
                            s.block in setOf(Block.MAIN, Block.CORE) && s.techniqueOk != false && ResultValidation.valid(s))) continue
                        val value = when(goal.kind) {
                            ProgramSheet.Kind.LIFT -> s.load.kg?.takeIf { kg -> kg.isFinite() && kg > 0 &&
                                s.load.kind in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE) && s.reps?.let { it in 1..10 } == true }
                                ?.let { kg -> kg * (1 + s.reps!! / 30.0) }
                            ProgramSheet.Kind.REPS -> s.reps?.toDouble()
                            ProgramSheet.Kind.TIME, ProgramSheet.Kind.GRIP -> s.seconds?.toDouble()
                            ProgramSheet.Kind.DISTANCE -> s.distanceM
                            else -> null
                        }?.takeIf { it.isFinite() && it > 0 } ?: continue
                        val effort = if (s.rir == null && s.rpe == null) "unknown"
                            else "rir:${s.rir}:rpe:${s.rpe}"
                        val key = "window:${goal.windowSeconds}:${goal.exercise}:${s.load.kind}:${s.load.equipment}:${s.load.tare}:${s.load.band}:${s.perSide}" +
                            (if(goal.kind == ProgramSheet.Kind.LIFT) "" else ":${s.load.kg}") + ":effort:$effort" +
                            if(s.techniqueOk==true && s.context=="normal" && a.context=="normal") "" else ":quality:unconfirmed"
                        val previous = best[key]
                        if (previous == null || value > previous.value) best[key] = Best(s,value)
                    }
                    best.map { (key, retained) ->
                        val s = retained.set
                        point(s.at,retained.value,s.id,goal.kind == ProgramSheet.Kind.LIFT,key,
                            if(goal.kind == ProgramSheet.Kind.LIFT) "Maximum estimé depuis ${s.reps} répétitions à ${s.load.label()}"
                            else "Série enregistrée · ${s.load.label()}","set",a.id,s.load.kind,ActivityCivilTime.zone(a,zone).id)
                    }
                }
                val hang = goal.exercise == "dead_hang" && goal.kind in setOf(ProgramSheet.Kind.GRIP, ProgramSheet.Kind.TIME)
                val protocol = when(goal.exercise) { "pullup" -> "pullup_max"; "pushup" -> "pushup_max"; "dips" -> "dips_max"; "dead_hang" -> if(hang) "hang_max" else null; else -> null }
                val eligible = if(hang) tests.groupBy { it.id }.values.mapNotNull { it.distinct().singleOrNull() }.filter {
                    it.id !in contradictory && it.protocol == protocol && it.at in 0..now && (it.attempt == null || it.attempt == it.id) &&
                        it.context == "standardized" && !it.lowerIsBetter && it.respected && it.warmupDone && it.deviations.isEmpty() &&
                        it.version.isNotBlank() && it.seconds?.let { seconds -> seconds.isFinite() && seconds in 0.0..86400.0 && seconds > 0 && seconds == it.value } == true &&
                        it.conditions?.manual == null && it.conditions?.course == null &&
                        BenchmarkReducer.validResult(it.copy(attempt=it.id))
                }.sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id })
                else if(goal.kind != ProgramSheet.Kind.REPS || protocol == null || goal.windowSeconds != null) emptyList() else tests.filter {
                    it.id !in contradictory && it.protocol == protocol && it.at in 0..now && it.attempt==it.id && it.context=="standardized" &&
                        !it.lowerIsBetter && it.respected && it.warmupDone && it.deviations.isEmpty() &&
                        it.value.isFinite() && it.value>0 && it.value%1.0==0.0 && BenchmarkReducer.validResult(it)
                }.distinctBy { it.id }.sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id })
                grouped + eligible.mapNotNull { r ->
                    // Reuse benchmark comparability, including measured body-weight context and protocol conditions.
                    val first=BenchmarkReview.comparable(eligible,r).firstOrNull()
                    if(first == null && !hang) return@mapNotNull null
                    // A missing measured weight leaves a recorded hang visible, but isolated:
                    // no declaration, other grip, legacy version or unknown convention becomes a trend.
                    val comparison = first?.id ?: "weight-unconfirmed:${r.id}"
                    point(r.at,r.value,r.id,false,"test:$protocol:${r.version}:$comparison",
                        if(hang) "Test hang_max v${r.version} enregistré · prise ${r.conditions!!.description}, poids du corps" else "Test $protocol enregistré","test")
                }
            }
            else -> emptyList()
        }
        return result.distinctBy { it.sourceKind to it.sourceId }.sortedBy { it.at }
    }

    private fun reading(goal: ProgramSheet.Goal, points: List<Point>, unit: String, lower: Boolean,
        now: Long, zone: ZoneId, deadline: LocalDate?): Reading {
        val base = listOf("Les niveaux déclarés restent distincts des mesures et ne servent pas à extrapoler.",
            "La tendance compare uniquement la même convention de mesure ; elle ne prouve pas la cause d'un changement.",
            "La tendance utilise les jours comparables des 12 dernières semaines ; les points plus anciens restent dans l'historique.",
            "La tendance et l’estimation utilisent le même repère retenu pour chaque jour ; les autres séries restent dans l’historique.",
            "Les jours et les prévisions sont calculés dans ${zone.id} ; chaque point conserve le fuseau de sa source.")
        fun result(trend: String, forecast: String, notes: List<String> = emptyList(),
            review: Boolean = false, reviewReason: String? = null) =
            Reading(goal,points,trend,forecast,base + notes,unit,lower,review,reviewReason)
        val noForecast = "Pas encore de date estimable."
        if(points.isEmpty()) return result("Premiers repères à enregistrer.",noForecast)
        // The latest convention is authoritative; never mix machines, added load, tests and ordinary sets.
        val latest = points.last()
        if (goal.kind == ProgramSheet.Kind.PACE && latest.comparisonKey.endsWith(":volume"))
            return result("Allures moyennes enregistrées ; effort continu à documenter pour une prévision.",noForecast,
                listOf("Une durée de volume admissible reste distincte d'une course continue démontrée."))
        if (latest.comparisonKey.contains(":effort:unknown"))
            return result("Repères enregistrés ; effort à renseigner pour comparer la progression.",noForecast,
                listOf("Une série ordinaire ne prouve pas un maximum : renseigne les répétitions en réserve ou l'effort ressenti."))
        if (latest.comparisonKey.endsWith(":quality:unconfirmed"))
            return result("Technique ou contexte récent à confirmer pour comparer la progression.",noForecast,
                listOf("Les séries restent enregistrées ; une technique et un contexte normal confirmés sont nécessaires pour extrapoler."))
        fun day(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val today = day(now)
        val comparable = points.filter { it.comparisonKey == latest.comparisonKey &&
            ChronoUnit.DAYS.between(day(it.at),today) in 0..84 }
            .groupBy { day(it.at) }
            .values.map { sameDay ->
                if(goal.kind == ProgramSheet.Kind.BODY_WEIGHT) sameDay.maxBy { it.at }
                else if(lower) sameDay.minBy { it.value } else sameDay.maxBy { it.value }
            }
            .sortedBy { it.at }
        if(comparable.size < 3) return result("${comparable.size} repères comparables ; il en faut au moins 3.",noForecast)
        // Slopes use one retained source per day. Use that same real point for
        // the terminal value/date; a later lower set must not replace only half the series.
        val anchor = comparable.last()
        val span = ChronoUnit.DAYS.between(day(comparable.first().at),day(anchor.at))
        if(span < 14) return result("Les repères couvrent $span jours ; observe au moins 14 jours.",noForecast)
        if(ChronoUnit.DAYS.between(day(anchor.at),today) > 28)
            return result("Le dernier repère comparable date de plus de 28 jours.",noForecast)
        val direction = if(lower) -1 else 1
        val slopes = comparable.zipWithNext().mapNotNull { (a,b) ->
            val days = ChronoUnit.DAYS.between(day(a.at),day(b.at))
            if(days <= 0) null else (b.value-a.value) / days * direction
        }
        val desired = goal.targets.lastOrNull()?.takeIf { it.isFinite() && it>0 }
        val reviewUseful = desired?.let { (it-anchor.value)*direction>0 } == true
        if(slopes.any { it <= 0 }) return result("La progression est irrégulière ou stable.",noForecast,
            listOf("Une date demanderait une progression régulière sur des repères comparables."),
            review = reviewUseful, reviewReason = if(reviewUseful) "Au moins trois repères comparables sur $span jours montrent une progression stable ou irrégulière. Une revue de la semaine peut ajuster le programme depuis ces faits." else null)
        val net = (anchor.value - comparable.first().value) * direction
        val perWeek = net / span * 7
        val trend = "Tendance observée : ${number(perWeek)} $unit par semaine ${if(lower) "en moins" else "en plus"} sur $span jours."
        if (goal.kind == ProgramSheet.Kind.BODY_WEIGHT && perWeek > 1.0)
            return result(trend,noForecast,listOf("La variation de poids observée dépasse 1 kg par semaine : elle n'est pas prolongée pour annoncer une date d'atteinte."))
        val target = goal.targets.lastOrNull()?.takeIf { it.isFinite() && it > 0 }
            ?: return result(trend,noForecast)
        val distance = (target - anchor.value) * direction
        if(distance <= 0) return result(trend,"Cible atteinte selon le dernier repère comparable ; à confirmer en séance.")
        val slow = slopes.minOrNull()!!; val fast = slopes.maxOrNull()!!
        val firstDays = ceil(distance / fast * 0.8).toLong().coerceAtLeast(1)
        val lastDays = ceil(distance / slow * 1.2).toLong().coerceAtLeast(firstDays)
        if(lastDays > minOf(180L,span * 2)) return result(trend,noForecast,
            listOf("L'extrapolation dépasserait deux fois la durée observée ou 180 jours."))
        val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val from = day(anchor.at).plusDays(firstDays); val until = day(anchor.at).plusDays(lastDays)
        if(until < today) return result(trend,noForecast,listOf("Actualise ton repère pour reprendre une estimation."))
        return result(trend,"Estimation conditionnelle : entre le ${maxOf(from,today).format(fmt)} et le ${until.format(fmt)}.",
            listOf("Prolongement arithmétique de la tendance observée, avec une marge de 20 % ; aucune garantie d'atteinte.",
                "Les plateaux, la fatigue, la technique et les changements de contraintes peuvent modifier cette estimation."),
            review = deadline?.let { until.isAfter(it) } == true,
            reviewReason = deadline?.takeIf { until.isAfter(it) }?.let {
                "La borne tardive de l'estimation (${until.format(fmt)}) dépasse ton échéance (${it.format(fmt)}). Revois la semaine, la cible ou l'échéance avant de confirmer un changement."
            })
    }
}
