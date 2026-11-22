package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.actions.*
import org.junit.Assert.*
import org.junit.Test

class AmbitionReadablePresentationTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private fun project(): PathProject {
        val spec = AmbitionUnderstanding.understand("Courir un marathon en 3 h 15")
        return CheminProjector.project(spec, PathFacts(pack,
            SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
                Settings(timeZoneId = "UTC"))), at, "synthetic-readable-reference", true))
    }

    @Test fun realAtelierExplainsItsLimitsWithoutShowingPlannerOrRequirementCodes() {
        val original = project()
        assertTrue(original.limitsFr.any { "SportPlanner" in it })
        val diagnostic = "a0/energy.aerobic_base[modality=run] : d35-c5-v1, sans mesure comparable."
        val source = original.copy(unknownsFr = original.unknownsFr + diagnostic)
        val scene = AmbitionScenes.atelier(source.ambitions.single(), source, AtelierStep.PATH, true)
        assertEquals(CoverageSeal.BUILT, scene.path.seal)
        assertTrue("Le sceau décrit ce que le chemin sait préparer, pas ton niveau actuel." in scene.path.limitsFr)
        val visible = (scene.path.limitsFr + scene.path.unknownsFr + scene.path.notPreparedFr +
            scene.path.coverage.flatMap { it.reasonsFr } + scene.demands.rows.map { it.demandFr }).joinToString("\n")
        for (code in listOf("SportPlanner", "a0/energy.aerobic_base", "d35-c5-v1", "run_21k", "run_42k"))
            assertFalse(code + " shown in " + visible, code in visible)
        assertTrue(visible, "Endurance aérobie (course)" in visible)
        assertTrue(visible, "sans mesure comparable" in visible)
        assertTrue(visible, "21 000 et 42 000 m" in visible)
        assertEquals(diagnostic, source.unknownsFr.last())
        assertEquals(source.sessions, scene.path.sessions.map { it.candidate })
        assertEquals(source.requirements.map { it.id }, scene.demands.rows.map { it.id })
    }

    @Test fun adoptedReceiptAndItsP4PreviewAreReadableWhileTheCanonicalSourceStaysExact() {
        val project = project()
        val goal = AmbitionAdoption.goal(project, 0, at)
        val raw = requireNotNull(goal.notes)
        assertTrue(raw, "Révision de lecture : synthetic-readable-reference" in raw)
        val page = AmbitionPageScenes.read(goal, project.canonicalRevision, at,
            AmbitionPageProjection(goal, project))
        val displayed = requireNotNull(page.savedNotesFr)
        assertEquals("Reçu de l'adoption", page.notesLabelFr)
        assertFalse(displayed, "OUT_OF_SCOPE" in displayed || "BUILT" in displayed || "energy.aerobic_base" in displayed)
        assertFalse(displayed, "synthetic-readable-reference" in displayed)
        assertTrue(displayed, goal.name in displayed)
        assertEquals(raw, page.goal.notes)
        val preview = ActionView(ActionPhase.PREPARED, "Adopter cette ambition", goal.name,
            listOf(ActionChange("Notes du chemin", "non enregistrées", raw)), null, "Lu dans le journal")
        val projected = AmbitionDisplayText.action(preview)
        assertEquals(displayed, projected.changes.single().afterFr)
        assertEquals(raw, preview.changes.single().afterFr)
        assertEquals(preview.objectFr, projected.objectFr)
        assertEquals(preview.phase, projected.phase)
    }

    @Test fun ownerWordsAndQuotedWordsAreNeverTreatedAsGeneratedDiagnostics() {
        val personal = "Mes notes : BUILT signifie quelque chose pour moi, a0/energy.aerobic_base aussi."
        assertEquals(personal, AmbitionDisplayText.adoptionReceipt(personal))
        val quoted = "Capacité reconnue dans « comprendre C2 avec SportPlanner » : energy.aerobic_base[modality=run]."
        val display = AmbitionDisplayText.text(quoted)
        assertTrue(display, "« comprendre C2 avec SportPlanner »" in display)
        assertTrue(display, "Endurance aérobie (course)" in display)
    }
}
