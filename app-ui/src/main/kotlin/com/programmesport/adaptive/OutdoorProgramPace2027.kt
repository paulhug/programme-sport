package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.Plan
import com.programmesport.HumanDuration
import com.programmesport.outing.SampleUse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class OutdoorPaceSegment(val id: String, val titleFr: String, val seconds: Int?,
    val low: Int?, val high: Int?, val distanceM: Double? = null, val manual: Boolean = false,
    val instructionFr: String? = null) {
    val targetFr: String get() = low?.let { "${pace(it)} à ${pace(high ?: it)}/km" } ?: "À ton aisance, sans allure imposée"
    val doseFr: String get() = if (manual) "Passage manuel après l'exercice" else distanceM?.let { "${com.programmesport.number(it)} m" } ?: HumanDuration.seconds(requireNotNull(seconds).toLong())
    private fun pace(v: Int) = "${v / 60}:${(v % 60).toString().padStart(2, '0')}"
}
internal data class OutdoorProgramPaceView(val planId: String? = null, val planName: String = "",
    val segments: List<OutdoorPaceSegment> = emptyList(), val index: Int = 0, val elapsedMs: Long = 0, val measuredM: Double = 0.0,
    val active: Boolean = false, val finished: Boolean = false, val message: String? = null, val recordingId: String? = null,
    val announcementsMuted: Boolean = false) {
    val current: OutdoorPaceSegment? get() = segments.getOrNull(index)
}

/** In-memory session, driven by the recording owner's accepted fixes. No GPS, journal or persisted plan. */
internal class OutdoorProgramPaceController {
    private val mutable = MutableStateFlow(OutdoorProgramPaceView())
    val state = mutable.asStateFlow()
    private val retained = MutableStateFlow<OutdoorProgramPaceView?>(null)
    val lastReading = retained.asStateFlow()
    private var anchor: Long? = null
    private var distanceAnchor: Double? = null

