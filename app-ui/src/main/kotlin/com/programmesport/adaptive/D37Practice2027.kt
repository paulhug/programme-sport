package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.CivilInstant
import com.programmesport.chemin.c6.PathPlacement
import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Actual preparation flow: existing explicit P4 clock UI, then voluntary practice, then conditions review.
 * Saving conditions opens the canonical goal page; session placement still belongs to its usual P4 flow.
 */
@Composable
internal fun D37Practice2027(state: D37PracticeState,
    onChooseTime: (PathPlacement.Choice) -> Unit,
    onPrepareDescent: (PathPlacement.Choice, D37TechnicalDescentInput) -> Unit,
    onPrepareNight: (PathPlacement.Choice, D37NightInput) -> Unit,
    onInvalidateClock: () -> Unit, onDiscardReview: () -> Unit, onConfirm: () -> Unit,
    onClose: () -> Unit, onUndo: () -> Unit, clock: Clock = Clock.systemUTC()) {
    BackHandler(onBack = onClose)
    val candidate = state.candidate
    if (candidate == null) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (state.busy) "Lecture de la sortie…" else state.errorFr ?: "Cette sortie n'est plus disponible.")
            TextButton(onClose) { Text("Retour") }
        }
        return
    }
    val ready = (state.clockResult as? PathPlacement.Result.Ready)?.review
    if (ready == null) {
        // Reuse all existing civil-time, gap and repeated-hour controls without another parser or implicit offset.
        AmbitionPlacement2027(candidate, state.clockResult, null, false,
            { _, date, time, zone, offset -> onChooseTime(PathPlacement.Choice(date, time, zone, clock.millis(), offset)) },
            {}, onInvalidateClock, onClose, onUndo, busy = state.busy, errorFr = state.errorFr)
        return
    }
    var kind by remember(candidate, state.project?.canonicalRevision) { mutableStateOf<D37PracticeKind?>(null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp).testTag("d37-practice-flow"),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(candidate.plan.name, style = MaterialTheme.typography.headlineSmall)
        Text(d37ClockLabel(ready))
        TextButton(onInvalidateClock, enabled = !state.busy) { Text("Changer l'heure") }
        state.errorFr?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.action == null) {
            state.kinds.forEach { offered ->
                FilterChip(kind == offered, { kind = offered; onDiscardReview() }, { Text(when (offered) {
                    D37PracticeKind.TECHNICAL_DESCENT -> "Pratiquer la descente"
                    D37PracticeKind.NIGHT -> "Répéter de nuit"
                }) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !state.busy)
            }
            if (state.kinds.isEmpty()) Text("Cette ambition n'a pas de pratique de descente ou de nuit comprise et confirmée.")
            when (kind) {
                D37PracticeKind.TECHNICAL_DESCENT -> D37TechnicalDescent2027(candidate, state.project!!.canonicalRevision,
                    onDiscardReview, { onPrepareDescent(ready.choice, it) }, onClose)
                D37PracticeKind.NIGHT -> D37NightChecklist2027(candidate, state.project!!.canonicalRevision, ready.startAt,
                    onDiscardReview, { onPrepareNight(ready.choice, it) }, onClose)
                null -> Unit
            }
        } else {
            state.report?.notes?.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            ActionCard2027(state.action, onConfirm, onDiscardReview, onUndo,
                confirmEnabled = !state.busy && state.errorFr == null, modifier = Modifier.testTag("d37-practice-review"))
        }
        TextButton(onClose, enabled = !state.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Retour à la sortie") }
    }
}

private fun d37ClockLabel(review: PathPlacement.Review): String {
    val choice = review.choice
    val zone = ZoneId.of(choice.zoneId)
    val date = choice.civilDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH))
    val time = choice.localTime.format(DateTimeFormatter.ofPattern("H 'h' mm", Locale.FRENCH))
    val resolution = CivilInstant.resolve(choice.civilDate, choice.localTime.hour * 60 + choice.localTime.minute, zone)
    val occurrence = if (resolution is CivilInstant.Resolution.Ambiguous)
        if (review.startAt == resolution.earlier) " · première occurrence" else " · deuxième occurrence" else ""
    val labelZone = if (zone.rules == ZoneId.systemDefault().rules) "" else " · ${zone.id}"
    return "Sortie du $date à $time$occurrence$labelZone"
}
