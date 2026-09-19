package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantIntakeTest {
    private val now=1_800_000_000_000L

    @Test fun `independently reviewed alert is preserved without inventing pain intensity`() {
        val proposal=AssistantProposal("Douleur déclarée",listOf(AssistantIntent.PainReport("genou","unknown",null,redFlag=true)),emptyList())
        val pain=AssistantIntake.materialize(proposal,now,ZoneId.of("UTC")).single() as Pain
        assertTrue(pain.redFlag)
        assertNull(pain.intensity)
        assertThrows(IllegalArgumentException::class.java) {
            AssistantOrchestrator.decode("""{"tools":[{"name":"report_pain","arguments":{"zone":"genou","redFlag":true}}]}""")
        }
    }

    @Test fun `negated or conditional pain is not a new pain declaration`() {
        for(text in listOf("Je n’ai pas mal à l’épaule", "Plus de douleur à la hanche", "Si j’ai mal au genou", "Sans douleur au poignet")) {
            assertTrue(AssistantIntake.parse(text,now,ZoneId.of("UTC")).intents.none {it is AssistantIntent.PainReport})
        }
        val proposal=AssistantIntake.parse("Pas mal au genou mais douleur à l’épaule gauche",now,ZoneId.of("UTC"))
        assertEquals(1,proposal.intents.filterIsInstance<AssistantIntent.PainReport>().size)
    }

    @Test fun `completed activity rejects invalid effort before writing`() {
        val p=AssistantIntake.parse("J’ai couru 5 km RPE 99",now,ZoneId.of("UTC"))
        assertTrue(p.issues.any {it.contains("RPE")})
        assertThrows(IllegalArgumentException::class.java) {AssistantIntake.materialize(p,now,ZoneId.of("UTC"))}
    }

    @Test fun `invalid hour is reviewed without crashing and tomorrow keeps its date`() {
        val zone=ZoneId.of("UTC")
        assertTrue(AssistantIntake.parse("Je compte courir à 29 h",now,zone).issues.isNotEmpty())
        val today=AssistantIntake.parse("Je compte courir à 18 h",now,zone).intents.single() as AssistantIntent.PlannedActivity
        val tomorrow=AssistantIntake.parse("Je compte courir demain à 18 h",now,zone).intents.single() as AssistantIntent.PlannedActivity
        assertEquals(86400000L,tomorrow.at!!-today.at!!)
    }

    @Test fun `missing pain intensity is retained as unknown without blocking other declarations`() {
        val p=AssistantIntake.parse("Douleur à l’épaule gauche",now,ZoneId.of("UTC"))
        val pain = AssistantIntake.materialize(p,now,ZoneId.of("UTC")).single() as Pain
        assertNull(pain.intensity)
        assertTrue(p.issues.isEmpty())
    }

    @Test fun `one sentence yields separate reviewed intentions`() {
        val p=AssistantIntake.parse("Je me suis pesé, ma masse grasse est de 20 kg, j’ai une douleur à l’épaule gauche, je vais faire une petite séance de musculation et je compte courir à 18 h.",now,ZoneId.of("Europe/Paris"))
        assertEquals(4,p.intents.size)
        assertTrue(p.requiresConfirmation)
        assertTrue(p.intents.any {it is AssistantIntent.Measurement})
        assertTrue(p.intents.count {it is AssistantIntent.PlannedActivity}==2)
        assertTrue(p.issues.isEmpty())
    }

    @Test fun `planned activities remain planned and assistant provenance is explicit`() {
        val p=AssistantIntake.parse("Je compte courir à 18 h",now,ZoneId.of("UTC"))
        val activity=AssistantIntake.materialize(p,now,ZoneId.of("UTC")){"id"}.single() as Activity
        assertEquals(ActivityState.PLANNED,activity.state)
        assertEquals(Origin.ASSISTANT,activity.sources.single().origin)
    }

    @Test fun `completed run declaration is raw evidence for later reconciliation`() {
        val p=AssistantIntake.parse("Aujourd’hui j’ai fait un 5 km, RPE 9",now,ZoneId.of("UTC"))
        val raw=AssistantIntake.materialize(p,now,ZoneId.of("UTC")){"id"}.single() as RawActivityObservation
        assertEquals(5000.0,raw.activity.distanceM!!,0.0)
        assertEquals(9.0,raw.activity.rpe!!,0.0)
        assertEquals(Origin.ASSISTANT,raw.activity.sources.single().origin)
    }

    @Test fun `objective statement reuses the canonical goal parser`() {
        val p=AssistantIntake.parse("Mon objectif : 20 tractions",now,ZoneId.of("UTC"))
        val goal=AssistantIntake.materialize(p,now,ZoneId.of("UTC"),ContentPack.load()){ "goal" }.single() as Goal
        assertEquals(20.0,goal.target!!,0.0)
        assertNotNull(goal.exerciseTarget)
    }

    @Test fun `pain intensity is retained when explicitly declared`() {
        val p=AssistantIntake.parse("J’ai une douleur à l’épaule gauche, intensité 4/10",now,ZoneId.of("UTC"))
        val pain=AssistantIntake.materialize(p,now,ZoneId.of("UTC")){"pain"}.single() as Pain
        assertEquals(4,pain.intensity)
        assertTrue(p.issues.isEmpty())
    }

    @Test fun `existing goal update must resolve to one canonical goal`() {
        val goal=Goal("g","20 tractions strictes","pull","reps",20.0,"rep",1.0,null,GoalStatus.ACTIVE,now,now)
        val p=AssistantIntake.parse("Mets l’objectif 20 tractions strictes en pause",now,ZoneId.of("UTC"),listOf(goal))
        assertTrue(p.issues.isEmpty())
        val updated=AssistantIntake.materialize(p,now,ZoneId.of("UTC"),goals=listOf(goal)){"unused"}.single() as Goal
        assertEquals("g",updated.id)
        assertEquals(GoalStatus.PAUSED,updated.status)
    }
}
