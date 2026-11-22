package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ce qui part au modèle dans la conversation persistante : court, stable, et suffisant. */
class AssistantConversationPromptTest {

    private val profile = AssistantTestProfile
    private val instructions = ContentPack.assistantChatInstructions()
    private fun preface() = AssistantConversationPrompt.preface(instructions, profile.world().sources, profile.NOW, profile.zone)

    @Test
    fun `les instructions restent courtes, parce qu elles sont preremplies a chaque ouverture`() {
        // 5 038 caractères pour le contrat d'extraction de la 0.41 : c'est l'ordre de grandeur
        // qu'un petit modèle sur processeur mettait des dizaines de secondes à lire, à chaque tour.
        // 1 500 caractères depuis le premier banc réel : la liste de ce que l'application sait
        // faire et l'interdiction d'inventer une séance ont coûté 500 caractères, et retiré les
        // séances chiffrées inventées des réponses.
        // 2 000 depuis la 0.43 (loi XI) : les interdictions générales sont remplacées par des
        // règles précises (converser sans agir, pertinence d'un objectif, nature des notes,
        // triage santé), qui coûtent plus cher à dire qu'un « ne propose rien d'autre ». La
        // préface est préremplie à l'ouverture du fil, pendant la saisie ; le banc mesure son coût.
        assertTrue("${instructions.length} caractères", instructions.length <= 2000)
        assertFalse("plus aucun contrat JSON demandé au modèle", instructions.contains("{\"tools\""))
    }

    @Test
    fun `la preface ne fige pas les faits personnels et change au jour local`() {
        val p = preface()
        assertFalse(p, p.contains("hanche"))
        assertFalse(p, p.contains("10 km"))
        assertNotEquals(AssistantConversationPrompt.key("c", p), AssistantConversationPrompt.key("c",
            AssistantConversationPrompt.preface(instructions, profile.world().sources, profile.NOW + 86_400_000, profile.zone)))
        assertTrue("la préface reste bornée : ${p.length}", p.length <= instructions.length + AssistantConversationPrompt.PROFILE_CHARACTERS + 4)
    }

    @Test
    fun `le contexte personnel est frais et reserve au sujet sportif`() {
        val world = profile.world()
        val ordinary = AssistantTurnPlanner.plan("Explique le DNS", world)
        assertEquals(ordinary, AssistantConversationPrompt.contextualize("Explique le DNS", ordinary, world))
        val sports = AssistantTurnPlanner.plan("Que faire avec ma douleur à la hanche ?", world)
        val enriched = AssistantConversationPrompt.contextualize("Que faire avec ma douleur à la hanche ?", sports, world)
        assertTrue(enriched.facts.joinToString("\n").contains("hanche"))
    }

    @Test
    fun `un tour sans calcul n envoie que le message`() {
        val plan = AssistantTurnPlanner.plan("Bonjour, comment vas-tu ?", profile.world())
        assertEquals("Bonjour, comment vas-tu ?", AssistantConversationPrompt.turn("Bonjour, comment vas-tu ? ", plan))
    }

    @Test
    fun `un tour avec calcul joint le bloc du moteur`() {
        val plan = AssistantTurnPlanner.plan("Combien de temps pour 15 km à 4:33/km ?", profile.world())
        val turn = AssistantConversationPrompt.turn("Combien de temps pour 15 km à 4:33/km ?", plan)
        assertTrue(turn, turn.contains("NOTES DU COACH :"))
        assertTrue(turn, turn.contains("1 h 08 min 15 s"))
        assertFalse("le mot « moteur » ne part plus au modèle, qui le répétait", turn.contains("moteur"))
    }

    @Test
    fun `le modele sait quels boutons suivront et ce qu un oui ouvrira`() {
        val plan = AssistantTurnPlanner.plan("Je vise 10 km en 35 minutes.", profile.world())
        val turn = AssistantConversationPrompt.turn("Je vise 10 km en 35 minutes.", plan)
        assertTrue(turn, turn.contains("Boutons sous ta réponse : « Préparer le plan », « Enregistrer l'objectif »"))
        assertTrue(turn, turn.contains("Un « oui » de la personne ouvre « Préparer le plan »"))
    }

    @Test
    fun `une reponse raccourcie est signalee au tour suivant, sans reconstruire la conversation`() {
        val shortened = profile.turn("Je vise 10 km en 35 minutes.", "Bel objectif : 3:30/km.").copy(
            engineReport = AssistantEngineReport(engine = AssistantEngine.LOCAL_MODEL, rawOutput = "Bel objectif : 3:30/km. Fais 8 km à 3:45/km.",
                checks = listOf(AssistantCheck(AssistantReplyGuard.STAGE_NUMBERS, "reply.ungrounded-number", AssistantCheckCause.BUSINESS_HALLUCINATION, "8 km"))))
        val note = AssistantConversationPrompt.correction(listOf(shortened))
        assertTrue(note, note.contains("raccourcie") && note.contains("« Bel objectif : 3:30/km. »"))
        assertFalse("le chiffre retiré n'est pas répété au modèle", note.contains("3:45"))

        val replaced = shortened.copy(answer = "Objectif compris.", engineReport = shortened.engineReport.copy(
            engine = AssistantEngine.DETERMINISTIC, reason = AssistantFallbackReason.MODEL_OUTPUT_REJECTED))
        assertTrue(AssistantConversationPrompt.correction(listOf(replaced)).contains("la personne a lu à la place : « Objectif compris. »"))

        val clean = shortened.copy(engineReport = shortened.engineReport.copy(checks = listOf(
            AssistantCheck(AssistantReplyGuard.STAGE_CLEANUP, "reply.markdown", AssistantCheckCause.INVALID_OUTPUT, "gras"))))
        assertEquals("un nettoyage de forme ne vaut pas une note", "", AssistantConversationPrompt.correction(listOf(clean)))
    }