    fun segments(plan: Plan): List<OutdoorPaceSegment> {
        if (plan.sport != "run" || plan.steps.size > 200) return emptyList()
        val firstRun = plan.steps.indexOfFirst { it.exercise == "run" }
        val lastRun = plan.steps.indexOfLast { it.exercise == "run" }
        if (firstRun < 0) return emptyList()
        return plan.steps.subList(firstRun, lastRun + 1).flatMap { step ->
            if (step.exercise != "run") return@flatMap listOf(OutdoorPaceSegment(
                "${step.id}:manual", "Étape hors course", null, null, null, manual = true,
                instructionFr = "${step.label()}. ${step.instruction}"))
            val seconds = step.seconds; val distance = step.distanceM
            val low = step.paceLow; val high = step.paceHigh
            // Exactly one prescription unit. Never choose between simultaneous time and distance doses.
            if ((seconds == null) == (distance == null)) return emptyList()
            if (step.sets !in 1..100 || (seconds != null && seconds !in 1..7200) || step.rest !in 0..3600 ||
                (distance != null && (!distance.isFinite() || distance !in 1.0..100_000.0))) return emptyList()
            if ((low != null && low !in 120..1800) || (high != null && high !in 120..1800) ||
                (low != null && high != null && low > high)) return emptyList()
            val title = when (step.block) {
                com.programmesport.Block.MAIN -> "Travail"
                com.programmesport.Block.WARMUP -> "Échauffement"
                com.programmesport.Block.COOLDOWN -> "Retour au calme"
                else -> "Course"
            }
            (1..step.sets).flatMap { set ->
                listOf(OutdoorPaceSegment("${step.id}:$set", "$title · $set/${step.sets}",
                    seconds, low, high, distance, instructionFr = step.instruction)) +
                    if (set < step.sets && step.rest > 0) listOf(OutdoorPaceSegment("${step.id}:rest:$set", "Récupération", step.rest, null, null)) else emptyList()
            }
        }.takeIf { it.size <= 200 }.orEmpty()
    }
    fun start(plan: Plan, recordingId: String? = null): String? {
        val segments = segments(plan)
        if (segments.isEmpty()) return null
        anchor = null
        // The last recording fix may predate the tap. Only the first post-start fix can anchor this dose.
        distanceAnchor = null
        retained.value = null
        mutable.value = OutdoorProgramPaceView(plan.id, plan.name, segments, active = true, recordingId = recordingId)
        return announcement(mutable.value)
    }
    fun hold(message: String? = null) {
        anchor = null; distanceAnchor = null
        if (message != null && mutable.value.active) mutable.value = mutable.value.copy(message = message)
    }
    fun stop() {
        if (mutable.value.planId != null) retained.value = mutable.value.copy(active = false)
        hold(); mutable.value = OutdoorProgramPaceView()
    }
    fun clear() { stop(); retained.value = null }
    fun muteAnnouncements(muted: Boolean) { mutable.value = mutable.value.copy(announcementsMuted = muted) }
    fun continueAfterManual(): String? {
        val current = mutable.value
        if (!current.active || current.current?.manual != true) return null
        hold()
        val index = current.index + 1
        val done = index >= current.segments.size
        mutable.value = current.copy(index = index, elapsedMs = 0, measuredM = 0.0, active = !done, finished = done, message = null)
        return announcement(mutable.value)
    }
    fun onFix(at: Long, measuredDistanceM: Double? = null, sampleUse: SampleUse? = null, recordingId: String? = null): String? {
        val current = mutable.value
        if (!current.active) return null
        if (current.recordingId != null && current.recordingId != recordingId) {
            hold()
            mutable.value = current.copy(message = "Ces blocs appartiennent à une autre sortie ; aucune mesure ne leur a été ajoutée.")
            return null
        }
        if (sampleUse != null && sampleUse != SampleUse.ACCEPTED && sampleUse != SampleUse.STILL) {
            hold()
            mutable.value = current.copy(message = "Position écartée : les blocs attendent une nouvelle mesure fiable.")
            return null
        }
        val previous = anchor
        if (previous != null && at <= previous) return null
        val previousDistance = distanceAnchor
        anchor = at
        val distance = measuredDistanceM?.takeIf { it.isFinite() && it >= 0 }
        distanceAnchor = distance
        val delta = if (previous == null) 0 else at - previous
        // A lost fix or a stopped service is not evidence that the athlete completed a segment.
        if (delta > 30_000) {
            mutable.value = current.copy(message = "Signal interrompu : le temps sans position n'a pas fait avancer les blocs.")
            return null
        }
        val segment = current.current ?: return null
        if (segment.manual) { hold(); return null }
        if (segment.distanceM != null) {
            if (distance == null || previousDistance == null || distance < previousDistance) {
                mutable.value = current.copy(message = "Distance du bloc en attente de deux mesures fiables de l'enregistrement.")
                return null
            }
            val measured = current.measuredM + distance - previousDistance
            if (measured < segment.distanceM) {
                mutable.value = current.copy(measuredM = measured, message = null)
                return null
            }
            // The exact crossing lies between fixes. Do not invent its time or give the excess distance to the next dose.
            val index = current.index + 1
            val done = index >= current.segments.size
            mutable.value = current.copy(index = index, elapsedMs = 0, measuredM = 0.0, active = !done, finished = done, message = null)
            return announcement(mutable.value)
        }
        var elapsed = current.elapsedMs + delta
        var index = current.index
        while (index < current.segments.size) {
            val seconds = current.segments[index].seconds ?: break
            if (elapsed < seconds * 1000L) break
            elapsed -= seconds * 1000L; index++
        }
        val done = index >= current.segments.size
        if (!done && (current.segments[index].distanceM != null || current.segments[index].manual)) elapsed = 0
        mutable.value = current.copy(index = index, elapsedMs = elapsed, active = !done, finished = done, message = null)
        return if (index != current.index) announcement(mutable.value) else null
    }
    private fun announcement(v: OutdoorProgramPaceView) = v.current?.let {
        if (it.manual) "${it.titleFr}. Fais l'exercice prévu, puis passe à l'étape suivante depuis l'écran."
        else "${it.titleFr}. ${it.doseFr}. ${it.targetFr}."
    } ?: "Blocs de course terminés. L'enregistrement continue ; tu choisis quand l'arrêter."
}

