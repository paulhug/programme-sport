package com.programmesport.adaptive

import com.programmesport.outing.*
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class OutdoorRecordingPhase { EMPTY, RECORDING, PAUSED, INTERRUPTED, FINISHED }
internal data class OutdoorDiscardProgress(val id:String,val slow:Boolean=false)
data class OutdoorRecordedView(
    val metadata: OutingMetadata? = null,
    val phase: OutdoorRecordingPhase = OutdoorRecordingPhase.EMPTY,
    val report: RecordingRecovery.Report? = null,
    val samples: Int = 0,
    val rejected: Int = 0,
    val incomplete: Boolean = false,
    val message: String? = null,
    val lastMeasureAt: Long? = null,
)

/** Application-owned runtime; the foreground service owns acquisition, the UI only issues explicit actions. */
class OutdoorRecordingRuntime(val store: OutingStore, private val now: () -> Instant = Instant::now) {
    private val lock=Mutex()
    private val recordingIo=Dispatchers.IO.limitedParallelism(1)
    private var session: OutdoorUse.Session?=null
    private var metadata: OutingMetadata?=null
    private var marks=mutableListOf<OutingMark>()
    private var incomplete=false
    private val mutable=MutableStateFlow(OutdoorRecordedView())
    val state=mutable.asStateFlow()
    private val discardMutable=MutableStateFlow<OutdoorDiscardProgress?>(null)
    internal val discardProgress=discardMutable.asStateFlow()
    internal fun claimDiscard(id:String)=discardMutable.compareAndSet(null,OutdoorDiscardProgress(id))
    internal fun slowDiscard(id:String) {discardMutable.update {if(it!=null && it.id==id) it.copy(slow=true) else it}}
    internal fun endDiscard(id:String) {discardMutable.update {if(it?.id==id) null else it}}
    private val positionMutable=MutableStateFlow(OutdoorLocationState())
    val position=positionMutable.asStateFlow()
    fun position(fix:OutdoorLocationFix?, precise:Boolean, status:OutdoorLocationStatus=OutdoorLocationStatus.INACTIVE) {
        val permission=if(precise) OutdoorLocationPermission.PRECISE else OutdoorLocationPermission.APPROXIMATE
        positionMutable.value=if(fix==null || !fix.valid()) OutdoorLocationState(status,
            if(status==OutdoorLocationStatus.INACTIVE) OutdoorLocationPermission.NONE else permission)
        else OutdoorLocationState(OutdoorLocationStatus.ACTIVE,permission,fix)
    }
    fun elapsedNow():Long? {
        val view=state.value
        if(view.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED)) return view.report?.elapsedMs
        val start=view.metadata?.consentedAt ?: return null
        return (now().toEpochMilli()-start).takeIf {it>=0}
    }
    private val historyMutable=MutableStateFlow<List<OutingMetadata>>(emptyList())
    val history=historyMutable.asStateFlow()
    private val restoredMutable=MutableStateFlow<OutdoorTraceRestoreResult?>(null)
    val restoredTrace=restoredMutable.asStateFlow()
    private val noticeMutable=MutableStateFlow<OutingNotification.Card?>(null)
    /** État pour la barre de Claude. Pas une seconde barre, pas un second GPS. */
    val notice=noticeMutable.asStateFlow()
    /** Fuseau relevé au départ, dans ce processus seulement. Une restauration ne le réinvente pas. */
    @Volatile var departureZone: ZoneId?=null
        private set
    @Volatile private var lastSampleUse: SampleUse?=null
    /** Guidage actif (G52–G55) ouvert par la personne sur le tracé suivi ; reçoit la même position, sans second GPS. */
    private val guidanceMutable=MutableStateFlow<OutdoorGuidanceRuntime?>(null)
    internal val guidanceChanges=guidanceMutable.asStateFlow()
    @Volatile var guidance: OutdoorGuidanceRuntime?=null
        set(value){field=value;guidanceMutable.value=value}
    @Volatile var serviceAttached=false
        private set
    @Volatile private var serviceOwner:String?=null
    @Volatile internal var serviceGeneration:Long=0L
        private set
    private val admissionLock=Any()
    private var admission=UUID.randomUUID().toString()
    private var resetting=false
    private var pendingStartRequest:OutdoorRecordingStartRequest?=null
    private var admittedStartRequest:OutdoorRecordingStartRequest?=null
    private val startReceiptMutable=MutableStateFlow<OutdoorRecordingStartReceipt?>(null)
    internal val startReceipt=startReceiptMutable.asStateFlow()
    internal fun prepareStartRequest(expected:OutdoorRecordedView):OutdoorRecordingStartRequest?=synchronized(admissionLock) {
        if(resetting || admittedStartRequest!=null || mutable.value!==expected || expected.phase in setOf(OutdoorRecordingPhase.RECORDING,
                OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))return@synchronized null
        OutdoorRecordingStartRequest(UUID.randomUUID().toString(),admission,expected).also {
            pendingStartRequest=it;startReceiptMutable.value=null
        }
    }
    internal fun retireStartRequest(request:OutdoorRecordingStartRequest)=synchronized(admissionLock) {
        if(pendingStartRequest===request)pendingStartRequest=null
    }
    internal fun startRequestCurrent(id:String,ticket:String?):Boolean=synchronized(admissionLock) {
        val request=pendingStartRequest
        !resetting && request!=null && request.id==id && request.ticket==ticket && ticket==admission && mutable.value===request.expected
    }
    @Volatile private var acquisition:OutdoorRecordingAcquisition?=null
    private var continuityLive=false
    private var lastAcquiredFixNanos:Long?=null
    internal fun commandTicket():String?=synchronized(admissionLock) {admission.takeUnless {resetting}}
    internal fun commandTarget(expectedId:String?):OutdoorRecordingCommandTarget?=synchronized(admissionLock) {
        if(resetting || expectedId==null || mutable.value.metadata?.id!=expectedId)null
        else OutdoorRecordingCommandTarget(admission,expectedId)
    }
    internal fun matchesCommandTarget(target:OutdoorRecordingCommandTarget):Boolean=synchronized(admissionLock) {
        !resetting && target.ticket==admission && mutable.value.metadata?.id==target.recordingId
    }
    internal fun matchesServiceScope(owner:String,scope:OutdoorRecordingWorkScope):Boolean=synchronized(admissionLock) {
        !resetting && serviceOwner==owner && scope.ticket==admission && mutable.value.metadata?.id==scope.recordingId &&
            (scope.acquisition==null || acquisition===scope.acquisition)
    }
    private fun ownsAcquisition(token:OutdoorRecordingAcquisition)=matchesServiceScope(token.owner,
        OutdoorRecordingWorkScope(token.ticket,token.recordingId,token))
    internal fun retireAcquisition(token:OutdoorRecordingAcquisition):Boolean=synchronized(admissionLock) {
        if(acquisition!==token)return@synchronized false
        acquisition=null;positionMutable.value=OutdoorLocationState();true
    }
    private fun retireAcquisitionLocked() {synchronized(admissionLock) {acquisition=null};continuityLive=false;lastAcquiredFixNanos=null}
    internal suspend fun beginAcquisition(owner:String,ticket:String,recordingId:String,startedNanos:Long,precise:Boolean):OutdoorRecordingAcquisition?=io {
        if(!matchesServiceScope(owner,OutdoorRecordingWorkScope(ticket,recordingId)) ||
            mutable.value.phase!=OutdoorRecordingPhase.RECORDING || startedNanos<0)return@io null
        val current=session ?: return@io null
        synchronized(admissionLock) {acquisition=null}
        if(continuityLive) {
            marks+=current.interruptAcquisition(now());incomplete=true
        }
        continuityLive=false;lastAcquiredFixNanos=null
        val problem=guidance?.holdOutcome()
        val token=OutdoorRecordingAcquisition(owner,ticket,recordingId,startedNanos,precise)
        synchronized(admissionLock) {acquisition=token}
        position(null,precise,OutdoorLocationStatus.WAITING)
        mutable.value=liveView(current.metrics()).copy(message=problem)
        token
    }
    internal fun sourceStatus(token:OutdoorRecordingAcquisition,status:OutdoorLocationStatus,message:String?=null):Boolean=synchronized(admissionLock) {
        if(!ownsAcquisition(token))return@synchronized false
        position(null,token.precise,status)
        if(message!=null)mutable.value=mutable.value.copy(message=message)
        true
    }
    internal suspend fun acceptFromService(token:OutdoorRecordingAcquisition,fix:OutdoorLocationFix,at:Instant,
        elevation:Double?,nowNanos:()->Long,admitted:()->Boolean):Boolean=io {
        if(!ownsAcquisition(token) || mutable.value.phase!=OutdoorRecordingPhase.RECORDING || !admitted() ||
            fix.elapsedRealtimeNanos<token.startedNanos || !fix.fresh(nowNanos()))return@io false
        val previous=lastAcquiredFixNanos
        if(previous!=null && fix.elapsedRealtimeNanos<=previous)return@io false
        if(previous!=null && fix.elapsedRealtimeNanos-previous>30_000_000_000L && continuityLive) {
            val current=session ?: return@io false
            marks+=current.interruptAcquisition(now());incomplete=true;continuityLive=false
            guidance?.holdOutcome()
        }
        // The fix is published BEFORE the sample: acceptLocked publishes the new sample count, and an observer
        // released by that count (another thread since recording IO has its own lane) must already read this
        // position. A refused write still retires the acquisition and clears the position inside acceptLocked.
        if(fix.fresh(nowNanos()))position(fix,token.precise)
        acceptLocked(fix.point.lat,fix.point.lon,at,fix.accuracyM,elevation)
        if(lastSampleUse in setOf(SampleUse.ACCEPTED,SampleUse.STILL))lastAcquiredFixNanos=fix.elapsedRealtimeNanos
        else if(lastSampleUse==SampleUse.GAP)lastAcquiredFixNanos=null
        if(!ownsAcquisition(token) || !admitted()) {if(positionMutable.value.fix===fix)positionMutable.value=OutdoorLocationState()}
        true
    }
    private fun requireRecordingIdentity(expectedId:String?) {
        if(expectedId!=null && metadata?.id!=expectedId)throw OutdoorRecordingCommandExpired()
    }
    private fun requireCommandTicket()=checkNotNull(commandTicket()) {"Réinitialisation en cours : aucun démarrage de sortie."}
    private fun currentTicket(ticket:String)=synchronized(admissionLock) {!resetting && ticket==admission}
    private fun requireCurrentTicket(ticket:String) {check(currentTicket(ticket)) {"Cette commande de sortie a expiré."}}
    internal fun clearPositionFromService(owner:String,ticket:String)=synchronized(admissionLock) {
        if(serviceOwner==owner && !resetting && ticket==admission) positionMutable.value=OutdoorLocationState()
    }
    internal suspend fun attachService(owner:String,ticket:String):Boolean=attachService(owner,ticket,null)
    internal suspend fun attachService(owner:String,ticket:String,expectedRecordingId:String?):Boolean=attachService(owner,ticket,expectedRecordingId,null)
    internal suspend fun attachService(owner:String,ticket:String,expectedRecordingId:String?,startRequestId:String?):Boolean=io {
        if(startRequestId!=null && !startRequestCurrent(startRequestId,ticket))return@io false
        if(!currentTicket(ticket) || expectedRecordingId!=null && metadata?.id!=expectedRecordingId ||
            serviceOwner!=null && serviceOwner!=owner) return@io false
        if(serviceOwner!=owner)serviceGeneration++
        serviceOwner=owner;serviceAttached=true
        true
    }
    internal suspend fun releaseService(owner:String,ticket:String,cleanStop:Boolean,reason:String):Boolean=
        releaseService(owner,ticket,mutable.value.metadata?.id,cleanStop,reason)
    internal suspend fun releaseService(owner:String,ticket:String,expectedId:String?,cleanStop:Boolean,reason:String):Boolean=io {
        if(!matchesServiceScope(owner,OutdoorRecordingWorkScope(ticket,expectedId))) return@io false
        try {
            if(mutable.value.phase!=OutdoorRecordingPhase.INTERRUPTED) noticeMutable.value=null
            if(!cleanStop) interruptLocked(reason)
        } finally {serviceOwner=null;serviceAttached=false}
        true
    }
    internal suspend fun interruptFromService(owner:String,ticket:String,reason:String)=
        interruptFromService(owner,OutdoorRecordingWorkScope(ticket,mutable.value.metadata?.id),reason)
    internal suspend fun interruptFromService(owner:String,scope:OutdoorRecordingWorkScope,reason:String):Boolean=io {
        if(!matchesServiceScope(owner,scope))return@io false
        interruptLocked(reason);true
    }
    // The recording journal has its own view of the IO pool: a view created by limitedParallelism is not counted in
    // the 64 shared IO threads, so unrelated blocked IO (imports, other screens) can never starve a recording or a
    // history read. Its single lane matches the existing lock: commands stay serialized in the same order.
    private suspend fun <T> io(block: () -> T): T = withContext(recordingIo) {lock.withLock {block()}}
    suspend fun refresh() = io {refreshLocked()}
    // A stopped recording never becomes active again: remember it (RAM only) instead of decrypting it on every refresh.
    private val knownStopped=HashSet<String>()
    private fun refreshLocked() {
        val all=store.ids().mapNotNull {store.metadata(it)}.sortedByDescending {it.consentedAt}
        historyMutable.value=all
        knownStopped.retainAll(all.map {it.id}.toSet())
        if (metadata==null) {
            val active=all.firstOrNull { meta -> meta.id !in knownStopped &&
                (store.loadRecording(meta.id)?.phase!=RecorderPhase.STOPPED).also { running -> if(!running)knownStopped+=meta.id } }
            val selected=active ?: all.firstOrNull()
            if(selected!=null) load(selected.id)
        }
    }
    private fun load(id: String) {
        check(metadata?.id == id || mutable.value.phase !in setOf(OutdoorRecordingPhase.RECORDING,
            OutdoorRecordingPhase.PAUSED, OutdoorRecordingPhase.INTERRUPTED)) {
            "Termine la sortie ouverte avant de consulter une autre trace."
        }
        check(session==null || !serviceAttached) { "Un enregistrement est déjà actif." }
        val meta=requireNotNull(store.metadata(id));val saved=requireNotNull(store.loadRecording(id))
        retireAcquisitionLocked()
        metadata=meta;marks=store.readMarks(id).toMutableList()
        incomplete=marks.any {it.kind==OutingMarkKind.INTERRUPT} || saved.phase!=RecorderPhase.STOPPED
        session=null
        departureZone=null
        lastSampleUse=saved.samples.lastOrNull()?.use
        mutable.value=view(saved,if(saved.phase==RecorderPhase.STOPPED) OutdoorRecordingPhase.FINISHED else OutdoorRecordingPhase.INTERRUPTED)
    }
    suspend fun inspect(id: String) = io { load(id) }
    /** Read-only history selection is conditional on the exact presentation, never a command to a resumed outing. */
    internal suspend fun inspectIfCurrent(id:String,expected:OutdoorRecordedView,ticket:String):OutdoorRecordedView?=io {
        if(!currentTicket(ticket) || mutable.value!==expected || mutable.value.phase in setOf(
                OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))return@io null
        load(id)
        mutable.value
    }
    /** Read-only lookup by the recorded route identity. Never changes the active recording. */
    internal suspend fun atlasTraces(routeId:String,requestedId:String?):Pair<AtlasTrace?,AtlasTrace?> = io {
        fun trace(meta:OutingMetadata):AtlasTrace? {
            val saved=if(session?.id==meta.id)session?.summary() else store.loadRecording(meta.id)
            return saved?.let {AtlasTrace(meta,it,if(session?.id==meta.id)marks.toList() else store.readMarks(meta.id))}
        }
        val candidates=store.ids().mapNotNull {store.metadata(it)}.filter {it.routeId==routeId}.sortedByDescending {it.consentedAt}
        val primary=if(requestedId!=null) candidates.firstOrNull {it.id==requestedId}?.let(::trace)
            else candidates.asSequence().mapNotNull(::trace).firstOrNull {it.summary.phase==RecorderPhase.STOPPED}
        val reference=primary?.let {current->candidates.asSequence().filter {it.id!=current.metadata.id && it.consentedAt<current.metadata.consentedAt}
            .mapNotNull(::trace).firstOrNull {it.summary.phase==RecorderPhase.STOPPED}}
        primary to reference
    }

    suspend fun start(kind: OutdoorKind,title: String,plannedM: Double?,routeId: String?,consented: Boolean,permission: Boolean) =
        startWithTicket(requireCommandTicket(),kind,title,plannedM,routeId,consented,permission)
    internal suspend fun startWithTicket(ticket:String,kind:OutdoorKind,title:String,plannedM:Double?,routeId:String?,consented:Boolean,permission:Boolean)=
        io {startLocked(ticket,kind,title,plannedM,routeId,consented,permission)}
    /** Refresh and START share the canonical mutex: an old empty-screen START cannot rebind after discovering another outing. */
    internal suspend fun startFromService(owner:String,scope:OutdoorRecordingWorkScope,kind:OutdoorKind,title:String,
        plannedM:Double?,routeId:String?,consented:Boolean,permission:Boolean):Boolean=
        startFromService(owner,scope,kind,title,plannedM,routeId,consented,permission,null)
    internal suspend fun startFromService(owner:String,scope:OutdoorRecordingWorkScope,kind:OutdoorKind,title:String,
        plannedM:Double?,routeId:String?,consented:Boolean,permission:Boolean,startRequestId:String?):Boolean=io {
        if(!matchesServiceScope(owner,scope) || startRequestId!=null && !startRequestCurrent(startRequestId,scope.ticket))return@io false
        refreshLocked()
        scope.recordingId=mutable.value.metadata?.id
        if(startRequestId!=null && !startRequestCurrent(startRequestId,scope.ticket))return@io false
        if(mutable.value.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
            mutable.value=mutable.value.copy(message="Une sortie non terminée reste ouverte. Reprends-la ou termine-la ; aucun nouvel enregistrement n’a été créé.")
            return@io false
        }
        // Admission is atomic with retirement/supersession. Once IO begins, an admitted
        // start may finish; a newer UI cannot cancel its journal write or claim its receipt.
        val admitted=if(startRequestId==null)null else synchronized(admissionLock) {
            if(!startRequestCurrent(startRequestId,scope.ticket))return@io false
            pendingStartRequest!!.also {pendingStartRequest=null;admittedStartRequest=it}
        }
        try {
            startLocked(requireNotNull(scope.ticket),kind,title,plannedM,routeId,consented,permission)
            scope.recordingId=mutable.value.metadata?.id
            if(admitted!=null)startReceiptMutable.value=OutdoorRecordingStartReceipt(admitted.id,
                admitted.ticket,requireNotNull(scope.recordingId))
            true
        } finally {
            synchronized(admissionLock) {if(admittedStartRequest===admitted)admittedStartRequest=null}
        }
    }
    private fun startLocked(ticket:String,kind:OutdoorKind,title:String,plannedM:Double?,routeId:String?,consented:Boolean,permission:Boolean) {
        requireCurrentTicket(ticket)
        check(consented && permission) { "Consentement et autorisation de localisation nécessaires." }
        check(mutable.value.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) { "Termine d’abord la sortie ouverte." }
        synchronized(admissionLock) {pendingStartRequest=null;startReceiptMutable.value=null}
        // This is a new recording, not a resume. Retire an older guidance checkpoint
        // before creating its identity, including after recreation from canonical STOP.
        retireAcquisitionLocked()
        guidance?.prepareNewRecording()
        val at=now(); val meta=OutingMetadata(UUID.randomUUID().toString(),kind,title.take(300),at.toEpochMilli(),plannedM,routeId,java.time.ZoneId.systemDefault().id.takeIf {it in java.time.ZoneId.getAvailableZoneIds()})
        store.create(meta);metadata=meta;incomplete=false;marks=mutableListOf(OutingMark(OutingMarkKind.START,at.toEpochMilli(),0))
        departureZone=ZoneId.systemDefault();lastSampleUse=null
        val created=OutdoorUse.Session(meta.id,kind,plannedM,store);created.start(at);session=created
        mutable.value=view(created.summary(),OutdoorRecordingPhase.RECORDING)
        historyMutable.value=listOf(meta)+historyMutable.value
    }
    suspend fun accept(lat: Double,lon: Double,at: Instant,accuracy: Double?,elevation: Double?) = io {
        acceptLocked(lat,lon,at,accuracy,elevation)
    }
    private fun acceptLocked(lat:Double,lon:Double,at:Instant,accuracy:Double?,elevation:Double?) {
        val current=session ?: return
        if(current.phase!=RecorderPhase.RECORDING)return
        val sample=try {current.accept(lat,lon,at,accuracy,elevation)} catch(failure:Exception) {
            // The recorder mutates before its synchronous append. Never carry an uncommitted in-memory point
            // into a newer provider acquisition, even if that older provider's failure receipt is retired.
            retireAcquisitionLocked();session=null;positionMutable.value=OutdoorLocationState();incomplete=true
            val guidanceProblem=try {guidance?.holdOutcome()} catch(_:Exception) {
                try {guidance?.output?.pause()} catch(_:Exception) {}
                OutdoorGuidanceRuntime.AUDIO_PAUSE_UNCONFIRMED
            }
            mutable.value=mutable.value.copy(phase=OutdoorRecordingPhase.INTERRUPTED,incomplete=true,
                message=listOfNotNull("Écriture de position non confirmée : enregistrement interrompu. Les derniers compteurs confirmés restent affichés.",guidanceProblem).joinToString(" "))
            throw failure
        }
        lastSampleUse=sample.use
        if(sample.use in setOf(SampleUse.ACCEPTED,SampleUse.STILL))continuityLive=true
        else if(sample.use==SampleUse.GAP)continuityLive=false
        val metrics=current.metrics()
        // Le guidage ne doit jamais interrompre l'enregistrement : une erreur de guidage reste dans le guidage.
        guidance?.let {g-> runCatching {g.onFix(lat,lon,at.toEpochMilli(),accuracy,metrics.distanceM,sample.use,metrics.id)}.onFailure {g.failed(it)}}
        mutable.value=liveView(metrics)
    }
    suspend fun pause() = pauseWithTicket(requireCommandTicket())
    internal suspend fun pauseWithTicket(ticket:String)=pauseWithTicket(ticket,null)
    internal suspend fun pauseWithTicket(ticket:String,expectedRecordingId:String?)=io {
        requireCurrentTicket(ticket)
        requireRecordingIdentity(expectedRecordingId)
        val current=requireNotNull(session);val at=now();current.pause(at);retireAcquisitionLocked();positionMutable.value=OutdoorLocationState()
        marks+=OutingMark(OutingMarkKind.PAUSE,at.toEpochMilli(),current.summary().samples.size)
        val guidanceProblem=guidance?.holdOutcome()
        mutable.value=view(current.summary(),OutdoorRecordingPhase.PAUSED).copy(message=guidanceProblem)
    }
    suspend fun resume(consented: Boolean,permission: Boolean) = resumeWithTicket(requireCommandTicket(),consented,permission)
    internal suspend fun resumeWithTicket(ticket:String,consented:Boolean,permission:Boolean)=resumeWithTicket(ticket,consented,permission,null)
    internal suspend fun resumeWithTicket(ticket:String,consented:Boolean,permission:Boolean,expectedRecordingId:String?)=io {
        requireCurrentTicket(ticket)
        requireRecordingIdentity(expectedRecordingId)
        check(consented && permission) { "Autorise la localisation avant de reprendre." }
        val meta=requireNotNull(metadata)
        val at=now()
        val current=session ?: run {
            val saved=requireNotNull(store.loadRecording(meta.id));marks=store.readMarks(meta.id).toMutableList()
            check(saved.phase!=RecorderPhase.STOPPED)
            val interruption=OutingMark(OutingMarkKind.INTERRUPT,at.toEpochMilli(),saved.samples.size)
            store.appendMark(meta.id,interruption);marks+=interruption;incomplete=true
            OutdoorUse.Session.restore(saved.copy(phase=RecorderPhase.PAUSED),marks,meta.plannedM,store).also {session=it}
        }
        current.resume(at);retireAcquisitionLocked();marks+=OutingMark(OutingMarkKind.RESUME,at.toEpochMilli(),current.summary().samples.size)
        mutable.value=view(current.summary(),OutdoorRecordingPhase.RECORDING)
    }
    suspend fun interrupt(reason: String) = io { interruptLocked(reason) }
    private fun interruptLocked(reason:String) {
        val meta=metadata ?: return
        retireAcquisitionLocked()
        positionMutable.value=OutdoorLocationState()
        if(mutable.value.phase==OutdoorRecordingPhase.FINISHED) return
        val mark=OutingMark(OutingMarkKind.INTERRUPT,now().toEpochMilli(),store.readJournal(meta.id).size);store.appendMark(meta.id,mark)
        marks+=mark;incomplete=true;session=null
        val guidanceProblem=guidance?.holdOutcome()
        mutable.value=view(requireNotNull(store.loadRecording(meta.id)),OutdoorRecordingPhase.INTERRUPTED)
            .copy(message=listOfNotNull(reason,guidanceProblem).joinToString(" "))
    }
    suspend fun finish() = finishWithTicket(requireCommandTicket())
    internal suspend fun finishWithTicket(ticket:String)=finishWithTicket(ticket,null)
    internal suspend fun finishWithTicket(ticket:String,expectedRecordingId:String?)=io {
        requireCurrentTicket(ticket)
        requireRecordingIdentity(expectedRecordingId)
        check(mutable.value.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))
        positionMutable.value=OutdoorLocationState()
        val meta=requireNotNull(metadata);val at=now()
        retireAcquisitionLocked()
        if(session==null && marks.lastOrNull()?.kind!=OutingMarkKind.INTERRUPT) {
            // A recovered UI can finish immediately; persist the interruption before STOP so
            // source quality does not become "complete" after a later process/backup restore.
            store.appendMark(meta.id,OutingMark(OutingMarkKind.INTERRUPT,at.toEpochMilli(),store.readJournal(meta.id).size))
        }
        val current=session ?: OutdoorUse.Session.restore(requireNotNull(store.loadRecording(meta.id)).copy(phase=RecorderPhase.PAUSED),store.readMarks(meta.id),meta.plannedM,store)
        current.stop(at);marks=store.readMarks(meta.id).toMutableList();session=null
        val guidanceProblem=guidance?.closeOutcome()
        departureZone=null;lastSampleUse=null;noticeMutable.value=null
        mutable.value=view(requireNotNull(store.loadRecording(meta.id)),OutdoorRecordingPhase.FINISHED).copy(message=guidanceProblem)
    }
    suspend fun publication(id: String): com.programmesport.OutdoorPublication = io {
        check(metadata?.id==id && mutable.value.phase==OutdoorRecordingPhase.FINISHED)
        com.programmesport.OutdoorJournal.publication(store,id,mutable.value.incomplete,now().toEpochMilli())
    }
    suspend fun backupTrace(id:String,password:CharArray):ByteArray = io {
        OutdoorTraceBackup.export(store,id,password)
    }
    suspend fun restoreTrace(encrypted:ByteArray,password:CharArray,repository:com.programmesport.Repository):Boolean =
        restoreTraceResult(encrypted,password,repository).inserted

    suspend fun restoreTraceResult(encrypted:ByteArray,password:CharArray,repository:com.programmesport.Repository):OutdoorTraceRestoreResult = withContext(Dispatchers.IO) {
        lock.withLock {
            restoredMutable.value=null
            val trace=OutdoorTraceBackup.inspect(encrypted,password)
            val restored=repository.installOutdoorTraceResult(trace.recordingId,trace.fingerprint) {trace.restoreTo(store)}
            restoredMutable.value=restored
            historyMutable.value=store.ids().mapNotNull {store.metadata(it)}.sortedByDescending {it.consentedAt}
            // Restaurer n'autorise ni un deuxième GPS, ni le remplacement d'une sortie ouverte.
            if(!serviceAttached && mutable.value.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))
                load(trace.recordingId)
            restored
        }
    }
    suspend fun hasTrace(id:String):Boolean = io {store.metadata(id)!=null}
    suspend fun canExport(id: String): Boolean = io {
        val saved = store.loadRecording(id) ?: return@io false
        saved.phase == RecorderPhase.STOPPED && RecordedTraceExport.exportable(saved.samples, store.readMarks(id))
    }
    /** Nom proposé, après le même refus qu'à l'écriture. À appeler avant le sélecteur. */
    suspend fun exportName(id: String): String = io { preparedExport(id).name }
    suspend fun export(id: String): String = io { preparedExport(id).xml }
    private fun preparedExport(id: String): RecordedTraceExport.File {
        val saved = store.loadRecording(id) ?: throw RecordedTraceExport.Refused("Export refusé : trace absente. Aucun octet écrit.")
        if (saved.phase != RecorderPhase.STOPPED) throw RecordedTraceExport.Refused(RecordedTraceExport.NOT_FINISHED)
        val meta = requireNotNull(store.metadata(id))
        return RecordedTraceExport.prepare(meta.id, meta.consentedAt, saved.samples, store.readMarks(id), null)
    }
    /**
     * Lecture pour la carte. Pendant l'enregistrement, les échantillons déjà tenus par la session
     * suffisent : le journal chiffré n'est pas relu à chaque point. Sinon une lecture du journal.
     */
    suspend fun measuredReading(id: String): MeasuredTrace.Reading {
        val snap = io {
            val live = session
            if (live != null && live.id == id) live.summary().samples to marks.toList() else null
        }
        return if (snap != null) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            MeasuredTrace.fromSamples(id, snap.first, snap.second)
        } else io { MeasuredTrace.read(store, id) }
    }
    suspend fun delete(id: String) = io {
        check(!serviceAttached || metadata?.id!=id) { "Termine le suivi avant sa suppression." }
        deleteLocked(id)
    }
    /** Same lock order as restore: runtime, journal transaction, then private-file mutation. */
    internal suspend fun deleteConfirmed(id:String,expected:OutdoorRecordedView,ticket:String,
        repository:com.programmesport.Repository,association:com.programmesport.OutdoorJournalReceipt?) = withContext(Dispatchers.IO) {
        val context=currentCoroutineContext()
        lock.withLock {
            fun requireUnchanged() {
                check(currentTicket(ticket) && metadata?.id==id && mutable.value===expected &&
                    expected.phase==OutdoorRecordingPhase.FINISHED && !serviceAttached) {"OUTDOOR_DISCARD_CHANGED"}
            }
            requireUnchanged()
            repository.deleteOutdoorTraceIfUnchanged(id,association) {
                context.ensureActive()
                requireUnchanged()
                deleteLocked(id)
            }
        }
    }
    private fun deleteLocked(id:String) {
        store.deleteRecording(id)
        if(metadata?.id==id) {metadata=null;session=null;departureZone=null;lastSampleUse=null;noticeMutable.value=null;mutable.value=OutdoorRecordedView()}
        historyMutable.value=historyMutable.value.filterNot {it.id==id}
    }
    /** Global erasure must never mistake an asynchronous STOP command for a stopped producer. */
    internal suspend fun purgeForLocalReset(purgeRelated: suspend () -> Unit) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (serviceAttached || mutable.value.phase in setOf(OutdoorRecordingPhase.RECORDING,
                    OutdoorRecordingPhase.PAUSED, OutdoorRecordingPhase.INTERRUPTED))
                throw OutdoorLocalResetRefused(OutdoorLocalResetProblem.RECORDING_NOT_STOPPED)
            // A newly constructed owner can still have an interrupted recording on disk.
            // No refresh/guidance initialization is needed to refuse it before the first purge.
            val unfinished=try {
                store.ids().any { id -> checkNotNull(store.loadRecording(id)) {
                    "Outdoor recording state unavailable."
                }.phase!=RecorderPhase.STOPPED }
            } catch (cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
            catch (failure:Exception) {throw OutdoorLocalResetRefused(OutdoorLocalResetProblem.PURGE_INCOMPLETE,failure)}
            if(unfinished) throw OutdoorLocalResetRefused(OutdoorLocalResetProblem.RECORDING_NOT_STOPPED)
            synchronized(admissionLock) {resetting=true;admission=UUID.randomUUID().toString();pendingStartRequest=null;startReceiptMutable.value=null}
            try {
                // START, RESUME, GPS callbacks and a late onDestroy interrupt all use this mutex.
                // The owner first joins map/altitude preparation, then purges its related stores.
                purgeRelated()
                store.ids().forEach { id -> check(store.deleteRecording(id)) { "Outdoor erasure not acknowledged." } }
                check(store.ids().isEmpty()) { "Outdoor recordings remain after erasure." }
                metadata=null;session=null;marks.clear();incomplete=false
                departureZone=null;lastSampleUse=null;noticeMutable.value=null
                historyMutable.value=emptyList();restoredMutable.value=null
                positionMutable.value=OutdoorLocationState();mutable.value=OutdoorRecordedView()
            } finally {synchronized(admissionLock) {resetting=false}}
        }
    }
    fun showNotice(card: OutingNotification.Card) { noticeMutable.value=card }
    fun clearNotice() { noticeMutable.value=null }
    /** Faits déjà en mémoire. Ne relit pas le journal chiffré. */
    fun notificationFacts(silentForMs: Long?): OutingNotification.Facts {
        val view=state.value
        return OutingNotification.Facts(
            outingId=view.metadata?.id,
            retainedSamples=view.samples,
            movingMs=view.report?.movingMs ?: 0L,
            distanceM=view.report?.distanceM ?: 0.0,
            plannedM=view.metadata?.plannedM,
            placeTitle=view.metadata?.title,
            departureEpochMs=view.metadata?.consentedAt,
            departureZone=if(view.phase==OutdoorRecordingPhase.RECORDING || view.phase==OutdoorRecordingPhase.PAUSED) departureZone else null,
            silentForMs=silentForMs,
            lastUse=lastSampleUse,
            paused=view.phase==OutdoorRecordingPhase.PAUSED,
        )
    }
    fun failure(message: String) { mutable.value=mutable.value.copy(message=message) }
    /** A cold rejected command may explain its refusal, but cannot acquire or alter another owner. */
    internal fun failureBeforeServiceAdmission(ticket:String?,expected:OutdoorRecordedView,message:String):Boolean=synchronized(admissionLock) {
        if(serviceAttached || ticket==null || !currentTicket(ticket) || mutable.value!==expected)return@synchronized false
        mutable.compareAndSet(expected,expected.copy(message=message))
    }
    internal fun failureFromService(owner:String,scope:OutdoorRecordingWorkScope,message:String):Boolean=synchronized(admissionLock) {
        if(!matchesServiceScope(owner,scope))return@synchronized false
        mutable.value=mutable.value.copy(message=message);true
    }
    suspend fun failClosed(message:String) = io {
        retireAcquisitionLocked();guidance?.holdOutcome()
        session=null;positionMutable.value=OutdoorLocationState();incomplete=true
        mutable.value=mutable.value.copy(phase=if(metadata==null) OutdoorRecordingPhase.EMPTY else OutdoorRecordingPhase.INTERRUPTED,incomplete=true,message=message)
    }
    internal suspend fun failClosedFromService(owner:String,ticket:String,message:String)=
        failClosedFromService(owner,OutdoorRecordingWorkScope(ticket,mutable.value.metadata?.id),message)
    internal suspend fun failClosedFromService(owner:String,scope:OutdoorRecordingWorkScope,message:String):Boolean=io {
        if(!matchesServiceScope(owner,scope)) return@io false
        retireAcquisitionLocked()
        val guidanceProblem=guidance?.holdOutcome()
        // A rejected new START must not turn a previous committed STOP into an
        // interrupted outing. Read the current identity, never trust an older UI view.
        val saved=try { metadata?.id?.let {store.loadRecording(it)} }
            catch (_: Exception) { null }
        if(saved?.phase==RecorderPhase.STOPPED) {
            session=null;positionMutable.value=OutdoorLocationState();noticeMutable.value=null
            marks=store.readMarks(saved.id).toMutableList()
            mutable.value=view(saved,OutdoorRecordingPhase.FINISHED).copy(message=guidance?.cleanupProblem
                ?: "La sortie terminée est conservée. La commande n'a pas abouti.")
            scope.recordingId=mutable.value.metadata?.id
            return@io true
        }
        session=null;positionMutable.value=OutdoorLocationState();incomplete=true
        val current=if(mutable.value.metadata?.id==metadata?.id) mutable.value else try {
            requireNotNull(saved)
            marks=store.readMarks(saved.id).toMutableList()
            view(saved,OutdoorRecordingPhase.INTERRUPTED)
        } catch (_: Exception) { OutdoorRecordedView(metadata=metadata,incomplete=true) }
        mutable.value=current.copy(phase=if(metadata==null) OutdoorRecordingPhase.EMPTY else OutdoorRecordingPhase.INTERRUPTED,incomplete=true,message=listOfNotNull(message,guidanceProblem).joinToString(" "))
        scope.recordingId=mutable.value.metadata?.id
        true
    }
    /** Per-fix presentation uses current scalars, without copying or rescanning the raw trace. */
    private fun liveView(saved: RecordingMetrics): OutdoorRecordedView {
        val report=RecordingRecovery.Report(saved.id,saved.distanceM,saved.movingMs,null,saved.averageSpeedMps,null,
            saved.paceSecondsPerKm,saved.ascentM,saved.descentM,saved.elevationPartial,
            setOf(RecordingRecovery.Gap.INSTANT_SPEED_NOT_IN_JOURNAL,RecordingRecovery.Gap.ELAPSED_NOT_IN_JOURNAL))
        return OutdoorRecordedView(metadata,OutdoorRecordingPhase.RECORDING,report,saved.acceptedSamples,
            saved.rejectedSamples,incomplete || saved.acceptedSamples==0 || saved.hasGap,lastMeasureAt=saved.lastMeasureAt)
    }

    private fun view(saved: RecordingSummary,phase: OutdoorRecordingPhase): OutdoorRecordedView {
        val good=saved.samples.count {it.use in setOf(SampleUse.ACCEPTED,SampleUse.STILL)}
        // The live recorder already owns the measured counters. Replaying every historical
        // sample at each GPS callback would make a long outing quadratic in geodesic work.
        // Recovery remains mandatory for a reloaded/stopped journal, never elapsedMs=0.
        val report=if(phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED))
            RecordingRecovery.Report(saved.id,saved.distanceM,saved.movingMs,null,saved.averageSpeedMps,null,
                saved.paceSecondsPerKm,saved.ascentM,saved.descentM,saved.elevationPartial,
                setOf(RecordingRecovery.Gap.INSTANT_SPEED_NOT_IN_JOURNAL,RecordingRecovery.Gap.ELAPSED_NOT_IN_JOURNAL))
        else RecordingRecovery.from(saved,marks)
        var missingTail=false
        if(phase!=OutdoorRecordingPhase.RECORDING) {
            var windowStart:Long?=null
            for(mark in marks) when(mark.kind) {
                OutingMarkKind.START,OutingMarkKind.RESUME -> windowStart=mark.timeMs
                else -> {
                    val from=windowStart
                    if(from!=null) {
                        val last=saved.samples.take(mark.afterSamples ?: saved.samples.size)
                            .lastOrNull {it.timeMs>=from && it.use in setOf(SampleUse.ACCEPTED,SampleUse.STILL)}?.timeMs ?: from
                        if(mark.timeMs-last>30_000) missingTail=true
                    }
                    windowStart=null
                }
            }
        }
        val traceIncomplete=incomplete || good==0 || missingTail || saved.samples.any {it.use==SampleUse.GAP}
        return OutdoorRecordedView(metadata,phase,report,good,saved.samples.size-good,traceIncomplete, lastMeasureAt = saved.samples.lastOrNull { it.use in setOf(SampleUse.ACCEPTED, SampleUse.STILL) }?.timeMs)
    }
}
