package com.programmesport.outing

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable enum class OutingMarkKind { START, PAUSE, RESUME, STOP, INTERRUPT }
@Serializable data class OutingMark(val kind: OutingMarkKind, val timeMs: Long, val afterSamples: Int? = null)
@Serializable data class OutingMetadata(
    val id: String, val kind: OutdoorKind, val title: String,
    val consentedAt: Long, val plannedM: Double? = null, val routeId: String? = null,
    /** Contexte de l'appareil au départ volontaire ; aucune déduction GPS. Null = historique inconnu. */
    val departureZone: String? = null,
)
@Serializable private data class OutingFrame(
    val metadata: OutingMetadata? = null, val sample: GpsSample? = null, val mark: OutingMark? = null,
)

/** Platform boundary of Grok's journal. Android supplies authenticated encrypted, forced writes. */
interface OutingPersistence {
    fun append(id: String, line: String)
    fun lines(id: String): List<String>
    fun boundedLines(id: String, maxBytes: Int, maxFrames: Int): List<String> {
        val result=lines(id)
        if(result.size>maxFrames || result.sumOf {it.toByteArray(Charsets.UTF_8).size.toLong()}>maxBytes)
            throw OutdoorTraceFailure(OutdoorTraceProblem.TOO_LARGE)
        return result
    }
    /** Must publish atomically, refuse an existing identity, and encrypt with the destination device key. */
    fun importAbsent(id: String, lines: List<String>): Unit = error("Restauration atomique non disponible sur cet hôte.")
    fun ids(): List<String>
    fun delete(id: String): Boolean
}

/** G49 recording-only port: one event journal, no plaintext store or parallel recorder. */
class OutingStore(private val storage: OutingPersistence) {
    private val json = Json { ignoreUnknownKeys = true }
    fun create(metadata: OutingMetadata) {
        require(metadata.departureZone == null || metadata.departureZone in java.time.ZoneId.getAvailableZoneIds())
        require(metadata.id.isNotBlank() && metadata.title.length <= 300)
        require(metadata.plannedM == null || metadata.plannedM.isFinite() && metadata.plannedM >= 0)
        check(storage.lines(metadata.id).isEmpty()) { "Cet enregistrement existe déjà." }
        storage.append(metadata.id, json.encodeToString(OutingFrame(metadata = metadata)))
    }
    fun portableFrames(id: String) = storage.boundedLines(id,OutdoorTraceBackup.MAX_SOURCE_BYTES,OutdoorTraceBackup.MAX_FRAMES)
    fun validatePortable(id: String, lines: List<String>) {
        require(id.matches(Regex("[a-zA-Z0-9-]{1,100}")))
        require(lines.size in 3..OutdoorTraceBackup.MAX_FRAMES &&
            lines.sumOf {it.toByteArray(Charsets.UTF_8).size.toLong()} <= OutdoorTraceBackup.MAX_SOURCE_BYTES)
        val decoded=lines.map {
            com.programmesport.InputLimits.json(it,65536)
            com.programmesport.Codec.json.decodeFromString<OutingFrame>(it)
        }
        val meta=requireNotNull(decoded.first().metadata)
        require(meta.departureZone == null || meta.departureZone in java.time.ZoneId.getAvailableZoneIds())
        require(meta.id==id && meta.title.length<=300 && meta.consentedAt>=0 &&
            (meta.plannedM==null || meta.plannedM.isFinite() && meta.plannedM>=0))
        require(decoded.count {it.metadata!=null}==1 && decoded.all {
            listOf(it.metadata,it.sample,it.mark).count {value->value!=null}==1
        })
        val marks=orderedMarks(decoded)
        require(marks.firstOrNull()?.kind==OutingMarkKind.START && marks.lastOrNull()?.kind==OutingMarkKind.STOP &&
            marks.count {it.kind==OutingMarkKind.START}==1 && marks.count {it.kind==OutingMarkKind.STOP}==1 &&
            marks.zipWithNext().all {(a,b)->b.timeMs>=a.timeMs} && marks.all {it.timeMs>=0})
        decoded.mapNotNull {it.sample}.forEach {p ->
            require(p.lat.isFinite() && p.lon.isFinite() && p.timeMs>=0 &&
                (p.elevationM==null || p.elevationM.isFinite()) && (p.accuracyM==null || p.accuracyM.isFinite()))
            if(p.use in setOf(SampleUse.ACCEPTED,SampleUse.STILL)) require(p.lat in -90.0..90.0 && p.lon in -180.0..180.0 &&
                (p.accuracyM==null || p.accuracyM in 0.0..40.0))
        }
    }
    fun restorePortable(id: String, lines: List<String>): Boolean {
        validatePortable(id,lines)
        if(id in storage.ids()) {
            if(portableFrames(id)!=lines) throw OutdoorTraceFailure(OutdoorTraceProblem.IDENTITY_CONFLICT)
            return false
        }
        storage.importAbsent(id,lines)
        return true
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
