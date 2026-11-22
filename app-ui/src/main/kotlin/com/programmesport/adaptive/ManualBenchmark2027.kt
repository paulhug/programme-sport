package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.c5.D37PersonalDescent
import com.programmesport.chemin.c5.D38PersonalLoadedWalk
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** A reported measurement, not a fabricated guided test, activity or prescription. */
@Composable
internal fun ManualBenchmark2027(
    protocol: TestProtocol,
    results: List<TestResult>,
    controller: ManualBenchmarkController,
    focusedResult: String? = null,
    back: () -> Unit,
    onSaved: (TestResult) -> Unit = {},
) {
    var value by remember(controller) { mutableStateOf("") }
    var submax by remember(controller) { mutableStateOf(ManualProtocolConditions(com.programmesport.chemin.c5.D35PushupSubmax.ID)) }
    var day by remember(controller) { mutableStateOf("") }
    var time by remember(controller) { mutableStateOf("") }
    var side by remember(controller) { mutableStateOf<String?>(null) }
    var surface by remember(controller) { mutableStateOf("") }
    var terrain by remember(controller) { mutableStateOf("") }
    var modality by remember(controller) { mutableStateOf<String?>(null) }
    var segment by remember(controller) { mutableStateOf("") }
    var segmentDirection by remember(controller) { mutableStateOf<String?>(null) }
    var poles by remember(controller) { mutableStateOf<Boolean?>(null) }
    var carriedKg by remember(controller) { mutableStateOf("") }
    var effort by remember(controller) { mutableStateOf("") }
    var ascent by remember(controller) { mutableStateOf("") }
    var weather by remember(controller) { mutableStateOf("") }
    var warmed by remember(controller) { mutableStateOf(false) }
    var respected by remember(controller) { mutableStateOf(false) }
    var review by remember(controller) { mutableStateOf<ManualBenchmarkReview?>(null) }
    var saved by remember(controller) { mutableStateOf<TestResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val zone = controller.zone
    var selectedOffset by remember(controller) { mutableStateOf<Int?>(null) }
    val overlap = runCatching {
        val date = LocalDate.parse(day)
        val localTime = LocalTime.parse(time)
        CivilInstant.resolve(date, localTime.hour * 60 + localTime.minute, zone) as? CivilInstant.Resolution.Ambiguous
    }.getOrNull()
    DisposableEffect(controller) { onDispose { controller.discard() } }
    androidx.activity.compose.BackHandler(busy) { }
    fun changed() { controller.discard(); review = null; error = null; saved = null }
    fun conditions() = when (protocol.id) {
        com.programmesport.chemin.c5.D35PushupSubmax.ID -> submax.copy(variant = submax.variant?.trim(), amplitude = submax.amplitude?.trim(), margin = submax.margin?.trim())
        "split_longitudinal_gap" -> ManualProtocolConditions(protocol.id, axis = "flexion", side = side, surface = surface.trim())
        "split_straddle_gap" -> ManualProtocolConditions(protocol.id, axis = "abduction", surface = surface.trim())
        "side_plank_hold" -> ManualProtocolConditions(protocol.id, side = side)
        "squat_bodyweight_max" -> ManualProtocolConditions(protocol.id)
        "run_continuous_minutes" -> ManualProtocolConditions(protocol.id, terrain = terrain.trim())
        "ascent_rate_segment" -> ManualProtocolConditions(protocol.id, modality = modality, segmentId = segment.trim(),
            ascentM = ascent.trim().replace(',', '.').toDoubleOrNull(), weather = weather.trim())
        D37PersonalDescent.ID -> ManualProtocolConditions(protocol.id, segmentId = segment.trim(),
            weather = weather.takeIf { it.isNotBlank() }, segmentDirection = segmentDirection, poles = poles)
        D38PersonalLoadedWalk.ID -> ManualProtocolConditions(protocol.id, segmentId = segment.trim(),
            carriedKg = carriedKg.trim().replace(',', '.').toDoubleOrNull())
        else -> ManualProtocolConditions(protocol.id)
    }

    Page(protocol.name, "Relève une mesure réellement faite, puis confirme son enregistrement.") {
        Secondary("Retour") { if (!busy) back() }
        focusedResult?.let { id -> results.singleOrNull { it.id == id && it.protocol == protocol.id }?.let { result ->
            Text("Résultat choisi", style = MaterialTheme.typography.titleMedium)
            Text(if (result.version == protocol.version) "${manualBenchmarkValueFr(result.value)} ${protocol.unit}" else "Valeur de l'ancienne version : ${manualBenchmarkValueFr(result.value)}")
            Text("Version ${result.version}")
        } }
        Text(protocol.instruction, Modifier.testTag("manual-benchmark-instruction"))
        Text(protocol.warmup)
        Text("Version ${protocol.version}", style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(value, { value = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-value"),
            enabled = !busy, label = { Text("Valeur mesurée · ${protocol.unit}") }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(day, { day = it; selectedOffset = null; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-day"),
            enabled = !busy, label = { Text("Date de mesure · AAAA-MM-JJ") }, singleLine = true)
        OutlinedTextField(time, { time = it; selectedOffset = null; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-time"),
            enabled = !busy, label = { Text("Heure de mesure · HH:mm") }, supportingText = { Text("Fuseau utilisé pour cette mesure : ${zone.id}", Modifier.testTag("manual-benchmark-zone")) }, singleLine = true)
        overlap?.let { repeated ->
            Text("Cette heure a eu lieu deux fois. Quel décalage correspond à ta mesure ?")
            listOf(repeated.earlier, repeated.later).forEach { at ->
                val offset = zone.rules.getOffset(Instant.ofEpochMilli(at))
                FilterChip(selectedOffset == offset.totalSeconds, { selectedOffset = offset.totalSeconds; changed() },
                    { Text("${time} · UTC${offset.id}") }, enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("manual-benchmark-offset-${offset.totalSeconds}"))
            }
        }
        if (protocol.id in setOf("split_longitudinal_gap", "side_plank_hold")) {
            Text(if (protocol.id == "split_longitudinal_gap") "Jambe placée devant" else "Côté mesuré")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("left" to "Gauche", "right" to "Droit").forEach { (key, label) ->
                    FilterChip(side == key, { side = key; changed() }, { Text(label) }, enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("manual-benchmark-side-$key"))
                }
            }
        }
        if (protocol.id in setOf("split_longitudinal_gap", "split_straddle_gap")) {
            OutlinedTextField(surface, { surface = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-surface"),
                enabled = !busy, label = { Text("Sol réellement utilisé") }, singleLine = true,
                supportingText = { Text("Le même sol sera nécessaire pour comparer les mesures.") })
        }
        if (protocol.id == "run_continuous_minutes") {
            OutlinedTextField(terrain, { terrain = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-terrain"),
                enabled = !busy, label = { Text("Terrain de la course") }, singleLine = true)
        }
        if (protocol.id == "ascent_rate_segment") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("walk" to "Marche", "run" to "Course").forEach { (key, label) ->
                    FilterChip(modality == key, { modality = key; changed() }, { Text(label) }, enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("manual-benchmark-modality-$key"))
                }
            }
            OutlinedTextField(segment, { segment = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-segment"),
                enabled = !busy, label = { Text("Segment mesuré · nom ou repère précis") }, singleLine = true)
            OutlinedTextField(ascent, { ascent = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-ascent"),
                enabled = !busy, label = { Text("Dénivelé positif du segment · m") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(weather, { weather = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-weather"),
                enabled = !busy, label = { Text("Météo constatée") }, singleLine = true)
        }
        if (protocol.id == D37PersonalDescent.ID) {
            Text(D37PracticeTexts.PERSONAL_LIMIT)
            OutlinedTextField(segment, { segment = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-segment"),
                enabled = !busy, label = { Text("Segment choisi · nom ou repères précis") }, singleLine = true)
            Text("Sens réellement parcouru, par rapport aux repères choisis")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("forward" to "Aller", "reverse" to "Retour").forEach { (key, label) ->
                    FilterChip(segmentDirection == key, { segmentDirection = key; changed() }, { Text(label) }, enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("manual-benchmark-direction-$key"))
                }
            }
            Text("Bâtons utilisés pendant ce passage")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(true to "Oui", false to "Non").forEach { (choice, label) ->
                    FilterChip(poles == choice, { poles = choice; changed() }, { Text(label) }, enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("manual-benchmark-poles-${if (choice) "yes" else "no"}"))
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .toggleable(weather == "dry", enabled = !busy, role = Role.Checkbox,
                    onValueChange = { weather = if (it) "dry" else ""; changed() })
                .testTag("manual-benchmark-dry")) {
                Checkbox(weather == "dry", onCheckedChange = null, enabled = !busy)
                Text("Temps sec constaté pendant ce passage")
            }
        }
        if (protocol.id == D38PersonalLoadedWalk.ID) {
            OutlinedTextField(segment, { segment = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-segment"),
                enabled = !busy, label = { Text("Itinéraire précis · départ, arrivée et sens") }, singleLine = true)
            OutlinedTextField(carriedKg, { carriedKg = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-carried-kg"),
                enabled = !busy, label = { Text("Charge réelle du sac · kg") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(effort, { effort = it; changed() }, Modifier.fillMaxWidth().testTag("manual-benchmark-effort"),
                enabled = !busy, label = { Text("Ressenti réel d’effort · de 0 à 10") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        if (protocol.id == com.programmesport.chemin.c5.D35PushupSubmax.ID)
            PushupSubmaxFields2027(submax, !busy) { submax = it; changed() }
        Row {
            Checkbox(warmed, { warmed = it; changed() }, enabled = !busy, modifier = Modifier.testTag("manual-benchmark-warmup"))
            Text("J'ai fait l'échauffement indiqué")
        }
        Row {
            Checkbox(respected, { respected = it; changed() }, enabled = !busy, modifier = Modifier.testTag("manual-benchmark-respected"))
            Text("J'ai respecté les consignes et les limites de ce protocole")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("manual-benchmark-error")) }
        OutlinedButton({
            try {
                review = controller.review(ManualBenchmarkDraft(protocol.id, value, day, time, conditions(), warmed, respected, selectedOffset, effort))
                error = null
            } catch (e: IllegalArgumentException) { review = null; error = e.message }
        }, enabled = !busy && saved == null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("manual-benchmark-review")) {
            Text("Relire avant d'enregistrer")
        }
        review?.let { pending ->
            SignatureSurface(SignatureTone.CALM, Modifier.testTag("manual-benchmark-preview")) {
                Text("Vérifie ta mesure", style = MaterialTheme.typography.titleLarge)
                Text("${manualBenchmarkValueFr(pending.result.value)} ${protocol.unit}")
                Text("${Instant.ofEpochMilli(pending.result.at).atZone(pending.zone)}")
                Text(pending.result.conditions!!.description)
                pending.result.rpe?.let { Text("Ressenti d’effort : ${manualBenchmarkValueFr(it)} / 10") }
                Text("Seul ce résultat sera ajouté à ton journal. Aucune séance n'est créée.")
                Button({
                    if (!busy) {
                    busy = true; error = null
                    scope.launch {
                        try {
                            saved = controller.confirm(pending)
                            review = null
                            onSaved(requireNotNull(saved))
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { error = if (saved != null) "La mesure est enregistrée. Reviens au journal pour la retrouver." else "La mesure n'a pas pu être confirmée. Relis-la puis réessaie." }
                        finally { busy = false }
                    }
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("manual-benchmark-confirm")) {
                    Text(if (busy) "Enregistrement…" else "Confirmer cette mesure")
                }
                TextButton({ controller.discard(); review = null }, enabled = !busy) { Text("Revenir à la saisie") }
            }
        }
        saved?.let { Text("Mesure enregistrée : ${manualBenchmarkValueFr(it.value)} ${protocol.unit}", Modifier.testTag("manual-benchmark-saved")) }
        Text("Mesures enregistrées", style = MaterialTheme.typography.titleLarge)
        results.filter { it.protocol == protocol.id }.sortedByDescending { it.at }.forEach { result ->
            SignatureSurface(SignatureTone.CALM) {
                Text(if (result.version == protocol.version) "${manualBenchmarkValueFr(result.value)} ${protocol.unit}" else "Valeur de l'ancienne version : ${manualBenchmarkValueFr(result.value)}")
                Text("${Instant.ofEpochMilli(result.at).atZone(zone)}")
                Text("Version ${result.version}")
                result.rpe?.let { Text("Ressenti d’effort : ${manualBenchmarkValueFr(it)} / 10") }
                result.conditions?.let { Text(it.description) }
                if (result.version != protocol.version) Text("Ancienne version : conservée sans comparaison automatique.")
            }
        }
    }
}

internal fun manualBenchmarkValueFr(value: Double) = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',')
