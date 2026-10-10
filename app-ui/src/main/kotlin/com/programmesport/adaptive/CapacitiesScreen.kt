package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.healtharchive.HealthDataFiles
import com.programmesport.healtharchive.HealthDataStore
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.*

/** A dated fact is not a fitness score. No normalization across unlike measures or movements. */
internal data class CapacityFact(val id: String, val label: String, val value: String, val at: Long,
    val source: String, val context: String? = null, val activity: String? = null,
    val exercise: String? = null, val timeLabel: String? = null)

internal data class CapacityFacts(val body: List<CapacityFact>, val cardio: List<CapacityFact>,
    val strength: List<CapacityFact>, val endurance: List<CapacityFact>, val mobility: List<CapacityFact>)

/** Reads only current materialized facts, preserving source/origin/unit and excluding future data. */
internal fun capacityFacts(state: Snapshot, pack: Pack, now: Long): CapacityFacts {
    fun observations(names: Set<String>) = state.observations.filter {
        it.metric in names && it.at <= now && it.value.isFinite() && it.value >= 0
    }.groupBy { listOf(it.metric, it.unit, it.source.name, it.source.origin.name) }.values.map { rows ->
        val item = rows.maxWith(compareBy<Observation> { it.at }.thenBy { it.id })
        CapacityFact(item.id, metrics[item.metric]?.first ?: item.metric,
            "${number(item.value)} ${item.unit}", item.at,
            "${item.source.name} · ${capacityOrigin(item.source.origin)}", item.context)
    }.sortedByDescending { it.at }
    val completed = state.activities.filter { it.state == ActivityState.COMPLETED && it.at <= now }
        .distinctBy { it.id }
    fun source(activity: Activity) = activity.sources.map { it.name }.distinct().joinToString(" · ")
        .ifBlank { "Source non précisée" }
    val strength = completed.flatMap { activity -> activity.sets.filter { result ->
        result.block in setOf(Block.MAIN, Block.CORE) && result.at <= now && ResultValidation.valid(result) &&
            pack.exercises.any { it.id == result.exercise && it.type !in setOf("mobility", "cardio") }
    }.map { result -> activity to result } }.groupBy { (_, result) ->
        Triple(result.exercise, result.load, result.perSide)
    }.values.map { rows ->
        val (activity, result) = rows.maxWith(compareBy<Pair<Activity, SetResult>> { it.second.at }.thenBy { it.second.id })
        CapacityFact(result.id, pack.exercises.first { it.id == result.exercise }.fr,
            listOfNotNull(result.reps?.let { "$it rép." }, result.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
                result.distanceM?.let { "${number(it)} m" }).joinToString(" · ") +
                " · ${result.load.label()}" + if (result.perSide) " par côté" else "",
            result.at, source(activity), "${contextLabel(activity.context)} · " + when (result.techniqueOk) {
                true -> "technique confirmée"; false -> "technique à revoir"; null -> "technique inconnue"
            }, activity.id, result.exercise)
    }.sortedByDescending { it.at }
    val endurance = listOf("run", "ruck").mapNotNull { sport ->
        EnduranceProgress.build(completed, sport, now).latest?.let { row ->
            val activity = completed.first { it.id == row.activity }
            CapacityFact(activity.id, if (sport == "run") "Dernière course" else "Dernière marche chargée",
                if (row.reviewRequired) "Activité à relire · valeurs non comparées" else listOfNotNull(row.distanceM?.let { "${number(it / 1000)} km" },
                    row.durationSeconds?.let { "${HumanDuration.seconds(it.toLong())}" },
                    row.paceSecondsPerKm?.let { endurancePace(it) },
                    row.carriedKg?.let { "${number(it)} kg portés" }).joinToString(" · ")
                    .ifBlank { "Distance et durée inconnues" }, row.at, source(activity), contextLabel(row.context), activity.id,
                timeLabel = activityDateLabel(activity))
        }
    }.sortedByDescending { it.at }
    val mobility = completed.filter { activity -> activity.sport == "mobility" || activity.sets.any { result ->
        result.block == Block.MOBILITY && ResultValidation.valid(result) && result.at <= now
    } }.sortedByDescending { it.at }.map { activity ->
        CapacityFact(activity.id, "Pratique de mobilité", activity.duration?.let { "${HumanDuration.seconds(it.toLong())} renseignées" }
            ?: "Durée non renseignée", activity.at, source(activity), contextLabel(activity.context), activity.id,
            timeLabel = activityDateLabel(activity))
    }
    return CapacityFacts(observations(setOf("weight", "fat", "fat_pct", "muscle", "muscle_pct", "water", "water_pct", "waist")),
        observations(setOf("rhr", "hrv")), strength, endurance, mobility)
}

private fun capacityOrigin(origin: Origin) = when (origin) {
    Origin.MANUAL -> "saisie manuelle"; Origin.MEASURED -> "mesure d’appareil"; Origin.IMPORTED -> "import"
    Origin.ASSISTANT -> "déclaré via l’Assistant"; Origin.ESTIMATED -> "estimation"; Origin.CALCULATED -> "calcul"
}

