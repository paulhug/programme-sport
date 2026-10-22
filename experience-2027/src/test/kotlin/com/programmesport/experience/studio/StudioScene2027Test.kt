package com.programmesport.experience.studio

import com.programmesport.Block
import com.programmesport.CombatTraining
import com.programmesport.Step
import com.programmesport.WorkoutBlock
import com.programmesport.WorkoutBlockMode
import com.programmesport.WorkoutDraft
import com.programmesport.WorkoutGuidedPart
import com.programmesport.WorkoutGuidedSport
import com.programmesport.WorkoutStudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le résumé de l'atelier ne compte que ce qui est saisi ; les confirmations suivent le contenu réel. */
class StudioScene2027Test {
    private fun step(id: String, ex: String = "squat", sets: Int = 3) = Step(id, ex, Block.MAIN, sets, reps = 8, rest = 60, instruction = "", purpose = "")
    private val run = WorkoutGuidedPart("r", WorkoutGuidedSport.RUN, 20)
    private val pool = WorkoutGuidedPart("p", WorkoutGuidedSport.SWIM, 30, swimFocus = "BREATHING", poolLengthM = 25.0)

    @Test fun anEmptyDraftSaysSoAndWaitsForAFirstElement() {
        val s = StudioScene2027.summary(WorkoutDraft(name = "  "))
        assertTrue(s.empty); assertEquals(StudioScene2027.UNNAMED_FR, s.titleFr); assertTrue(s.linesFr.isEmpty())
        assertEquals("Ajoutez un mouvement ou une phase guidée pour vérifier la séance.", StudioScene2027.waitingFr(WorkoutDraft()) { null })
    }

    @Test fun countsComeFromTheDraftOnlyAndGuidedAnchorsAreNotMovements() {
        val d = WorkoutDraft(name = "Jeudi", steps = listOf(WorkoutStudio.anchor(run), step("a"), step("b", "pushup", 2)),
            guided = listOf(run), blocks = listOf(WorkoutBlock("x", "AB", listOf("a", "b"), WorkoutBlockMode.SUPERSET)))
        val s = StudioScene2027.summary(d)
        assertEquals(listOf("2 mouvements · 5 séries", "1 phase guidée · 20 min demandées", "1 superset"), s.linesFr)
        assertEquals(listOf("Course", "Renforcement"), s.disciplinesFr)
        assertNull(StudioScene2027.waitingFr(d) { null })
    }

    @Test fun anOpenEditBlocksVerificationAndNamesTheMovement() {
        val d = WorkoutDraft(steps = listOf(step("a")), editing = "a")
        assertEquals("Terminez la modification de « Squat » : enregistrez-la ou annulez-la.", StudioScene2027.waitingFr(d) { if (it == "squat") "Squat" else null })
        assertEquals("Terminez la modification de la phase guidée : enregistrez-la ou annulez-la.",
            StudioScene2027.waitingFr(WorkoutDraft(steps = listOf(WorkoutStudio.anchor(run)), guided = listOf(run), guidedEditing = "r")) { null })
    }

    @Test fun confirmationsFollowTheRealContentWithTheExistingWords() {
        val d = WorkoutDraft(steps = listOf(WorkoutStudio.anchor(pool), step("c", CombatTraining.EXERCISE)), guided = listOf(pool))
        assertEquals(listOf(StudioConfirmation2027.SUPERVISED_POOL, StudioConfirmation2027.AUTONOMOUS_SWIMMER, StudioConfirmation2027.NON_CONTACT),
            StudioScene2027.confirmations(d))
        assertEquals("Je nage aujourd’hui dans une piscine surveillée", StudioConfirmation2027.SUPERVISED_POOL.labelFr)
        val endurance = pool.copy(swimFocus = "ENDURANCE")
        assertEquals(listOf(StudioConfirmation2027.SUPERVISED_POOL),
            StudioScene2027.confirmations(WorkoutDraft(steps = listOf(WorkoutStudio.anchor(endurance)), guided = listOf(endurance))))
        assertTrue(StudioScene2027.confirmations(WorkoutDraft(steps = listOf(step("a")))).isEmpty())
    }
}
