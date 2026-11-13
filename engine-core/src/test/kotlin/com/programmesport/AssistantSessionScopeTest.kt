package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantSessionScopeTest {
    private val profile=AssistantTestProfile
    private val plan=profile.pack.templates.first {it.id=="foundation"}
    private val live=SessionReducer.start("live",plan,profile.NOW-60000)
    private val recap=live.copy(id="recap",finished=profile.NOW-1000,stage=Stage.COMPLETE)
    private fun world()=profile.world().let {it.copy(input=it.input.copy(sessions=listOf(live,recap),live=true))}
    @Test fun selectedRecapCannotBecomeTheOpenSessionEvenWhenThereIsOnlyOne() {
        val result=AssistantSessionScope.live("Remplace le squat par la fente",world(),AssistantContextSelection("session",recap.id))
        assertNull(result.session);assertTrue(result.unavailable!!.contains("choisie"))
    }
    @Test fun aProgrammeContextRequiresAnExplicitLiveTargetAndPreservesTheOriginalInput() {
        val world=world();val originalInput=world.input;val context=AssistantContextSelection("program","programme")
        assertNull(AssistantSessionScope.live("Remplace le squat par la fente",world,context).session)
        assertSame(live,AssistantSessionScope.live("Remplace le squat dans la séance en cours",world,context).session)
        assertSame(originalInput,world.input)
        assertEquals(listOf(live,recap),world.input.sessions)
    }
    @Test fun upcomingRequestsNeverSelectTheLiveSource() {
        for(text in listOf("Raccourcis la prochaine séance à 20 minutes","Remplace le squat pour demain","Retire un exercice de la séance suivante","Prépare une séance à venir")) {
            assertTrue(text,AssistantSessionScope.next(text))
            assertNull(text,AssistantSessionScope.live(text,world(),AssistantContextSelection("session",live.id)).session)
        }
    }
    @Test fun deletedSelectedSourceNeverFallsBackToTheOnlyOpenSession() {
        assertNull(AssistantSessionScope.live("Remplace le squat par la fente",world(),AssistantContextSelection("session","deleted")).session)
        assertSame(live,AssistantSessionScope.live("Remplace l’exercice actuel par la fente",world(),null).session)
    }
    @Test fun multipleAndAbsentLiveSourcesRequireClarification() {
        val world=world()
        assertNull(AssistantSessionScope.live("Remplace le squat",world.copy(input=world.input.copy(sessions=listOf(recap))),null).session)
        assertNull(AssistantSessionScope.live("Remplace le squat",world.copy(input=world.input.copy(sessions=listOf(live,live.copy(id="other")))),null).session)
    }
    @Test fun sourceFingerprintCoversChangedPrescriptionAndCurrentStepRatherThanOnlyIds() {
        val before=AssistantSessionScope.binding(live)
        val changed=live.copy(plan=live.plan.copy(steps=live.plan.steps.mapIndexed {index,step->if(index==0)step.copy(sets=step.sets+1)else step}))
        assertNotEquals(before,AssistantSessionScope.binding(changed))
        assertNotEquals(before,AssistantSessionScope.binding(live.copy(current="changed-current")))
        assertNotEquals(before,AssistantSessionScope.binding(recap.copy(id=live.id)))
        assertEquals(before,AssistantSessionScope.binding(live.copy()))
    }
    @Test fun theNextExerciseIsNotConfusedWithTheNextSession() {
        val text="Remplace le prochain exercice par le squat"
        assertFalse(AssistantSessionScope.next(text))
        assertSame(live,AssistantSessionScope.live(text,world(),null).session)
    }
}
