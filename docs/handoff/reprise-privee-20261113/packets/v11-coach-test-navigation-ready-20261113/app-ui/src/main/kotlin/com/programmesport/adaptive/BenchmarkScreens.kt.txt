package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.*
import com.programmesport.chemin.c5.ManualBenchmarkProtocols
import kotlinx.coroutines.delay

// D-51 bis: the watch/test link is reserved for 2028; manual results remain available.
private const val BENCHMARK_HEALTH_CONNECT_ENABLED = false

@Composable
fun BenchmarkHub(
    vm: AppModel,
    state: Snapshot,
    back: () -> Unit,
    exercise: (Exercise) -> Unit,
    programs: () -> Unit,
    /** Protocole demandé depuis Programmes 2027 (« Passer le test ») ; consommé une fois ouvert. */
    request: String? = null,
    consumed: () -> Unit = {},
    assessmentStarted: (() -> Unit)? = null,
    openBatteryPlace: (com.programmesport.experience.programs.BatteryPlace) -> Unit = {},
    returnToPrograms: () -> Unit = back,
    returnLabel: String = "Retour à Programmes",
    started: () -> Unit,
) {
    var batteriesOpen by rememberSaveable { mutableStateOf(false) }
    var batteryId by rememberSaveable { mutableStateOf<String?>(null) }
    var batteryItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var batteryCompose by rememberSaveable { mutableStateOf(false) }
    var batteryAwaitingReturn by rememberSaveable { mutableStateOf(false) }
    val batteryContext = batteryId?.let { id -> batteryItemId?.let { BenchmarkBatteryContext(id, it) } }
    var goalsOpen by rememberSaveable { mutableStateOf(false) }
    var focusedResult by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedOrigin by rememberSaveable { mutableStateOf<String?>(null) }
    var assessmentOpen by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var view by rememberSaveable { mutableStateOf("prepare") }
    LaunchedEffect(state.entries) {
        // Retour après la vraie tentative, y compris après recréation : le contexte vient du run persisté.
        val finished = state.benchmarks.filter { it.conditions.battery?.batteryId == batteryId && it.finished != null }
            .maxByOrNull { it.created }
        if (batteryAwaitingReturn && batteryId != null && batteryItemId != null && state.liveBenchmark == null && selected != null && finished != null &&
            finished.conditions.battery?.itemId == batteryItemId && finished.protocol.id == selected) {
            batteriesOpen = true; selected = null; batteryAwaitingReturn = false
        }
    }

    LaunchedEffect(request) {
        val id = request ?: return@LaunchedEffect
        if (id.startsWith("result:")) {
            val result = state.tests.firstOrNull { it.id == id.removePrefix("result:") }
            if(result != null && vm.pack.tests.any { it.id == result.protocol && (it.guided != null || ManualBenchmarkProtocols.supports(it)) }) {
                selected = result.protocol; focusedResult = result.id; view = "results"; requestedOrigin = result.protocol
            } else vm.message.value = "Ce résultat ou les règles du test ne sont plus disponibles."
        }
        else if (id.startsWith("battery:")) { batteryId = id.removePrefix("battery:"); batteryItemId = null; batteryAwaitingReturn = false; batteriesOpen = true; selected = null }
        else if (id == "batteries") { batteriesOpen = true; selected = null }
        else if (id == "compose-battery") { batteryCompose = true; batteriesOpen = true; selected = null }
        else if (vm.pack.tests.any { it.id == id && (it.guided != null || ManualBenchmarkProtocols.supports(it)) }) { requestedOrigin = id; assessmentOpen = false; goalsOpen = false; selected = id; view = "prepare" }
        else {
            selected = null; focusedResult = null; requestedOrigin = null
            vm.message.value = "Les règles de ce test ne sont plus disponibles."
        }
        consumed()
    }
    if (batteriesOpen) {
        AssessmentBatteriesHost(vm, { batteriesOpen = false; batteryId = null; batteryItemId = null; batteryCompose = false },
            prepare = { context, id ->
                batteryId = context.batteryId; batteryItemId = context.itemId
                selected = id; view = "prepare"; batteriesOpen = false
            },
            consult = { id -> selected = id; view = "results"; batteriesOpen = false },
            navigate = openBatteryPlace, initialId = batteryId, initiallyCompose = batteryCompose, programs = returnToPrograms)
        return
    }
    var correcting by rememberSaveable { mutableStateOf<String?>(null) }
    var family by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    val protocols = vm.pack.tests.filter { it.guided != null }
    val manualProtocols = vm.pack.tests.filter(ManualBenchmarkProtocols::supports)
    val protocol = protocols.find { it.id == selected }
    val now = System.currentTimeMillis()
    val planning = remember(state.entries, now / 60000) { BenchmarkPlanning(vm.pack, now) }
    val busy by vm.busy.collectAsState()
    if (goalsOpen) {
        androidx.activity.compose.BackHandler { goalsOpen = false }
        RunningGoalsScreen(vm, state, { goalsOpen = false }) {
            selected = it
            view = "prepare"
            goalsOpen = false
        }
        return
    }
    manualProtocols.singleOrNull { it.id == selected }?.let { manual ->
        val measurementZone = java.time.ZoneId.of(state.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
        val controller = remember(vm, manual.id, manual.version, measurementZone) {
            ManualBenchmarkController(vm.pack, manualBenchmarkWriter(vm.repo, vm.pack), zone = measurementZone)
        }
        val leave = { if (requestedOrigin != null) back() else { selected = null; focusedResult = null } }
        androidx.activity.compose.BackHandler { leave() }
        ManualBenchmark2027(manual, state.tests, controller, focusedResult, back = leave)
        return
    }
    // Un protocole ouvert depuis la liste (pas depuis Programmes, qui a déjà son retour direct)
    // se referme d'abord sur la liste. Le retour système ne saute pas l'écran d'où l'on vient.
    if (selected != null && requestedOrigin == null) {
        androidx.activity.compose.BackHandler {
            if (assessmentOpen) assessmentOpen = false else selected = null
        }
    }
    Page("Tests physiques", "Tes résultats dans le temps") {
        Secondary(if (requestedOrigin != null) returnLabel else if (selected == null) "Retour" else "Tous les tests") {
            if (requestedOrigin != null || selected == null) back() else selected = null
        }
        if (batteryId != null) Secondary("Retour à la batterie") { batteriesOpen = true; selected = null }
        if (protocol == null) {
            SignatureSurface(SignatureTone.WARM) {
                Text("Tes repères, dans le temps", style = MaterialTheme.typography.headlineMedium)
                Text("${protocols.size} tests guidés · ${manualProtocols.size} mesures à saisir · ${state.tests.size} relevés dans le journal", style = MaterialTheme.typography.labelLarge)
                Text("Prépare un test, suis son déroulement et enregistre ton résultat. Les séances adaptatives compatibles sont proposées séparément.")
                WideButton("Programme de course adaptatif", onClick = programs)
                Secondary("Mes objectifs de course") { goalsOpen = true }
                WideButton("Batteries d’évaluation", modifier = Modifier.testTag("tests-batteries")) { batteriesOpen = true }
            }
            val pullup = protocols.firstOrNull { it.id == "pullup_max" }
            if (pullup != null && planning.reference(pullup, state.input(vm.pack)) == null && state.tests.none { it.protocol == pullup.id })
                FirstPullupAssessment(vm, state, exercise = exercise, started = assessmentStarted ?: started)
            Text("Choisir un test", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(family == "run", { family = "run" }, label = { Text("Course") })
                FilterChip(family == "all", { family = "all" }, label = { Text("Tous les tests") })
            }
            Field("Rechercher un test", query, { query = it }, "Luc Léger, Cooper, 5 km…")
            Empty(
                "Les tests maximaux sont espacés et se préparent à partir d’un repère facile récent."
            )
            val visible = protocols.filter { (family == "all" || it.guided!!.mode.isRun) && searchText(it.name).contains(searchText(query)) }
                .sortedBy { if (it.guided!!.mode.isRun) 0 else 1 }
            if (visible.isEmpty()) Empty("Aucun test correspondant dans cette catégorie.")
            visible.forEach { p ->
                val last = state.tests.filter { it.protocol == p.id && it.at <= now }.maxByOrNull { it.at }
                SignatureSurface(if (last == null) SignatureTone.CALM else SignatureTone.AURORA) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        vm.pack.exercises.find { it.id == p.guided!!.exercise }?.let { e ->
                            ExerciseSketchPreview(e.id, Modifier.size(76.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleLarge)
                            Text(last?.let { "Dernier relevé : ${number(it.value)} ${p.unit} · ${date(it.at)}" } ?: "Aucun résultat relevé",
                                style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Text("${p.guided!!.minimumDays}–${p.guided!!.windowDays} jours entre réexamens de cette famille · selon récupération",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    WideButton("Préparer : ${p.name}") { selected = p.id; view = "prepare" }
                    if (last != null) Secondary("Résultats : ${p.name}") { selected = p.id; view = "results" }
                }
            }
            val manualVisible = manualProtocols.filter {
                (family == "all" || it.id == "run_continuous_minutes") && searchText(it.name).contains(searchText(query))
            }
            if (manualVisible.isNotEmpty()) Text("Mesures à saisir après les avoir réalisées", style = MaterialTheme.typography.titleLarge)
            manualVisible.forEach { p ->
                SignatureSurface(SignatureTone.CALM, Modifier.testTag("manual-protocol-${p.id}")) {
                    Text(p.name, style = MaterialTheme.typography.titleLarge)
                    Text("Mesure à saisir", style = MaterialTheme.typography.labelMedium)
                    Text("Lis les consignes, réalise la mesure puis saisis ton résultat.")
                    WideButton("Relever : ${p.name}", modifier = Modifier.testTag("manual-protocol-open-${p.id}")) {
                        selected = p.id; focusedResult = null
                    }
                }
            }
            Disclosure("Comment c’est calculé", "benchmark-list-calculation") {
                Text("Le Luc Léger utilise la cadence de cette version. Les mesures manuelles suivent leurs propres consignes, sans test guidé ni séance ajoutée. Ces tests ne sont pas des barèmes réglementaires.")
            }
        } else {
            val previous =
                state.benchmarks.filter { it.protocol.id == protocol.id }.maxByOrNull { it.created }
            val assessmentGrip = state.sessions.filter { protocol.id == "pullup_max" && it.plan.id == "first-markers-pullup" && it.finished != null }
                .maxByOrNull { it.started }?.let { session ->
                    session.plan.reasons.firstOrNull { it.startsWith("Prise :") }?.let { session.id to it }
                }
            var description by rememberSaveable(protocol.id) {
                mutableStateOf(previous?.conditions?.description ?: assessmentGrip?.second ?: "")
            }
            LaunchedEffect(protocol.id, assessmentGrip?.first) {
                if (description.isBlank()) assessmentGrip?.second?.let { description = it }
            }
            var weight by rememberSaveable(protocol.id) { mutableStateOf("") }
            var sound by rememberSaveable(protocol.id) { mutableStateOf(false) }
            val suggested = planning.suggestedDose(protocol, state.input(vm.pack))
            var dose by
                rememberSaveable(protocol.id, suggested) {
                    mutableStateOf(suggested?.toString() ?: "")
                }
            var ready by rememberSaveable(protocol.id) { mutableStateOf(false) }
            var error by rememberSaveable(protocol.id) { mutableStateOf<String?>(null) }
            SignatureSurface(SignatureTone.CALM) {
                Text(protocol.name, style = MaterialTheme.typography.headlineSmall)
                if (requestedOrigin != null) Secondary("Tous les tests") { selected = null; assessmentOpen = false }
                Text(protocol.instruction)
                vm.pack.exercises
                    .find { it.id == protocol.guided!!.exercise }
                    ?.let { e -> ExerciseDetailsTag { exercise(e) } }
                Empty(
                    if (protocol.guided!!.mode == BenchmarkMode.SHUTTLE)
                        "Cadence fixe de cette version ; la course récente sert à préparer l’échauffement."
                    else if (protocol.guided!!.mode.isRun)
                        "Allure de départ issue d’une course récente ; parcours et surface conservés séparément."
                    else
                        "Poids du corps uniquement. Les variantes assistées ou lestées restent des conditions différentes."
                )
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(view == "prepare", { view = "prepare" }, label = { Text("Préparer") })
                FilterChip(view == "results", { view = "results" }, label = { Text("Résultats") })
            }
            if (view == "prepare" && protocol.guided!!.mode.isRun) {
                RunningBenchmarkSetup(vm, state, protocol, { batteryAwaitingReturn = batteryContext != null; started() }, batteryContext)
            } else if (view == "prepare" && planning.reference(protocol, state.input(vm.pack)) == null) {
                SignatureSurface(SignatureTone.CALM) {
                    Text("D'abord, un repère facile", style = MaterialTheme.typography.titleLarge)
                    Text("Ce test se prépare à partir d'une prise de repères de moins de 7 jours : deux séries faciles, sans aller à l'échec.")
                    if (protocol.id == "pullup_max") {
                        if (!assessmentOpen) WideButton("Faire ma première prise de repères", modifier = Modifier.testTag("benchmark-first-assessment")) { assessmentOpen = true }
                        else FirstPullupAssessment(vm, state, initiallyOpen = true, exercise = exercise, started = assessmentStarted ?: started)
                    } else Text("Aucune prise de repères guidée n'existe encore pour ce test. Une séance facile qui contient cet exercice, avec deux séries complètes et une technique confirmée, en tient lieu.")
                }
            } else if (view == "prepare") {
                SignatureSurface(SignatureTone.CALM) {
                    Text("Préparation et conditions", style = MaterialTheme.typography.titleLarge)
                    Text(protocol.warmup)
                    val reference = planning.reference(protocol, state.input(vm.pack))
                    reference?.let {
                        Empty(
                            "Dose proposée : moitié du plus petit réalisé facile, plafonnée à 4 répétitions ou 10 secondes. Repère utilisé : ${date(it.at)}. Ce n’est pas une estimation de ton maximum."
                        )
                    }
                    Field(
                        "Conditions à reproduire",
                        description,
                        { description = it },
                        help = protocol.guided!!.conditionsHint,
                    )
                    Field(
                        "Poids mesuré aujourd’hui · kg · facultatif",
                        weight,
                        { weight = it },
                        keyboardType = KeyboardType.Decimal,
                        help =
                            "Laisse vide si tu ne l’as pas mesuré. Aucune pesée n’est créée dans l’historique de santé.",
                    )
                    Field(
                        if (protocol.guided!!.mode == BenchmarkMode.HOLD)
                            "Secondes par série préparatoire"
                        else "Répétitions par série préparatoire",
                        dose,
                        { dose = it },
                        keyboardType = KeyboardType.Number,
                        help =
                            "2 séries. Tu peux réduire la dose proposée ; elle sera conservée dans les conditions de comparaison.",
                    )
                    if (protocol.guided!!.capSeconds != null)
                        BenchmarkSoundOption(sound, { sound = it })
                    val confirmedDose =
                        dose.toIntOrNull()?.takeIf { suggested != null && it in 1..suggested }
                    if (confirmedDose == null)
                        Empty(
                            "Dose spécifique inconnue : un repère exploitable est nécessaire avant de proposer les séries préparatoires."
                        )
                    else
                        BenchmarkPlanning.warmup(protocol, confirmedDose).forEach { s ->
                            Text(
                                "${s.label} : ${s.reps?.let { "$it répétitions" } ?: HumanDuration.seconds(s.seconds?.toDouble(), HumanDuration.Precision.SECONDS)}"
                            )
                        }
                    FilterChip(
                        ready,
                        { ready = !ready },
                        label = {
                            Text("Mouvement connu, préparation facile et conditions vérifiées")
                        },
                        modifier = Modifier.testTag("benchmark-ready"),
                    )
                    val errors = planning.errors(protocol, state.input(vm.pack), state.benchmarks)
                    errors.forEach { Empty(it) }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    WideButton("Commencer la préparation", !busy && ready && errors.isEmpty()) {
                        val d = dose.toIntOrNull()
                        val kg = if (weight.isBlank()) null else decimal(weight)
                        if (
                            description.isBlank() ||
                                description.length > 500 ||
                                d == null ||
                                suggested == null ||
                                d !in 1..suggested ||
                                weight.isNotBlank() && (kg == null || kg !in 1.0..500.0)
                        )
                            error =
                                "Vérifie les conditions, la dose facile et le poids facultatif."
                        else {
                            error = null
                            vm.startBenchmark(
                                protocol,
                                BenchmarkConditions(
                                    description.trim(),
                                    kg?.let {
                                        WeightContext(
                                            it,
                                            System.currentTimeMillis(),
                                            false,
                                            "mesurée aujourd’hui",
                                        )
                                    },
                                    d,
                                    sound = sound,
                                    battery = batteryContext,
                                ),
                                { batteryAwaitingReturn = batteryContext != null; started() },
                            )
                        }
                    }
                }
            } else {
                val results =
                    state.tests.filter { it.protocol == protocol.id }.sortedByDescending { it.at }
                var visibleCount by rememberSaveable(protocol.id) { mutableIntStateOf(30) }
                Text("${results.size} relevés · du plus récent au plus ancien", style = MaterialTheme.typography.titleMedium)
                focusedResult?.let { id ->
                    results.firstOrNull { it.id == id }?.let { result ->
                        Text("Résultat choisi",style=MaterialTheme.typography.titleMedium)
                        BenchmarkResultPanel(result,state.tests,protocol,now, showCalculation=false)
                    } ?: Text("Le résultat choisi n’est plus disponible.")
                }
                results.filterNot { it.id == focusedResult }.take(visibleCount).forEach { result ->
                    BenchmarkResultPanel(result, state.tests, protocol, now, showCalculation=false)
                    if (state.benchmarks.any { it.id == result.id && it.result != null })
                        Secondary("Corriger ce score · ${date(result.at)}") {
                            correcting = result.id
                        }
                }
                if (results.isNotEmpty()) BenchmarkResultCalculation(protocol, results)
                if (results.size > visibleCount)
                    Secondary("Afficher 30 résultats plus anciens") { visibleCount += 30 }
                if (results.isEmpty()) SignatureSurface(SignatureTone.CALM) {
                    Text("Ton premier repère reste à relever", style = MaterialTheme.typography.titleLarge)
                    Text("Aucun résultat enregistré pour ce test.")
                    Secondary("Préparer ce test") { view = "prepare" }
                }
            }
        }
    }
    state.benchmarks
        .find { it.id == correcting }
        ?.let { BenchmarkCorrectionDialog(vm, it) { correcting = null } }
}

@Composable
fun BenchmarkLiveScreen(
    vm: AppModel,
    run: BenchmarkRun,
    exercise: (Exercise) -> Unit,
    pain: () -> Unit,
) {
    val busy by vm.busy.collectAsState()
    val health by vm.benchmarkHealth.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val healthPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        if (BENCHMARK_HEALTH_CONNECT_ENABLED) vm.refreshBenchmarkHealth(run.id)
    }
    LaunchedEffect(run.id, run.stage) {
        if (BENCHMARK_HEALTH_CONNECT_ENABLED && run.stage == BenchmarkStage.REVIEW) vm.refreshBenchmarkHealth(run.id)
    }
    DisposableEffect(lifecycleOwner, run.id, run.stage) {
        val observer = LifecycleEventObserver { _, event ->
            if (BENCHMARK_HEALTH_CONNECT_ENABLED && event == Lifecycle.Event.ON_RESUME && run.stage == BenchmarkStage.REVIEW) vm.refreshBenchmarkHealth(run.id)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var tick by remember(run.id) { mutableStateOf(vm.benchmarkClock()) }
    LaunchedEffect(run.id) {
        while (true) {
            tick = vm.benchmarkClock()
            delay(200)
        }
    }
    val elapsed = run.effortClock?.let { BenchmarkReducer.elapsed(it, tick) }
    ShuttleLifecycle(vm, run)
    val soundUnavailable = benchmarkSoundCues(vm, run)
    Page(run.protocol.name, "Test en cours · chaque étape confirmée est sauvegardée") {
        BenchmarkStageRibbon(run)
        when (run.stage) {
            BenchmarkStage.WARMUP -> {
                val s = run.warmup[run.warmupFacts.size]
                var value by rememberSaveable(run.id, s.id) { mutableStateOf("") }
                var easy by rememberSaveable(run.id, s.id) { mutableStateOf(false) }
                SignatureSurface(SignatureTone.CALM) {
                    Text("Préparation · ${run.warmupFacts.size + 1}/${run.warmup.size}", style = MaterialTheme.typography.labelLarge)
                    Text(s.label, style = MaterialTheme.typography.headlineSmall)
                    Text(benchmarkWarmupLabel(s))
                    val stepTime = BenchmarkReducer.elapsed(run.stageClock ?: run.warmupClock, tick)
                    Text(
                        "Chronomètre de l’étape : ${stepTime?.let { clockText(it) } ?: "indisponible"}"
                    )
                    if (s.seconds != null && stepTime != null && stepTime >= s.seconds!! * 1000L)
                        Text("Durée prévue atteinte. Confirme ce que tu as réellement fait.")
                    Text(
                        "Temps depuis le début : ${BenchmarkReducer.elapsed(run.warmupClock, tick)?.let { clockText(it) } ?: "chronométrage à vérifier"}"
                    )
                    s.exercise?.let { id ->
                        vm.pack.exercises
                            .find { it.id == id }
                            ?.let { e -> ExerciseDetailsTag { exercise(e) } }
                    }
                    if (s.specific)
                        Empty(
                            "Conserve une large marge : au moins 4 répétitions possibles en plus, ou un maintien très facile. Si l’effort est inhabituel, arrête la préparation du test."
                        )
                    Field(
                        if (s.reps != null) "Répétitions réalisées"
                        else if (s.distanceM != null) "Mètres réalisés" else "Secondes réalisées",
                        value,
                        { value = it },
                        keyboardType = KeyboardType.Number,
                    )
                    if (s.exercise != null)
                        FilterChip(
                            easy,
                            { easy = !easy },
                            label = { Text("Étape facile, sans douleur ni perte de contrôle") },
                            modifier = Modifier.testTag("benchmark-warm-easy"),
                        )
                    val actual = decimal(value)
                    WideButton(
                        "Enregistrer cette étape",
                        !busy &&
                            actual != null &&
                            actual > 0 &&
                            (s.distanceM != null || actual % 1.0 == 0.0),
                    ) {
                        vm.benchmarkAction(
                            run.id,
                            BenchmarkActionKind.WARMUP_DONE,
                            BenchmarkWarmupFact(
                                s.id,
                                System.currentTimeMillis(),
                                if (s.reps != null) actual?.toInt() else null,
                                if (s.seconds != null) actual?.toInt() else null,
                                s.exercise == null || easy,
                                distanceM = if (s.distanceM != null) actual else null,
                            ),
                        )
                    }
                }
            }
            BenchmarkStage.READY ->
                SignatureSurface(SignatureTone.WARM) {
                    Text("Avant l’effort", style = MaterialTheme.typography.headlineSmall)
                    Text(run.protocol.instruction)
                    Empty(
                        "Le chronomètre reste continu. En cas d’arrêt ou de douleur, mets fin au test ; une reprise ne doit pas créer un faux record standardisé."
                    )
                    Text(
                        "Préparation écoulée : ${BenchmarkReducer.elapsed(run.warmupClock, tick)?.let { clockText(it) } ?: "inconnue"}"
                    )
                    if (run.protocol.guided!!.mode == BenchmarkMode.FIXED_REPS)
                        Empty(
                            "Relève le nombre de pompes à 60 s puis à 120 s. Prévois une personne ou un compteur externe pour les noter. "
                        )
                    WideButton("Démarrer le test", !busy && run.warmupFacts.all { it.easy }) {
                        vm.benchmarkAction(run.id, BenchmarkActionKind.BEGIN)
                    }
                    if (run.warmupFacts.any { !it.easy })
                        Empty(
                            "Au moins une étape n’a pas été déclarée facile. Reporte le test maximal."
                        )
                }
            BenchmarkStage.RUNNING ->
                SignatureSurface(SignatureTone.AURORA) {
                    Text("Chronomètre continu", style = MaterialTheme.typography.titleLarge)
                    if (soundUnavailable)
                        Empty(
                            "Un repère sonore n’a pas pu être joué. Vérifie le volume et garde le chronomètre visible."
                        )
                    if (run.conditions.sound) Text("Repères sonores activés pour cet écran.")
                    Text(
                        elapsed?.let { clockText(it) }
                            ?: "Chronométrage indisponible après redémarrage",
                        style = if (elapsed == null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displayLarge.copy(
                            fontSize = if (elapsed >= 3600000) 36.sp else 52.sp, fontFeatureSettings = "tnum"),
                        modifier = Modifier.testTag("benchmark-clock"),
                    )
                    if (run.protocol.guided!!.mode == BenchmarkMode.SHUTTLE) {
                        val audioElapsed =
                            run.audioClock?.let { BenchmarkReducer.elapsed(it, tick) }
                        val next = audioElapsed?.let { time ->
                            ShuttleBenchmark.legs.firstOrNull { it.endMs > time }
                        }
                        Text(
                            when {
                                audioElapsed == null -> "Mise en route de la cadence…"
                                audioElapsed < ShuttleBenchmark.COUNTDOWN_MS ->
                                    "Départ au signal long dans ${((ShuttleBenchmark.COUNTDOWN_MS - audioElapsed + 999) / 1000)} s"
                                next == null ->
                                    "Plafond de cette version atteint : palier 21. Arrête l’effort."
                                else ->
                                    "Navette demandée : palier ${next.stage}, navette ${next.shuttle}/${ShuttleBenchmark.count(next.stage)} · ${number(next.speed)} km/h"
                            }
                        )
                        Empty(
                            "L’affichage suit la cadence demandée. Le nombre de navettes réellement réussies devra être saisi après l’arrêt."
                        )
                    }
                    val cap = run.protocol.guided!!.capSeconds
                    if (elapsed != null && cap != null && elapsed >= cap * 1000L)
                        Text(
                            "Temps atteint : arrête l’effort et relève le résultat.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    else if (
                        run.protocol.guided!!.mode == BenchmarkMode.FIXED_REPS &&
                            elapsed != null &&
                            elapsed >= 60000
                    )
                        Text(
                            "60 secondes passées : le comptage intermédiaire devra être renseigné s’il a été relevé."
                        )
                    Text(run.protocol.instruction)
                    WideButton("Arrêter le chronomètre et saisir", !busy) {
                        vm.benchmarkAction(run.id, BenchmarkActionKind.STOP)
                    }
                    Empty(
                        "Le temps seul ne valide ni répétition ni distance. Garde cet écran visible pour les repères sonores. Après une sortie de l’écran, les sons manqués ne sont pas rejoués."
                    )
                }
            BenchmarkStage.REVIEW ->
                BenchmarkScoreForm(run, busy,
                    health = health,
                    refreshHealth = { vm.refreshBenchmarkHealth(run.id) },
                    requestHealth = { healthPermission.launch(AndroidBenchmarkHealthGateway.requiredPermissions) },
                    validateHealth = { proposal, save -> vm.confirmBenchmarkHealth(run.id, proposal, save) },
                ) {
                    value,
                    seconds,
                    reps60,
                    rpe,
                    respected,
                    note,
                    _,
                    distance,
                    hr ->
                    vm.benchmarkAction(
                        run.id,
                        BenchmarkActionKind.SAVE,
                        value = value,
                        seconds = seconds,
                        reps60 = reps60,
                        rpe = rpe,
                        respected = respected,
                        note = note,
                        distanceM = distance,
                        heartRate = hr,
                    )
                }
            else -> Unit
        }
        Panel("Conditions retenues") {
            Text(run.conditions.description)
            if (run.conditions.course == null)
                Text(
                    run.conditions.bodyWeight?.let {
                        "Poids : ${number(it.kg)} kg · ${date(it.observedAt)}"
                    } ?: "Poids corporel inconnu"
                )
        }
        Panel("Interrompre ou signaler") {
            if (
                run.stage in setOf(BenchmarkStage.WARMUP, BenchmarkStage.READY) &&
                    run.warmupFacts.isNotEmpty()
            )
                WideButton("Annuler la dernière étape préparatoire", !busy) {
                    vm.benchmarkAction(run.id, BenchmarkActionKind.UNDO_WARMUP)
                }
            Secondary("Signaler une douleur") { pain() }
            if (run.stage != BenchmarkStage.REVIEW)
                WideButton("Interrompre et conserver le relevé", !busy) {
                    vm.benchmarkAction(
                        run.id,
                        BenchmarkActionKind.INTERRUPT,
                        note = "Arrêt choisi pendant le test.",
                    )
                }
            if (run.stage == BenchmarkStage.REVIEW || run.effortClock == null)
                WideButton("Terminer sans score · conserver la préparation", !busy) {
                    vm.benchmarkAction(run.id, BenchmarkActionKind.DISCARD)
                }
        }
    }
}

@Composable
fun BenchmarkScoreForm(
    run: BenchmarkRun,
    busy: Boolean,
    health: BenchmarkHealthReading? = null,
    refreshHealth: () -> Unit = {},
    requestHealth: () -> Unit = {},
    validateHealth: (BenchmarkHealthProposal, () -> Unit) -> Unit = { _, _ -> },
    save: (Double, Double?, Int?, Double?, Boolean, String?, String?, Double?, Int?) -> Unit,
) {
    val mode = run.protocol.guided!!.mode
    val running = mode.isRun
    val shuttle = mode == BenchmarkMode.SHUTTLE
    val runTime = mode == BenchmarkMode.RUN_TIME
    val hold = mode == BenchmarkMode.HOLD
    val timed = run.protocol.guided!!.mode == BenchmarkMode.FIXED_REPS
    val editing = run.finished != null
    var value by rememberSaveable(run.id) { mutableStateOf(run.result?.value?.let(::number) ?: "") }
    var seconds by
        rememberSaveable(run.id) { mutableStateOf(run.result?.seconds?.let(::number) ?: "") }
    var reps60 by rememberSaveable(run.id) { mutableStateOf(run.result?.reps60?.toString() ?: "") }
    var rpe by rememberSaveable(run.id) { mutableStateOf(run.result?.rpe?.let(::number) ?: "") }
    var note by rememberSaveable(run.id) { mutableStateOf(run.scoreNote ?: "") }
    var distance by
        rememberSaveable(run.id) { mutableStateOf(run.result?.distanceM?.let(::number) ?: "") }
    var hr by rememberSaveable(run.id) { mutableStateOf(run.result?.heartRate?.toString() ?: "") }
    var correction by rememberSaveable(run.id) { mutableStateOf("") }
    var respected by rememberSaveable(run.id) { mutableStateOf(run.result?.respected ?: false) }
    var formAlive by remember(run.id) { mutableStateOf(true) }
    DisposableEffect(run.id) { onDispose { formAlive = false } }
    var draftVersion by remember(run.id) { mutableLongStateOf(0L) }
    var healthApplied by rememberSaveable(run.id) { mutableStateOf(false) }
    var appliedProposal by remember(run.id) { mutableStateOf<BenchmarkHealthProposal?>(null) }
    var healthRefused by rememberSaveable(run.id) { mutableStateOf(false) }
    // Even a cleared field counts as manual input; late arrivals cannot replace it.
    var measuresEdited by rememberSaveable(run.id) { mutableStateOf(false) }
    var error by rememberSaveable(run.id) { mutableStateOf<String?>(null) }
    var shuttleStage by
        rememberSaveable(run.id) { mutableStateOf(run.result?.shuttle?.stage?.toString() ?: "") }
    var shuttleNumber by
        rememberSaveable(run.id) { mutableStateOf(run.result?.shuttle?.shuttle?.toString() ?: "") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SignatureSurface(SignatureTone.CALM) {
            Text("Ton relevé", style = MaterialTheme.typography.labelLarge)
            Text("Résultat à confirmer", style = MaterialTheme.typography.headlineSmall)
            Text("Chronomètre relevé : ${run.elapsedMs?.let { clockText(it) } ?: "inconnu"}")
        }
        if (BENCHMARK_HEALTH_CONNECT_ENABLED && !editing && mode in setOf(BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME)) {
            Panel("Mesures de ta course") {
                Text(health?.message ?: "Recherche des mesures autorisées… La saisie manuelle reste disponible.")
                if (!healthRefused) health?.proposal?.takeIf { it.runId == run.id }?.let { proposal ->
                    val localStart = proposal.window.from.atZone(java.time.ZoneId.systemDefault())
                    val durationMs = java.time.Duration.between(proposal.window.from, proposal.window.until).toMillis()
                    val durationLabel = if (durationMs % 60_000L == 0L) "${durationMs / 60_000L} min" else "${number(durationMs / 1000.0)} s"
                    val timeLabel = localStart.format(java.time.format.DateTimeFormatter.ofPattern("HH 'h' mm", java.util.Locale.FRENCH))
                    val origin = if (proposal.watchDeclared) "Ta montre a enregistré" else "Health Connect a reçu"
                    Text("$origin une course de $durationLabel à $timeLabel : ${number(proposal.distanceM)} m. Utiliser ce résultat ?")
                    Text(BenchmarkHealthLabels.source(proposal.source, proposal.watchDeclared))
                    Text(BenchmarkHealthLabels.interval(proposal.window.from, proposal.window.until))
                    BenchmarkHealthLabels.heartRate(proposal.heartRate)?.let { Text(it) }
                    WideButton("Utiliser ces mesures", !busy && !measuresEdited && !editing) {
                        if (!measuresEdited) {
                            draftVersion++
                            if (runTime) {
                                value = ObservationFormValues.editableValue(java.time.Duration.between(proposal.window.from, proposal.window.until).toMillis() / 1000.0)
                                distance = ObservationFormValues.editableValue(proposal.distanceM)
                            } else {
                                value = ObservationFormValues.editableValue(proposal.distanceM)
                                seconds = ObservationFormValues.editableValue(java.time.Duration.between(proposal.window.from, proposal.window.until).toMillis() / 1000.0)
                            }
                            hr = proposal.heartRate?.toString() ?: ""
                            appliedProposal = proposal
                            healthApplied = true
                        }
                    }
                    Text("Les critères d’exécution et l’effort ressenti restent à confirmer par toi.")
                }
                if (measuresEdited) Text("Ta saisie est conservée. Les nouvelles mesures ne la remplacent pas.")
                if (healthApplied) WideButton("Corriger manuellement ces mesures", !busy) {
                    draftVersion++; healthApplied = false; appliedProposal = null; measuresEdited = true
                }
                WideButton("Refuser la proposition", !busy) {
                    draftVersion++
                    healthRefused = true
                    if (healthApplied) { value = ""; seconds = ""; distance = ""; hr = "" }
                    healthApplied = false; appliedProposal = null
                }
                WideButton("Vérifier les mesures reçues", !busy, onClick = refreshHealth)
                if (health?.state == BenchmarkHealthState.ACCESS_REQUIRED)
                    WideButton("Autoriser les courses et distances", !busy, onClick = requestHealth)
            }
        }
        run.interruptionReason?.let { Empty(it) }
        Empty(
            "Saisis ce que tu as relevé. Laisse vide ce que tu ignores."
        )
        if (run.effortClock == null)
            Empty("Le test n’a pas commencé. Tu peux terminer en conservant la préparation.")
        else {
            if (shuttle) {
                Field(
                    "Dernier palier avec une navette réussie",
                    shuttleStage,
                    { shuttleStage = it },
                    keyboardType = KeyboardType.Number,
                    help =
                        "Exemple : palier 8, navette 3. Saisis 8 ici et 3 ci-dessous. Une navette = un trajet de 20 m. 0 et 0 = aucune navette réussie.",
                )
                Field(
                    "Dernière navette réussie dans ce palier",
                    shuttleNumber,
                    { shuttleNumber = it },
                    keyboardType = KeyboardType.Number,
                    help =
                        "Dernière ligne atteinte à temps ; ne compte pas les navettes en retard. Le comptage n’est pas rempli automatiquement.",
                )
                shuttleStage
                    .toIntOrNull()
                    ?.takeIf { it in 1..ShuttleBenchmark.STAGES }
                    ?.let {
                        Text(
                            "Palier $it : ${ShuttleBenchmark.count(it)} navettes à ${number(ShuttleBenchmark.speed(it))} km/h."
                        )
                    }
            } else
                Field(
                    if (runTime) "Temps réellement réalisé · secondes"
                    else if (running) "Distance réellement parcourue · mètres"
                    else if (hold) "Durée tenue · secondes" else "Répétitions valides au total",
                    value,
                    {
                        value = it
                        draftVersion++
                        measuresEdited = true
                        healthApplied = false
                        appliedProposal = null
                        error = null
                    },
                    keyboardType =
                        if (runTime) KeyboardType.Text
                        else if (hold || running) KeyboardType.Decimal else KeyboardType.Number,
                    help =
                        if (runTime)
                            "Secondes, min:ss ou h:mm:ss. Exemple : 4:15:30 pour 4 h 15 min 30 s."
                        else null,
                )
            if (!hold && !runTime)
                Field(
                    if (timed || running) "Durée réalisée · secondes"
                    else "Durée de l’effort · secondes · facultatif",
                    seconds,
                    {
                        seconds = it
                        draftVersion++
                        measuresEdited = true
                        healthApplied = false
                        appliedProposal = null
                        error = null
                    },
                    keyboardType = KeyboardType.Decimal,
                )
            if (runTime)
                Field(
                    "Distance réellement parcourue · mètres",
                    distance,
                    {
                        distance = it
                        draftVersion++
                        measuresEdited = true
                        healthApplied = false
                        appliedProposal = null
                        error = null
                    },
                    keyboardType = KeyboardType.Decimal,
                    help =
                        "Distance cible : ${number(run.protocol.guided!!.distanceM!!)} m. Confirme seulement la distance réellement accomplie. Une distance différente reste un relevé libre.",
                )
            if (running)
                Field(
                    if (shuttle) "Fréquence cardiaque maximale relevée · bpm · facultative"
                    else "Fréquence cardiaque moyenne relevée · bpm · facultative",
                    hr,
                    {
                        hr = it
                        draftVersion++
                        measuresEdited = true
                        healthApplied = false
                        appliedProposal = null
                        error = null
                    },
                    keyboardType = KeyboardType.Number,
                )
            if (timed)
                Field(
                    "Répétitions à 60 s · si relevées",
                    reps60,
                    {
                        reps60 = it
                        draftVersion++
                        error = null
                    },
                    keyboardType = KeyboardType.Number,
                )
            Field(
                "${EffortScale.RPE_LABEL} · 0 à 10 · facultatif",
                rpe,
                {
                    rpe = it
                    draftVersion++
                    error = null
                },
                help =
                    "0 = aucun effort, 10 = effort maximal ressenti. Laisse vide si tu ne sais pas.",
                keyboardType = KeyboardType.Decimal,
            )
            Field(
                "Écart aux consignes · facultatif",
                note,
                {
                    note = it
                    draftVersion++
                    error = null
                },
                help =
                    "Prise, profondeur, pause ou autre condition modifiée : le résultat sera conservé à part.",
            )
            if (editing)
                Field(
                    "Motif de la correction",
                    correction,
                    {
                        correction = it
                        draftVersion++
                        error = null
                    },
                    help =
                        "Corrige seulement une erreur de saisie. La valeur précédente reste dans le journal.",
                )
            FilterChip(
                respected,
                { respected = !respected; draftVersion++ },
                label = { Text("Consignes d’exécution et d’arrêt respectées") },
                modifier = Modifier.testTag("benchmark-respected"),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            WideButton("Confirmer le résultat", !busy) {
                try {
                    fun optional(text: String): Double? =
                        if (text.isBlank()) null
                        else requireNotNull(decimal(text)) { "Nombre invalide." }
                    val score =
                        if (shuttle)
                            ShuttleBenchmark.result(
                                    requireNotNull(shuttleStage.toIntOrNull()) {
                                        "Renseigne le palier relevé."
                                    },
                                    requireNotNull(shuttleNumber.toIntOrNull()) {
                                        "Renseigne la navette relevée."
                                    },
                                )
                                .total
                                .toDouble()
                        else
                            requireNotNull(
                                if (runTime) RunningBenchmark.parseTime(value) else decimal(value)
                            ) {
                                "Renseigne le résultat relevé."
                            }
                    val sec = optional(seconds)
                    val effort = optional(rpe)
                    val metres = if (runTime) optional(distance) else null
                    val bpm =
                        if (hr.isBlank()) null
                        else requireNotNull(hr.toIntOrNull()) { "Fréquence cardiaque invalide." }
                    val split =
                        if (reps60.isBlank()) null
                        else
                            requireNotNull(reps60.toIntOrNull()) {
                                "Comptage intermédiaire invalide."
                            }
                    // Validate exactly the reducer contract before asking the persistence layer.
                    BenchmarkReducer.apply(
                        run,
                        BenchmarkAction(
                            "form-validation",
                            run.id,
                            if (editing) BenchmarkActionKind.CORRECT else BenchmarkActionKind.SAVE,
                            BenchmarkClock(System.currentTimeMillis(), 0, "preview"),
                            value = score,
                            seconds = sec,
                            reps60 = split,
                            rpe = effort,
                            respected = respected,
                            note = note.takeIf { it.isNotBlank() },
                            correctionReason = correction.takeIf { it.isNotBlank() },
                            distanceM = metres,
                            heartRate = bpm,
                        ),
                    )
                    error = null
                    val saveConfirmed = { save(
                        score,
                        sec,
                        split,
                        effort,
                        respected,
                        note.takeIf { it.isNotBlank() },
                        correction.takeIf { it.isNotBlank() },
                        metres,
                        bpm,
                    ) }
                    if (BENCHMARK_HEALTH_CONNECT_ENABLED && healthApplied) {
                        val proposal = requireNotNull(appliedProposal) { "Vérifie à nouveau les mesures ou corrige-les manuellement." }
                        require(health?.proposal == proposal) { "La proposition a changé. Vérifie-la à nouveau ou corrige manuellement." }
                        val versionAtConfirmation = draftVersion
                        val draftAtConfirmation = listOf(value, seconds, reps60, rpe, note, distance, hr, correction, respected)
                        validateHealth(proposal) {
                            if (formAlive && draftVersion == versionAtConfirmation && healthApplied && appliedProposal == proposal &&
                                draftAtConfirmation == listOf(value, seconds, reps60, rpe, note, distance, hr, correction, respected))
                                saveConfirmed()
                        }
                    } else saveConfirmed()
                } catch (e: IllegalArgumentException) {
                    error = e.message ?: "Vérifie les valeurs."
                }
            }
        }
        Disclosure("Comment c’est calculé", "benchmark-review-calculation") {
            Text("Un écart, une interruption ou un chronométrage incomplet garde le score comme relevé libre, sans l’utiliser comme test dans les mêmes conditions. Une valeur absente reste inconnue ; zéro indique un résultat nul que tu as relevé.")
        }
    }
}

@Composable
fun BenchmarkResultPanel(
    result: TestResult,
    results: List<TestResult>,
    protocol: TestProtocol,
    now: Long,
    showCalculation: Boolean = true,
) {
    val review =
        remember(result, results, now / 60000) { BenchmarkReview.compare(results, result.id, now) }
    SignatureSurface(SignatureTone.CALM) {
        Text("${date(result.at)} · ${if (result.context == "standardized") "test dans les mêmes conditions" else "relevé libre"}",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${number(result.value)} ${protocol.unit}",
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.testTag("benchmark-result-${result.id}"),
        )
        result.seconds?.let { Text("Durée : ${number(it)} s") }
        result.shuttle?.let {
            Text(
                "Dernière navette réussie : palier ${it.stage}, navette ${it.shuttle} · ${it.total} navettes au total"
            )
            if (
                it.stage == ShuttleBenchmark.STAGES &&
                    it.shuttle == ShuttleBenchmark.count(it.stage)
            )
                Text("Dernier palier de cette version atteint.")
            Text("Luc Léger", style = MaterialTheme.typography.labelSmall)
        }
        result.reps60?.let { Text("À 60 secondes : $it répétitions") }
        result.rpe?.let { Text("Effort ressenti : ${number(it)}/10") }
        result.distanceM?.let { Text("Distance réalisée : ${number(it)} m") }
        if (result.distanceM?.let { it > 0 } == true && result.seconds?.let { it > 0 } == true)
            Text("Allure moyenne : ${pace((result.seconds!! * 1000 / result.distanceM!!).toInt())}")
        result.heartRate?.let {
            Text(
                if (result.shuttle != null) "Fréquence cardiaque maximale : $it bpm"
                else "Fréquence cardiaque moyenne : $it bpm"
            )
        }
        result.conditions?.let { c ->
            Text(c.description)
            c.course?.let {
                Text(
                    "Surface : ${when(it.surface) { "track" -> "piste extérieure"
 "road" -> "route extérieure"
 else -> "tapis" }} · ${if (it.measured) "mesurée" else "mesure inconnue"}"
                )
                it.weather?.let { w -> Text("Météo : $w") }
                it.elevationM?.let { e -> Text("Dénivelé déclaré : ${number(e)} m") }
            }
            if (c.course == null)
                Text(
                    c.bodyWeight?.let { "Poids : ${number(it.kg)} kg · ${date(it.observedAt)}" }
                        ?: "Poids non renseigné."
                )
        }
        result.deviations.forEach { Empty(it) }
        review.best?.let {
            Text(
                "Meilleur dans ces conditions : ${number(it.value)} ${protocol.unit} · ${date(it.at)}"
            )
        }
        if (review.median != null)
            Text(
                "Médiane des ${review.count} derniers comparables sur 180 jours : ${number(review.median!!)} ${protocol.unit}"
            )
        else Empty("Pas assez de résultats comparables pour une médiane.")
        review.delta?.let {
            Text(
                "Écart premier → dernier : ${if (it > 0) "+" else ""}${number(it)} ${protocol.unit}"
            )
        }
        if (showCalculation) BenchmarkResultCalculation(protocol, listOf(result))
    }
}

@Composable
private fun BenchmarkResultCalculation(protocol: TestProtocol, results: List<TestResult>) {
        Disclosure("Comment c’est calculé", "benchmark-result-calculation") {
            Text(if (protocol.guided?.mode?.isRun == true)
                "La comparaison garde la même distance, le même parcours, la surface, la version et la préparation. Pour une distance fixe, le meilleur temps est le plus court. Pour le Cooper et le Luc Léger, le meilleur résultat est le plus élevé."
            else "La comparaison garde les mêmes règles, version, conditions, préparation et poids renseigné. Le score reste daté ; il ne décrit pas ta capacité actuelle et n’augmente pas automatiquement la charge.")
            Text("La médiane demande trois tests comparables sur 180 jours.")
            if (protocol.guided?.mode?.isRun != true) Text("Sans poids renseigné, la comparaison dans les mêmes conditions et la médiane restent indisponibles.")
            if (results.any { result -> result.shuttle?.let { it.stage == ShuttleBenchmark.STAGES && it.shuttle == ShuttleBenchmark.count(it.stage) } == true })
                Text("Le plafond de cette version ne définit pas ton maximum.")
        }
}

@Composable
private fun BenchmarkStageRibbon(run: BenchmarkRun) {
    val current = when (run.stage) {
        BenchmarkStage.WARMUP, BenchmarkStage.READY -> 0
        BenchmarkStage.RUNNING -> 1
        BenchmarkStage.REVIEW, BenchmarkStage.FINISHED, BenchmarkStage.ABORTED -> 2
    }
    val labels = listOf("Préparation", "Effort", "Relevé")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.large,
                color = if (i == current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("0${i + 1}", style = MaterialTheme.typography.labelLarge,
                        color = if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun clockText(ms: Long): String =
    if (ms >= 3600000) "%d:%02d:%02d".format(ms / 3600000, ms / 60000 % 60, ms / 1000 % 60)
    else "%02d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun BenchmarkCorrectionDialog(vm: AppModel, run: BenchmarkRun, dismiss: () -> Unit) {
    val busy by vm.busy.collectAsState()
    FormDialog("Corriger le score du test", dismiss) {
        BenchmarkScoreForm(run, busy) {
            value,
            seconds,
            reps60,
            rpe,
            respected,
            note,
            reason,
            distance,
            hr ->
            vm.benchmarkAction(
                run.id,
                BenchmarkActionKind.CORRECT,
                value = value,
                seconds = seconds,
                reps60 = reps60,
                rpe = rpe,
                respected = respected,
                note = note,
                correctionReason = reason,
                distanceM = distance,
                heartRate = hr,
                onSaved = dismiss,
            )
        }
    }
}
