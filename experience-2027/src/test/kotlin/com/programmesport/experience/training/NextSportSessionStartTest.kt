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
}
