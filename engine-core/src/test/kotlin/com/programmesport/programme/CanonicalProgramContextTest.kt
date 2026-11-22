package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CanonicalProgramContextTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; " +
        "améliorer mon cardio ; échéance le 20/03/2027"
    private fun date(s:String)=LocalDate.parse(s).atStartOfDay(zone).toInstant().toEpochMilli()
    private fun goal()=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,
        date("2027-03-20"),GoalStatus.ACTIVE,now-1000,now-1000,
        ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
    private fun parent(deadline:Long?=date("2027-03-28"),priority:Double?=1.4)=
        GoalProgram("parent","Programme composite",defaultPriority=priority,defaultDeadline=deadline,created=now-1000,modified=now)
    private fun heads(g:Goal=goal(),p:GoalProgram?=null,revision:String="a"):List<Entry> {
        fun e(kind:String,id:String,payload:String)=Entry("$revision-$kind-$id",id,kind,now,now,zone.id,payload)
        return listOf(e("goal",g.id,Codec.json.encodeToString(g)),e("settings","preferences",
            Codec.json.encodeToString(Settings(timeZoneId=zone.id,easyPace=null)))) +
            listOfNotNull(p?.let {e("goal_program",it.id,Codec.json.encodeToString(it))}) +
            pack.equipment.map {e("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}
    }
    private fun facts(g:Goal=goal(),p:GoalProgram?=null,revision:String="a")=AmbitionAdoption.facts(pack,heads(g,p,revision),now)
    private fun read(f:PathFacts)=CanonicalProgramContext.read(goal().id,f,zone)
    private fun rejected(block:()->Unit) { try {block();fail("La proposition doit être relue") } catch (_:IllegalArgumentException) {} }

    @Test fun changedDeadlineAndPriorityOverrideTheOldPhraseWithoutChangingAnyTarget() {
        val old=read(facts())
        val changed=goal().copy(deadline=date("2027-06-30"),priority=1.3)
        val f=facts(changed,revision="b");val current=read(f)
        assertEquals(LocalDate.of(2027,6,30),current.view.sheet.deadline)
        assertEquals(listOf(LocalDate.of(2027,3,20)),current.view.citedDates)
        assertEquals(1.3,current.view.effectiveGoal.priority,0.0)
        assertEquals(6,current.view.sheet.goals.size)
        assertEquals(old.view.sheet.goals.map { Triple(it.exercise,it.targets,it.windowSeconds) },current.view.sheet.goals.map { Triple(it.exercise,it.targets,it.windowSeconds) })
        val project=CanonicalProgramContext.project(current,f)
        assertEquals(phrase,project.ambitions.single().phrase)
        assertEquals("30/06/2027",project.ambitions.single().horizon!!.text)
        assertTrue(project.reasonsFr.any { it.contains("1.3") })
        assertTrue(project.capacities.states.all { it.value==null })
        rejected { CanonicalProgramContext.project(old,f) }
    }

    @Test fun removedDeadlineAndLegacyNullNeverReactivateTheWrittenDate() {
        val f=facts(goal().copy(deadline=null));val current=read(f)
        assertNull(current.view.sheet.deadline);assertNull(current.view.sheet.weeks)
        assertNull(CanonicalProgramContext.project(current,f).ambitions.single().horizon)
        assertTrue(current.view.citedDates.isNotEmpty())
        assertTrue(current.view.sheet.goals.all { it.realism==ProgramSheet.Realism.UNKNOWN })
        val legacy=ProgramSheet.parse(phrase,Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),pack.exercises)
        assertEquals(LocalDate.of(2027,3,20),legacy.deadline) // phrase-only API unchanged
        val readings=ProgramProgress.read(current.view.sheet,f.journal.input,emptyList(),now,zone=zone)
        assertTrue(readings.all { it.points.isEmpty() && it.forecastFr=="Pas encore de date estimable." })
    }

    @Test fun inheritanceAndOwnOverridesReachTheSameCivilTrajectoryAcrossDst() {
        val p=parent();val g=goal().copy(programId=p.id,inheritProgramDeadline=true,inheritProgramPriority=true)
        val f=facts(g,p);val c=read(f)
        assertEquals(p.defaultDeadline,c.view.effectiveGoal.deadline)
        assertEquals(1.4,c.view.effectiveGoal.priority,0.0)
        assertTrue(c.view.resolved.deadlineInherited);assertTrue(c.view.resolved.priorityInherited)
        val horizon=TrajectoryLongHorizon.read(UserTrajectoryFacts(f.journal.input),null,null,zone,now,365,365)
        assertEquals("2027-03-28",horizon.deadlines.single().day)
        val next=LocalDate.of(2027,3,29).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(23*3600000L,next-p.defaultDeadline!!)
        val own=CanonicalProgramContext.ownPriority(CanonicalProgramContext.ownDeadline(g,date("2027-10-31")),0.8)
        val cOwn=read(facts(own,p))
        assertEquals(LocalDate.of(2027,10,31),cOwn.view.sheet.deadline)
        assertEquals(0.8,cOwn.view.effectiveGoal.priority,0.0)
        assertFalse(own.inheritProgramDeadline);assertFalse(own.inheritProgramPriority)
        val after=LocalDate.of(2027,11,1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(25*3600000L,after-own.deadline!!)
        val clearedParent=read(facts(g,p.copy(defaultDeadline=null,defaultPriority=null)))
        assertNull(clearedParent.view.sheet.deadline)
        assertEquals(g.priority,clearedParent.view.effectiveGoal.priority,0.0)
        assertTrue(clearedParent.view.resolved.deadlineInherited)
        assertFalse(clearedParent.view.resolved.priorityInherited)
        val removed=CanonicalProgramContext.ownDeadline(g,null)
        assertNull(read(facts(removed,p)).view.sheet.deadline)
        assertFalse(removed.inheritProgramDeadline)
    }

    @Test fun parentChangeHasItsRealSourceAndOldAdoptedDocumentStaysHistorical() {
        val p=parent(date("2027-03-28"));val g=goal().copy(programId=p.id,inheritProgramDeadline=true,inheritProgramPriority=true)
        val before=facts(g,p);val old=CanonicalProgramContext.project(read(before),before)
        val decision=HeldPathDecision("old","old-proposal",PathDecision.ADOPT,now,"source",
            AmbitionProtocols.packFingerprint(pack),"Programme confirmé.")
        val held=HeldPathCodec.capture(old,before.journal,pack,now,decision)
        val adopted=g.copy(heldPath=held)
        val baseline=facts(adopted,p)
        val changedParent=p.copy(defaultDeadline=date("2027-06-30"),defaultPriority=0.7,modified=now+1)
        val raw=heads(adopted,p).map {if(it.kind=="goal_program") it.copy(id="new-parent-head",recorded=now+1,payload=Codec.json.encodeToString(changedParent)) else it}
        val after=AmbitionAdoption.facts(pack,raw,now+2)
        val assessment=CanonicalProgramContext.assess(read(after),old,baseline.journal,after)
        val proposal=requireNotNull(assessment.proposal) {assessment.toString()}
        assertTrue(proposal.causes.any { cause ->cause.references.any {it.kind=="goal_program" && it.revision=="new-parent-head"} })
        assertEquals("30/06/2027",proposal.recomposed!!.ambitions.single().horizon!!.text)
        assertEquals("28/03/2027",HeldPathCodec.readProject(held).ambitions.single().horizon!!.text)
        assertEquals(held,read(after).view.sourceGoal.heldPath)
        assertTrue(PathRevisionAdoption.review(proposal,after.journal,now+3) is RevisionAdoption.Admissible)
        rejected {CanonicalProgramContext.project(read(baseline),after)}
    }

    @Test fun canonicalCompositeTargetEditKeepsEffectiveCalendarAndInheritedPriority() {
        val p=parent(date("2027-06-30"),1.3)
        val g=goal().copy(programId=p.id,inheritProgramDeadline=true,inheritProgramPriority=true)
        val h=heads(g,p);val f=AmbitionAdoption.facts(pack,h,now);val c=read(f)
        val selection=CompositeTargetRevision.Selection(c.view.sheet.goals.single {it.exercise=="bench"})
        val r=CompositeTargetRevision.prepareCanonical(pack,h,g.id,selection,150.0,now,zone)
        assertTrue(r.canonicalCalendar);assertEquals(LocalDate.of(2027,6,30),r.after.deadline)
        assertEquals(r.before.goals.drop(1),r.after.goals.drop(1))
        assertEquals("30/06/2027",r.project.ambitions.single().horizon!!.text)
        assertEquals(g,r.sourceGoal)
        assertEquals(r,CompositeTargetRevision.replay(r,pack,h,now+1,zone))
        val cleared=CanonicalProgramContext.ownDeadline(g,null)
        val noDate=heads(cleared,p)
        val noC=read(AmbitionAdoption.facts(pack,noDate,now))
        val noR=CompositeTargetRevision.prepareCanonical(pack,noDate,g.id,
            CompositeTargetRevision.Selection(noC.view.sheet.goals.single {it.exercise=="bench"}),150.0,now,zone)
        assertNull(noR.after.deadline);assertNull(noR.project.ambitions.single().horizon)
    }

    @Test fun newAdoptionNormalizesOnlyAnExplicitUniqueDateAndPauseDoesNotCreateAPlan() {
        val f=facts();val project=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(goal(),f))
        val adopted=AmbitionAdoption.goal(project,0,now)
        assertEquals(date("2027-03-20"),adopted.deadline)
        val unknown=project.copy(ambitions=listOf(AmbitionUnderstanding.understand("Améliorer mon grip l’an prochain")))
        assertNull(AmbitionAdoption.goal(unknown,0,now).deadline)
        val p=parent().copy(status=GoalProgramStatus.PAUSED)
        val g=goal().copy(programId=p.id,inheritProgramDeadline=true,inheritProgramPriority=true)
        val paused=facts(g,p);val c=read(paused)
        assertEquals(p.defaultDeadline,c.view.effectiveGoal.deadline)
        assertFalse(c.view.trainingEnabled)
        rejected { CanonicalProgramContext.project(c,paused) }
    }
}
