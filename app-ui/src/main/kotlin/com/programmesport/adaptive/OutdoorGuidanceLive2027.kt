@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.experience.outdoor.*
import com.programmesport.outing.OutdoorKind

@Composable
private fun guidanceScene(runtime: OutdoorGuidanceRuntime, settings: Settings, recordingPaused: Boolean): GuidanceScene2027? {
    val view by runtime.state.collectAsStateWithLifecycle()
    // A route name is not a guidance lifetime. Closing/reopening and the first
    // new fix may arrive in one frame; the runtime's generation still discards
    // every manoeuvre/notice/progress value from the previous guidance.
    var session by remember(runtime, view.sessionGeneration) { mutableStateOf(GuidanceSession2027()) }
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(runtime) { while (true) { clock = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    val prefs = AnnouncementPrefs2027(settings.guidanceVoice, settings.guidanceVibration,
        turns = settings.guidanceTurns, waypoints = settings.guidanceWaypoints)
    LaunchedEffect(view, prefs, recordingPaused) {
        session = session.copy(prefs = prefs, userPause = view.pausedByUser || recordingPaused)
        OutdoorGuidanceBinding.input(view)?.let { session = session.feed(it) }
    }
    return if (view.active || view.update?.state == com.programmesport.nav.LiveGuidance.State.FINISHED) session.scene(clock, true) else null
}

@Composable
internal fun OutdoorGuidanceMap2027(runtime: OutdoorGuidanceRuntime, settings: Settings, paused: Boolean,
    onPrefs: (AnnouncementPrefs2027) -> Unit, modifier: Modifier, map: @Composable (Modifier) -> Unit) {
    val scene = guidanceScene(runtime, settings, paused)
    val act: (GuidanceIntent2027) -> Unit = { intent -> when (intent) {
        GuidanceIntent2027.Pause -> runtime.pauseGuidance()
        GuidanceIntent2027.Resume -> runtime.resumeGuidance()
        GuidanceIntent2027.StopGuidance -> runtime.close()
        GuidanceIntent2027.ToggleVoice -> onPrefs(AnnouncementPrefs2027(!settings.guidanceVoice, settings.guidanceVibration,
            turns = settings.guidanceTurns, waypoints = settings.guidanceWaypoints))
        is GuidanceIntent2027.SetPreferences -> onPrefs(intent.prefs)
    } }
    OutdoorGuidanceFrame2027(scene, act, modifier, map)
}

@Composable
internal fun OutdoorGuidanceControls2027(runtime: OutdoorGuidanceRuntime, route: RunningRoute, kind: OutdoorKind,
    here: OutdoorLocationFix?, vm: AppModel, settings: Settings, paused: Boolean, onShowMap: () -> Unit = {}) {
    val view by runtime.state.collectAsStateWithLifecycle()
    val host = LocalView.current
    var announcements by remember { mutableStateOf(false) }
    var roadbook by remember { mutableStateOf(false) }
    fun prefs(value: AnnouncementPrefs2027) { vm.run {
        vm.repo.updateGuidanceSettings(value.voice, value.vibration, value.turns, value.waypoints)
    } }
    val hostOwner=remember(runtime,host) {Any()}
    DisposableEffect(hostOwner, view.active) {
        val output = runtime.output as? AndroidGuidanceOutput
        output?.attach(hostOwner,host)
        onDispose {output?.attach(hostOwner,null)}
    }
    val scene = guidanceScene(runtime, settings, paused)
    if (!view.active) {
        if (view.update?.state != com.programmesport.nav.LiveGuidance.State.FINISHED)
            Button({ if (runtime.open(route, kind)) onShowMap() }, Modifier.testTag("guidance-start")) { Text("Lancer le guidage") }
    } else {
        GuidanceCommands2027(scene, { intent -> when (intent) {
            GuidanceIntent2027.Pause -> runtime.pauseGuidance()
            GuidanceIntent2027.Resume -> runtime.resumeGuidance()
            GuidanceIntent2027.StopGuidance -> runtime.close()
            GuidanceIntent2027.ToggleVoice -> prefs(AnnouncementPrefs2027(!settings.guidanceVoice, settings.guidanceVibration,
                turns = settings.guidanceTurns, waypoints = settings.guidanceWaypoints))
            is GuidanceIntent2027.SetPreferences -> prefs(intent.prefs)
        } }, { announcements = true })
        val voice = (runtime.output as? AndroidGuidanceOutput)?.voice?.collectAsStateWithLifecycle()?.value
        if (voice == AndroidGuidanceOutput.Voice.UNAVAILABLE && settings.guidanceVoice)
            Text("Voix française indisponible sur cet appareil : annonces affichées seulement", Modifier.testTag("guidance-voice"))
        TextButton({ roadbook = true }) { Text("Étapes et pauses du parcours") }
    }
    view.message?.let { Text(it, Modifier.testTag("guidance-message")) }
    if (announcements) ModalBottomSheet(onDismissRequest = { announcements = false }) {
        GuidanceAnnouncementsSheet2027(AnnouncementPrefs2027(settings.guidanceVoice, settings.guidanceVibration,
            turns = settings.guidanceTurns, waypoints = settings.guidanceWaypoints), ::prefs, { announcements = false })
    }
    if (roadbook) ModalBottomSheet(onDismissRequest = { roadbook = false }) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) { OutdoorStagesHost2027(runtime, view, here, route, kind, paused || view.pausedByUser) }
    }
}
