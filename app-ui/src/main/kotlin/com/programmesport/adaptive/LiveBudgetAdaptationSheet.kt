package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.experience.training.LiveReviewSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LiveBudgetCalculation(val minutes: Int, val basis: LiveBudgetBasis, val clock: BenchmarkClock)

/** Même parcours depuis la séance et l'Assistant ; aucune prescription ne vient d'un prompt. */
@Composable
internal fun LiveBudgetAdaptationSheet(vm: AppModel, session: Session, minutes: Int? = null,
    basis: LiveBudgetBasis? = null, dismiss: () -> Unit, isCurrent: () -> Boolean = { true }) {
    val receiptKind = "budget"
    val receipt = rememberLiveSheetReceipt(vm, session, receiptKind)
    val original = receipt.source
    val originalStamp = remember(original) { LiveReviewSources.stamp(original) }
    val sourceStamp = rememberSaveable(original.id) { originalStamp }
    val latestSession by rememberUpdatedState(session)
    val attached = remember { booleanArrayOf(true) }
    DisposableEffect(Unit) { onDispose { attached[0] = false } }
    val gestureCurrent = trainingGestureCurrent()
    fun owned() = attached[0] && latestSession.id == session.id && isCurrent()
    fun current() = owned() && gestureCurrent()
    fun close() { if (current() && !vm.busy.value && !receipt.pending) { receipt.retire(); attached[0] = false; dismiss() } }
    LaunchedEffect(receipt.saved) {
        if (receipt.saved && owned() && receipt.belongs(session, receiptKind)) { receipt.retire(); attached[0] = false; dismiss() }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var text by rememberSaveable(original.id) { mutableStateOf(minutes?.toString().orEmpty()) }
    var basisName by rememberSaveable(original.id) { mutableStateOf(basis?.name.orEmpty()) }
    var request by remember { mutableStateOf<LiveBudgetCalculation?>(null) }
    var checking by remember { mutableStateOf(false) }
    var error by remember(request) { mutableStateOf<String?>(null) }
    var review by remember(request, state.entries) { mutableStateOf<LiveBudgetCommitReview?>(null) }
    val sourceChanged = !receipt.belongs(session, receiptKind) || !LiveReviewSources.matches(original, sourceStamp, session, state.sessions.singleOrNull { it.id == original.id })
    fun sourceMatches() = owned() && receipt.belongs(latestSession, receiptKind) && LiveReviewSources.matches(original, sourceStamp, latestSession,
        vm.state.value.sessions.singleOrNull { it.id == original.id })
    val r = request
    val input = remember(state.entries) { state.input(vm.pack) }
    val calculation = computed(original, r, state.entries) {
        if (r == null) LiveBudgetProposal() else LiveBudgetAdaptation.propose(vm.pack, input, original,
            r.minutes, r.basis, r.clock, r.clock)
    }
    val proposal = calculation.value
    val enabled = !busy && !receipt.pending && !checking && !sourceChanged
    val renderedRequest = request
    val renderedReview = review
    val renderedText = text
    val renderedBasis = basisName
    val latestRequest by rememberUpdatedState(request)
    val latestReview by rememberUpdatedState(review)
    val latestProposal by rememberUpdatedState(proposal)
    val latestText by rememberUpdatedState(text)
    val latestBasis by rememberUpdatedState(basisName)
    val latestEnabled by rememberUpdatedState(enabled)
    fun editable() = current() && sourceMatches() && latestEnabled && !vm.busy.value &&
        latestText == renderedText && latestBasis == renderedBasis
    fun reset() { request = null; review = null; error = null }
    fun confirm(apply: Boolean) {
        val captured = renderedRequest ?: return
        val shown = proposal?.takeIf { it.edits.isNotEmpty() } ?: return
        val checked = renderedReview
        if (!editable() || latestRequest !== captured || latestProposal !== shown || latestReview !== checked || apply && checked == null) return
        checking = true
        scope.launch {
            try {
                val clock = vm.activeSession.runtime.clock.now()
                val freshInput = vm.state.value.input(vm.pack)
                val fresh = withContext(Dispatchers.Default) {
                    LiveBudgetAdaptation.propose(vm.pack, freshInput, original, captured.minutes, captured.basis,
                        clock, captured.clock)
                }
                if (!owned() || latestRequest !== captured || latestProposal !== shown || latestReview !== checked) return@launch
                if (vm.state.value.sessions.singleOrNull { it.id == original.id } != original) {
                    error = "La séance a changé. Ferme cette proposition puis relis la suite conservée."
                    review = null
                } else if (fresh.edits != shown.edits || fresh.finalPlan != shown.finalPlan || fresh.unavailableFr != null) {
                    error = fresh.unavailableFr ?: "Le temps de revue a changé la proposition. Relance le calcul avant de confirmer."
                    review = null
                } else if (apply && checked != null) {
                    receipt.begin()?.let { attempt -> vm.applyLiveBudget(checked,
                        { receipt.failed(attempt, it) }, { receipt.saved(attempt) }) }
                } else {
                    vm.reviewLiveBudget(original, shown, captured.minutes, captured.basis, captured.clock, { if (owned()) error = it }) {
                        if (sourceMatches() && latestRequest === captured && latestProposal === shown) { review = it; error = null }
                    }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (owned()) { error = "Le calcul n'a pas abouti. La séance conservée n'a pas changé."; review = null }
            } finally { checking = false }
        }
    }
    FormDialog("Raccourcir la suite", { if (!busy && !receipt.pending && !checking) close() }, actions = {
        (receipt.error ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (checking || busy || receipt.pending) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (review != null) WideButton("Appliquer cette réduction", enabled,
            Modifier.testTag("live-budget-apply")) { confirm(true) }
        else if (proposal?.edits?.isNotEmpty() == true && request != null) WideButton("Revoir les changements", enabled,
            Modifier.testTag("live-budget-review")) { confirm(false) }
        TextButton({ if (!vm.busy.value && !receipt.pending && !checking) close() }, enabled = !busy && !receipt.pending && !checking,
            modifier = Modifier.fillMaxWidth().testTag("live-budget-cancel")) { Text("Garder la séance conservée") }
    }) {
        Column(Modifier.testTag("live-budget-sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Un budget explicite pour la suite", style = MaterialTheme.typography.titleLarge)
            Text("Le budget total part du début mesuré, pauses comprises. Un budget restant commence à ton clic sur Calculer ; le temps de revue en fait partie.")
            OutlinedTextField(text, { if (editable()) { text = it; reset() } }, enabled = enabled,
                label = { Text("Minutes disponibles") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("live-budget-minutes"))
            FilterChip(basisName == LiveBudgetBasis.TOTAL.name, { if (editable()) { basisName = LiveBudgetBasis.TOTAL.name; reset() } },
                enabled = enabled, label = { Text("Au total depuis le début") }, modifier = Modifier.testTag("live-budget-total"))
            FilterChip(basisName == LiveBudgetBasis.REMAINING.name, { if (editable()) { basisName = LiveBudgetBasis.REMAINING.name; reset() } },
                enabled = enabled, label = { Text("À partir du calcul") }, modifier = Modifier.testTag("live-budget-remaining"))
            val count = text.trim().toIntOrNull()
            val selected = LiveBudgetBasis.entries.firstOrNull { it.name == basisName }
            WideButton("Démarrer ce budget et calculer", enabled && count?.let(LiveBudgetAdaptation::validMinutes) == true && selected != null,
                Modifier.testTag("live-budget-calculate")) {
                if (editable() && latestRequest === renderedRequest && count != null && selected != null) {
                    request = LiveBudgetCalculation(count, selected, vm.activeSession.runtime.clock.now())
                    review = null
                }
            }
            if (sourceChanged && !receipt.pending && !receipt.saved) Text("La séance a changé. Ferme cette proposition puis rouvre-la depuis la séance actuelle.",
                color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("live-budget-source-changed"))
            if (request != null) {
                if (proposal == null) Text(calculation.error ?: "Calcul de la suite…")
                else {
                    proposal.factsFr.forEach { Text(it) }
                    proposal.unavailableFr?.let { Text(it, modifier = Modifier.testTag("live-budget-unavailable")) }
                }
            }
            review?.let { checked ->
                HorizontalDivider()
                Text("Avant de confirmer", style = MaterialTheme.typography.titleMedium)
                checked.summary.forEach { Text(it) }
                Text("Plan final complet", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("live-budget-final-plan"))
                checked.budget.finalPlan.steps.forEach { step ->
                    val exercise = vm.pack.exercises.firstOrNull { it.id == step.exercise }?.fr ?: "Mouvement non reconnu"
                    val status = when (step.id) {
                        in original.retired + checked.budget.edits.map { it.target } -> "Prescription remplacée, conservée dans l’historique"
                        in original.done -> "Étape terminée"
                        in original.skipped -> "Étape passée"
                        original.current -> "Étape en cours conservée"
                        else -> "Suite prescrite"
                    }
                    Text("$exercise · ${step.label()} · $status")
                }
            }
            Text("Rien n'est validé ni terminé par ce calcul. Les séries enregistrées et l'étape en cours restent conservées.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
