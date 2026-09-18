package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.*
import java.util.UUID
import kotlinx.serialization.encodeToString

val priorityChoices = linkedMapOf("1.5" to "HAUTE", "1.0" to "MOYENNE", "0.5" to "FAIBLE")

@Composable
fun CoachScreen(vm: AppModel, state: Snapshot, back: () -> Unit, preview: (Plan) -> Unit,
                activity: () -> Unit, pain: () -> Unit, equipment: () -> Unit, calibration: () -> Unit) {
    var section by rememberSaveable { mutableStateOf("trajectory") }
    var withoutEquipment by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var runGoals by rememberSaveable { mutableStateOf(false) }
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while(true) { kotlinx.coroutines.delay(60000); tick=System.currentTimeMillis() } }
    val input=remember(state.entries) { state.input(vm.pack) }
    val report=remember(state.entries,withoutEquipment,tick/60000) { Coach.build(vm.pack,input,state.tests,tick,withoutEquipment) }
    if(runGoals) {
        BackHandler { runGoals=false }
        RunningGoalsScreen(vm,state,{runGoals=false}) { runGoals=false }
        return
    }
    Page("Coach multisport", "Une trajectoire commune à vos objectifs, fondée sur vos données") {
        Secondary("Retour",back)
        Choose("Vue du Coach",section,linkedMapOf("trajectory" to "Trajectoire actuelle","goals" to "Tous mes objectifs","analysis" to "Analyse et progression")) { section=it }
        when(section) {
            "trajectory" -> {
                Text("Prochains entraînements",style=MaterialTheme.typography.titleLarge)
                Empty("L’ordre est glissant. Les étapes suivantes dépendent du réalisé et de la récupération ; aucune semaine fixe ni séance à rattraper.")
                Secondary(if(withoutEquipment) "Rétablir mon matériel habituel" else "Sans matériel / ailleurs") { withoutEquipment=!withoutEquipment }
                Empty("Durées estimées hors transitions ; les répétitions non chronométrées sont estimées à 4 s chacune.")
                report.sessions.forEachIndexed { index,item ->
                    Panel("${index+1} · ${item.plan.name}") {
                        Text("Priorité ${item.priority.label} · intensité ${item.intensity}",style=MaterialTheme.typography.titleSmall)
                        Text("${item.stability} · environ ${item.estimatedMinutes} min")
                        Text("Objectifs : ${item.goals.joinToString { it.name }.ifBlank { "entretien général" }}")
                        Text("Qualités : ${vm.pack.qualities.filter { it.id in item.qualities }.joinToString { it.name }}")
                        val gear=item.plan.steps.flatMap { s -> vm.pack.exercises.find { it.id==s.exercise }?.equipment.orEmpty() }.distinct()
                        Text("Matériel : ${gear.joinToString { id -> input.equipment.find { it.id==id }?.name ?: id }.ifBlank { "aucun équipement requis" }}")
                        Secondary(if(expanded=="slot-$index") "Fermer les explications" else "Pourquoi cette séance ?") { expanded=if(expanded=="slot-$index") null else "slot-$index" }
                        if(expanded=="slot-$index") {
                            item.reasons.forEach { Text("• $it") }
                            Empty("Compatible avec les restrictions renseignées au calcul ; vérification renouvelée au démarrage.")
                        }
                        WideButton(if(index==0) "Voir la séance complète" else "Examiner cette séance envisagée") { preview(item.plan) }
                        if(index==0) Secondary("Pas aujourd’hui") { vm.deferCoach(item.plan) }
                    }
                }
                report.notices.forEach { Empty(it) }
                Panel("Adapter à ma situation") {
                    Secondary("Autre sport",activity)
                    Secondary("Douleur / restriction",pain)
                    Secondary("Matériel indisponible",equipment)
                    Secondary("Construire mes repères",calibration)
                    Secondary("Gérer tous mes objectifs") { section="goals" }
                }
            }
            "goals" -> {
                WideButton("Objectif course ou distance libre") { runGoals=true }
                WideButton("Objectif force ou capacité physique") { creating="exercise" }
                Secondary("Objectif général ou mesure de santé") { creating="general" }
                Empty("Une priorité HAUTE n’impose pas une séance difficile et ne contourne aucune restriction.")
                state.goals.sortedWith(compareByDescending<Goal> { Coach.active(it) }.thenByDescending { it.priority }.thenBy { it.id }).forEach { g ->
                    Panel(g.name) {
                        Text("${goalLabel(g.status)} · priorité ${ProgrammingPriority.from(g.priority).label}")
                        Text(g.target?.let { "Cible ${number(it)} ${g.unit}" } ?: "Amélioration générale, sans cible chiffrée")
                        g.exerciseTarget?.let { Text(it.load.label() + (it.reps?.let { n -> " · $n répétitions" } ?: "") + (it.windowSeconds?.let { n -> " · fenêtre $n s" } ?: "")) }
                        g.deadline?.let { Text("Échéance ${GoalDates.display(it)}") }
                        Choose("Priorité de ${g.name}",ProgrammingPriority.from(g.priority).weight.toString(),priorityChoices) { v ->
                            vm.save("goal",g.id,Codec.json.encodeToString(g.copy(priority=v.toDouble(),modified=System.currentTimeMillis())))
                        }
                        Secondary("Modifier : ${g.name}") { editing=g.id }
                        Secondary(if(Coach.active(g)) "Mettre en pause : ${g.name}" else "Réactiver : ${g.name}") {
                            vm.save("goal",g.id,Codec.json.encodeToString(g.copy(status=if(Coach.active(g)) GoalStatus.PAUSED else GoalStatus.ACTIVE,modified=System.currentTimeMillis())))
                        }
                        Secondary("Supprimer : ${g.name}") { deleting=g.id }
                    }
                }
            }
            else -> {
                if(state.goals.isEmpty()) Empty("Créez un objectif pour retrouver ici ses repères, sa tendance et sa projection.")
                state.goals.sortedByDescending { Coach.active(it) }.forEach { goal ->
                    val review=remember(state.entries,goal,tick/60000) { GoalProgress.analyze(vm.pack,goal,input,state.tests,state.observations,tick) }
                    GoalAnalysisPanel(review)
                }
                Panel("Qualités à suivre") {
                    report.qualities.values.sortedByDescending { it.urgency }.forEach { q ->
                        val name=vm.pack.qualities.first { it.id==q.id }.name
                        Text(name,style=MaterialTheme.typography.titleSmall)
                        Empty(when { q.last==null -> "Exposition significative non établie"; q.urgency>=vm.pack.policy.urgent -> "Besoin prioritaire selon les faits disponibles"; else -> "Entretien à suivre" })
                        q.last?.let { Text("Dernière exposition : ${date(it)}") }
                    }
                    Empty("Les contributions des autres sports sont prises en compte. Elles ne prouvent pas une équivalence avec un entraînement spécifique.")
                }
                if(report.relationships.isNotEmpty()) Panel("Objectifs communs et arbitrages") { report.relationships.forEach { Text(it) } }
            }
        }
    }
    if(creating=="exercise") ExerciseGoalForm(null,vm.pack,input.equipment,{creating=null}) { g -> vm.save("goal",g.id,Codec.json.encodeToString(g)) { creating=null } }
    if(creating=="general") GeneralGoalForm(null,vm.pack,{creating=null}) { g -> vm.save("goal",g.id,Codec.json.encodeToString(g)) { creating=null } }
    editing?.let { id -> state.goals.find { it.id==id }?.let { old ->
        val dismiss={ editing=null }
        val save:(Goal)->Unit={ g -> vm.save("goal",g.id,Codec.json.encodeToString(g)) {editing=null} }
        when { old.exerciseTarget!=null -> ExerciseGoalForm(old,vm.pack,input.equipment,dismiss,save)
            old.metric.startsWith("general_") -> GeneralGoalForm(old,vm.pack,dismiss,save)
            else -> GoalForm(old,vm.pack,dismiss,save) }
    } }
    deleting?.let { id -> Confirm("Supprimer cet objectif ?","Les activités et résultats déjà enregistrés seront conservés.","Supprimer l’objectif",{deleting=null}) { vm.delete("goal",id);deleting=null } }
}

