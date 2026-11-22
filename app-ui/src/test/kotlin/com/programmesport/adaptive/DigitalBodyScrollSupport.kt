package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule

private val bodyReading = SemanticsMatcher("canonical body reading") {
    val tag = it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
    tag != null && tag.startsWith("body-region-") && !tag.startsWith("body-region-change-") &&
        it.config.getOrElseNullable(SemanticsProperties.Role) { null } == androidx.compose.ui.semantics.Role.Button &&
        SemanticsActions.OnClick in it.config
}

private fun ComposeContentTestRule.awaitBodyReading() = awaitOrDump("body readings after the first drawn frame") {
    val facts = onAllNodesWithTag("body-summary", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
        onAllNodesWithTag("body-empty", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    facts && onAllNodesWithTag("body-details").fetchSemanticsNodes().isNotEmpty()
}

/** Reach the same controls and rows through their real scrolling container. */
internal fun ComposeContentTestRule.revealBodyTag(tag: String) {
    if ((!tag.startsWith("body-") && !tag.startsWith("digital-body-")) || tag.startsWith("body-share-")) return
    val roots = onAllNodesWithTag("digital-body").fetchSemanticsNodes()
    if (roots.isEmpty()) return
    check(roots.size == 1)
    if (SemanticsActions.ScrollToIndex !in roots.single().config) return // The demands view uses a regular scroll column.
    val list = onNodeWithTag("digital-body")
    list.performScrollToIndex(0)
    if (tag !in setOf("body-summary", "body-empty", "body-layer-title", "digital-body-figure", "digital-body-no-figure")) {
        awaitOrDump("deferred body controls") {onAllNodesWithTag("body-details").fetchSemanticsNodes().isNotEmpty()}
    }
    if (tag.startsWith("body-region-") || tag == "body-open-thread" || tag == "body-share") {
        awaitBodyReading()
        val row = if (tag.startsWith("body-region-change-")) tag.replaceFirst("body-region-change-", "body-region-") else tag
        list.performScrollToNode(hasTestTag(row))
    }
}

internal fun ComposeContentTestRule.revealFirstBodyReading() {
    onNodeWithTag("digital-body").performScrollToIndex(0)
    awaitBodyReading()
    onNodeWithTag("digital-body").performScrollToNode(bodyReading)
}

/** Absence must hold across the whole list, including rows not initially composed. */
internal fun ComposeContentTestRule.assertNoBodyNodes(matcher: SemanticsMatcher) {
    val list = onNodeWithTag("digital-body")
    list.performScrollToIndex(0)
    awaitBodyReading()
    for (page in 0 until 40) {
        onAllNodes(matcher, useUnmergedTree = true).assertCountEquals(0)
        val viewport = list.fetchSemanticsNode().boundsInRoot
        val endVisible = onAllNodesWithTag("body-open-thread").fetchSemanticsNodes().any {
            val bounds = it.boundsInRoot
            bounds.bottom > bounds.top && bounds.bottom > viewport.top && bounds.top < viewport.bottom
        }
        if (endVisible) {
            list.performScrollToIndex(0)
            return
        }
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, (viewport.bottom - viewport.top) * .7f) }
        waitForIdle()
    }
    throw AssertionError("Body history footer was not reachable while checking all readings")
}