    @Test
    fun `la note se place en tete des notes du message`() {
        val withFacts = AssistantConversationPrompt.withCorrection("Alors ?\n\nNOTES DU COACH :\n- fait", "note")
        assertEquals("Alors ?\n\nNOTES DU COACH :\n- note\n- fait", withFacts)
        assertEquals("Salut\n\nNOTES DU COACH :\n- note", AssistantConversationPrompt.withCorrection("Salut", "note"))
        assertEquals("Salut", AssistantConversationPrompt.withCorrection("Salut", ""))
    }

    @Test
    fun `l'IA en ligne garde bien plus du fil que le modele local`() {
        val turns = (1..30).map { i -> profile.turn("message $i", answer = "réponse $i " + "x".repeat(1500)) }
        val local = AssistantConversationPrompt.replay(turns)
        val online = AssistantConversationPrompt.replay(turns, online = true)
        assertTrue(local.size <= AssistantConversationPrompt.REPLAYED_TURNS)
        assertTrue(online.size in (local.size + 1)..AssistantConversationPrompt.ONLINE_REPLAYED_TURNS)
        assertTrue(online.sumOf { it.first.length + it.second.length } <= AssistantConversationPrompt.ONLINE_REPLAY_CHARACTERS + 4000)
        assertEquals("message 30", online.last().first.substringBefore("\n"))
        // Une réponse longue n'est plus réduite à 900 caractères pour l'IA en ligne.
        assertTrue(online.last().second.length > 900)
    }

    @Test
    fun `la reprise rejoue les derniers echanges avec leurs calculs`() {
        val turns = (1..6).map { i ->
            profile.turn("message $i", answer = "réponse $i").copy(engineFacts = if (i == 6) listOf("Calcul exact du moteur : x") else emptyList())
        }
        val replay = AssistantConversationPrompt.replay(turns)
        assertEquals(AssistantConversationPrompt.REPLAYED_TURNS, replay.size)
        // V1.1 lot 3 : six échanges, et les notes du moteur seulement sous le dernier.
        assertEquals("message 1", replay.first().first)
        assertTrue(replay.last().first.startsWith("message 6\n"))
        assertTrue(replay.last().first.contains("Échange du"))
        assertTrue(replay.last().first.contains("NOTES DU COACH"))
    }

    @Test
    fun `detaille sert ce que la reponse courte a retire`() {
        val full = "Un. Deux. Trois. Quatre. Cinq."
        assertEquals("Un. Deux. Trois. " + AssistantBrevity.MORE_HINT, AssistantBrevity.limit(full, false))
        assertEquals("Quatre. Cinq.", AssistantBrevity.rest(full))
        assertEquals(null, AssistantBrevity.rest("Un. Deux."))
    }

    @Test
    fun `le chiffre du moteur d un tour precedent reste citable`() {
        val previous = listOf(profile.turn("Combien de temps pour 15 km à 4:33/km ?", "1 h 08 min 15 s.")
            .copy(engineFacts = listOf("Calcul exact du moteur : 1 h 08 min 15 s")))
        val plan = AssistantTurnPlanner.plan("Et c'est bien ?", profile.world(), previous)
        val grounding = AssistantConversationPrompt.grounding(preface(), previous, "Et c'est bien ?", plan)
        val r = AssistantReplyGuard.review("Oui, 1 h 08 min 15 s est un bon temps pour 15 km.", grounding)
        assertTrue(r.checks.toString(), r.usable)
    }

    @Test
    fun `une preface changee change la cle de conversation`() {
        val a = AssistantConversationPrompt.key("conv", preface())
        val b = AssistantConversationPrompt.key("conv", preface() + " ")
        assertNotEquals(a, b)
        assertEquals(a, AssistantConversationPrompt.key("conv", preface()))
    }

    @Test
    fun `ou j en suis voit aussi les objectifs simples actifs`() {
        val base = profile.world()
        val g = Goal("g-cooper", "Cooper 12 minutes", null, "distance", 2800.0, "m", 1.0, null, GoalStatus.ACTIVE, base.now, base.now)
        val done = g.copy(id = "g-old", name = "Ancien objectif clos", status = GoalStatus.values().first { !Coach.active(g.copy(status = it)) })
        val world = base.copy(goals = base.goals + g + done, input = base.input.copy(goals = base.input.goals + g + done))
        val q = "Où j'en suis de mes objectifs ?"
        val facts = AssistantConversationPrompt.contextualize(q, AssistantTurnPlanner.plan(q, world), world).facts.joinToString("\n")
        assertTrue(facts, facts.contains("Cooper 12 minutes · cible 2800 m"))
        assertFalse(facts, facts.contains("Ancien objectif clos"))
    }
}
