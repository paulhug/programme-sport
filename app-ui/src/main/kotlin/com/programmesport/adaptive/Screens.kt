package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.journal.ActivityOutcome
import java.time.Clock
import java.util.UUID

@Composable
fun OverviewProgressScreen(
    state: Snapshot,
    pack: Pack,
    history: () -> Unit,
    newGoal: () -> Unit,
    editGoal: (Goal) -> Unit,
    measure: () -> Unit,
    editMeasure: (Observation) -> Unit = {},
    deleteMeasure: (Observation) -> Unit = {},
    openQualities: () -> Unit = {},
) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var source by rememberSaveable(opened) { mutableStateOf<String?>(null) }
    val goal = state.goals.firstOrNull { it.id == opened }
    if (goal != null) {
        androidx.activity.compose.BackHandler { opened = null }
        val now = System.currentTimeMillis()
        val calculation = computed(state.entries, goal, now/60000) {
            GoalProgress.series(pack, goal, state.input(pack), state.tests, state.observations, now)
        }
        Page(goal.name, "Progression observée · chaque source garde sa propre série") {
            Secondary("Revenir aux objectifs et mesures") { opened = null }
            SignatureSurface(SignatureTone.CALM) {
                Overline("Votre objectif · ${goalLabel(goal.status)}")
                Text(goal.name, style=MaterialTheme.typography.headlineLarge)
                Text(goal.target?.let { "Cible : ${number(it)} ${goal.unit}" } ?: "Sans cible chiffrée", style=MaterialTheme.typography.titleMedium)
                goal.deadline?.let { Empty("Échéance choisie : ${GoalDates.display(it)}") }
                Secondary("Modifier cet objectif") {editGoal(goal)}
            }
            val sources = calculation.value
            if(sources==null) {
                calculation.error?.let { EmptyState(SportIcons.Progress,"Analyse indisponible",it) }
                    ?: run { LinearProgressIndicator(Modifier.fillMaxWidth()); Empty("Lecture des repères comparables…") }
            } else {
                val chosen=sources.firstOrNull {it.id==source} ?: sources.firstOrNull()
                if(chosen==null) EmptyState(SportIcons.Progress,"Aucune source exploitable","Les sources réellement enregistrées apparaîtront ici sans compléter les valeurs absentes.")
                else {
                    Choose("Source suivie pour ${goal.name}",chosen.id,sources.associate {it.id to it.label}) {source=it}
                    Empty("Changer de source ne mélange ni les tests guidés, ni les séries de travail, ni les mesures déclarées.")
                    GoalAnalysisPanel(chosen.review)
                }
            }
        }
        return
    }
    Page("Votre progression", "Les mesures observées restent distinctes des estimations.") {
        SignatureSurface(SignatureTone.CALM) {
            Overline("Objectifs et mesures")
            Text("Des repères pour avancer.",style=MaterialTheme.typography.displaySmall)
            Text("${state.goals.size} objectifs enregistrés · ${state.observations.size} mesures datées",style=MaterialTheme.typography.bodyLarge)
            WideButton("Consulter le journal",onClick=history)
            Secondary("Ajouter une mesure",measure)
        }
        ObservationProgressPanel(state.observations,editMeasure,deleteMeasure)
        SectionHeader("Objectifs")
        if(state.goals.isEmpty()) EmptyState(SportIcons.Goals,"Un prochain cap à choisir","Ajoutez un objectif mesurable ou une intention d’entretien.")
        state.goals.sortedByDescending {it.modified}.forEach { goal ->
            Card(onClick={opened=goal.id},modifier=Modifier.fillMaxWidth().testTag("progress-goal-${goal.id}"),shape=RoundedCornerShape(26.dp),
                colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Overline(goalLabel(goal.status))
                    Text(goal.name,style=MaterialTheme.typography.headlineSmall)
                    Text("Priorité ${ProgrammingPriority.from(goal.priority).label}",color=Tokens.priorityColor(ProgrammingPriority.from(goal.priority)))
                    if(RunningGoals.protocol(pack,goal)!=null) RunningGoalFacts(goal,pack,state.tests)
                    else Text(goal.target?.let {"Cible : ${number(it)} ${goal.unit}"} ?: "Sans cible chiffrée")
                    goal.baseline?.let {Empty("Référence initiale : ${number(it)} ${goal.unit}"+(goal.baselineAt?.let {at -> " · ${date(at)}"} ?: ""))}
                    goal.deadline?.let {Empty("Échéance choisie : ${GoalDates.display(it)}")}
                    Text("Explorer les repères, tendances et sources",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                    TextButton({editGoal(goal)}) {Text("Modifier cet objectif")}
                }
            }
        }
        WideButton("Ajouter un objectif",onClick=newGoal)
        ListRow("","Équilibre des qualités","Contributions des activités · résultats par mouvement · indices du modèle",icon=SportIcons.Progress,onClick=openQualities)
        Empty("Les indices du modèle expliquent la sélection des séances ; ils ne mesurent pas votre état de santé.")
    }
}

fun goalLabel(s: GoalStatus) =
    when (s) {
        GoalStatus.ACTIVE -> "Actif"
        GoalStatus.MAINTAIN -> "Entretien"
        GoalStatus.PAUSED -> "En pause"
        GoalStatus.COMPLETE -> "Atteint"
        GoalStatus.ABANDONED -> "Abandonné"
        GoalStatus.ARCHIVED -> "Archivé"
    }

/** Legacy callers share the same exact, tactile chart as metric details. */
@Composable
fun TrendChart(points: List<Point>) {
    val chronological = remember(points) { points.sortedBy { it.at } }
    ProductChart(chronological.mapIndexed { index, point ->
        ProductChartPoint("${point.at}:$index", date(point.at), point.value,
            "${number(point.value)} · ${contextLabel(point.context)} · ${if (point.observed) "observé" else "estimé"}", point.at)
    }, "valeur déclarée", tag = "progress-trend")
}