@Composable
fun GoalAnalysisPanel(review: GoalAnalysis) {
    val goal=review.goal
    Panel(goal.name) {
        Text("${goalLabel(goal.status)} · confiance ${review.confidence}")
        Text(review.trend,style=MaterialTheme.typography.titleSmall)
        goal.target?.let { Text("Cible : ${number(it)} ${goal.unit}") }
        goal.deadline?.let { Text("Échéance ${GoalDates.display(it)} · ${GoalDates.days(it,System.currentTimeMillis())} jours") }
        fun value(p:Point?)=p?.let { "${number(it.value)} ${goal.unit} · ${date(it.at)}" } ?: "inconnu"
        Text("Départ observé : ${value(review.baseline)}")
        goal.baseline?.let { Empty("Référence initiale déclarée : ${number(it)} ${goal.unit} ; conservée séparément des observations.") }
        Text("Dernier comparable : ${value(review.latest)}")
        Text("Meilleur historique : ${value(review.best)}")
        Text("Meilleur récent (28 jours) : ${value(review.recentBest)}")
        review.totalChange?.let { Text("Variation totale : ${number(it)} ${goal.unit}") }
        review.recentChange?.let { Text("Variation récente : ${number(it)} ${goal.unit}") }
        Empty(review.explanation)
        Text(review.projection)
        review.forecast?.let { f ->
            Text("Scénarios conditionnels : favorable ${f.favorable} j · central ${f.central} j · prudent ${f.prudent} j, depuis le dernier relevé.")
            Empty(f.explanation)
        }
        if(review.facts.size>=2) TrendChart(review.facts.takeLast(180).map { it.point })
        review.facts.takeLast(5).forEach { row -> Text("${date(row.point.at)} · ${number(row.point.value)} ${goal.unit} · ${row.source}") }
        if(review.facts.isEmpty()) Empty("Aucun relevé comparable disponible. La cible ne constitue pas une capacité actuelle.")
    }
}

