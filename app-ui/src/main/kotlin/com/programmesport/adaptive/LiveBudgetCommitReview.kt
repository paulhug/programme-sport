package com.programmesport.adaptive

import com.programmesport.LiveBudgetReview

/** Autorité transitoire uniquement en mémoire, liée aux têtes exactes du journal relu. */
data class LiveBudgetCommitReview(val budget: LiveBudgetReview, val revisions: Set<String>) {
    val summary: List<String> get() = budget.factsFr +
        "${budget.edits.size} changement(s), à appliquer ensemble après confirmation."
}
