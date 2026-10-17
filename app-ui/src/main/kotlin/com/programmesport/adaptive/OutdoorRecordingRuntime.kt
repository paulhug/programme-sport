package com.programmesport.adaptive

import com.programmesport.outing.*
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class OutdoorRecordingPhase { EMPTY, RECORDING, PAUSED, INTERRUPTED, FINISHED }
data class OutdoorRecordedView(
    val metadata: OutingMetadata? = null,
    val phase: OutdoorRecordingPhase = OutdoorRecordingPhase.EMPTY,
    val report: RecordingRecovery.Report? = null,
    val samples: Int = 0,
    val rejected: Int = 0,
    val incomplete: Boolean = false,
    val message: String? = null,
)

/** Application-owned runtime; the foreground service owns acquisition, the UI only issues explicit actions. */
class OutdoorRecordingRuntime(val store: OutingStore, private val now: () -> Instant = Instant::now) {
    private val lock=Mutex()
    private var session: OutdoorUse.Session?=null
    private var metadata: OutingMetadata?=null
    private var marks=mutableListOf<OutingMark>()
    private var incomplete=false
    private val mutable=MutableStateFlow(OutdoorRecordedView())
    val state=mutable.asStateFlow()
    private val positionMutable=MutableStateFlow(OutdoorLocationState())
    val position=positionMutable.asStateFlow()
    fun position(fix:OutdoorLocationFix?, precise:Boolean) {
        positionMutable.value=if(fix==null || !fix.valid()) OutdoorLocationState() else OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
            if(precise) OutdoorLocationPermission.PRECISE else OutdoorLocationPermission.APPROXIMATE,fix)
    }
    private val historyMutable=MutableStateFlow<List<OutingMetadata>>(emptyList())
    val history=historyMutable.asStateFlow()
    @Volatile var serviceAttached=false
        internal set
    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) {lock.withLock {block()}}
    suspend fun refresh() = io {
        val all=store.ids().mapNotNull {store.metadata(it)}.sortedByDescending {it.consentedAt}
        historyMutable.value=all
        if (metadata==null) {
            val active=all.firstOrNull {store.loadRecording(it.id)?.phase!=RecorderPhase.STOPPED}
            val selected=active ?: all.firstOrNull()
            if(selected!=null) load(selected.id)
        }
    }
    private fun load(id: String) {
        check(session==null || !serviceAttached) { "Un enregistrement est déjà actif." }
        val meta=requireNotNull(store.metadata(id));val saved=requireNotNull(store.loadRecording(id))
        metadata=meta;marks=store.readMarks(id).toMutableList()
        incomplete=marks.any {it.kind==OutingMarkKind.INTERRUPT} || saved.phase!=RecorderPhase.STOPPED
        session=null
        mutable.value=view(saved,if(saved.phase==RecorderPhase.STOPPED) OutdoorRecordingPhase.FINISHED else OutdoorRecordingPhase.INTERRUPTED)
    }
    suspend fun inspect(id: String) = io { load(id) }
    suspend fun start(kind: OutdoorKind,title: String,plannedM: Double?,routeId: String?,consented: Boolean,permission: Boolean) = io {
        check(consented && permission) { "Consentement et autorisation de localisation nécessaires." }
        check(mutable.value.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) { "Terminez d’abord la sortie ouverte." }
        val at=now(); val meta=OutingMetadata(UUID.randomUUID().toString(),kind,title.take(300),at.toEpochMilli(),plannedM,routeId)
        store.create(meta);metadata=meta;incomplete=false;marks=mutableListOf(OutingMark(OutingMarkKind.START,at.toEpochMilli()))
        val created=OutdoorUse.Session(meta.id,kind,plannedM,store);created.start(at);session=created
        mutable.value=view(created.summary(),OutdoorRecordingPhase.RECORDING)
        historyMutable.value=listOf(meta)+historyMutable.value
    }
    suspend fun accept(lat: Double,lon: Double,at: Instant,accuracy: Double?,elevation: Double?) = io {
        val current=session ?: return@io
        if(current.phase!=RecorderPhase.RECORDING) return@io
        current.accept(lat,lon,at,accuracy,elevation)
        mutable.value=view(current.summary(),OutdoorRecordingPhase.RECORDING)
    }
    suspend fun pause() = io {
        val current=requireNotNull(session);val at=now();current.pause(at);positionMutable.value=OutdoorLocationState()
        marks+=OutingMark(OutingMarkKind.PAUSE,at.toEpochMilli())
        mutable.value=view(current.summary(),OutdoorRecordingPhase.PAUSED)
    }
    suspend fun resume(consented: Boolean,permission: Boolean) = io {
        check(consented && permission) { "Autorisez la localisation avant de reprendre." }
        val meta=requireNotNull(metadata)
        val at=now()
        val current=session ?: run {
            val saved=requireNotNull(store.loadRecording(meta.id));marks=store.readMarks(meta.id).toMutableList()
            check(saved.phase!=RecorderPhase.STOPPED)
            val interruption=OutingMark(OutingMarkKind.INTERRUPT,at.toEpochMilli())
            store.appendMark(meta.id,interruption);marks+=interruption;incomplete=true
            OutdoorUse.Session.restore(saved.copy(phase=RecorderPhase.PAUSED),marks,meta.plannedM,store).also {session=it}
        }
        current.resume(at);marks+=OutingMark(OutingMarkKind.RESUME,at.toEpochMilli())
        mutable.value=view(current.summary(),OutdoorRecordingPhase.RECORDING)
    }
    suspend fun interrupt(reason: String) = io {
        val meta=metadata ?: return@io
        positionMutable.value=OutdoorLocationState()
        if(mutable.value.phase==OutdoorRecordingPhase.FINISHED) return@io
        val mark=OutingMark(OutingMarkKind.INTERRUPT,now().toEpochMilli());store.appendMark(meta.id,mark)
        marks+=mark;incomplete=true;session=null
        mutable.value=view(requireNotNull(store.loadRecording(meta.id)),OutdoorRecordingPhase.INTERRUPTED).copy(message=reason)
    }
    suspend fun finish() = io {
        check(mutable.value.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))
        positionMutable.value=OutdoorLocationState()
        val meta=requireNotNull(metadata);val at=now()
        val current=session ?: OutdoorUse.Session.restore(requireNotNull(store.loadRecording(meta.id)).copy(phase=RecorderPhase.PAUSED),store.readMarks(meta.id),meta.plannedM,store)
        current.stop(at);marks=store.readMarks(meta.id).toMutableList();session=null
        mutable.value=view(requireNotNull(store.loadRecording(meta.id)),OutdoorRecordingPhase.FINISHED)
    }
    suspend fun export(id: String): String = io {
        check(store.loadRecording(id)?.phase==RecorderPhase.STOPPED) { "Terminez la sortie avant l’export." }
        RecordedGpx.write(store.readJournal(id),store.readMarks(id))
    }
    suspend fun delete(id: String) = io {
        check(!serviceAttached || metadata?.id!=id) { "Terminez le suivi avant sa suppression." }
        store.deleteRecording(id)
        if(metadata?.id==id) {metadata=null;session=null;mutable.value=OutdoorRecordedView()}
        historyMutable.value=historyMutable.value.filterNot {it.id==id}
    }
    fun failure(message: String) { mutable.value=mutable.value.copy(message=message) }
    private fun view(saved: RecordingSummary,phase: OutdoorRecordingPhase): OutdoorRecordedView {
        val good=saved.samples.count {it.use in setOf(SampleUse.ACCEPTED,SampleUse.STILL)}
        return OutdoorRecordedView(metadata,phase,RecordingRecovery.from(saved,marks),good,saved.samples.size-good,incomplete)
    }
}
