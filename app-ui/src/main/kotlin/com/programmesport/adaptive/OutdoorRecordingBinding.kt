package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.experience.outdoor.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Projection du runtime unique, sans acquisition ni commande GPS. Avis de notification partagé. */
internal fun outingRecordingInput(view: OutdoorRecordedView, notice: com.programmesport.outing.OutingNotification.Card?,
    elapsedMs: Long?): OutingRecordingInput2027 = OutingRecordingInput2027(
    phase = OutdoorRecordingPhase2027.valueOf(view.phase.name),
    measuredM = view.report?.takeIf { report -> com.programmesport.outing.OutingNotification.distanceKnown(
        com.programmesport.outing.OutingNotification.Facts(retainedSamples = view.samples, movingMs = report.movingMs, distanceM = report.distanceM)) }?.distanceM,
    elapsedMs = elapsedMs,
    lastMeasureUtcMillis = view.lastMeasureAt,
    notice = notice?.takeIf { it.outingId == view.metadata?.id }?.kind?.let { OutingNoticeKind2027.valueOf(it.name) },
)

@Composable internal fun recordingInput(runtime: OutdoorRecordingRuntime): OutingRecordingInput2027 {
    val view by runtime.state.collectAsStateWithLifecycle()
    val notice by runtime.notice.collectAsStateWithLifecycle()
    val elapsed by produceState(runtime.elapsedNow(), runtime, view.phase, view.metadata?.id) {
        do { value = runtime.elapsedNow(); if (view.phase !in setOf(OutdoorRecordingPhase.RECORDING, OutdoorRecordingPhase.PAUSED)) break
            delay(1000)
        } while (isActive)
    }
    return outingRecordingInput(view, notice, elapsed)
}

/** La sortie libre a aussi une page ; aucune position sur un parcours différent ne devient une mesure. */
internal fun outdoorRecordedScene(input:OutdoorInputs,profile:RouteProfileScene?,metadata:com.programmesport.outing.OutingMetadata?,
    line:OutingRecordingLine?,measuredM:Double?):OutingScene {
    if(line==null || metadata==null) return OutdoorOuting.scene(input,profile)
    val matches=input.route?.id==metadata.routeId && metadata.routeId!=null
    if(matches) return OutdoorOuting.scene(input,profile,recording=true)
    val base=OutdoorOuting.scene(input.copy(route=null,legs=emptyList(),progress=null),null,recording=true)
    return base.copy(titleFr=OutdoorStart.kindFr(OutdoorKind2027.valueOf(metadata.kind.name))+(if(metadata.routeId==null) " libre" else " · parcours non ouvert"),
        headlineFr=measuredM?.let { OutdoorScenes.km(it)+" mesurés" } ?: "Distance mesurée : données insuffisantes",
        detailFr=if(metadata.routeId==null) "Aucun itinéraire prévu : seules les mesures réellement enregistrées sont conservées."
            else "Le parcours prévu n’est pas ouvert ici. Seules les mesures réellement enregistrées sont conservées.",
        reliable=measuredM!=null,metrics=emptyList(),doneFraction=null,profile=null,hereM=null,aheadFr=null)
}

/** Consulter une trace ne sélectionne pas un autre enregistrement dans le runtime du service. */
internal suspend fun requireOutdoorTracePresent(runtime:OutdoorRecordingRuntime,id:String) {
    check(runtime.hasTrace(id)) { "Trace absente de cet appareil ; aucune sortie ouverte n’a été remplacée." }
}
