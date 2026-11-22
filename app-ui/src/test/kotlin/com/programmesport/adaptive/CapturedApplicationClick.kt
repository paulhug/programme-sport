package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction

/**
 * Snapshot the application callback while its button still exists, for delayed-callback tests.
 * Compose's semantic click captures a mutable AbstractClickableNode: after recomposition it
 * invokes the NEW callback, and after disposal its click sound requires a detached local.
 * Neither exercises the old application's ownership guard. Copy its onClick now instead.
 * This deliberately narrow reflection matches the pinned Compose implementation and fails
 * loudly if that implementation changes; normal user clicks must still use performClick().
 */
internal fun SemanticsNodeInteraction.captureApplicationClick(): () -> Unit {
    val semanticClick = requireNotNull(assertHasClickAction().fetchSemanticsNode()
        .config[SemanticsActions.OnClick].action)
    val clickableClass = Class.forName("androidx.compose.foundation.AbstractClickableNode")
    val capturedNodeField = semanticClick.javaClass.declaredFields.single {
        clickableClass.isAssignableFrom(it.type)
    }.apply { isAccessible = true }
    val node = capturedNodeField.get(semanticClick)
    val callback = clickableClass.getDeclaredField("onClick").apply { isAccessible = true }.get(node)
    @Suppress("UNCHECKED_CAST")
    return callback as () -> Unit
}

/** [captureApplicationClick] with the semantic action's `() -> Boolean` shape used by older delayed-callback tests. */
internal fun SemanticsNodeInteraction.capturedClick(): () -> Boolean = captureApplicationClick().let { callback -> { callback(); true } }

/**
 * The capability a reviewed Assistant turn actually prepares: its review action is bound to the locally verified
 * intent (AssistantIntentOrchestrator), which the screen executes before preparing the confirmation.
 */
internal suspend fun reviewedCapability(repo: com.programmesport.Repository, pack: com.programmesport.Pack,
    turn: com.programmesport.AssistantTurn): com.programmesport.CapabilityResult {
    val world = assistantWorld(Snapshot(repo.current(), true), pack, System.currentTimeMillis())
    val resolution = requireNotNull(AssistantIntentOrchestrator.resolve(turn.userText,
        com.programmesport.AssistantModelPrivacy.world(world), turn.selectedContext))
    org.junit.Assert.assertTrue("the review action is bound to this intent",
        turn.actions.any { it.kind == com.programmesport.AssistantActions.REVIEW && it.target == resolution.actionBinding() })
    val intent = resolution.intent as AssistantExecutableIntent.Capability
    return com.programmesport.CapabilityCatalog.execute(intent.request,
        com.programmesport.CapabilityContext(world, com.programmesport.CapabilityCaller.INTERFACE, turn.userText))
}
