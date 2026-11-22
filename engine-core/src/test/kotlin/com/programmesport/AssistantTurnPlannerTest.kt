package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La batterie de la directive du cycle 0.42, côté moteur : pour chaque scénario, ce que le moteur
 * comprend, calcule et propose AVANT que le modèle ne parle. Chaque scénario est passé sous
 * plusieurs formulations.
 */
class AssistantTurnPlannerTest {

    private val profile = AssistantTestProfile
    private fun plan(text: String, previous: List<AssistantTurn> = emptyList(), world: AssistantWorld = profile.world()) =
        AssistantTurnPlanner.plan(text, world, previous)

    private fun facts(p: AssistantTurnPlan) = p.facts.joinToString("\n")

    @Test fun aNewShortQuestionDoesNotInheritThePreviousSportGlossary() {
        val previous=listOf(profile.turn("Explique la VMA pour un semi-marathon.", "Une allure adaptée au semi."))
        assertTrue(plan(previous.single().userText).facts.any {it.startsWith("Référence — VMA")})
        for(text in listOf("Capitale du Sierra Leone ?", "Gemma ? ou local N", "Les nuages mangent-ils des chaussettes ?")) {
            val current=plan(text,previous)
            assertTrue("$text : ${current.facts}",current.facts.none {it.startsWith("Référence —")})
            assertTrue(text,current.actions.isEmpty())
            assertTrue(text,current.proposal.intents.isEmpty())
        }
    }

    @Test fun aReferentialRunningFollowUpKeepsThePreviousVmaDefinition() {
        val previous=listOf(profile.turn("Explique la VMA pour un semi-marathon.", "Une allure adaptée au semi."))
        val current=plan("Et pour un 10 km ?",previous)
        assertTrue(current.facts.toString(),current.facts.any {it.startsWith("Référence — VMA")})
        assertTrue(current.proposal.intents.isEmpty())
    }

    @Test fun anUnavailableModelAnswersAnUnrelatedQuestionHonestly() {
        val previous=listOf(profile.turn("Explique la VMA pour un semi-marathon.", "Une allure adaptée au semi."))
        for(text in listOf("Capitale du Sierra Leone ?", "Les nuages mangent-ils des chaussettes ?"))
            assertEquals(text,"Je ne peux pas répondre à ça sans connexion.",plan(text,previous).fallback)
    }

    @Test
    fun `une salutation ne sollicite aucun calcul`() {
        listOf("Bonjour, comment vas-tu ?", "Salut !", "Coucou, ça va ?").forEach {
            val p = plan(it)
            assertEquals(it, AssistantTopic.SMALL_TALK, p.topic)
            assertTrue(p.facts.isEmpty())
            assertTrue(p.proposal.intents.isEmpty())
        }
    }

    @Test
    fun `le calcul est celui du moteur, sous toutes ses formes`() {
        listOf(
            "Combien de temps pour 15 km à 4:33/km ?",
            "Si je cours 15 km à 4:33 au km, ça me fait combien de temps ?",
            "15 km à 4:33/km, ça donne quel chrono ?",
        ).forEach { question ->
            val p = plan(question)
            assertEquals(question, AssistantTopic.PACE_CALC, p.topic)
            assertTrue(question + " -> " + p.facts, facts(p).contains("1 h 08 min 15 s"))
        }
    }

    @Test
    fun `un objectif declare est compris, chiffre par le moteur, et jamais enregistre seul`() {
        listOf("Je vise 10 km en 35 minutes.", "Mon objectif : 10 km en 35 min.", "Je veux courir un 10 km en 35:00.").forEach { msg ->
            val p = plan(msg)
            assertEquals(msg, AssistantTopic.RUNNING_GOAL, p.topic)
            assertTrue(msg + " -> " + p.facts, facts(p).contains("3:30/km"))
            assertTrue(facts(p).contains("NON enregistré"))
            assertTrue(p.actions.any { it.kind == AssistantActions.REVIEW })
            assertTrue(p.actions.any { it.kind == AssistantActions.ASK && it.target!!.contains("plan") })
            assertTrue("le journal sait qu'un objectif 10 km est déjà actif", facts(p).contains("Objectif déjà actif"))
        }
    }

