package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.copilot.Tomorrow
import com.programmesport.experience.timeline.TimelineRef
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class FutureAdoptionBindingTest {
    @Test fun tomorrowReadsAdoptedTargetsAndNeverStartsAnUnadoptedProposal() {
        val pack=ContentPack.load()
        val now=Instant.parse("2026-10-28T18:00:00Z").toEpochMilli()
        val step=Step("SYNTHETIC-step","pushup",Block.MAIN,2,reps=8,rest=60,instruction="SYNTHETIC",purpose="fixture")
        val planned=Activity("SYNTHETIC-adopted","strength",now+86_400_000,"Europe/Paris",duration=1800,
            sources=listOf(Source(Origin.MANUAL,"SYNTHETIC adoption",at=now,recordId="planner:fixture")),targets=listOf(step),state=ActivityState.PLANNED)
        val proposed=planned.copy(id="SYNTHETIC-unadopted",at=planned.at+60_000,state=ActivityState.PROPOSED)
        val entries=listOf(planned,proposed).map { Entry("event-${it.id}",it.id,"activity",it.at,now,"Europe/Paris",Codec.json.encodeToString(it)) }
        val sport=SportJournalSnapshot.fromCurrent(pack,entries)
        val (future,plans)=plannedFuture(pack,sport,emptyList(),now,"Europe/Paris")
        assertTrue(future.any {it.ref==TimelineRef.ActivityRef(planned.id)})
        assertEquals(planned.targets,plans[planned.id]!!.steps)
        assertFalse(plans.containsKey(proposed.id))
        val world=SelfWorld(emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),pack=pack,
            future=future,now=now,zone=ZoneId.of("Europe/Paris"),plans=plans)
        val preview=requireNotNull(Tomorrow.preview(world))
        assertEquals(listOf("pushup"),preview.loads.map {it.exerciseId})
        assertEquals(listOf("PLANNED_TARGET"),preview.loads.map {it.origin})
        assertEquals(step.load,planned.targets.single().load)
        assertEquals(entries,sport.entries)
        val live=SessionReducer.start(planned.id,plans.getValue(planned.id),now)
        val (whileActive,_)=plannedFuture(pack,sport,listOf(live),now,"Europe/Paris")
        assertFalse(whileActive.any {it.ref==TimelineRef.ActivityRef(planned.id)})
        val direct=com.programmesport.experience.timeline.LifeTimeline.events(
            com.programmesport.experience.timeline.TimelineInput(listOf(planned),live=planned.id to now,nowAt=now,zone=ZoneId.of("Europe/Paris")))
        assertFalse(direct.any {it.ref==TimelineRef.ActivityRef(planned.id) && !it.nature.isFact})
    }
}
