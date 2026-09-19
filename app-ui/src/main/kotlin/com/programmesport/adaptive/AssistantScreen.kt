package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import java.util.UUID
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
fun AssistantScreen(vm:AppModel,state:Snapshot,dismiss:()->Unit, navigate:(AssistantNavigation)->Unit = {}) {
    val scope = rememberCoroutineScope()
    val conversation by vm.assistantConversation.collectAsState()
    var history by remember { mutableStateOf<List<AssistantTurn>>(emptyList()) }
    LaunchedEffect(conversation) { history=vm.repo.conversation(conversation) }
    var reply by remember { mutableStateOf<AssistantReply?>(null) }
    var analysing by remember { mutableStateOf(false) }
    val rawCount by vm.rawActivityCount.collectAsState()
    val downloaded by vm.localAssistant.downloadBytes.collectAsState()
    var installed by remember { mutableStateOf(vm.localAssistant.installed()) }
    val importModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri != null) scope.launch {
            analysing = true
            try { vm.localAssistant.importModel(uri); installed = vm.localAssistant.installed() }
            catch(e: kotlinx.coroutines.CancellationException) { throw e }
            catch(_: Exception) { vm.message.value = "Modèle non installé : vérifiez le fichier et l’espace libre." }
            finally { analysing = false }
        }
    }
    var text by rememberSaveable {mutableStateOf("")}
    var completing by remember {mutableStateOf<Activity?>(null)}
    var proposal by remember {mutableStateOf<AssistantProposal?>(null)}
    Page("Assistant sportif","Une voie d’entrée vers les mêmes données canoniques ; aucune activité prévue n’est comptée comme réalisée.") {
        Secondary("Retour",dismiss)
        Secondary("Nouvelle conversation") {if(!analysing) {vm.newAssistantConversation();reply=null;proposal=null;text=""}}
        Panel("Discussion et déclaration") {
            Field("Que souhaitez-vous signaler ?",text,{text=it},"Mesure, douleur, activité réalisée ou prévue…")
            WideButton("Analyser avant d’enregistrer") {
                if(!analysing) scope.launch {
                    analysing = true
                    try {
                        reply = interpretAssistant(vm.repo,state,vm.pack,if(installed) vm.localAssistant else null,text,conversation)
                        history=vm.repo.conversation(conversation)
                        proposal = reply!!.interpretation.proposal.takeIf { it.intents.isNotEmpty() || it.issues.isNotEmpty() }
                        reply!!.interpretation.directNavigation()?.let(navigate)
                    } catch(e: kotlinx.coroutines.CancellationException) { throw e }
                    catch(_: Exception) { vm.message.value = "Analyse indisponible : votre texte est conservé." }
                    finally { analysing = false }
                }
            }
        }
        if(analysing) { LinearProgressIndicator(Modifier.fillMaxWidth()); Empty("Traitement local…") }
        reply?.let { result ->
            Panel("Réponse") {
                Empty(result.receipt)
                result.interpretation.questions.forEach { Empty(it) }
                result.interpretation.navigation.forEach { destination ->
                    val title = when(destination.kind) {
                        "program" -> state.goalPrograms.find {it.id==destination.id}?.title ?: "Programme"
                        "goal" -> state.goals.find {it.id==destination.id}?.name ?: "Objectif"
                        else -> destination.kind
                    }
                    Secondary("Ouvrir · $title") { navigate(destination) }
                }
                result.analysis?.let { report ->
                    report.notices.forEach { Empty(it) }
                    report.relationships.take(8).forEach { Empty(it) }
                    report.sessions.take(3).forEach { session -> Empty("${session.plan.name} · ${session.estimatedMinutes} min · ${session.reasons.joinToString(" ; ")}") }
                    Secondary("Voir les séances complètes") { navigate(AssistantNavigation("coach")) }
                }
            }
            result.insights.forEach { insight -> Panel(insight.title) {
                insight.lines.forEach {Empty(it)}
                if(state.settings.interfaceLevel=="expert" && insight.evidence.isNotEmpty())
                    Empty("Références canoniques : ${insight.evidence.joinToString(", ")}")
            } }
            result.knowledge.forEach { hit -> Panel(hit.document.title) {
                Text(hit.document.text)
                hit.references.forEach { source -> Empty("${source.source} · ${source.evidence} · revue ${source.reviewed}\n${source.limits}") }
            } }
            if(result.evidence.isNotEmpty()) Panel("Mémoire retrouvée") {
                result.evidence.forEach { entry ->
                    Text(memoryLabel(entry),style=MaterialTheme.typography.bodyMedium)
                    Empty("${date(entry.at)} · source : journal local · référence ${entry.entity.take(12)}")
                }
            }
        }
        if(history.isNotEmpty()) Panel("Conversation conservée") {
            history.takeLast(12).forEach { turn ->
                Text(turn.userText,style=MaterialTheme.typography.bodyMedium)
                Empty("${date(turn.at)} · ${turn.answer}")
            }
        }
        Panel("Compréhension locale") {
            Empty(if(installed) "Modèle local installé. Les propositions sont vérifiées avant toute action." else "Mode de secours structuré. Installez le modèle local pour la compréhension libre.")
            if(!installed && !analysing) WideButton("Télécharger le modèle local · 3,66 Go") {
                scope.launch {
                    analysing=true
                    try {vm.localAssistant.downloadModel();installed=vm.localAssistant.installed()}
                    catch(e:kotlinx.coroutines.CancellationException) {throw e}
                    catch(_:Exception) {vm.message.value="Téléchargement interrompu. Vous pouvez reprendre ou installer le fichier localement."}
                    finally {analysing=false}
                }
            }
            if(!installed && downloaded>0) Empty("${number(downloaded/1_000_000.0)} Mo reçus · téléchargement reprenable")
            if(!installed && !analysing) Secondary("Installer un fichier de modèle vérifié") { importModel.launch(arrayOf("application/octet-stream","*/*")) }
            if(!installed) Empty("Gemma 4 E4B · 3,66 Go · fichier .litertlm du catalogue. Empreinte vérifiée avant installation. Aucun échange de données personnelles.")
        }
        CloudBudgetPanel(vm)
        Panel("Repères") {
            Empty("Import automatique · formulaire manuel · mode séance · Assistant : quatre entrées, un seul journal.")
            Empty("L’analyse de base fonctionne hors ligne. Les informations ambiguës restent à confirmer ou à préciser.")
            Empty("Activités canoniques : ${state.activities.size} · observations brutes conservées : ${rawCount}")
        }
        val conflicts=state.activities.filter {it.reviewState==ReviewState.TO_REVIEW}
        if(conflicts.isNotEmpty()) Panel("Conflits à arbitrer") {
            Empty("Les valeurs ne sont jamais moyennées. Choisissez la mesure à conserver ; les observations brutes et leurs provenances restent enregistrées.")
            conflicts.forEach {activity ->
                Text("${if(activity.sport=="run") "Course" else activity.sport} · ${date(activity.at)}",style=MaterialTheme.typography.titleSmall)
                for((field,values) in activity.conflicts) {
                    Empty(if(field=="distanceM") "Distances incompatibles" else "Durées incompatibles")
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        values.forEach {value ->
                            OutlinedButton({vm.saveActivity(ActivityFusion.resolveConflict(activity,field,value,System.currentTimeMillis()))},Modifier.weight(1f)) {
                                Text(if(field=="distanceM") "${number(value/1000)} km" else "${number(value/60)} min")
                            }
                        }
                    }
                }
            }
        }
        val planned=state.activities.filter {it.state==ActivityState.PLANNED}.sortedBy {it.at}
        if(planned.isNotEmpty()) Panel("Activités prévues") {
            planned.forEach {activity ->
                Text("${if(activity.sport=="run") "Course" else "Musculation"} · ${date(activity.at)}",style=MaterialTheme.typography.titleSmall)
                Empty("Aucun volume, crédit, fatigue ou progression tant que la réalisation n’est pas confirmée.")
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({vm.saveActivity(activity.copy(state=ActivityState.CANCELLED))},Modifier.weight(1f)){Text("Annuler")}
                    Button({completing=activity.copy(state=ActivityState.COMPLETED,at=System.currentTimeMillis())},Modifier.weight(1f)){Text("Réalisée")}
                }
            }
        }
    }
    completing?.let {activity ->
        ActivityForm(activity,state.activities,{completing=null}) {confirmed ->
            vm.saveActivity(confirmed) {completing=null}
        }
    }
    proposal?.let {p -> AssistantReviewDialog(p,state.goals,{proposal=null}) {
        vm.confirmAssistant(p,reply?.turn?.id) {
            text="";proposal=null
            val confirmedReply=reply
            if(confirmedReply!=null) scope.launch {
                analysing=true
                reply=confirmedReply.copy(receipt="Déclarations confirmées et enregistrées dans le journal local.")
                try { reply=completeAssistantReply(vm.repo,vm.pack,confirmedReply);history=vm.repo.conversation(conversation) }
                catch(e:kotlinx.coroutines.CancellationException) {throw e}
                catch(_:Exception) {vm.message.value="Déclarations enregistrées. Le résumé n’a pas pu être actualisé."}
                finally {analysing=false}
            }
        }
    }}
}