@Composable
fun GeneralGoalForm(old: Goal?,pack:Pack,dismiss:()->Unit,save:(Goal)->Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var quality by rememberSaveable { mutableStateOf(old?.quality ?: "aerobic") }
    var priority by rememberSaveable { mutableStateOf(ProgrammingPriority.from(old?.priority ?: 1.0).weight.toString()) }
    var due by rememberSaveable { mutableStateOf(old?.deadline?.let(GoalDates::display) ?: "") }
    var mode by rememberSaveable { mutableStateOf("general") }
    var status by rememberSaveable { mutableStateOf(old?.status?.name ?: "ACTIVE") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    if(mode=="measurement") { GoalForm(old,pack,dismiss,save);return }
    FormDialog("Objectif général",dismiss) {
        if(old==null) Choose("Type",mode,linkedMapOf("general" to "Améliorer une qualité","measurement" to "Suivre une mesure de santé")) {mode=it}
        Field("Nom de l’objectif",name,{name=it},"Ex. : améliorer mon grip")
        Choose("Qualité",quality,pack.qualities.associate { it.id to it.name }) {quality=it}
        Choose("Priorité",priority,priorityChoices) {priority=it}
        Field("Échéance facultative",due,{due=it},"JJ/MM/AAAA")
        Choose("Statut",status,GoalStatus.entries.associate {it.name to goalLabel(it)}) {status=it}
        error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
        WideButton("Enregistrer l’objectif") {
            try {
                require(name.isNotBlank()) {"Donnez un nom à l’objectif."}
                val now=System.currentTimeMillis()
                val g=old ?: Goal(UUID.randomUUID().toString(),name,quality,"general_$quality",null,"qualité",1.0,null,GoalStatus.ACTIVE,now,now)
                save(g.copy(name=name.trim(),quality=quality,metric="general_$quality",priority=priority.toDouble(),deadline=GoalDates.parse(due),status=GoalStatus.valueOf(status),modified=now))
            } catch(e:Exception) {error=e.message}
        }
    }
}
