package com.programmesport.experience.self

import com.programmesport.experience.copilot.SelfNode
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SelfKnowledgeTest {
    // Fixture SYNTHÉTIQUE : ces éléments ne décrivent aucune personne ni donnée réelle.
    private val syntheticBeliefs = listOf(
        SelfBeliefFinding(
            id = "synthetic-frequency",
            statementFr = "Tu as enregistré des séances plusieurs semaines de suite.",
            nature = SelfKnowledgeNature.INFERRED,
            confidence = SelfKnowledgeConfidence.CONDITIONAL_TREND,
            evidence = listOf(
                SelfBeliefEvidence("Séance enregistrée", SelfNode.Activity("synthetic-activity")),
                SelfBeliefEvidence("Séance enregistrée", SelfNode.Session("synthetic-session")),
            ),
            reviewedOn = LocalDate.of(2026, 10, 20),
        ),
    )

    @Test
    fun projectsOnlyBeliefsWithEvidenceAndKeepsTheirNatureConfidenceAndReviewDate() {
        val presentation = SelfKnowledge.present(syntheticBeliefs, emptyList(), "Aucune croyance suffisamment étayée.")

        assertEquals(1, presentation.beliefs.size)
        val line = presentation.beliefs.single()
        assertEquals("Tu as enregistré des séances plusieurs semaines de suite.", line.statementFr)
        assertEquals(SelfKnowledgeNature.INFERRED, line.nature)
        assertEquals("tendance à confirmer", line.confidence.labelFr)
        assertEquals(LocalDate.of(2026, 10, 20), line.reviewedOn)
        assertEquals(listOf(SelfNode.Activity("synthetic-activity"), SelfNode.Session("synthetic-session")), line.evidence.map { it.node })
        assertNull(presentation.emptyReasonFr)
        assertFalse(line.confidence.labelFr.any(Char::isDigit))
    }

    @Test
    fun unsupportedBeliefIsNotShownAndReasonIsPreserved() {
        val unsupported = syntheticBeliefs.single().copy(id = "unsupported", evidence = emptyList())
        val presentation = SelfKnowledge.present(listOf(unsupported), emptyList(), "Il manque des preuves pour l'instant.")

        assertTrue(presentation.beliefs.isEmpty())
        assertEquals("Il manque des preuves pour l'instant.", presentation.emptyReasonFr)
    }

    @Test
    fun healthEvidenceRequiresTheExistingAccessGrant() {
        val healthBelief = syntheticBeliefs.single().copy(
            id = "synthetic-health",
            evidence = listOf(SelfBeliefEvidence("Mesure de santé synthétique", SelfNode.HealthMetric("resting_hr", "Fréquence au repos"))),
        )

        assertTrue(SelfKnowledge.present(listOf(healthBelief), emptyList(), "Accès santé absent.").beliefs.isEmpty())
        assertEquals(
            healthBelief.statementFr,
            SelfKnowledge.present(listOf(healthBelief), emptyList(), "Accès santé absent.", assistantHealthAccess = true).beliefs.single().statementFr,
        )
    }

    @Test
    fun listsUnexecutedProposalsWithTheirStatesAndOmitsExecutedOnes() {
        val proposals = listOf(
            SelfProposalFinding("p", "Proposition en attente", SelfProposalStatus.PROPOSED, executed = false),
            SelfProposalFinding("r", "Proposition refusée", SelfProposalStatus.REFUSED, executed = false),
            SelfProposalFinding("v", "Proposition validée", SelfProposalStatus.VALIDATED, executed = false),
            SelfProposalFinding("done", "Action exécutée", SelfProposalStatus.VALIDATED, executed = true),
        )

        val presentation = SelfKnowledge.present(emptyList(), proposals, "Rien n'est encore appris.")

        assertEquals(listOf("p", "r", "v"), presentation.proposals.map { it.id })
        assertEquals(listOf("Proposée", "Refusée", "Validée"), presentation.proposals.map { it.status.labelFr })
        assertEquals("Rien n'est encore appris.", presentation.emptyReasonFr)
    }
}
