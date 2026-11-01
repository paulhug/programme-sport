package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Plan
import com.programmesport.SessionReducer
import com.programmesport.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L3 — la fin d'une séance, à l'instant où elle se décide.
 *
 * Deux frontières, deux réponses :
 *  - une étape « remise à plus tard » (le matériel est occupé) n'a pas été faite, mais elle n'a
 *    pas été écartée par la personne : elle a été reportée. Elle ne compte donc pas parmi les
 *    étapes qui restent à faire, et la séance peut se clore normalement — l'étape reportée reste
 *    « non faite » au bilan ;
 *  - à l'inverse, une séance où aucune série n'a été validée n'est pas une séance réalisée : elle
 *    reste une ligne d'historique sans rien de compté, même si toutes ses étapes ont été écartées.
 */
class SessionFinishChoiceTest {
    /** Deux étapes sans dépendance : chacune peut être écartée, l'une après l'autre. */
    private val twoSteps = Plan("demo-empty", "Deux étapes (démonstration)", "strength", listOf(
        Step("e1", "bench", Block.MAIN, 2, 8, load = Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0), rest = 60,
            instruction = "Démonstration", purpose = "Démonstration"),
        Step("e2", "breathing", Block.COOLDOWN, 1, seconds = 60, rest = 0,
            instruction = "Démonstration", purpose = "Démonstration"),
    ))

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

    /** Écarte toutes les étapes : aucune série n'est validée. */
    private fun sessionWithoutAnySeries(): TrainingDemo.Driver {
        val d = TrainingDemo.Driver(twoSteps)
        while (true) {
            when (val focus = d.scene().focus) {
                is Focus.Work -> d.act(ActionKind.SKIP)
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

    @Test fun aDeferredStepStaysNotDoneInTheReport() {
        val d = sessionWithOneDeferredStep()
        val closed = d.act(d.scene().actions.finish.kind)
        val report = TrainingReports.of(closed, TrainingDemo.exercises, DurationView.Elapsed(60_000L), TrainingDemo.zone)
        val deferred = report.lines.first { it.stepId == "cd" }
        assertEquals("l'étape reportée reste non faite", LineStatus.DEFERRED, deferred.status)
        assertTrue("le bilan le dit", deferred.statusFr.contains("non fait"))
    }

    @Test fun aSessionWithoutAnySeriesIsNotClosedAsASessionThatHappened() {
        val d = sessionWithoutAnySeries()
        val scene = d.scene()
        assertTrue("la séance est arrivée à son terme", scene.focus is Focus.AllDone)
        // Aucune série validée : la séance ne peut pas se clore comme une séance réalisée.
        assertEquals("la séance sans série ne se termine pas comme une séance faite",
            ActionKind.ABORT, scene.actions.finish.kind)
        val closed = d.act(scene.actions.finish.kind)
        val activity = SessionReducer.activity(closed, TrainingDemo.zone.id)
        assertEquals("l'activité n'est pas une séance réalisée", ActivityState.ABANDONED, activity.state)
        assertTrue("aucune série n'est enregistrée", activity.sets.isEmpty())
    }
}
