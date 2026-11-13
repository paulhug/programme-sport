package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Compréhension courante, contexte et garde-fou. Données synthétiques. Pas une inférence Gemma. */
class ConversationUnderstandingTest {
    private val world = AssistantTestProfile.world()

    @Test fun analyseEtHistoriqueRestentDesLectures() {
        val week = AssistantTurnPlanner.plan("Comment s'est passée ma semaine ?", world)
        assertEquals("read_week", week.capability?.capability)
        assertTrue(week.proposal.intents.isEmpty())
        val progress = ConversationUnderstanding.read("Est-ce que je progresse en course ?")
        assertEquals(UtteranceIntent.ANALYSE, progress.intent)
        assertEquals("run", progress.target)
        assertEquals(CapabilityRequest.WeekReview, progress.request)
        val days = ConversationUnderstanding.read("Qu'est-ce que j'ai travaillé ces derniers jours ?")
        assertEquals("recent_days", days.time)
        assertTrue(days.request is CapabilityRequest.History)
        val goals = AssistantTurnPlanner.plan("Mes objectifs sont-ils compatibles ?", world)
        assertEquals("read_week", goals.capability?.capability)
        val last = ConversationUnderstanding.read("Différence avec la semaine dernière ?")
        assertEquals("last_week", last.time)
        assertEquals(CapabilityRequest.WeekReview, last.request)
        val records = ConversationUnderstanding.read("Montre mes records")
        assertEquals("records", records.target)
        assertNull(records.request)
        val shown = AssistantTurnPlanner.plan("Montre mes records", world)
        assertTrue(shown.proposal.intents.isEmpty())
        assertTrue(shown.fallback.contains("kg") || shown.fallback.contains("min") || shown.facts.any { "record" in it.lowercase() || "kg" in it })
        val squat = ConversationUnderstanding.read("Retrouve ma dernière séance de squat")
        assertEquals("squat", squat.target)
        val test = ConversationUnderstanding.read("Quand ai-je fait mon dernier test ?")
        assertEquals("test", test.target)
    }

    @Test fun programmationNeConfirmePasUneEcriture() {
        val prepare = AssistantTurnPlanner.plan("Prépare-moi ma semaine prochaine", world)
        assertEquals("read_week", prepare.capability?.capability)
        assertTrue(prepare.facts.any { it.contains("Rien n'est écrit") } || prepare.fallback.contains("Rien n'est écrit") || prepare.proposal.intents.isEmpty())
        val wednesday = AssistantTurnPlanner.plan("J'ai moins de temps mercredi", world)
        assertNull(wednesday.capability?.value)
        assertTrue(wednesday.fallback.contains("minutes") || wednesday.facts.any { it.contains("minutes") })
        assertTrue(wednesday.proposal.intents.isEmpty())
        val preference = AssistantTurnPlanner.plan("Je préfère l'endurance cette semaine", world)
        assertTrue(preference.proposal.intents.isEmpty())
        assertTrue(preference.fallback.contains("Rien n'est écrit") || preference.facts.any { it.contains("Rien n'est écrit") })
        val other = AssistantTurnPlanner.plan("Montre-moi une autre possibilité", world)
        assertTrue(other.proposal.intents.isEmpty())
        assertFalse(other.fallback.contains("adopt", ignoreCase = true) && other.capability?.succeeded == true)
        assertTrue(other.fallback.contains("trajectoire") || other.facts.any { it.contains("trajectoire") || it.contains("P6") })
        val pause = AssistantTurnPlanner.plan("Mettre cet objectif en pause", world)
        assertNull(pause.accepted)
        assertTrue(
            // D-16 : le message tutoie (« Précise… ») ; l'ancienne forme « Précisez… » reste acceptée
            // pour les conversations enregistrées avant la conversion.
            pause.capability?.error != null ||
                pause.fallback.contains("Précise") ||
                pause.facts.any { it.contains("Précise") } ||
                pause.capability?.message?.contains("modifi") == true,
        )
        val cancel = AssistantTurnPlanner.plan("Annule la séance prévue demain", world)
        assertTrue(cancel.proposal.intents.isEmpty())
        assertTrue(listOf("Rien n'est annulé","Rien n’est annulé").any { phrase -> cancel.fallback.contains(phrase) || cancel.facts.any { it.contains(phrase) } })
        val availability = AssistantTurnPlanner.plan("Modifie mes disponibilités", world)
        assertTrue(availability.proposal.intents.isEmpty())
        val light = AssistantTurnPlanner.plan("Prépare une semaine moins chargée", world)
        assertEquals("read_week", light.capability?.capability)
        assertTrue(light.proposal.intents.isEmpty())
        assertTrue(light.facts.any { it.contains("Rien n'est écrit") } || light.fallback.contains("Rien n'est écrit") || light.fallback.contains("moins charg"))
    }

