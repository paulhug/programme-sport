package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c7.PathRevisionEngine
import com.programmesport.chemin.c7.PathRevisionKind
import org.junit.Assert.*
import org.junit.Test

/** D44 supervision is a whole-ambition guard, never a substitute for D41 admission. */
class D44UltraSupervisionTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val diagonal = "Terminer la Diagonale des Fous dans deux ans"
    private val explanation = "Je peux t'accompagner : une course de cette taille demande un encadrement (entraîneur ou club de trail). Je prépare la base et les sorties longues quand tu me donnes tes semaines d'entraînement."
    private fun facts() = AmbitionAdoption.facts(pack, emptyList(), now).copy(understandingConfirmed = true)

    @Test fun categoryAndKnownRaceRecognitionImposeWholeSupervisionWithoutInventingQuantities() {
        for (phrase in listOf("Préparer un ultra", "Terminer un ultra-trail", "Terminer un ultratrail",
                diagonal, "Terminer l'UTMB")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertEquals(phrase, Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
            assertEquals(phrase, Qualification.SupervisionScope.AMBITION, spec.qualification.supervisionScope)
            assertEquals(explanation, spec.qualification.reasonFr)
            assertEquals(AmbitionMagnitudes.read(phrase), spec.magnitudes)
            assertTrue(phrase, spec.magnitudes.none { it.kind == Magnitude.Kind.DISTANCE })
            assertTrue(phrase, spec.qualification.proceeds)
        }
    }

    @Test fun distancesAlreadyRecognizedByC2KeepExactlyTheirExpressedMagnitudes() {
        for (phrase in listOf("Courir 100 km", "Terminer un trail de 80 km", "Terminer 60 km de trail")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertEquals(phrase, Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
            assertEquals(AmbitionMagnitudes.read(phrase), spec.magnitudes)
            assertTrue(phrase, spec.magnitudes.any { it.kind == Magnitude.Kind.DISTANCE })
            assertEquals(explanation, spec.qualification.reasonFr)
        }
    }

    @Test fun unchangedDemonstrationPhraseIsAccompaniedWithEveryUnknownD41ConditionStillUnknown() {
        val f = facts()
        val before = f.journal
        val spec = AmbitionUnderstanding.understand(diagonal)
        val project = CheminProjector.project(spec, f)
        val ultra = project.coverage.single { it.requirement.selection.capacityId == "energy.ultra_endurance" }
        assertEquals(PathSeal.ACCOMPANIED, project.seal)
        assertEquals(PathSeal.OUT_OF_SCOPE, ultra.seal)
        assertNull(ultra.requirement.selection.scopeId)
        assertTrue(ultra.requirement.selection.conditions.isEmpty())
        assertTrue(ultra.methodIds.isEmpty())
        assertTrue(project.sessions.isEmpty())
        assertTrue(project.reasonsFr.contains(explanation))
        assertTrue(spec.magnitudes.none { it.kind == Magnitude.Kind.DISTANCE })
        assertEquals(before, f.journal)
        assertFalse(project.writes)
        assertEquals(emptyList<String>(), PathPrescriptionCritic.violations(project, f))
        assertEquals(emptyList<PathStructureCritic.Finding>(), PathStructureCritic.check(project, f))
        assertTrue(PathStructureCritic.check(project.copy(seal = PathSeal.BUILT), f).any { it.code == "PROJECT_SEAL" })
        val forgedCoverage = project.copy(coverage = project.coverage.map {
            if (it == ultra) it.copy(seal = PathSeal.BUILT) else it
        })
        assertTrue(PathStructureCritic.check(forgedCoverage, f).any { it.code == "COVERAGE_SEAL" })
    }

    @Test fun broadTrekArchetypesAndUltraWordPrefixesDoNotInventAnUltraRace() {
        for (phrase in listOf("Faire un trek en autonomie", "Randonner avec un sac ultraléger")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertNotEquals(phrase, explanation, spec.qualification.reasonFr)
            assertNotEquals(phrase, Qualification.Disposition.ACCOMPANIED, spec.qualification.disposition)
        }
    }

    @Test fun wholeAccompanimentNeverBypassesConfirmationOrAnInventedMagnitudeRefusal() {
        val f = facts()
        val spec = AmbitionUnderstanding.understand(diagonal)
        val unconfirmed = CheminProjector.project(spec, f.copy(understandingConfirmed = false))
        assertEquals(PathSeal.OUT_OF_SCOPE, unconfirmed.seal)
        assertTrue(unconfirmed.sessions.isEmpty())
        val invented = AmbitionUnderstanding.understand("Terminer un ultra de 100 km").copy(phrase = diagonal)
        val refused = CheminProjector.project(invented, f)
        assertEquals(PathSeal.REFUSED, refused.seal)
        assertTrue(refused.sessions.isEmpty())
        assertEquals(Qualification.Disposition.REFUSE, refused.ambitions.single().qualification.disposition)
    }

    @Test fun theSameUnknownUltraDocumentRemainsStableWithoutAnyNewFact() {
        val f = facts()
        val project = CheminProjector.project(AmbitionUnderstanding.understand(diagonal), f)
        val result = PathRevisionEngine.assess(project, f.journal, f)
        assertEquals(PathSeal.ACCOMPANIED, project.seal)
        assertTrue(project.sessions.isEmpty())
        assertEquals(result.reasonsFr.toString(), PathRevisionKind.STABLE, result.kind)
        assertNull(result.proposal)
        assertTrue(result.causeKinds.isEmpty())
        assertEquals(emptyList<PathStructureCritic.Finding>(), PathStructureCritic.check(project, f))
    }
}