@Composable internal fun CapacitiesScreen(state: Snapshot, pack: Pack, openBody: () -> Unit,
    openCardio: () -> Unit, openExercise: (String?) -> Unit, openEndurance: () -> Unit,
    openMobility: () -> Unit, tests: () -> Unit, dataOverride: HealthDataStore? = null) {
    val now = System.currentTimeMillis()
    val facts = remember(state.observations, state.activities, pack, now / 60_000) { capacityFacts(state, pack, now) }
    var selectedActivity by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val window = context.healthActivity()?.window
    DisposableEffect(window) { val release = HealthWindowPrivacy.acquire(window); onDispose { release() } }
    var cardio by remember { mutableStateOf<List<CapacityFact>?>(null) }
    var healthFailed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(dataOverride, retry) {
        healthFailed = false; cardio = null
        try {
            val data = withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
            cardio = readTodayHealthSignals(data, Instant.ofEpochMilli(now), ZoneId.systemDefault())
                .filter { it.key.startsWith("resting_heart_rate|") || it.key.startsWith("heart_rate|") }
                .map { CapacityFact(it.key, it.label, it.value, it.at.toEpochMilli(), it.source) }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; healthFailed = true }
    }
    Page("Forme et capacités", "Cinq dimensions. Des repères réels, chacun à sa juste place.") {
        SignatureSurface(SignatureTone.AURORA, Modifier.testTag("capacities-summary")) {
            Overline("Vos repères personnels")
            Text("Un profil, plusieurs dimensions.", style = MaterialTheme.typography.displaySmall)
            Text("Poids, cardio, résultats musculaires et endurance se lisent séparément. Chaque repère ouvre son historique et ses sources.", style = MaterialTheme.typography.bodyLarge)
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .65f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Indice global non fourni", Modifier.testTag("capacities-global-unavailable"), style = MaterialTheme.typography.titleMedium)
                    Text("Aucun score global vérifiable n’est disponible dans ces repères. Les indices du moteur d’entraînement restent dans leur propre analyse.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        CapacityDimension("body", "Corps", "Composition et mesures", SportIcons.Body, facts.body,
            "Aucune mesure corporelle renseignée", "Les mesures restent séparées par source, unité et nature déclarée.", openBody,
            onFact = { openBody() })
        CapacityDimension("cardio", "Cardio", "Signaux fournis et mesures déclarées", SportIcons.Progress,
            (cardio.orEmpty() + facts.cardio).sortedByDescending { it.at },
            if (healthFailed) "Lecture des signaux indisponible" else if (cardio == null) "Lecture des signaux récents…" else "Aucun repère cardio récent reçu",
            "Une fréquence cardiaque est une observation datée ; elle ne mesure pas seule votre capacité cardiovasculaire.", openCardio,
            onFact = { openCardio() }, extra = {
                if (healthFailed) TextButton({ retry++ }, Modifier.testTag("capacities-cardio-retry")) { Text("Réessayer les signaux") }
                else if (cardio == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            })
        CapacityDimension("strength", "Force", "Résultats par mouvement", SportIcons.Library, facts.strength,
            "Aucun résultat musculaire enregistré", "Une série reste liée à son exercice, sa charge et sa technique. Aucun maximum actuel n’est déduit de ce résumé.",
            { openExercise(null) }, onFact = { fact -> fact.exercise?.let { openExercise(it) } })
        CapacityDimension("endurance", "Endurance", "Course et marche chargée", SportIcons.Routes, facts.endurance,
            "Aucune activité d’endurance enregistrée", "Distance, durée, allure, contexte et charge portée restent distincts. Les comparaisons demandent des activités comparables.",
            openEndurance, onFact = { selectedActivity = it.activity })
        CapacityDimension("mobility", "Souplesse", "Amplitude et pratique de mobilité", SportIcons.Body, facts.mobility,
            "Amplitude non mesurée", "Aucun test d’amplitude standardisé n’est disponible dans le catalogue actuel. Les pratiques ci-dessous ne constituent pas un score de souplesse.",
            openMobility, onFact = { selectedActivity = it.activity })
        ListRow("", "Tests et repères mesurés", "Protocoles, conditions et résultats datés", icon = SportIcons.Tests,
            modifier = Modifier.testTag("capacities-tests"), onClick = tests)
    }
    selectedActivity?.let { id -> state.activities.firstOrNull { it.id == id }?.let { activity ->
        ActivityRecordDetails(activity, pack) { selectedActivity = null }
    } }
}

@Composable private fun CapacityDimension(key: String, title: String, subtitle: String, icon: ImageVector,
    facts: List<CapacityFact>, unavailable: String, explanation: String, open: () -> Unit,
    onFact: (CapacityFact) -> Unit, extra: @Composable ColumnScope.() -> Unit = {}) {
    var count by rememberSaveable(key) { mutableIntStateOf(3) }
    SignatureSurface(SignatureTone.CALM, Modifier.testTag("capacity-$key")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (facts.isEmpty()) Text(unavailable, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.testTag("capacity-$key-unavailable"))
        facts.take(count).forEach { fact ->
            Surface(onClick = { onFact(fact) }, modifier = Modifier.fillMaxWidth().testTag("capacity-$key-fact-${fact.id}"),
                shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .8f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(fact.label, style = MaterialTheme.typography.labelLarge)
                    Text(fact.value, style = MaterialTheme.typography.titleLarge)
                    Text(fact.timeLabel ?: date(fact.at), Modifier.testTag("capacity-$key-fact-time-${fact.id}"), style = MaterialTheme.typography.bodySmall)
                    fact.context?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text(fact.source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (count < facts.size) TextButton({ count += 12 }) { Text("Afficher d’autres repères (${facts.size - count})") }
        Text(explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        extra()
        TextButton(open, Modifier.testTag("capacity-$key-open")) { Text("Explorer $title →") }
    }
}
