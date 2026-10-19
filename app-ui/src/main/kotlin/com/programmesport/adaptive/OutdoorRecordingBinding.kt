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
