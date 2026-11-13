package com.programmesport.adaptive

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModel
import com.programmesport.ActivityState
import com.programmesport.Plan
import com.programmesport.WeekActions
import com.programmesport.Activity
import com.programmesport.Goal
import com.programmesport.Pain
import com.programmesport.Observation
import com.programmesport.Equipment
import java.util.UUID

/** Configuration changes retain unfinished presentation in RAM, never in Android saved state. */
internal class CentralNavigationMemory : ViewModel() {
    private var epoch: Long? = null
    val previewPlan = mutableStateOf<Plan?>(null)
    val previewReview = mutableStateOf<com.programmesport.experience.training.SessionPreviewReview?>(null)
    val routePlan = mutableStateOf<Plan?>(null)
    val routeSessionId = mutableStateOf<String?>(null)
    val assistantPrompt = mutableStateOf("")
    val pendingCreationAnswer = mutableStateOf("")
    val pendingCreationQuestionId = mutableStateOf<String?>(null)
    val activityDraft = mutableStateOf<Activity?>(null)
    val goalDraft = mutableStateOf<Goal?>(null)
    val painDraft = mutableStateOf<Pain?>(null)
    val observationDraft = mutableStateOf<Observation?>(null)
    val equipmentDraft = mutableStateOf<Equipment?>(null)
    val painZonePrefill = mutableStateOf<String?>(null)
    val creationUiState = VolatileUiStateMemory()
    val modalUiState = VolatileUiStateMemory()
    val healthUiState = VolatileUiStateMemory()
    private val sessionUiStates = linkedMapOf<String, VolatileUiStateMemory>()
    private val editorUiStates = linkedMapOf<String, VolatileUiStateMemory>()
    var modalOwner: String? = null
    val progressSelections = ProgressPointSelectionMemory()
    fun sessionUiState(kind: String, id: String): VolatileUiStateMemory {
        val key = "$kind:$id"
        val state = sessionUiStates.getOrPut(key) { VolatileUiStateMemory() }
        while (sessionUiStates.size > 32) {
            val oldest = sessionUiStates.keys.first { it != key }
            sessionUiStates.remove(oldest)?.clear()
        }
        return state
    }
    fun captureOpenEditors() {
        creationUiState.captureCurrent(); modalUiState.captureCurrent(); healthUiState.captureCurrent()
        sessionUiStates.values.forEach { it.captureCurrent() }
        editorUiStates.values.forEach { it.captureCurrent() }
    }
    fun editorUiState(id: String): VolatileUiStateMemory {
        val state = editorUiStates.getOrPut(id) { VolatileUiStateMemory() }
        while (editorUiStates.size > 64) {
            val oldest = editorUiStates.keys.first { it != id }
            editorUiStates.remove(oldest)?.clear()
        }
        return state
    }
    fun releaseEditor(id: String) { editorUiStates.remove(id)?.clear() }
    fun ensureEpoch(current: Long) {
        if (epoch == current) return
        clear()
        epoch = current
    }
    private fun clear() {
        previewPlan.value = null; previewReview.value = null; routePlan.value = null; routeSessionId.value = null; assistantPrompt.value = ""
        pendingCreationAnswer.value = ""; pendingCreationQuestionId.value = null
        activityDraft.value = null; goalDraft.value = null; painDraft.value = null
        observationDraft.value = null; equipmentDraft.value = null; painZonePrefill.value = null
        creationUiState.clear(); modalUiState.clear(); healthUiState.clear(); modalOwner = null
        sessionUiStates.values.forEach(VolatileUiStateMemory::clear); sessionUiStates.clear()
        editorUiStates.values.forEach(VolatileUiStateMemory::clear); editorUiStates.clear()
        progressSelections.clear()
    }
    override fun onCleared() { clear() }
}

/** Android stores only the owner token; its save gesture first snapshots descendant editors into RAM. */
@Composable
internal fun rememberVolatileEditorOwner(memory: CentralNavigationMemory, prefix: String): String {
    val saver = remember(memory, prefix) { Saver<String, String>(
        save = { token -> memory.editorUiState(token).captureCurrent(); token }, restore = { it }) }
    return rememberSaveable(saver = saver) { "$prefix:${UUID.randomUUID()}" }
}

/** Only an exact canonical identity may reopen a prescription after process recreation. */
internal fun centralNavigationPlan(id: String, snapshot: Snapshot): Plan? {
    val candidates = buildList<Plan> {
        snapshot.live?.plan?.takeIf { it.id == id }?.let(::add)
        addAll(snapshot.sessions.map { it.plan }.filter { it.id == id })
        snapshot.activities.filter { it.id == id && it.state == ActivityState.PLANNED && it.targets.isNotEmpty() }
            .map(WeekActions::adoptedPlan).filter { it.id == id }.forEach { add(it) }
    }
    // A template id may have been reused with different doses. Never choose the first one.
    return candidates.distinct().singleOrNull()
}
