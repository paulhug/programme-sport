package com.programmesport.adaptive

import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.programmesport.D37PracticeTexts
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.chemin.c5.NightRehearsal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class D37NightInput(val routeId: String, val nightOf: LocalDate,
    val checklist: NightRehearsal.Checklist, val fatigue: NightRehearsal.Fatigue?)

/** Voluntary input only. Host invalidates any previous P4 review on change; this component never writes. */
@Composable
internal fun D37NightChecklist2027(candidate: PathSessionCandidate, canonicalRevision: String, startAt: Long,
    onInvalidateReview: () -> Unit,
    onChooseNight: (D37NightInput) -> Unit,
    onKeepDay: () -> Unit) {
    var checks by remember(candidate, canonicalRevision, startAt) { mutableStateOf(NightRehearsal.Checklist()) }
    var fatigue by remember(candidate, canonicalRevision, startAt) { mutableStateOf<NightRehearsal.Fatigue?>(null) }
    var route by remember(candidate, canonicalRevision, startAt) { mutableStateOf("") }
    var nightOf by remember(candidate, canonicalRevision, startAt) { mutableStateOf<LocalDate?>(null) }
    val zone = candidate.envelope?.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
    val startDay = zone?.let { Instant.ofEpochMilli(startAt).atZone(it).toLocalDate() }
    LaunchedEffect(candidate, canonicalRevision, startAt) { onInvalidateReview() }
    Column(Modifier.fillMaxWidth().testTag("d37-night-checklist"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Répéter cette sortie de nuit", style = MaterialTheme.typography.titleMedium)
        Text("La durée et l'intensité de ta sortie facile restent les mêmes.")
        OutlinedTextField(route, { if (it.length <= 200) { route = it; onInvalidateReview() } },
            label = { Text("Nom ou repère de l'itinéraire déjà connu") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("d37-night-route"))
        Text("À quelle nuit appartient ton départ ?")
        startDay?.let { civilDay -> listOf(civilDay.minusDays(1), civilDay).forEach { day ->
            FilterChip(nightOf == day, { nightOf = day; onInvalidateReview() },
                { Text("Nuit du ${day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH))}") },
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-night-date-$day"))
        } } ?: Text("Relis le jour et le fuseau de la sortie avant de choisir sa nuit.")
        val values = listOf(checks.lightsCharged, checks.routeDoneByDay, checks.contactAndReturnTime, checks.warmClothing)
        D37PracticeTexts.nightChecklist.forEachIndexed { index, label ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = values[index] == true, role = Role.Checkbox) { value ->
                checks = when (index) {
                    0 -> checks.copy(lightsCharged = value)
                    1 -> checks.copy(routeDoneByDay = value)
                    2 -> checks.copy(contactAndReturnTime = value)
                    else -> checks.copy(warmClothing = value)
                }
                onInvalidateReview()
            }.semantics { stateDescription = if (values[index] == true) "confirmé" else "non confirmé" }
                .testTag("d37-night-check-$index"), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(values[index] == true, onCheckedChange = null)
                Text(label, Modifier.weight(1f))
            }
        }
        Text("Comment te sens-tu ?", style = MaterialTheme.typography.labelLarge)
        Column {
            listOf(NightRehearsal.Fatigue.NOT_STRONG to "Pas de fatigue forte",
                NightRehearsal.Fatigue.STRONG to "Fatigue forte",
                NightRehearsal.Fatigue.UNKNOWN to "Je ne sais pas").forEach { (value, label) ->
                FilterChip(fatigue == value, { fatigue = value; onInvalidateReview() }, { Text(label) },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-night-fatigue-${value.name.lowercase()}"))
            }
        }
        if (fatigue == NightRehearsal.Fatigue.STRONG) Text("La proposition de nuit est retirée, sans jugement.")
        Button({ onChooseNight(D37NightInput(route.trim(), requireNotNull(nightOf), checks, fatigue)) },
            enabled = checks.complete && fatigue != NightRehearsal.Fatigue.STRONG && route.isNotBlank() && nightOf != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-night-choose")) { Text("Relire cette pratique") }
        Text(D37PracticeTexts.NIGHT_INCOMPLETE, style = MaterialTheme.typography.bodySmall)
        TextButton({ checks = NightRehearsal.Checklist(); nightOf = null; route = ""; onInvalidateReview(); onKeepDay() },
            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("d37-night-day")) { Text("Garder la sortie de jour") }
    }
}
