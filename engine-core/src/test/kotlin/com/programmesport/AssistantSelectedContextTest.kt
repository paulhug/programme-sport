package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantSelectedContextTest {
    @Test fun healthMetricUsesDeviceCivilDayWhileSportKeepsConfiguredZoneAndSelectedInstantsStayExact() {
        val previous=java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"))
            val start=java.time.Instant.parse("2026-03-08T05:00:00Z").toEpochMilli()
            val end=java.time.Instant.parse("2026-03-09T04:00:00Z").toEpochMilli()
            val metric=AssistantHealthMetricContext("weight","[\"health_connect\",\"synthetic\",null,null,null]","kg",start,end)
            val original=AssistantTestProfile.world()
            val settings=original.settings.copy(timeZoneId="Europe/Paris")
            val activity=original.activities.first().copy(at=java.time.Instant.parse("2026-03-08T01:30:00Z").toEpochMilli())
            val world=original.copy(zone=java.time.ZoneId.of("Europe/Paris"),settings=settings,
                input=original.input.copy(settings=settings),activities=listOf(activity))
            val selection=AssistantContextSelection("health_metric",healthMetric=metric)
            val health=AssistantSelectedContext.resolve(selection,world)
            assertEquals("Poids · 2026-03-08 → 2026-03-08",health.label)
            assertTrue(health.facts.any {"2026-03-08T05:00:00Z → 2026-03-09T04:00:00Z" in it})
            assertEquals(start,selection.healthMetric!!.from);assertEquals(end,selection.healthMetric!!.until)
            val sport=AssistantSelectedContext.resolve(AssistantContextSelection("activity",activity.id),world)
            assertTrue(sport.label,sport.label.contains("2026-03-08"))
            assertFalse(sport.label.contains("2026-03-07"))
        } finally {java.util.TimeZone.setDefault(previous)}
    }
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
    @Test fun explicitWeekReviewKeepsItsReportAndAddsPeriodEvidenceInsteadOfReplacingTheAnswer() {
        val world=AssistantTestProfile.world()
        val base=AssistantTurnPlanner.plan("Fais la revue de ma semaine",world)
        val report=(base.capability!!.value as CapabilityValue.WeekReview).report
        val context=AssistantContextSelection("period",from=report.facts.periodFrom,until=report.facts.periodUntil-1)
        val attached=AssistantSelectedContext.attach(base,context,world)
        assertEquals(base.fallback,attached.fallback)
        assertEquals(base.capability,attached.capability)
        assertTrue(attached.facts.containsAll(base.facts))
        assertTrue(attached.facts.any {it.startsWith("Contexte explicitement choisi")})
        assertTrue(attached.proposal.intents.isEmpty())
    }
    @Test fun weeklyPeriodUsesTheReportsCivilZoneAcrossDstInsteadOfTheConversationZone() {
        val original=AssistantTestProfile.world()
        for(zone in listOf("Europe/Paris",null)) {
            val settings=original.input.settings.copy(timeZoneId=zone)
            val world=original.copy(input=original.input.copy(settings=settings),settings=settings,
                zone=java.time.ZoneOffset.UTC,now=java.time.Instant.parse("2026-10-28T11:00:00Z").toEpochMilli())
            val report=WeekActions.review(world)
            val context=AssistantContextSelection("period",from=report.facts.periodFrom,until=report.facts.periodUntil-1)
            val evidence=AssistantSelectedContext.resolve(context,world)
            assertEquals("2026-10-19 → 2026-10-25",evidence.label)
            assertTrue(evidence.facts.first().contains("du 2026-10-19 au 2026-10-25 inclus"))
        }
    }
    @Test fun attachmentSurvivesTurnEncodingAndLegacyTurnsStillDecode() {
        val turn=AssistantTurn("id","thread",1,"Question","Réponse","fixture",selectedContext=AssistantContextSelection("goal","goal-id"))
        assertEquals(turn,Codec.json.decodeFromString<AssistantTurn>(Codec.json.encodeToString(AssistantTurn.serializer(),turn)))
        assertNull(Codec.json.decodeFromString<AssistantTurn>("""{"id":"a","conversation":"b","at":1,"userText":"Bonjour","answer":"Salut","model":"fixture"}""").selectedContext)
    }
}
