package com.programmesport

import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeReservationSourceDayJourneyTest {
    private val pack=ContentPack.load()
    private val paris=ZoneId.of("Europe/Paris")
    private val ny=ZoneId.of("America/New_York")
    private val created=Instant.parse("2026-10-01T10:00:00Z").toEpochMilli()
    private val day=86400000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private fun at(date:String,time:String,zone:ZoneId)=LocalDateTime.parse(date+"T"+time).atZone(zone).toInstant().toEpochMilli()
    private fun settings(zone:ZoneId,budget:Map<Int,Int>?=(1..7).associateWith{180})=Settings(timeZoneId=zone.id,
        easyPace=null,coachMaxMinutes=45,windows=listOf("08:00","22:00"),weeklyMinutes=budget)
    private fun entry(kind:String,id:String,payload:String,clock:Long,at:Long=clock,zone:String=paris.id)=
        Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray()).take(12)}",id,kind,at,clock,zone,payload)
    private fun seed(s:Settings,clock:Long)=listOf(entry("settings","preferences",Codec.json.encodeToString(s),clock))+
        pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)),clock)}
    private val goal:Goal by lazy {
        val facts=AmbitionAdoption.facts(pack,seed(settings(paris),created),created)
        val config=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("draft",phrase,null,"free",null,"",1.0,null,GoalStatus.ACTIVE,created,created,ambitionConfiguration=config)
        val project=CheminProjector.project(AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("adopt","proposal",PathDecision.ADOPT,created,"facts",AmbitionProtocols.packFingerprint(pack),"Six axes relus.")
        AmbitionAdoption.goal(project,0,created).copy(ambitionConfiguration=config,heldPath=HeldPathCodec.capture(project,facts.journal,pack,created,decision))
    }
    private fun snapshot(s:Settings,clock:Long,activities:List<Activity> = emptyList()):SportJournalSnapshot {
        val heads=seed(s,clock)+entry("goal",goal.id,Codec.json.encodeToString(goal),clock,goal.created)+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it),clock,it.at,it.zone)}
        val snapshot=SportJournalSnapshot.fromCurrent(pack,heads)
        val facts=AmbitionAdoption.facts(pack,snapshot.entries,clock)
        val context=CanonicalProgramContext.read(goal.id,facts,ZoneId.of(s.timeZoneId!!))
        assertEquals(6,context.view.sheet.goals.size);assertEquals(goal.heldPath,context.view.sourceGoal.heldPath)
        assertTrue(snapshot.input.activities.isEmpty())
        return snapshot
    }
    private fun issued(clock:Long):Activity {
        val snapshot=snapshot(settings(paris),clock)
        return WeekActions.prepare(AssistantWorld(pack,snapshot.input,listOf(goal),settings=snapshot.input.settings,
            now=clock,zone=paris,journalRevisions=snapshot.revision)).activities.single()
    }
    private fun unknown(sourceAt:Long,sourceZone:ZoneId,clock:Long):Activity {
        val original=issued(clock-10*day)
        // Canonical correction keeps the issued lineage. Missing duration/targets are not reconstructed from its digest.
        val changed=original.copy(at=sourceAt,zone=sourceZone.id,duration=null,targets=emptyList(),planned=emptyMap(),corrected=true,
            fieldSources=mapOf("at" to Source(Origin.MANUAL,"Date confirmée",at=clock-1000),
                "zone" to Source(Origin.MANUAL,"Fuseau confirmé",at=clock-1000),"duration" to Source(Origin.MANUAL,"Durée non renseignée",at=clock-1000)))
        assertEquals(goal.id,PlannedSessionProvenance.read(changed)!!.goalId)
        assertEquals(PlannedSessionProvenance.read(original)!!.originalSlotAt,PlannedSessionProvenance.read(changed)!!.originalSlotAt)
        return changed
    }
    private fun plan(snapshot:SportJournalSnapshot,clock:Long,horizon:Int)=SportPlanner.plan(pack,snapshot.input,snapshot.engagements,
        clock,horizon,WeeklyBudgets.availability(snapshot.input.settings),plannedActivities=snapshot.plannedActivities)
    private fun sourceBounds(a:Activity,display:ZoneId):Pair<Long,Long> {
        val source=ActivityCivilTime.at(a,display)
        return source.toLocalDate().atStartOfDay(source.zone).toInstant().toEpochMilli() to
            source.toLocalDate().plusDays(1).atStartOfDay(source.zone).toInstant().toEpochMilli()
    }

    @Test fun parisUnknownDaysOf23And25HoursRemainReservedAfterTheSettingsMoveToNewYork() {
        for((date,hours) in listOf("2026-10-25" to 25,"2027-03-28" to 23)) {
            val now=at(date,"07:00",ny);val unknown=unknown(at(date,"00:30",paris),paris,now)
            val original=Codec.json.encodeToString(unknown)
            val (begin,end)=sourceBounds(unknown,ny)
            assertEquals(hours*3600000L,end-begin)
            assertNotEquals(ActivityCivilTime.day(unknown,ny),Instant.ofEpochMilli(unknown.at).atZone(ny).toLocalDate())
            val snapshot=snapshot(settings(ny),now,listOf(unknown));val result=plan(snapshot,now,3)
            assertTrue(result.proposals.isNotEmpty())
            assertTrue("No proposal can occupy the still-reserved source day $date",result.proposals.all{it.slot.startAt>=end ||
                it.slot.startAt+it.proposal.plan!!.estimatedMinutes*60000L<=begin})
            assertEquals(original,Codec.json.encodeToString(snapshot.plannedActivities.single()))
            assertTrue(PlannedSessionFollowUp.read(pack,snapshot,now).intentions.isEmpty())
            val late=plan(snapshot,end+60000,2)
            assertTrue(late.proposals.isNotEmpty());assertTrue(late.proposals.all{it.slot.startAt>=end+60000})
            assertTrue(snapshot.input.activities.isEmpty())
        }
    }

    @Test fun aNewYorkSourceDayDoesNotReserveTheEntireFollowingParisDay() {
        val now=at("2026-10-25","00:15",paris)
        val unknown=unknown(at("2026-10-24","23:30",ny),ny,now)
        val snapshot=snapshot(settings(paris,null),now,listOf(unknown))
        val (_,end)=sourceBounds(unknown,paris)
        val result=plan(snapshot,now,1)
        assertTrue("The source day has ended before today's valid window; its following day is free",result.proposals.isNotEmpty())
        assertTrue(result.proposals.all{it.slot.startAt>=end})
        assertTrue(result.proposals.all{Instant.ofEpochMilli(it.slot.startAt).atZone(paris).toLocalDate()==LocalDate.parse("2026-10-25")})
    }

    @Test fun aFutureTimestampStillReservesThePartOfItsSourceDayInsideTheCurrentHorizon() {
        val tokyo=ZoneId.of("Asia/Tokyo")
        val now=at("2026-10-25","16:30",paris)
        val unknown=unknown(at("2026-10-26","23:30",tokyo),tokyo,now)
        val snapshot=snapshot(settings(paris,null),now,listOf(unknown))
        val horizonEnd=LocalDate.parse("2026-10-26").atStartOfDay(paris).toInstant().toEpochMilli()
        val (begin,end)=sourceBounds(unknown,paris)
        assertTrue(unknown.at>=horizonEnd);assertTrue(begin<now && end>horizonEnd)
        assertTrue("The future timestamp is not the beginning of an unknown-duration civil reservation",plan(snapshot,now,1).proposals.isEmpty())
    }

    @Test fun relocationCannotEnterAnUnknownSourceDayOrIgnoreItsUnverifiableDailyBudget() {
        val now=at("2026-10-25","07:00",ny)
        val unknown=unknown(at("2026-10-25","00:30",paris),paris,now)
        val moving=issued(now-9*day)
        val snapshot=snapshot(settings(ny),now,listOf(unknown,moving))
        val overlap=runCatching{PlannedActivityRelocation.prepare(pack,snapshot,moving.id,at("2026-10-25","08:00",ny),ny,now)}.exceptionOrNull()
        assertTrue("The guard must specifically detect the existing source-day overlap: $overlap",overlap?.message.orEmpty().contains("chevauche"))
        val budget=runCatching{PlannedActivityRelocation.prepare(pack,snapshot,moving.id,at("2026-10-25","20:00",ny),ny,now)}.exceptionOrNull()
        assertTrue("Even after the reserved interval, today's unknown budget needs review: $budget",budget?.message.orEmpty().contains("durée renseignée"))
        val (_,end)=sourceBounds(unknown,ny)
        val after=PlannedActivityRelocation.prepare(pack,snapshot,moving.id,at("2026-10-25","20:00",ny),ny,end+60000)
        assertEquals(moving.targets,after.after.targets);assertEquals(moving.sources,after.after.sources)
        assertEquals(moving.id,after.after.id);assertTrue(after.after.sets.isEmpty())
        assertEquals(goal.id,PlannedSessionProvenance.read(after.after)!!.goalId)
    }
    @Test fun knownOverlappingReservationsDebitTheSameRealFoldHourOnlyOnceAfterAZoneChange() {
        val now=at("2026-10-25","00:00",paris)
        val start=Instant.parse("2026-10-25T00:30:00Z").toEpochMilli()
        val first=unknown(start,paris,now).copy(duration=3600)
        val second=unknown(start,paris,now+1).copy(duration=3600)
        assertNotEquals(first.id,second.id)
        assertEquals(Instant.ofEpochMilli(start).atZone(paris).toLocalTime(),Instant.ofEpochMilli(start+3600000).atZone(paris).toLocalTime())
        val s=settings(ny).copy(windows=listOf("18:00","23:00"))
        val snapshot=snapshot(s,now,listOf(first,second))
        val result=plan(snapshot,now,1)
        assertTrue(result.proposals.isNotEmpty())
        assertTrue(result.proposals.first().reason,result.proposals.first().reason.contains("60 min déjà réservées"))
        assertFalse(result.proposals.first().reason.contains("120 min déjà réservées"))
        assertEquals(2,snapshot.plannedActivities.size);assertTrue(snapshot.input.activities.isEmpty())
    }

}
