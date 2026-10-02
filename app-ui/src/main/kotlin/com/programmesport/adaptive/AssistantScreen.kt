@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.util.UUID
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.programmesport.*

/** One rendered row of the conversation thread. Historical turns only carry their plain
 *  text receipt (AssistantTurn.answer); the richer structured content (navigation, analysis,
 *  insights, knowledge, memory panels) is only available for the turn just produced this
 *  session, carried alongside as [rich]. */
private sealed interface ChatItem {
    data class UserMessage(val key: String, val text: String, val at: Long) : ChatItem
    data class AssistantMessage(
        val key: String, val text: String, val at: Long, val confirmed: Boolean,
        val receipt: String, val report: AssistantEngineReport, val rich: AssistantReply?,
    ) : ChatItem
}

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
    var historyOffset by remember(conversation) { mutableIntStateOf(0) }
    var moreOlderAvailable by remember(conversation) { mutableStateOf(false) }
    var showConversations by rememberSaveable { mutableStateOf(false) }
    var showTools by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(conversation, historyOffset) {
        val page = vm.repo.conversation(conversation, 20, historyOffset)
        history = if (historyOffset == 0) page else page + history
        moreOlderAvailable = page.size >= 20
    }
    var reply by remember { mutableStateOf<AssistantReply?>(null) }
    var cloudOptions by rememberSaveable { mutableStateOf(false) }
    var analysing by remember { mutableStateOf(false) }
    var processingLabel by remember { mutableStateOf("Compréhension locale…") }
    var pendingUserText by remember { mutableStateOf<String?>(null) }
    var failedText by remember { mutableStateOf<String?>(null) }
    var generationJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val rawCount by vm.rawActivityCount.collectAsState()
    // L'état du modèle est désormais une donnée vivante de l'application, pas un instantané
    // pris à l'ouverture de l'écran : une installation qui se termine pendant qu'on discute
    // doit rendre l'Assistant conversant au message suivant, sans qu'il faille sortir et
    // revenir. C'est le pendant du téléchargement qui a quitté la composition.
    val modelStage by vm.localAssistant.downloadStage.collectAsState()
    var installed by remember { mutableStateOf(vm.localAssistant.installed()) }
    LaunchedEffect(modelStage) { installed = vm.localAssistant.installed() }
    val importModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            analysing = true; processingLabel = "Vérification du fichier de modèle…"
            try { vm.localAssistant.importModel(uri); installed = vm.localAssistant.installed() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { vm.message.value = "Modèle non installé : vérifiez le fichier et l’espace libre." }
            finally { analysing = false; installed = vm.localAssistant.installed() }
        }
    }
    var text by rememberSaveable { mutableStateOf(initialPrompt) }
    LaunchedEffect(initialPrompt) {
        if (initialPrompt.isNotBlank() && text.isBlank()) text = initialPrompt
    }
    var completing by remember { mutableStateOf<Activity?>(null) }
    var proposal by remember { mutableStateOf<AssistantProposal?>(null) }
    // When the user asked for a training plan, confirming the goal should land on that plan
    // rather than leaving them to find it — point 6 of the Galaxy recette: the whole path
    // demande -> compréhension -> confirmation -> objectif -> feuille de route must connect.
    var awaitingRoadmapFor by remember { mutableStateOf<RunningGoalRequest?>(null) }
    LaunchedEffect(awaitingRoadmapFor, state.goals) {
        val pending = awaitingRoadmapFor ?: return@LaunchedEffect
        val created = state.goals.lastOrNull { goal ->
            goal.unit == "s" && goal.target == pending.targetSeconds && Coach.active(goal)
        }
        if (created != null) {
            awaitingRoadmapFor = null
            navigate(AssistantNavigation("goal", created.id))
        }
    }

    fun send(prompt: String) {
        if (prompt.isBlank() || analysing) return
        failedText = null
        pendingUserText = prompt
        analysing = true; processingLabel = "Compréhension locale…"
        generationJob = scope.launch {
            try {
                // Read at each turn rather than captured once: changing the memory profile in
                // Settings takes effect on the next reply, not at the next launch.
                vm.localAssistant.budget = InferenceBudgets.byId(state.settings.inferenceBudgetId)
                val result = interpretAssistant(vm.repo, state, vm.pack, if (installed) vm.localAssistant else null, prompt, conversation)
                reply = result
                pendingUserText = null
                historyOffset = 0
                history = vm.repo.conversation(conversation, 20)
                proposal = result.interpretation.proposal.takeIf { it.intents.isNotEmpty() }
                result.interpretation.directNavigation()?.let(navigate)
            } catch (e: kotlinx.coroutines.CancellationException) {
                pendingUserText = null
            } catch (_: Throwable) {
                failedText = prompt
                pendingUserText = null
                vm.message.value = "Analyse indisponible : votre texte est conservé."
            } finally {
                analysing = false
                installed = vm.localAssistant.installed()
            }
        }
    }

    val items = remember(history, reply) {
        buildList<ChatItem> {
            history.forEach { turn ->
                add(ChatItem.UserMessage("u-${turn.id}", turn.userText, turn.at))
                add(ChatItem.AssistantMessage("a-${turn.id}", turn.answer, turn.at, turn.confirmed,
                    turn.receipt, turn.engineReport, reply?.takeIf { it.turn.id == turn.id }))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        AssistantTopBar(
            dismiss = dismiss,
            onNewConversation = { if (!analysing) { vm.newAssistantConversation(); reply = null; proposal = null; text = ""; failedText = null } },
            onOpenConversations = { if (!analysing) showConversations = true },
            onToggleTools = { showTools = !showTools },
        )
        // Ce que voit quelqu'un dont l'Assistant ne parle pas, sans avoir à chercher.
        if (!installed || !state.settings.localAssistantEnabled)
            LocalModelStatusBanner(vm, state.settings) { showTools = true }
        if (showTools) {
            // Ce panneau n'avait NI poids NI défilement, dans un `Column(fillMaxSize)` partagé
            // avec un fil de conversation pondéré. Son contenu — cinq candidats, leurs détails,
            // la surface d'erreur, les boutons — dépasse l'écran d'un téléphone, et tout ce qui
            // dépassait était définitivement hors d'atteinte : le bouton d'installation est en
            // bas. C'est ce qui faisait qu'aucun parcours ne pouvait aboutir sur l'appareil.
            //
            // `weight(1f, fill = false)` borne la part prise sans la forcer : un panneau court
            // ne gaspille pas la moitié de l'écran, un panneau long défile au lieu d'être coupé.
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModelManagerCard(
                    vm = vm, installed = installed, analysing = analysing,
                    onInstallChange = { installed = it },
                    onImportRequest = { importModel.launch(arrayOf("application/octet-stream", "*/*")) }
                )
                Secondary(if (cloudOptions) "Masquer le détail du relais cloud" else "Relais cloud : aucun · voir le détail") { cloudOptions = !cloudOptions }
                if (cloudOptions) CloudBudgetPanel()
                Panel("Repères") {
                    Empty("Vos déclarations rejoignent le même journal que les formulaires et les imports, après votre confirmation.")
                    if (state.settings.interfaceLevel == "expert") Empty("Activités enregistrées : ${state.activities.size} · observations sources conservées : ${rawCount}")
                }
                AssistantAlerts(vm, state) { completing = it }
            }
        }
        ChatThread(
            items = items,
            analysing = analysing,
            pendingUserText = pendingUserText,
            processingLabel = processingLabel,
            failedText = failedText,
            moreOlderAvailable = moreOlderAvailable,
            onLoadOlder = { historyOffset += 20 },
            onStop = { generationJob?.cancel() },
            onRetry = { failedText?.let { send(it) } },
            state = state,
            repo = vm.repo,
            navigate = navigate,
            modifier = Modifier.weight(1f),
        )
        ChatInputBar(
            text = text,
            onTextChange = { text = it.take(4000) },
            enabled = !analysing,
            onSend = { val toSend = text.trim(); if (toSend.isNotBlank()) { text = ""; send(toSend) } },
        )
    }
    if (showConversations) ConversationListSheet(
        vm = vm,
        current = conversation,
        dismiss = { showConversations = false },
        onOpen = { id -> vm.openAssistantConversation(id); reply = null; proposal = null; text = ""; failedText = null; showConversations = false },
    )
    completing?.let { activity ->
        ActivityForm(activity, state.activities, { completing = null }) { confirmed ->
            vm.saveActivity(confirmed) { completing = null }
        }
    }
    proposal?.let { p -> AssistantReviewDialog(p, state.goals, { proposal = null }) { reviewed ->
        awaitingRoadmapFor = reviewed.intents.filterIsInstance<AssistantIntent.RunningGoal>()
            .firstOrNull { it.planRequested && it.request.targetSeconds != null }?.request
        vm.confirmAssistant(reviewed, reply?.turn?.id) {
            text = ""; proposal = null
            val confirmedReply = reply
            if (confirmedReply != null) scope.launch {
                analysing = true; processingLabel = "Recalcul local après confirmation…"
                reply = confirmedReply.copy(receipt = "Déclarations confirmées et enregistrées dans le journal local.")
                try { reply = completeAssistantReply(vm.repo, vm.pack, confirmedReply); historyOffset = 0; history = vm.repo.conversation(conversation, 20) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { vm.message.value = "Déclarations enregistrées. Le résumé n’a pas pu être actualisé." }
                finally { analysing = false }
            }
        }
    }}
}

/**
 * Five text controls competed for one row until 0.33 ("← Retour", the title, "Nouveau",
 * "Fils", "Outils"). A Row has no overflow strategy: it compresses its children until the text
 * wraps one letter per line, which is exactly the vertical "Outils" reported on the Galaxy.
 * Secondary actions now live in an overflow menu, so the bar holds at any width.
 */
@Composable
private fun AssistantTopBar(dismiss: () -> Unit, onNewConversation: () -> Unit, onOpenConversations: () -> Unit, onToggleTools: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(dismiss, modifier = Modifier.testTag("assistant-back")) { Text("←") }
        Text(
            "Assistant",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            maxLines = 1,
        )
        TextButton(onNewConversation, modifier = Modifier.testTag("assistant-new")) { Text("Nouveau") }
        Box {
            TextButton({ menu = true }, modifier = Modifier.testTag("assistant-menu")) { Text("⋮") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Fils de discussion") },
                    onClick = { menu = false; onOpenConversations() },
                    modifier = Modifier.testTag("assistant-threads"),
                )
                DropdownMenuItem(
                    text = { Text("Outils et modèle") },
                    onClick = { menu = false; onToggleTools() },
                    modifier = Modifier.testTag("assistant-tools"),
                )
            }
        }
    }
}

