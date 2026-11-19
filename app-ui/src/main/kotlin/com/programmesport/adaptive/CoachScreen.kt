package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.programmesport.*
import java.util.UUID
import kotlinx.serialization.encodeToString

val priorityChoices = linkedMapOf("1.5" to "HAUTE", "1.0" to "MOYENNE", "0.5" to "FAIBLE")

@Composable
fun CoachScreen(vm: AppModel, state: Snapshot, back: () -> Unit, preview: (Plan) -> Unit,
                activity: () -> Unit, pain: () -> Unit, equipment: () -> Unit, calibration: () -> Unit,
                initialRoadmapId: String? = null, clockMillis: () -> Long = System::currentTimeMillis,
                goalSelectionRequest: String? = null,
                onPrepareTest: ((String) -> Unit)? = null,
                onOpenAmbition: ((Goal) -> Unit)? = null) {
    var activeGoalRoadmapId by rememberSaveable { mutableStateOf(initialRoadmapId) }
    var section by rememberSaveable { mutableStateOf("trajectory") }
    var planningOpen by rememberSaveable { mutableStateOf(false) }
    var consumedGoalSelection by rememberSaveable { mutableStateOf<String?>(null) }
    var goalSelectionFocusPending by rememberSaveable { mutableStateOf(false) }
    val goalSelectionFocus = remember { BringIntoViewRequester() }
    LaunchedEffect(goalSelectionRequest) {
        if (goalSelectionRequest != null && goalSelectionRequest != consumedGoalSelection) {
            consumedGoalSelection = goalSelectionRequest
            activeGoalRoadmapId = null; planningOpen = false; section = "trajectory"
            goalSelectionFocusPending = true
        }
    }
    if (planningOpen) {
        BackHandler { planningOpen = false }
        SportPlanningScreen(vm, { planningOpen = false }, preview, openGoal = { activeGoalRoadmapId = it; planningOpen = false },
            chooseGoals = { activeGoalRoadmapId = null; section = "trajectory"; goalSelectionFocusPending = true; planningOpen = false })
        return
    }
    var revealDetails by rememberSaveable { mutableStateOf(false) }
    val detailed = revealDetails
    var withoutEquipment by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val motion = rememberSportMotion()
    var drafts by rememberSaveable { mutableStateOf(false) }
    var history by rememberSaveable { mutableStateOf<String?>(null) }
    var qualityDetails by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf("all") }
    var sort by rememberSaveable { mutableStateOf("priority") }
    var limit by rememberSaveable { mutableIntStateOf(20) }
    var selectedAnalysis by rememberSaveable { mutableStateOf<String?>(null) }
    var managing by rememberSaveable { mutableStateOf<String?>(null) }
    var runGoals by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialRoadmapId) {
        if (initialRoadmapId != null) activeGoalRoadmapId = initialRoadmapId
    }
    var refreshTick by remember { mutableLongStateOf(clockMillis()) }
    LaunchedEffect(Unit) { while(true) { kotlinx.coroutines.delay(60000); refreshTick=clockMillis() } }
    val tick=remember(state.entries,refreshTick) {clockMillis()}
    val input=remember(state.entries) { state.input(vm.pack) }
    val civil = rememberCivilClock(state.settings)
    val goalMetadata = remember(state.goals, state.goalPrograms) { GoalListMetadata.read(state.goals, state.goalPrograms) }
    val calculation=computed(state.entries,withoutEquipment,tick/60000) {
        SportDirector.overview(vm.pack,input,state.tests,tick,withoutEquipment).trajectory.also { vm.noteProposal(it, input, state.tests, tick) }
    }
    val report=calculation.value
    val activeGoals=remember(input.goals) {input.goals.filter(Coach::active).sortedWith(compareByDescending<Goal> {it.priority}.thenBy {it.name.lowercase(java.util.Locale.FRANCE)})}
    val focusedGoalIds=remember(activeGoals,input.settings.coachGoalIds) {
        input.settings.coachGoalIds ?: activeGoals.map {it.id}.toSet()
    }
    val roadmapGoals=remember(activeGoals,focusedGoalIds) { coachRoadmapGoals(activeGoals,focusedGoalIds) }
    val matchingGoals = remember(goalMetadata, search, statusFilter, sort) {
        GoalListMetadata.sorted(goalMetadata.filter { row ->
            (statusFilter == "all" || row.source.status.name == statusFilter) && row.source.name.contains(search.trim(), ignoreCase = true)
        }, sort).map { it.source }
    }
    if(runGoals) {
        BackHandler { runGoals=false }
        RunningGoalsScreen(vm, state, { runGoals = false }, prepare = onPrepareTest)
        return
    }
    val activeGoalRoadmap = state.goals.find { it.id == activeGoalRoadmapId }
    if (activeGoalRoadmap != null) {
        if (com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(activeGoalRoadmap)) {
            val close = { activeGoalRoadmapId = null; if (initialRoadmapId != null) back() }
            BackHandler(onBack = close)
            Page("Ambition confirmée") {
                Secondary("Retour", close)
                CompositeProgramAxes2027(activeGoalRoadmap, state, vm.pack,
                    onOpenAmbition = onOpenAmbition?.let { open -> { open(activeGoalRoadmap) } })
            }
            return
        }
        val roadmap = computed(activeGoalRoadmap, state.entries, tick / 60000) {
            AdaptiveRoadmapEngine.buildForGoal(
                pack = vm.pack,
                goal = activeGoalRoadmap,
                input = state.input(vm.pack),
                tests = state.tests,
                observations = state.observations,
                trajectory = null,
                now = tick
            )
        }
        val closeRoadmap = { activeGoalRoadmapId = null; if (initialRoadmapId != null) back() }
        BackHandler(onBack = closeRoadmap)
        val readyRoadmap = roadmap.value
        if (readyRoadmap != null) AdaptiveRoadmapScreen(readyRoadmap, closeRoadmap)
        else Page("Feuille de route adaptative") {
            Secondary("Retour", closeRoadmap)
            if (roadmap.error != null) Text(roadmap.error!!) else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        return
    }
    Page("Coach multisport", "Une trajectoire commune à tes objectifs, fondée sur tes données") {
        Secondary("Retour",back)
        WideButton("Planning et cours", modifier = Modifier.testTag("coach-planning")) { planningOpen = true }
        Choose("Vue du Coach",section,linkedMapOf("trajectory" to "Trajectoire actuelle","goals" to "Tous mes objectifs","analysis" to "Analyse et progression","needs" to "Besoins par qualité")) { section=it }
        when(section) {
            "trajectory" -> {
                LaunchedEffect(goalSelectionFocusPending) {
                    if (goalSelectionFocusPending) {
                        withFrameNanos { }
                        goalSelectionFocus.bringIntoView()
                        goalSelectionFocusPending = false
                    }
                }
                OutlinedButton({revealDetails=!revealDetails},Modifier.testTag("coach-details")) {
                    Text(if(detailed) "Fermer les détails" else "Détails")
                }
                SignatureSurface(SignatureTone.AURORA) {
                    Overline("Objectifs suivis ensemble", Modifier.bringIntoViewRequester(goalSelectionFocus).testTag("coach-goal-selector"))
                    Text(if (activeGoals.isEmpty()) "Choisir ton cap." else "${activeGoals.size} objectifs. Une trajectoire.",
                        style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    if(activeGoals.isEmpty()) Empty("Aucun objectif actif. Le Coach peut seulement proposer un entretien compatible avec les données disponibles.")
                    activeGoals.forEach { goal ->
                        val composite = com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal)
                        val comparable = if (composite) Computed<GoalSeries>() else computed(goal,state.entries,tick/60000) {
                            GoalProgress.series(vm.pack,goal,input,state.tests,state.observations,tick).firstOrNull()
                        }
                        val review=comparable.value?.review
                        val latest=review?.latest
                        val unit=review?.valueUnit ?: goal.unit
                        val target=goal.target?.let {"Cible ${number(it)} ${goal.unit}"} ?: "Amélioration générale"
                        val reference=when {
                            comparable.value==null -> if(comparable.error==null) "Lecture du repère…" else "Repère indisponible"
                            latest==null -> "Repère non établi"
                            review?.valueUnit!=null -> "Repère par discipline dans les détails"
                            else -> "Repère ${number(latest.value)} $unit"
                        }
                        FilterChip(
                            selected=goal.id in focusedGoalIds,
                            onClick={vm.coachGoals(if(goal.id in focusedGoalIds) focusedGoalIds-goal.id else focusedGoalIds+goal.id)},
                            label={Text(if (composite) "Ambition confirmée" else "${goal.name} · $target · $reference")},
                            modifier=Modifier.testTag("coach-goal-summary-${goal.id}").heightIn(min=48.dp).semantics { stateDescription=if(goal.id in focusedGoalIds) "Objectif suivi" else "Objectif non suivi" },
                        )
                        if (composite) state.goals.singleOrNull { it.id == goal.id }?.let { raw ->
                            CompositeProgramAxes2027(raw, state, vm.pack,
                                onOpenAmbition = onOpenAmbition?.let { open -> { open(raw) } })
                        }
                        if(detailed) {
                            comparable.value?.let { series -> series.review.latest?.let { point ->
                                Text("${goal.name} · ${number(point.value)} $unit · ${date(point.at)} · ${series.label}")
                            } }
                            TextButton({ managing = goal.id }, Modifier.testTag("coach-goal-manage-${goal.id}")) { Text("Gérer ${goal.name}") }
                        }
                    }
                    Empty("Tu peux sélectionner plusieurs objectifs de natures différentes. Ils restent distincts dans le journal mais alimentent une seule trajectoire.")
                    if(roadmapGoals.isEmpty()) {
                        WideButton(if (activeGoals.isEmpty()) "Créer mon premier objectif" else "Choisir l'objectif à ouvrir") { section = "goals" }
                    } else if(detailed) roadmapGoals.filterNot(com.programmesport.chemin.c6.AmbitionAdoption::isAmbition).forEach { goal ->
                        WideButton("Feuille de route : ${goal.name}", modifier = Modifier.testTag("coach-roadmap-${goal.id}")) { activeGoalRoadmapId = goal.id }
                    }
                }
                if(detailed && state.settings.interfaceLevel=="expert") Panel("Traçabilité de l’analyse") {
                    Empty("${state.entries.size} révisions visibles · pack ${vm.pack.version} · calcul local")
                    Empty("Les propositions, les activités réalisées et les signaux de récupération restent distincts.")
                }
                Text("Prochains entraînements",style=MaterialTheme.typography.titleLarge)
                Empty("L’ordre est glissant. Les étapes suivantes dépendent du réalisé et de la récupération ; aucune semaine fixe ni séance à rattraper.")
                if (report == null) {
                    if (calculation.error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else Text(calculation.error!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                CoachSessionChoices2027(report?.sessions.orEmpty(), vm.pack, input, detailed, motion,
                    available = report != null, preview = preview, defer = vm::deferCoach,
                    prefer = { vm.coachPreference(plan = it.id) })
                if(detailed) report?.periodization?.takeIf {it.isNotEmpty()}?.let { rows ->
                    Panel("Périodisation conditionnelle") {
                        rows.forEach {row ->
                            Text("${row.goal.name} · ${row.label}",style=MaterialTheme.typography.titleSmall)
                            Empty(row.explanation)
                        }
                        Empty("Ces états sont recalculés depuis les échéances et le réalisé. Ils ne forment ni des semaines fixes ni une prédiction de récupération.")
                    }
                }
                if(detailed) report?.arbitrations?.takeIf {it.isNotEmpty()}?.let { rows ->
                    Panel("Arbitrages entre objectifs") {
                        rows.forEach {row ->
                            Text(row.label,style=MaterialTheme.typography.titleSmall)
                            Empty(row.explanation)
                        }
                        Empty("Un arbitrage classe les propositions du moment. Il ne suspend aucun objectif et sera recalculé depuis le réalisé.")
                    }
                }
                if(detailed) report?.recovery?.takeIf { it.isNotEmpty() }?.let { rows ->
                    Panel("Reprise après interruption") {
                        rows.forEach { row ->
                            Text("${row.goal.name} · ${row.stage}",style=MaterialTheme.typography.titleSmall)
                            Empty(row.explanation)
                        }
                        Empty("Seules les activités réellement enregistrées sont utilisées. Une interruption ne crée ni séance à rattraper ni capacité supposée.")
                    }
                }
                if(detailed) report?.anatomy?.let { anatomy ->
                    if(anatomy.zones.isNotEmpty() || anatomy.asymmetryNotices.isNotEmpty()) Panel("Charge anatomique et côtés") {
                        anatomy.zones.take(8).forEach { row ->
                            Text("${BodyLocation.zones[row.zone] ?: row.zone} · ${row.status}",style=MaterialTheme.typography.titleSmall)
                            Text("Dernier travail pris en compte : ${date(row.lastAt)}")
                        }
                        anatomy.asymmetryNotices.forEach { Empty(it) }
                        anatomy.limitations.forEach { Empty(it) }
                    }
                }
                if(detailed) report?.coverage?.takeIf {it.isNotEmpty()}?.let { rows -> Panel("Couverture des prescriptions") {
                    rows.forEach { row ->
                        Text("${row.goal.name} · ${row.status}",style=MaterialTheme.typography.titleSmall)
                        Text("${row.completePlans}/${row.compatiblePlans} proposition(s) complète(s) compatible(s)")
                        row.missing.forEach { Empty(it) }
                    }
                    Empty("Ce contrôle décrit les prescriptions disponibles maintenant ; il ne transforme pas une cible en capacité actuelle.")
                } }
                Secondary(if(withoutEquipment) "Rétablir mon matériel habituel" else "Sans matériel / ailleurs") { withoutEquipment=!withoutEquipment }
                Empty("Durées estimées hors transitions ; les répétitions non chronométrées sont estimées à 4 s chacune.")
                report?.notices.orEmpty().forEach { Empty(it) }
                if(detailed) Panel("Ce qui a changé depuis la dernière décision") { CoachInsights.changes(input,state.tests,tick,state.entries,sports).forEach {Empty(it)} }
                Panel("Adapter à ma situation") {
                    Choose("Temps disponible",input.settings.coachMaxMinutes?.toString() ?: "none",linkedMapOf("none" to "Sans limite choisie","15" to "15 min","30" to "30 min","45" to "45 min","60" to "60 min","90" to "90 min")) {vm.coachBudget(it.toIntOrNull())}
                    Choose("Qualité préférée pour la prochaine séance",if(CoachPreferences.active(input,tick)) input.settings.coachPreferredQuality ?: "none" else "none",mapOf("none" to "Laisser le Coach choisir")+vm.pack.qualities.associate {it.id to it.name}) {vm.coachPreference(quality=it.takeUnless {v->v=="none"})}
                    if(CoachPreferences.active(input,tick)) Secondary("Effacer ma préférence de séance") {vm.coachPreference()}
                    Empty("La préférence expire après 24 h ou une nouvelle activité. Elle ne contourne ni les restrictions, ni le matériel, ni le temps disponible.")
                    Secondary("Autre sport",activity)
                    Secondary("Douleur / restriction",pain)
                    Secondary("Matériel indisponible",equipment)
                    Secondary("Construire mes repères",calibration)
                    Secondary("Gérer tous mes objectifs") { section="goals" }
                }
            }
            "goals" -> {
                WideButton("Objectif course ou distance libre", modifier = Modifier.testTag("coach-running-goals")) { runGoals=true }
                WideButton("Objectif force ou capacité physique") { creating="exercise" }
                Secondary("Objectif général ou mesure de santé") { creating="general" }
                Secondary("Décrire plusieurs objectifs") {drafts=true}
                Empty("Une priorité HAUTE n’impose pas une séance difficile et ne contourne aucune restriction.")
                Field("Rechercher un objectif",search,{search=it.take(200);limit=20})
                Choose("Filtrer les objectifs",statusFilter,mapOf("all" to "Tous les statuts")+GoalStatus.entries.associate {it.name to goalLabel(it)}) {statusFilter=it;limit=20}
                Choose("Trier les objectifs",sort,linkedMapOf("priority" to "Actifs d’abord, puis priorité","deadline" to "Échéance la plus proche")) {sort=it;limit=20}
                Empty("${matchingGoals.size} objectif(s) correspondant(s)")
                matchingGoals.take(limit).forEach { g ->
                    val composite = com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(g)
                    Panel(if (composite) "Ambition confirmée" else g.name) {
                        val metadata = goalMetadata.singleOrNull { it.source == g }
                        val parent = metadata?.parent
                        val resolved = metadata?.resolved
                        val effectivePriority = metadata?.priority
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${goalLabel(g.status)} · priorité")
                            if (effectivePriority != null) Text(
                                ProgrammingPriority.from(effectivePriority).label,
                                color = Tokens.priorityColor(ProgrammingPriority.from(effectivePriority)),
                            ) else Text("Contexte à relire", Modifier.testTag("coach-goal-metadata-unavailable-${g.id}"))
                        }
                        if (metadata?.legacyPriority == true) Empty("Priorité historique hors de la plage actuelle : ${number(effectivePriority!!)}. Cette lecture ne la modifie pas.")
                        if(resolved?.priorityInherited==true) Empty("Priorité héritée du programme « ${parent?.title} ». Un choix ici devient une exception individuelle.")
                        if(parent!=null && parent.status!=GoalProgramStatus.ACTIVE) Empty("Programme « ${parent.title} » inactif : cet objectif ne pilote pas les séances proposées.")
                        if (composite) CompositeProgramAxes2027(g, state, vm.pack,
                            onOpenAmbition = onOpenAmbition?.let { open -> { open(g) } })
                        else Text(g.target?.let { "Cible ${number(it)} ${g.unit}" } ?: "Amélioration générale, sans cible chiffrée")
                        g.exerciseTarget?.let { Text(it.load.label() + (it.reps?.let { n -> " · $n répétitions" } ?: "") + (it.windowSeconds?.let { n -> " · fenêtre $n s" } ?: "")) }
                        if (metadata?.missingParent == true) Empty("Le programme associé n’est plus disponible. Les valeurs propres restent conservées ; les champs hérités restent à relire.")
                        if (metadata?.deadlineKnown == true) Text(metadata.deadline?.let { "Échéance ${GoalDates.display(it, civil.zone)}" } ?: "Aucune échéance effective")
                        else Text("Échéance : contexte à relire")
                        if (resolved?.deadlineInherited == true) Empty("Échéance héritée du programme « ${parent?.title} ».")
                        val priorityKey = effectivePriority?.toString().orEmpty()
                        val priorityOptions = (if (priorityKey !in priorityChoices) mapOf(priorityKey to
                            (effectivePriority?.let { "Priorité conservée : ${number(it)} · choisir une valeur propre" } ?: "Choisir une priorité propre")) else emptyMap()) + priorityChoices
                        Choose("Priorité de ${g.name}", priorityKey, priorityOptions) { v ->
                            vm.saveGoal(g,g.copy(priority=v.toDouble(),inheritProgramPriority=false,modified=System.currentTimeMillis()))
                        }
                        if (!composite) WideButton("Feuille de route : ${g.name}") { activeGoalRoadmapId = g.id }
                        // Les lectures restent en clair — on les fait souvent, elles ne changent
                        // rien. Le cycle de vie (modifier, pause, archiver, supprimer) part dans
                        // la feuille commune : il était replié derrière « Autres actions », donc
                        // à chercher, et archiver n'existait nulle part. Voir EntityLifecycle.
                        Secondary("Historique : ${g.name}") {history=g.id}
                        Secondary("Analyser : ${g.name}") {selectedAnalysis=g.id;section="analysis"}
                        Secondary("Gérer : ${g.name}") { managing=g.id }
                    }
                }
                if(matchingGoals.size>limit) Secondary("Afficher 20 objectifs de plus") {limit+=20}
            }
            "analysis" -> {
                if(state.goals.isEmpty()) Empty("Crée un objectif pour retrouver ici ses repères, sa tendance et sa projection.")
                val goal = coachAnalysisGoal(selectedAnalysis, GoalListMetadata.sorted(goalMetadata, "priority").map { it.source })
                LaunchedEffect(goal?.id) { if (selectedAnalysis == null && goal != null) selectedAnalysis = goal.id }
                if (selectedAnalysis != null && goal == null) {
                    Choose("Objectif analysé", selectedAnalysis.orEmpty(),
                        linkedMapOf(selectedAnalysis.orEmpty() to "Objectif précédent indisponible") + state.goals.associate { it.id to it.name }) { selectedAnalysis = it }
                    Text("L’objectif sélectionné n’est plus disponible. Aucun autre objectif ne le remplace : choisis explicitement celui que tu souhaites analyser.",
                        Modifier.testTag("coach-analysis-unavailable"))
                    Secondary("Choisir parmi mes objectifs") { section = "goals" }
                }
                goal?.let {
                    Choose("Objectif analysé",it.id,state.goals.associate {g->g.id to g.name}) {selectedAnalysis=it}
                    if (com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it))
                        CompositeProgramAxes2027(it, state, vm.pack, onOpenAmbition = onOpenAmbition?.let { open -> { open(it) } })
                    else {
                        CoachGoalAnalysis(vm,state,it,tick,calibration,activity)
                        WideButton("Feuille de route adaptative : ${it.name}") { activeGoalRoadmapId = it.id }
                    }
                    Secondary("Historique : ${it.name}") {history=it.id}
                }
                report?.relationships?.takeIf {it.isNotEmpty()}?.let { relationships -> Panel("Objectifs communs et arbitrages") {relationships.forEach {Text(it)}} }
            }
            "needs" -> {
                if(report==null) Empty(calculation.error ?: "Calcul des besoins…")
                else CoachInsights.needs(vm.pack,input,report,tick).forEach {need -> Panel(need.quality.name) {
                    Text(need.status)
                    Text("Objectifs : ${need.goalNames.joinToString().ifBlank {"entretien général"}}")
                    Text("Dernière exposition significative : ${need.state.last?.let(::date) ?: "non établie"}")
                    Secondary("Contributions : ${need.quality.name}") {qualityDetails=need.quality.id}
                } }
                Empty("Les contributions multisports sont comptées selon le modèle. Elles ne prouvent pas une capacité actuelle ni une équivalence entre sports.")
            }
        }
    }
    if(drafts) GoalDraftDialog(vm) {drafts=false}
    history?.let {id -> state.goals.find {it.id==id}?.let {GoalHistoryDialog(vm,it,state.entries) {history=null}}}
    qualityDetails?.let {CoachQualityDialog(vm,state,it,tick) {qualityDetails=null}}
    if (creating == "exercise" || creating == "general") {
        val kind = creating!!
        GoalEditorWithReceipt(null, null, "coach-create:$kind", { creating = null }, state.goalPrograms,
            save = { expected, parent, value, failed, accepted ->
                vm.saveGoal(expected, value, expectedProgram = parent, onError = failed, onSaved = accepted)
            }) { source, close, submit ->
            if (kind == "exercise") ExerciseGoalForm(source, vm.pack, input.equipment, close, submit)
            else GeneralGoalForm(source, vm.pack, close, submit)
        }
    }
    editing?.let { id ->
        val source = state.goals.singleOrNull { it.id == id }
        GoalFormWithReceipt(source, source, state.goalPrograms, vm.pack, { editing = null }, ownerIdentity = id) { expected, parent, value, failure, accepted ->
            vm.saveGoal(expected, value, expectedProgram = parent, onError = failure, onSaved = accepted)
        }
    }
    // Une seule implémentation du cycle de vie pour les deux écrans jumeaux qui listent les
    // objectifs : la 0.37 avait corrigé l'un et oublié l'autre, ce qui est un défaut de
    // structure, pas d'attention.
    managing?.let { id -> state.goals.find { it.id == id }?.let { goal ->
        GoalActionsSheet(vm, goal, state.goalPrograms, { managing = null }) { editing = goal.id }
    } }
}

@Composable
internal fun CoachSessionSurface(index: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
    if (index == 0) SignatureSurface(SignatureTone.WARM) {
        Overline("Prochaine séance")
        Text(title, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        content()
    } else Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
fun GoalAnalysisPanel(review: GoalAnalysis) {
    val goal=review.goal
    val measuredUnit = review.valueUnit ?: goal.unit
    Panel(goal.name) {
        Text("${goalLabel(goal.status)} · confiance ${review.confidence}")
        if (review.valueUnit != null) Text("Durée réalisée par discipline · secondes ; distincte de la cible globale.")
        Text(review.trend,style=MaterialTheme.typography.titleSmall)
        goal.target?.let { Text("Cible : ${number(it)} ${goal.unit}") }
        goal.deadline?.let { Text("Échéance ${GoalDates.display(it)} · ${GoalDates.days(it,System.currentTimeMillis())} jours") }
        fun value(p:Point?)=p?.let { "${number(it.value)} $measuredUnit · ${date(it.at)}" } ?: "inconnu"
        Text("Départ observé : ${value(review.baseline)}")
        goal.baseline?.let { Empty("Référence initiale déclarée : ${number(it)} ${goal.unit} ; conservée séparément des observations.") }
        Text("Dernier comparable : ${value(review.latest)}")
        Text("Meilleur historique : ${value(review.best)}")
        Text("Meilleur récent (28 jours) : ${value(review.recentBest)}")
        review.remainingToTarget?.let {Text(when {
            it>0 -> "Écart restant à la cible : ${number(it)} ${goal.unit}"
            review.achievement?.currentComparable==false -> "Cible atteinte historiquement : voir le relevé daté. Ce fait ne confirme pas le niveau actuel."
            else -> "Cible atteinte ou dépassée dans cette série ; à confirmer dans des conditions comparables."
        })}
        review.observedProgress?.let {Text("Part du chemin observée depuis le premier relevé : ${number(it*100)} %")}
        review.totalChange?.let { Text("Variation totale : ${number(it)} $measuredUnit") }
        review.recentChange?.let { Text("Variation récente : ${number(it)} $measuredUnit") }
        Empty(review.explanation)
        Text(review.projection)
        review.forecast?.let { f ->
            Text("Scénarios conditionnels : favorable ${f.favorable} j · central ${f.central} j · prudent ${f.prudent} j, depuis le dernier relevé.")
            Empty(f.explanation)
        }
        if (review.facts.size >= 2) ProductChart(review.facts.takeLast(180).mapIndexed { index, fact ->
            ProductChartPoint("${fact.point.at}:$index", date(fact.point.at), fact.point.value,
                "${number(fact.point.value)} $measuredUnit · ${fact.source} · ${contextLabel(fact.point.context)}", fact.point.at)
        }, measuredUnit, tag = "goal-analysis-chart")
        review.facts.takeLast(5).forEach { row -> Text("${date(row.point.at)} · ${number(row.point.value)} $measuredUnit · ${row.source}") }
        if(review.facts.isEmpty()) Empty("Aucun relevé comparable disponible. La cible ne constitue pas une capacité actuelle.")
    }
}

@Composable
fun GeneralGoalForm(old: Goal?,pack:Pack,dismiss:()->Unit,save:(Goal)->Unit) {
    GoalEditorContinuityHost(old, old, "general-goal", dismiss, { _, value -> save(value) }) { source, close, submit ->
        GeneralGoalEditor(source, pack, close, submit)
    }
}

@Composable
private fun GeneralGoalEditor(old: Goal?, pack: Pack, dismiss: () -> Unit, save: (Goal) -> Unit) {
    val newGoalId = rememberSaveable { UUID.randomUUID().toString() }
    val newGoalCreated = rememberSaveable { System.currentTimeMillis() }
    val metadata = rememberGoalInheritedMetadata(old)
    val priority = metadata.priority
    val due = metadata.deadline
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var quality by rememberSaveable { mutableStateOf(old?.quality ?: "aerobic") }
    var mode by rememberSaveable { mutableStateOf("general") }
    var status by rememberSaveable { mutableStateOf(old?.status?.name ?: "ACTIVE") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var changeType by rememberSaveable { mutableStateOf(false) }
    val dirty = name != (old?.name ?: "") || quality != (old?.quality ?: "aerobic") ||
        metadata.changed || status != (old?.status?.name ?: "ACTIVE")
    if (mode == "measurement") { GoalForm(old, pack, dismiss, save); return }
    val close = { if (dirty) discard = true else dismiss() }
    FormDialog("Objectif général", close, actions = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("L’objectif est confirmé après Enregistrer.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton("Enregistrer l’objectif") {
            try {
                require(name.isNotBlank()) {"Donne un nom à l’objectif."}
                val now=System.currentTimeMillis()
                val g=old ?: Goal(newGoalId,name,quality,"general_$quality",null,"qualité",1.0,null,GoalStatus.ACTIVE,newGoalCreated,now)
                save(g.copy(name=name.trim(),quality=quality,metric="general_$quality",priority=old?.priority ?: priority.toDouble(),deadline=old?.deadline, inheritProgramPriority=old?.inheritProgramPriority == true, inheritProgramDeadline=old?.inheritProgramDeadline == true,status=GoalStatus.valueOf(status),modified=now))
            } catch(e:Exception) {error=e.message}
        }
    }) {
        SignatureSurface(SignatureTone.WARM) {
            Overline("Une qualité à développer")
            Text(name.ifBlank { "Qu’est-ce qui compte pour toi ?" }, style = MaterialTheme.typography.headlineSmall)
            Text(pack.qualities.find { it.id == quality }?.name ?: quality, style = MaterialTheme.typography.titleMedium)
            Text("Objectif qualitatif · aucune cible chiffrée", style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("Ton intention")
        if (old == null) Choose("Type", mode, linkedMapOf("general" to "Améliorer une qualité", "measurement" to "Suivre une mesure de santé")) {
            if (it != mode) { if (dirty) changeType = true else { metadata.reset(); mode = it } }
        }
        Field("Nom de l’objectif", name, { name = it }, "Ex. : améliorer mon grip")
        Choose("Qualité", quality, pack.qualities.associate { it.id to it.name }) { quality = it }
        SectionHeader("Place dans ton entraînement")
        GoalInheritedMetadataNotice(metadata)
        Choose("Priorité", priority, priorityChoices) { metadata.choosePriority(it) }
        Field("Échéance facultative", due, metadata::editDeadline, "JJ/MM/AAAA")
        Choose("Statut", status, GoalStatus.entries.associate { it.name to goalLabel(it) }) { status = it }
    }
    if (discard) Confirm("Abandonner l’objectif ?", "Ton intention et tes choix n’ont pas été enregistrés.",
        "Abandonner", { discard = false }, dismiss)
    if (changeType) Confirm("Changer de type d’objectif ?", "Le formulaire de mesure démarre avec de nouveaux champs. Le brouillon qualitatif actuel sera abandonné.",
        "Changer de type", { changeType = false }, { changeType = false; metadata.reset(); mode = "measurement" })
}
