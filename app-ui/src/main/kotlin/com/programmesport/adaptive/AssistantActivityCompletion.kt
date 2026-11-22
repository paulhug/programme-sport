package com.programmesport.adaptive

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Private RAM source and ownership. Neither prescriptions nor a display copy become a CAS source. */
internal data class AssistantActivityCompletion(val draft: PlannedActivityRealization.Draft,
    val owner: AssistantInputOwnership.Owner, val lease: AssistantCommitLease) {
    override fun toString() = "AssistantActivityCompletion(REDACTED)"
}

@Composable internal fun AssistantActivityCompletionHost(vm: AppModel, state: Snapshot,
    request: AssistantActivityCompletion, isCurrent: () -> Boolean, dismiss: () -> Unit, openSaved: (String) -> Unit) {
    val source = request.draft.source
    var closed by remember(request) { mutableStateOf(false) }
    var saved by remember(request) { mutableStateOf<Activity?>(null) }
    var acknowledged by remember(request) { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val lock by rememberUpdatedState(LocalAppLock.current)
    val inputAllowed = LocalAssistantInputEnabled.current
    fun active() = !closed && isCurrent() && vm.repo.assistantCommitCurrent(request.lease)
    fun visible() = active() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && lock?.state?.locked != true && inputAllowed()
    fun close() { closed = true; dismiss() }
    val window = LocalContext.current.healthActivity()?.window
    DisposableEffect(request, window) {
        val release = HealthWindowPrivacy.acquire(window)
        onDispose { closed = true; release(); vm.repo.closeAssistantCommit(request.lease) }
    }
    val allowed = active()
    LaunchedEffect(allowed) { if (!allowed) close() }
    if (!allowed) return
    val value = saved
    LaunchedEffect(acknowledged, value, lifecycleState, lock?.state?.locked) {
        if (!acknowledged || value == null || !visible()) return@LaunchedEffect
        try {
            val rows = withContext(Dispatchers.IO) { vm.repo.current() }
            if (!visible()) return@LaunchedEffect
            val actual = Snapshot(rows, true).activities.singleOrNull { it.id == value.id }
            if (actual != value) {
                vm.message.value = "La réalisation a été enregistrée, puis sa fiche a changé. Ouvre la version actuelle dans le journal."
                close(); return@LaunchedEffect
            }
            val rendered = withTimeoutOrNull(5000) {
                vm.state.first { !visible() || it.activities.singleOrNull { activity -> activity.id == value.id } == value }
            }
            if (!visible()) return@LaunchedEffect
            if (rendered != null) { close(); openSaved(value.id) }
            else {
                vm.message.value = "Réalisation enregistrée sur cet appareil. Ouvre sa fiche depuis le journal pour consulter le bilan."
                close()
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            if (visible()) {
                vm.message.value = "Réalisation enregistrée ; la fiche ne peut pas être relue maintenant. Rouvre-la depuis le journal."
                close()
            }
        }
    }
    if (acknowledged) CircularProgressIndicator(Modifier.testTag("assistant-completion-readback"))
    else key(request) {
        ActivityFormWithReceipt(initial = request.draft.initial,
            current = state.activities.singleOrNull { it.id == source.id && it.state == ActivityState.PLANNED }, history = state.activities,
            canonicalSource = source, courseOptions = vm::activityCourseChoices,
            dismiss = { if (active()) { if (saved == null) close() else acknowledged = true } },
            save = { expected, entered, failed, accepted ->
                if (!visible()) failed("Cette saisie appartient à un autre contexte. Reprends depuis l’activité prévue.")
                else if (expected == null || expected.id != source.id || expected.state != ActivityState.PLANNED || entered.id != source.id || entered.state != ActivityState.COMPLETED)
                    failed("Relis l’activité encore prévue avant de confirmer sa réalisation.")
                else vm.saveActivity(expected, entered,
                    onError = failed,
                    onSaved = { if (active()) saved = entered; accepted() })
            })
    }
}
