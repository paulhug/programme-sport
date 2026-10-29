package com.programmesport.adaptive

import com.programmesport.*
import java.time.*
import kotlinx.serialization.encodeToString

/** Six synthetic months through the canonical repository. No measured device claims. */
internal object FunctionalConvergenceFixture {
    val zone: ZoneId = ZoneId.of("Europe/Paris")
    val instant: Instant = Instant.parse("2026-10-28T09:00:00Z")
    val now = instant.toEpochMilli()
    val settings = Settings(easyPace=390,coachMaxMinutes=45,windows=listOf("15:00","23:00"),
        timeZoneId=zone.id,weeklyMinutes=(1..7).associateWith {45},assistantHealthAccess=false)
    suspend fun seed(repo: Repository, pack: Pack) {
        repo.put("settings","preferences",Codec.json.encodeToString(settings),now)
        pack.equipment.forEach {repo.put("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)),now)}
        listOf(Goal("SYNTHETIC-run-goal","Course déclarée","run","run_5k_seconds",1500.0,"s",1.2,now+60*86_400_000L,GoalStatus.ACTIVE,now,now),
            Goal("SYNTHETIC-strength-goal","Tractions déclarées","pull","exercise_pullup_reps",null,GoalMeasure.REPS.unit,1.0,now+90*86_400_000L,GoalStatus.ACTIVE,now,now,
                exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS))).forEach {repo.put("goal",it.id,Codec.json.encodeToString(it),now)}
        for (week in 1..26) {
            val at=instant.atZone(zone).minusWeeks(week.toLong()).toInstant().toEpochMilli()
            val run=Activity("SYNTHETIC-run-$week","run",at,zone.id,duration=2400,distanceM=5000.0,
                activeDuration=2400,effortContinuity=EffortContinuity.CONTINUOUS,
                sources=listOf(Source(Origin.MANUAL,"SYNTHETIC déclaration", "run-$week",at)))
            val set=SetResult("SYNTHETIC-set-$week","pull","pullup",Block.MAIN,1,at,Load(LoadKind.BODYWEIGHT),reps=5,rir=3,techniqueOk=true)
            val strength=Activity("SYNTHETIC-strength-$week","strength",at+3_600_000,zone.id,sets=listOf(set),
                state=if(week%4==0)ActivityState.PARTIAL else ActivityState.COMPLETED,sources=listOf(Source(Origin.MANUAL,"SYNTHETIC déclaration","strength-$week",at)))
            listOf(run,strength).forEach {repo.put("activity",it.id,Codec.json.encodeToString(it),it.at)}
        }
        val restriction=Pain("SYNTHETIC-restriction","epaule","central",3,now-30*86_400_000L,
            "Déclaration synthétique",setOf("zone"),status="resolved",until=now-7*86_400_000L)
        repo.put("pain",restriction.id,Codec.json.encodeToString(restriction),restriction.at)
        val protocol=pack.tests.single {it.id=="hang_max"}
        val reference=TestResult("SYNTHETIC-hang",protocol.id,44.0,now-86_400_000L,true,true,
            context="standardized",version=protocol.version,seconds=44.0)
        repo.put("test",reference.id,Codec.json.encodeToString(reference),reference.at)
        val outdoor=Activity("SYNTHETIC-outdoor","run",now-2*86_400_000L,zone.id,duration=2400,distanceM=5000.0,
            sources=listOf(Source(Origin.MANUAL,"SYNTHETIC Outdoor","outdoor:SYNTHETIC",now)),reviewState=ReviewState.TO_REVIEW)
        repo.put("activity",outdoor.id,Codec.json.encodeToString(outdoor),outdoor.at)
        val abandoned=Activity("SYNTHETIC-abandoned","run",now-86_400_000,zone.id,state=ActivityState.ABANDONED,
            sources=emptyList())
        repo.put("activity",abandoned.id,Codec.json.encodeToString(abandoned),abandoned.at)
    }
    suspend fun closed(repo:Repository,pack:Pack):Session {
        val plan=pack.templates.first {it.id=="foundation"}
        val initial=SessionReducer.start("SYNTHETIC-correction",plan,now-3_600_000)
        repo.start(initial,Decision("SYNTHETIC-start",initial.started,plan.id,emptyList()))
        // Historical completed session with two genuinely declared rows; the correction below
        // goes through the same production command boundary as the result editor.
        val steps=plan.steps.filter {it.block==Block.MAIN}.take(2)
        check(steps.size==2)
        val rows=steps.mapIndexed {i,s->SetResult("SYNTHETIC-actual-$i",s.id,s.exercise,s.block,1,initial.started,
            s.load,reps=s.reps ?: 5,seconds=s.seconds,distanceM=s.distanceM,perSide=s.perSide)}
        val complete=initial.copy(stage=Stage.COMPLETE,finished=now-1_800_000,actual=rows,done=steps.map {it.id}.toSet())
        repo.put("session",complete.id,Codec.json.encodeToString(complete),complete.started)
        repo.put("activity",complete.id,Codec.json.encodeToString(SessionReducer.activity(complete,zone.id)),complete.started)
        return complete
    }
}
