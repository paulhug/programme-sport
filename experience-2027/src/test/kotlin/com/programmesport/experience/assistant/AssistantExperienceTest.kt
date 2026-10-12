package com.programmesport.experience.assistant

import com.programmesport.AssistantTopic
import com.programmesport.AssistantTurnPlanner
import com.programmesport.AssistantWorld
import com.programmesport.ContentPack
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.Input
import com.programmesport.Pain
import com.programmesport.Settings
import com.programmesport.experience.training.TrainingDemo
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantExperienceTest {

    @Test fun aLateAnswerNeverRecreatesAnErasedThread() {
        val gate = AssistantCommitGate()
        // Fil effacé pendant la réponse : refusé.
        val a = gate.open("A")
        gate.erase("A")
        assertFalse(gate.allows(a))
        gate.close(a)
        // Un autre fil effacé : la réponse du fil courant s'écrit.
        val b = gate.open("B")
        gate.erase("A")
        assertTrue(gate.allows(b))
        gate.close(b)
        // Tout effacé (catégorie, réinitialisation) : tout tour en vol est refusé…
        val c = gate.open("C")
        gate.eraseAll()
        assertFalse(gate.allows(c))
        gate.close(c)
        // … mais un tour envoyé après l'effacement s'écrit normalement, y compris dans un fil au même identifiant.
        val d = gate.open("A")
        assertTrue(gate.allows(d))
        gate.close(d)
        assertFalse("un ticket fermé ne s'écrit plus", gate.allows(d))
    }

    @Test fun nothingIsRetainedOnceNoTurnIsInFlight() {
        val gate = AssistantCommitGate()
        val a = gate.open("A")
        gate.erase("A")
        assertEquals(1, gate.retained())
        gate.close(a)
        assertEquals("aucune trace des fils effacés", 0, gate.retained())
        gate.erase("B")
        assertEquals("aucun tour en vol : rien à retenir", 0, gate.retained())
        assertFalse(gate.concerns(null))
        val c = gate.open("C")
        assertTrue(gate.concerns("C")); assertFalse(gate.concerns("A")); assertTrue(gate.concerns(null))
        gate.close(c)
    }

    @Test fun theWelcomeIsGeneralistAndDataIsAChoice() {
        val empty = AssistantWelcome.scene(hasJournal = false, healthAccess = false)
        assertNull("journal vide : aucune exploration proposée", empty.withDataTitleFr)
        assertTrue(empty.privacyFr.contains("non consultée"))
        val sport = Regex("(?i)séance|course|foulée|entraîn|santé|cardiaque|données|sport")
        assertTrue("accueil ordinaire sans sport ni santé", AssistantWelcome.EVERYDAY.none { sport.containsMatchIn(it) })
        val full = AssistantWelcome.scene(hasJournal = true, healthAccess = true)
        assertEquals("Avec tes données — seulement quand tu le demandes", full.withDataTitleFr)
        assertEquals(3, full.withData.size)
        assertTrue(full.privacyFr.contains("n’est lue que si ta question la demande"))
    }

    @Test fun aReplySaysWhenTheHealthArchiveWasRead() {
        assertEquals("Archive Santé lue sur ce téléphone, pour cette question",
            AssistantSources.lineFr(listOf("Calcul local — assistant-health-local-1 ; dates de mesure, jamais dates d’import ou de mise à jour.")))
        assertEquals("Archive Santé non lue", AssistantSources.lineFr(listOf("État de lecture — L’accès aux archives est désactivé.")))
        assertNull("conversation ordinaire : rien à annoncer", AssistantSources.lineFr(listOf("Observé — 3 séances ce mois-ci.")))
    }

    @Test fun theDraftNeverEntersSavedStateAndFollowsItsThread() {
        assertFalse(AssistantDraftPolicy.IN_SAVED_STATE)
        listOf(AssistantDraftPolicy.Event.ROTATED, AssistantDraftPolicy.Event.LOCKED, AssistantDraftPolicy.Event.SCREEN_LEFT, AssistantDraftPolicy.Event.OTHER_ERASED)
            .forEach { assertTrue("$it garde le brouillon", AssistantDraftPolicy.keeps(it)) }
        listOf(AssistantDraftPolicy.Event.SENT, AssistantDraftPolicy.Event.CURRENT_ERASED, AssistantDraftPolicy.Event.ALL_ERASED, AssistantDraftPolicy.Event.OPENED_OTHER)
            .forEach { assertFalse("$it efface le brouillon", AssistantDraftPolicy.keeps(it)) }
        assertTrue(AssistantCopyPolicy.SENSITIVE)
    }

    /**
     * P46-05, moitié déterministe : des questions ordinaires, posées par quelqu'un qui a un objectif,
     * des séances et une douleur récente, ne sont ramenées ni au sport ni à la santé — aucun bouton,
     * aucune écriture, aucune remarque proactive. L'autre moitié (ce qu'en fait le modèle) se mesure
     * au modèle réel (CW-ASSISTANT-003).
     */
    @Test fun ordinaryQuestionsAreNotPulledTowardsSportOrHealth() {
        val pack = ContentPack.load()
        val zone = ZoneId.of("Europe/Paris")
        val now = TrainingDemo.START
        val goal = Goal("g", "Courir 10 km en 50 min", "run", "run_10k_seconds", 3000.0, "s", 1.0, null, GoalStatus.ACTIVE, 0, 0)
        val pain = listOf(Pain("p", "genou", "gauche", 3, now - 2 * 86_400_000L, "Déclaré", setOf("zone")))
        val settings = Settings()
        val world = AssistantWorld(pack = pack, input = Input(emptyList(), listOf(goal), pain, pack.equipment, settings), goals = listOf(goal),
            activities = emptyList(), observations = emptyList(), pain = pain, tests = emptyList(), settings = settings, now = now, zone = zone)
        val questions = listOf(
            "Quelle est la capitale du Portugal ?", "Comment fonctionne un arc-en-ciel ?", "Aide-moi à écrire un mail pour décaler un rendez-vous.",
            "Tu as une idée de recette avec des lentilles ?", "Explique-moi la photosynthèse simplement.", "Comment dit-on « merci beaucoup » en italien ?",
            "Quelle est la différence entre un virus et une bactérie ?", "Donne-moi trois idées de cadeau pour un ami qui aime lire.",
            "Comment calculer un pourcentage de réduction ?", "Pourquoi le ciel est bleu ?", "C'est quoi une variable en programmation ?",
            "Aide-moi à organiser ma semaine.", "Résume-moi l'histoire de la Révolution française en quelques lignes.",
        )
        val sportOrHealth = setOf(AssistantTopic.PLAN_REQUEST, AssistantTopic.TODAY_ADVICE, AssistantTopic.ADAPT_SESSION, AssistantTopic.PAIN,
            AssistantTopic.RECORD, AssistantTopic.GOAL_FOLLOW_UP, AssistantTopic.RUNNING_GOAL, AssistantTopic.INTEGRATE, AssistantTopic.ANALYSIS,
            AssistantTopic.COMEBACK, AssistantTopic.RECALIBRATION, AssistantTopic.HISTORY)
        questions.forEach { q ->
            val p = AssistantTurnPlanner.plan(q, world, emptyList())
            assertFalse("$q → ${p.topic}", p.topic in sportOrHealth)
            assertTrue("$q : aucun bouton — ${p.actions}", p.actions.isEmpty())
            assertTrue("$q : aucune écriture", p.proposal.intents.isEmpty())
            assertTrue("$q : aucune remarque proactive — ${p.facts}", p.facts.none { it.startsWith("À remarquer") })
            assertTrue("$q : objectif non ramené — ${p.facts}", p.facts.none { it.contains("10 km") || it.contains("genou") })
        }
    }
}