    @Test
    fun `alors designe l objectif du tour precedent, sous plusieurs formulations`() {
        val previous = listOf(profile.turn("Je vise 10 km en 35 minutes."))
        listOf(
            "Alors prépare-moi un plan.",
            "Ok du coup tu me fais un programme ?",
            "Vas-y, construis-moi le plan d'entraînement.",
            "Et comment je peux y arriver ?",
            "Tu peux me préparer quelque chose pour atteindre ce chrono ?",
        ).forEach { msg ->
            val p = plan(msg, previous)
            assertEquals(msg, AssistantTopic.PLAN_REQUEST, p.topic)
            val f = facts(p)
            assertTrue("$msg : l'objectif n'est jamais redemandé -> $f", f.contains("10 km en 35 min"))
            assertFalse("$msg : le moteur ne pose pas la question de l'objectif", p.fallback.contains("quelle distance"))
            assertTrue(f.contains("3:30/km"))
            assertTrue("l'objectif est proposé à la revue avec son plan", p.proposal.intents.any {
                it is AssistantIntent.RunningGoal && it.planRequested && it.request.targetSeconds == 2100.0
            })
            assertTrue(p.actions.any { it.kind == AssistantActions.REVIEW })
        }
    }

    @Test
    fun `un plan sans objectif dans la conversation prend l objectif unique du journal`() {
        val p = plan("Prépare-moi un plan.")
        assertEquals(AssistantTopic.PLAN_REQUEST, p.topic)
        assertTrue(facts(p), facts(p).contains("objectif enregistré"))
        assertTrue(p.actions.any { it.kind == AssistantActions.OPEN_GOAL && it.target == profile.goal.id })
    }

    @Test
    fun `sans aucun objectif, le moteur demande distance et chrono au lieu d inventer`() {
        val p = plan("Prépare-moi un plan.", world = profile.world(goals = emptyList()))
        assertEquals(AssistantTopic.PLAN_REQUEST, p.topic)
        assertTrue(p.fallback.contains("quelle distance"))
    }

    @Test
    fun `la seance du jour vient du moteur et tient compte du profil`() {
        listOf("Qu'est-ce que tu me conseilles aujourd'hui ?", "Je fais quoi ce soir ?", "C'est quoi ma séance du jour ?").forEach { msg ->
            val p = plan(msg)
            assertEquals(msg, AssistantTopic.TODAY_ADVICE, p.topic)
            val f = facts(p)
            assertTrue("$msg -> $f", f.contains("Séance conseillée aujourd'hui") || f.contains("Aucune séance compatible"))
            assertTrue("la douleur ouverte du profil est prise en compte -> $f", f.contains("hanche gauche"))
            // Une séance proposée s'ouvre d'un bouton ; aucune séance, aucun bouton vers le vide.
            assertEquals(f.contains("Séance conseillée"), p.actions.any { it.kind == AssistantActions.OPEN_COACH })
        }
    }

    @Test
    fun `adapte ma seance exploite les contraintes du profil`() {
        listOf("Adapte ma séance.", "Tu peux alléger ma séance ?", "Fais-moi quelque chose de plus léger.").forEach { msg ->
            val p = plan(msg)
            assertEquals(msg, AssistantTopic.ADAPT_SESSION, p.topic)
            val f = facts(p)
            assertTrue("$msg -> $f", f.contains("hanche gauche (douleur ouverte dans le journal, 3/10)"))
            assertTrue(f, f.contains("Séance adaptée proposée") || f.contains("Aucune séance compatible"))
            assertTrue("aucune nouvelle douleur, donc rien à enregistrer", p.actions.none { it.kind == AssistantActions.REVIEW })
        }
    }

    @Test
    fun `la fatigue et le temps disponible deviennent des contraintes du moteur`() {
        val p = plan("Adapte ma séance, je suis crevé et j'ai 30 minutes.")
        assertEquals(AssistantTopic.ADAPT_SESSION, p.topic)
        val f = facts(p)
        assertTrue(f, f.contains("fatigue déclarée"))
        assertTrue(f, f.contains("30 min disponibles"))
    }

    @Test
    fun `hanche et epaule, la contrainte entiere part au moteur`() {
        listOf(
            "J'ai encore mal à la hanche gauche et à l'épaule gauche mais je veux m'entraîner.",
            "Mal à l'épaule gauche et toujours à la hanche gauche, mais j'aimerais quand même faire une séance.",
        ).forEach { msg ->
            val p = plan(msg)
            assertEquals(msg, AssistantTopic.ADAPT_SESSION, p.topic)
            val f = facts(p)
            assertTrue("$msg -> $f", f.contains("épaule gauche (douleur déclarée maintenant, non enregistrée)"))
            assertTrue("la hanche est déjà connue : pas un nouveau signalement -> $f", f.contains("hanche gauche (douleur déjà connue)"))
            assertEquals("seule l'épaule est à enregistrer", "Enregistrer la douleur",
                p.actions.first { it.kind == AssistantActions.REVIEW }.label)
        }
    }

