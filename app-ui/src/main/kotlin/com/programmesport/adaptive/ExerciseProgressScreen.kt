package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.programmesport.*

@Composable
fun ProgressScreen(
    state: Snapshot,
    pack: Pack,
    history: () -> Unit,
    newGoal: () -> Unit,
    editGoal: (Goal) -> Unit,
    measure: () -> Unit,
    exercise: (Exercise) -> Unit,
    tests: () -> Unit = {},
    /**
     * Corriger et supprimer une mesure à l'unité. Passés jusqu'à la vue générale plutôt que
     * laissés à leur valeur par défaut : deux chemins vers le même écran qui n'offrent pas
     * les mêmes actions est le défaut de structure que le cycle 0.38 a corrigé pour les
     * objectifs, et le reproduire ici serait le réintroduire ailleurs.
     */
    editMeasure: (Observation) -> Unit = {},
    deleteMeasure: (Observation) -> Unit = {},
    openHealth: () -> Unit = {},
    manageGoal: ((String) -> Unit)? = null,
    onInspectSource: ((com.programmesport.experience.ambition.ProofSource) -> Unit)? = null,
    readAmbitionFacts: (suspend () -> com.programmesport.chemin.c4.PathFacts)? = null,
    ambitionHeadRevisions: kotlinx.coroutines.flow.Flow<List<String>>? = null,
    readAmbitionRevision: (suspend () -> String)? = null,
    onOpenProgressSource: ((GoalProgressSourceLease)->Unit)? = null,
) {
    var section by rememberSaveable { mutableStateOf("summary") }
    val holder = rememberSaveableStateHolder()
    var requestedExercise by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(section == "summary", onBack = openHealth)
    androidx.activity.compose.BackHandler(section != "summary") { section = "summary" }
    Column(Modifier.fillMaxSize()) {
        if (section != "summary") TextButton({ section = "summary" }, Modifier.testTag("progress-back")) { Text("← Progrès") }

        holder.SaveableStateProvider(section) {
            when (section) {
                // Progrès 2027 (PROGRESS-2027) : faits de la période, lignes comparables, détails-instruments.
                // Repos et activité (§8) : le journal d'un côté, les nuits Santé de l'autre, après le rythme.
                "summary" -> Progress2027Host(pack, state, history, { section = it }, newGoal, tests, manageGoal,onOpenProgressSource) { period ->
                    ProgressRhythm(state, period)
                    ProgressRestActivity2027(state.activities, period, openHealth)
                }
                "body" -> BodyProgress2027(state.observations, measure, editMeasure, deleteMeasure, openHealth)
                "ambitions" -> ProgressAmbitionCapacities2027(state.goals, pack, onInspectSource = onInspectSource,
                    readAmbitionFacts = readAmbitionFacts, ambitionHeadRevisions = ambitionHeadRevisions,
                    readAmbitionRevision = readAmbitionRevision)
                "overview" ->
                    OverviewProgressScreen(state, pack, history, newGoal, editGoal, measure, editMeasure, deleteMeasure) {section="quality"}
                "quality" ->
                    QualityProgressScreen(state, pack, history) { id ->
                        requestedExercise = id
                        section = "exercise"
                    }
                "endurance" -> EnduranceProgressScreen(state, history)
                "capacities" -> CapacitiesScreen(state, pack,
                    { section = "body" }, openHealth,
                    { requestedExercise = it; section = "exercise" },
                    { section = "endurance" }, tests, tests)
                else ->
                    ExerciseProgressScreen(state, pack, history, exercise, requestedExercise) {
                        requestedExercise = null
                    }
            }
        }
    }
}

/** Répartition des sports et activités par semaine, pour la période déjà choisie.
 *  Le calendrier des jours est [com.programmesport.adaptive.ProgressRhythm2027] : celui-ci ne le redessine pas.
 *  Une semaine sans activité compte zéro ; elle n'est pas une donnée manquante. */
@Composable
private fun ProgressRhythm(state: Snapshot, period: com.programmesport.experience.progress.ProgressPeriod) {
    val zone = java.time.ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val today = java.time.LocalDate.now(zone)
    val all = state.activities.filter { ActivityFacts.isObserved(it) && it.at <= now }
    val first = all.minOfOrNull { com.programmesport.ActivityCivilTime.day(it, zone) } ?: today
    val start = period.days?.let { today.minusDays(it - 1) } ?: first
    val completed = all.filter { it.at >= start.atStartOfDay(zone).toInstant().toEpochMilli() }
    if (completed.isEmpty()) return
    SectionHeader("Tes sports sur la période")
    ProductSportDistribution(completed)
    SectionHeader("Activités par semaine")
    val byWeek = completed.groupBy { com.programmesport.ActivityCivilTime.day(it, zone).with(java.time.DayOfWeek.MONDAY) }
    // Une semaine sans activité enregistrée compte zéro : elle reste dans le graphe et le tableau.
    val weeks = generateSequence(byWeek.keys.min()) { it.plusWeeks(1) }.takeWhile { it <= byWeek.keys.max() }.toList()
    ProductChart(weeks.map { week -> val count = byWeek[week].orEmpty().size
        ProductChartPoint(week.toString(), week.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.FRENCH)),
            count.toDouble(), if (count == 1) "1 activité enregistrée" else "$count activités enregistrées", week.atStartOfDay(zone).toInstant().toEpochMilli()) },
        "activités / semaine", bars = true, tag = "progress-consistency")
}