    @Test fun contexteNeDevinePasEtNEcritPas() {
        val first = AssistantTurn("t1", "c", world.now, "Pourquoi cette séance de course ?", "La séance de course vient de la revue.", "moteur")
        val hypothesis = AssistantTurnPlanner.plan("Et si je la déplaçais à jeudi ?", world, listOf(first))
        assertEquals(UtteranceModality.HYPOTHETICAL, ConversationUnderstanding.read("Et si je la déplaçais à jeudi ?", listOf(first)).modality)
        assertTrue(hypothesis.proposal.intents.isEmpty())
        assertTrue(hypothesis.fallback.contains("hypothèse") || hypothesis.facts.any { it.contains("hypothèse") })
        val months = ConversationUnderstanding.read("Et sur les trois derniers mois ?", listOf(first))
        assertEquals("three_months", months.time)
        assertEquals("run", months.target)
        val exercises = AssistantTurnPlanner.plan("Montre-moi ses exercices", world, listOf(first))
        assertTrue(exercises.proposal.intents.isEmpty())
        assertNull(exercises.navigation?.id)
        val stop = AssistantTurnPlanner.plan("Finalement, ne change rien", world, listOf(first))
        assertTrue(stop.proposal.intents.isEmpty())
        assertTrue(stop.fallback.contains("Rien n'est modifié"))
    }

    @Test fun selectionInvalideNExecuteRien() {
        val context = CapabilityContext(world, CapabilityCaller.COPILOT, "Comment s'est passée ma semaine ?")
        val broken = CapabilityCatalog.fromModel("{", context)
        assertEquals(CapabilityError.INVALID_ARGUMENTS, broken.error)
        assertNull(broken.value)
        val two = CapabilityCatalog.fromModel(
            """{"tools":[{"name":"read_week","arguments":{}},{"name":"read_goals","arguments":{}}]}""",
            context,
        )
        assertEquals(CapabilityError.INVALID_ARGUMENTS, two.error)
        assertNull(two.value)
    }

    @Test fun allureEnSecondesNestPasUneInvention() {
        val kept = AssistantReplyGuard.review("Ton allure facile est de 6:30/km.", "Allure déclarée 390 s/km.")
        assertTrue(kept.text.contains("6:30"))
        val invented = AssistantReplyGuard.review("Ton allure facile est de 4:00/km.", "Allure déclarée 390 s/km.")
        assertFalse(invented.text.contains("4:00"))
        val diagnosis = AssistantReplyGuard.review("Tu as une tendinite.", "Douleur déclarée au genou.")
        assertFalse(diagnosis.text.contains("tendinite"))
        val drug = AssistantReplyGuard.review("Prends 400 mg d'ibuprofène.", "")
        assertFalse(drug.text.contains("ibuprofène"))
        val minimised = AssistantReplyGuard.review("Ce n'est rien de grave.", "Douleur.", health = true)
        assertFalse(minimised.text.contains("rien"))
        val fakeWrite = AssistantReplyGuard.review("J'ai enregistré ta séance.", "Séance lue.")
        assertFalse(fakeWrite.text.contains("enregistré"))
    }

    @Test fun leSavoirEtLaSaisonRestentAuPlanificateur() {
        val cadence = AssistantTurnPlanner.plan("Pourquoi la cadence est importante en course ?", world)
        assertEquals(AssistantTopic.KNOWLEDGE, cadence.topic)
        assertNull(cadence.capability)
        val slow = AssistantTurnPlanner.plan("Pourquoi on dit qu'il faut courir lentement pour progresser ?", world)
        assertNull(slow.capability)
        assertTrue(slow.actions.none { it.label.contains("semaine") })
        val history = AssistantTestProfile.historyWorld()
        val season = AssistantTurnPlanner.plan("Compare mon volume de course de cet été avec celui du printemps.", history)
        assertEquals(AssistantTopic.ANALYSIS, season.topic)
        assertTrue(season.facts.toString(), season.facts.any { it.startsWith("Recherche —") && it.contains("juin 2026") && it.contains("avril 2026") })
    }