    @Test
    fun `un accord bref execute la proposition precedente`() {
        val previous = listOf(profile.turn("Je vise 10 km en 35 minutes.",
            actions = listOf(AssistantActions.review("Enregistrer l'objectif"), AssistantActions.ask("Préparer le plan", "Prépare-moi un plan."))))
        val p = plan("Oui vas-y", previous)
        assertEquals(AssistantTopic.CONFIRM, p.topic)
        assertNotNull(p.accepted)
        assertEquals(AssistantActions.REVIEW, p.accepted!!.kind)
        val non = plan("Non merci", previous)
        assertEquals(AssistantTopic.DECLINE, non.topic)
    }

    @Test
    fun `un oui sans proposition precedente n est pas une confirmation`() {
        assertTrue(plan("Oui").topic != AssistantTopic.CONFIRM)
    }

    @Test
    fun `aucun objectif n est cree d une question sur une performance`() {
        listOf("Est-ce que 23 km en 1h45 c'est rapide ?", "Combien de temps pour 15 km à 4:33/km ?").forEach { msg ->
            val p = plan(msg)
            assertTrue(msg, p.proposal.intents.none { it is AssistantIntent.RunningGoal || it is AssistantIntent.FreeGoal })
        }
    }

    @Test
    fun `une douleur de hanche ouverte bloque la course, et le moteur le dit`() {
        val report = RunningPrograms.build(profile.pack, profile.world().input, profile.tests, profile.NOW, profile.goal.id)
        assertTrue(report.plans.isEmpty())
        val p = plan("Prépare-moi un plan.")
        assertTrue(facts(p), facts(p).contains("restriction active concerne la course"))
    }

    @Test
    fun `la seance est decrite avec ses allures et ses blocs`() {
        val easy = RunningPrograms.build(profile.pack, profile.world(pain = emptyList()).input, profile.tests, profile.NOW, profile.goal.id)
            .plans.first { it.id.startsWith("custom-running-easy") }
        val digest = SessionDigest.describe(easy, profile.pack)
        assertTrue(digest, digest.contains("échauffement"))
        assertTrue(digest, digest.contains("retour au calme"))
        assertTrue(digest, Regex("\\d:\\d{2}-\\d:\\d{2}/km").containsMatchIn(digest))
    }

    @Test
    fun `demain se calcule pour demain et le dit`() {
        val p = plan("Et pour demain, je fais quoi ?")
        assertEquals(AssistantTopic.TODAY_ADVICE, p.topic)
        assertTrue(facts(p), facts(p).contains("demain"))
        assertTrue(facts(p), facts(p).lines().first().contains("pas pour aujourd'hui"))
        assertFalse(facts(p), facts(p).contains("compatible aujourd'hui"))
    }

    @Test
    fun `apres un objectif annonce, un oui prepare le plan`() {
        val p = plan("Je vise 10 km en 35 minutes.")
        assertEquals("Préparer le plan", p.actions.first().label)
        assertTrue(p.actions.any { it.kind == AssistantActions.REVIEW })
    }

    @Test
    fun `les faits parlent comme un coach, pas comme une mecanique`() {
        // Au banc réel, « Calcul exact du moteur » devenait « le moteur indique… » dans la réponse.
        listOf("Combien de temps pour 15 km à 4:33/km ?", "Alors prépare-moi un plan pour 10 km en 35 minutes.",
            "Qu'est-ce que tu me conseilles aujourd'hui ?", "Adapte ma séance.", "Je vise 10 km en 35 minutes.",
            "J'ai encore mal à la hanche gauche et à l'épaule gauche mais je veux m'entraîner.").forEach { q ->
            val p = plan(q)
            assertFalse("$q → ${facts(p)}", facts(p).contains("moteur", ignoreCase = true))
            assertFalse("$q → ${p.fallback}", p.fallback.contains("moteur", ignoreCase = true))
            assertFalse("$q : « le repos ne crée aucune dette » était lu à l'envers", facts(p).contains("dette"))
        }
    }

