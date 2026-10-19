package com.programmesport

import com.programmesport.SportReasons.Code
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CW-ENGINES-002 — reproduction minimale d'un défaut de cohérence démontré : une demande
 * « sans matériel » avec des tractions dans l'historique était REFUSÉE (BODYWEIGHT_ONLY_CONFLICT
 * sur scap_pull) alors qu'une séance au poids du corps est faisable. Les tractions (barre) étaient
 * bien retirées, mais leur échauffement scap_pull (barre) restait, seul le bloc MAIN étant filtré.
 */
class CwEngines002BodyweightOnlyWarmupTest {
    private val S = CwEngines002Scenarios
    private val pack = S.pack
    private val request = SessionOnDemandRequest(kind = SessionKind.STRENGTH, minutes = 45, bodyweightOnly = true, at = S.NOW)
    private val input = S.input(listOf(S.strength("pl", "pullup", 2, 5), S.strength("pu", "pushup", 2, 8)))

    @Test fun BodyweightOnlyRequestRemovesEquipmentWarmupInsteadOfRefusingTheSession() {
        val x = SessionOnDemand.proposeExplained(pack, input, S.NOW, request, emptyList())
        assertFalse(x.refusals.any { it.code == Code.BODYWEIGHT_ONLY_CONFLICT })
        val plan = x.proposal.plan?.plan
        assertNotNull("séance au poids du corps faisable : proposée", plan)
        assertTrue(plan!!.steps.all { s -> s.load.kind == LoadKind.BODYWEIGHT && pack.exercises.first { it.id == s.exercise }.equipment.isEmpty() })
        val removed = x.notices.filter { it.code == Code.BODYWEIGHT_ONLY_STEP_REMOVED }
        assertEquals(setOf("pullup", "scap_pull"), removed.map { it.facts.exerciseId }.toSet())
        removed.forEach { r ->
            assertEquals(listOf("pullbar"), r.facts.equipmentIds)
            assertNotNull(r.facts.stepId)
            assertEquals("${r.facts.exerciseId} : demande sans matériel du jour. Exercice retiré ; aucune variante inventée.", r.legacyText)
            assertTrue(r.legacyText in x.proposal.notices)
        }
        assertEquals(Block.WARMUP, removed.single { it.facts.exerciseId == "scap_pull" }.facts.block)
    }

    @Test fun CounterProofWithoutBodyweightOnlyTheWarmupStaysWithItsPullups() {
        val x = SessionOnDemand.proposeExplained(pack, input, S.NOW, request.copy(bodyweightOnly = false), emptyList())
        val steps = x.proposal.plan?.plan?.steps.orEmpty().map { it.exercise }
        assertTrue("pullup" in steps && "scap_pull" in steps)
        assertFalse(x.notices.any { it.code == Code.BODYWEIGHT_ONLY_STEP_REMOVED })
    }
}
