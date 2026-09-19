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
fun AssistantScreen(
    vm: AppModel,
    state: Snapshot,
    dismiss: () -> Unit,
    initialPrompt: String = "",
    navigate: (AssistantNavigation) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val conversation by vm.assistantConversation.collectAsState()
    var history by remember { mutableStateOf<List<AssistantTurn>>(emptyList()) }
    var historyOffset by remember(conversation) {mutableIntStateOf(0)}
    var showConversations by rememberSaveable {mutableStateOf(false)}
    var threadsOffset by rememberSaveable {mutableIntStateOf(0)}
    var threads by remember {mutableStateOf<List<ConversationSummary>>(emptyList())}
    LaunchedEffect(conversation,historyOffset) { history=vm.repo.conversation(conversation,13,historyOffset) }
    LaunchedEffect(showConversations,threadsOffset,conversation) {
        if(showConversations) threads=vm.repo.conversations(threadsOffset)
    }
    var reply by remember { mutableStateOf<AssistantReply?>(null) }
    var cloudOptions by rememberSaveable {mutableStateOf(false)}
    var analysing by remember { mutableStateOf(false) }
    var processingLabel by remember {mutableStateOf("Compréhension locale…")}
    val rawCount by vm.rawActivityCount.collectAsState()
    val downloaded by vm.localAssistant.downloadBytes.collectAsState()
    var installed by remember { mutableStateOf(vm.localAssistant.installed()) }
    val importModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri != null) scope.launch {
            analysing = true;processingLabel="Vérification du fichier de modèle…"
            try { vm.localAssistant.importModel(uri); installed = vm.localAssistant.installed() }
            catch(e: kotlinx.coroutines.CancellationException) { throw e }
            catch(_: Exception) { vm.message.value = "Modèle non installé : vérifiez le fichier et l’espace libre." }
            finally { analysing = false;installed=vm.localAssistant.installed() }
        }
    }
    var text by rememberSaveable {mutableStateOf(initialPrompt)}
    LaunchedEffect(initialPrompt) {
        if (initialPrompt.isNotBlank() && text.isBlank()) {
            text = initialPrompt
        }
    }
    var completing by remember {mutableStateOf<Activity?>(null)}
    var proposal by remember {mutableStateOf<AssistantProposal?>(null)}
    Page("Assistant","Décrivez votre besoin, retrouvez vos informations et préparez vos prochaines séances.") {
        Secondary("Retour",dismiss)
        Secondary("Nouvelle conversation") {if(!analysing) {vm.newAssistantConversation();reply=null;proposal=null;text=""}}
        Secondary("Conversations précédentes") {if(!analysing) {threadsOffset=0;showConversations=!showConversations}}
        if(showConversations) Panel("Conversations conservées sur cet appareil") {
            if(threads.isEmpty()) Empty("Aucune conversation sur cette page.")
            threads.take(10).forEach {thread ->
                Text("${date(thread.updatedAt)} · ${thread.turnCount} échange(s)")
                Empty(thread.excerpt)
                Secondary(if(thread.id==conversation) "Conversation actuelle" else "Reprendre cette conversation") {
                    if(!analysing) {vm.openAssistantConversation(thread.id);reply=null;proposal=null;text="";showConversations=false}
                }
            }
            if(threadsOffset>0) Secondary("Conversations plus récentes") {threadsOffset=(threadsOffset-10).coerceAtLeast(0)}
            if(threads.size>10) Secondary("Conversations plus anciennes") {threadsOffset+=10}
        }
        ModelManagerCard(
            vm = vm,
            installed = installed,
            analysing = analysing,
            onInstallChange = { installed = it },
            onImportRequest = { importModel.launch(arrayOf("application/octet-stream", "*/*")) }
        )
        Panel("Votre demande") {
            Field(
                "Que souhaitez-vous faire ?",
                text,
                { text = it.take(4000) },
                "Poser une question, ouvrir un programme, déclarer plusieurs faits…",
                singleLine = false,
                maxLines = 5,
            )
            WideButton("Comprendre ma demande", text.isNotBlank() && !analysing) {
                if(!analysing) scope.launch {
                    analysing = true; processingLabel = "Compréhension locale…"
                    try {
                        reply = interpretAssistant(vm.repo, state, vm.pack, if(installed) vm.localAssistant else null, text, conversation)
                        historyOffset = 0; history = vm.repo.conversation(conversation, 13)
                        proposal = reply!!.interpretation.proposal.takeIf { it.intents.isNotEmpty() }
                        reply!!.interpretation.directNavigation()?.let(navigate)
                    } catch(e: kotlinx.coroutines.CancellationException) { throw e }
                    catch(_: Throwable) { vm.message.value = "Analyse indisponible : votre texte est conservé." }
                    finally { analysing = false; installed = vm.localAssistant.installed() }
                }
            }
        }
        if(analysing) { LinearProgressIndicator(Modifier.fillMaxWidth()); Empty(processingLabel) }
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
            result.insights.forEach { insight -> key(insight.specialist) {
                AssistantInsightPanel(insight,state.settings.interfaceLevel)
            } }
            result.knowledge.forEach { hit -> Panel(hit.document.title) {
                Text(hit.document.text)
                hit.references.forEach { source -> Empty("${source.source} · ${source.evidence} · revue ${source.reviewed}\n${source.limits}") }
            } }
            result.interpretation.retrieval.forEachIndexed {index,query -> key(result.turn.id,index) {
                AssistantMemoryPanel(vm.repo,query)
            } }

        }
        if(history.isNotEmpty()) Panel("Conversation conservée") {
            history.takeLast(12).forEach { turn ->
                Text(turn.userText,style=MaterialTheme.typography.bodyMedium)
                Empty("${date(turn.at)} · ${turn.answer}")
            }
            if(historyOffset>0) Secondary("Échanges plus récents") {historyOffset=(historyOffset-12).coerceAtLeast(0)}
            if(history.size>12) Secondary("Échanges plus anciens") {historyOffset+=12}
        }
        Secondary(if(cloudOptions) "Masquer les options cloud" else "Cloud désactivé · options et plafond") {cloudOptions=!cloudOptions}
        if(cloudOptions) CloudBudgetPanel(vm)
        Panel("Repères") {
            Empty("Vos déclarations rejoignent le même journal que les formulaires et les imports, après votre confirmation.")
            Empty("L’analyse de base fonctionne hors ligne. Les informations ambiguës restent à confirmer ou à préciser.")
            if(state.settings.interfaceLevel=="expert") Empty("Activités enregistrées : ${state.activities.size} · observations sources conservées : ${rawCount}")
        }
        val conflicts=state.activities.filter {it.reviewState==ReviewState.TO_REVIEW}
        if(conflicts.isNotEmpty()) Panel("Conflits à arbitrer") {
            Empty("Les valeurs ne sont jamais moyennées. Choisissez la mesure à conserver ; les observations brutes et leurs provenances restent enregistrées.")
            conflicts.forEach {activity ->
                Text("${assistantSportLabel(activity.sport)} · ${date(activity.at)}",style=MaterialTheme.typography.titleSmall)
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
                Text("${assistantSportLabel(activity.sport)} · ${date(activity.at)}",style=MaterialTheme.typography.titleSmall)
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
    proposal?.let {p -> AssistantReviewDialog(p,state.goals,{proposal=null}) {reviewed ->
        vm.confirmAssistant(reviewed,reply?.turn?.id) {
            text="";proposal=null
            val confirmedReply=reply
            if(confirmedReply!=null) scope.launch {
                analysing=true;processingLabel="Recalcul local après confirmation…"
                reply=confirmedReply.copy(receipt="Déclarations confirmées et enregistrées dans le journal local.")
                try { reply=completeAssistantReply(vm.repo,vm.pack,confirmedReply);historyOffset=0;history=vm.repo.conversation(conversation,13) }
                catch(e:kotlinx.coroutines.CancellationException) {throw e}
                catch(_:Exception) {vm.message.value="Déclarations enregistrées. Le résumé n’a pas pu être actualisé."}
                finally {analysing=false}
            }
        }
    }}
}

@Composable
internal fun AssistantReviewDialog(proposal:AssistantProposal,goals:List<Goal>,dismiss:()->Unit,confirm:(AssistantProposal)->Unit) {
    var reviewed by remember(proposal) {mutableStateOf(proposal)}
    FormDialog("J’ai compris",dismiss) {
        reviewed.intents.forEachIndexed {index,intent ->
            Text("• ${intentLabel(intent,goals)}",style=MaterialTheme.typography.bodyMedium)
            if(intent is AssistantIntent.PainReport) {
                FilterChip(intent.redFlag,{
                    reviewed=reviewed.copy(intents=reviewed.intents.mapIndexed {i,value ->
                        if(i==index) intent.copy(redFlag=!intent.redFlag) else value
                    })
                },label={Text("Signal d’alerte pour cette douleur : thorax, malaise, signe neurologique ou douleur brutale sévère")})
                if(intent.redFlag) Empty("Interrompez l’effort et demandez une évaluation médicale. En urgence en France : 15 ou 112.")
            }
        }
        proposal.issues.forEach {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
        if(proposal.intents.isEmpty()) Empty("Rien ne sera enregistré. Utilisez un formulaire ou reformulez sans perdre le texte actuel.")
        else {
            Empty("La provenance restera « déclaré via assistant ». Vous pourrez corriger les données depuis leurs écrans habituels.")
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(dismiss,Modifier.weight(1f)) {Text("Modifier")}
                Button({confirm(reviewed)},Modifier.weight(1f),enabled=proposal.issues.isEmpty()) {Text("Tout enregistrer")}
            }
        }
    }
}

private fun intentLabel(intent:AssistantIntent,goals:List<Goal>):String=when(intent) {
    is AssistantIntent.ProgramCreate -> "Créer le programme « ${intent.title} »"+
        (intent.description?.let {" · $it"} ?: "")+
        " · Nouveaux objectifs sans cible chiffrée : ${intent.newGoals.joinToString().ifEmpty {"aucun"}}"+
        " · Rattacher : ${intent.existingGoals.joinToString {it.name}.ifEmpty {"aucun"}}"
    is AssistantIntent.ProgramIdUpdate -> "Programme ${intent.expected.title} · mise en pause (historique et objectifs conservés)"
    is AssistantIntent.GoalIdUpdate -> "Objectif ${goals.find {it.id==intent.id}?.name ?: intent.id} · ${goalLabel(intent.status)}"
    is AssistantIntent.Measurement -> "${intent.metric} : ${number(intent.value)} ${intent.unit} · ${intent.at?.let(::date) ?: "maintenant"}"
    is AssistantIntent.PainReport -> "Douleur déclarée : ${intent.zone} ${intent.side} · ${intent.intensity?.let {"$it/10"} ?: "intensité inconnue"} · ${intent.at?.let(::date) ?: "maintenant"} · sans diagnostic"
    is AssistantIntent.PlannedActivity -> "${assistantSportLabel(intent.sport)} prévue${intent.at?.let {" · ${date(it)}"} ?: ""}${if(intent.light) " · légère" else ""}"
    is AssistantIntent.CompletedActivity -> "${assistantSportLabel(intent.sport)} réalisée · ${intent.at?.let(::date) ?: "maintenant"}${if(intent.dateOnly) " · heure inconnue" else ""}${intent.distanceM?.let {" · ${number(it/1000)} km"} ?: " · distance inconnue"}${intent.rpe?.let {" · RPE ${number(it)}"} ?: " · RPE inconnu"}"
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
    var cloudActive by rememberSaveable {mutableStateOf(false)}
    var selectedProvider by rememberSaveable {mutableStateOf("none")}
    LaunchedEffect(vm) {
        try {budget=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {vm.cloudBudget.snapshot()}}
        catch(e:kotlinx.coroutines.CancellationException) {throw e}
        catch(_:Exception) {unavailable=true}
    }
    Panel("Relais Cloud IA facultatif") {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (cloudActive) "Relais Cloud actif" else "Relais Cloud inactif",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
                Text(
                    if (cloudActive) "Traitement distant avec contrôle budgétaire" else "Inférence 100% locale sur cet appareil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                color = if (cloudActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    if (cloudActive) "Actif" else "100% Local",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cloudActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        WideButton(if (cloudActive) "Désactiver le relais Cloud IA" else "Activer le relais Cloud IA") {
            cloudActive = !cloudActive
            if (!cloudActive) selectedProvider = "none"
        }

        if (cloudActive) {
            Text("Fournisseur d'IA distant :", style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("gemini" to "Google Gemini", "openai" to "OpenAI").forEach { (id, label) ->
                    val selected = selectedProvider == id
                    OutlinedButton(
                        onClick = { selectedProvider = id },
                        modifier = Modifier.weight(1f),
                        colors = if (selected) androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ) else androidx.compose.material3.ButtonDefaults.outlinedButtonColors()
                    ) {
                        Text(label, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Empty("Consentement requis : aucune donnée de santé ni historique n'est transmise sans validation explicite préalable pour chaque requête. Aucune clé API n'est partagée.")
        } else {
            Empty("Désactivé. Vos données et requêtes ne quittent jamais votre téléphone. La synchronisation santé n'active jamais le cloud.")
        }

        if(unavailable) Empty("Le registre de budget ne peut pas être lu : tout accès distant reste bloqué.")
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
        }
    }
}

@Composable
private fun AssistantInsightPanel(insight:AssistantInsight,level:String) {
    var expanded by rememberSaveable {mutableStateOf(false)}
    val limit=if(insight.specialist==AssistantSpecialist.HEALTH || level=="expert" || expanded) Int.MAX_VALUE else if(level=="simple") 3 else 6
    Panel(insight.title) {
        insight.lines.take(limit).forEach {Empty(it)}
        if(insight.lines.size>limit) Secondary("Afficher toute l’analyse · ${insight.lines.size} éléments") {expanded=true}
        if(expanded && level!="expert") Secondary("Réduire l’analyse") {expanded=false}
        if(level=="expert" && insight.evidence.isNotEmpty()) Empty("Références canoniques : ${insight.evidence.joinToString(", ")}")
    }
}

private fun assistantSportLabel(sport:String):String=when(sport) {
    "run" -> "Course"
    "bike" -> "Vélo"
    "swim" -> "Natation"
    "walk" -> "Marche"
    "strength" -> "Musculation"
    "mobility" -> "Mobilité"
    "other" -> "Autre sport"
    else -> sport
}

@Composable
internal fun AssistantMemoryPanel(repo:Repository,query:MemoryQuery) {
    var offset by rememberSaveable(query) {mutableIntStateOf(0)}
    var entries by remember(query) {mutableStateOf<List<Entry>>(emptyList())}
    var loading by remember(query) {mutableStateOf(true)}
    var failed by remember(query) {mutableStateOf(false)}
    var retry by remember {mutableIntStateOf(0)}
    LaunchedEffect(query,offset,retry) {
        loading=true;failed=false
        try {entries=repo.retrieveMemory(query.copy(limit=21,offset=offset))}
        catch(e:kotlinx.coroutines.CancellationException) {throw e}
        catch(_:Exception) {failed=true;entries=emptyList()}
        finally {loading=false}
    }
    Panel("Mémoire retrouvée") {
        Empty(query.text.ifBlank {"Tous les faits correspondant aux filtres"})
        query.distanceM?.let {Empty("Distance recherchée : environ ${number(it/1000)} km (±5 %).")}
        if(query.from > -62135596800000L) Empty("Depuis le ${date(query.from)}")
        if(query.until < 253402300799999L) Empty("Jusqu’au ${date(query.until)}")
        when {
            loading -> Empty("Lecture du journal local…")
            failed -> {Empty("Lecture indisponible ; aucune donnée modifiée.");Secondary("Réessayer la recherche") {retry++}}
            else -> {
                if(entries.isEmpty()) Empty("Aucun fait correspondant sur cette page.")
                entries.take(20).forEach {entry ->
                    Text(memoryLabel(entry),style=MaterialTheme.typography.bodyMedium)
                    Empty("${date(entry.at)} · source : journal local · référence ${entry.entity.take(12)}")
                }
                if(offset>0) Secondary("Faits plus récents") {offset=(offset-20).coerceAtLeast(0)}
                if(entries.size>20) Secondary("Faits plus anciens") {offset+=20}
                Empty("Page ${offset/20+1} · les faits plus anciens restent conservés.")
            }
        }
    }
}

@Composable
fun ModelManagerCard(
    vm: AppModel,
    installed: Boolean,
    analysing: Boolean,
    onInstallChange: (Boolean) -> Unit,
    onImportRequest: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val downloaded by vm.localAssistant.downloadBytes.collectAsState()
    val downloadStage by vm.localAssistant.downloadStage.collectAsState()
    val availableSpace = remember(installed) { vm.localAssistant.availableBytes() }
    val requiredSpace = remember { vm.localAssistant.requiredBytes() }
    val hasEnoughSpace = availableSpace > (requiredSpace - downloaded + 256L * 1024 * 1024)
    var isDownloading by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    Panel("Moteur IA Local & Intégrité") {
        if (installed) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Gemma 4 E4B installé", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text("Taille : 3,66 Go · Empreinte vérifiée", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        "SHA-256 Vérifié",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Empty("Inférence 100 % sur l'appareil. Vos messages et journaux ne quittent jamais ce téléphone.")
            Secondary("Supprimer le modèle local (libérer 3,66 Go)") {
                if (vm.localAssistant.deleteModel()) {
                    onInstallChange(false)
                    vm.message.value = "Modèle supprimé : 3,66 Go libérés."
                }
            }
        } else {
            val availableGb = availableSpace / (1024.0 * 1024.0 * 1024.0)
            val requiredGb = requiredSpace / (1024.0 * 1024.0 * 1024.0)
            val percent = if (requiredSpace > 0) ((downloaded * 100) / requiredSpace).toInt().coerceIn(0, 100) else 0

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Stockage requis : ${number(requiredGb)} Go", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Disponible : ${number(availableGb)} Go",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasEnoughSpace) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }

            if (!hasEnoughSpace) {
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        "Espace insuffisant pour installer le modèle. Veuillez libérer au moins ${(requiredGb - availableGb + 0.3).coerceAtLeast(0.1).let { number(it) }} Go.",
                        modifier = Modifier.padding(8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (isDownloading || downloaded > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (downloadStage == "verifying") "Vérification cryptographique SHA-256…"
                            else "Téléchargement : $percent %",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                        )
                        Text(
                            "${number(downloaded / 1_000_000.0)} Mo / ${number(requiredSpace / 1_000_000.0)} Mo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (downloadStage == "verifying") {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = { percent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isDownloading) {
                        Button(
                            onClick = {
                                downloadJob?.cancel()
                                isDownloading = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Suspendre")
                        }
                    } else {
                        Button(
                            onClick = {
                                if (hasEnoughSpace) {
                                    isDownloading = true
                                    downloadJob = scope.launch {
                                        try {
                                            vm.localAssistant.downloadModel()
                                            onInstallChange(vm.localAssistant.installed())
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            throw e
                                        } catch (_: Exception) {
                                            vm.message.value = "Téléchargement interrompu. Vous pouvez reprendre à tout moment."
                                        } finally {
                                            isDownloading = false
                                            onInstallChange(vm.localAssistant.installed())
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = hasEnoughSpace
                        ) {
                            Text(if (downloaded > 0) "Reprendre le téléchargement" else "Démarrer le téléchargement")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            downloadJob?.cancel()
                            isDownloading = false
                            vm.localAssistant.deleteModel()
                            onInstallChange(false)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Annuler & Effacer")
                    }
                }
            } else {
                WideButton(
                    text = "Télécharger Gemma 4 E4B (3,66 Go)",
                    enabled = hasEnoughSpace && !analysing
                ) {
                    isDownloading = true
                    downloadJob = scope.launch {
                        try {
                            vm.localAssistant.downloadModel()
                            onInstallChange(vm.localAssistant.installed())
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            vm.message.value = "Téléchargement interrompu. Vous pouvez reprendre à tout moment."
                        } finally {
                            isDownloading = false
                            onInstallChange(vm.localAssistant.installed())
                        }
                    }
                }
            }

            Secondary("Importer un fichier .litertlm vérifié") {
                onImportRequest()
            }
            Empty("Empreinte SHA-256 officielle vérifiée : 0b2a8980ce... Aucun compte requis.")
        }
    }
}

