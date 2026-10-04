package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*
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
    /** Corriger une mesure déjà enregistrée. Identifié au cycle 0.35, livré en 0.39. */
    editMeasure: (Observation) -> Unit = {},
    /** Supprimer une mesure à l'unité, après confirmation. */
    deleteMeasure: (Observation) -> Unit = {},
) {
    Page("Votre progression", "Les mesures observées restent distinctes des estimations.") {
        Panel {
            WideButton("Consulter le journal", onClick = history)
            Secondary("Ajouter une mesure", measure)
        }
        ObservationProgressPanel(state.observations, editMeasure, deleteMeasure)
        Panel("Objectifs") {
            if (state.goals.isEmpty())
                Empty("Ajoutez un objectif mesurable ou une intention d’entretien.")
            state.goals
                .sortedByDescending { it.modified }
                .forEach { g ->
                    Text(g.name, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("${goalLabel(g.status)} · priorité")
                        Text(
                            ProgrammingPriority.from(g.priority).label,
                            color = Tokens.priorityColor(ProgrammingPriority.from(g.priority)),
                        )
                        g.target?.takeIf { RunningGoals.protocol(pack, g) == null }?.let { Text("· cible ${number(it)} ${g.unit}") }
                    }
                    g.baseline?.let {
                        Empty(
                            "Référence initiale : ${number(it)} ${g.unit}" +
                                (g.baselineAt?.let { at -> " · ${date(at)}" } ?: "")
                        )
                    }
                    g.deadline?.let { Empty("Échéance choisie : ${date(it)}") }
                    if (RunningGoals.protocol(pack, g) != null) {
                        RunningGoalFacts(g, pack, state.tests)
                    } else {
                    val points =
                        state.observations
                            .filter { it.metric == g.metric && it.unit == g.unit }
                            .map {
                                Point(
                                    it.at,
                                    it.value,
                                    it.context ?: "normal",
                                    it.source.origin != Origin.ESTIMATED,
                                )
                            }
                    val forecast = g.target?.let { Analytics.forecast(points, it, pack.policy) }
                    if (forecast == null)
                        Empty(
                            "Projection indisponible : observations comparables ou tendance suffisante non établies."
                        )
                    else {
                        Text(
                            "Scénarios : prudent ${forecast.prudent} j · central ${forecast.central} j · favorable ${forecast.favorable} j"
                        )
                        Empty(forecast.explanation)
                    }
                    }
                    Secondary("Modifier cet objectif") { editGoal(g) }
                    HorizontalDivider()
                }
            WideButton("Ajouter un objectif", onClick = newGoal)
        }
        Panel("Équilibre des qualités") {
            val qualities = Engine(pack, Clock.systemUTC()).replay(state.input(pack))
            qualities.forEach { (id, q) ->
                Text(pack.qualities.first { it.id == id }.name, fontWeight = FontWeight.SemiBold)
                Text(
                    "Couverture ${number(q.coverage)} · fatigue ${number(q.fatigue)} · besoin ${number(q.urgency)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Empty(
                "Indices du modèle logiciel, sans unité physiologique. Ils expliquent la sélection des séances ; ils ne mesurent pas votre état de santé."
            )
        }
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

@Composable
fun TrendChart(points: List<Point>) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        Modifier.fillMaxWidth().height(160.dp).semantics {
            contentDescription =
                "Courbe de ${points.size} mesures ; valeurs et dates dans la liste sous le graphique."
        }
    ) {
        val min = points.minOf { it.value }
        val range = (points.maxOf { it.value } - min).takeIf { it > 0 } ?: 1.0
        val start = points.first().at
        val span = (points.last().at - start).coerceAtLeast(1)
        fun pos(p: Point) =
            Offset(
                10 + (size.width - 20) * ((p.at - start).toDouble() / span).toFloat(),
                size.height - 12 - (size.height - 24) * ((p.value - min) / range).toFloat(),
            )
        drawLine(grid, Offset(0f, size.height - 10), Offset(size.width, size.height - 10), 1f)
        val path = Path()
        points.forEachIndexed { i, p ->
            val xy = pos(p)
            if (i == 0) path.moveTo(xy.x, xy.y) else path.lineTo(xy.x, xy.y)
        }
        drawPath(path, color, style = Stroke(3f))
        points.forEach { drawCircle(color, 5f, pos(it)) }
    }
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
    val matching = remember(state.activities, query, sport) {
        val words = searchText(query).split(' ').filter { it.isNotBlank() }
        state.activities.filter { activity ->
            val day = java.time.Instant.ofEpochMilli(activity.at).atZone(java.time.ZoneId.of(activity.zone))
            val haystack = searchText(listOf(sports[activity.sport], activity.notes, date(activity.at), day.toLocalDate().toString(),
                day.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRENCH)),
                activity.sources.joinToString { it.name }, activity.sets.joinToString { row -> vm.pack.exercises.find { it.id == row.exercise }?.fr.orEmpty() }).joinToString(" "))
            (sport == "all" || activity.sport == sport) && words.all(haystack::contains)
        }.sortedByDescending { it.at }
    }
    var deleting by remember { mutableStateOf<Activity?>(null) }
    var correctingBenchmark by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Journal", "Le réalisé et ses corrections sont conservés localement.") {
        Secondary("Revenir à la progression", back)
        if (state.activities.isEmpty()) Panel { Empty("Aucune activité enregistrée.") }
        OutlinedTextField(query, { query = it; count = 30 }, label = { Text("Sport, exercice, date, source ou note…") }, modifier = Modifier.fillMaxWidth().testTag("activity-history-search"))
        Choose("Sport", sport, linkedMapOf("all" to "Tous les sports") + state.activities.map { it.sport }.distinct().associateWith { sports[it] ?: it }) { sport = it; count = 30 }
        Text("${matching.size} activités trouvées", style = MaterialTheme.typography.labelLarge)
        matching.take(count)
            .forEach { a ->
                Panel(sports[a.sport] ?: a.sport) {
                    Text(date(a.at))
                    Text(
                        listOfNotNull(
                                a.duration?.let { "${number(it/60.0)} min" },
                                a.distanceM?.let { "${number(it/1000)} km" },
                                a.rpe?.let { "RPE ${number(it)}" },
                            )
                            .joinToString(" · ")
                            .ifBlank { "Durée, distance et RPE inconnus" }
                    )
                    a.notes?.let { Text(it) }
                    Empty(a.sources.joinToString(" · ") { it.name })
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
                                                r.seconds?.let { "$it s" },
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
                    TextButton({ deleting = a }) { Text("Supprimer cette activité") }
                }
            }
        if (count < matching.size) Secondary("Afficher les 30 suivantes") { count += 30 }
    }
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
            vm.delete("activity", a.id)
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
                label = { Text("Exercices") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
            FilterChip(
                section == "equipment",
                { section = "equipment"; onSection(section) },
                label = { Text("Matériel") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open-equipment"),
            )
            FilterChip(
                section == "glossary",
                { section = "glossary"; onSection(section) },
                label = { Text("Lexique") },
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
    Page("Matériel disponible", "Vos appareils et vos charges pour composer les séances.") {
        Empty(
            "${equipment.count { it.confirmed }} matériels confirmés sur ${equipment.size}. Ouvrez une fiche pour vérifier les charges et les réglages disponibles."
        )
        Field("Rechercher un matériel", query, { query = it })
        FilterChip(
            onlyConfirmed,
            { onlyConfirmed = !onlyConfirmed },
            label = { Text("Confirmé uniquement") },
        )
        val filtered = equipment.filter {
            (!onlyConfirmed || it.confirmed) && searchText(it.name).contains(searchText(query))
        }
        if (filtered.isEmpty()) Empty("Aucun matériel ne correspond à cette recherche.")
        filtered.forEach { item ->
            Secondary(item.name + if (item.confirmed) " · confirmé" else " · à confirmer") {
                edit(item)
            }
            item.rangeLabel()?.let { Text(it) }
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
    Page("Exercices et séances", "${vm.pack.exercises.size} fiches consultables sans connexion.") {
        Panel {
            WideButton("Composer une séance", onClick = builder)
            Empty(
                "Les échauffements et le retour au calme restent présents. Matériel et restrictions sont contrôlés au démarrage."
            )
        }
        Panel("Séances compatibles") {
            val rec = Engine(vm.pack, Clock.systemUTC()).recommend(state.input(vm.pack))
            if (rec.plans.isEmpty()) Empty(rec.message)
            rec.plans.forEach { p -> Secondary(p.name) { plan(p) } }
        }
        Field("Rechercher en français ou en anglais", query, { query = it })
        Choose(
            "Famille d’exercices",
            family,
            linkedMapOf("all" to "Toutes les familles") +
                vm.pack.exercises.flatMap { it.families }.distinct().sorted().associateWith { it },
        ) {
            family = it
        }
        val filtered =
            vm.pack.exercises.filter { e ->
                (family == "all" || family in e.families) &&
                    (query.isBlank() ||
                        (listOf(e.fr, e.en) + e.aliases).any {
                            searchText(it).contains(searchText(query))
                        })
            }
        Text("${filtered.size} exercice(s)", style = MaterialTheme.typography.labelLarge)
        if (filtered.isEmpty())
            Empty("Aucun exercice ne correspond. Essayez un autre mot ou une autre famille.")
        var visibleCount by remember(query, family) { mutableIntStateOf(30) }
        filtered.take(visibleCount).forEach { e ->
            Panel(e.fr) {
                Empty(e.en)
                Text(
                    e.level + " · " + e.families.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(e.technique.setup)
                ExerciseDetailsTag { exercise(e) }
            }
        }
        if (visibleCount < filtered.size)
            Secondary("Afficher 30 exercices de plus") { visibleCount += 30 }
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
) {
    var healthOpen by rememberSaveable { mutableStateOf(false) }
    var diagnosticsOpen by rememberSaveable { mutableStateOf(false) }
    var deletingPain by rememberSaveable { mutableStateOf<String?>(null) }
    var activityImportOpen by rememberSaveable { mutableStateOf(false) }
    if(activityImportOpen) { ActivityFileImportScreen(vm) {activityImportOpen=false}; return }
    var knowledgeOpen by rememberSaveable { mutableStateOf(false) }
    if(knowledgeOpen) { KnowledgeScreen {knowledgeOpen=false}; return }
    Page("Votre profil", "Préférences, santé et données.") {
        FeatureTile("Importer une activité TCX", "Strava ou autre export local, avec aperçu", action={activityImportOpen=true})
        FeatureTile("Connaissances et sources", "Comprendre les règles, consulter leurs limites", action={knowledgeOpen=true})
        FeatureTile("Carte corporelle", "Voir le corps, vos douleurs et restrictions", action = body)
        Panel {
            WideButton("Préférences et disponibilités", onClick = settings)
            Secondary("Ajouter une mesure", measure)
            Secondary("Signaler une douleur ou restriction", newPain)
        }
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
                "La sauvegarde complète est chiffrée avec votre mot de passe et peut être restaurée sur un autre téléphone. Sans ce mot de passe, elle est irrécupérable. Les anciens fichiers JSON restent importables. Le CSV pour tableur est un export distinct, non chiffré. Aucun secret de connexion n’est exporté."
            )
            WideButton("Créer une sauvegarde chiffrée", onClick = export)
            Secondary("Exporter un CSV non chiffré", csv)
            Secondary("Vérifier et restaurer une sauvegarde", restore)
            TextButton(reset) { Text("Effacer toutes les données locales") }
        }
        Panel("À propos de cette version") {
            Text("Programme Sport · essai ${BuildConfig.VERSION_NAME}")
            Empty(
                "Application native hors ligne. Moteur ${Versions.ENGINE} · pack ${vm.pack.version} · paramètres ${vm.pack.policy.version}."
            )
            Empty(
                "Incrément de développement : import Health Connect et lectures automatiques facultatives ; autres connexions et validation sur Galaxy S25 encore à compléter."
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
fun Builder(vm: AppModel, state: Snapshot, dismiss: () -> Unit, course: () -> Unit = {}, preview: (Plan) -> Unit) {
    var name by rememberSaveable { mutableStateOf("Ma séance") }
    var calibration by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableStateOf("squat") }
    var search by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableStateOf("2") }
    var reps by rememberSaveable { mutableStateOf("8") }
    var seconds by rememberSaveable { mutableStateOf("") }
    var rest by rememberSaveable { mutableStateOf("60") }
    var rir by rememberSaveable { mutableStateOf("4") }
    var tempo by rememberSaveable { mutableStateOf("2 / 1 / 2") }
    var loadId by rememberSaveable { mutableStateOf("body") }
    var kg by rememberSaveable { mutableStateOf("") }
    var steps by rememberJsonDraft<List<Step>>(emptyList())
    var error by remember { mutableStateOf<String?>(null) }
    FormDialog("Composer une séance", dismiss) {
        Field("Nom de la séance", name, { name = it })
        FilterChip(
            calibration,
            { calibration = !calibration },
            label = { Text("Séance de prise de repères") },
        )
        Empty(
            if (calibration)
                "Ces résultats serviront de repères ; ils resteront séparés des séances habituelles dans les comparaisons."
            else
                "Séance habituelle : les références, restrictions et conditions de reprise seront contrôlées au démarrage."
        )
        Field("Chercher un exercice", search, { search = it })
        val matches = vm.pack.exercises.filter {
            it.type !in setOf("run", "walk", "recovery") &&
                (search.isBlank() || searchText(it.fr + " " + it.en + " " + it.aliases.joinToString(" ")).contains(searchText(search)))
        }
        val selectedVisible = matches.any { it.id == selected }
        if (search.isBlank() || listOf("course", "cooper", "leger", "km", "run").any { searchText(search).contains(it) })
            FeatureTile("Course et tests", "Luc Léger, Cooper et distances : ouvrir la préparation guidée", action = course)
        if (matches.isEmpty()) Empty("Aucun exercice de renforcement trouvé. La course et les tests disposent de l’accès ci-dessus.")
        Choose(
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
        Field("Nombre de séries", sets, { sets = it }, keyboardType = KeyboardType.Number)
        Field("Répétitions" + (if (e.unilateral) " par côté" else ""), reps, { reps = it },
            keyboardType = KeyboardType.Number)
        Field(
            "Ou durée en secondes" + (if (e.unilateral) " par côté" else ""),
            seconds,
            { seconds = it },
            keyboardType = KeyboardType.Number,
        )
        Field("Repos entre séries en secondes", rest, { rest = it }, keyboardType = KeyboardType.Number)
        TempoFields(e.id, tempo) { tempo = it }
        RirTargetField(rir) { rir = it }
        val loaded =
            e.equipment.any { id ->
                vm.pack.equipment.any { it.id == id && it.kind != LoadKind.BODYWEIGHT }
            }
        val items =
            state.input(vm.pack).equipment.filter {
                it.confirmed && it.id in e.equipment && it.kind != LoadKind.BODYWEIGHT
            }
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
        val equipment = items.find { it.id == loadId }
        if (equipment != null) EquipmentLoadField("Charge disponible", kg, equipment) { kg = it }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Secondary("Ajouter cet exercice") {
            try {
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
                require(pause >= 0)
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
                steps =
                    steps +
                        Step(
                            UUID.randomUUID().toString(),
                            e.id,
                            Block.MAIN,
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
                            hard = e.type == "strength" && margin != null && margin <= 3,
                        )
                error = null
            } catch (_: Exception) {
                error =
                    "Renseignez une seule dose, un repos valide et du matériel confirmé. Pour un exercice chargé, choisissez une charge disponible."
            }
        }
        }
        steps.forEachIndexed { i, s ->
            Panel("${i+1}. ${vm.pack.exercises.first{it.id==s.exercise}.fr}") {
                Text(s.label())
                if (i > 0)
                    TextButton({
                        val m = steps.toMutableList()
                        val p = m[i - 1]
                        m[i - 1] = m[i]
                        m[i] = p
                        steps = m
                    }) {
                        Text("Monter dans l’ordre")
                    }
                TextButton({ steps = steps.filterNot { it.id == s.id } }) { Text("Retirer") }
            }
        }
        WideButton("Vérifier la séance complète", steps.isNotEmpty()) {
            val base = vm.pack.templates.first { it.id == "foundation" }
            val p =
                Plan(
                    "custom-${UUID.randomUUID()}",
                    name.ifBlank { "Ma séance" },
                    "strength",
                    base.steps.filter { it.block == Block.WARMUP } +
                        steps +
                        base.steps.filter { it.block == Block.COOLDOWN },
                    calibration = calibration,
                )
            val errors = Validator(vm.pack).errors(p, state.input(vm.pack).equipment)
            if (errors.isEmpty()) preview(p) else error = errors.joinToString(" ; ")
        }
    }
}