fun contextLabel(value: String) =
    when (value) {
        "normal" -> "Habituel"
        "calibration" -> "Prise de repères"
        "light" -> "Allégé volontairement"
        "pain" -> "Douleur"
        "return" -> "Reprise"
        "illness" -> "Maladie / récupération"
        else -> value
    }

@Composable
fun ExerciseProgressScreen(
    state: Snapshot,
    pack: Pack,
    history: () -> Unit,
    openExercise: (Exercise) -> Unit,
    requestedExercise: String? = null,
    requestHandled: () -> Unit = {},
) {
    val now = System.currentTimeMillis()
    val ids =
        state.activities
            .flatMap { it.sets }
            .filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
            .map { it.exercise }
            .toSet()
    val exercises = pack.exercises.filter { it.id in ids }.sortedBy { it.fr }
    var chosen by rememberSaveable { mutableStateOf(exercises.firstOrNull()?.id ?: "") }
    LaunchedEffect(requestedExercise) {
        requestedExercise?.let { id ->
            if (exercises.any { it.id == id }) chosen = id
            requestHandled()
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf("90") }
    var usualOnly by rememberSaveable { mutableStateOf(false) }
    var selectedActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var chartActivity by rememberSaveable { mutableStateOf<String?>(null) }
    val exercise = exercises.find { it.id == chosen } ?: exercises.firstOrNull()
    Page("Progrès par exercice", "Travail principal, tronc et mobilité ; échauffements séparés.") {
        Secondary("Consulter et corriger le journal", history)
        if (exercise == null) {
            Empty(
                "Aucun travail enregistré pour le moment. Les séances terminées apparaîtront ici sans ajouter de performance fictive."
            )
        } else {
            Field("Rechercher un exercice réalisé", query, { query = it })
            Choose(
                "Exercice suivi",
                exercise.id,
                exercises
                    .filter {
                        it.id == exercise.id ||
                            searchText(it.fr + " " + it.en).contains(searchText(query))
                    }
                    .associate { it.id to it.fr },
            ) {
                chosen = it
            }
            SignatureSurface(SignatureTone.CALM) {
                Overline("Repères par exercice")
                Text(exercise.fr, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text("Retrouve tes séances, compare tes résultats et relis la technique du geste.", style = MaterialTheme.typography.bodyLarge)
                ExerciseDetailsTag { openExercise(exercise) }
            }
            val all = ExerciseProgress.exposures(state.activities, exercise.id, now)
            val keys = all.map { it.key }.distinct()
            var selectedLoad by
                rememberSaveable(exercise.id) {
                    mutableStateOf(all.lastOrNull()?.key?.toString() ?: "")
                }
            val key = keys.find { it.toString() == selectedLoad } ?: keys.lastOrNull()
            if (key != null) {
                fun label(k: ExerciseLoad): String {
                    val equipment =
                        state.input(pack).equipment.find { it.id == k.load.equipment }?.name
                    return k.load.label() +
                        (equipment?.let { " · $it" } ?: "") +
                        (if (k.perSide) " · par côté" else "")
                }
                Choose(
                    "Charge et matériel comparés",
                    key.toString(),
                    keys.associate { it.toString() to label(it) },
                ) {
                    selectedLoad = it
                }
                Empty(
                    "Chaque charge, matériel et convention restent séparés. Les répétitions par côté ne sont pas additionnées aux répétitions bilatérales."
                )
                Choose(
                    "Période",
                    period,
                    linkedMapOf(
                        "28" to "28 jours",
                        "90" to "90 jours",
                        "365" to "1 an",
                        "all" to "Tout l’historique",
                    ),
                ) {
                    period = it
                }
                FilterChip(
                    usualOnly,
                    { usualOnly = !usualOnly },
                    label = { Text("Contexte habituel uniquement") },
                )
                val matching = all.filter { it.key == key }
                val days = period.toIntOrNull()
                val rows = matching.filter {
                    (days == null || now - it.at <= days * 86400000L) && (!usualOnly || it.usual)
                }
                if (rows.isEmpty())
                    Empty(
                        "Aucun réalisé sur cette période et dans ce contexte. Une donnée absente reste inconnue."
                    )
                else {
                    var metric by
                        rememberSaveable(exercise.id) {
                            mutableStateOf(PerformanceMetric.REPS.name)
                        }
                    val availableMetrics =
                        PerformanceMetric.entries
                            .filter { m -> matching.any { m.value(it) != null } }
                            .ifEmpty { listOf(PerformanceMetric.REPS) }
                    val activeMetric =
                        availableMetrics.find { it.name == metric }
                            ?: availableMetrics.firstOrNull()
                    if (activeMetric != null) {
                        Choose(
                            "Indicateur",
                            activeMetric.name,
                            availableMetrics.associate { it.name to it.label },
                        ) {
                            metric = it
                        }
                        val unit = activeMetric.unit + if (key.perSide) " par côté" else ""
                        fun value(e: ExerciseExposure) = activeMetric.value(e)
                        val points = rows.mapNotNull { row ->
                            value(row)?.let { Point(row.at, it) }
                        }
                        Panel(activeMetric.label) {
                            val last = rows.last()
                            Text(
                                "Dernier réalisé · ${value(last)?.let(::number) ?: "inconnu"} $unit",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Empty("${date(last.at)} · ${last.sets.size} séries · ${label(key)}")
                            if (points.isNotEmpty()) {
                                val low = points.minOf { it.value }
                                val high = points.maxOf { it.value }
                                Text(
                                    if (low == high) "Valeur sur la période : ${number(low)} $unit"
                                    else "Valeurs : ${number(low)} à ${number(high)} $unit",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                ProductChart(rows.map { row -> ProductChartPoint(
                                    row.activity, date(row.at), value(row),
                                    "${value(row)?.let(::number) ?: "inconnu"} $unit · ${row.sets.size} séries · ${contextLabel(row.activityContext)}", row.at)
                                }, unit, tag = "exercise-progress-chart", onInspect = { point -> chartActivity = point.id })
                                chartActivity?.takeIf { id -> rows.any {it.activity==id} }?.let { id ->
                                    TextButton({selectedActivity=id}) {Text("Explorer la séance sélectionnée")}
                                }
                            }
                            Empty(
                                "Valeurs déclarées en $unit. Une hausse de volume seule ne prouve pas un gain de capacité ; les contextes restent indiqués ci-dessous."
                            )
                        }
                        PerformanceReferences(
                            PerformanceReview.build(
                                state.activities,
                                exercise.id,
                                key,
                                activeMetric,
                                now,
                            ),
                            activeMetric,
                            key,
                            state.activities,
                            pack,
                        )
                    }
                    val latest = matching.last()
                    latest.target?.let { target ->
                        val restricted =
                            state.pain.any { p ->
                                p.status != "resolved" &&
                                    (p.until == null || p.until!! > now) &&
                                    (p.redFlag ||
                                        BodyLocation.affects(p.zone, exercise.zones) ||
                                        "no_heavy" in p.rules ||
                                        ("no_overhead" in p.rules && exercise.overhead))
                            }
                        val advice =
                            Progression.advise(
                                target,
                                state.activities,
                                state.input(pack).equipment.find { it.id == target.load.equipment },
                                now,
                                restricted,
                                pack.policy,
                            )
                        Panel("Repère pour une prochaine séance") {
                            if (advice.changed)
                                Text(
                                    "Palier envisageable · ${advice.load.label()}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            Text(advice.reason)
                            if (
                                advice.changed &&
                                    all.filter { it.activity in advice.evidence }
                                        .any { row -> row.sets.any { it.realRest == null } }
                            )
                                Empty(
                                    "Repos réels partiellement inconnus : la comparaison repose sur les repos prescrits et les résultats déclarés."
                                )
                            Empty(
                                "Ce repère ne modifie aucune séance. Les contraintes du jour doivent être vérifiées avant toute nouvelle prescription."
                            )
                        }
                    }
                    Panel("Séances et contextes") {
                        rows.takeLast(30).asReversed().forEach { row ->
                            Text(date(row.at), style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${row.sets.size} séries · " +
                                    listOfNotNull(
                                            row.totalReps?.let { "$it rép." },
                                            row.totalSeconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
                                            row.totalDistance?.let { "${number(it)} m" },
                                        )
                                        .joinToString(" · ") +
                                    if (key.perSide) " par côté" else ""
                            )
                            val contexts =
                                (listOf(row.activityContext) + row.sets.map { it.context })
                                    .distinct()
                                    .filter { it != "normal" }
                                    .ifEmpty { listOf("normal") }
                            Empty(contexts.joinToString(" · ", transform = ::contextLabel))
                            val margins = row.sets.mapNotNull { it.rir }
                            Empty(
                                if (margins.size == row.sets.size)
                                    "RIR déclarés : ${margins.joinToString(" / ")}"
                                else "RIR partiellement ou totalement inconnu"
                            )
                            TextButton({selectedActivity=row.activity}) {Text("Voir cette séance et ses sources")}
                            HorizontalDivider()
                        }
                        if (rows.size > 30)
                            Empty(
                                "Les 30 dernières séances sont listées ; la courbe couvre toute la période choisie."
                            )
                    }
                }
            }
        }
    }
    selectedActivity?.let { id -> state.activities.firstOrNull {it.id==id}?.let { activity ->
        ActivityRecordDetails(activity, pack) { selectedActivity=null }
    } }
}
