package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ProactiveCoachReview(val intent: AssistantExecutableIntent.NextSession,
    val owner: String, val lease: AssistantCommitLease)

/** The card and chat re-resolve the same closed intent against a fresh journal before review. */
internal suspend fun prepareProactiveCoachReview(vm: AppModel, shown: ProactiveCoachProposal,
    isVisible: () -> Boolean, navigate: (AssistantNavigation) -> Unit, openWeekReview: (() -> Unit)? = null): ProactiveCoachReview? {
    require(isVisible() && vm.assistantPending.value == null) { "Une autre demande est en cours. Réessaie après sa réponse." }
    val owner = vm.assistantConversation.value
    val lease = vm.repo.beginAssistantCommit(owner, send = false)
    var retained = false
    try {
        val fresh = withContext(Dispatchers.IO) { Snapshot(vm.repo.current(), true) }
        val world = withContext(Dispatchers.Default) { assistantWorld(fresh, vm.pack, System.currentTimeMillis()) }
        require(isVisible() && vm.assistantConversation.value == owner && vm.repo.assistantCommitCurrent(lease)) {
            "Cette suggestion n’appartient plus à l’écran ouvert."
        }
        require(world.journalRevisions.toSet() == shown.heads) { "Le journal a changé. Relis la nouvelle suggestion." }
        val current = requireNotNull(withContext(Dispatchers.Default) {
            ProactiveCoachFacts.of(world, shown.id.takeIf { it.startsWith("after:") }?.removePrefix("after:"))
        }) { "Cette suggestion n’est plus disponible." }
        require(current.id == shown.id && current.day == shown.day && current.zone == shown.zone &&
            current.resolution.actionBinding() == shown.resolution.actionBinding()) {
            "La situation a changé. Relis la nouvelle suggestion."
        }
        require(isVisible() && vm.assistantConversation.value == owner && vm.repo.assistantCommitCurrent(lease) &&
            vm.assistantPending.value == null) { "La suggestion ou la demande en cours a changé." }
        when (val intent = requireNotNull(current.resolution.intent)) {
            is AssistantExecutableIntent.NextSession -> {
                retained = true
                return ProactiveCoachReview(intent, owner, lease)
            }
            is AssistantExecutableIntent.Capability -> {
                val result = withContext(Dispatchers.Default) { CapabilityUi.invoke(intent.request, fresh, vm.pack) }
                require(isVisible() && vm.assistantConversation.value == owner && vm.repo.assistantCommitCurrent(lease)) {
                    "Cette suggestion n’appartient plus à l’écran ouvert."
                }
                presentAssistantCapability(intent.request, result, navigate, openWeekReview,
                    { vm.prepareCapabilityAction(it) }, { vm.message.value = it })
            }
            else -> error("Cette suggestion doit être relue avant de proposer une action.")
        }
        return null
    } finally { if (!retained) vm.repo.closeAssistantCommit(lease) }
}

@Composable
internal fun ProactiveCoachReviewHost(vm: AppModel, review: ProactiveCoachReview,
    dismiss: () -> Unit, started: () -> Unit) {
    key(review.owner, review.lease) {
        AssistantIntentReviewLease(vm, review.owner, review.lease, dismiss, privateData = true) { isCurrent ->
            AssistantNextSessionSheet(vm, review.intent, dismiss, started, isCurrent)
        }
    }
}
