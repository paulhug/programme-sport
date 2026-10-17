package com.programmesport.outing

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable enum class OutingMarkKind { START, PAUSE, RESUME, STOP, INTERRUPT }
@Serializable data class OutingMark(val kind: OutingMarkKind, val timeMs: Long, val afterSamples: Int? = null)
@Serializable data class OutingMetadata(
    val id: String, val kind: OutdoorKind, val title: String,
    val consentedAt: Long, val plannedM: Double? = null, val routeId: String? = null,
)
@Serializable private data class OutingFrame(
    val metadata: OutingMetadata? = null, val sample: GpsSample? = null, val mark: OutingMark? = null,
)

/** Platform boundary of Grok's journal. Android supplies authenticated encrypted, forced writes. */
interface OutingPersistence {
    fun append(id: String, line: String)
    fun lines(id: String): List<String>
    fun ids(): List<String>
    fun delete(id: String): Boolean
}

/** G49 recording-only port: one event journal, no plaintext store or parallel recorder. */
class OutingStore(private val storage: OutingPersistence) {
    private val json = Json { ignoreUnknownKeys = true }
    fun create(metadata: OutingMetadata) {
        require(metadata.id.isNotBlank() && metadata.title.length <= 300)
        require(metadata.plannedM == null || metadata.plannedM.isFinite() && metadata.plannedM >= 0)
        check(storage.lines(metadata.id).isEmpty()) { "Cet enregistrement existe déjà." }
        storage.append(metadata.id, json.encodeToString(OutingFrame(metadata = metadata)))
    }
    fun ids() = storage.ids()
    private fun frames(id: String) = storage.lines(id).map { json.decodeFromString<OutingFrame>(it) }
    fun metadata(id: String) = frames(id).firstOrNull()?.metadata
    fun appendJournal(id: String, sample: GpsSample) = storage.append(id, json.encodeToString(OutingFrame(sample = sample)))
    fun readJournal(id: String) = frames(id).mapNotNull { it.sample }
    fun appendMark(id: String, mark: OutingMark) = storage.append(id, json.encodeToString(OutingFrame(mark = mark)))
    private fun orderedMarks(frames:List<OutingFrame>):List<OutingMark> {
        var samples=0
        return frames.mapNotNull {frame->
            if(frame.sample!=null) samples++
            frame.mark?.copy(afterSamples=samples)
        }
    }
    fun readMarks(id: String) = orderedMarks(frames(id))
    // Samples and marks are committed independently, before any derived summary is published.
    fun saveRecording(summary: RecordingSummary) { check(metadata(summary.id) != null) }
    fun loadRecording(id: String): RecordingSummary? {
        val frames = frames(id)
        val meta = frames.firstOrNull()?.metadata ?: return null
        val marks = orderedMarks(frames)
        val phase = when (marks.lastOrNull()?.kind) {
            OutingMarkKind.STOP -> RecorderPhase.STOPPED
            OutingMarkKind.PAUSE, OutingMarkKind.INTERRUPT -> RecorderPhase.PAUSED
            else -> RecorderPhase.RECORDING
        }
        val recorder = ActivityRecorder(id, meta.kind)
        recorder.restore(frames.mapNotNull { it.sample }, phase, marks)
        return recorder.summary().copy(elapsedMs = 0) // Contract: use recover for elapsed time.
    }
    fun recover(id: String): RecordingRecovery.Report? = loadRecording(id)?.let { RecordingRecovery.from(it, readMarks(id)) }
    fun deleteRecording(id: String) = storage.delete(id)
}
