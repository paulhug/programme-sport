package com.programmesport

import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathProject

/** Read-only Assistant projection; contains neither the durable held document nor raw history.
 * current is a comparison projection when Health is withheld, never a substitute adopted path.
 */
data class AuthorizedAmbitionPath(
    val goal: Goal,
    val current: PathProject?,
    val before: SelfJournal?,
    val facts: PathFacts,
    val refusedProposalIds: Set<String>,
    val hasAdoptedPath: Boolean,
    val staleConfiguration: Boolean,
    /** The full adopted path cannot be assessed when any historical sporting input is withheld. */
    val healthSourcesWithheld: Boolean = false,
) {
    override fun toString() = "AuthorizedAmbitionPath(REDACTED)"
}
