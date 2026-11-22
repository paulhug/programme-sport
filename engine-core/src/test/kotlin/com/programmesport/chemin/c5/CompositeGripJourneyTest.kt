package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.programme.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeGripJourneyTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val zone=ZoneId.of("Europe/Paris")
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; " +
        "améliorer mon cardio ; échéance le 20/03/2027"
    private fun requirements(text: String=phrase)=CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(text)),pack)
    private fun grip(text: String=phrase)=requireNotNull(requirements(text).singleOrNull { it.selection.capacityId=="muscle.grip_endurance" }) {
        "Le besoin grip explicite est perdu : ${requirements(text).map { it.selection.capacityId }}"
    }
    private fun facts(tests: List<TestResult> = emptyList(), activities: List<Activity> = emptyList()): PathFacts {
        val r=grip()
        val choice=AmbitionProtocolChoice(r.id,"hang_max",pack.tests.single { it.id=="hang_max" }.version,
            mapOf("grip" to "pronation","load" to "bodyweight"))
        val g=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,now-1000,now-1000,ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,listOf(choice)))
        fun entry(kind:String,id:String,payload:String)=Entry("head-$kind-$id",id,kind,now,now,zone.id,payload)
        return AmbitionAdoption.facts(pack,listOf(entry("goal",g.id,Codec.json.encodeToString(g)),
            entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,easyPace=null)))) +
            pack.equipment.map { entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true))) } +
            tests.map { entry("test",it.id,Codec.json.encodeToString(it)) } +
            activities.map { entry("activity",it.id,Codec.json.encodeToString(it)) },now)
    }
    private fun hang(id: String="hang", ago: Int=1, seconds: Double=44.0, grip: String="pronation")=
        TestResult(id,"hang_max",seconds,now-ago*day,true,true,context="standardized",
            version=pack.tests.single { it.id=="hang_max" }.version,attempt=id,
            conditions=BenchmarkConditions(grip,WeightContext(80.0,now-ago*day-1000,false,"declared-measurement"),1),seconds=seconds)
    private fun offer(f: PathFacts): MethodOffer {
        val g=f.journal.input.goals.single()
        val required=CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(g.name)),pack,AmbitionProtocols.selections(g,f))
        return PathMethods.evaluate(required,f).single { grip().id in it.requirementIds }
    }
    private fun activity(id:String, state: ActivityState, reps:Int, seconds:Int):Activity {
        val at=now-2*day
        return Activity(id,"strength",at,zone.id,sources=emptyList(),state=state,sets=listOf(
            SetResult("$id-pullup","pullup-step","pullup",Block.MAIN,1,at,Load(LoadKind.BODYWEIGHT),reps=reps,rir=2,techniqueOk=true),
            SetResult("$id-hang","hang-step","dead_hang",Block.MAIN,1,at+1000,Load(LoadKind.BODYWEIGHT),seconds=seconds,rir=2,techniqueOk=true)))
    }

    @Test fun sixGoalPhraseRetainsSeparateGripAndPullingWithoutStealingThePushupWindow() {
        val sheet=ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
        assertEquals(6,sheet.goals.size)
        assertTrue(requirements().any { it.selection.capacityId=="muscle.pull_strength" })
        assertNull(grip().target) // 100 pompes en 3 min is not a three-minute hang target.
        assertEquals(listOf(100.0),sheet.goals.single { it.exercise=="pushup" }.targets)
        assertEquals(180,sheet.goals.single { it.exercise=="pushup" }.windowSeconds)
        assertTrue(requirements("25 tractions ; améliorer mon grip").any { it.selection.capacityId=="muscle.grip_endurance" })
        assertFalse(requirements("25 tractions").any { it.selection.capacityId=="muscle.grip_endurance" })
        assertEquals(1,requirements().count { it.selection.capacityId=="muscle.grip_endurance" })
    }

    @Test fun unknownGripHasAnExplicitMeasurementPathAndNoInventedDose() {
        val configured=facts()
        val g=configured.journal.input.goals.single()
        val unknown=g.copy(ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
        val entries=configured.journal.entries.map { if(it.kind=="goal") it.copy(payload=Codec.json.encodeToString(unknown)) else it }
        val f=AmbitionAdoption.facts(pack,entries,now)
        val requirements=CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)),pack,AmbitionProtocols.selections(unknown,f))
        val offered=PathMethods.evaluate(requirements,f).single { grip().id in it.requirementIds }
        assertEquals(GripMeasurementPreparation.SCOPE,offered.method!!.selection.scopeId)
        assertTrue(offered.plans.isEmpty());assertTrue(offered.sources.isEmpty())
        assertEquals(setOf("hang_max"),offered.measurementProtocolIds)
        assertTrue(offered.measurementsFr.any { it.contains("prise") })
        val project=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(unknown,f))
        assertEquals(PathSeal.BUILT,project.seal)
        assertTrue(project.capacities.states.filter { it.selection.capacityId=="muscle.grip_endurance" }.all { it.value==null })
        assertTrue(project.sessions.none { it.methodId==offered.method!!.id })
        assertEquals(project.sessions.size,project.sessions.map { it.plan.name }.distinct().size)
        assertTrue("hang_max" in project.measurementProtocolIds)
        val explicitlyUnknown=unknown.copy(ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,
            listOf(AmbitionProtocolChoice(grip().id))))
        val declared=AmbitionProtocols.selections(explicitlyUnknown,pack)
        assertNull(declared.getValue(grip().id).scopeId) // explicit unknown remains exactly unknown
        assertFalse(PathMethods.inputsAdmitted(offered.method!!,f.copy(pack=pack.copy(tests=pack.tests.filterNot { it.id=="hang_max" }))))
        assertTrue(GripMeasurementPreparation.evaluate(requirements.single { it.id==grip().id },
            f.copy(pack=pack.copy(tests=pack.tests.filterNot { it.id=="hang_max" }))).plans.isEmpty())
    }

    @Test fun onlyAnExplicitHangDurationBelongsToTheGripTarget() {
        val target=grip("25 tractions ; tenir un dead hang de 60 secondes en pronation").target
        assertNotNull(target)
        assertTrue(target!!.raw.contains("60"))
        assertNull(grip("100 pompes en 3 min ; améliorer mon grip").target)
        assertNull(grip("améliorer mon grip et courir 5 km en 25 min").target)
    }

    @Test fun absentGripMeasurementIsExplicitEvenWhenPullupsAndOrdinaryHangsWereCompleted() {
        val f=facts(activities=listOf(activity("complete",ActivityState.COMPLETED,10,20)))
        val offered=offer(f)
        assertTrue(offered.plans.isEmpty())
        assertTrue(offered.measurementProtocolIds.contains("hang_max"))
        assertTrue(offered.measurementsFr.any { it.contains("pronation") })
        val sheet=ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
        val readings=ProgramProgress.read(sheet,f.journal.input,f.journal.tests,now,zone=zone)
        assertEquals(listOf(10.0),readings.single { it.goal.exercise=="pullup" }.points.map { it.value })
        assertEquals(listOf(20.0),readings.single { it.goal.kind==ProgramSheet.Kind.GRIP }.points.map { it.value })
        assertTrue(readings.single { it.goal.kind==ProgramSheet.Kind.GRIP }.points.all { it.sourceKind=="set" })
    }

    @Test fun theExactStandardizedGripReferenceFeedsItsOwnDoseAndItsOwnProgressSources() {
        val reference=hang();val f=facts(listOf(reference))
        val offered=offer(f)
        assertEquals(listOf(reference.id),offered.sources.map { it.id })
        val hangStep=offered.plans.single().steps.single { it.exercise=="dead_hang" && it.block==Block.MAIN }
        assertEquals(22,hangStep.seconds);assertEquals(LoadKind.BODYWEIGHT,hangStep.load.kind)
        val p=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(f.journal.input.goals.single(),f))
        assertTrue(p.requirements.any { it.selection.capacityId=="muscle.grip_endurance" })
        val sheet=ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
        val readings=ProgramProgress.read(sheet,f.journal.input,f.journal.tests,now,zone=zone)
        val read=readings.single { it.goal.kind==ProgramSheet.Kind.GRIP }
        assertEquals(listOf(44.0),read.points.map { it.value })
        assertEquals("test",read.points.single().sourceKind);assertEquals(reference.id,read.points.single().sourceId)
        assertTrue(readings.single { it.goal.exercise=="pullup" }.points.isEmpty())
        assertEquals("Pas encore de date estimable.",read.forecastFr)
        val ref=ProgramReferences.fromReadings(readings).single { it.goal.kind==ProgramSheet.Kind.GRIP }
        assertNotNull(ref.measured)
    }

    @Test fun completedGeneralPreparationUnlocksTheRealBenchmarkButPartialSideAndGapDoNot() {
        val configured=facts();val g=configured.journal.input.goals.single()
        val unknown=g.copy(ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
        val heads=configured.journal.entries.map { if(it.kind=="goal") it.copy(payload=Codec.json.encodeToString(unknown)) else it }
        val f=AmbitionAdoption.facts(pack,heads,now)
        val p=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(unknown,f))
        val plan=p.sessions.first { candidate -> candidate.plan.steps.any { it.exercise=="dead_hang" && it.block==Block.MAIN } }.plan
        val at=now-6*day
        var session=SessionReducer.start("synthetic-composite-grip",plan,at)
        var tick=0
        fun act(kind:ActionKind,result:SetResult?=null) {
            tick++
            session=SessionReducer.apply(session,Action("act-$tick",session.id,kind,at+tick*1000L,tick*1000L,"fixture-boot",result))
        }
        while(session.current!=null) {
            val st=session.plan.steps.single { it.id==session.current }
            act(ActionKind.VALIDATE,SetResult("actual-$tick",st.id,st.exercise,st.block,
                session.actual.count { it.step==st.id }+1,at+tick*1000L,st.load,
                reps=if(st.exercise=="pushup" && st.seconds==180) 96 else st.reps,seconds=st.seconds,
                distanceM=st.distanceM,rir=4,rpe=6.0,techniqueOk=true,perSide=st.perSide))
            act(ActionKind.READY)
        }
        act(ActionKind.FINISH)
        val actual=SessionReducer.activity(session,zone.id)
        val input=f.journal.input.copy(activities=listOf(actual))
        val protocol=pack.tests.single { it.id=="hang_max" }
        val planner=BenchmarkPlanning(pack,now)
        assertTrue(planner.errors(protocol,input,emptyList()).toString(),planner.errors(protocol,input,emptyList()).isEmpty())
        val run=planner.create("real-test-pending",protocol,BenchmarkConditions("pronation",warmupDose=1),input,
            emptyList(),BenchmarkClock(now,0,"benchmark-boot"))
        assertEquals(actual.id,run.reference);assertNull(run.result)
        assertTrue(BenchmarkReducer.valid(run))
        for(unusable in listOf(actual.copy(state=ActivityState.PARTIAL),actual.copy(at=now-9*day,
            sets=actual.sets.map { it.copy(at=it.at-3*day) }),actual.copy(sets=actual.sets.map { it.copy(perSide=true) }))) {
            assertTrue(planner.errors(protocol,input.copy(activities=listOf(unusable)),emptyList()).isNotEmpty())
        }
        val readings=ProgramProgress.read(ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises),
            input,emptyList(),now,zone=zone)
        assertEquals(6,readings.size)
        assertTrue(readings.single { it.goal.kind==ProgramSheet.Kind.GRIP }.points.all { it.sourceKind=="set" && it.sourceParentId==actual.id })
        assertTrue(readings.single { it.goal.exercise=="pullup" }.points.all { it.sourceId!=run.id })
        assertTrue(offer(facts(activities=listOf(actual))).plans.isEmpty()) // work did not manufacture hang_max
    }

    @Test fun historyKeepsItsProtocolGripAndMeasuredWeightConventionsWithoutInventingAReference() {
        val base=hang("base",28,40.0)
        val next=hang("next",14,44.0)
        val other=hang("other",1,100.0,"supination")
        val sheet=ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
        fun reading(tests:List<TestResult>)=ProgramProgress.read(sheet,facts().journal.input,tests,now,zone=zone)
            .single { it.goal.kind==ProgramSheet.Kind.GRIP }
        val r=reading(listOf(base,next,other))
        assertEquals(3,r.points.size)
        assertEquals(r.points[0].comparisonKey,r.points[1].comparisonKey)
        assertNotEquals(r.points[1].comparisonKey,r.points[2].comparisonKey)
        assertEquals("Pas encore de date estimable.",r.forecastFr)
        val changedVersion=other.copy(version="historical-version")
        assertNotEquals(r.points[0].comparisonKey,reading(listOf(base,changedVersion)).points.last().comparisonKey)
        val unknown=listOf(base,next,other).map { it.copy(conditions=it.conditions!!.copy(bodyWeight=null)) }
        assertEquals(3,reading(unknown).points.size)
        assertEquals(3,reading(unknown).points.map { it.comparisonKey }.distinct().size)
        assertEquals("Pas encore de date estimable.",reading(unknown).forecastFr)
        val contradicted=base.copy(value=90.0,seconds=90.0)
        assertTrue(reading(listOf(base,contradicted)).points.isEmpty())
        assertTrue(reading(listOf(base.copy(deviations=listOf("prise inconnue")))).points.isEmpty())
    }

    @Test fun partialReturnNeverCreditsEitherCapacityAndConditionsRemainSeparate() {
        val partial=activity("partial",ActivityState.PARTIAL,25,180)
        val f=facts(activities=listOf(partial))
        val sheet=ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
        val reads=ProgramProgress.read(sheet,f.journal.input,f.journal.tests,now,zone=zone)
        assertTrue(reads.all { it.points.isEmpty() })
        assertTrue(offer(f).plans.isEmpty())
        assertEquals(2,f.journal.input.activities.single().sets.size) // actual work still exists for recovery/safety
        val correct=hang("correct",2,44.0)
        val different=hang("different-grip",1,200.0,"supination")
        assertEquals(22,offer(facts(listOf(correct,different))).plans.single().steps.single { it.exercise=="dead_hang" && it.block==Block.MAIN }.seconds)
        for(invalid in listOf(correct.copy(version="other-version"),correct.copy(at=now-29*day),correct.copy(respected=false),
            correct.copy(deviations=listOf("prise modifiée")))) {
            if(BenchmarkReducer.validResult(invalid)) assertTrue(offer(facts(listOf(invalid))).plans.isEmpty())
            else {
                try { facts(listOf(invalid)); fail("Le journal canonique doit refuser ce test invalide") }
                catch (_: IllegalArgumentException) { }
                // Defence in depth for a pure caller with an unvalidated list: still no dose.
                assertTrue(offer(f.copy(journal=f.journal.copy(tests=listOf(invalid)))).plans.isEmpty())
            }
        }
    }
}
