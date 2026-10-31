package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.ActivityState
import com.programmesport.SessionReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L3 — une étape « remise à plus tard » (le matériel est occupé) n'est pas une étape abandonnée :
 * elle a été reportée par la personne, pas écartée. La séance doit donc pouvoir se clore
 * normalement, comme quand une étape a été volontairement passée, et le bilan doit garder la
 * distinction entre « sauté », « remis à plus tard » et « interrompu ».
 */
class SessionFinishChoiceTest {
    /** Fait toutes les étapes de la séance, sauf la dernière, remise à plus tard. */
    private fun sessionWithOneDeferredStep(): TrainingDemo.Driver {
        val d = TrainingDemo.Driver(TrainingDemo.upper)
        while (true) {
            when (val focus = d.scene().focus) {
                is Focus.Work -> if (focus.step.id == "cd") {
                    d.act(ActionKind.OCCUPIED)
                    return d
                } else {
                    d.validate()
                    if (d.scene().focus is Focus.Rest) d.act(ActionKind.READY)
                }
                is Focus.Rest, is Focus.Transition -> d.act(ActionKind.READY)
                else -> return d
            }
        }
    }

    @Test fun aDeferredStepDoesNotForceTheSessionToBeAborted() {
        val d = sessionWithOneDeferredStep()
        val scene = d.scene()
        assertTrue("la séance est arrivée à son terme", scene.focus is Focus.AllDone)
        assertEquals("l'étape reportée reste à reprendre", listOf("cd"), scene.actions.returnTo)
        // L'étape reportée n'a pas été faite, mais elle n'a pas été abandonnée non plus : elle ne
        // doit pas empêcher la fin normale de la séance.
        assertEquals("la séance peut se terminer normalement", ActionKind.FINISH, scene.actions.finish.kind)
    }

    @Test fun aSessionClosedWithADeferredStepIsASessionThatHappened() {
        val d = sessionWithOneDeferredStep()
        // La personne ferme la séance comme l'application le lui propose.
        val closed = d.act(d.scene().actions.finish.kind)
        val activity = SessionReducer.activity(closed, TrainingDemo.zone.id)
        assertEquals("la séance est enregistrée comme réalisée", ActivityState.COMPLETED, activity.state)
        assertTrue("les séries faites sont conservées", activity.sets.isNotEmpty())
    }
}
