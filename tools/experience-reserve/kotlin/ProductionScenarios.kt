package com.programmesport.production

import com.programmesport.*
import com.programmesport.healtharchive.*
import com.programmesport.experience.training.*
import com.programmesport.experience.programs.*
import com.programmesport.experience.outdoor.*
import java.time.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*

/** NON NORMATIVE / TOOL ONLY. Never opens a store, device, network, model or private journal. */
object ProductionScenarios {
    val now: Instant = Instant.parse("2026-10-10T12:00:00Z")
    val zone: ZoneId = ZoneId.of("Europe/Paris")
    const val BOOT = "SYNTHETIC-BOOT"
    val pack: Pack by lazy { ContentPack.load() }

    @Serializable data class SessionFrame(val key: String, val session: Session, val wall: Long, val mono: Long, val boot: String)
    @Serializable data class SessionStory(val initial: Session, val actions: List<Action>, val frames: List<SessionFrame>)
    fun sessions(): SessionStory {
        // Reuse Claude's existing demo plan; do not construct competing exercise pedagogy/doses.
        val start=now.minusSeconds(600).toEpochMilli()
        val plan=TrainingDemo.upper.copy(id="SYNTHETIC-plan",name="SYNTHÉTIQUE · "+TrainingDemo.upper.name)
        val initial=SessionReducer.start("SYNTHETIC-session",plan,start,BenchmarkClock(start,10_000,BOOT))
        val first=plan.steps.first()
        val actual=SetResult("SYNTHETIC-result",first.id,first.exercise,first.block,1,start+60_000,
            first.load,seconds=60,techniqueOk=true)
        val actions=listOf(
            Action("SYNTHETIC-validate",initial.id,ActionKind.VALIDATE,start+60_000,70_000,BOOT,actual),
            Action("SYNTHETIC-pause",initial.id,ActionKind.PAUSE,start+65_000,75_000,BOOT),
            Action("SYNTHETIC-resume",initial.id,ActionKind.RESUME,start+185_000,195_000,BOOT))
        var current=initial
        val frames=mutableListOf(SessionFrame("active",initial,start+30_000,40_000,BOOT))
        actions.forEach { action ->
            // Simulate reconstruction from the actual codec before resume; no invented results.
            if(action.kind==ActionKind.RESUME)current=Codec.json.decodeFromString<Session>(Codec.json.encodeToString(current))
            current=SessionReducer.apply(current,action)
            frames+=SessionFrame(action.kind.name.lowercase(java.util.Locale.ROOT),current,action.at,action.mono,action.boot)
        }
        return SessionStory(initial,actions,frames)
    }
    fun live(frame: SessionFrame)=LiveInputs(frame.session,pack.exercises.associateBy {it.id},ProbeClock(frame.wall,frame.mono,frame.boot))

    fun programs(): ProgramsInputs {
        val at=now.minusSeconds(90L*86400).toEpochMilli()
        val programs=listOf(
            GoalProgram("SYNTHETIC-program","SYNTHÉTIQUE · Course et force, objectifs concurrents",created=at,modified=at,
                defaultPriority=2.0,goalOrder=listOf("SYNTHETIC-5k","SYNTHETIC-pull")),
            GoalProgram("SYNTHETIC-paused-program","SYNTHÉTIQUE · Programme suspendu, historique conservé",
                status=GoalProgramStatus.PAUSED,created=at,modified=now.minusSeconds(86400).toEpochMilli()))
        val goals=listOf(
            Goal("SYNTHETIC-5k","SYNTHÉTIQUE · 5 km en 25 minutes","run","run_5k_seconds",1500.0,"s",3.0,
                now.plusSeconds(14L*86400).toEpochMilli(),GoalStatus.ACTIVE,at,at,programId=programs.first().id,lowerIsBetter=true),
            Goal("SYNTHETIC-pull","SYNTHÉTIQUE · 12 tractions strictes","strength","pullup_max",12.0,"répétitions",2.0,
                null,GoalStatus.ACTIVE,at,at,programId=programs.first().id),
            Goal("SYNTHETIC-paused-goal","SYNTHÉTIQUE · Objectif en pause","run","run_10k_seconds",3600.0,"s",1.0,
                null,GoalStatus.PAUSED,at,at,programId=programs.last().id,lowerIsBetter=true))
        return ProgramsInputs(goals,programs,pack.tests,emptyList(),activities=history(),activitiesRecorded=250,now=now,zone=zone)
    }
    fun history(): List<Activity> = (0 until 250).map { index ->
        val at=now.minusSeconds((index+1L)*2*86400).toEpochMilli()
        Activity("SYNTHETIC-history-$index",listOf("run","strength","walk")[index%3],at,zone.id,
            duration=if(index%11==0)null else 1800L+index%7*300L,
            distanceM=if(index%3==0)5000.0+index%5*250 else null,
            sources=listOf(Source(Origin.MANUAL,"SYNTHETIC-journal",at=at)),
            notes="SYNTHÉTIQUE · historique de conception, aucune mesure réelle")
    }

