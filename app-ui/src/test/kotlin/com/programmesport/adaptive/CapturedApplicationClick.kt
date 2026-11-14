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