    @Test fun uneRevueCiteLeMoteurSansDireLeProgrammeModifie() {
        val why = AssistantTurnPlanner.plan("Pourquoi cette séance de course ?", world)
        assertEquals("read_week", why.capability?.capability)
        assertTrue(why.facts.any { it.startsWith("Réponse —") })
        assertTrue(why.facts.any { it.startsWith("Limite —") })
        assertFalse(why.fallback.contains("programme modifié"))
        assertTrue(why.facts.any { it.contains("n'est pas modifié") || it.contains("n’est pas modifié") })
        val whyBare = AssistantTurnPlanner.plan("Pourquoi cette séance ?", world)
        assertEquals("read_week", whyBare.capability?.capability)
        assertTrue(whyBare.facts.any { it.startsWith("Réponse —") || it.startsWith("Constat —") })
        val progress = AssistantTurnPlanner.plan("Est-ce que je progresse en course ?", world)
        assertTrue(progress.facts.any { it.startsWith("Constat —") })
        val two = AssistantTurnPlanner.plan("Compare mes deux dernières sorties", world)
        assertEquals("read_history", two.capability?.capability)
        assertTrue(two.proposal.intents.isEmpty())
        val vague = AssistantTurnPlanner.plan("Compare avec la précédente", world)
        assertNull(vague.capability?.value)
        assertTrue(vague.fallback.contains("Précise") || vague.facts.any { it.contains("Précise") })
    }

    @Test fun unContextePerimeNePrepareRien() {
        val ghost = AssistantTurn(
            "t", "c", world.now, "Objectif", "Lu.", "moteur",
            selectedContext = AssistantContextSelection("goal", "absent-du-journal"),
        )
        val preference = AssistantTurnPlanner.plan("Je préfère l'endurance cette semaine", world, listOf(ghost))
        assertTrue(preference.fallback.contains("périmé") || preference.facts.any { it.contains("périmé") })
        assertTrue(preference.proposal.intents.isEmpty())
        assertNull(preference.accepted)
    }

    @Test fun multitourTravailStagnationPreuvesEtSources() {
        val worked = AssistantTurnPlanner.plan("Qu'est-ce que j'ai travaillé cette semaine ?", world)
        assertEquals("read_week", worked.capability?.capability)
        assertTrue(worked.proposal.intents.isEmpty())
        assertTrue(worked.facts.any { it.startsWith("Réponse —") || it.startsWith("Fait —") })
        val stagnate = AssistantTurnPlanner.plan("Pourquoi mes performances stagnent ?", world)
        assertEquals("read_week", stagnate.capability?.capability)
        assertTrue(stagnate.proposal.intents.isEmpty())
        assertTrue(stagnate.facts.any { it.startsWith("Constat —") || it.startsWith("Réponse —") })
        assertTrue(stagnate.facts.any { it.startsWith("Limite —") })
        val prior = AssistantTurn(
            "t1", "c", world.now,
            "Pourquoi mes performances stagnent ?",
            "Constat limité sur la revue.",
            "moteur",
            engineFacts = listOf(
                "Constat — tendance répétée sans cause inventée.",
                "Preuve — SelfModel / SundayChapter · instantané ${world.now}",
                "Limite — une proposition n'est pas une séance réalisée.",
            ),
            actions = listOf(AssistantActions.ask("Préparer la semaine proposée", "Prépare ma semaine proposée")),
        )
        val proofs = AssistantTurnPlanner.plan("Montre les preuves de cette conclusion", world, listOf(prior))
        assertEquals(AssistantTopic.WHY, proofs.topic)
        assertTrue(proofs.proposal.intents.isEmpty())
        assertTrue(proofs.facts.any { it.startsWith("Preuve —") || it.contains("preuves") })
        assertNull(proofs.accepted)
        val noPrior = AssistantTurnPlanner.plan("Montre les preuves de cette conclusion", world)
        assertTrue(noPrior.fallback.contains("conclusion") || noPrior.facts.any { it.contains("conclusion") })
        assertTrue(noPrior.proposal.intents.isEmpty())
        val coach = AssistantTurnPlanner.plan("Montre le coach", world)
        assertEquals("navigate", coach.capability?.capability)
        assertTrue(coach.proposal.intents.isEmpty())
        val programs = AssistantTurnPlanner.plan("Montre mes programmes", world)
        assertEquals("read_programs", programs.capability?.capability)
        assertTrue(programs.proposal.intents.isEmpty())
        val afterRun = AssistantTurn("t2", "c", world.now, "Pourquoi cette séance de course ?", "Revue.", "moteur")
        val comparePrev = AssistantTurnPlanner.plan("Compare avec la précédente", world, listOf(afterRun))
        assertEquals("read_history", comparePrev.capability?.capability)
        assertTrue(comparePrev.proposal.intents.isEmpty())
    }
}
