package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.timeline.FutureArm
import com.programmesport.experience.timeline.FutureComparison
import com.programmesport.experience.timeline.FutureComparisonScene
import com.programmesport.experience.timeline.SimulationFutureAdapter
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class SimulationKey(val revision:List<String>,val zone:String,val day:String,
    val at:Long,val horizon:Int,val hypotheses:List<TrajectoryHypothesis>) {
    override fun toString()="SimulationKey(REDACTED)"
}
internal data class SimulationReading(val key:SimulationKey,val report:SimulationReport,val arms:List<FutureArm>,val comparisons:Map<String,FutureComparisonScene>,val computeNanos:Long,val expiresAt:Long,val request:SimulationRequest) {
    override fun toString()="SimulationReading(REDACTED)"
}
internal data class TrajectorySimulationState(val loading:Boolean=false,val reading:SimulationReading?=null,
    val selectedId:String?=null,val message:String?=null) {
    override fun toString()="TrajectorySimulationState(REDACTED)"
}

/** Per-ViewModel, read-only P6 session. No archive, global cache, persistence, or business writer. */
internal class TrajectorySimulationController(
    private val scope:CoroutineScope, private val pack:Pack,
    private val snapshot:suspend ()->SportJournalSnapshot,
    updates:Flow<SportJournalSnapshot>, private val clock:()->Long=System::currentTimeMillis,
    private val calculate:suspend (SportJournalSnapshot,List<TrajectoryHypothesis>,Int,Long)->SimulationReport={s,h,d,n -> TrajectoryBinding.simulate(pack,s,n,h,d)},
) {
    private val mutable=MutableStateFlow(TrajectorySimulationState())
    val state:StateFlow<TrajectorySimulationState> = mutable.asStateFlow()
    // Compatibility for existing read-only hosts. Publication shares the same generation fence.
    private val legacy=MutableStateFlow<Pair<String,SimulationReport>?>(null)
    val result:StateFlow<Pair<String,SimulationReport>?> = legacy.asStateFlow()
    val hypotheses=MutableStateFlow<List<TrajectoryHypothesis>>(emptyList())
    val horizon=MutableStateFlow(400)
    fun stage(hypothesis:TrajectoryHypothesis) {
        val next=hypotheses.value.filterNot {it.id==hypothesis.id}+detach(hypothesis,0)
        if(next.size>3) {mutable.value=state.value.copy(message="Trois hypothèses au maximum. Retirez-en une avant d'en ajouter.");return}
        hypotheses.value=next
        invalidate(null,discardDrafts=false,discardCache=false)
    }
    fun remove(id:String) { hypotheses.value=hypotheses.value.filterNot {it.id==id};invalidate(null,false,false) }
    fun horizon(days:Int) {if(horizon.value!=days){horizon.value=days;invalidate(null,false,false)}}
    private val serial=Mutex()
    private val cache=LinkedHashMap<SimulationKey,SimulationReading>(4,.75f,true)
    private var anchor:Pair<List<String>,Long>?=null
    private var anchorUntil=0L
    private var generation=0L
    private var job:Job?=null
    private var pending:Pair<List<TrajectoryHypothesis>,Int>?=null
    private var observedRevision:List<String>?=null
    private var workingRevision:List<String>?=null

    init {
        scope.launch {
            updates.collect { fresh ->
                val old=observedRevision
                observedRevision=fresh.revision
                if((old!=null && old!=fresh.revision) || (state.value.reading?.key?.revision?.let {it!=fresh.revision}==true) || (workingRevision?.let {it!=fresh.revision}==true)) invalidate("Le journal a changé. Recalculez les hypothèses avant de les comparer.")
            }
        }
        scope.launch {
            state.map {it.reading?.expiresAt}.distinctUntilChanged().collectLatest { expiry ->
                if(expiry!=null) {
                    delay((expiry-clock()).coerceAtLeast(1))
                    if(state.value.reading?.expiresAt==expiry && clock()>=expiry)
                        invalidate("L'instant de lecture a changé. Recalculez les hypothèses conservées.",discardDrafts=false)
                }
            }
        }
    }

    fun current(facts:SportJournalSnapshot,at:Long):SimulationReading? = state.value.reading?.takeIf {
        it.key.revision==facts.revision && it.key.zone==zone(facts) && it.key.day==day(at,it.key.zone) && at<it.expiresAt && it.key.day==day(clock(),it.key.zone) && clock()<it.expiresAt
    }
    fun choose(id:String) {
        if(state.value.reading?.arms?.drop(1)?.any {it.id==id}==true)mutable.value=state.value.copy(selectedId=id)
    }
    fun clear() { invalidate(null) }
    fun refresh() {
        val selected=hypotheses.value;val days=horizon.value
        invalidate(null,discardDrafts=false)
        if(selected.isNotEmpty())submit(selected,days)
    }
    private fun invalidate(reason:String?,discardDrafts:Boolean=true,discardCache:Boolean=true) {
        generation++; job?.cancel();job=null;pending=null;workingRevision=null;if(discardCache){cache.clear();anchor=null;anchorUntil=0};legacy.value=null
        if(discardDrafts)hypotheses.value=emptyList()
        mutable.value=TrajectorySimulationState(selectedId=state.value.selectedId.takeUnless {discardDrafts},message=reason)
    }

    fun submit(hypotheses:List<TrajectoryHypothesis>,horizon:Int=400) {
        if(hypotheses.size !in 1..3 || horizon !in 1..3650) {
            invalidate("Choisis une à trois hypothèses et un horizon de 1 à 3 650 jours.");return
        }
        val copied=try {hypotheses.map {detach(it,0)}} catch(_:IllegalArgumentException) {
            invalidate("Hypothèse trop complexe : aucune simulation lancée.");return
        }
        this.hypotheses.value=copied;this.horizon.value=horizon
        val signature=copied to horizon
        if(pending==signature && state.value.loading)return
        generation++;val token=generation;job?.cancel();pending=signature
        val selected=state.value.selectedId
        mutable.value=TrajectorySimulationState(loading=true,selectedId=selected)
        legacy.value=null
        job=scope.launch {
            try {
                val captured=withContext(Dispatchers.IO) {snapshot()}
                workingRevision=captured.revision
                checkBounds(captured)
                val wall=clock()
                if(anchor?.first!=captured.revision || wall>=anchorUntil) {cache.clear();anchor=null}
                val at=anchor?.second ?: wall
                anchor=captured.revision.toList() to at
                // Until the first kernel finishes, a newer explicit request may share this same anchor.
                if(anchorUntil<=wall)anchorUntil=Long.MAX_VALUE
                val key=SimulationKey(captured.revision.toList(),zone(captured),day(at,zone(captured)),at,horizon,copied)
                val cached=cache[key]?.takeIf {at<it.expiresAt}
                val reading=cached ?: serial.withLock {
                    ensureActive()
                    withContext(Dispatchers.Default) {
                        val start=System.nanoTime()
                        val request=SimulationRequest(TrajectoryBinding.facts(captured),copied,at,horizon)
                        val report=calculate(captured,copied,horizon,at)
                        ensureActive()
                        val arms=SimulationFutureAdapter.read(report,TrajectoryBinding.facts(captured),at)
                        require(arms.sumOf {it.dated.size}<=32_768) {"P6_RESULT_LIMIT"}
                        require(report.now==at && report.horizonDays==horizon && report.zoneId==key.zone)
                        val nextDay=arms.mapNotNull {it.zoneId}.plus(key.zone).distinct().minOf {z->
                            Instant.ofEpochMilli(at).atZone(ZoneId.of(z)).toLocalDate().plusDays(1).atStartOfDay(ZoneId.of(z)).toInstant().toEpochMilli()
                        }
                        val boundary=(arms.first().dated.asSequence().map {it.at}+captured.input.pain.asSequence().mapNotNull {it.until})
                            .filter {it>at}.minOrNull()
                        SimulationReading(key,report,arms,arms.drop(1).associate {it.id to FutureComparison.compare(arms.first(),it)},System.nanoTime()-start,minOf(nextDay,boundary ?: nextDay),
                            request)
                    }
                }
                ensureActive()
                val fresh=withContext(Dispatchers.IO) {snapshot()}
                if(token!=generation)return@launch
                if(fresh.revision!=key.revision || zone(fresh)!=key.zone || day(clock(),key.zone)!=key.day || clock()>=reading.expiresAt) {
                    invalidate("Le journal ou l'instant a changé pendant le calcul. Aucun ancien résultat n'est affiché.",discardDrafts=false);return@launch
                }
                anchorUntil=minOf(anchorUntil,reading.expiresAt)
                cache[key]=reading
                while(cache.size>3 || cache.values.sumOf {r->r.arms.sumOf {it.dated.size}}>65_536)cache.remove(cache.keys.first())
                mutable.value=TrajectorySimulationState(reading=reading,
                    selectedId=selected?.takeIf {id->reading.arms.drop(1).any {it.id==id}} ?: reading.arms.drop(1).firstOrNull()?.id)
                legacy.value=key.revision.toString() to reading.report
            } catch(c:CancellationException) {throw c}
            catch(t:Throwable) {
                if(ScreenFailures.fatal(t))throw t
                if(token==generation) {
                    cache.clear();anchor=null;anchorUntil=0;legacy.value=null
                    mutable.value=TrajectorySimulationState(message=if(t is IllegalArgumentException && t.message?.startsWith("Lecture limitée :")==true)t.message else "Simulation indisponible pour ce contexte. Rien n'a été écrit.")
                }
            } finally {if(token==generation){pending=null;workingRevision=null}}
        }
    }
    private fun day(at:Long,zone:String)=Instant.ofEpochMilli(at).atZone(ZoneId.of(zone)).toLocalDate().toString()
    private fun zone(s:SportJournalSnapshot)=s.input.settings.timeZoneId ?: ZoneId.systemDefault().id
    private fun checkBounds(s:SportJournalSnapshot) {
        require(s.entries.size<=50_000 && s.input.activities.size<=10_000 && s.input.sessions.size<=10_000 &&
            s.input.goals.size<=64 && s.tests.size<=2000 && s.engagements.count {it.status==SportEngagement.Status.ACTIVE}<=32 &&
            s.engagements.sumOf {it.exceptions.size.toLong()}<=1024) {"Lecture limitée : 10 000 activités, 64 objectifs, 32 engagements actifs et 1 024 exceptions au maximum."}
    }
    private fun detach(h:TrajectoryHypothesis,depth:Int):TrajectoryHypothesis {
        require(depth<=3)
        return when(h) {
            is ReplaceWeeklyMinutesHypothesis->h.copy(minutesByDay=h.minutesByDay?.toMap())
            is FocusGoalsHypothesis->h.copy(goalIds=h.goalIds.toSet())
            is TemporaryRestrictionHypothesis->h.copy(rules=h.rules.toSet())
            is AddRecurringEngagementHypothesis->h.copy(engagement=h.engagement.copy(exceptions=h.engagement.exceptions.toList()))
            is BundleHypothesis->{require(h.parts.size<=8);h.copy(parts=h.parts.map {detach(it,depth+1)})}
            else->h
        }
    }
}
