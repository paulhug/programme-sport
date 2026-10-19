package com.programmesport

import com.programmesport.SportReasons.Code
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CW-ENGINES-002 — reproduction minimale d'un défaut de sécurité démontré :
 * avec une douleur « zone » active au genou, le moteur hybride écartait les stations
 * concernées mais prescrivait quand même les segments de course, l'échauffement couru
 * et le retour au calme couru (zones course : hanche, genou, cheville), alors que le
 * moteur course refuse la course pour la même douleur (« Restriction active : Genou »).
 * Même règle (Engine.stepSafetyErrors), appliquée aux étapes non-stations.
 */
class CwEngines002HybridPainSafetyTest {
    private val S = CwEngines002Scenarios
    private val pack = S.pack
    private val knee = S.pain("pk", "genou")

    @Test fun HybridSessionIsRefusedWhenAnActiveZonePainCoversTheRunSegments() {
        val x = HyroxPrograms.explain(pack, S.input(S.history, goals = listOf(S.hybridGoal), pain = listOf(knee)), S.NOW)
        assertNull("aucune course prescrite dans une zone restreinte", x.report.plan)
        val expected = "Restriction active : ${BodyLocation.zones.getValue("genou")}"
        assertEquals(listOf(Code.PLAN_INVALID), x.refusals.map { it.code }.distinct())
        assertEquals(expected, x.refusals.single().facts.detail)
        assertEquals("Séance hybride invalide : $expected", x.refusals.single().legacyText)
        assertEquals(x.refusals.map { it.legacyText }, x.report.blockers)
        // Les notes déjà dites (stations écartées pour la même douleur) restent visibles.
        assertTrue(x.notices.any { it.code == Code.STATION_EXCLUDED })
        // Cohérence : le moteur course refuse la course pour la même douleur.
        val run = RunSessionsOnDemand.explain(pack, S.input(S.history, pain = listOf(knee)), listOf(S.leger()), S.NOW, RunSessionsOnDemand.Kind.EASY, 45)
        assertNull(run.report.plan)
        assertTrue(run.refusals.any { it.facts.detail == expected || it.legacyText.contains(expected) })
        // Coach.build passe par HyroxPrograms.build : même refus.
        assertNull(HyroxPrograms.build(pack, S.input(S.history, goals = listOf(S.hybridGoal), pain = listOf(knee)), S.NOW).plan)
    }

    @Test fun CounterProofPainOutsideRunZonesKeepsTheHybridSessionAndItsRuns() {
        // Épaule : la course reste prescrite ; les stations concernées sont écartées et
        // l'étape d'échauffement touchée (wall_slide : épaule, dos) est retirée, comme dans
        // la séance à la demande — elle n'est plus prescrite dans la zone restreinte.
        val shoulder = S.pain("ps", "epaule")
        val x = HyroxPrograms.explain(pack, S.input(S.history, goals = listOf(S.hybridGoal), pain = listOf(shoulder)), S.NOW)
        val plan = assertNotNullPlan(x.report.plan)
        assertTrue(plan.steps.any { it.exercise == "run" })
        assertTrue(x.refusals.isEmpty())
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(S.NOW), java.time.ZoneOffset.UTC))
        val input = S.input(S.history, goals = listOf(S.hybridGoal), pain = listOf(shoulder))
        assertTrue("aucune étape prescrite ne viole la règle de restriction", plan.steps.all { engine.stepSafetyErrors(it, input, false).isEmpty() })
        val removed = x.notices.filter { it.code == Code.PAIN_STEP_REMOVED }
        assertEquals(listOf("wall_slide"), removed.map { it.facts.exerciseId })
        assertEquals(listOf("ps"), removed.single().facts.painIds)
        assertEquals(listOf("epaule"), removed.single().facts.bodyZones)
        assertEquals(Block.WARMUP, removed.single().facts.block)
        assertTrue(removed.single().legacyText in x.report.notes)
        assertTrue(removed.single().legacyText in plan.reasons)
        assertFalse(plan.steps.any { it.id == removed.single().facts.stepId })
        // Les intentions ne décrivent que des étapes réellement prescrites.
        assertEquals(plan.steps.map { it.id }.toSet(), x.intents.keys)
        // Sans douleur : séance inchangée, course incluse.
        val none = assertNotNullPlan(HyroxPrograms.explain(pack, S.input(S.history, goals = listOf(S.hybridGoal)), S.NOW).report.plan)
        assertTrue(none.steps.count { it.exercise == "run" } >= 2)
    }

    private fun assertNotNullPlan(p: Plan?): Plan { assertNotNull(p); return p!! }
}