    @Test
    fun `le profil envoye au modele est lisible`() {
        val w = profile.world()
        val question = "Analyse ma récupération, mon sommeil, mes mesures, mes douleurs, mes séances et mes objectifs de course"
        val preface = AssistantConversationPrompt.contextualize(question, plan(question), w).facts.joinToString("\n")
        assertTrue(preface, preface.contains("fréquence cardiaque au repos"))
        assertTrue(preface, preface.contains("sommeil :"))
        assertTrue(preface, preface.contains("Course · 10 km : 41 min 20 s"))
        assertTrue(preface, preface.contains("cible 40 min"))
        assertTrue(preface, preface.contains("dernière séance : course"))
        listOf("sleep", "rhr :", "run_10k", "2480").forEach { assertFalse("« $it » dans : $preface", preface.contains(it)) }
    }

    @Test
    fun `sans seance compatible, aucun bouton n ouvre un ecran vide`() {
        // Le profil de test a une douleur de hanche qui bloque la course : aucune séance.
        listOf("Qu'est-ce que tu me conseilles aujourd'hui ?", "Adapte ma séance.").forEach { q ->
            val p = plan(q)
            assertTrue("$q → ${p.actions}", p.actions.none { it.kind == AssistantActions.OPEN_COACH })
        }
        val withSession = plan("Qu'est-ce que tu me conseilles aujourd'hui ?", world = profile.world(pain = emptyList()))
        if (withSession.facts.any { it.startsWith("Séance conseillée") })
            assertEquals(AssistantActions.OPEN_COACH, withSession.actions.first().kind)
    }

    @Test
    fun `un objectif annonce s enregistre une fois, quelle que soit la formulation`() {
        // Trouvé par le gate : « Enregistrer l'objectif » échouait (« Objectif à préciser dans le
        // formulaire structuré ») ou créait deux objectifs, selon la formulation.
        val w = profile.world(pain = emptyList()).copy(goals = emptyList())
        listOf("Je vise 23 km en 1 h 45.", "Je vise 10 km en 35 minutes.", "Mon objectif c'est 10 km en 35 min.",
            "Mon objectif est 23 km en 1h45.", "Objectif : semi-marathon en 1 h 50").forEach { q ->
            val p = plan(q, world = w)
            val written = AssistantIntake.materialize(p.proposal, w.now, w.zone, w.pack, emptyList())
            assertEquals("$q → $written", 1, written.filterIsInstance<Goal>().size)
        }
    }

    @Test
    fun `une seance qui prepare un objectif n est pas une course de cette distance`() {
        val p = plan("Qu'est-ce que tu me conseilles aujourd'hui ?", world = profile.world(pain = emptyList()))
        val session = p.facts.firstOrNull { it.startsWith("Séance conseillée") } ?: return
        if (session.contains("Course · 10 km")) assertTrue(session, session.contains("préparation de l'objectif"))
    }
    @Test
    fun `l assistant dit clairement son acces aux donnees sans refourguer un programme`() {
        val enabled = plan("As-tu accès à mes données Samsung Health ?")
        assertEquals(AssistantTopic.ANALYSIS, enabled.topic)
        assertTrue(enabled.fallback, enabled.fallback.startsWith("Oui, en partie."))
        assertTrue(facts(enabled), facts(enabled).contains("Capacité santé"))
        assertTrue(facts(enabled), facts(enabled).contains("Ne propose ni programme"))
        assertTrue(enabled.actions.isEmpty())

        val base = profile.world()
        val disabled = plan(
            "À quelles données as-tu accès ?",
            world = base.copy(settings = base.settings.copy(assistantHealthAccess = false)),
        )
        assertTrue(disabled.fallback, disabled.fallback.contains("désactivé"))
    }

    @Test
    fun `sans IA la VMA recoit sa fiche locale au lieu d un refus`() {
        for (q in listOf("C'est quoi la VMA ?", "Pourquoi la VMA est-elle utile ?", "Explique-moi le seuil")) {
            val p = plan(q)
            assertFalse(q + " → " + p.fallback, p.fallback.contains("il me faut le modèle local"))
        }
        assertTrue(plan("C'est quoi la VMA ?").fallback.startsWith("VMA"))
    }

    @Test
    fun `une question de fond sportive ne recoit plus de bilan proactif ni de plan`() {
        val p = plan("Pourquoi la VMA est-elle utile ?")
        assertEquals(AssistantTopic.KNOWLEDGE, p.topic)
        val f = facts(p)
        assertTrue(f, f.contains("n'en parle pas et ne propose pas de plan"))
        assertFalse(f, f.contains("À remarquer si c'est utile"))
        assertTrue(p.actions.isEmpty())
    }

}
