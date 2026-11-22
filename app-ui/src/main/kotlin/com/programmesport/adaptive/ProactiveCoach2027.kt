package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Local first: composing this surface never contacts an inference backend or writes the journal. */
@Composable
internal fun ProactiveDailyCoach(vm: AppModel, state: Snapshot,
    navigate: (AssistantNavigation) -> Unit, started: () -> Unit = {}) {
    ProactiveCoach(vm, state, null, navigate, started)
}

@Composable
internal fun ProactiveSessionCoach(vm: AppModel, state: Snapshot, session: Session,
    navigate: (AssistantNavigation) -> Unit = {}, started: () -> Unit = {}) {
    ProactiveCoach(vm, state, session.id, navigate, started)
}

@Composable
private fun ProactiveCoach(vm: AppModel, state: Snapshot, sourceSessionId: String?,
    navigate: (AssistantNavigation) -> Unit, started: () -> Unit) {
    val clock = rememberCivilClock(state.settings)
    val source = computed(state.entries, clock.day, clock.zone, clock.refresh, sourceSessionId) {
        ProactiveCoachFacts.of(assistantWorld(state, vm.pack, clock.now, clock.zone), sourceSessionId)
    }
    // Remembered before the early return: a brief recomputation must not cancel a review being prepared.
    val scope = rememberCoroutineScope()
    var preparing by remember { mutableStateOf(false) }
    var review by remember { mutableStateOf<ProactiveCoachReview?>(null) }
    // While a review is being prepared, a recomputation in flight keeps the card (its freshness is re-checked).
    var held by remember { mutableStateOf<ProactiveCoachProposal?>(null) }
    source.value?.let { if (held != it) held = it }
    val shown = source.value ?: held.takeIf { preparing || review != null } ?: return
    val openWeekReview = LocalWeekReview.current
    var error by remember(shown.id, shown.heads) { mutableStateOf<String?>(null) }
    val latestShown by rememberUpdatedState(shown)
    var visible by remember { mutableStateOf(true) }
    DisposableEffect(vm) { onDispose {
        visible = false
        review?.let { vm.repo.closeAssistantCommit(it.lease) }
    } }
    val currentlyResumed by rememberUpdatedState(clock.resumed)
    Card(Modifier.fillMaxWidth().testTag(if (sourceSessionId == null) "proactive-daily-coach" else "proactive-session-coach"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ton prochain geste", style = MaterialTheme.typography.labelLarge)
            Text(shown.title, style = MaterialTheme.typography.titleLarge)
            Text(shown.explanation)
            shown.evidence.forEach { Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (sourceSessionId == null && state.settings.assistantHealthAccess) ProactiveObservedSignals(clock)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = {
                if (preparing || !clock.resumed) return@Button
                preparing = true
                scope.launch {
                    try {
                        review = prepareProactiveCoachReview(vm, shown,
                            { visible && currentlyResumed && latestShown.id == shown.id && latestShown.heads == shown.heads }, navigate, openWeekReview)
                    } catch (cancelled: CancellationException) { throw cancelled }
                      catch (failure: IllegalStateException) { error = failure.message }
                      catch (failure: IllegalArgumentException) { error = failure.message }
                      catch (_: Exception) { error = "La proposition n’a pas pu être relue. Réessaie depuis le journal actuel." }
                    finally { preparing = false }
                }
            }, enabled = !preparing && review == null, modifier = Modifier.testTag("proactive-coach-review")) {
                Text(if (preparing) "Relecture…" else shown.resolution.label ?: "Vérifier la proposition")
            }
            Text("Préparé sur ton téléphone à partir du journal. Tu valides toute modification.",
                style = MaterialTheme.typography.labelSmall)
        }
    }
    review?.let { current -> ProactiveCoachReviewHost(vm, current, { review = null }, started) }
}

/** Observations only: their presence or value never silently selects a lighter dose. */
@Composable
private fun ProactiveObservedSignals(clock: CivilClockReading) {
    val signals = rememberTodayHealthSignalRead(clock).value.orEmpty().filter {
        it.key.startsWith("sleep_duration|") || it.key.startsWith("sleep_window|") || it.key.startsWith("resting_heart_rate|")
    }
    if (signals.isEmpty()) return
    val window = LocalContext.current.healthActivity()?.window
    DisposableEffect(window) {
        val release = HealthWindowPrivacy.acquire(window)
        onDispose { release() }
    }
    Column(Modifier.testTag("proactive-coach-observed-signals"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Observations disponibles, sans score de récupération", style = MaterialTheme.typography.labelMedium)
        signals.forEach { signal -> Text("${signal.label} : ${signal.value} · ${signal.source} · ${signal.at.atZone(clock.zone)}",
            style = MaterialTheme.typography.bodySmall) }
    }
}
