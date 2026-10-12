package com.programmesport.labreview.sport

import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.json.*

/** Quality fixture only. Candidate source files are compiled unchanged, outside the product. */
fun main() {
    val pack=ContentPack.load()
    val now=1_800_000_000_000L
    val day=86_400_000L
    val goal=Goal("g","10 km","run","run_10k_seconds",2400.0,"s",1.2,null,GoalStatus.ACTIVE,now-90*day,now-90*day,lowerIsBetter=true)
    val step=Step("bench-work","bench",Block.MAIN,3,reps=8,load=Load(LoadKind.BODYWEIGHT),rest=60,rir=3,instruction="Fixture",purpose="Fixture")
    fun row(at:Long)=SetResult("row","bench-work","bench",Block.MAIN,1,at,step.load,reps=8,rir=3,techniqueOk=true)
    val early=Activity("early","strength",now-4*day,"UTC",duration=900,sources=emptyList(),sets=listOf(row(now-4*day)),targets=listOf(step))
    val late=early.copy(id="late",at=now-day,sets=listOf(row(now-day).copy(id="row-late")))
    val pain=Pain("pain","epaule","left",3,now-2*day,"effort",setOf("zone"))
    val equipment=Equipment("fixture", "Fixture",LoadKind.PAIR,values=listOf(10.0,15.0),confirmed=true)
    val base=Input(listOf(early,late),listOf(goal),listOf(pain),listOf(equipment),Settings(easyPace=390))
    val test=TestResult("test","run_10k_seconds",3000.0,now-day,true,true)
    val cases=mutableListOf<JsonObject>()
    fun record(id:String,passed:Boolean,expected:String,observed:String) {
        cases+=buildJsonObject {put("id",id);put("passed",passed);put("expected",expected);put("observed",observed)}
    }
    fun digest(input:Input=base,tests:List<TestResult> = listOf(test))=SportDecisions.inputsDigest(pack,input,tests,now)
    val original=digest()
    record("digest.same_inputs",original==digest(),"same digest",digest())
    record("digest.recorded_distance_control",original!=digest(base.copy(activities=listOf(early.copy(distanceM=500.0),late))),"different digest",digest(base.copy(activities=listOf(early.copy(distanceM=500.0),late))))
    fun changed(id:String,input:Input) { val value=digest(input);record(id,original!=value,"different digest after a decision input changes",value+" == "+original) }
    changed("digest.goal_target",base.copy(goals=listOf(goal.copy(target=2700.0))))
    changed("digest.goal_priority",base.copy(goals=listOf(goal.copy(priority=2.0))))
    changed("digest.pain_resolved",base.copy(pain=listOf(pain.copy(status="resolved"))))
    changed("digest.pain_expiry",base.copy(pain=listOf(pain.copy(until=now-day))))
    changed("digest.pain_red_flag",base.copy(pain=listOf(pain.copy(redFlag=true))))
    changed("digest.equipment_values",base.copy(equipment=listOf(equipment.copy(values=listOf(12.0,18.0)))))
    changed("digest.easy_pace",base.copy(settings=base.settings.copy(easyPace=450)))
    fun changeRow(transform:(SetResult)->SetResult)=base.copy(activities=listOf(early.copy(sets=early.sets.map(transform)),late))
    changed("digest.row_technique",changeRow {it.copy(techniqueOk=false)})
    changed("digest.row_rir",changeRow {it.copy(rir=1)})
    changed("digest.row_laterality",changeRow {it.copy(perSide=true)})
    changed("digest.original_prescription",base.copy(activities=listOf(early.copy(targets=listOf(step.copy(reps=10))),late)))
    changed("digest.activity_context",base.copy(activities=listOf(early.copy(context="illness"),late)))
    for((id,modified) in listOf("digest.test_respected" to test.copy(respected=false),"digest.test_protocol" to test.copy(protocol="other-protocol"))) {
        val value=digest(tests=listOf(modified));record(id,original!=value,"different digest after test validity/protocol changes",value+" == "+original)
    }
    val baseline=DoseReference(step.sets,step.reps,load=step.load,rest=step.rest,rir=3)
    val adjusted=step.copy(adjustment=PrescriptionAdjustment("increase","Fixture",listOf(early.id),baseline,percent=5))
    val plan=Plan("plan","Fixture","strength",listOf(adjusted))
    val safeInput=base.copy(pain=emptyList())
    val dose=SportDecisions.of(pack,safeInput,listOf(test),plan,now).doses.single()
    record("baseline.laterality_is_not_rir",dose.baseline?.perSide==step.perSide,"bilateral despite RIR=3",dose.baseline.toString())
    record("evidence.recorded_date",dose.evidence.single().at==early.at,"at="+early.at,dose.evidence.single().toString())
    record("baseline.date_matches_cited_activity",dose.baselineAt==early.at,"at="+early.at,"at="+dose.baselineAt)
    record("control.real_exposures",ExerciseProgress.exposures(base.activities,"bench",now).size==2,"two real Work exposures",ExerciseProgress.exposures(base.activities,"bench",now).map {it.activity}.toString())

    val redFlag= pain.copy(redFlag=true)
    val expired=pain.copy(id="expired",at=now-30*day,until=now-day)
    val restrictedInput=base.copy(pain=listOf(redFlag,expired))
    val engine=Engine(pack,Clock.fixed(Instant.ofEpochMilli(now),ZoneOffset.UTC))
    val refused=engine.stepSafetyErrors(step,restrictedInput,false).isNotEmpty()
    record("control.work_rejects_red_flag",refused,"Work rejects unchanged effort under active red flag",engine.stepSafetyErrors(step,restrictedInput,false).toString())
    val unsafeDose=SportDecisions.of(pack,restrictedInput,emptyList(),Plan("unsafe","Fixture","strength",listOf(step)),now).doses.single()
    record("cause.must_not_invent_protection",!refused || unsafeDose.cause!=SportDecisions.DoseCause.PAIN_PROTECTION,"refused unchanged effort cannot claim PAIN_PROTECTION",unsafeDose.cause.toString())
    record("evidence.excludes_expired_pain",unsafeDose.evidence.none {it.id==expired.id},"expired pain absent",unsafeDose.evidence.toString())

    val phases=listOf("run","bike","run").mapIndexed {index,discipline->
        val phaseStep=step.copy(id="phase-"+(index+1),exercise=if(discipline=="run")"run" else "bike_easy",sets=1,reps=null,seconds=1200,rest=0,rir=null)
        MultisportContract.Phase(phaseStep.id,discipline,index+1,phaseStep,MultisportContract.PhaseMetrics(discipline,seconds=1200))
    }
    val session=MultisportContract.MultisportSession("chain","run/bike/run",phases,emptyList(),emptyList(),emptyList())
    val multi=SportDecisions.ofMultisport(pack,safeInput,emptyList(),session,Plan("chain","Fixture","hyrox",phases.map {it.step}),now)
    record("multisport.repeated_phase_identity",multi.doses[2].confidenceLimitedBy.any {it.contains("Phase 3")},"third dose refers to phase 3",multi.doses[2].confidenceLimitedBy.toString())

    fun run(id:String,days:Long,duration:Long?,distance:Double=10000.0)=Activity(id,"run",now-days*day,"UTC",duration=duration,distanceM=distance,sources=emptyList())
    fun state(acts:List<Activity>)=ProgressionStates.of(pack,goal,safeInput.copy(activities=acts),now)
    val faster=listOf(run("f1",40,4000),run("f2",30,3900),run("f3",20,3800),run("f4",2,3700))
    record("progress.faster_fixed_distance",state(faster).stagnation==null,"no stagnation: same 10 km becomes faster",state(faster).stagnation.toString())
    val variable=listOf(run("v1",40,3600,12000.0),run("v2",25,1800,6000.0),run("v3",2,1200,4000.0))
    record("progress.incomparable_distances",state(variable).stagnation==null,"no stagnation inferred from incomparable distances",state(variable).stagnation.toString())
    val missing=listOf(run("missing",55,null),run("d1",45,2000),run("d2",35,3000),run("d3",20,2900),run("d4",2,2800))
    val sparse=state(missing).stagnation
    record("progress.filtered_date_identity",sparse==null || sparse.lastProgressAt==missing[2].at,"if candidate reports duration plateau, date must identify d2",sparse.toString())
    val output=buildJsonObject {
        put("candidateOnly",true);put("notIntegrated",true)
        put("runtime","Local JDK17 against unchanged candidate files and exact compiled Work source; not Android")
        put("checked",cases.size);put("violations",cases.count {it["passed"]==JsonPrimitive(false)})
        put("cases",JsonArray(cases))
    }
    println(output)
}
