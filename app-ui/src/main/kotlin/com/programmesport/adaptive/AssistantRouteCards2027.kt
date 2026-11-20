@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.programmesport.adaptive

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.RouteProposal
import java.util.Locale

/**
 * Les itinéraires proposés par l'Assistant, rattachés à leur tour. Mémoire de session : rien n'est écrit
 * dans le journal ; après un redémarrage, le texte de la réponse reste, les cartes non.
 */
internal object AssistantRouteMemory {
    val byTurn = mutableStateMapOf<String, List<RouteProposal>>()
    fun remember(turnId: String, routes: List<RouteProposal>) { if (routes.isNotEmpty()) byTurn[turnId] = routes }

    /**
     * La géométrie complète des propositions de la session (le fil ne garde que 200 points) : 24 tracés au plus, les plus
     * récemment touchés. Mémoire vive seulement, jamais écrite.
     */
    private val full = object : LinkedHashMap<String, List<com.programmesport.GeoPoint>>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<com.programmesport.GeoPoint>>?) = size > 24
    }
    @Synchronized fun keepGeometry(id: String, points: List<com.programmesport.GeoPoint>) { if (points.size >= 2) full[id] = points }
    @Synchronized fun geometry(id: String): List<com.programmesport.GeoPoint>? = full[id]

    /** Un parcours affichable sur la carte à partir d'une proposition (tracé complet s'il est en mémoire, sinon réduit ; non enregistré). */
    fun asRoute(r: RouteProposal): com.programmesport.RunningRoute? {
        val points = geometry(r.id) ?: r.points
        if (points.size < 2) return null
        return com.programmesport.RunningRoute(
        id = r.id, name = (r.stage?.let { "Jour $it · " } ?: "") + r.titleFr, origin = points.first(), points = points,
        distanceM = r.distanceM, requestedDistanceM = null, durationEstimateSeconds = r.durationMin?.times(60), ascentM = r.ascentM,
        mode = com.programmesport.RunMode.TRAIL, source = "Assistant · OpenStreetMap", computedAt = System.currentTimeMillis(),
        notes = r.warningsFr)
    }
}

internal fun routeKmFr(m: Double): String =
    if (m < 10_000) String.format(Locale.FRANCE, "%.1f km", m / 1000) else "${Math.round(m / 1000)} km"

internal fun routeDurationFr(min: Int): String = if (min < 60) "$min min" else "${min / 60} h ${"%02d".format(min % 60)}"

/** Les cartes d'itinéraire sous une réponse : côte à côte pour des variantes, en colonne pour un trek par étapes. */
@Composable
internal fun AssistantRouteCards2027(routes: List<RouteProposal>, onOpen: (RouteProposal) -> Unit) {
    if (routes.isEmpty()) return
    val trek = routes.any { it.stage != null }
    if (trek) {
        Column(Modifier.fillMaxWidth().testTag("assistant-trek"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val total = routes.sumOf { it.distanceM }
            val ascent = routes.mapNotNull { it.ascentM }.takeIf { it.size == routes.size }?.sum()
            Text("${routes.size} étapes · ${routeKmFr(total)}" + (ascent?.let { " · ${Math.round(it)} m D+" } ?: ""),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            routes.sortedBy { it.stage }.forEach { RouteCard(it, Modifier.fillMaxWidth(), onOpen) }
        }
    } else {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("assistant-routes"),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            routes.forEach { RouteCard(it, if (routes.size == 1) Modifier.fillMaxWidth() else Modifier.width(260.dp), onOpen) }
        }
    }
}

@Composable
private fun RouteCard(r: RouteProposal, modifier: Modifier, onOpen: (RouteProposal) -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(22.dp), color = c.surfaceContainer, modifier = modifier.testTag("assistant-route-${r.id}")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (r.points.size >= 2) TraceThumb2027(listOf(r.points), c.primary, height = 120.dp, onOpen = { onOpen(r) })
            Text((r.stage?.let { "Jour $it · " } ?: "") + r.titleFr, style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val facts = listOfNotNull(
                r.distanceM.takeIf { it > 0 }?.let(::routeKmFr),
                r.ascentM?.let { "${Math.round(it)} m D+" },
                r.durationMin?.let { com.programmesport.PaceFormat.duration(it * 60L) },
                r.practiceFr,
            )
            if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            r.endFr?.let { Text("Arrivée : $it", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            r.warningsFr.forEach { w ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.Icon(SportIcons.Warning, null, androidx.compose.ui.Modifier.padding(top = 2.dp).size(16.dp), tint = c.tertiary)
                    Text(w, style = MaterialTheme.typography.bodySmall)
                }
            }
            FilledTonalButton({ onOpen(r) }, Modifier.testTag("assistant-route-open-${r.id}")) { Text("Ouvrir sur la carte") }
        }
    }
}

/** Relances sous des propositions d'itinéraire : on affine sans retaper une phrase. */
@Composable
internal fun AssistantRouteFollowUps2027(trek: Boolean, ask: (String, String) -> Unit) {
    val chips = if (trek) listOf(
        "Étapes plus courtes" to "Refais ce trek avec des étapes plus courtes.",
        "Météo des étapes" to "Donne la météo de chaque étape de ce trek.",
        "Liste de matériel" to "Fais-moi la liste de matériel pour ce trek, en tenant compte des refuges et de l'eau.",
    ) else listOf(
        "Plus court" to "Propose une variante plus courte de ce parcours.",
        "Plus long" to "Propose une variante plus longue de ce parcours.",
        "Plus nature" to "Propose une variante avec plus de sentiers et moins de routes.",
        "En vélo" to "Propose la même chose à vélo.",
        "Météo" to "Quelle météo pour faire ce parcours aujourd'hui ?",
    )
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().testTag("assistant-route-followups"),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        chips.forEach { (label, question) ->
            androidx.compose.material3.SuggestionChip({ ask(label, question) }, label = { Text(label) })
        }
    }
}
