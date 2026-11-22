package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeContributionTemporalJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; " +
        "100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 20/03/2027"
    private val goal:Goal by lazy {
        val at=now-day
        val configuration=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,at,at,ambitionConfiguration=configuration)
        fun entry(kind:String,id:String,payload:String)=Entry("adoption-$kind-$id",id,kind,at,at,zone.id,payload)
        val heads=listOf(entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,
            coachMaxMinutes=180,weeklyMinutes=(1..7).associateWith{180},windows=listOf("00:00","23:59")))))+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}
        val facts=AmbitionAdoption.facts(pack,heads,at)
        val initial=com.programmesport.chemin.c4.CheminProjector.project(
            com.programmesport.chemin.AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("equipment-adoption","equipment-proposal",
            PathDecision.ADOPT,at,"equipment-facts",AmbitionProtocols.packFingerprint(pack),"Programme relu explicitement.")
        val held=com.programmesport.chemin.c6.HeldPathCodec.capture(initial,facts.journal,pack,at,decision)
        AmbitionAdoption.goal(initial,0,at).copy(deadline=now+60*day,ambitionConfiguration=configuration,heldPath=held)
    }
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

    @Test fun futureCompletionKeepsItsSourceButSuppliesNoObservedVolumeOrContribution() {
        val future=finish(at=now+60_000).copy(duration=600,activeDuration=540,distanceM=1000.0)
        val reading=read(heads(),heads(listOf(future)))
        assertEquals(future,reading.afterActivity);assertTrue(reading.activitySources.isNotEmpty())
        val rows=rows(reading);assertEquals(6,rows.size)
        assertTrue(rows.all{it.work.isEmpty() && it.changes.isEmpty() && it.afterReference==null && it.comparableReferenceDelta==null})
        assertNull("Future activity is not observed cardio volume",rows.single{it.goal.kind==ProgramSheet.Kind.CARDIO}.activityWork)
        assertTrue(rows.flatMap{it.factsFr}.none{it.contains("Volume observé")})
        assertEquals(goal,reading.ambitions.single().after!!.sourceGoal)
        assertEquals(goal.heldPath,reading.ambitions.single().after!!.sourceGoal.heldPath)
    }

    @Test fun futurePartialWorkIsNotObservedBeforeItsSourceDateEither() {
        val future=finish(at=now+60_000).copy(state=ActivityState.PARTIAL,duration=600,activeDuration=540,distanceM=1000.0)
        val r=rows(read(heads(),heads(listOf(future))))
        assertTrue(r.all{it.work.isEmpty() && it.changes.isEmpty() && it.afterReference==null})
        assertNull(r.single{it.goal.kind==ProgramSheet.Kind.CARDIO}.activityWork)
        assertTrue(r.flatMap{it.factsFr}.none{it.contains("Réalisation partielle") || it.contains("Volume observé")})
    }

    @Test fun movingARecordedSourceIntoTheFutureWithdrawsCurrentCreditWithoutErasingItsRealPredecessor() {
        val original=finish(pushReps=100);val before=heads(listOf(original));val previous=before.single{it.kind=="activity"}
        val future=original.copy(at=now+1,corrected=true,sets=original.sets.map{it.copy(at=now+2)})
        val current=previous.copy(id="future-correction",recorded=now+1,supersedes=previous.id,payload=Codec.json.encodeToString(future))
        val after=before.map{if(it.kind=="activity")current else it}
        val reading=SessionAmbitionContributions.fromRevision(pack,after,previous,original.id,now,zone)
        assertEquals(original,reading.beforeActivity);assertEquals(future,reading.afterActivity)
        assertTrue(rows(reading).all{it.work.isEmpty() && it.afterReference==null && it.comparableReferenceDelta==null})
        assertTrue(rows(reading).flatMap{it.changes}.isNotEmpty())
        assertTrue(rows(reading).flatMap{it.changes}.all{it.kind==SessionAmbitionContributions.ChangeKind.WITHDRAWN && it.before!=null && it.after==null})
        assertTrue(reading.activitySources.any{it.revision==previous.id})
        assertTrue(reading.activitySources.any{it.revision==current.id})
        assertNull(rows(reading).single{it.goal.kind==ProgramSheet.Kind.CARDIO}.activityWork)
    }

    @Test fun exactObservationBoundaryAdmitsOnlyItsOwnSixAxisFactsAndNoIndirectAchievement() {
        val original=finish(pushReps=100)
        val present=original.copy(at=now,sets=original.sets.map{it.copy(at=now)})
        val reading=read(heads(),heads(listOf(present)));val r=rows(reading)
        assertEquals(6,r.size)
        assertTrue(r.single{it.goal.exercise=="pullup"}.work.all{it.result.exercise=="pullup"})
        assertTrue(r.single{it.goal.kind==ProgramSheet.Kind.GRIP}.work.all{it.result.exercise=="dead_hang"})
        assertEquals(100.0,r.single{it.goal.exercise=="pushup"}.afterReference!!.value,0.0)
        assertNotNull(r.single{it.goal.kind==ProgramSheet.Kind.CARDIO}.activityWork)
        assertNull(r.single{it.goal.kind==ProgramSheet.Kind.CARDIO}.afterReference)
        assertNull(r.single{it.goal.kind==ProgramSheet.Kind.BODY_WEIGHT}.afterReference)
        assertTrue(r.all{it.factsFr.any{f->f.contains("Aucune cible n’est marquée atteinte")}})
    }

    @Test fun historicalHundredPushupsSurvivesAPartialFiftyButItsOwnCorrectionAndWithdrawalInvalidateTheReference() {
        val history=finish("previous",now-day,pushReps=100)
        val partial=finish(pushReps=50,grip=false).copy(state=ActivityState.PARTIAL)
        val stable=heads(listOf(history,partial))
        val r=rows(read(heads(listOf(history)),stable))
        val push=r.single{it.goal.exercise=="pushup"}
        assertEquals(50,push.work.single().result.reps);assertEquals(100.0,push.afterReference!!.value,0.0)
        assertTrue(push.changes.isEmpty());assertNull(push.comparableReferenceDelta)
        val grip=r.single{it.goal.kind==ProgramSheet.Kind.GRIP}
        assertTrue(grip.work.isEmpty());assertTrue(grip.changes.isEmpty());assertEquals(22.0,grip.afterReference!!.value,0.0)
        val corrected=history.copy(corrected=true,sets=history.sets.map{if(it.exercise=="pushup")it.copy(reps=80)else it})
        val changed=stable.map{if(it.kind=="activity" && it.entity==history.id)it.copy(id="corrected-history",payload=Codec.json.encodeToString(corrected))else it}
        val correction=rows(read(stable,changed,history.id)).single{it.goal.exercise=="pushup"}
        assertEquals(100.0,correction.beforeReference!!.value,0.0);assertEquals(80.0,correction.afterReference!!.value,0.0)
        assertEquals(SessionAmbitionContributions.ChangeKind.CORRECTED,correction.changes.single().kind)
        assertNull(correction.comparableReferenceDelta)
        val removed=changed.map{if(it.kind=="activity" && it.entity==history.id)it.copy(id="removed-history",deleted=true)else it}
        val withdrawal=read(changed,removed,history.id)
        assertTrue(rows(withdrawal).all{it.afterReference==null && it.comparableReferenceDelta==null})
        assertEquals(listOf(partial),facts(removed).journal.input.activities)
        assertEquals(6,withdrawal.ambitions.single().after!!.sheet.goals.size)
        assertEquals(goal.heldPath,withdrawal.ambitions.single().after!!.sourceGoal.heldPath)
    }

    @Test fun nextProposalNeverUsesFutureRealizationsOrPrescriptionsAsDemonstratedExposure() {
        val future=finish(at=now+60_000,pushReps=100)
        val base=facts(heads()).journal.input
        val withFuture=facts(heads(listOf(future))).journal.input
        fun propose(input:Input)=NextSportSession.propose(pack,input,now,45).plan
        assertEquals(propose(base),propose(withFuture))
        val planned=future.copy(at=now-1000,state=ActivityState.PLANNED,sets=emptyList())
        assertEquals(propose(base),propose(facts(heads(listOf(planned))).journal.input))
        assertEquals(future,facts(heads(listOf(future))).journal.input.activities.single())
    }
}
