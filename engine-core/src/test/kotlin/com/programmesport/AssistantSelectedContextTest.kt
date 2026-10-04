package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantSelectedContextTest {
    @Test fun noSelectionLeavesGeneralConversationUntouched() {
        val world=AssistantTestProfile.world()
        val plan=AssistantTurnPlanner.plan("Pourquoi le ciel est-il bleu ?",world)
        assertSame(plan,AssistantSelectedContext.attach(plan,null,world))
        assertTrue(plan.proposal.intents.isEmpty())
    }
    @Test fun chosenGoalIsResolvedFromTheCurrentJournalAndHasANavigableCitation() {
        val world=AssistantTestProfile.world();val goal=world.goals.first()
        val selection=AssistantContextSelection("goal",goal.id)
        val base=AssistantTurnPlanner.plan("Peux-tu m’expliquer ce contexte ?",world)
        val plan=AssistantSelectedContext.attach(base,selection,world)
        assertTrue(plan.facts.any { goal.name in it })
        assertTrue(plan.actions.any { it.kind==AssistantActions.OPEN_GOAL && it.target==goal.id })
        assertTrue(plan.proposal.intents.isEmpty())
        val gone=AssistantSelectedContext.resolve(selection,world.copy(goals=emptyList()))
        assertTrue(gone.facts.single().contains("ne figure plus"));assertTrue(gone.actions.isEmpty())
    }
    @Test fun chosenPeriodCountsOnlyCompletedActivitiesAndKeepsMissingDurationsUnknown() {
        val original=AssistantTestProfile.world()
        val a=original.activities.first().copy(id="a",at=1000L,duration=600,state=ActivityState.COMPLETED)
        val b=a.copy(id="b",duration=null)
        val planned=a.copy(id="planned",state=ActivityState.PLANNED,duration=9000)
        val outside=a.copy(id="old",at=1L,duration=9999)
        val evidence=AssistantSelectedContext.resolve(AssistantContextSelection("period",from=500,until=1500),original.copy(activities=listOf(a,b,planned,outside)))
        assertTrue(evidence.facts.any { "2 activités réalisées ; 1 activités" in it })
        assertTrue(evidence.facts.any { "10 min sur 1 activités" in it })
        assertTrue(evidence.facts.none { "9000" in it || "9999" in it })
    }
    @Test fun attachmentSurvivesTurnEncodingAndLegacyTurnsStillDecode() {
        val turn=AssistantTurn("id","thread",1,"Question","Réponse","fixture",selectedContext=AssistantContextSelection("goal","goal-id"))
        assertEquals(turn,Codec.json.decodeFromString<AssistantTurn>(Codec.json.encodeToString(AssistantTurn.serializer(),turn)))
        assertNull(Codec.json.decodeFromString<AssistantTurn>("""{"id":"a","conversation":"b","at":1,"userText":"Bonjour","answer":"Salut","model":"fixture"}""").selectedContext)
    }
}
