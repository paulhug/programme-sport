package com.programmesport.experience.progress

import com.programmesport.Activity
import com.programmesport.ActivityCivilTime
import com.programmesport.ActivityFacts
import com.programmesport.ActivityState
import com.programmesport.BenchmarkMode
import com.programmesport.Block
import com.programmesport.EnduranceProgress
import com.programmesport.Exercise
import com.programmesport.ExerciseExposure
import com.programmesport.ExerciseProgress
import com.programmesport.Goal
import com.programmesport.GoalAnalysis
import com.programmesport.HumanDuration
import com.programmesport.ReviewState
import com.programmesport.TestProtocol
import com.programmesport.TestResult
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.programs.ProgramsHub
import com.programmesport.experience.training.Prescriptions
import com.programmesport.number
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Progrès 2027 : un univers de compréhension, pas un tableau de score.
 *
 * Doctrine : aucun score global ; chaque ligne dit une valeur réelle, sa date, et à quoi elle se
 * compare (même distance ±5 %, même charge exacte, même version de protocole) ; un point non
 * comparable reste visible et dit pourquoi ; calculé et estimé sont marqués ; aucune causalité
 * entre santé et performance ; chaque synthèse s'ouvre sur ses faits.
 */
enum class ProgressPeriod(val labelFr: String, val days: Long?) {
    WEEKS4("4 semaines", 28), MONTHS3("3 mois", 91), YEAR("1 an", 365), ALL("Tout", null)
}

data class ProgressInputs(
    val activities: List<Activity>,
    val tests: List<TestResult>,
    val protocols: List<TestProtocol>,
    val goals: List<Goal>,
    val analyses: Map<String, GoalAnalysis>,
    val exercises: Map<String, Exercise>,
    val period: ProgressPeriod,
    val now: Instant,
    val zone: ZoneId,
)

enum class ProgressDomain { RUN, EXERCISE, TEST, GOAL }

/** Une ligne de progression : une valeur, sa date, sa comparaison — et l'accès aux faits. */
data class ProgressLine(
    val key: String,
    val domain: ProgressDomain,
    val titleFr: String,
    val latestFr: String,
    val whenFr: String,
    val compareFr: String?,
    /** Petite trace des derniers points comparables, « mieux » vers le haut (0..1). */
    val spark: List<Float>,
)

data class LineGroup(val titleFr: String, val lines: List<ProgressLine>)

data class ProgressFacts(val rangeFr: String, val activitiesFr: String, val activeDaysFr: String, val durationFr: String?, val notesFr: List<String>,
    val empty: Boolean = false, val activeDays: Int = 0)

data class ProgressHomeScene(val period: ProgressPeriod, val facts: ProgressFacts, val groups: List<LineGroup>, val emptyFr: String?,
    /** La régularité dessinée (semaines × jours) ; `null` sans activité réalisée. */
    val rhythm: RhythmScene? = null)

data class DetailRow(val id: String, val dateFr: String, val valueFr: String, val noteFr: String?, val comparable: Boolean,
    val sourceProof: com.programmesport.GoalFactSource? = null)

data class ProgressDetail(
    val key: String,
    val titleFr: String,
    val subtitleFr: String,
    val chart: ProgressChartScene?,
    val rows: List<DetailRow>,
    val notesFr: List<String>,
    /** Only true when every goal point has a unique actual source identity, never an ordinal. */
    val sourceIdentityStable: Boolean = false,
)

/**
 * Date d'une activité telle qu'on la connaît : avec l'heure, ou « heure inconnue » pour une date
 * déclarée sans heure (jamais un « 00:00 » inventé). Seule règle de l'application
 * (`activityDateLabel` l'utilise).
 */