    @Serializable data class HealthStory(val initial: List<RawHealthRecord>, val providerRevisions: List<RawHealthRecord>)
    private fun quantity(value: String, unit: String)=buildJsonObject {put("value",JsonPrimitive(java.math.BigDecimal(value)));put("unit",unit)}
    private fun raw(id: String,type: String,at: Instant,fields: JsonObject,source: String="watch",until: Instant?=null)=
        RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-$id"),MeasureTime(at.toString(),until?.toString()),
            Provenance("synthetic.$source",deviceId="SYNTHETIC-$source",manufacturer="SYNTHETIC",model="SYNTHETIC-$source",
                clientRecordId="SYNTHETIC-$id",clientRecordVersion=1,sdkVersion="SYNTHETIC"),now.toString(),fields)
    fun health(): HealthStory {
        val records=buildList {
            repeat(70) { month ->
                if(month in setOf(13,14,38))return@repeat // Absence is omitted, never represented as zero.
                val at=LocalDate.of(2021,1,9).plusMonths(month.toLong()).atTime(8,0).atZone(zone).toInstant()
                add(raw("weight-$month","WeightRecord",at,buildJsonObject {put("weight",quantity("${70+month%4}.125","kg"))},"scale"))
            }
            val start=now.minusSeconds(3600)
            repeat(480) { point ->
                val at=start.plusSeconds(point*5L)
                add(raw("heart-$point","RestingHeartRateRecord",at,buildJsonObject {put("beatsPerMinute",quantity("${58+point%9}","bpm"))}))
            }
            // Same instant, different source, contradictory scalar: no average/identity merge.
            add(raw("conflicting-source","RestingHeartRateRecord",start,buildJsonObject {put("beatsPerMinute",quantity("83","bpm"))},"phone"))
            val yesterday=now.atZone(zone).toLocalDate().minusDays(1).atStartOfDay(zone).toInstant()
            add(raw("steps-real-zero","StepsRecord",yesterday,buildJsonObject {put("count",quantity("0","count"))},until=yesterday.plusSeconds(86400)))
            add(raw("sleep-no-phases","SleepSessionRecord",yesterday.minusSeconds(7200),buildJsonObject {put("title","SYNTHÉTIQUE · sommeil sans phases")},until=yesterday.plusSeconds(21600)))
        }
        val old=records.first()
        val revised=old.copy(fields=buildJsonObject {put("weight",quantity("71.987654321","kg"))},
            provenance=old.provenance.copy(clientRecordVersion=2,modifiedAt=now.minusSeconds(60).toString()),
            sourceChangedAt=now.minusSeconds(60).toString())
        return HealthStory(records,listOf(revised))
    }
    /** Sources/revisions retained in the story. Projection explicitly chooses current heads. */
    fun currentHealth(story: HealthStory): List<VersionedHealthRecord> {
        val revised=story.providerRevisions.associateBy {it.key}
        return story.initial.mapIndexed { index, original ->
            VersionedHealthRecord("SYNTHETIC-revision-$index-"+if(original.key in revised)"2" else "1",revised[original.key] ?: original,
                revisionInfo=HealthRevisionInfo(current=true,providerRevised=if(original.key in revised)true else null))
        }
    }

    fun outdoor(): OutdoorInputs {
        val a=(0..5).map {GeoPoint(45.0+it*0.001,6.0,1000.0+it*20)}
        val b=(5..10).map {GeoPoint(45.0+it*0.001,6.0)}
        val c=(10..15).map {GeoPoint(45.0+it*0.001,6.0,1100.0+(it-10)*15)}
        val segments=listOf(a,b,c)
        val distance=segments.sumOf {leg->leg.zipWithNext {x,y->RouteMath.distance(x,y)}.sum()}
        val route=RunningRoute("SYNTHETIC-outdoor","SYNTHÉTIQUE · relief et couverture incomplets",a.first(),segments.flatten(),distance,
            null,null,mode=RunMode.TRAIL,computedAt=now.minusSeconds(86400).toEpochMilli(),travel=TravelMode.WALK,
            source="SYNTHETIC-geography",segments=segments,elevationSegments=listOf(a,emptyList(),c),closed=false,shape=RouteShape.ORDERED,
            terrain=listOf(RouteTerrain("sentier",distance/3,hikingGrade="mountain_hiking"),RouteTerrain("inconnu",distance*2/3)),
            notes=listOf("SYNTHÉTIQUE : accès, exposition et état du terrain non évalués."))
        return OutdoorInputs(route,offline=OfflineCoverage.OUTDATED,zone=zone)
    }

    @Serializable data class AssistantSituation(val key: String,val filePresent: Boolean,val installationVerified: Boolean,
        val runtimeAvailable: Boolean,val modelLoaded: Boolean,val inferenceOperational: Boolean,val reason: AssistantFallbackReason,
        val healthConsent: Boolean=false)
    fun assistant()=listOf(
        AssistantSituation("absent",false,false,false,false,false,AssistantFallbackReason.MODEL_NOT_INSTALLED),
        AssistantSituation("installed-unverified",true,false,true,false,false,AssistantFallbackReason.NONE),
        AssistantSituation("preparing",true,true,true,false,false,AssistantFallbackReason.NONE),
        AssistantSituation("operational-synthetic",true,true,true,true,true,AssistantFallbackReason.NONE),
        AssistantSituation("process-lost",true,true,true,false,false,AssistantFallbackReason.ENGINE_PROCESS_LOST))
    fun conversation()=ChatConversation("SYNTHETIC-general-conversation","SYNTHÉTIQUE · aucun accès au journal",(0 until 36).map {
        "SYNTHÉTIQUE · Explique le principe $it." to "SYNTHÉTIQUE · Explication de démonstration $it, sans recommandation sportive."
    },36)
}
