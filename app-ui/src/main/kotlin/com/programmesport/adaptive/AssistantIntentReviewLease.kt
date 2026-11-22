package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.programmesport.AssistantCommitLease

internal data class AssistantReviewedIntent<T>(val intent: T, val lease: AssistantCommitLease, val requestToken: Any? = null,
    val outdoorCurrent: (() -> Boolean)? = null, val validateOutdoor: (suspend () -> Boolean)? = null)

/** Reuses the existing volatile erasure ticket; no review can outlive its conversation. */
@Composable
internal fun AssistantIntentReviewLease(vm: AppModel, owner: String, lease: AssistantCommitLease,
    invalid: () -> Unit, privateData: Boolean = false, requestToken: Any? = null,
    content: @Composable (() -> Boolean) -> Unit) {
    DisposableEffect(lease) { onDispose { vm.repo.closeAssistantCommit(lease) } }
    val revision by vm.assistantTurns.collectAsState()
    val currentConversation by vm.assistantConversation.collectAsState()
    val currentRequest = vm.assistantStopAction
    val current = remember(owner, lease, revision, currentConversation, currentRequest, requestToken) {
        currentConversation == owner && vm.repo.assistantCommitCurrent(lease) &&
            (requestToken == null || requestToken === currentRequest)
    }
    val window = LocalContext.current.healthActivity()?.window
    DisposableEffect(window, current, privateData) {
        val release = if (current && privateData) HealthWindowPrivacy.acquire(window) else ({})
        onDispose { release() }
    }
    if (!current) {
        LaunchedEffect(lease) { invalid() }
    } else content { vm.assistantConversation.value == owner && vm.repo.assistantCommitCurrent(lease) &&
        (requestToken == null || requestToken === vm.assistantStopAction) }
}
