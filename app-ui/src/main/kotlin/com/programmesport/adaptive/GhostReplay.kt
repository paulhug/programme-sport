package com.programmesport.adaptive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.GhostRace
import com.programmesport.outing.GhostReading
import com.programmesport.outing.GhostReference
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutingStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** « Refaire avec le fantôme » : le tracé à suivre et sa référence horodatée, prêts à être ouverts dans le planificateur. */
internal class GhostReplayPlan(val route: RunningRoute, val reference: GhostReference.Built) {
    override fun toString() = "GhostReplayPlan(route=${route.id}, trace=<masquée>)"
}

internal object GhostReplay {
    const val ROUTE_PREFIX = "ghost-"

    /**
     * Lit la trace enregistrée (hors fil principal : l'appelant est sur IO) et construit le tracé et la référence.
     * Null si la trace n'a pas assez de points horodatés. Rien n'est écrit : le magasin n'est lu que par ses accesseurs.
     */
    fun prepare(store: OutingStore, outingId: String, nowMs: Long): GhostReplayPlan? {
        val samples = store.readJournal(outingId)
        val marks = store.readMarks(outingId)
        val metadata = store.metadata(outingId)
        val built = GhostReference.build(samples, marks) ?: return null
        val (mode, travel) = when (metadata?.kind) {
            OutdoorKind.TRAIL -> RunMode.TRAIL to TravelMode.RUN
            OutdoorKind.WALK, OutdoorKind.HIKE -> RunMode.EASY to TravelMode.WALK
            OutdoorKind.BIKE, OutdoorKind.MTB, OutdoorKind.LONG_DISTANCE -> RunMode.EASY to TravelMode.BIKE
            else -> RunMode.EASY to TravelMode.RUN
        }
        val name = "Fantôme · " + (metadata?.title?.takeIf { it.isNotBlank() } ?: "ma sortie")
        val route = GhostReference.route(ROUTE_PREFIX + outingId, name, built, mode, travel, nowMs) ?: return null
        return GhostReplayPlan(route, built)
    }
}

/**
 * La référence fantôme de la session : EN MÉMOIRE seulement. Rien n'est écrit, elle disparaît avec le processus
 * et avec l'effacement des données.
 */
internal class GhostSession {
    class Held(val routeId: String, val race: GhostRace) {
        override fun toString() = "GhostSession.Held(routeId=$routeId)"
    }

    private val held = MutableStateFlow<Held?>(null)
    val current: StateFlow<Held?> = held.asStateFlow()

    fun hold(plan: GhostReplayPlan) {
        held.value = Held(plan.route.id, plan.reference.race())
    }

    fun clear() {
        held.value = null
    }
}

/**
 * Où en est la sortie en cours face au fantôme : distance parcourue et temps ACTIF du relevé en direct.
 * Null hors enregistrement, ou si la sortie affichée n'est pas celle lancée sur le tracé du fantôme.
 */
internal fun ghostReadingFor(held: GhostSession.Held?, view: OutdoorRecordedView): GhostReading? {
    if (held == null) return null
    if (view.phase != OutdoorRecordingPhase.RECORDING && view.phase != OutdoorRecordingPhase.PAUSED) return null
    if (view.metadata?.routeId != held.routeId) return null
    val report = view.report ?: return null
    if (!report.distanceM.isFinite() || report.distanceM < 0.0 || report.movingMs < 0) return null
    return held.race.read(report.distanceM, report.movingMs)
}

/** « Fantôme : +12 s » : vert si tu es en avance, rouge si tu es en retard ; le signe et la description disent la même chose. */
@Composable
internal fun GhostDelta2027(reading: GhostReading, modifier: Modifier = Modifier) {
    val ahead = reading.deltaSeconds > 0
    val behind = reading.deltaSeconds < 0
    val color = when {
        ahead -> Color(0xFF2E7D32)
        behind -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val state = when {
        ahead -> "En avance sur le fantôme"
        behind -> "En retard sur le fantôme"
        else -> "À la hauteur du fantôme"
    }
    Text(GhostReference.deltaLabel(reading.deltaSeconds), modifier.fillMaxWidth()
        .semantics { stateDescription = state; liveRegion = LiveRegionMode.Polite }.testTag("ghost-delta"),
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
}