@Composable
private fun AssistantReviewDialog(proposal:AssistantProposal,goals:List<Goal>,dismiss:()->Unit,confirm:()->Unit) {
    FormDialog("J’ai compris",dismiss) {
        proposal.intents.forEach {intent ->
            Text("• ${intentLabel(intent,goals)}",style=MaterialTheme.typography.bodyMedium)
        }
        proposal.issues.forEach {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
        if(proposal.intents.isEmpty()) Empty("Rien ne sera enregistré. Utilisez un formulaire ou reformulez sans perdre le texte actuel.")
        else {
            Empty("La provenance restera « déclaré via assistant ». Vous pourrez corriger les données depuis leurs écrans habituels.")
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(dismiss,Modifier.weight(1f)) {Text("Modifier")}
                Button(confirm,Modifier.weight(1f),enabled=proposal.issues.isEmpty()) {Text("Tout enregistrer")}
            }
        }
    }
}

private fun intentLabel(intent:AssistantIntent,goals:List<Goal>):String=when(intent) {
    is AssistantIntent.GoalIdUpdate -> "Objectif ${goals.find {it.id==intent.id}?.name ?: intent.id} · ${goalLabel(intent.status)}"
    is AssistantIntent.Measurement -> "${intent.metric} : ${number(intent.value)} ${intent.unit}"
    is AssistantIntent.PainReport -> "Douleur déclarée : ${intent.zone} ${intent.side} · sans diagnostic"
    is AssistantIntent.PlannedActivity -> "${if(intent.sport=="run") "Course" else "Musculation"} prévue${intent.at?.let {" · ${date(it)}"} ?: ""}${if(intent.light) " · légère" else ""}"
    is AssistantIntent.CompletedActivity -> "${if(intent.sport=="run") "Course" else intent.sport} réalisée${intent.distanceM?.let {" · ${number(it/1000)} km"} ?: ""}${intent.rpe?.let {" · RPE ${number(it)}"} ?: ""}"
    is AssistantIntent.FreeGoal -> "Nouvel objectif libre : ${intent.name}${intent.target?.let { " · ${number(it)} ${intent.unit}" } ?: " · sans cible chiffrée"}"
    is AssistantIntent.GoalStatement -> "Nouvel objectif proposé : ${intent.text}"
    is AssistantIntent.GoalUpdate -> "Modifier l’objectif « ${intent.query} »"+
        (intent.status?.let {" · ${goalLabel(it)}"} ?: "")+
        (intent.priority?.let {" · priorité ${ProgrammingPriority.from(it).label}"} ?: "")
}