@Composable
fun HistoryScreen(
    state: Snapshot,
    vm: AppModel,
    back: () -> Unit,
    edit: (Activity) -> Unit,
    preview: (Plan) -> Unit,
) {
    var count by rememberSaveable { mutableIntStateOf(30) }
    var query by rememberSaveable { mutableStateOf("") }
    var sport by rememberSaveable { mutableStateOf("all") }
    val displayZone = java.time.ZoneId.systemDefault()
    val matching = remember(state.activities, query, sport, displayZone) {
        val words = searchText(query).split(' ').filter { it.isNotBlank() }
        state.activities.filter { activity ->
            val day = ActivityCivilTime.at(activity, displayZone)
            val haystack = searchText(listOf(sports[activity.sport], activity.notes, activityDateLabel(activity), day.toLocalDate().toString(),
                day.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRENCH)),
                activity.sources.joinToString { it.name }, activity.sets.joinToString { row -> vm.pack.exercises.find { it.id == row.exercise }?.fr.orEmpty() }).joinToString(" "))
            (sport == "all" || activity.sport == sport) && words.all(haystack::contains)
        }.sortedByDescending { it.at }
    }
    var deleting by remember { mutableStateOf<Activity?>(null) }
    var inspectedActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var correctingBenchmark by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Journal", "Votre histoire sportive, activité par activité.") {
        Secondary("Revenir à la progression", back)
        SignatureSurface(SignatureTone.CALM) {
            Overline("LE JOURNAL SPORTIF")
            Text("${state.activities.size}", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            Text("activités enregistrées", style = MaterialTheme.typography.titleMedium)
            Text("Recherchez une séance, retrouvez ses résultats, corrigez vos repères.", style = MaterialTheme.typography.bodyMedium)
        }
        if (state.activities.isEmpty()) EmptyState(SportIcons.Archive, "Aucune activité enregistrée", "Vos séances réalisées ou prévues apparaîtront ici.")
        OutlinedTextField(query, { query = it; count = 30 }, label = { Text("Sport, exercice, date, source ou note…") }, modifier = Modifier.fillMaxWidth().testTag("activity-history-search"))
        Choose("Sport", sport, linkedMapOf("all" to "Tous les sports") + state.activities.map { it.sport }.distinct().associateWith { sportName(it) }) { sport = it; count = 30 }
        Text("${matching.size} activités trouvées", style = MaterialTheme.typography.labelLarge)
        matching.take(count)
            .forEachIndexed { index, a ->
                val month = ActivityCivilTime.at(a).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRENCH))
                val previous = matching.getOrNull(index - 1)?.let { old -> ActivityCivilTime.at(old).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRENCH)) }
                if (month != previous) Overline(month)
                key(a.id) {
                Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(SportIcons.Today, null, tint = MaterialTheme.colorScheme.primary)
                        Text(sportName(a.sport), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Text(
                            listOfNotNull(
                                ActivityOutcome.of(a.state.name)?.titleFr ?: ActivityFacts.shortFr(a.state),
                                ActivityOutcome.CORRECTED_FR.takeIf { a.corrected },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.testTag("activity-history-state-${a.id}"),
                        )
                    }
                    Text(activityDateLabel(a), Modifier.testTag("activity-history-time-${a.id}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({deleting=a},Modifier.testTag("activity-list-delete-${a.id}")) {Text("Supprimer cette activité")}
                    if (a.reviewState == ReviewState.TO_REVIEW || a.conflicts.isNotEmpty()) Text(
                        if (a.conflicts.isNotEmpty()) "Valeurs source en conflit · activité à relire" else "Activité à relire · données à vérifier",
                        Modifier.testTag("activity-history-review-${a.id}"), color = MaterialTheme.colorScheme.tertiary,
                        style = MaterialTheme.typography.labelLarge)
                    Text(
                        listOfNotNull(
                                a.duration?.let { "${HumanDuration.seconds(it.toLong())}" },
                                a.distanceM?.let { "${number(it/1000)} km" },
                                a.rpe?.let { "RPE ${number(it)}" },
                            )
                            .joinToString(" · ")
                            .ifBlank { "Durée, distance et RPE inconnus" }
                    )
                    a.notes?.let { Text(it) }
                    Empty(a.sources.joinToString(" · ") { it.name })
                    TextButton({ inspectedActivity = a.id }, Modifier.testTag("activity-history-detail-${a.id}")) {
                        Text("Voir l’activité et ses sources")
                    }
                    if (a.sets.isNotEmpty()) {
                        var expanded by remember { mutableStateOf(false) }
                        TextButton({ expanded = !expanded }) {
                            Text(
                                "${a.sets.size} séries ou étapes · " +
                                    if (expanded) "masquer" else "détails"
                            )
                        }
                        if (expanded)
                            a.sets.forEach { r ->
                                Text(
                                    "${blockLabel(r.block)} · ${vm.pack.exercises.find{it.id==r.exercise}?.fr?:r.exercise} : " +
                                        listOfNotNull(
                                                r.reps?.let { "$it rép." },
                                                r.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
                                                r.distanceM?.let { "${number(it)} m" },
                                            )
                                            .joinToString(" · ") +
                                        (if (r.perSide) " par côté" else "") +
                                        " · ${r.load.label()} · RIR ${r.rir?.toString()?:"inconnu"}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                    }
                    state.sessions
                        .find { it.id == a.id }
                        ?.let { guided ->
                            if (guided.plan.calibration) CalibrationSummary(guided.plan, a)
                            SessionCorrections(vm, guided, closed = true)
                            if (state.live == null)
                                Secondary("Préparer la suite de cette séance") {
                                    vm.prepareNext(guided.id, preview)
                                }
                        }
                    if (state.benchmarks.any { it.id == a.id }) {
                        if (state.benchmarks.any { it.id == a.id && it.result != null })
                            Secondary("Corriger le score du test") { correctingBenchmark = a.id }
                    } else Secondary("Corriger les informations") { edit(a) }
                }
                }
                }
            }
        if (count < matching.size) Secondary("Afficher les 30 suivantes") { count += 30 }
    }
    inspectedActivity?.let { id -> state.activities.firstOrNull { it.id == id }?.let { activity ->
        ActivityRecordDetails(activity, vm.pack) { inspectedActivity = null }
    } }
    state.benchmarks
        .find { it.id == correctingBenchmark }
        ?.let { BenchmarkCorrectionDialog(vm, it) { correctingBenchmark = null } }
    deleting?.let { a ->
        Confirm(
            "Supprimer cette activité ?",
            "Elle sera exclue des calculs. Une trace de correction restera dans l’export du journal.",
            "Supprimer",
            { deleting = null },
        ) {
            vm.deleteWorkout(a.id)
            deleting = null
        }
    }
}

@Composable
fun LibraryScreen(
    vm: AppModel,
    state: Snapshot,
    exercise: (Exercise) -> Unit,
    plan: (Plan) -> Unit,
    builder: () -> Unit,
    equipment: (Equipment) -> Unit,
    requestedSection: String = "exercises",
    onSection: (String) -> Unit = {},
    tests: () -> Unit = {},
) {
    var section by rememberSaveable(requestedSection) { mutableStateOf(requestedSection) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                section == "exercises",
                { section = "exercises"; onSection(section) },
                label = { FitText("Exercices", MaterialTheme.typography.labelLarge, minScale = .5f) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
            FilterChip(
                section == "equipment",
                { section = "equipment"; onSection(section) },
                label = { FitText("Matériel", MaterialTheme.typography.labelLarge, minScale = .5f) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open-equipment"),
            )
            FilterChip(
                section == "glossary",
                { section = "glossary"; onSection(section) },
                label = { FitText("Lexique", MaterialTheme.typography.labelLarge, minScale = .5f) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open-glossary"),
            )
        }
        TextButton(tests, Modifier.fillMaxWidth().testTag("library-running-tests")) {
            Text("Course et tests · Luc Léger, Cooper, distances")
        }
        val stateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        stateHolder.SaveableStateProvider(section) {
            when (section) {
                "glossary" -> GlossaryScreen(vm.pack, exercise)
                "equipment" -> EquipmentScreen(vm, state, equipment)
                else -> ExerciseCatalogueScreen(vm, state, exercise, plan, builder)
            }
        }
    }
}

@Composable
fun EquipmentScreen(vm: AppModel, state: Snapshot, edit: (Equipment) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyConfirmed by rememberSaveable { mutableStateOf(false) }
    val equipment = state.input(vm.pack).equipment
    Page("Matériel disponible", "Votre terrain de jeu, vos réglages, vos charges.") {
        SignatureSurface(SignatureTone.CALM) {
            Overline("VOTRE ÉQUIPEMENT")
            Text("${equipment.count { it.confirmed }}", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            Text("matériels confirmés sur ${equipment.size}", style = MaterialTheme.typography.titleMedium)
            Text("Ouvrez une fiche pour vérifier les charges et les réglages disponibles.", style = MaterialTheme.typography.bodyMedium)
        }
        Field("Rechercher un matériel", query, { query = it })
        FilterChip(onlyConfirmed, { onlyConfirmed = !onlyConfirmed }, label = { Text("Confirmé uniquement") })
        val filtered = equipment.filter { (!onlyConfirmed || it.confirmed) && searchText(it.name).contains(searchText(query)) }
        if (filtered.isEmpty()) EmptyState(SportIcons.Settings, "Aucun matériel trouvé", "Essayez un autre mot ou désactivez le filtre.")
        filtered.forEach { item ->
            Card(onClick = { edit(item) }, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(SportIcons.Settings, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.name + if (item.confirmed) " · confirmé" else " · à confirmer", style = MaterialTheme.typography.titleMedium)
                        item.rangeLabel()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (item.kind == LoadKind.BODYWEIGHT) Text("Poids du corps", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("→", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun ExerciseCatalogueScreen(
    vm: AppModel,
    state: Snapshot,
    exercise: (Exercise) -> Unit,
    plan: (Plan) -> Unit,
    builder: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var family by rememberSaveable { mutableStateOf("all") }
    val recommendation = remember(state.entries, vm.pack) { Engine(vm.pack, Clock.systemUTC()).recommend(state.input(vm.pack)) }
    // Bibliothèque 2027 (refonte du 26/10) : la recherche d'abord, les familles en puces qu'on fait défiler, les fiches en
    // galerie de deux colonnes où le geste (croquis) se voit avant le texte ; les séances compatibles en carrousel.
    val u = universe(Universe.TRAINING)
    Page("Exercices", "${vm.pack.exercises.size} fiches consultables sans connexion.") {
        Field("Rechercher en français ou en anglais", query, { query = it })
        val families = remember(vm.pack) { vm.pack.exercises.flatMap { it.families }.distinct().sorted() }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("all") + families).forEach { key ->
                val active = family == key
                FilterChip(active, { family = key }, label = { Text(if (key == "all") "Toutes" else key) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = u.accent, selectedLabelColor = u.onAccent),
                    modifier = Modifier.heightIn(min = 40.dp).testTag("exercise-family-$key"))
            }
        }
        val matching = vm.pack.exercises.filter { e -> ContentSearch.matches(query, listOf(e.fr, e.en) + e.aliases) }
        val filtered = matching.filter { family == "all" || family in it.families }
        LabelAndTrailing(Modifier.fillMaxWidth(), label = {
            Text("${filtered.size} exercice${if (filtered.size > 1) "s" else ""}", style = MaterialTheme.typography.labelLarge)
        }) {
            FilledTonalButton(builder, colors = ButtonDefaults.filledTonalButtonColors(containerColor = u.tint, contentColor = u.onTint)) {
                Icon(SportIcons.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Composer une séance")
            }
        }
        if (family != "all" && matching.size > filtered.size) {
            Text("${matching.size - filtered.size} résultat(s) masqué(s) par la famille « $family ».", style = MaterialTheme.typography.bodySmall)
            Secondary("Voir toutes les familles") { family = "all" }
        }
        if (filtered.isEmpty())
            Empty("Aucun exercice ne correspond. Essayez un autre mot ou une autre famille.")
        var visibleCount by remember(query, family) { mutableIntStateOf(30) }
        // Galerie : deux fiches par rangée (une seule en texte agrandi, pour garder les noms entiers).
        val perRow = if (largeText()) 1 else 2
        filtered.take(visibleCount).chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { e ->
                    Surface(onClick = { exercise(e) }, shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f).pressScale().testTag("exercise-catalogue-${e.id}")) {
                        Column {
                            Box(Modifier.fillMaxWidth().height(150.dp).background(u.tint), contentAlignment = Alignment.Center) {
                                ExerciseSketchPreview(e.id, Modifier.width(100.dp).height(130.dp))
                            }
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(e.fr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 3)
                                Text(e.level + " · " + e.families.joinToString(" · "), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                        }
                    }
                }
                if (row.size < perRow) Spacer(Modifier.weight(1f))
            }
        }
        if (visibleCount < filtered.size)
            Secondary("Afficher 30 exercices de plus") { visibleCount += 30 }
        if (recommendation.plans.isNotEmpty()) {
            SectionHeader("Séances compatibles")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                recommendation.plans.forEach { suggested ->
                    Surface(onClick = { plan(suggested) }, shape = RoundedCornerShape(24.dp), color = Color.Transparent,
                        modifier = Modifier.width(220.dp).pressScale()) {
                        HeroBackground(u) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("SÉANCE", style = SportType.overline, color = u.onHeroMuted)
                                Text(suggested.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = u.onHero, maxLines = 2)
                                Text("Échauffement, exercices et retour au calme", style = MaterialTheme.typography.bodySmall, color = u.onHeroMuted)
                            }
                        }
                    }
                }
            }
        } else Empty(recommendation.message)
    }
}

@Composable
fun ProfileScreen(
    vm: AppModel,
    state: Snapshot,
    settings: () -> Unit,
    measure: () -> Unit,
    newPain: () -> Unit,
    editPain: (Pain) -> Unit,
    export: () -> Unit,
    csv: () -> Unit,
    restore: () -> Unit,
    reset: () -> Unit,
    body: () -> Unit = {},
    restoreTrace: (() -> Unit)? = null,
) {
    var healthOpen by rememberSaveable { mutableStateOf(false) }
    var diagnosticsOpen by rememberSaveable { mutableStateOf(false) }
    var deletingPain by rememberSaveable { mutableStateOf<String?>(null) }
    var activityImportOpen by rememberSaveable { mutableStateOf(false) }
    if(activityImportOpen) { ActivityFileImportScreen(vm) {activityImportOpen=false}; return }
    var knowledgeOpen by rememberSaveable { mutableStateOf(false) }
    if(knowledgeOpen) { KnowledgeScreen {knowledgeOpen=false}; return }
    Page("Votre profil", "Vos repères et votre espace personnel.") {
        SignatureSurface(SignatureTone.AURORA) {
            Overline("MON ESPACE PERSONNEL")
            Text("Vous, aujourd’hui.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("Les mesures, les préférences et les restrictions qui rendent les propositions pertinentes pour vous.", style = MaterialTheme.typography.bodyLarge)
            WideButton("Préférences et disponibilités", onClick = settings)
        }
        SectionHeader("Corps et repères")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TrainingDestination("Carte corporelle", "Voir le corps, vos douleurs et restrictions", SportIcons.Body, Modifier.weight(1f), body)
            TrainingDestination("Ajouter une mesure", "Garder une trace datée", SportIcons.Progress, Modifier.weight(1f), measure)
        }
        ListRow("", "Signaler une douleur ou restriction", "Localiser et décrire votre ressenti", icon = SportIcons.Body, onClick = newPain)
        SectionHeader("Vos ressources")
        ListRow("", "Importer une activité TCX", "Strava ou autre export local, avec aperçu", icon = SportIcons.Sync) { activityImportOpen = true }
        ListRow("", "Connaissances et sources", "Comprendre les règles, consulter leurs limites", icon = SportIcons.Library) { knowledgeOpen = true }
        if (state.pain.isNotEmpty())
            Panel("Douleurs et restrictions") {
                state.pain
                    .sortedByDescending { it.at }
                    .forEach { p ->
                        Text(
                            "${BodyLocation.label(p)} · ${p.intensity?.let { "$it/10" } ?: "Intensité inconnue"} · " +
                                when (p.status) {
                                    "resolved" -> "résolue"
                                    "recovering" -> "en amélioration"
                                    else -> "active"
                                }
                        )
                        Empty("Signalée le ${date(p.at)} · ${p.context}")
                        p.reviewAt?.let { at ->
                            val due = p.status != "resolved" && at <= System.currentTimeMillis()
                            Text(
                                (if (due) "À réévaluer depuis le " else "Réévaluation prévue le ") +
                                    date(at)
                            )
                            if (due)
                                Empty(
                                    "Faites le point sur ce signalement ; ses restrictions restent inchangées."
                                )
                        }
                        Secondary("Modifier ce signalement") { editPain(p) }
                        Secondary("Supprimer ce signalement") { deletingPain = p.id }
                    }
            }
        AppLockSettingsPanel()
        // Une seule source de vérité sur l'état des connecteurs (ConnectorRegistry), lue ici
        // comme dans le Centre de synchronisation : deux listes divergentes disaient déjà des
        // choses différentes de la même intégration.
        Panel("Connexions") {
            ConnectorRegistry.all.forEach { connector ->
                Text(connector.title, fontWeight = FontWeight.SemiBold)
                Empty(connector.capability)
                if (connector.blocker.isNotBlank()) Empty(connector.blocker)
                if (connector.id == "health_connect")
                    Secondary("Configurer Health Connect") { healthOpen = true }
            }
        }
        Panel("Sauvegardes") {
            Empty(
                "La sauvegarde du journal sportif est chiffrée avec votre mot de passe et peut être restaurée sur un autre téléphone. Les points des traces Outdoor enregistrées sont exclus de ce fichier : sauvegardez séparément chaque trace depuis Outdoor. Sans ce mot de passe, elle est irrécupérable. Les anciens fichiers JSON restent importables. Le CSV pour tableur est un export distinct, non chiffré. Aucun secret de connexion n’est exporté."
            )
            WideButton("Créer une sauvegarde chiffrée", onClick = export)
            Secondary("Exporter un CSV non chiffré", csv)
            Secondary("Vérifier et restaurer une sauvegarde", restore)
            Empty("Traces GPS : restaurez chaque fichier .psoutdoor depuis Outdoor.")
            restoreTrace?.let {open ->
                TextButton(open,Modifier.testTag("profile-restore-trace")) {Text("Restaurer une trace GPS")}
            }
            TextButton(reset) { Text("Effacer le journal local (hors traces Outdoor)") }
        }
        Panel("À propos de cette version") {
            Text("Programme Sport · essai ${BuildConfig.VERSION_NAME}")
            Empty(
                "Application native hors ligne. Moteur ${Versions.ENGINE} · pack ${vm.pack.version} · paramètres ${vm.pack.policy.version}."
            )
            Empty(
                "Les capacités et limites de chaque connexion sont indiquées dans leur fiche. Une lecture automatique reste facultative."
            )
            Secondary("Informations de diagnostic") { diagnosticsOpen = true }
        }
    }
    if (healthOpen) HealthConnectScreen(vm.health, { run -> vm.recordSyncRun(run) }, vm::reportScreenFailure) { healthOpen = false }
    if (diagnosticsOpen) DiagnosticsScreen { diagnosticsOpen = false }
    deletingPain?.let { id -> Confirm(
        "Supprimer ce signalement ?",
        "La donnée reste dans le journal pour la provenance, mais disparaît de cet écran et des calculs.",
        "Supprimer le signalement",
        { deletingPain = null },
    ) { vm.delete("pain", id); deletingPain = null } }
}

@Composable
fun Builder(vm: AppModel, state: Snapshot, dismiss: () -> Unit, course: () -> Unit = {},
    planning: (() -> Unit)? = null, preview: (Plan) -> Unit) {
    if (!state.loaded) return
    var aquaticOpen by rememberSaveable { mutableStateOf(false) }
    if (aquaticOpen) AquaticLearningScreen(vm, state) { aquaticOpen = false }
    val initial = remember { state.values<WorkoutDraft>(WorkoutStudio.DRAFT).firstOrNull() ?: WorkoutDraft() }
    val busy by vm.busy.collectAsState()
    var templateId by rememberSaveable { mutableStateOf(initial.templateId) }
    var templateRevision by rememberSaveable { mutableStateOf(initial.templateRevision) }
    var editing by rememberSaveable { mutableStateOf(initial.editing) }
    var block by rememberSaveable { mutableStateOf(initial.block.name) }
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var calibration by rememberSaveable { mutableStateOf(initial.calibration) }
    var selected by rememberSaveable { mutableStateOf(initial.selected) }
    var search by rememberSaveable { mutableStateOf(initial.search) }
    var sets by rememberSaveable { mutableStateOf(initial.sets) }
    var reps by rememberSaveable { mutableStateOf(initial.reps) }
    var seconds by rememberSaveable { mutableStateOf(initial.seconds) }
    var rest by rememberSaveable { mutableStateOf(initial.rest) }
    var rir by rememberSaveable { mutableStateOf(initial.rir) }
    var tempo by rememberSaveable { mutableStateOf(initial.tempo) }
    var loadId by rememberSaveable { mutableStateOf(initial.loadId) }
    var kg by rememberSaveable { mutableStateOf(initial.kg) }
    var steps by rememberJsonDraft<List<Step>>(initial.steps)
    var studioBlocks by rememberJsonDraft<List<WorkoutBlock>>(initial.blocks)
    var grouping by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var guided by rememberJsonDraft<List<WorkoutGuidedPart>>(initial.guided)
    var guidedSport by rememberSaveable { mutableStateOf(initial.guidedSport.name) }
    var guidedMinutes by rememberSaveable { mutableStateOf(initial.guidedMinutes) }
    var guidedRunKind by rememberSaveable { mutableStateOf(initial.guidedRunKind) }
    var guidedEditing by rememberSaveable { mutableStateOf(initial.guidedEditing) }
    var swimFocus by rememberSaveable { mutableStateOf(initial.swimFocus) }
    var poolLength by rememberSaveable { mutableStateOf(initial.poolLength) }
    var supervisedPool by remember { mutableStateOf(false) }
    var autonomousSwimmer by remember { mutableStateOf(false) }
    var nonContactCombat by remember { mutableStateOf(false) }
    var indoorBike by remember { mutableStateOf(false) }
    val doseTarget = remember { BringIntoViewRequester() }
    LaunchedEffect(editing) { if (editing != null) doseTarget.bringIntoView() }
    var error by remember { mutableStateOf<String?>(null) }
    var replacementDraft by remember { mutableStateOf<WorkoutDraft?>(null) }
    fun currentDraft() = WorkoutDraft(templateId, templateRevision, name, calibration, steps, selected, search,
        sets, reps, seconds, rest, rir, tempo, loadId, kg, Block.valueOf(block), editing, blocks = studioBlocks,
        guided = guided, guidedSport = WorkoutGuidedSport.valueOf(guidedSport), guidedMinutes = guidedMinutes,
        guidedRunKind = guidedRunKind, guidedEditing = guidedEditing, swimFocus = swimFocus, poolLength = poolLength)
    val draft = currentDraft()
    var persisted by remember { mutableStateOf(initial) }
    var saveFailed by remember { mutableStateOf(false) }
    fun persist(next: WorkoutDraft = draft, after: () -> Unit = {}) {
        vm.persistWorkoutDraft(next, { error = it; saveFailed = true }) {
            persisted = next; saveFailed = false; after()
        }
    }
    LaunchedEffect(draft, busy, saveFailed) {
        if (draft != persisted && !busy && !saveFailed) {
            kotlinx.coroutines.delay(600)
            persist()
        }
    }
    val latestFlush by rememberUpdatedState<() -> Unit>({
        if (currentDraft() != persisted && !vm.busy.value) persist(currentDraft())
    })
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) latestFlush()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun load(d: WorkoutDraft) {
        if (templateId != d.templateId) { supervisedPool = false; indoorBike = false; autonomousSwimmer = false; nonContactCombat = false }
        templateId = d.templateId; templateRevision = d.templateRevision
        name = d.name; calibration = d.calibration; steps = d.steps; selected = d.selected
        search = d.search; sets = d.sets; reps = d.reps; seconds = d.seconds; rest = d.rest
        rir = d.rir; tempo = d.tempo; loadId = d.loadId; kg = d.kg; block = d.block.name; editing = d.editing
        studioBlocks = d.blocks; grouping = emptyList()
        guided = d.guided; guidedSport = d.guidedSport.name; guidedMinutes = d.guidedMinutes
        guidedRunKind = d.guidedRunKind; guidedEditing = d.guidedEditing
        swimFocus = d.swimFocus; poolLength = d.poolLength
        error = null; saveFailed = false
    }
    // Studio 2027 : trois lieux (la séance, l'ajout, les modèles), actions principales fixées en bas. Tout l'état
    // ci-dessus reste celui du brouillon canonique : changer de lieu ne remet aucun champ à zéro.
    var tab by rememberSaveable { mutableStateOf(if (initial.steps.isEmpty() && initial.editing == null) StudioTab.COMPOSE else StudioTab.SESSION) }
    var addKind by rememberSaveable { mutableStateOf(if (initial.guidedEditing != null) StudioAddKind.GUIDED else StudioAddKind.MOVEMENT) }
    var removal by remember { mutableStateOf<StudioRemoval?>(null) }
    var addedFr by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(editing) { if (editing != null) { tab = StudioTab.COMPOSE; addKind = StudioAddKind.MOVEMENT } }
    LaunchedEffect(guidedEditing) { if (guidedEditing != null) { tab = StudioTab.COMPOSE; addKind = StudioAddKind.GUIDED } }
    val exerciseName: (String) -> String? = { id -> vm.pack.exercises.firstOrNull { it.id == id }?.fr }
    val summary = com.programmesport.experience.studio.StudioScene2027.summary(draft)
    val waiting = com.programmesport.experience.studio.StudioScene2027.waitingFr(draft, exerciseName)
    val required = com.programmesport.experience.studio.StudioScene2027.confirmations(draft)
    fun confirmed(c: com.programmesport.experience.studio.StudioConfirmation2027) = when (c) {
        com.programmesport.experience.studio.StudioConfirmation2027.SUPERVISED_POOL -> supervisedPool
        com.programmesport.experience.studio.StudioConfirmation2027.AUTONOMOUS_SWIMMER -> autonomousSwimmer
        com.programmesport.experience.studio.StudioConfirmation2027.INDOOR_BIKE -> indoorBike
        com.programmesport.experience.studio.StudioConfirmation2027.NON_CONTACT -> nonContactCombat
    }
    val modelCount = remember(state.entries) { state.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size }
    val canFinish = steps.isNotEmpty() && !busy && editing == null && guidedEditing == null
    StudioFrame(
        statusFr = if (busy) "Enregistrement…" else if (saveFailed) "Brouillon non enregistré"
            else if (draft == persisted) "Brouillon conservé sur cet appareil" else "Modifications en attente d’enregistrement",
        saveFailed = saveFailed, busy = busy, onRetry = { persist() }, onClose = { if (!busy) persist(after = dismiss) },
        bottom = {
            // L'erreur d'une saisie de mouvement est déjà dite sous son bouton ; ailleurs, elle l'est ici.
            if (!(tab == StudioTab.COMPOSE && addKind == StudioAddKind.MOVEMENT)) error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("studio-error"))
            }
            if (waiting != null) StudioWaiting(waiting)
            else required.filterNot(::confirmed).takeIf { it.isNotEmpty() }?.let { missing ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (largeText()) (if (missing.size > 1) "${missing.size} confirmations à donner" else "1 confirmation à donner") + " avant l’aperçu."
                        else "À confirmer avant l’aperçu : " + missing.joinToString(" ; ") { it.labelFr.replaceFirstChar(Char::lowercase) } + ".",
                        Modifier.weight(1f).testTag("studio-confirm-missing"), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (tab != StudioTab.SESSION) TextButton({ tab = StudioTab.SESSION }, Modifier.heightIn(min = 48.dp)) { Text("Confirmer") }
                }
            }
            Button({
                vm.prepareWorkout(draft, WorkoutStudio.Confirmation(supervisedPool, indoorBike, autonomousSwimmer, nonContactCombat), { error = it }) { plan ->
                    persisted = draft
                    if (currentDraft() == draft) preview(plan)
                    else error = "Vos choix ont changé pendant la vérification. Vérifiez à nouveau la séance."
                }
            }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("studio-verify"), enabled = canFinish) { Text("Vérifier la séance complète") }
        },
    ) {
        StudioSummaryCard(summary, nameField = { Field("Nom de la séance", name, { name = it.take(120) }) }, intention = {
            OutlinedButton({
                vm.saveWorkoutTemplate(draft, { error = it }) { saved ->
                    // Typing can continue during disk I/O. Only adopt the identity; never discard newer input.
                    if (currentDraft() == draft) load(saved)
                    else { templateId = saved.templateId; templateRevision = saved.templateRevision }
                    persisted = saved
                }
            }, Modifier.heightIn(min = 48.dp).testTag("studio-save-model"), enabled = canFinish) { Text(if (templateId == null) "Enregistrer mon modèle" else "Mettre à jour mon modèle") }
            WorkoutTemplateRemoval(vm,state,templateId,busy) { id ->
                if(templateId==id) { templateId=null;templateRevision=null;persisted=persisted.copy(templateId=null,templateRevision=null) }
            }
            FilterChip(calibration, { calibration = !calibration }, label = { Text("Séance de prise de repères") })
            Text(
                if (calibration) "Ces résultats serviront de repères ; ils resteront séparés des séances habituelles dans les comparaisons."
                else "Séance habituelle : les références, restrictions et conditions de reprise seront contrôlées au démarrage.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        })
        StudioTabs(tab, steps.size, modelCount) { tab = it }
        when (tab) {
            StudioTab.SESSION -> {
                removal?.takeIf { it.after == Triple(steps, studioBlocks, guided) }?.let { r ->
                    StudioUndoRemoval(r.titleFr, {
                        steps = r.steps; studioBlocks = r.blocks; guided = r.guided; removal = null
                    }) { removal = null }
                }
                if (steps.isEmpty()) {
                    EmptyState(SportIcons.Programs, "Votre séance prend forme ici", "Ajoutez un mouvement du catalogue ou une phase guidée : course, vélo d’intérieur, piscine, marche.")
                    Button({ tab = StudioTab.COMPOSE }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Ajouter un premier élément") }
                } else StudioSection("Ordre de la séance",
                    "Dans l’ordre réel. L’aperçu ajoute la préparation et le retour au calme d’après vos références actuelles.") {
                    steps.forEachIndexed { i, s ->
                        val phase = guided.firstOrNull { it.stepId == s.id }
                        val group = studioBlocks.firstOrNull { s.id in it.steps }
                        val title = phase?.sport?.label ?: exerciseName(s.exercise) ?: "Exercice indisponible"
                        StudioElementCard(
                            index = i, count = steps.size, titleFr = title,
                            detailFr = if (phase == null) "${blockLabel(s.block)} · ${s.label()}" else "${phase.minutes} minutes demandées · dose préparée à l’aperçu",
                            groupFr = group?.let { "${it.name}${if (it.mode == WorkoutBlockMode.SUPERSET) " · passages alternés" else ""}" },
                            guided = phase != null, selectedForBlock = s.id in grouping,
                            editingNow = editing == s.id || guidedEditing == s.id, busy = busy, tag = "builder-step-${s.id}",
                            editLabelFr = if (phase != null) "Modifier la phase guidée" else "Modifier la dose",
                            onEdit = {
                                if (phase != null) {
                                    guidedEditing = phase.stepId; guidedSport = phase.sport.name
                                    guidedMinutes = phase.minutes.toString(); guidedRunKind = phase.runKind
                                    swimFocus = phase.swimFocus; poolLength = phase.poolLengthM?.let(::number) ?: "25"
                                } else {
                                    editing = s.id; selected = s.exercise; search = ""
                                    sets = s.sets.toString(); reps = s.reps?.toString().orEmpty()
                                    seconds = s.seconds?.toString().orEmpty(); rest = s.rest.toString()
                                    rir = s.rir?.toString().orEmpty(); tempo = s.tempo.orEmpty()
                                    loadId = if (s.load.kind == LoadKind.BODYWEIGHT) "body" else s.load.equipment.orEmpty()
                                    kg = s.load.kg?.toString().orEmpty(); block = s.block.name
                                }
                            },
                            onGroup = { grouping = if (s.id in grouping) grouping - s.id else grouping + s.id },
                            onUp = { steps = WorkoutStudio.move(steps, studioBlocks, s.id, -1) },
                            onDown = { steps = WorkoutStudio.move(steps, studioBlocks, s.id, 1) },
                            onRemove = {
                                val nextSteps = steps.filterNot { it.id == s.id }
                                val nextBlocks = WorkoutStudio.withoutStep(studioBlocks, s.id)
                                val nextGuided = guided.filterNot { it.stepId == s.id }
                                removal = StudioRemoval(title, steps, studioBlocks, guided, Triple(nextSteps, nextBlocks, nextGuided))
                                steps = nextSteps; studioBlocks = nextBlocks; guided = nextGuided
                                grouping = grouping - s.id
                                if (guidedEditing == s.id) guidedEditing = null
                                if (editing == s.id) editing = null
                            },
                        )
                    }
                }
                if (steps.size > 1 || studioBlocks.isNotEmpty()) WorkoutStudioBlocks(steps, studioBlocks, grouping, busy,
                    { nextSteps, nextBlocks -> steps = nextSteps; studioBlocks = nextBlocks }, { grouping = it })
                if (required.isNotEmpty() || planning != null) StudioSection("Avant de partir",
                    if (required.isNotEmpty()) "Ces confirmations valent pour aujourd’hui seulement ; le modèle ne les garde pas." else null) {
                    if (guided.any { it.sport == WorkoutGuidedSport.SWIM })
                        FilterChip(supervisedPool, { supervisedPool = !supervisedPool }, label = { Text("Je nage aujourd’hui dans une piscine surveillée") })
                    if (guided.any { it.sport == WorkoutGuidedSport.SWIM && it.swimFocus != "ENDURANCE" }) {
                        FilterChip(autonomousSwimmer, { autonomousSwimmer = !autonomousSwimmer }, label = { Text("Je sais déjà nager seul et rejoindre le bord en sécurité") })
                        StudioPanel("École de natation", OutdoorIcons2027.Wave) {
                            val progress = SwimSchool.progress(state.activities)
                            Text("${progress.sessions} séance(s) pédagogique(s) réellement notée(s), dont ${progress.confirmed} avec tous les passages déclarés techniquement corrects. Ce bilan déclaratif ne certifie aucun niveau.",
                                style = MaterialTheme.typography.bodyMedium)
                            progress.lastFocus?.let { Text("Dernier travail : ${SwimSchool.focuses[it] ?: it}. Consolidez un point à la fois avant d’en choisir un autre.", style = MaterialTheme.typography.bodySmall) }
                            val suggestion = SwimSchool.suggestedFocus(state.activities)
                            Text("Étape proposée : ${SwimSchool.focuses.getValue(suggestion)}. Après trois séances où les passages sont déclarés corrects, l’école propose un autre point de travail sans augmenter les durées. Ce repère logiciel ne remplace pas l’avis d’un enseignant.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Secondary("Préparer l’étape pédagogique proposée") {
                                val first = guided.first { it.sport == WorkoutGuidedSport.SWIM && it.swimFocus != "ENDURANCE" }
                                load(draft.copy(guided = guided.map { if (it.stepId == first.stepId) it.copy(swimFocus = suggestion) else it },
                                    swimFocus = suggestion))
                            }
                        }
                    }
                    if (guided.any { it.sport == WorkoutGuidedSport.BIKE })
                        FilterChip(indoorBike, { indoorBike = !indoorBike }, label = { Text("J’ai un vélo d’intérieur pour cette séance") })
                    if (steps.any { it.exercise == CombatTraining.EXERCISE }) {
                        FilterChip(nonContactCombat, { nonContactCombat = !nonContactCombat },
                            label = { Text("Sans contact, gestes déjà appris, espace dégagé") })
                        Text("Chaque série sera un round chronométré dans la séance habituelle. La voix annonce le round et la fin de durée ; validez uniquement le réalisé avec le grand bouton, vous-même ou avec un partenaire. Les cours de club restent organisés dans votre planning.",
                            style = MaterialTheme.typography.bodySmall)
                        Text("Ce parcours couvre la boxe sans contact et sa préparation physique. Il ne prescrit ni combat avec partenaire, ni projection, clé, chute ou technique inconnue. Les transferts sportifs et la fatigue de ces gestes ne sont pas chiffrés automatiquement.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    planning?.let { open ->
                        Secondary("Prévoir un créneau dans mon planning") { if (!busy) persist(after = open) }
                    }
                }
                Text("Le modèle reste un choix personnel. L’aperçu vérifie les références, la récupération et le matériel actuels. Seul ce que vous validez pendant la séance devient un résultat.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Secondary("Mon parcours aquatique · préparer et faire le bilan") { aquaticOpen = true }
            }
            StudioTab.COMPOSE -> {
                ChoiceTiles(StudioAddKind.entries, addKind, { it.labelFr }, { "studio-add-${it.name}" }, { if (it == StudioAddKind.GUIDED) SportIcons.Routes else SportIcons.Programs },
                    enabled = { editing == null && guidedEditing == null || it == addKind }) { addKind = it }
                if (addKind == StudioAddKind.GUIDED) {
                    WorkoutStudioGuided(draft, busy, ::load)
                } else {
                    addedFr?.let { text ->
                        Row(Modifier.fillMaxWidth().semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }.testTag("studio-added"),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            TextButton({ tab = StudioTab.SESSION; addedFr = null }, Modifier.heightIn(min = 48.dp)) { Text("Voir la séance") }
                        }
                    }
                    if (searchText(search).contains("boxe")) Secondary("Gestes déjà appris : préparer des rounds sans contact") {
                        selected = CombatTraining.EXERCISE; search = "boxe"; sets = "3"; reps = ""; seconds = "60"
                        rest = "60"; tempo = ""; rir = ""; loadId = "body"; kg = ""; block = Block.MAIN.name
                    }
                    StudioSection(if (editing == null) "Choisir un mouvement" else "Modifier ce mouvement",
                        "Les mouvements utilisent les fiches du catalogue. Aucun geste inconnu ne reçoit une technique ou une prescription inventée.") {
                        if (editing == null) Field("Chercher un exercice", search, { search = it.take(200) })
                    }
                    val matches = vm.pack.exercises.filter {
                        WorkoutStudio.editable(it) &&
                            ContentSearch.matches(search, listOf(it.fr, it.en) + it.aliases)
                    }
                    val selectedVisible = matches.any { it.id == selected }
                    if (editing == null && (search.isBlank() || listOf("course", "cooper", "leger", "km", "run").any { searchText(search).contains(it) }))
                        FeatureTile("Course et tests", "Luc Léger, Cooper et distances : ouvrir la préparation guidée") {
                            if (!busy) persist(after = course)
                        }
                    if (matches.isEmpty()) Empty("Aucun exercice de renforcement trouvé. La course et les tests disposent de l’accès ci-dessus.")
                    if (editing == null) Choose(
                        "Exercice",
                        if (selectedVisible) selected else "",
                        mapOf("" to "Choisir dans les résultats") + matches.associate { it.id to it.fr },
                    ) {
                        if (it.isNotBlank()) selected = it
                        loadId = "body"
                        kg = ""
                    }
                    if (selectedVisible) {
                        val e = vm.pack.exercises.first { it.id == selected }
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            // Grand texte : le croquis passe au-dessus, le nom garde toute la largeur (il se coupait en colonne de mots).
                            @Composable fun Words(m: Modifier) = Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Overline("Mouvement choisi")
                                Text(e.fr, style = MaterialTheme.typography.titleLarge)
                                Text(e.technique.counting.ifBlank { if (e.unilateral) "Dose par côté" else "Dose du mouvement" }, style = MaterialTheme.typography.bodySmall)
                            }
                            if (largeText()) Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ExerciseSketchPreview(e.id, Modifier.size(88.dp, 112.dp))
                                Words(Modifier.fillMaxWidth())
                            } else Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                ExerciseSketchPreview(e.id, Modifier.size(88.dp, 112.dp))
                                Words(Modifier.weight(1f))
                            }
                        }
                        val superset = studioBlocks.firstOrNull { editing in it.steps && it.mode == WorkoutBlockMode.SUPERSET }
                        Box(Modifier.bringIntoViewRequester(doseTarget)) {
                            StudioPanel("Dose", SportIcons.Programs, "studio-dose") {
                                superset?.let {
                                    Text("Dans « ${it.name} », changer le nombre de séries ou la partie de séance s’applique aux autres exercices du superset. Ses repos sont définis dans le bloc.",
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                Choose("Bloc", block, Block.entries.associate { it.name to blockLabel(it) }) { block = it }
                                Field(if (e.id == CombatTraining.EXERCISE) "Nombre de rounds" else "Nombre de séries", sets, { sets = it }, keyboardType = KeyboardType.Number)
                                Field("Répétitions" + (if (e.unilateral) " par côté" else ""), reps, { reps = it },
                                    keyboardType = KeyboardType.Number)
                                Field(
                                    "Ou durée en secondes" + (if (e.unilateral) " par côté" else ""),
                                    seconds,
                                    { seconds = it },
                                    keyboardType = KeyboardType.Number,
                                    help = "Une seule dose : des répétitions ou une durée.",
                                )
                                Field("Repos entre séries en secondes", rest, { rest = it }, keyboardType = KeyboardType.Number)
                            }
                        }
                        StudioPanel("Exécution", SportIcons.Tests) {
                            TempoFields(e.id, tempo) { tempo = it }
                            RirTargetField(rir) { rir = it }
                        }
                        val loaded =
                            e.equipment.any { id ->
                                vm.pack.equipment.any { it.id == id && it.kind != LoadKind.BODYWEIGHT }
                            }
                        val items =
                            state.input(vm.pack).equipment.filter {
                                it.confirmed && it.id in e.equipment && it.kind != LoadKind.BODYWEIGHT
                            }
                        val equipment = items.find { it.id == loadId }
                        StudioPanel("Matériel et charge", SportIcons.Settings) {
                            Choose(
                                "Convention de charge",
                                loadId,
                                (if (!loaded) mapOf("body" to "Poids du corps") else emptyMap()) +
                                    items.associate { it.id to it.name },
                            ) {
                                loadId = it
                            }
                            if (loaded && items.isEmpty())
                                Empty(
                                    "Confirmez le matériel et ses charges dans Exercices → Matériel avant de composer cet exercice chargé."
                                )
                            if (equipment != null) EquipmentLoadField("Charge disponible", kg, equipment) { kg = it }
                        }
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        WideButton(if (editing == null) "Ajouter cet exercice" else "Enregistrer cet exercice", !busy) {
                            try {
                                require(steps.size < 100 || editing != null) { "Limite de 100 exercices par modèle." }
                                require(selectedVisible) { "Choisissez un exercice dans les résultats de votre recherche." }
                                require(TempoInput.valid(tempo)) {
                                    "Complétez les durées du tempo ou utilisez une consigne de rythme."
                                }
                                val n = requireNotNull(sets.toIntOrNull())
                                require(n in 1..20)
                                val r = reps.takeIf { it.isNotBlank() }?.toInt()
                                val t = seconds.takeIf { it.isNotBlank() }?.toInt()
                                require((r != null) xor (t != null))
                                require(r?.let { it > 0 } != false && t?.let { it > 0 } != false)
                                val pause = rest.toInt()
                                require(pause in 0..86400)
                                val margin = rir.takeIf { it.isNotBlank() }?.toInt()
                                require(margin?.let { it in 0..10 } != false)
                                val load =
                                    if (loadId == "body" && !loaded) Load(LoadKind.BODYWEIGHT)
                                    else {
                                        val inv = requireNotNull(equipment)
                                        Load(inv.kind, requireNotNull(decimal(kg)), inv.id, inv.tare).also {
                                            require(inv.allows(it))
                                        }
                                    }
                                val updated = Step(
                                    editing ?: UUID.randomUUID().toString(),
                                    e.id,
                                    Block.valueOf(block),
                                    n,
                                    r,
                                    t,
                                    load = load,
                                    rest = pause,
                                    tempo = tempo.takeIf { it.isNotBlank() },
                                    rir = margin,
                                    perSide = e.unilateral,
                                    instruction = e.technique.execution,
                                    purpose = "Séance composée manuellement ; consigner le réalisé.",
                                    hard = LiveSessionEditing.demanding(e, margin, null, state.settings.easyPace),
                                )
                                val group = studioBlocks.firstOrNull { editing in it.steps && it.mode == WorkoutBlockMode.SUPERSET }
                                val wasEditing = editing != null
                                steps = if (editing == null) steps + updated else steps.map {
                                    if (it.id == editing) updated else if (group != null && it.id in group.steps) it.copy(sets = n, block = updated.block) else it
                                }
                                editing = null
                                error = null
                                saveFailed = false
                                if (wasEditing) { addedFr = null; tab = StudioTab.SESSION }
                                else addedFr = "« ${e.fr} » ajouté en position ${steps.size}."
                            } catch (_: Exception) {
                                error =
                                    "Renseignez une seule dose, un repos valide et du matériel confirmé. Pour un exercice chargé, choisissez une charge disponible."
                            }
                        }
                        if (editing != null) Secondary("Annuler la modification") { editing = null; error = null; tab = StudioTab.SESSION }
                    }
                }
                // N7 : la préparation et le bilan de piscine restent à un geste depuis l'atelier (et depuis Entraînement).
                Secondary("Mon parcours aquatique · préparer et faire le bilan") { aquaticOpen = true }
            }
            StudioTab.MODELS -> {
                StudioSection("Mes modèles", "Un modèle garde vos choix, jamais une prescription validée : il est revérifié à chaque utilisation.") {
                    WorkoutStudioLibrary(vm, state, busy, templateId, { replacementDraft = it }) { id ->
                        if (templateId == id) {
                            templateId = null; templateRevision = null
                            persisted = persisted.copy(templateId = null, templateRevision = null)
                        }
                    }
                }
                StudioSection("Repartir de zéro ou d’une copie") {
                    Secondary("Nouveau modèle") { if (!busy) replacementDraft = WorkoutDraft() }
                    if (templateId != null || steps.isNotEmpty()) {
                        Secondary("Créer une copie indépendante") {
                            if (!busy) { load(draft.copy(templateId = null, templateRevision = null, name = name.take(110) + " · copie")); tab = StudioTab.SESSION }
                        }
                    }
                }
            }
        }
    }
    replacementDraft?.let { next ->
        Confirm("Remplacer le brouillon ouvert ?",
            "Les modèles déjà enregistrés et les séances réalisées sont conservés. Les modifications de ce brouillon qui ne sont pas enregistrées dans un modèle seront remplacées.",
            "Remplacer le brouillon", { replacementDraft = null }) {
            if (!busy) persist(next) { load(next); replacementDraft = null; tab = if (next.steps.isEmpty()) StudioTab.COMPOSE else StudioTab.SESSION }
        }
    }
}
