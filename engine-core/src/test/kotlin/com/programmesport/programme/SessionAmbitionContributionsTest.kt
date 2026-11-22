package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SessionAmbitionContributionsTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; " +
        "100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 20/03/2027"
    private val goal=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,null,
        GoalStatus.ACTIVE,now-day,now-day,ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
    private fun e(kind:String,id:String,payload:String,rev:String="base",deleted:Boolean=false)=
        Entry("$kind-$id-$rev",id,kind,now-1000,now,zone.id,payload,deleted=deleted)
    private fun heads(activities:List<Activity> = emptyList(),g:Goal=goal,parent:GoalProgram?=null,extra:List<Entry> = emptyList()):List<Entry> =
        listOf(e("goal",g.id,Codec.json.encodeToString(g)),e("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))+
            activities.map {e("activity",it.id,Codec.json.encodeToString(it),it.id)}+
            listOfNotNull(parent?.let {e("goal_program",it.id,Codec.json.encodeToString(it))})+extra
    private fun facts(entries:List<Entry>,authorized:Boolean?=null):PathFacts=if(authorized==null) AmbitionAdoption.facts(pack,entries,now)
        else PathFacts.authorized(pack,entries,now,authorized)
    private fun finish(id:String="session",at:Long=now-600000,load:Load=Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0),
        pushSeconds:Int=180,pushReps:Int?=96,grip:Boolean=true):Activity {
        val base=pack.templates.first {it.id=="foundation"}
        val main=listOf(Step("bench-step","bench",Block.MAIN,1,reps=5,load=load,rest=60,instruction="Série synthétique propre.",purpose="Repère de charge saisi."),
            Step("pull-step","pullup",Block.MAIN,1,reps=6,rest=60,instruction="Tractions propres.",purpose="Répétitions réellement saisies."),
            Step("push-step","pushup",Block.MAIN,1,seconds=180,rest=60,instruction="Pompes et pauses dans la fenêtre.",purpose="Compte explicitement renseigné."))+
            if(grip) listOf(Step("grip-step","dead_hang",Block.MAIN,1,seconds=22,rest=60,instruction="Suspension sans échec.",purpose="Durée de travail renseignée.")) else emptyList()
        var s=SessionReducer.start(id,base.copy(id="synthetic-six",calibration=false,steps=base.steps.filter {it.block==Block.WARMUP}+main+
            base.steps.filter {it.block==Block.COOLDOWN}),at)
        var tick=0
        fun act(kind:ActionKind,result:SetResult?=null) {tick++;s=SessionReducer.apply(s,Action("$id-$tick",s.id,kind,at+tick*1000,
            tick*1000L,"synthetic-boot",result))}
        while(s.current!=null) {
            val st=s.plan.steps.single {it.id==s.current}
            act(ActionKind.VALIDATE,SetResult("$id-set-$tick",st.id,st.exercise,st.block,s.actual.count {it.step==st.id}+1,
                at+tick*1000,st.load,reps=if(st.exercise=="pushup")pushReps else st.reps,
                seconds=if(st.exercise=="pushup")pushSeconds else st.seconds,rir=4,rpe=6.0,techniqueOk=true,perSide=st.perSide))
            act(ActionKind.READY)
        }
        act(ActionKind.FINISH)
        return SessionReducer.activity(s,zone.id)
    }
    private fun read(before:List<Entry>,after:List<Entry>,id:String="session")=SessionAmbitionContributions.read(facts(before),facts(after),id,zone)
    private fun rows(reading:SessionAmbitionContributions.Reading)=reading.ambitions.single().rows
    private fun rejected(block:()->Unit){try{block();fail("Source invalide doit être refusée")}catch(_:IllegalArgumentException){}}

    @Test fun realGuidedCompletionFeedsOnlyItsExactSixGoalsAndNeverDatesTheDeclaredLevel() {
        val current=finish();assertEquals(ActivityState.COMPLETED,current.state)
        val before=heads();val after=heads(listOf(current));val reading=read(before,after);val rows=rows(reading)
        assertEquals(6,rows.size)
        val bench=rows.single {it.goal.exercise=="bench"}
        assertEquals(60.0,bench.declaredStart!!,0.0);assertNull(bench.beforeReference);assertNull(bench.comparableReferenceDelta)
        assertEquals(70.0,bench.afterReference!!.value,0.0001);assertTrue(bench.afterReference!!.estimated)
        assertEquals(SessionAmbitionContributions.ChangeKind.ADDED,bench.changes.single().kind)
        assertEquals("activity-session-session",bench.work.single().witness.parent!!.revision)
        assertEquals(current.sets.single {it.exercise=="bench"}.id,bench.work.single().witness.source.id)
        assertEquals(1,rows.single {it.goal.exercise=="pullup"}.changes.size)
        assertEquals(1,rows.single {it.goal.kind==ProgramSheet.Kind.GRIP}.changes.size)
        for(kind in listOf(ProgramSheet.Kind.BODY_WEIGHT,ProgramSheet.Kind.CARDIO)) {
            val row=rows.single {it.goal.kind==kind};assertTrue(row.changes.isEmpty());assertNull(row.afterReference)
        }
        assertEquals(before,heads());assertEquals(current,reading.afterActivity)
        assertFalse(reading.writes)
        assertTrue(rows.all {it.factsFr.any {fact->fact.contains("Aucune cible n’est marquée atteinte")}})
    }

    @Test fun pullupsDoNotMeasureGripAndAnOverlongPushupCountDoesNotConfirmTheWindow() {
        val current=finish(grip=false,pushSeconds=181,pushReps=100)
        val r=rows(read(heads(),heads(listOf(current))))
        val grip=r.single {it.goal.kind==ProgramSheet.Kind.GRIP};assertTrue(grip.work.isEmpty());assertTrue(grip.changes.isEmpty())
        assertTrue(grip.factsFr.any {it.contains("tractions ne mesurent pas le grip")})
        val push=r.single {it.goal.exercise=="pushup"}
        assertEquals(SessionAmbitionContributions.Window.OUTSIDE_RECORDED_WINDOW,push.work.single().window)
        assertTrue(push.changes.isEmpty())
        val within=finish(pushSeconds=165,pushReps=100)
        val allowed=runsWithin(within)
        assertEquals(SessionAmbitionContributions.Window.WITHIN_RECORDED_WINDOW,allowed.work.single().window)
        assertTrue(allowed.changes.isEmpty()) // existing comparison protocol stays exactly180s
        val uncounted=runsWithin(finish(pushReps=null))
        assertEquals(SessionAmbitionContributions.Window.NOT_DOCUMENTED,uncounted.work.single().window)
    }
    private fun runsWithin(current:Activity)=rows(read(heads(),heads(listOf(current)))).single {it.goal.exercise=="pushup"}

    @Test fun partialWorkRemainsFactualButCannotBecomeAValidatedReference() {
        val partial=finish().copy(state=ActivityState.PARTIAL)
        val r=rows(read(heads(),heads(listOf(partial))))
        assertTrue(r.all {it.changes.isEmpty() && it.afterReference==null && it.comparableReferenceDelta==null})
        assertTrue(r.filter {it.work.isNotEmpty()}.all {it.partial})
        assertTrue(r.single {it.goal.exercise=="bench"}.factsFr.any {it.contains("charge et la sûreté")})
        assertEquals(partial.sets.size,finish().sets.size)
    }

    @Test fun unknownEffortOrUnconfirmedQualityStaysVisibleWithoutAComparableGain() {
        for(unknownEffort in listOf(true,false)) {
            fun uncertain(a:Activity)=a.copy(sets=a.sets.map {set -> if(unknownEffort) set.copy(rir=null,rpe=null) else set.copy(techniqueOk=null)})
            val previous=uncertain(finish("previous",now-day,Load(LoadKind.BAR_TOTAL,50.0,"bar20",20.0)))
            val current=uncertain(finish())
            val row=rows(read(heads(listOf(previous)),heads(listOf(previous,current)))).single {it.goal.exercise=="bench"}
            assertNotNull(row.beforeReference);assertNotNull(row.afterReference)
            assertFalse(row.work.isEmpty());assertNull(row.comparableReferenceDelta)
            assertNotEquals(ProgramProgress.ComparisonAdmission.ADMITTED,ProgramProgress.comparisonAdmission(row.afterReference!!))
        }
    }

    @Test fun comparableDeltaUsesOnlyExistingMeasuredReferencesAndKeepsLoadConventionsApart() {
        val previous=finish("previous",now-14*day,Load(LoadKind.BAR_TOTAL,50.0,"bar20",20.0))
        val current=finish()
        val r=rows(read(heads(listOf(previous)),heads(listOf(previous,current)))).single {it.goal.exercise=="bench"}
        assertEquals(70.0-50.0*(1+5/30.0),r.comparableReferenceDelta!!,0.0001)
        val pair=finish(load=Load(LoadKind.PAIR,20.0,"dumbbells"))
        val changed=rows(read(heads(listOf(previous)),heads(listOf(previous,pair)))).single {it.goal.exercise=="bench"}
        assertNull(changed.comparableReferenceDelta)
        assertEquals(LoadKind.PAIR,changed.afterReference!!.loadKind)
        assertTrue(changed.work.single().loadFr.contains("par main"))
    }

    @Test fun correctionAndTombstoneWithdrawTheirOwnSourcesWithoutBecomingFitnessLoss() {
        val original=finish();val before=heads(listOf(original))
        val corrected=original.copy(corrected=true,sets=original.sets.map {if(it.exercise=="bench")it.copy(load=it.load.copy(kg=55.0))else it})
        val after=heads(listOf(corrected)).map {if(it.kind=="activity")it.copy(id="corrected-head")else it}
        val row=rows(read(before,after)).single {it.goal.exercise=="bench"}
        assertEquals(SessionAmbitionContributions.ChangeKind.CORRECTED,row.changes.single().kind)
        assertNull(row.comparableReferenceDelta)
        assertEquals("corrected-head",row.changes.single().witnesses.last().parent!!.revision)
        val removed=before.map {if(it.kind=="activity")it.copy(id="deleted-head",deleted=true)else it}
        val gone=read(before,removed)
        assertNull(gone.afterActivity)
        assertTrue(rows(gone).filter {it.changes.isNotEmpty()}.all {it.changes.all {change->change.kind==SessionAmbitionContributions.ChangeKind.WITHDRAWN}})
        assertTrue(rows(gone).all {it.comparableReferenceDelta==null})
        val restored=before.map {if(it.kind=="activity")it.copy(id="restored-head")else it}
        val undo=read(removed,restored)
        assertTrue(rows(undo).flatMap {it.changes}.all {it.kind==SessionAmbitionContributions.ChangeKind.RESTORED})
        assertTrue(rows(undo).all {it.comparableReferenceDelta==null})
        rejected {read(heads(),heads())}
        val broken=after.map {if(it.kind=="activity")it.copy(entity="wrong-id")else it}
        rejected {read(before,broken)}
    }

    @Test fun parentMetadataAndBodyPrivacyAreReadFromTheExactCurrentHeads() {
        val p=GoalProgram("parent","Programme",defaultDeadline=GoalDates.parse("30/06/2027",zone),defaultPriority=1.4,created=now-day,modified=now)
        val g=goal.copy(programId=p.id,inheritProgramDeadline=true,inheritProgramPriority=true)
        val current=finish()
        val before=heads(g=g,parent=p);val after=heads(listOf(current),g,parent=p.copy(defaultPriority=0.7)).map {if(it.kind=="goal_program")it.copy(id="parent-updated")else it}
        val r=read(before,after)
        assertEquals(0.7,r.ambitions.single().after!!.effectiveGoal.priority,0.0)
        assertEquals(LocalDate.of(2027,6,30),r.ambitions.single().after!!.sheet.deadline)
        assertTrue(rows(r).all {it.contextChanged && it.comparableReferenceDelta==null})
        assertTrue(r.ambitions.single().sources.any {it.kind=="goal_program"})
        assertTrue(r.modelFacts(false).isEmpty())
        assertTrue(r.modelFacts(true).isEmpty()) // local raw facts are not an authorization grant
        val allowed=SessionAmbitionContributions.read(facts(before,true),facts(after,true),current.id,zone)
        assertTrue(allowed.modelFacts(true).isNotEmpty())
        assertTrue(allowed.modelFacts(true).all {it.startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER)})
        val denied=SessionAmbitionContributions.read(facts(before,false),facts(after,false),current.id,zone)
        assertTrue(denied.modelFacts(true).isEmpty())
    }
    @Test fun aSourceRevisionUsesItsActualPredecessorAndUnrelatedBodyMeasureIsNotGras() {
        val old=finish();val first=heads(listOf(old))
        val oldHead=first.single {it.kind=="activity"}
        val correction=old.copy(corrected=true,sets=old.sets.map {if(it.exercise=="bench")it.copy(load=it.load.copy(kg=55.0))else it})
        val updated=first.map {if(it.kind=="activity")it.copy(id="new-activity-head",recorded=now+1,supersedes=oldHead.id,payload=Codec.json.encodeToString(correction))else it}
        val observation=Observation("weight","weight",80.0,"kg",now-1000,zone.id,Source(Origin.MANUAL,"balance",at=now))
        val withWeight=updated+e("observation",observation.id,Codec.json.encodeToString(observation))
        val r=SessionAmbitionContributions.fromRevision(pack,withWeight,oldHead,old.id,now,zone)
        assertEquals(oldHead.id,r.activitySources.first().revision)
        assertEquals("new-activity-head",r.activitySources.last().revision)
        val body=rows(r).single {it.goal.kind==ProgramSheet.Kind.BODY_WEIGHT}
        assertNull(body.beforeReference);assertNull(body.afterReference);assertTrue(body.changes.isEmpty())
        assertTrue(body.referenceWitnesses.isEmpty())
        val cardio=rows(r).single {it.goal.kind==ProgramSheet.Kind.CARDIO}
        assertNotNull(cardio.activityWork);assertNull(cardio.afterReference)
        rejected {SessionAmbitionContributions.fromRevision(pack,withWeight,null,old.id,now,zone)}
    }

    @Test fun aRemovedAmbitionKeepsItsHistoricalWitnessButReceivesNoCurrentCredit() {
        val current=finish();val before=heads(listOf(current))
        val removed=before.map {if(it.kind=="goal")it.copy(id="goal-removed",deleted=true)else it}
        val r=read(before,removed)
        assertNull(r.ambitions.single().after)
        assertTrue(r.ambitions.single().sources.any {it.kind=="goal" && it.revision=="goal-removed"})
        assertTrue(rows(r).all {it.contextChanged && it.afterReference==null && it.comparableReferenceDelta==null})
        assertEquals(current,r.afterActivity)
    }

}