@Composable
private fun CloudBudgetPanel(vm:AppModel) {
    val scope=rememberCoroutineScope()
    var budget by remember {mutableStateOf<CloudBudgetState?>(null)}
    var unavailable by remember {mutableStateOf(false)}
    var custom by rememberSaveable {mutableStateOf("")}
    LaunchedEffect(vm) {
        try {budget=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {vm.cloudBudget.snapshot()}}
        catch(e:kotlinx.coroutines.CancellationException) {throw e}
        catch(_:Exception) {unavailable=true}
    }
    Panel("Cloud IA facultatif") {
        Empty("Désactivé. La synchronisation santé n’active jamais le cloud IA. Aucun fournisseur payant n’est configuré.")
        if(unavailable) Empty("Le registre de budget ne peut pas être lu : tout accès payant reste bloqué.")
        budget?.let { state ->
            Empty("Plafond mensuel : ${number(state.ceilingMicros/1_000_000.0)} € · consommé : ${number(state.spentMicros/1_000_000.0)} €")
            if(state.reservations.isNotEmpty()) Empty("${state.reservations.size} requête(s) sans coût final confirmé : leur plafond reste réservé.")
            fun change(micros:Long) {scope.launch {
                try {
                    budget=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {vm.cloudBudget.setCeiling(micros);vm.cloudBudget.snapshot()}
                } catch(e:kotlinx.coroutines.CancellationException) {throw e}
                catch(_:Exception) {unavailable=true;budget=null}
            }}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf(0L,5L,10L).forEach { euros -> OutlinedButton({change(euros*1_000_000)}) {Text("$euros €")} }
            }
            Field("Plafond personnalisé en euros",custom,{custom=it})
            Secondary("Enregistrer le plafond") {
                val amount=custom.replace(',','.').toBigDecimalOrNull()
                val micros=runCatching {amount?.multiply(java.math.BigDecimal(1_000_000))?.longValueExact()}.getOrNull()
                if(micros!=null && micros in 0..10_000_000_000L) change(micros)
                else vm.message.value="Indiquez un plafond valide de 0 à 10 000 €."
            }
            Empty("Ce réglage n’active aucun envoi. Une future requête payante devra afficher son coût maximal et ses données, puis obtenir une autorisation distincte.")
        }
    }
}
