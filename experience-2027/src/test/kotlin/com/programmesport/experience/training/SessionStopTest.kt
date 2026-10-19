package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.Stage
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.training.TrainingDemo.Driver
import com.programmesport.experience.training.TrainingDemo.upper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * CV-SEANCE-6 (convergence du 18 octobre 2026) : arrêter une séance sans série ne promet plus « sans enregistrer ». La séance
 * reste dans l'historique comme « abandonnée » (garantie conservée, issue décidée) ; seuls les mots changent.
 */
class SessionStopTest {
    @Test fun stoppingWithoutAnySetSaysTheSessionStaysInTheHistory() {
        val d = Driver(upper)
        val stop = d.scene().actions.finish
        assertEquals(ActionKind.ABORT, stop.kind)
        assertEquals("Arrêter la séance", stop.entryFr())
        assertEquals("Arrêter sans aucune série ?", stop.titleFr)
        assertEquals("Rien ne sera compté comme réalisé : ni performance, ni fatigue. La séance restera dans l'historique comme « abandonnée » ; vous pourrez l'y supprimer.", stop.bodyFr)
        assertEquals("Arrêter sans rien compter", stop.actionFr)
        (listOf(stop.entryFr(), stop.titleFr, stop.bodyFr, stop.actionFr)).forEach {
            assertFalse(it, "annuler" in it.lowercase() || "sans enregistrer" in it.lowercase())
        }
        // Le geste ne change pas : c'est bien l'abandon que l'historique affiche.
        d.act(stop.kind)
        assertEquals(Stage.ABORTED, d.session.stage)
        assertEquals("abandonnée", ActivityOutcome.ABANDONED.labelFr)
    }

    @Test fun stoppingAfterSomeSetsKeepsTrainingWordsAndNamesWhatIsKept() {
        val d = Driver(upper)
        d.validate(); d.act(ActionKind.READY)
        val one = d.scene().actions.finish
        assertEquals("Arrêter la séance", one.entryFr())
        assertEquals("Arrêter la séance ici ?", one.titleFr)
        assertEquals("Seule la série validée sera comptée. 6 étapes non faites ne seront pas déclarées réalisées.", one.bodyFr)
        assertEquals("Arrêter et garder la série", one.actionFr)
        repeat(3) { d.validate(); d.act(ActionKind.READY) }
        val four = d.scene().actions.finish
        assertEquals("Seules les 4 séries validées seront comptées. 5 étapes non faites ne seront pas déclarées réalisées.", four.bodyFr)
        assertEquals("Arrêter et garder les 4 séries", four.actionFr)
    }

    @Test fun finishingWhenEverythingIsDoneStaysFinish() {
        val choice = FinishChoice(ActionKind.FINISH, "Terminer la séance ?", "", "Terminer")
        assertEquals("Terminer la séance", choice.entryFr())
    }
}
