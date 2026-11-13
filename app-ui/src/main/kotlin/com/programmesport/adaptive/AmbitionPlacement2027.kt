package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.ActivityState
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.chemin.c6.PathPlacement
import com.programmesport.experience.actions.ActionView
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.ambition.AmbitionScenes
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class PlacementInput(val date: LocalDate, val time: LocalTime, val zoneId: String, val offset: Int?)

/** Content for the existing sheet host. Field changes discard review; only the host's P4 confirm can write.
 * No clock, availability solver, default time, rounded slot or automatic UTC offset lives in this view.
 */
@Composable
internal fun AmbitionPlacement2027(
    candidate: PathSessionCandidate,
    preparation: PathPlacement.Result?,
    action: ActionView?,
    reviewCurrent: Boolean,
    onPrepare: (String, LocalDate, LocalTime, String, Int?) -> Unit,
    onConfirm: () -> Unit,
    onDismissReview: () -> Unit,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    errorFr: String? = null,
    onPreview: ((PathSessionCandidate) -> Unit)? = null,
) {
    val writing = action?.phase == ActionPhase.WRITING
    BackHandler { if (!writing) onClose() }
    var timeText by rememberSaveable(candidate) { mutableStateOf("") }
    var dayConfirmed by rememberSaveable(candidate) { mutableStateOf(false) }
    var selectedOffset by rememberSaveable(candidate) { mutableStateOf<Int?>(null) }
    var submitted by remember(candidate) { mutableStateOf<PlacementInput?>(null) }
    var overlaps by remember(candidate) { mutableStateOf<List<Long>>(emptyList()) }
    val envelope = candidate.envelope
    val date = remember(envelope) { envelope?.civilDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
    val zone = remember(envelope) { envelope?.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } }
    val time = timeText.takeIf { it.matches(Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) }
        ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
    val input = if (date != null && zone != null && time != null && dayConfirmed)
        PlacementInput(date, time, zone.id, selectedOffset) else null
    val rejected = preparation as? PathPlacement.Result.Rejected
    LaunchedEffect(preparation, submitted) {
        if (rejected?.code == PathPlacement.Code.DST_OVERLAP && submitted != null && zone != null) {
            val source = submitted!!
            overlaps = rejected.candidateInstants.filter { at ->
                Instant.ofEpochMilli(at).atZone(zone).let { it.toLocalDate() == source.date && it.toLocalTime() == source.time }
            }.distinct()
        }
    }
    fun edited(clearOffsets: Boolean) {
        submitted = null
        if (clearOffsets) { overlaps = emptyList(); selectedOffset = null }
        onDismissReview()
    }
    val ready = (preparation as? PathPlacement.Result.Ready)?.review
    val intended = ready?.adoption?.activities?.singleOrNull()
    val sameReview = input != null && submitted == input && ready != null &&
        ready.candidate == candidate && ready.choice.civilDate == input.date && ready.choice.localTime == input.time &&
        ready.choice.zoneId == input.zoneId && ready.choice.offsetSeconds == input.offset &&
        intended != null && intended.state == ActivityState.PLANNED && intended.at == ready.startAt &&
        intended.targets == candidate.plan.steps && intended.carriedKg == candidate.carriedKg
    val mayConfirm = sameReview && reviewCurrent && !busy && errorFr == null && rejected == null
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)
        .testTag("ambition-placement"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FitText("Choisir un créneau", MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() })
        Text(candidate.plan.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("ambition-placement-session"))
        AmbitionScenes.carriedWeightFr(candidate.carriedKg)?.let {
            Text(it, modifier = Modifier.fillMaxWidth().testTag("ambition-placement-carried"))
        }
        if (date == null || zone == null || envelope == null) {
            Text("Cette séance a changé : relis-la avant de choisir l'heure.", Modifier.testTag("ambition-placement-invalid-envelope"))
        } else {
            OutlinedTextField(date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)), {},
                Modifier.fillMaxWidth().testTag("ambition-placement-date"), readOnly = true,
                label = { Text("Jour proposé") },
                supportingText = { Text("Pour un autre jour, retourne au chemin et demande une nouvelle lecture.") })
            if (zone.rules != ZoneId.systemDefault().rules)
                Text("Fuseau · ${zone.id}", Modifier.testTag("ambition-placement-zone"), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(dayConfirmed, enabled = !writing, role = Role.Checkbox) {
                if (!writing) { dayConfirmed = it; edited(clearOffsets = false) }
            }.semantics(mergeDescendants = true) { }.testTag("ambition-placement-confirm-date")) {
                Checkbox(dayConfirmed, null, enabled = !writing)
                Text("Je choisis ce jour pour cette séance", Modifier.weight(1f).padding(vertical = 12.dp))
            }
            Text("Environ ${envelope.estimatedMinutes} min.")
            Text(envelope.declaredBudgetMinutes?.let { "Ton temps disponible ce jour · $it min." }
                ?: "Ton temps disponible pour ce jour n'est pas indiqué.", Modifier.testTag("ambition-placement-budget"))
        }
        OutlinedTextField(timeText, {
            if (!writing) { timeText = it; edited(clearOffsets = true) }
        }, Modifier.fillMaxWidth().testTag("ambition-placement-time").semantics {
            if (timeText.isEmpty()) stateDescription = "Aucune heure choisie"
        }, enabled = !writing, singleLine = true, label = { Text("Heure de début") }, placeholder = { Text("HH:mm") },
            supportingText = { if (timeText.isNotEmpty() && time == null) Text("Indique une heure exacte au format HH:mm.") })
        if (overlaps.isNotEmpty() && zone != null && time != null) {
            Text("Cette heure existe deux fois. Choisis celle que tu souhaites.", style = MaterialTheme.typography.titleMedium)
            overlaps.forEach { at ->
                val civil = Instant.ofEpochMilli(at).atZone(zone)
                val offset = civil.offset.totalSeconds
                val label = placementOverlapLabel(civil.toLocalTime(), at == overlaps.minOrNull())
                OutlinedButton({ if (!writing) { selectedOffset = offset; edited(clearOffsets = false) } },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { selected = selectedOffset == offset }
                        .testTag("ambition-placement-offset-$offset"), enabled = !writing) { Text(if (selectedOffset == offset) "Choisi · $label" else label) }
            }
        }
        selectedOffset?.let { offset ->
            val at = zone?.let { actualZone -> overlaps.firstOrNull { Instant.ofEpochMilli(it).atZone(actualZone).offset.totalSeconds == offset } }
            if (at != null && time != null) Text("Heure choisie · ${placementOverlapLabel(time, at == overlaps.minOrNull())}",
                Modifier.testTag("ambition-placement-selected-offset"))
        }
        if (rejected != null) Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().testTag("ambition-placement-rejection").semantics { liveRegion = LiveRegionMode.Polite }) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ce créneau reste à revoir", style = MaterialTheme.typography.titleMedium)
                rejected.reasonsFr.forEach { Text(placementReasonText(it)) }
            }
        }
        errorFr?.let { Text(it, Modifier.testTag("ambition-placement-error").semantics { liveRegion = LiveRegionMode.Polite }) }
        onPreview?.let { preview ->
            TextButton({ if (!writing) preview(candidate) }, Modifier.heightIn(min = 48.dp).testTag("ambition-placement-preview"),
                enabled = !writing) { Text("Relire l'aperçu de séance") }
        }
        Button({
            val chosen = input
            if (chosen != null) { submitted = chosen; onPrepare(candidate.id, chosen.date, chosen.time, chosen.zoneId, chosen.offset) }
        }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-placement-prepare"), enabled = input != null && !busy && !writing) {
            Text(when { writing -> "Enregistrement du créneau…"; busy -> "Lecture du créneau en cours…"; else -> "Préparer le placement" })
        }
        if (action == null) Text("Rien n'est ajouté au planning avant ta validation.", Modifier.testTag("ambition-placement-guarantee"))
        if (ready != null && sameReview && action?.keptFr != "La séance reste exactement celle proposée.") Text("La séance reste exactement celle proposée.",
            Modifier.testTag("ambition-placement-one-planned"))
        if (action != null) {
            if (!mayConfirm && action.phase == com.programmesport.experience.actions.ActionPhase.PREPARED)
                Text("Le choix ou les faits doivent être relus avant de valider.", Modifier.testTag("ambition-placement-review-stale"))
            ActionCard2027(action, onConfirm, onDismissReview, onUndo,
                modifier = Modifier.testTag("ambition-placement-action"), confirmEnabled = mayConfirm)
            Text("Rien n'est ajouté au planning avant ta validation.", Modifier.testTag("ambition-placement-guarantee"))
        }
        TextButton({ if (!writing) onClose() }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-placement-close"),
            enabled = !writing) { Text("Retour sans placer la séance") }
    }
}

private fun placementOverlapLabel(time: LocalTime, earlier: Boolean): String =
    "${time.format(DateTimeFormatter.ofPattern("H 'h' mm", Locale.FRENCH))} (${if (earlier) "avant" else "après"} le passage à l'heure d'hiver)"

/** Translate existing rejection text only; its code and confirmation guard remain the model's. */
private fun placementReasonText(text: String): String = when (text) {
    "Cette heure existe deux fois ; choisir explicitement son décalage UTC." -> "Cette heure existe deux fois : choisis avant ou après le changement d'heure."
    "Cette séance et son enveloppe ne sont plus produites par le C4 courant." -> "Cette séance a changé : relis-la avant de choisir l'heure."
    "Le fuseau choisi doit être celui de l’enveloppe et des disponibilités canoniques." -> "Le fuseau doit correspondre au jour proposé et à tes disponibilités."
    "Recomposer le chemin pour un autre jour ; une enveloppe conditionnelle n’est pas déplacée implicitement." -> "Pour un autre jour, retourne au chemin et demande une nouvelle lecture."
    else -> text
}