@Composable
private fun AssistantAlerts(vm: AppModel, state: Snapshot, onComplete: (Activity) -> Unit) {
    val conflicts = state.activities.filter { it.reviewState == ReviewState.TO_REVIEW }
    if (conflicts.isNotEmpty()) Panel("Conflits à arbitrer") {
        Empty("Les valeurs ne sont jamais moyennées. Choisissez la mesure à conserver ; les observations brutes et leurs provenances restent enregistrées.")
        conflicts.forEach { activity ->
            Text("${assistantSportLabel(activity.sport)} · ${date(activity.at)}", style = MaterialTheme.typography.titleSmall)
            for ((field, values) in activity.conflicts) {
                Empty(if (field == "distanceM") "Distances incompatibles" else "Durées incompatibles")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    values.forEach { value ->
                        OutlinedButton({ vm.saveActivity(ActivityFusion.resolveConflict(activity, field, value, System.currentTimeMillis())) }, Modifier.weight(1f)) {
                            Text(if (field == "distanceM") "${number(value / 1000)} km" else "${number(value / 60)} min")
                        }
                    }
                }
            }
        }
    }
    val planned = state.activities.filter { it.state == ActivityState.PLANNED }.sortedBy { it.at }
    if (planned.isNotEmpty()) Panel("Activités prévues") {
        planned.forEach { activity ->
            Text("${assistantSportLabel(activity.sport)} · ${date(activity.at)}", style = MaterialTheme.typography.titleSmall)
            Empty("Aucun volume, crédit, fatigue ou progression tant que la réalisation n’est pas confirmée.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ vm.saveActivity(activity.copy(state = ActivityState.CANCELLED)) }, Modifier.weight(1f)) { Text("Annuler") }
                Button({ onComplete(activity.copy(state = ActivityState.COMPLETED, at = System.currentTimeMillis())) }, Modifier.weight(1f)) { Text("Réalisée") }
            }
        }
    }
}

