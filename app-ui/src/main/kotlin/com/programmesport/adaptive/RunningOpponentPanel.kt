package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.outing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

/** Adds comparison to the existing recording; no location acquisition, stopwatch or activity writes. */
@Composable
internal fun RunningOpponentPanel(runtime: OutdoorRecordingRuntime) {
    val view by runtime.state.collectAsStateWithLifecycle()
    val meta = view.metadata ?: return
    if (meta.kind != OutdoorKind.RUN) return
    val context = LocalContext.current
    val repo = (context.applicationContext as SportApplication).repo
    val scope = rememberCoroutineScope()
    val intentFlow = remember(repo, meta.id) {
        repo.visible.map { entries -> entries.firstOrNull { it.kind == RunningOpponentEngine.KIND && it.entity == meta.id }
            ?.let { runCatching { Codec.json.decodeFromString<RunningOpponent>(it.payload) }.getOrNull() } }
    }
    val opponent by intentFlow.collectAsStateWithLifecycle(initialValue = null)
    var open by rememberSaveable(meta.id) { mutableStateOf(false) }
    var metres by rememberSaveable(meta.id) { mutableStateOf("") }
    var minutes by rememberSaveable(meta.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reading by remember(meta.id) { mutableStateOf<RunningOpponentEngine.Reading?>(null) }
    var references by remember { mutableStateOf<List<OutingMetadata>>(emptyList()) }
    var voice by rememberSaveable(meta.id) { mutableStateOf(false) }
    val speech = remember { LocalSpeechOutput.get(context) }
    val owner = remember(meta.id) { "running-opponent-${meta.id}" }
    var speechState by remember { mutableStateOf(LocalSpeechOutput.State.OFF) }
    DisposableEffect(voice, owner) {
        if (voice) speech.connect(owner) { speechState = it } else speech.disconnect(owner)
        onDispose { speech.disconnect(owner) }
    }
    LaunchedEffect(open, meta.id) {
        if (open) {
            val listed = withContext(Dispatchers.IO) {
                runCatching {
                    runtime.store.ids().mapNotNull { runtime.store.metadata(it) }
                        .filter { it.id != meta.id && it.kind == OutdoorKind.RUN }
                        .sortedByDescending { it.consentedAt }.take(30)
                }
            }
            references = listed.getOrDefault(emptyList())
            if (listed.isFailure) error = "Les traces précédentes ne sont pas accessibles. Votre choix enregistré reste conservé."
        }
    }
    LaunchedEffect(opponent, view.samples, view.phase) {
        val selected = opponent
        if (selected == null) { reading = null; return@LaunchedEffect }
        do {
            reading = withContext(Dispatchers.IO) {
                runCatching {
                    val current = runtime.store.loadRecording(meta.id) ?: return@runCatching RunningOpponentEngine.Reading("Trace courante absente.")
                    val old = selected.referenceId?.let { runtime.store.loadRecording(it) }
                    RunningOpponentEngine.read(selected, current, runtime.store.readMarks(meta.id),
                        System.currentTimeMillis(), old, selected.referenceId?.let { runtime.store.readMarks(it) }.orEmpty())
                }.getOrElse { RunningOpponentEngine.Reading("Trace indisponible ; aucun écart calculé.") }
            }
            delay(5_000)
        } while (view.phase == OutdoorRecordingPhase.RECORDING)
    }
    // Only announce a newly measured kilometre, never a stale repeated tick.
    var lastKm by rememberSaveable(meta.id) { mutableIntStateOf(0) }
    LaunchedEffect(reading, voice) {
        val r = reading
        if (r?.deltaSeconds == null || view.phase != OutdoorRecordingPhase.RECORDING) { speech.stop(owner); return@LaunchedEffect }
        val km = ((r.passageM ?: 0.0) / 1000).toInt()
        if (voice && km > lastKm) {
            lastKm = km
            speech.speak(owner, "$km kilomètres. ${r.message}", LocalSpeechArbiter.TRAINING)
        }
    }
    fun save(value: RunningOpponent?) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            runCatching {
                if (value == null) repo.delete(RunningOpponentEngine.KIND, meta.id)
                else {
                    require(RunningOpponentEngine.valid(value)) { "Distance : 100 à 100 000 m ; durée : 1 minute à 24 heures ; plage de saisie : 2 à 60 min/km." }
                    repo.put(RunningOpponentEngine.KIND, meta.id, Codec.json.encodeToString(value))
                }
            }.onSuccess { open = false; lastKm = 0; speech.stop(owner) }
                .onFailure { error = it.message ?: "Choix non enregistré." }
            busy = false
        }
    }
    // Le duel : l'écart (le seul chiffre qui compte en courant) en tête, puis les passages mesurés, puis le choix.
    Surface(Modifier.fillMaxWidth().testTag("running-opponent"), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Duel de course", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        if (opponent == null) Text("Choisissez une cible ou une trace antérieure. Le temps compte depuis le départ de cet enregistrement, pauses comprises.",
            style = MaterialTheme.typography.bodyMedium)
        reading?.let { r ->
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(r.message, Modifier.testTag("running-opponent-reading"), style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                    r.targetPace?.let { Text("Allure cible régulière : ${it / 60}:${(it % 60).toString().padStart(2, '0')} min/km. Ce n’est pas une vitesse mesurée.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer) }
                }
            }
            if (r.passages.isNotEmpty()) {
                Text("Derniers passages — premier point GPS admissible après chaque kilomètre, sans interpolation.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                r.passages.takeLast(6).forEach { p ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Km ${p.kilometre}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
                        Text("${p.elapsedSeconds / 60}:${(p.elapsedSeconds % 60).toString().padStart(2,'0')} écoulées · ${number(p.measuredM)} m mesurés",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Text("Une cible libre est votre objectif personnel ; elle ne constitue ni une prescription du coach, ni une performance passée.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (opponent != null) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(voice, role = androidx.compose.ui.semantics.Role.Switch) { voice = it }
                .testTag("running-opponent-voice"), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Annoncer les passages kilométriques", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(voice, null)
            }
            if (voice && speechState == LocalSpeechOutput.State.UNAVAILABLE) Text("Voix locale indisponible : les écarts restent visibles.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        TextButton({
            if (!open) {
                opponent?.distanceM?.let { metres = number(it) }
                opponent?.targetSeconds?.let { minutes = number(it / 60.0) }
                error = null
            }
            open = !open
        }, Modifier.heightIn(min = 48.dp).testTag("running-opponent-choose"), enabled = !busy) { Text(if (open) "Fermer le choix" else if (opponent == null) "Choisir l’adversaire" else "Modifier l’adversaire") }
        if (open) {
            Text("Une cible", style = MaterialTheme.typography.labelLarge)
            Field("Distance cible (mètres)", metres, { metres = it }, keyboardType = KeyboardType.Number)
            Field("Temps cible (minutes)", minutes, { minutes = it }, keyboardType = KeyboardType.Number)
            Button({
                val m = metres.replace(',', '.').toDoubleOrNull()
                val t = minutes.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..1440.0 }?.let { (it * 60).toInt() }
                save(RunningOpponent(meta.id, distanceM = m, targetSeconds = t))
            }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp).testTag("running-opponent-target")) { Text("Utiliser cette cible") }
            Text("Ou une course antérieure", style = MaterialTheme.typography.labelLarge)
            Text("Performances antérieures récentes : la géométrie mesurée et la qualité seront vérifiées. Une trace absente ou différente ne donne aucun écart.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (references.isEmpty()) Text("Aucune course enregistrée à comparer pour l’instant.", style = MaterialTheme.typography.bodyMedium)
            references.forEach { ref ->
                TextButton({ save(RunningOpponent(meta.id, referenceId = ref.id)) }, Modifier.heightIn(min = 48.dp), enabled = !busy) {
                    Text("${ref.title} · ${date(ref.consentedAt)} · ${ref.id.takeLast(6)}")
                }
            }
        }
        if (opponent != null) TextButton({ save(null) }, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text("Retirer l’adversaire") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    }
}
