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

@Composable
internal fun OutdoorProgramPace2027(plan: Plan?, runtime: OutdoorRecordingRuntime, goals: List<com.programmesport.Goal> = emptyList(),sourceSessionId:String?=null) {
    val attachedGuidance by runtime.guidanceChanges.collectAsStateWithLifecycle()
    val guidance=attachedGuidance ?: return
    val owner=remember(runtime,guidance) {java.util.concurrent.atomic.AtomicBoolean(true)}
    DisposableEffect(owner) {onDispose {owner.set(false)}}
    fun currentOwner()=owner.get() && runtime.guidance===guidance
    val pace by guidance.programPace.state.collectAsStateWithLifecycle()
    val presentedRevision=pace.revision
    val presentedRecordingId=pace.recordingId
    val requestedMute=!pace.announcementsMuted
    val recording by runtime.state.collectAsStateWithLifecycle()
    val guidanceState by guidance.state.collectAsStateWithLifecycle()
    val requestedPause=!guidanceState.pausedByUser
    val retained by guidance.programPace.lastReading.collectAsStateWithLifecycle()
    val outcome = retained?.takeIf { recording.phase == OutdoorRecordingPhase.FINISHED && it.recordingId == recording.metadata?.id }
    val voice = (guidance.output as? AndroidGuidanceOutput)?.voice?.collectAsStateWithLifecycle()?.value
    val supported = remember(plan) { plan?.let(guidance.programPace::segments).orEmpty() }
    LaunchedEffect(plan,sourceSessionId,pace.planId,pace.sourceSessionId) {
        val bound=guidance.programPace.state.value
        if(currentOwner() && bound.planId!=null && ((bound.sourceSessionId!=null && bound.sourceSessionId==sourceSessionId) ||
                (bound.sourceSessionId==null && sourceSessionId==null && plan?.id==bound.planId))) {
            guidance.observeProgramRevision(plan,sourceSessionId)
        }
    }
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
            if(outcome.pendingRevision!=null)Text("Consignes suspendues après une révision. Les seuils affichés appartiennent au suivi antérieur, pas à la nouvelle prescription.")
            outingRecordingInput(recording, null, null).measuredM?.let { distance ->
                Text("Distance totale de la sortie : ${com.programmesport.number(distance)} m enregistrés.")
            }
        } else if (pace.planId != null && pace.recordingId != recording.metadata?.id) {
            Text("Ces consignes appartiennent à une autre sortie. Arrête-les avant de les relancer sur la sortie actuelle.")
            OutlinedButton({ if(currentOwner())guidance.stopProgramPace(presentedRevision) }, Modifier.heightIn(min = 48.dp)) { Text("Retirer ces consignes") }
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
                if (currentOwner() && fresh.metadata?.id == recording.metadata?.id && fresh.phase == OutdoorRecordingPhase.RECORDING &&
                    fresh.metadata?.kind == com.programmesport.outing.OutdoorKind.RUN) plan?.let { guidance.startProgramPace(it,fresh.metadata?.id,sourceSessionId,presentedRevision) }
            }, enabled = recording.phase == OutdoorRecordingPhase.RECORDING && recording.metadata?.kind == com.programmesport.outing.OutdoorKind.RUN && !guidanceState.pausedByUser,
                modifier = Modifier.heightIn(min = 48.dp).testTag("outdoor-program-pace-start")) { Text("Lancer les blocs de course") }
            if (recording.phase != OutdoorRecordingPhase.RECORDING)
                Text(if (recording.phase == OutdoorRecordingPhase.PAUSED) "Reprends l'enregistrement pour lancer les blocs." else "Démarre l'enregistrement de course pour lancer les blocs.")
            else if (recording.metadata?.kind != com.programmesport.outing.OutdoorKind.RUN)
                Text("Cette séance est prévue pour la course : les allures se suivent avec un enregistrement « Course ».")
            else if (guidanceState.pausedByUser) Text("Reprends le guidage pour lancer les blocs de course.")
        } else {
            val offer=pace.pendingRevision
            if(offer!=null) {
                Text("Consignes suspendues après modification de la séance",style=MaterialTheme.typography.titleMedium,
                    modifier=Modifier.testTag("outdoor-program-revision"))
                Text("L'enregistrement continue. Les mètres parcourus pendant cette relecture ne sont pas attribués au bloc.")
                pace.current?.let {old ->
                    Text(if(old.distanceM!=null) "${com.programmesport.number(pace.measuredM)} m déjà observés dans ce bloc."
                        else "${HumanDuration.seconds(pace.elapsedMs/1000)} déjà comptées dans ce bloc.")
                }
                offer.whyNotFr?.let {Text(it)}
                if(offer.canApply)offer.segments.getOrNull(offer.sourceIndex)?.let {next ->
                    Text("Nouvelle consigne : ${next.titleFr} · ${next.doseFr}"+if(next.manual) ". ${next.instructionFr.orEmpty()}" else " · ${next.targetFr}")
                }
                var details by remember(offer) {mutableStateOf(false)}
                if(offer.segments.isNotEmpty())TextButton({details=!details},Modifier.heightIn(min=48.dp)) {
                    Text(if(details) "Replier les blocs révisés" else "Voir les blocs révisés")
                }
                if(details)(if(offer.canApply)offer.segments.drop(offer.sourceIndex) else offer.segments).forEach {next ->
                    Text("${next.titleFr} · ${next.doseFr}"+if(next.manual) ". ${next.instructionFr.orEmpty()}" else " · ${next.targetFr}")
                }
                if(offer.canApply)Button({
                    val fresh=runtime.state.value
                    if(currentOwner() && fresh.metadata?.id==presentedRecordingId && fresh.phase==OutdoorRecordingPhase.RECORDING)
                        guidance.applyProgramRevision(offer,presentedRevision)
                },enabled=recording.phase==OutdoorRecordingPhase.RECORDING && !guidanceState.pausedByUser,
                    modifier=Modifier.heightIn(min=48.dp).testTag("outdoor-program-revision-confirm")) {Text("Confirmer et reprendre ces consignes")}
                Text("Les mesures déjà observées restent conservées. Aucun résultat de séance n'est ajouté.")
            } else pace.current?.let { current ->
                Text("Étape ${pace.index + 1}/${pace.segments.size} · ${current.titleFr}", style = MaterialTheme.typography.titleLarge)
                current.instructionFr?.let { Text(it) }
                if (current.manual) {
                    Text("Cette étape ne progresse pas avec le GPS ; son passage n'enregistre aucun résultat.")
                    Button({
                        val fresh = runtime.state.value
                        if (currentOwner() && fresh.metadata?.id == pace.recordingId && fresh.phase == OutdoorRecordingPhase.RECORDING)
                            guidance.continueProgramPace(presentedRecordingId,presentedRevision,current.id)
                    }, enabled = recording.phase == OutdoorRecordingPhase.RECORDING && !guidanceState.pausedByUser, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Passer à l'étape suivante")
                    }
                } else {
                    Text(current.targetFr, Modifier.testTag("outdoor-program-pace-target"))
                    Text(current.distanceM?.let { "${com.programmesport.number(pace.measuredM)} m mesurés dans ce bloc · reste ${com.programmesport.number((it - pace.measuredM).coerceAtLeast(0.0))} m à enregistrer" }
                        ?: "Reste ${HumanDuration.seconds(((requireNotNull(current.seconds) * 1000L - pace.elapsedMs).coerceAtLeast(0) + 999) / 1000)}")
                }
            }
            if (pace.finished && offer==null) Text("Blocs terminés. Termine ta sortie quand tu le souhaites.")
            pace.message?.let { Text(it) }
            if (voice == AndroidGuidanceOutput.Voice.UNAVAILABLE)
                Text("Voix française indisponible sur cet appareil : les consignes restent affichées.")
            if (recording.phase == OutdoorRecordingPhase.PAUSED) Text("Enregistrement en pause : les blocs attendent ta reprise.")
            else if (guidanceState.pausedByUser) Text("Guidage en pause : les blocs attendent ta reprise.")
            OutlinedButton({
                val fresh = runtime.state.value
                if (currentOwner() && fresh.metadata?.id == pace.recordingId && fresh.phase == OutdoorRecordingPhase.RECORDING) {
                    guidance.setProgramGuidancePaused(presentedRevision,requestedPause)
                }
            }, Modifier.heightIn(min = 48.dp).testTag("outdoor-program-guidance-pause"),
                enabled = recording.phase == OutdoorRecordingPhase.RECORDING && pace.active) {
                Text(if (guidanceState.pausedByUser) "Reprendre le guidage" else "Mettre le guidage en pause")
            }
            if (pace.announcementsMuted) Text("Consignes de séance affichées uniquement.")
            OutlinedButton({
                val fresh = runtime.state.value
                if (currentOwner() && fresh.metadata?.id == pace.recordingId && (requestedMute || fresh.phase == OutdoorRecordingPhase.RECORDING))
                    guidance.muteProgramAnnouncements(requestedMute,presentedRevision)
            }, Modifier.heightIn(min = 48.dp), enabled = !pace.announcementsMuted ||
                recording.phase == OutdoorRecordingPhase.RECORDING && !guidanceState.pausedByUser) {
                Text(if (pace.announcementsMuted) "Réactiver les annonces de séance" else "Couper les annonces de séance")
            }
            OutlinedButton({ if(currentOwner())guidance.stopProgramPace(presentedRevision) }, Modifier.heightIn(min = 48.dp)) { Text("Arrêter les consignes de séance") }
        }
        Text("Consignes prévues par ton programme, pas une mesure de ton allure. Voix et vibrations suivent tes réglages de guidage. Ce suivi ne valide aucune séance automatiquement.", style = MaterialTheme.typography.bodySmall)
        Text("Après un redémarrage de l'application, les blocs doivent être relancés volontairement depuis le début.", style = MaterialTheme.typography.bodySmall)
        if ((pace.segments.ifEmpty { supported }).any { it.distanceM != null })
            Text("GPS filtré, pauses et trous exclus. Le premier point après lancement fixe le départ du bloc ; les mètres en trop à un changement de bloc ne sont pas reportés. Ce suivi ne remplace pas un terrain mesuré ni un test.", style = MaterialTheme.typography.bodySmall)
        OutdoorProgrammeAmbitions2027(goals, recording, outcome)
    }
}