object ActivityWhen {
    const val DATE_ONLY = "Date déclarée ; heure inconnue"
    fun label(a: Activity, display: ZoneId = ZoneId.systemDefault()): String {
        val dateOnly = a.context == DATE_ONLY
        val zone = ActivityCivilTime.zone(a, display)
        val text = Instant.ofEpochMilli(a.at).atZone(zone).format(DateTimeFormatter.ofPattern(if (dateOnly) "d MMM yyyy" else "d MMM yyyy · HH:mm", Locale.FRENCH))
        return text + (if (dateOnly) " · heure inconnue" else "") +
            ActivityCivilTime.context(a, display).takeIf { a.id.startsWith("outdoor-") && it.isNotBlank() }?.let { " · $it" }.orEmpty()
    }
}

object ProgressUniverse {
    private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE)
    private fun dateFr(at: Long, zone: ZoneId) = DATE.format(Instant.ofEpochMilli(at).atZone(zone))
    private fun activityDate(input: ProgressInputs, id: String, at: Long): String =
        input.activities.firstOrNull { it.id == id }?.let { DATE.format(ActivityCivilTime.at(it, input.zone)) } ?: dateFr(at, input.zone)
    private fun needsReview(a: Activity) = ActivityFacts.outdoorNeedsReview(a) || a.reviewState == ReviewState.TO_REVIEW || a.conflicts.isNotEmpty()
    fun paceFr(secondsPerKm: Double): String = Math.round(secondsPerKm).toInt().let { "%d:%02d /km".format(it / 60, it % 60) }

    /** « 3 activités réalisées · 1 partielle » : une partielle n'est jamais comptée réalisée. */
    private fun activitiesFr(activities: List<Activity>): String {
        val done = activities.count { ActivityFacts.isCompleted(it) }
        val partial = activities.count { ActivityOutcome.of(it.state.name) == ActivityOutcome.PARTIAL }
        val head = when (done) {
            0 -> if (partial == 0) "Aucune activité" else "Aucune activité réalisée entièrement"
            1 -> "1 activité réalisée"
            else -> "$done activités réalisées"
        }
        return head + if (partial > 0) " · $partial partielle${if (partial > 1) "s" else ""}" else ""
    }

    fun home(input: ProgressInputs): ProgressHomeScene {
        val now = input.now.toEpochMilli()
        val today = input.now.atZone(input.zone).toLocalDate()
        val observed = input.activities.filter { ActivityFacts.isObserved(it) && it.at <= now }
        val firstDay = observed.minOfOrNull { ActivityCivilTime.day(it, input.zone) } ?: today
        val start: LocalDate = input.period.days?.let { today.minusDays(it - 1) } ?: firstDay
        // Les exercices conservent une borne instantanée au début du jour civil affiché.
        val from = start.atStartOfDay(input.zone).toInstant().toEpochMilli()
        val inPeriod = observed.filter { ActivityCivilTime.day(it, input.zone) >= start }
        val known = inPeriod.filterNot(::needsReview).mapNotNull { it.duration }
        val missing = inPeriod.count { !needsReview(it) && it.duration == null }
        val review = inPeriod.count(::needsReview)
        val days = inPeriod.map { ActivityCivilTime.day(it, input.zone) }.distinct().size
        val facts = ProgressFacts(
            "${DATE.format(start)} → ${DATE.format(today)}",
            activitiesFr(inPeriod),
            when (days) { 0 -> "aucun jour actif"; 1 -> "1 jour actif"; else -> "$days jours actifs" },
            known.takeIf { it.isNotEmpty() }?.let { HumanDuration.seconds(it.sum()) },
            listOfNotNull(
                missing.takeIf { it > 0 }?.let { "$it activité${if (it > 1) "s" else ""} sans durée renseignée." },
                review.takeIf { it > 0 }?.let { "$it activité${if (it > 1) "s" else ""} à relire · durées exclues du volume." },
            ),
            empty = inPeriod.isEmpty(),
            activeDays = days,
        )
        val groups = ArrayList<LineGroup>()
        run(input)?.let { if (it.key.isNotEmpty()) groups += LineGroup("Course", listOf(it)) }
        val exercises = exerciseLines(input, from)
        if (exercises.isNotEmpty()) groups += LineGroup("Force et exercices", exercises)
        val tests = testLines(input)
        if (tests.isNotEmpty()) groups += LineGroup("Tests", tests)
        val goals = goalLines(input)
        if (goals.isNotEmpty()) groups += LineGroup("Objectifs", goals)
        return ProgressHomeScene(input.period, facts, groups,
            if (groups.isEmpty()) "Aucune valeur comparable pour l'instant : une séance guidée, une course enregistrée ou un test suffisent à commencer." else null,
            ProgressRhythm.of(input))
    }

    // --- Course ------------------------------------------------------------------------------

    private fun run(input: ProgressInputs): ProgressLine? {
        val review = EnduranceProgress.build(input.activities, "run", input.now.toEpochMilli())
        val latest = review.latest ?: return null
        val latestFr = listOfNotNull(latest.distanceM?.let { Prescriptions.distanceFr(it) }, latest.paceSecondsPerKm?.let { "à ${paceFr(it)}" })
            .joinToString(" ").ifBlank { if (latest.reviewRequired) "à relire" else "distance ou durée non renseignée" }
        val best = review.fastestHistorical?.takeIf { it.activity != latest.activity }
        val compare = when {
            latest.reviewRequired -> "Activité à relire : exclue des comparaisons"
            best != null -> "Meilleure comparable : ${paceFr(best.paceSecondsPerKm!!)} (${activityDate(input, best.activity, best.at)})"
            review.fastestHistorical?.activity == latest.activity -> "Meilleure allure sur cette distance (±5 %)"
            else -> "Pas encore de course comparable (même distance ±5 %)"
        }
        val spark = review.rows.filter { it.paceSecondsPerKm != null }.takeLast(8).map { -it.paceSecondsPerKm!! }.let(::normalize)
        val whenFr = input.activities.firstOrNull { it.id == latest.activity }?.let { ActivityWhen.label(it, input.zone) } ?: dateFr(latest.at, input.zone)
        return ProgressLine("run", ProgressDomain.RUN, "Dernière course", latestFr, whenFr, compare, spark)
    }

    fun runDetail(input: ProgressInputs): ProgressDetail {
        val review = EnduranceProgress.build(input.activities, "run", input.now.toEpochMilli())
        val reference = review.latest?.distanceM
        val points = review.rows.filter { it.paceSecondsPerKm != null }.map { p ->
            val near = reference != null && p.distanceM != null && kotlin.math.abs(p.distanceM!! - reference) <= reference * .05
            val usual = p.context in setOf("normal", "test")
            ChartPoint(p.activity, Instant.ofEpochMilli(p.at), p.paceSecondsPerKm!!, paceFr(p.paceSecondsPerKm!!), activityDate(input, p.activity, p.at),
                listOfNotNull(p.distanceM?.let { Prescriptions.distanceFr(it) }, if (!near) "distance différente" else null, if (!usual) "contexte ${p.context}" else null).joinToString(" · ").ifBlank { null },
                comparable = near && usual, kind = PointKind.CALCULATED)
        }
        // La liste dit la même chose que le graphe : un point creux est une ligne « non comparable », avec sa raison.
        val byId = points.associateBy { it.id }
        val rows = review.rows.sortedByDescending { it.at }.map { p ->
            val point = byId[p.activity]
            DetailRow(p.activity, input.activities.firstOrNull { it.id == p.activity }?.let { ActivityWhen.label(it, input.zone) } ?: dateFr(p.at, input.zone),
                if (p.reviewRequired) "à relire" else listOfNotNull(p.distanceM?.let { Prescriptions.distanceFr(it) }, p.durationSeconds?.let { HumanDuration.seconds(it) }, p.paceSecondsPerKm?.let(::paceFr)).joinToString(" · ").ifBlank { "durée ou distance non renseignée" },
                listOfNotNull(if (point != null && !point.comparable && point.noteFr?.contains("distance différente") == true) "distance différente" else null,
                    p.context.takeIf { it != "normal" }?.let { "contexte $it" }).joinToString(" · ").ifBlank { null },
                !p.reviewRequired && point?.comparable == true,
                com.programmesport.GoalFactSource(com.programmesport.GoalFactSourceType.ACTIVITY,p.activity))
        }
        return ProgressDetail("run", "Course", reference?.let { "Points pleins : même distance que la dernière course (${Prescriptions.distanceFr(it)} ±5 %)" } ?: "Allure par course",
            ProgressCharts.scene(points, { paceFr(it) }, input.zone, lowerIsBetter = true), rows,
            listOf("Allure calculée : durée ÷ distance déclarées ou importées.", "Une activité à relire n'entre dans aucune comparaison."))
    }

    // --- Exercices ---------------------------------------------------------------------------

    private fun exerciseValue(e: ExerciseExposure): Pair<Double, String>? = when {
        e.bestReps != null && e.totalReps != null -> e.bestReps!!.toDouble() to "${e.bestReps} rép."
        e.bestSeconds != null && e.totalSeconds != null -> e.bestSeconds!!.toDouble() to HumanDuration.seconds(e.bestSeconds!!.toLong(), HumanDuration.Precision.SECONDS)
        else -> null
    }

    private fun exerciseLines(input: ProgressInputs, from: Long): List<ProgressLine> {
        val now = input.now.toEpochMilli()
        val recent = input.activities.filter { ActivityFacts.setsAreFacts(it) && it.at in from..now }
            .flatMap { it.sets }.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
            .sortedByDescending { it.at }.map { it.exercise }.distinct().take(8)
        return recent.mapNotNull { id ->
            val all = ExerciseProgress.exposures(input.activities, id, now)
            val latest = all.lastOrNull() ?: return@mapNotNull null
            val same = all.filter { it.key == latest.key }
            val (_, latestFr) = exerciseValue(latest) ?: return@mapNotNull null
            val best = same.filter { it.usual && it.techniqueKnown }.mapNotNull { e -> exerciseValue(e)?.let { e to it } }.maxByOrNull { it.second.first }
            val name = input.exercises[id]?.fr ?: id
            val load = Prescriptions.loadFr(latest.key.load).replaceFirstChar { it.lowercase() }
            ProgressLine("exercise:$id", ProgressDomain.EXERCISE, "$name · $load", "Meilleure série : $latestFr", dateFr(latest.at, input.zone),
                when {
                    !latest.usual || !latest.techniqueKnown -> "Dernière séance non comparable (contexte modifié ou technique non confirmée)"
                    best == null || best.first.activity == latest.activity -> "Meilleure série à cette charge"
                    else -> "Meilleure à cette charge : ${best.second.second} (${dateFr(best.first.at, input.zone)})"
                },
                normalize(same.takeLast(8).mapNotNull { exerciseValue(it)?.first }))
        }
    }

    fun exerciseDetail(input: ProgressInputs, exercise: String): ProgressDetail {
        val now = input.now.toEpochMilli()
        val all = ExerciseProgress.exposures(input.activities, exercise, now)
        val latest = all.lastOrNull()
        val name = input.exercises[exercise]?.fr ?: exercise
        val same = latest?.let { l -> all.filter { it.key == l.key } }.orEmpty()
        val points = same.mapNotNull { e ->
            val (v, fr) = exerciseValue(e) ?: return@mapNotNull null
            ChartPoint("${e.activity}:${e.key}", Instant.ofEpochMilli(e.at), v, fr, dateFr(e.at, input.zone),
                listOfNotNull(if (!e.usual) "contexte modifié" else null, if (!e.techniqueKnown) "technique non confirmée" else null).joinToString(" · ").ifBlank { null },
                comparable = e.usual && e.techniqueKnown)
        }
        val rows = all.sortedByDescending { it.at }.map { e ->
            DetailRow("${e.activity}:${e.key}", dateFr(e.at, input.zone),
                "${Prescriptions.loadFr(e.key.load)} · " + e.sets.joinToString(" / ") { s -> listOfNotNull(s.reps?.let { "$it" }, s.seconds?.let { "$it s" }).joinToString("") },
                listOfNotNull(if (e.key.load != latest?.key?.load) "charge ou matériel différents" else null,
                    if (e.key.perSide != latest?.key?.perSide) "modalité par côté différente" else null,
                    if (!e.usual) "contexte modifié" else null, if (!e.techniqueKnown) "technique non confirmée" else null).joinToString(" · ").ifBlank { null },
                e.key == latest?.key && e.usual && e.techniqueKnown,
                com.programmesport.GoalFactSource(com.programmesport.GoalFactSourceType.ACTIVITY,e.activity))
        }
        return ProgressDetail("exercise:$exercise", name,
            latest?.let { "Meilleure série par séance, à la charge exacte de la dernière fois : ${Prescriptions.loadFr(it.key.load).replaceFirstChar { c -> c.lowercase() }}" } ?: "Aucune série de travail enregistrée",
            ProgressCharts.scene(points, { v -> if (latest?.bestReps != null) "${number(v)} rép." else HumanDuration.seconds(v.toLong(), HumanDuration.Precision.SECONDS) }, input.zone), rows,
            listOf("Une autre charge ou un autre matériel n'est jamais mélangé à cette courbe ; il reste dans la liste.",
                "Séries d'échauffement et de retour au calme exclues."))
    }

    // --- Tests -------------------------------------------------------------------------------

    private fun lowerIsBetter(p: TestProtocol) = p.guided?.mode == BenchmarkMode.RUN_TIME

    private fun testLines(input: ProgressInputs): List<ProgressLine> =
        input.tests.groupBy { it.protocol }.toList().sortedByDescending { (_, r) -> r.maxOf { it.at } }.mapNotNull { (id, results) ->
            val p = input.protocols.firstOrNull { it.id == id } ?: return@mapNotNull null
            val ordered = results.sortedBy { it.at }
            val latest = ordered.last()
            val previous = ordered.dropLast(1).lastOrNull { it.version == latest.version }
            ProgressLine("test:$id", ProgressDomain.TEST, p.name, ProgramsHub.value(p, latest.value), dateFr(latest.at, input.zone),
                previous?.let { "Précédent : ${ProgramsHub.value(p, it.value)} (${dateFr(it.at, input.zone)})" } ?: "Premier résultat de ce protocole",
                normalize(ordered.filter { it.version == latest.version }.takeLast(8).map { if (lowerIsBetter(p)) -it.value else it.value }))
        }

    fun testDetail(input: ProgressInputs, protocolId: String): ProgressDetail {
        val p = input.protocols.first { it.id == protocolId }
        val ordered = input.tests.filter { it.protocol == protocolId }.sortedBy { it.at }
        val version = ordered.lastOrNull()?.version
        val points = ordered.map { r ->
            val respected = r.respected && r.warmupDone
            ChartPoint(r.id, Instant.ofEpochMilli(r.at), r.value, ProgramsHub.value(p, r.value), dateFr(r.at, input.zone),
                listOfNotNull(if (r.version != version) "version ${r.version} du protocole" else null,
                    if (!r.respected) "conditions non respectées" else null, if (!r.warmupDone) "sans échauffement" else null).joinToString(" · ").ifBlank { null },
                comparable = r.version == version && respected)
        }
        val byId = points.associateBy { it.id }
        return ProgressDetail("test:$protocolId", p.name, ProgramsHub.measures(p),
            ProgressCharts.scene(points, { ProgramsHub.value(p, it) }, input.zone, lowerIsBetter = lowerIsBetter(p)),
            ordered.sortedByDescending { it.at }.map { r ->
                val point = byId.getValue(r.id)
                DetailRow(r.id, dateFr(r.at, input.zone), ProgramsHub.value(p, r.value),
                    listOfNotNull(r.context?.takeIf { it.isNotBlank() }, point.noteFr).distinct().joinToString(" · ").ifBlank { null },
                    point.comparable,com.programmesport.GoalFactSource(com.programmesport.GoalFactSourceType.TEST,r.id))
            },
            listOf("Seuls les résultats de la même version du protocole, conditions respectées, sont reliés."))
    }

    // --- Objectifs ---------------------------------------------------------------------------

    private fun goalLines(input: ProgressInputs): List<ProgressLine> = input.goals.mapNotNull { g ->
        val a = input.analyses[g.id] ?: return@mapNotNull null
        val latest = a.latest ?: return@mapNotNull null
        val p = input.protocols.firstOrNull { it.metric == g.metric }
        fun fmt(v: Double) = p?.let { ProgramsHub.value(it, v) } ?: "${number(v)} ${g.unit}".trim()
        val lower = g.lowerIsBetter ?: (p?.let(::lowerIsBetter) ?: false)
        ProgressLine("goal:${g.id}", ProgressDomain.GOAL, g.name, fmt(latest.value), dateFr(latest.at, input.zone),
            listOfNotNull(a.baseline?.let { "départ ${fmt(it.value)}" }, g.target?.let { "cible ${fmt(it)}" }).joinToString(" · ").ifBlank { null },
            normalize(a.facts.takeLast(8).map { if (lower) -it.point.value else it.point.value }))
    }

    fun goalDetail(input: ProgressInputs, goalId: String): ProgressDetail {
        val g = input.goals.first { it.id == goalId }
        val a = input.analyses[goalId]
        val p = input.protocols.firstOrNull { it.metric == g.metric }
        fun fmt(v: Double) = p?.let { ProgramsHub.value(it, v) } ?: "${number(v)} ${g.unit}".trim()
        val lower = g.lowerIsBetter ?: (p?.let(::lowerIsBetter) ?: false)
        val facts=a?.facts.orEmpty()
        fun pointId(index:Int,fact:com.programmesport.GoalFact)=fact.sourceProof?.let {"$goalId:source:${it.identity()}"} ?: "$goalId:$index"
        val ids=facts.mapIndexed(::pointId)
        val proofCounts=facts.mapNotNull {it.sourceProof}.groupingBy {it}.eachCount()
        val stable=facts.isNotEmpty() && facts.all {it.sourceProof!=null} && ids.distinct().size==ids.size
        val points = facts.mapIndexed { i, f ->
            ChartPoint(pointId(i,f), Instant.ofEpochMilli(f.point.at), f.point.value, fmt(f.point.value), dateFr(f.point.at, input.zone),
                f.source, comparable = f.point.context in setOf("normal", "test"), kind = if (f.point.observed) PointKind.MEASURED else PointKind.ESTIMATED)
        }
        return ProgressDetail("goal:$goalId", g.name, a?.explanation ?: "Aucune mesure comparable pour cet objectif",
            ProgressCharts.scene(points, ::fmt, input.zone, lowerIsBetter = lower, target = g.target),
            facts.mapIndexed { i, f -> DetailRow(pointId(i,f), dateFr(f.point.at, input.zone), fmt(f.point.value), "${f.source} · ${f.evidence}", true,
                f.sourceProof?.takeIf {proof -> proofCounts[proof]==1}) }.asReversed(),
            a?.dataIssues.orEmpty() + if(facts.any {it.sourceProof==null})listOf("La source exacte de certains repères n'est pas fournie ; aucune autre mesure ne la remplace.") else emptyList(),
            sourceIdentityStable=stable)
    }

    /** Normalise une petite trace (0..1, « mieux » vers le haut) ; vide sous deux points. */
    private fun normalize(values: List<Double>): List<Float> {
        if (values.size < 2) return emptyList()
        val lo = values.min(); val hi = values.max()
        return if (hi - lo < 1e-9) values.map { .5f } else values.map { ((it - lo) / (hi - lo)).toFloat() }
    }
}
