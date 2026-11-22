package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saved-route inventory is personal context too. A tool call alone does not authorize it. */
internal object AssistantOutdoorModelScope {
    private fun inventory(text: String) = Regex("^(?:(?:liste(?: moi)?|montre(?: moi)?|affiche(?: moi)?|quels sont|quelles sont|ou sont|donne moi) )?(?:tous |toutes )?mes (?:parcours|itineraires|trajets)(?: enregistres)?[?.! ]*$")
        .matches(AssistantSignals.flatten(text).trim())
    fun authorizedIds(text: String, selection: AssistantContextSelection?, routes: List<RunningRoute>): Set<String> {
        if (inventory(text)) return routes.map { it.id }.toSet()
        val routeQuestion = Regex("\\b(?:parcours|itineraire|trajet|route)\\b").containsMatchIn(AssistantSignals.flatten(text))
        return routes.filter { route ->
            route.id.isNotBlank() && (selection?.kind == "route" && selection.id == route.id ||
                routeQuestion && (Regex("(?<![A-Za-z0-9_-])${Regex.escape(route.id)}(?![A-Za-z0-9_-])").containsMatchIn(text) ||
                route.name.isNotBlank() && listOf("« ${route.name} »", "«${route.name}»", "\"${route.name}\"").any { it in text }))
        }.map { it.id }.toSet()
    }
    suspend fun read(repo: Repository, state: Snapshot, text: String, selection: AssistantContextSelection?,
        lease: AssistantCommitLease): List<RunningRoute> {
        // The dashboard Snapshot sent by the screen never carries route heads (EventDao.observeDashboard):
        // read the current ones, otherwise no saved route could ever be listed or selected.
        val known = state.entries.filter { it.kind == "route" }.ifEmpty { withContext(Dispatchers.IO) { repo.currentKinds(setOf("route")) } }
        val ids = authorizedIds(text, selection, Snapshot(known, true).routes)
        if (selection?.kind == "route") require(selection.id in ids) { "Le parcours choisi n’existe plus." }
        if (ids.isEmpty()) return emptyList()
        fun current() = repo.assistantCommitCurrent(lease)
        if (!current()) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        val rows = withContext(Dispatchers.IO) { repo.current() }
        if (!current()) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        val before = known.filter { it.entity in ids }.associateBy { it.entity }
        val after = rows.filter { it.kind == "route" && it.entity in ids }.associateBy { it.entity }
        require(before.keys == ids && before == after && before.values.none { it.deleted }) {
            "Le parcours choisi a changé ; relis sa source avant de l’expliquer."
        }
        // Current readers publish aggregate terrain/profile facts. Raw provider paths, notes and
        // waypoint labels are not model provenance; coordinates remain local typed geometry.
        return Snapshot(rows, true).routes.filter { it.id in ids }.map {
            it.copy(source = "Parcours canonique du journal local", sourceVersion = null, notes = emptyList())
        }
    }
}
