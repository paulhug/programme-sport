package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Each explicit preparation creates its own ordinary canonical turn and its own P4 review. */
@Composable
internal fun AssistantActionQueueHost(vm: AppModel, state: Snapshot, shown: AssistantActionQueue,
    current: () -> AssistantActionQueue?, update: (AssistantActionQueue, AssistantActionQueue?) -> Unit,
    isCurrentOwner: () -> Boolean) {
    val pending by vm.assistantPending.collectAsState()
    val version by vm.assistantTurns.collectAsState()
    val committed by vm.assistantCommittedTurn.collectAsState()
    val draft by vm.actionDraft.collectAsState()
    val receipt by vm.actionReceipt.collectAsState()
    val view by vm.actionView.collectAsState()
    val scope = rememberCoroutineScope()
    val currentOwner by rememberUpdatedState(isCurrentOwner)
    var preparing by remember(shown.sourceTurnId) { mutableStateOf(false) }
    val owns = { current() === shown && shown.owner == vm.assistantConversation.value &&
        shown.presentationEpoch == vm.assistantPresentationEpoch && shown.dataEpoch == vm.dataEpoch.value &&
        shown.requestToken === vm.assistantStopAction && currentOwner() }
    LaunchedEffect(shown, state.entries.map { it.id }, pending, version, committed, draft, receipt, view?.phase, owns()) {
        if (current() !== shown || shown.stopped != null || shown.done) return@LaunchedEffect
        // Freeze the UI publication observed BEFORE the canonical await. A later DONE receipt
        // must never be paired with rows read while its transaction was still WRITING.
        val observedPending = pending
        val observedCommitted = committed
        val observedReceipt = receipt
        val observedDraft = draft
        val observedPhase = view?.phase
        val rows = withContext(Dispatchers.IO) { vm.repo.current() }
        if (current() !== shown) return@LaunchedEffect
        // Reconcile the committed receipt first, including a lock/context transition at publication.
        val bound = if (shown.requestIdentity != null && shown.childTurnId == null)
            observedCommitted?.takeIf { it.first === shown.requestIdentity }?.let { shown.bindCommittedTurn(it.first, it.second) } ?: shown
            else shown
        var next = bound.reconcile(rows, bound.canonicalTurns(rows), observedPending, observedReceipt?.let {
            AssistantActionQueue.ReceiptEvidence(it.capability, it.entity, it.revision)
        }, observedDraft?.capability, observedDraft?.entity,
            observedPhase == ActionPhase.WRITING, observedPhase == ActionPhase.REFUSED)
        val retired = !owns() || shown.requestToken !== vm.assistantStopAction
        if (retired && observedPhase == ActionPhase.WRITING && next.index == shown.index && next.stopped == null) {
            if (next != shown) update(shown, next) // retain the own child ID while its accepted P4 finishes
            return@LaunchedEffect
        }
        if (retired) next = next.stop("Le fil, l’écran, la demande ou le contexte a changé. Les étapes restantes sont arrêtées.")
        else if (next.ready && AssistantActionSequences.heads(rows) != next.baseline)
            next = next.stop("Le journal a changé. Relis les étapes restantes avant de continuer.")
        if (next != shown) update(shown, next)
    }
    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().testTag("assistant-action-queue")) {
        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Actions séparées", style = MaterialTheme.typography.titleSmall)
            Text(when {
                shown.stopped != null -> shown.stopped
                shown.done -> "Les ${shown.receipts.size} actions ont chacune un reçu vérifié."
                shown.stopAfterReceipt -> "Arrêt des étapes restantes demandé ; la confirmation déjà engagée termine son reçu."
                shown.ready -> "${shown.receipts.size} reçu(s) vérifié(s). Action ${shown.index + 1}/${shown.steps.size} : ${shown.steps[shown.index].text}"
                else -> "Action ${shown.index + 1}/${shown.steps.size} : ouvre sa proposition dans le fil et vérifie-la. La suivante attend son reçu."
            })
            shown.steps.getOrNull(shown.index)?.takeIf { shown.ready && shown.referenceCurrent(it) }?.programSourceStep?.let { source ->
                Text("Cette étape reprend le même programme que l’action ${source + 1}, avec son reçu vérifié. Son identité sera relue avant une nouvelle confirmation.")
            }
            if (shown.ready && shown.steps[shown.index].entity?.let { entity ->
                shown.ownedRevisions.keys.any { it == "goal:$entity" || it == "activity:$entity" || it == "goal_program:$entity" }
            } == true) Text("Cet objet a été modifié par une étape confirmée. La prochaine proposition relira sa version actuelle ; la cible ou la date demandée doit rester identique.")
            if (shown.ready) Button(enabled = !preparing && pending == null && view == null && owns(),
                modifier = Modifier.testTag("assistant-queue-prepare"), onClick = {
                    if (!owns() || !shown.ready || preparing || vm.assistantPending.value != null) return@Button
                    preparing = true
                    scope.launch {
                        try {
                            val rows = withContext(Dispatchers.IO) { vm.repo.current() }
                            if (!owns()) return@launch
                            require(AssistantActionSequences.heads(rows) == shown.baseline) { "Le journal a changé ; relis les actions restantes." }
                            require(shown.sourceCurrent(rows)) { "La demande d’origine a été modifiée ou retirée." }
                            val fresh = Snapshot(rows, true)
                            val step = shown.steps[shown.index]
                            val resolved = AssistantIntentOrchestrator.resolve(shown.request(step),
                                AssistantModelPrivacy.world(assistantWorld(fresh, vm.pack, System.currentTimeMillis())), shown.selector(step), includeSequence = false)
                            require(resolved?.intent?.let(AssistantActionSequences::operation) == (step.capability to step.entity)) {
                                resolved?.explanation ?: "Cette action n’est plus disponible. Précise-la dans son contexte actuel."
                            }
                            require(shown.acceptsPreparation(step, resolved, rows)) {
                                "La date civile ou l’objet de cette étape a changé. Relis la demande restante avant de la préparer."
                            }
                            require(vm.actionDraft.value == null && vm.actionView.value == null) { "Termine ou ferme la revue déjà ouverte." }
                            if (!owns()) return@launch
                            val accepted = vm.sendToAssistant(shown.request(step), fresh, shown.owner, shown.selector(step))
                            require(accepted) { "Une autre demande a pris la main. Les étapes suivantes sont arrêtées." }
                            val requestIdentity = requireNotNull(vm.assistantRequestIdentity) { "L’identité de cette préparation n’est pas disponible." }
                            update(shown, shown.copy(sending = true, beforeTurnIds = rows.filter { it.kind == "assistant_turn" }.map { it.entity }.toSet(),
                                requestToken = vm.assistantStopAction, requestIdentity = requestIdentity))
                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (rejected: IllegalArgumentException) { update(shown, shown.stop(rejected.message ?: "Préparation refusée.")) }
                        catch (_: Exception) { update(shown, shown.stop("La préparation est indisponible. Les étapes suivantes sont arrêtées.")) }
                        finally { preparing = false }
                    }
                }) { Text("Préparer l’action ${shown.index + 1}") }
            if (shown.resumable && shown.stopped != null && !shown.done) OutlinedButton(
                enabled = !preparing && pending == null && view == null && owns(),
                modifier = Modifier.testTag("assistant-queue-resume"), onClick = {
                    if (!owns() || preparing || vm.assistantPending.value != null || vm.actionView.value != null) return@OutlinedButton
                    preparing = true
                    scope.launch {
                        try {
                            val rows = withContext(Dispatchers.IO) { vm.repo.current() }
                            if (!owns()) return@launch
                            val resumed = shown.resume(rows)
                            val world = AssistantModelPrivacy.world(assistantWorld(Snapshot(rows, true), vm.pack, System.currentTimeMillis()))
                            for ((stepIndex, step) in shown.steps.withIndex().drop(shown.index)) {
                                if (shown.referencePending(stepIndex)) continue // this source exists only after its own future confirmation
                                val resolved = AssistantIntentOrchestrator.resolve(shown.request(step), world, shown.selector(step), includeSequence = false)
                                require(shown.acceptsPreparation(step, resolved, rows)) {
                                    "Une étape restante n’est plus disponible avec les mêmes sources. Reformule la demande restante."
                                }
                            }
                            if (owns()) update(shown, resumed)
                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (rejected: IllegalArgumentException) { update(shown, shown.stop(rejected.message ?: "Reprise refusée.")) }
                        catch (_: Exception) { update(shown, shown.stop("La reprise n’a pas pu être relue. Aucune étape préparée.")) }
                        finally { preparing = false }
                    }
                }) { Text("Relire les étapes restantes") }
            TextButton(modifier = Modifier.testTag("assistant-queue-stop"), onClick = {
                if (current() === shown) {
                    if (shown.stopped != null || shown.done) update(shown, null)
                    else update(shown, shown.stopManually(vm.actionView.value?.phase == ActionPhase.WRITING))
                }
            }) { Text(if (shown.stopped != null || shown.done) "Fermer" else "Arrêter les étapes restantes") }
        }
    }
}