@Composable
private fun ChatThread(
    items: List<ChatItem>,
    analysing: Boolean,
    pendingUserText: String?,
    processingLabel: String,
    failedText: String?,
    moreOlderAvailable: Boolean,
    onLoadOlder: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    state: Snapshot,
    repo: Repository,
    navigate: (AssistantNavigation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var stickToBottom by remember { mutableStateOf(true) }
    val trailingCount = (if (pendingUserText != null) 1 else 0) + (if (analysing) 1 else 0) + (if (failedText != null) 1 else 0)
    val totalCount = items.size + trailingCount
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo }.collect { info ->
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            stickToBottom = info.totalItemsCount == 0 || last >= info.totalItemsCount - 2
        }
    }
    LaunchedEffect(totalCount) {
        if (stickToBottom && totalCount > 0) listState.animateScrollToItem((totalCount - 1).coerceAtLeast(0))
    }
    // The input bar grows by the keyboard height, so this list shrinks; nothing re-scrolls it on
    // its own, which left the last exchange hidden behind the keyboard. Following the IME here
    // keeps the latest message visible without overriding a deliberate scroll into the history.
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(imeBottom) {
        if (stickToBottom && totalCount > 0) listState.animateScrollToItem((totalCount - 1).coerceAtLeast(0))
    }
    if (items.isEmpty() && !analysing && pendingUserText == null) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Décrivez une douleur, une séance réalisée ou un objectif.", style = MaterialTheme.typography.bodyLarge)
                Empty("Vos messages restent sur cet appareil et rejoignent le journal après confirmation.")
            }
        }
        return
    }
    LazyColumn(modifier.fillMaxWidth(), state = listState, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (moreOlderAvailable) item(key = "load-older") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Secondary("Messages plus anciens") { onLoadOlder() } }
        }
        items(items, key = { it.key }) { chatItem ->
            when (chatItem) {
                is ChatItem.UserMessage -> UserBubble(chatItem.text)
                is ChatItem.AssistantMessage -> AssistantBubble(chatItem, state, repo, navigate)
            }
        }
        if (pendingUserText != null) item(key = "pending-user") { UserBubble(pendingUserText) }
        if (analysing) item(key = "generating") { GeneratingBubble(processingLabel, onStop) }
        if (failedText != null) item(key = "failed") { ErrorBubble(onRetry) }
    }
}

private val ChatItem.key: String get() = when (this) {
    is ChatItem.UserMessage -> key
    is ChatItem.AssistantMessage -> key
}

@Composable
private fun UserBubble(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
        ) {
            Text(text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun GeneratingBubble(label: String, onStop: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(label, style = MaterialTheme.typography.bodyMedium)
                TextButton(onStop) { Text("Arrêter") }
            }
        }
    }
}

@Composable
private fun ErrorBubble(onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Analyse indisponible. Votre message est conservé.", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                TextButton(onRetry) { Text("Réessayer") }
            }
        }
    }
}