@Composable
internal fun OutdoorProgramPace2027(plan: Plan?, runtime: OutdoorRecordingRuntime, goals: List<com.programmesport.Goal> = emptyList()) {
    val guidance = runtime.guidance ?: return
    val pace by guidance.programPace.state.collectAsStateWithLifecycle()
    val recording by runtime.state.collectAsStateWithLifecycle()
    val guidanceState by guidance.state.collectAsStateWithLifecycle()
    val retained by guidance.programPace.lastReading.collectAsStateWithLifecycle()
    val outcome = retained?.takeIf { recording.phase == OutdoorRecordingPhase.FINISHED && it.recordingId == recording.metadata?.id }
    val voice = (guidance.output as? AndroidGuidanceOutput)?.voice?.collectAsStateWithLifecycle()?.value
    val supported = remember(plan) { plan?.let(guidance.programPace::segments).orEmpty() }
    if (supported.isEmpty() && pace.planId == null && outcome == null) return
    Column(Modifier.fillMaxWidth().testTag("outdoor-program-pace"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (outcome != null) "Bilan des blocs de course" else "Ta séance de course", style = MaterialTheme.typography.titleMedium)
        Text(outcome?.planName ?: if (pace.planId != null) pace.planName else plan?.name.orEmpty())
        if (outcome != null) {
            Text("Dernier suivi lancé pour cette sortie.", style = MaterialTheme.typography.bodySmall)
            val reached = outcome.segments.take(outcome.index).count { !it.manual }
            val tracked = outcome.segments.count { !it.manual }
            Text("$reached blocs sur $tracked suivis jusqu'à leur seuil prévu.", Modifier.testTag("outdoor-program-pace-outcome"))
            Text("Les allures tenues ne sont pas déduites du passage des blocs. Aucune séance n'est validée par ce bilan.")
            outingRecordingInput(recording, null, null).measuredM?.let { distance ->
                Text("Distance totale de la sortie : ${com.programmesport.number(distance)} m enregistrés.")
            }
        } else if (pace.planId != null && pace.recordingId != recording.metadata?.id) {
            Text("Ces consignes appartiennent à une autre sortie. Arrête-les avant de les relancer sur la sortie actuelle.")
            OutlinedButton({ guidance.stopProgramPace() }, Modifier.heightIn(min = 48.dp)) { Text("Retirer ces consignes") }
        } else if (pace.planId == null) {
            Text("${supported.size} étapes issues de ta séance. Termine les exercices d'échauffement avant de lancer les blocs de course.")
            var previewOpen by remember(plan) { mutableStateOf(false) }
            TextButton({ previewOpen = !previewOpen }, Modifier.heightIn(min = 48.dp)) {
                Text(if (previewOpen) "Replier les allures prévues" else "Voir les allures de chaque bloc")
            }
            if (previewOpen) supported.forEachIndexed { index, segment ->
                Text("${index + 1}. ${segment.titleFr} · ${segment.doseFr}" +
                    if (segment.manual) ". ${segment.instructionFr.orEmpty()}" else " · ${segment.targetFr}")
            }
            Button({
                val fresh = runtime.state.value
                if (fresh.metadata?.id == recording.metadata?.id && fresh.phase == OutdoorRecordingPhase.RECORDING &&
                    fresh.metadata?.kind == com.programmesport.outing.OutdoorKind.RUN) plan?.let { guidance.startProgramPace(it, fresh.metadata?.id) }
            }, enabled = recording.phase == OutdoorRecordingPhase.RECORDING && recording.metadata?.kind == com.programmesport.outing.OutdoorKind.RUN && !guidanceState.pausedByUser,
                modifier = Modifier.heightIn(min = 48.dp).testTag("outdoor-program-pace-start")) { Text("Lancer les blocs de course") }
            if (recording.phase != OutdoorRecordingPhase.RECORDING)
                Text(if (recording.phase == OutdoorRecordingPhase.PAUSED) "Reprends l'enregistrement pour lancer les blocs." else "Démarre l'enregistrement de course pour lancer les blocs.")
            else if (recording.metadata?.kind != com.programmesport.outing.OutdoorKind.RUN)
                Text("Cette séance est prévue pour la course : les allures se suivent avec un enregistrement « Course ».")
            else if (guidanceState.pausedByUser) Text("Reprends le guidage pour lancer les blocs de course.")
        } else {
            pace.current?.let { current ->
                Text("Étape ${pace.index + 1}/${pace.segments.size} · ${current.titleFr}", style = MaterialTheme.typography.titleLarge)
                current.instructionFr?.let { Text(it) }
                if (current.manual) {
                    Text("Cette étape ne progresse pas avec le GPS ; son passage n'enregistre aucun résultat.")
                    Button({
                        val fresh = runtime.state.value
                        if (fresh.metadata?.id == pace.recordingId && fresh.phase == OutdoorRecordingPhase.RECORDING)
                            guidance.continueProgramPace(pace.recordingId)
                    }, enabled = recording.phase == OutdoorRecordingPhase.RECORDING && !guidanceState.pausedByUser, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Passer à l'étape suivante")
                    }
                } else {
                    Text(current.targetFr, Modifier.testTag("outdoor-program-pace-target"))
                    Text(current.distanceM?.let { "${com.programmesport.number(pace.measuredM)} m mesurés dans ce bloc · reste ${com.programmesport.number((it - pace.measuredM).coerceAtLeast(0.0))} m à enregistrer" }
                        ?: "Reste ${HumanDuration.seconds(((requireNotNull(current.seconds) * 1000L - pace.elapsedMs).coerceAtLeast(0) + 999) / 1000)}")
                }
            }
            if (pace.finished) Text("Blocs terminés. Termine ta sortie quand tu le souhaites.")
            pace.message?.let { Text(it) }
            if (voice == AndroidGuidanceOutput.Voice.UNAVAILABLE)
                Text("Voix française indisponible sur cet appareil : les consignes restent affichées.")
            if (recording.phase == OutdoorRecordingPhase.PAUSED) Text("Enregistrement en pause : les blocs attendent ta reprise.")
            else if (guidanceState.pausedByUser) Text("Guidage en pause : les blocs attendent ta reprise.")
            OutlinedButton({
                val fresh = runtime.state.value
                if (fresh.metadata?.id == pace.recordingId && fresh.phase == OutdoorRecordingPhase.RECORDING) {
                    if (guidance.state.value.pausedByUser) guidance.resumeGuidance() else guidance.pauseGuidance()
                }
            }, Modifier.heightIn(min = 48.dp).testTag("outdoor-program-guidance-pause"),
                enabled = recording.phase == OutdoorRecordingPhase.RECORDING && pace.active) {
                Text(if (guidanceState.pausedByUser) "Reprendre le guidage" else "Mettre le guidage en pause")
            }
            if (pace.announcementsMuted) Text("Consignes de séance affichées uniquement.")
            OutlinedButton({
                val fresh = runtime.state.value
                if (fresh.metadata?.id == pace.recordingId && (!pace.announcementsMuted || fresh.phase == OutdoorRecordingPhase.RECORDING))
                    guidance.muteProgramAnnouncements(!pace.announcementsMuted)
            }, Modifier.heightIn(min = 48.dp), enabled = !pace.announcementsMuted ||
                recording.phase == OutdoorRecordingPhase.RECORDING && !guidanceState.pausedByUser) {
                Text(if (pace.announcementsMuted) "Réactiver les annonces de séance" else "Couper les annonces de séance")
            }
            OutlinedButton({ guidance.stopProgramPace() }, Modifier.heightIn(min = 48.dp)) { Text("Arrêter les consignes de séance") }
        }
        Text("Consignes prévues par ton programme, pas une mesure de ton allure. Voix et vibrations suivent tes réglages de guidage. Ce suivi ne valide aucune séance automatiquement.", style = MaterialTheme.typography.bodySmall)
        Text("Après un redémarrage de l'application, les blocs doivent être relancés volontairement depuis le début.", style = MaterialTheme.typography.bodySmall)
        if ((pace.segments.ifEmpty { supported }).any { it.distanceM != null })
            Text("GPS filtré, pauses et trous exclus. Le premier point après lancement fixe le départ du bloc ; les mètres en trop à un changement de bloc ne sont pas reportés. Ce suivi ne remplace pas un terrain mesuré ni un test.", style = MaterialTheme.typography.bodySmall)
        OutdoorProgrammeAmbitions2027(goals, recording, outcome)
    }
}
