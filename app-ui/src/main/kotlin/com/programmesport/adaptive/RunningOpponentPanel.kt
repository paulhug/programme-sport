package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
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
    Column(Modifier.fillMaxWidth().testTag("running-opponent"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Duel de course", style = MaterialTheme.typography.titleMedium)
        if (opponent == null) Text("Choisissez une cible ou une trace antérieure. Le temps compte depuis le départ de cet enregistrement, pauses comprises.")
        Text("Une cible libre est votre objectif personnel ; elle ne constitue ni une prescription du coach, ni une performance passée.")
        reading?.let { r ->
            Text(r.message, Modifier.testTag("running-opponent-reading"))
            r.targetPace?.let { Text("Allure cible régulière : ${it / 60}:${(it % 60).toString().padStart(2, '0')} min/km. Ce n’est pas une vitesse mesurée.") }
            if (r.passages.isNotEmpty()) {
                Text("Derniers passages — premier point GPS admissible après chaque kilomètre, sans interpolation.")
                r.passages.takeLast(6).forEach { p ->
                    Text("Km ${p.kilometre} · ${number(p.measuredM)} m mesurés · ${p.elapsedSeconds / 60}:${(p.elapsedSeconds % 60).toString().padStart(2,'0')} écoulées")
                }
            }
        }
        TextButton({
            if (!open) {
                opponent?.distanceM?.let { metres = number(it) }
                opponent?.targetSeconds?.let { minutes = number(it / 60.0) }
                error = null
            }
            open = !open
        }, enabled = !busy) { Text(if (open) "Fermer le choix" else "Choisir ou modifier l’adversaire") }
        if (open) {
            Field("Distance cible (mètres)", metres, { metres = it }, keyboardType = KeyboardType.Number)
            Field("Temps cible (minutes)", minutes, { minutes = it }, keyboardType = KeyboardType.Number)
            Button({
                val m = metres.replace(',', '.').toDoubleOrNull()
                val t = minutes.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..1440.0 }?.let { (it * 60).toInt() }
                save(RunningOpponent(meta.id, distanceM = m, targetSeconds = t))
            }, enabled = !busy, modifier = Modifier.testTag("running-opponent-target")) { Text("Utiliser cette cible") }
            Text("Performances antérieures récentes : la géométrie mesurée et la qualité seront vérifiées. Une trace absente ou différente ne donne aucun écart.")
            references.forEach { ref ->
                TextButton({ save(RunningOpponent(meta.id, referenceId = ref.id)) }, enabled = !busy) {
                    Text("${ref.title} · ${date(ref.consentedAt)} · ${ref.id.takeLast(6)}")
                }
            }
        }
        if (opponent != null) {
            TextButton({ voice = !voice }) { Text(if (voice) "Couper les annonces de passage" else "Annoncer les passages kilométriques") }
            if (voice && speechState == LocalSpeechOutput.State.UNAVAILABLE) Text("Voix locale indisponible : les écarts restent visibles.")
            TextButton({ save(null) }, enabled = !busy) { Text("Retirer l’adversaire") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