@Composable
private fun AssistantBubble(item: ChatItem.AssistantMessage, state: Snapshot, repo: Repository, navigate: (AssistantNavigation) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var showDetails by rememberSaveable(item.key) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // The answer, in plain French, first and on its own. Until 0.33 this slot held
                // the technical receipt ("0 modification(s) proposée(s)…").
                Text(item.text, style = MaterialTheme.typography.bodyMedium)

                // Useful during the bêta — it is what a recette checks — but not the point of
                // the product. Settings > Diagnostics bêta can turn this into the secondary,
                // foldable information it should become once the model choice has settled:
                // moved into "Détail" below rather than removed, so it is still one tap away.
                // Deux niveaux, pas un seul : le badge n'apparaît que si le mode développeur
                // est actif ET que le badge est demandé. Sans cette conjonction, une
                // installation qui avait activé le badge en 0.36 continuerait de le montrer
                // dans l'interface normale, ce que le mode développeur existe à empêcher.
                val badgeVisible = state.settings.developerDiagnosticsEnabled &&
                    state.settings.assistantDiagnosticsVisible
                if (badgeVisible) EngineBadge(item.report)

                val result = item.rich
                if (result != null) {
                    // A question is only rendered when it adds something the answer does not
                    // already say, so a greeting can never appear twice.
                    result.interpretation.questions.filter { it.trim() != item.text.trim() }.forEach { Empty(it) }
                    result.interpretation.navigation.forEach { destination ->
                        val title = when (destination.kind) {
                            "program" -> state.goalPrograms.find { it.id == destination.id }?.title ?: "Programme"
                            "goal" -> state.goals.find { it.id == destination.id }?.name ?: "Objectif"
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
                    result.insights.forEach { insight -> key(insight.specialist) { AssistantInsightPanel(insight, state.settings.interfaceLevel) } }
                    result.knowledge.forEach { hit -> Panel(hit.document.title) {
                        Text(hit.document.text)
                        hit.references.forEach { source -> Empty("${source.source} · ${source.evidence} · revue ${source.reviewed}\n${source.limits}") }
                    } }
                    result.interpretation.retrieval.forEachIndexed { index, query -> key(result.turn.id, index) { AssistantMemoryPanel(repo, query) } }
                }

                // Technical detail stays available, but below and folded: it is a receipt, not
                // an answer. When the badge above is hidden (Diagnostics bêta désactivés), it
                // moves in here instead of disappearing — always one tap away, never lost.
                val badgeHidden = !badgeVisible
                val hasDetails = item.receipt.isNotBlank() || item.report.detail.isNotBlank() || badgeHidden
                if (hasDetails) {
                    TextButton({ showDetails = !showDetails }, contentPadding = PaddingValues(0.dp)) {
                        Text(
                            if (showDetails) "Masquer le détail" else "Détail",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (showDetails) {
                        if (badgeHidden) EngineBadge(item.report)
                        if (item.receipt.isNotBlank()) Empty(item.receipt)
                        if (item.report.detail.isNotBlank()) Empty(item.report.detail)
                        if (!item.confirmed && item.receipt.isNotBlank()) Empty("Non confirmé : rien n'a été enregistré.")
                    }
                }
                TextButton({ clipboard.setText(AnnotatedString(item.text)) }, contentPadding = PaddingValues(0.dp)) {
                    Text("Copier", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/**
 * Which engine actually answered, on every turn. Point 1 of the Galaxy recette: a tester must
 * be able to see whether Gemma ran, and when it did not, exactly why — instead of a single
 * opaque "modèle local indisponible ou différé".
 */
@Composable
private fun EngineBadge(report: AssistantEngineReport) {
    val container = if (report.usedLocalModel) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant
    val content = if (report.usedLocalModel) MaterialTheme.colorScheme.onSecondaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(shape = RoundedCornerShape(8.dp), color = container, modifier = Modifier.testTag("engine-badge")) {
        Text(
            AssistantEngineDiagnosis.badge(report),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = content,
        )
    }
}

/**
 * targetSdk 37 means the platform enforces edge-to-edge: the window no longer resizes, so the
 * manifest's `adjustResize` has no effect and the app must consume `WindowInsets.ime` itself.
 * Without `imePadding()` the field sat behind the keyboard — point 2 of the Galaxy recette.
 */
@Composable
private fun ChatInputBar(text: String, onTextChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Row(
            // union() takes the larger of the two insets, so the bar clears the keyboard when it
            // is open and the navigation bar when it is not — never both stacked.
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f).testTag("assistant-input"),
                placeholder = { Text("Écrire un message…") },
                minLines = 1,
                // A multi-line draft must stay readable without pushing the send button off
                // screen; beyond this the field scrolls internally.
                maxLines = 4,
            )
            FilledIconButton(onClick = onSend, enabled = enabled && text.isNotBlank(), modifier = Modifier.testTag("assistant-send")) {
                Text("➤")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationListSheet(vm: AppModel, current: String, dismiss: () -> Unit, onOpen: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var threadsOffset by rememberSaveable { mutableIntStateOf(0) }
    var threads by remember { mutableStateOf<List<ConversationSummary>>(emptyList()) }
    var metas by remember { mutableStateOf<Map<String, ConversationMeta>>(emptyMap()) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var confirmingDelete by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(threadsOffset, reload) {
        val page = vm.repo.conversations(threadsOffset)
        threads = page
        metas = page.associate { it.id to (vm.repo.conversationMeta(it.id) ?: ConversationMeta()) }
    }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Conversations", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!showArchived, { showArchived = false }, label = { Text("Actives") })
                FilterChip(showArchived, { showArchived = true }, label = { Text("Archivées") })
            }
            val visible = threads.filter { (metas[it.id]?.archived ?: false) == showArchived }
            if (visible.isEmpty()) Empty("Aucune conversation sur cette page.")
            visible.forEach { thread ->
                val meta = metas[thread.id] ?: ConversationMeta()
                Panel {
                    Text(meta.title ?: thread.excerpt, style = MaterialTheme.typography.titleSmall)
                    Empty("${date(thread.updatedAt)} · ${thread.turnCount} échange(s)")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (thread.id != current || showArchived) TextButton({ onOpen(thread.id) }) { Text("Ouvrir") }
                        TextButton({ renaming = thread.id; renameText = meta.title ?: "" }) { Text("Renommer") }
                        TextButton({
                            // Trois écritures de conversation, trois `scope.launch` nus : la
                            // même forme exacte que celle qui fermait l'application depuis le
                            // Centre de synchronisation. Voir [ScreenAction].
                            scope.launchGuarded(vm, "l'archivage de la conversation") {
                                vm.repo.setConversationMeta(thread.id, meta.copy(archived = !meta.archived)); reload++
                            }
                        }) { Text(if (meta.archived) "Désarchiver" else "Archiver") }
                        TextButton({ confirmingDelete = thread.id }) { Text("Supprimer") }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (threadsOffset > 0) Secondary("Plus récentes") { threadsOffset = (threadsOffset - 11).coerceAtLeast(0) }
                if (threads.size >= 11) Secondary("Plus anciennes") { threadsOffset += 11 }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    renaming?.let { id ->
        FormDialog("Renommer la conversation", { renaming = null }) {
            Field("Titre", renameText, { renameText = it.take(120) })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ renaming = null }, Modifier.weight(1f)) { Text("Annuler") }
                Button({
                    scope.launchGuarded(vm, "le renommage de la conversation") {
                        val meta = metas[id] ?: ConversationMeta()
                        vm.repo.setConversationMeta(id, meta.copy(title = renameText.trim().ifBlank { null }))
                        renaming = null; reload++
                    }
                }, Modifier.weight(1f)) { Text("Enregistrer") }
            }
        }
    }
    confirmingDelete?.let { id ->
        FormDialog("Supprimer cette conversation ?", { confirmingDelete = null }) {
            Empty("Cette action supprime définitivement les échanges de cette conversation sur cet appareil.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ confirmingDelete = null }, Modifier.weight(1f)) { Text("Annuler") }
                Button({
                    scope.launchGuarded(vm, "la suppression de la conversation") {
                        vm.repo.deleteConversation(id)
                        confirmingDelete = null
                        if (id == current) vm.newAssistantConversation()
                        reload++
                    }
                }, Modifier.weight(1f)) { Text("Supprimer") }
            }
        }
    }
}

@Composable
internal fun AssistantReviewDialog(proposal:AssistantProposal,goals:List<Goal>,dismiss:()->Unit,confirm:(AssistantProposal)->Unit) {
    var reviewed by remember(proposal) {mutableStateOf(proposal)}
    FormDialog("J’ai compris",dismiss) {
        if (reviewed.intents.isEmpty()) {
            Empty("Rien ne sera enregistré : je n'ai rien extrait d'assez sûr de votre message.")
            proposal.issues.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Secondary("Reformuler") { dismiss() }
            return@FormDialog
        }
        reviewed.intents.forEachIndexed {index,intent ->
            // Compact, field-by-field rendering of what was actually extracted, so the review
            // states the facts instead of a single opaque line (points 5 and 7 of the recette).
            ExtractedFacts(intent, goals)
            if (intent is AssistantIntent.PainReport) {
                FilterChip(intent.redFlag,{
                    reviewed=reviewed.copy(intents=reviewed.intents.mapIndexed {i,value ->
                        if(i==index) intent.copy(redFlag=!intent.redFlag) else value
                    })
                },label={Text("Signal d’alerte : thorax, malaise, signe neurologique ou douleur brutale sévère")})
                if(intent.redFlag) Empty("Interrompez l’effort et demandez une évaluation médicale. En urgence en France : 15 ou 112.")
            }
        }
        Empty("La provenance restera « déclaré via assistant ». Vous pourrez corriger ces données depuis leurs écrans habituels.")
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(dismiss,Modifier.weight(1f)) {Text("Modifier")}
            ExplainedAction("Tout enregistrer", proposal.issues, Modifier.weight(1f)) { confirm(reviewed) }
        }
    }
}

/** One compact block per intent: every field that was extracted, and an explicit mention of
 *  what is missing rather than a silent blank. */
@Composable
private fun ExtractedFacts(intent: AssistantIntent, goals: List<Goal>) {
    val rows: List<Pair<String, String>> = when (intent) {
        is AssistantIntent.RunningGoal -> {
            val request = intent.request
            val km = java.math.BigDecimal.valueOf(request.distanceM / 1000)
                .stripTrailingZeros().toPlainString().replace('.', ',')
            listOf(
                "Type" to "Objectif de course chronométré",
                "Distance" to "$km km",
                "Temps cible" to (request.targetSeconds?.let { RunningGoals.durationLabel(it) } ?: "non précisé"),
                "Allure cible" to (request.secondsPerKm?.let { RunningGoals.paceLabel(it) } ?: "calculable dès que le temps sera précisé"),
                "Plan d’entraînement" to if (intent.planRequested) "demandé" else "non demandé",
            )
        }
        is AssistantIntent.PainReport -> listOf(
            "Type" to "Douleur déclarée",
            "Zone" to intent.zone,
            "Côté" to (intent.side.takeIf { it != "unknown" } ?: "non précisé"),
            "Intensité" to (intent.intensity?.let { "$it/10" } ?: "non précisée"),
        )
        is AssistantIntent.CompletedActivity -> listOf(
            "Type" to "Séance réalisée",
            "Sport" to assistantSportLabel(intent.sport),
            "Distance" to (intent.distanceM?.let { "${number(it / 1000)} km" } ?: "non précisée"),
            "RPE" to (intent.rpe?.let { number(it) } ?: "non précisé"),
        )
        is AssistantIntent.PlannedActivity -> listOf(
            "Type" to "Séance prévue",
            "Sport" to assistantSportLabel(intent.sport),
            "Quand" to (intent.at?.let(::date) ?: "non précisé"),
        )
        is AssistantIntent.Measurement -> listOf(
            "Type" to "Mesure déclarée",
            intent.metric to "${number(intent.value)} ${intent.unit}",
            "Date" to (intent.at?.let(::date) ?: "maintenant"),
        )
        else -> listOf("Proposition" to intentLabel(intent, goals))
    }
    Panel {
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
            }
        }
    }
}

private fun intentLabel(intent:AssistantIntent,goals:List<Goal>):String=when(intent) {
    is AssistantIntent.AdaptedSessionRequest -> "Séance adaptée demandée" +
        (if (intent.sameDay) " pour aujourd'hui" else "") +
        " · contraintes : " + intent.constraints.joinToString {
            (BodyLocation.zones[it.zone] ?: it.zone) + (it.side.takeIf { side -> side != "unknown" }?.let { side -> " $side" } ?: "")
        }.ifBlank { "aucune" } +
        " · aucune écriture au journal"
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
    is AssistantIntent.RunningGoal -> "Objectif de course : ${number(intent.request.distanceM / 1000)} km" +
        (intent.request.targetSeconds?.let { " en ${RunningGoals.durationLabel(it)} · allure ${RunningGoals.paceLabel(intent.request.secondsPerKm!!)}" }
            ?: " · sans chrono cible")
    is AssistantIntent.GoalStatement -> "Nouvel objectif proposé : ${intent.text}"
    is AssistantIntent.GoalUpdate -> "Modifier l’objectif « ${intent.query} »"+
        (intent.status?.let {" · ${goalLabel(it)}"} ?: "")+
        (intent.priority?.let {" · priorité ${ProgrammingPriority.from(it).label}"} ?: "")
}

/**
 * Le relais Cloud IA : ce qui existe réellement, et ce qui n'existe pas.
 *
 * ## Le faux bouton retiré
 *
 * Cette carte annonçait « Relais Cloud non disponible », expliquait qu'aucun fournisseur ni
 * transport n'était configuré — puis proposait quatre boutons et un champ pour régler un
 * plafond de dépense mensuel. Le plafond était bien écrit dans un registre chiffré durable,
 * et **absolument rien ne le lisait** : `AssistantGateway.configureCloud` n'a aucun appelant
 * de production, donc `inspect` rend `CLOUD_DISABLED` pour toute opération cloud, quel que
 * soit le plafond. Régler un nombre que personne ne lit est la définition d'un faux bouton,
 * et l'audit de recette en demandait précisément la suppression.
 *
 * ## Ce qui reste, et pourquoi
 *
 * Le registre (`CloudBudgetLedger`), le portail d'autorisations (`AssistantGateway`), les
 * réservations et le règlement des coûts sont implémentés et testés. Ils ne sont pas
 * décoratifs : ce sont les pièces qu'un transport futur réutilisera telles quelles. Ce qui
 * manque est nommé ici, et `tools/check_cloud_activation.py` fait échouer la CI si un appel
 * d'activation apparaît un jour sans décision explicite.
 */
@Composable
private fun CloudBudgetPanel() {
    Panel("Relais Cloud IA") {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Aucun relais distant dans cette version",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
                Text(
                    "Inférence entièrement sur cet appareil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    "Local",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).testTag("cloud-state"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Empty(
            "Vos messages, votre journal et vos mesures ne quittent jamais ce téléphone. " +
                "La synchronisation santé n'active jamais de relais distant."
        )
        GroupDivider()
        Overline("Ce qui est prêt")
        Empty(
            "Le portail d'autorisations, le registre de dépense chiffré, la réservation des " +
                "coûts et le consentement explicite pour les données de santé sont écrits et " +
                "testés. Ils attendent un transport, pas l'inverse."
        )
        Overline("Ce qui manque")
        Empty(
            "Un fournisseur, un point de terminaison autorisé et des identifiants — trois " +
                "choses que seule une décision de votre part peut apporter. Aucun réglage de " +
                "cet écran ne peut les remplacer : c'est pourquoi le plafond de dépense n'y " +
                "est plus réglable tant qu'aucune dépense n'est possible."
        )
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

/**
 * Installer, vérifier, choisir un modèle local — sans qu'aucune ligne ne nomme un modèle.
 *
 * Tout ce que cette carte affichait était écrit en dur : « Gemma 4 E4B installé », « 3,66 Go »,
 * « Télécharger Gemma 4 E4B », « Importer un fichier .litertlm », et jusqu'au préfixe de
 * l'empreinte. Un second candidat aurait menti dans six libellés avant même d'être essayé.
 * Tout vient désormais de la carte du modèle choisi ([com.programmesport.LocalModelCard]).
 */
/** Une taille lisible : les mégaoctets tant qu'on est en dessous du gigaoctet. Un modèle de
 *  584 Mo affiché « 0,57 Go » perd exactement ce qui le distingue de celui de 3,66 Go. */
internal fun humanBytes(bytes: Long): String =
    if (bytes >= 1024L * 1024 * 1024) "${number(bytes / (1024.0 * 1024.0 * 1024.0))} Go"
    else "${number(bytes / (1024.0 * 1024.0))} Mo"

@Composable
fun ModelManagerCard(
    vm: AppModel,
    installed: Boolean,
    analysing: Boolean,
    onInstallChange: (Boolean) -> Unit,
    onImportRequest: () -> Unit
) {
    val runtime = vm.localAssistant
    val downloaded by runtime.downloadBytes.collectAsState()
    val downloadStage by runtime.downloadStage.collectAsState()
    val pendingDigest by runtime.pendingDigest.collectAsState()
    val installError by runtime.installError.collectAsState()
    // Une seule source de vérité. Il y en avait deux : `chosenId`, tenue par cet écran, et
    // `runtime.card`, relue du disque. Dès que la sélection changeait ailleurs — la bannière
    // « essayer ce modèle » appelle aussi `select()` — le point « ● » marquait une ligne et le
    // bouton installait l'autre. C'est le défaut rapporté sur l'appareil.
    val model by runtime.selected.collectAsState()
    val availableSpace = remember(installed, model.id, downloadStage) { runtime.availableBytes() }
    val requiredSpace = remember(model.id, downloadStage, downloaded) { runtime.requiredBytes() }
    val hasEnoughSpace = availableSpace > (requiredSpace - downloaded + 256L * 1024 * 1024)
    val busy = downloadStage == "downloading" || downloadStage == "verifying" || downloadStage == "resolving"

    Panel("Modèle local") {
        // Le choix d'abord : c'est la décision de produit du cycle 0.39. E4B n'est plus « le »
        // modèle. Ce que la 0.39 oubliait, et que ce cycle ajoute : dire lequel est SUR
        // L'APPAREIL. Un sélecteur muet là-dessus transforme un choix en repli silencieux.
        Overline("Modèle utilisé")
        com.programmesport.LocalModels.all.forEach { candidate ->
            val current = candidate.id == model.id
            // `candidate.id` fait partie des clés : un `remember` dans une boucle est
            // mémorisé par position, ce qui ne tient que tant que la liste ne bouge pas. Le
            // catalogue est constant aujourd'hui ; en dépendre serait un piège pour le jour
            // où il ne le sera plus, et ce fichier existe justement parce que le catalogue
            // est devenu une donnée.
            val here = remember(candidate.id, model.id, downloadStage, installed) {
                runtime.installed(candidate)
            }
            val started = remember(candidate.id, model.id, downloadStage, downloaded) {
                runtime.partialBytes(candidate)
            }
            val detail = buildString {
                append(
                    when {
                        here -> "Sur cet appareil"
                        !candidate.installable -> "Non installable"
                        started > 0 -> "Commencé : ${humanBytes(started)} reçus"
                        else -> "À télécharger"
                    }
                )
                if (candidate.approximateBytes > 0) append(" · ${humanBytes(candidate.approximateBytes)}")
                append(" · ${candidate.trust.label}")
            }
            ListRow(
                if (current) "●" else if (here) "·" else "",
                if (candidate.recommendedFirstTry && !here) "${candidate.title} — le plus rapide à essayer"
                else candidate.title,
                detail,
                icon = SportIcons.Assistant,
                onClick = {
                    if (candidate.installable && !current) {
                        runtime.select(candidate)
                        val nowInstalled = runtime.installed()
                        onInstallChange(nowInstalled)
                        // Dire ce que le choix vient de faire. Basculer vers un modèle absent
                        // éteint l'Assistant conversationnel : c'est une conséquence, pas un
                        // détail, et elle doit être annoncée au moment où elle se produit.
                        vm.message.value = if (nowInstalled)
                            "${candidate.title} est sur cet appareil : l'Assistant l'utilise dès le prochain message."
                        else
                            "${candidate.title} n'est pas installé. Tant qu'il ne l'est pas, l'Assistant répond avec le moteur déterministe."
                    } else if (!candidate.installable) {
                        vm.message.value = candidate.blocker
                    }
                },
            )
            if (candidate.blocker.isNotBlank() && candidate.id == model.id) Empty(candidate.blocker)
        }
        GroupDivider()

        Overline(model.title)
        Empty(model.rationale)

        installError?.let { failure ->
            // Ce bloc est la réponse à dix bêtas de « Modèle non installé » sans suite. Il dit
            // ce qui a échoué, et il ne remplace pas le bouton : reprendre reste possible.
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    failure,
                    modifier = Modifier.padding(10.dp).testTag("model-install-error"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        when {
            pendingDigest != null -> {
                // Le cœur du modèle de confiance « constatée ». L'application ne prétend pas
                // avoir vérifié cette empreinte : elle l'a calculée et vous demande de la
                // comparer. Rien n'est activé avant.
                Text(
                    "Fichier reçu, non activé. Comparez cette empreinte à celle publiée par " +
                        "${model.repository} avant de l'accepter.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                SelectionContainer {
                    Text(
                        pendingDigest.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("model-pending-digest"),
                    )
                }
                WideButton("L'empreinte correspond : activer ce modèle") {
                    if (runtime.confirmPendingDigest()) {
                        onInstallChange(runtime.installed())
                        vm.message.value = "${model.title} activé."
                    } else {
                        vm.message.value = "Le fichier en attente n'est plus lisible. Relancez le téléchargement."
                    }
                }
                Secondary("Elle ne correspond pas : supprimer le fichier") {
                    runtime.rejectPendingDigest()
                    onInstallChange(false)
                    vm.message.value = "Fichier supprimé. Aucun modèle n'a été activé."
                }
            }

            installed -> {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${model.title} installé",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            modifier = Modifier.testTag("model-installed"),
                        )
                        Text(
                            "${humanBytes(requiredSpace)} · ${model.trust.label} · exécuté dans un processus isolé",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            if (model.trust == com.programmesport.ModelTrust.PINNED) "SHA-256 vérifié"
                            else "SHA-256 confirmé par vous",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Empty("Inférence 100 % sur l'appareil. Vos messages et journaux ne quittent jamais ce téléphone.")
                Secondary("Supprimer ce modèle (libérer ${humanBytes(requiredSpace)})") {
                    if (runtime.deleteModel()) {
                        onInstallChange(false)
                        vm.message.value = "Modèle supprimé : ${humanBytes(requiredSpace)} libérés."
                    }
                }
            }

            else -> {
                val percent = if (requiredSpace > 0)
                    ((downloaded * 100) / requiredSpace).toInt().coerceIn(0, 100) else 0

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (model.trust == com.programmesport.ModelTrust.PINNED)
                            "Stockage requis : ${humanBytes(requiredSpace)}"
                        else "Stockage annoncé : environ ${humanBytes(requiredSpace)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Disponible : ${humanBytes(availableSpace)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasEnoughSpace) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }

                if (!hasEnoughSpace) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            "Espace insuffisant pour installer le modèle. Libérez au moins " +
                                "${humanBytes((requiredSpace - availableSpace).coerceAtLeast(0L) + 300L * 1024 * 1024)}.",
                            modifier = Modifier.padding(8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                if (busy || downloaded > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                when (downloadStage) {
                                    "resolving" -> "Lecture du dépôt…"
                                    "verifying" -> "Calcul de l'empreinte SHA-256…"
                                    "downloading" -> "Téléchargement : $percent %"
                                    else -> "Téléchargement suspendu : $percent %"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                modifier = Modifier.testTag("model-download-stage"),
                            )
                            Text(
                                "${humanBytes(downloaded)} / ${humanBytes(requiredSpace)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (downloadStage == "verifying" || downloadStage == "resolving") {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(
                                progress = { percent / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (busy) {
                            Button(
                                onClick = { runtime.pauseInstall() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Suspendre")
                            }
                        } else {
                            Button(
                                onClick = { if (hasEnoughSpace) runtime.startInstall() },
                                modifier = Modifier.weight(1f),
                                enabled = hasEnoughSpace
                            ) {
                                Text(if (downloaded > 0) "Reprendre le téléchargement" else "Démarrer le téléchargement")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                runtime.pauseInstall()
                                runtime.deleteModel()
                                onInstallChange(false)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Annuler & Effacer")
                        }
                    }
                } else {
                    WideButton(
                        text = "Télécharger ${model.title} (${humanBytes(requiredSpace)})",
                        enabled = hasEnoughSpace && !analysing && model.installable
                    ) { runtime.startInstall() }
                }

                Empty(
                    "Le téléchargement continue si vous quittez cet écran, et reprend là où il " +
                        "s'est arrêté s'il est interrompu."
                )

                Secondary("Importer un fichier .${model.filename.substringAfterLast('.', "bin")} déjà téléchargé") {
                    onImportRequest()
                }
                Empty(
                    if (model.trust == com.programmesport.ModelTrust.PINNED)
                        "Empreinte SHA-256 épinglée dans l'application : ${model.sha256?.take(10)}… " +
                            "Un fichier différent est refusé. Aucun compte requis."
                    else
                        "Empreinte non épinglée : elle sera calculée à la réception et vous sera " +
                            "montrée pour comparaison avec celle publiée par ${model.repository}. " +
                            "Aucun compte requis."
                )
            }
        }
    }
}

/**
 * Ce que voit quelqu'un dont l'Assistant ne parle pas — sans avoir à ouvrir un panneau.
 *
 * Le constat physique qui a rouvert ce cycle est « `comment courir un 10 km en 40 min ?` →
 * *Repli déterministe · modèle non installé* ». Cette phrase était exacte, et elle ne menait
 * nulle part : la carte qui aurait permis d'installer un modèle vivait derrière un bouton
 * « outils » replié par défaut, et rien à l'écran ne disait qu'elle existait. Un produit qui
 * connaît sa panne, sait la réparer, et ne le propose pas, n'a pas un problème de modèle.
 *
 * Cette bannière ne s'affiche que tant qu'aucun modèle n'est installé, et disparaît d'elle-même
 * ensuite. Elle propose le candidat le moins cher à essayer, pas le plus impressionnant.
 */
@Composable
private fun LocalModelStatusBanner(vm: AppModel, settings: Settings, onOpenTools: () -> Unit) {
    val runtime = vm.localAssistant
    val stage by runtime.downloadStage.collectAsState()
    val received by runtime.downloadBytes.collectAsState()
    val failure by runtime.installError.collectAsState()
    val card = runtime.card
    val target = remember(stage) { runtime.requiredBytes() }
    val percent = if (target > 0) ((received * 100) / target).toInt().coerceIn(0, 100) else 0
    val running = stage == "downloading" || stage == "verifying" || stage == "resolving"
    // Un modèle installé mais une IA locale éteinte produit exactement le même silence qu'un
    // modèle absent, pour une cause opposée — et c'est un état qu'on atteint facilement après
    // dix bêtas décevantes, en éteignant l'interrupteur puis en l'oubliant. Le réglage vit
    // dans Paramètres, à deux écrans d'ici ; la réponse se donne ici.
    val disabled = !settings.localAssistantEnabled

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("assistant-model-banner"),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    disabled -> "L'IA locale est désactivée."
                    running -> "Installation de ${card.title} : $percent %"
                    stage == "awaiting-confirmation" -> "${card.title} est reçu et attend votre confirmation d'empreinte."
                    received > 0 -> "Installation de ${card.title} suspendue à $percent %."
                    else -> "Aucun modèle local n'est installé."
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                failure ?: when {
                    disabled -> "Le moteur déterministe répond seul : il calcule juste, mais il " +
                        "ne converse pas. Aucune tentative n'est faite vers le modèle local tant " +
                        "que ce réglage est éteint."
                    running -> "Vous pouvez quitter cet écran : le téléchargement continue."
                    stage == "awaiting-confirmation" -> "Ouvrez les outils pour comparer l'empreinte et l'activer."
                    received > 0 -> "Reprendre repart là où le téléchargement s'est arrêté."
                    else -> "L'Assistant répond avec le moteur déterministe : il calcule juste, " +
                        "mais il ne converse pas. Un modèle local rend la conversation possible, " +
                        "hors ligne, sans qu'aucune donnée quitte ce téléphone."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (running) LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (disabled) {
                    Button(
                        onClick = {
                            vm.save(
                                "settings",
                                "preferences",
                                Codec.json.encodeToString(settings.copy(localAssistantEnabled = true)),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Réactiver l'IA locale")
                    }
                } else if (!running && stage != "awaiting-confirmation") {
                    val suggestion = com.programmesport.LocalModels.recommended
                    Button(
                        onClick = {
                            // Reprendre ce qui est commencé ; sinon proposer le moins cher à
                            // essayer, en le sélectionnant d'abord pour que le bouton installe
                            // bien ce que son libellé annonce.
                            if (received <= 0L && runtime.card.id != suggestion.id) runtime.select(suggestion)
                            runtime.startInstall()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            if (received > 0) "Reprendre"
                            else "Installer ${suggestion.title.substringBefore(" (")} · ${humanBytes(suggestion.approximateBytes)}"
                        )
                    }
                }
                OutlinedButton(onClick = onOpenTools, modifier = Modifier.weight(1f)) {
                    Text(
                        when {
                            disabled -> "Voir le modèle"
                            running -> "Voir le détail"
                            else -> "Choisir un autre modèle"
                        }
                    )
                }
            }
        }
    }
}
