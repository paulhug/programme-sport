package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class NextSportSessionStartTest {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private val source=Session("synthetic-recap",Plan("synthetic-done","Force","strength",emptyList()),
        now-3_600_000L,null,stage=Stage.COMPLETE,finished=now-1_800_000L)
    private val input=Input(emptyList(),emptyList(),emptyList(),emptyList(),Settings(),sessions=listOf(source))
    private val heads=setOf("synthetic-session-revision","synthetic-activity-revision")
    private fun request(minutes:Int):NextSportSessionStart.Request {
        val plan=NextSportSessionStart.identify(NextSportSession.propose(pack,input,now,minutes).plan!!,
            NextSportSession.kindOf(source),minutes,now)
        return NextSportSessionStart.Request(source,minutes,plan,heads)
    }
    private fun approve(request:NextSportSessionStart.Request,input:Input=this.input,source:Session?=this.source,
        heads:Set<String> = this.heads,shown:Plan=request.shown)=
        NextSportSessionStart.approve(pack,input,emptyList(),source,heads,shown,request,now+500)

    @Test fun allThreeBudgetsReplayExactlyWithoutAPlanningSlotOrWeeklyAvailability() {
        val before=input.copy()
        for(minutes in NextSportSession.STANDARD_MINUTES) {
            val request=request(minutes)
            assertEquals(request.shown,approve(request))
        }
        assertNull(input.settings.weeklyMinutes)
        assertEquals(before,input)
    }
    @Test fun anotherPrescriptionOrAnyChangedCanonicalRevisionIsRefused() {
        val r=request(45)
        assertNull(approve(r,heads=heads+"synthetic-new-pain-head"))
        assertNull(approve(r,heads=heads-"synthetic-session-revision"))
        val changed=r.shown.copy(steps=r.shown.steps.mapIndexed {i,s->if(i==0)s.copy(sets=s.sets+1)else s})
        assertNull(approve(r,shown=changed))
        assertNull(approve(r.copy(shown=changed)))
        assertNull(approve(r.copy(requestedMinutes=10)))
    }
    @Test fun sourceMustRemainTheSameClosedCanonicalSession() {
        val r=request(45)
        assertNull(approve(r,source=null))
        assertNull(approve(r,source=source.copy(finished=null)))
        assertNull(approve(r,source=source.copy(stage=Stage.ABORTED)))
        assertNull(approve(r.copy(source=source.copy(finished=now+10_000)),source=source.copy(finished=now+10_000)))
    }
    @Test fun currentRestLiveSessionAndPainGuardsCannotBeBypassedByAValidOldPreview() {
        val r=request(45)
        assertNull(approve(r,input=input.copy(declined=true)))
        assertNull(approve(r,input=input.copy(live=true)))
        val pain=Pain("synthetic-pain","genou","gauche",5,now,"effort",setOf("no_impact"),redFlag=true)
        assertNull(approve(r,input=input.copy(pain=listOf(pain))))
    }

    @Test fun anExplicitEngineSupportedBudgetAndFocusAreReplayedWithoutChangingTheSource() {
        val facts=input.copy(equipment=pack.equipment.map {it.copy(confirmed=true)})
        val proposed=NextSportSession.propose(pack,facts,now,75,focus=SessionFocus.PUSH)
        assertTrue(proposed.blockers.toString(),proposed.accepted)
        val shown=NextSportSessionStart.identify(proposed.plan!!,SessionKind.STRENGTH,75,now)
        val target=shown.steps.first {it.block==Block.MAIN && it.prepares==null}.exercise
        val request=NextSportSessionStart.Request(source,75,shown,heads,SessionFocus.PUSH,target)
        assertEquals(shown,approve(request,input=facts))
        val next=SessionReducer.start("synthetic-next",requireNotNull(approve(request,input=facts)),now+1_000)
        assertTrue(next.actual.isEmpty())
        assertNull(next.finished)
        assertEquals(source,request.source)
        assertEquals(listOf(source),facts.sessions)
        assertNull(approve(request.copy(focus=SessionFocus.LOWER_BODY),input=facts))
    }

    @Test fun anExerciseOutsideRealWorkCannotBeClaimedAsTheRequestedFocus() {
        val facts=input.copy(equipment=pack.equipment.map {it.copy(confirmed=true)})
        val proposed=NextSportSession.propose(pack,facts,now,45,focus=SessionFocus.PUSH)
        assertTrue(proposed.blockers.toString(),proposed.accepted)
        val shown=NextSportSessionStart.identify(proposed.plan!!,SessionKind.STRENGTH,45,now)
        val notWorking=pack.exercises.first {exercise -> !NextSportSessionStart.containsRequestedWork(shown,exercise.id)}.id
        val request=NextSportSessionStart.Request(source,45,shown,heads,SessionFocus.PUSH,notWorking)
        assertNull(approve(request,input=facts))
        val warmOnly=shown.steps.first {it.block==Block.WARMUP && !NextSportSessionStart.containsRequestedWork(shown,it.exercise)}.exercise
        assertNull(approve(request.copy(requiredExercise=warmOnly),input=facts))
        assertNull(approve(request.copy(requiredExercise="synthetic-absent-exercise"),input=facts))
        assertFalse(NextSportSessionStart.validMinutes(9))
        assertTrue(NextSportSessionStart.validMinutes(75))
        assertFalse(NextSportSessionStart.validMinutes(181))
    }
}
