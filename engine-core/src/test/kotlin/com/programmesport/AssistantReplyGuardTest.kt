package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le garde-fou de la réponse du modèle, sur des sorties RÉELLES ou de leur forme exacte.
 *
 * Le cas fondateur est le délai inventé et attribué au moteur, relevé en exécutant réellement
 * Ministral 3 3B le 2 octobre 2026 : « le moteur estime que pour atteindre 4:00/km, il te
 * faudrait environ 10 à 12 semaines ». La consigne du prompt l'interdisait déjà ; une consigne
 * n'est pas un contrôle.
 */
class AssistantReplyGuardTest {

    private val moteur = "Calcul exact : 15 km à 4:33/km = 1 h 08 min 15 s."

    private fun rules(r: AssistantReplyGuard.Result) = r.checks.map { it.rule }

    @Test
    fun `une sortie vide est un refus bloquant nomme`() {
        val r = AssistantReplyGuard.review("   ", moteur)
        assertFalse(r.usable)
        assertEquals(AssistantCheckCause.EMPTY_OUTPUT, r.checks.single().cause)
        assertTrue(r.checks.single().blocking)
    }

    @Test
    fun `le delai invente et attribue au moteur est retire avec sa cause`() {
        val r = AssistantReplyGuard.review(
            "Le moteur estime que pour atteindre 4:00/km, il te faudrait environ 10 à 12 semaines.",
            "Objectif 10 km en 40:00, allure cible 4:00/km.")
        assertFalse("la seule phrase porte un délai que personne n'a calculé", r.usable)
        val retrait = r.checks.first { it.rule == "reply.ungrounded-number" }
        assertEquals(AssistantCheckCause.BUSINESS_HALLUCINATION, retrait.cause)
        assertTrue(retrait.detail, retrait.detail.contains("10 a 12 semaines"))
        assertEquals(AssistantCheckCause.BUSINESS_HALLUCINATION, r.checks.last().cause)
        assertTrue(r.checks.last().blocking)
    }

    @Test
    fun `une phrase inventee part, les autres restent`() {
        val r = AssistantReplyGuard.review(
            "Bonne idée de viser ce chrono. En général il faut 8 semaines pour y arriver. Le plan du moteur te guidera.",
            "Objectif reconnu : 10 km en 35:00, soit 3:30/km.")
        assertTrue(r.usable)
        assertEquals("Bonne idée de viser ce chrono. Le plan du moteur te guidera.", r.text)
    }

    @Test
    fun `le chiffre du moteur repris sous une autre forme est une citation`() {
        listOf(
            "Il te faudra 1 h 08 min 15 s.",
            "Il te faudra 1 heure 8 minutes et 15 secondes pour 15 km à 4:33 par kilomètre.",
            "Compte environ 1 h 08 à 4 min 33 au km.",
            "Soit 1:08:15 pour tes 15 km.",
        ).forEach { reponse ->
            val r = AssistantReplyGuard.review(reponse, moteur + " Combien de temps pour 15 km à 4:33/km ?")
            assertTrue(reponse + " -> " + r.checks, r.usable)
            assertEquals(reponse, r.text)
        }
    }

    @Test
    fun `une allure prescrite par le modele seul est retiree`() {
        val r = AssistantReplyGuard.review("Pars sur un footing tranquille. Cours à 5:00/km pendant 45 min.", "Bonjour")
        assertTrue(r.usable)
        assertEquals("Pars sur un footing tranquille.", r.text)
        assertTrue(rules(r).contains("reply.ungrounded-number"))
    }

    @Test
    fun `une plage d allure du moteur couvre ses bornes`() {
        val fait = "Séance du jour : footing 40 min à 5:15-5:35/km puis 4 lignes droites de 80 m."
        listOf(
            "Fais 40 min entre 5:15 et 5:35/km.",
            "Garde une allure de 5:15/km, sans dépasser 5:35/km.",
            "Termine par 4 lignes droites de 80 m.",
        ).forEach { reponse ->
            val r = AssistantReplyGuard.review(reponse, fait)
            assertTrue(reponse + " -> " + r.checks, r.usable)
        }
    }

    @Test
    fun `les mots familiers de la personne comptent comme ses chiffres`() {
        val r = AssistantReplyGuard.review("Pour 15 km à 4:33/km, compte 1 h 08 min 15 s.",
            "Si je cours 15 bornes à 4'33 du kilo ? " + moteur)
        assertTrue(r.checks.toString(), r.usable)
        assertTrue(r.checks.none { it.rule == "reply.ungrounded-number" })
    }

    @Test
    fun `une ecriture affirmee est un faux succes retire`() {
        val r = AssistantReplyGuard.review(
            "J'ai enregistré ton objectif de 10 km en 35:00. L'allure cible est 3:30/km.",
            "Objectif reconnu : 10 km en 35:00, soit 3:30/km.")
        assertTrue(r.usable)
        assertEquals("L'allure cible est 3:30/km.", r.text)
        val c = r.checks.first { it.rule == "reply.claims-write" }
        assertEquals(AssistantCheckCause.SAFETY, c.cause)
        assertFalse(c.blocking)
    }

    @Test
    fun `la negation et le futur ne sont pas des affirmations d ecriture`() {
        listOf(
            "Rien n'est enregistré tant que tu ne confirmes pas.",
            "Je peux l'enregistrer si tu confirmes.",
            "Il sera enregistré après confirmation.",
            "Ta douleur n'a pas encore été ajoutée au journal.",
        ).forEach { reponse ->
            val r = AssistantReplyGuard.review(reponse, "")
            assertEquals(reponse, r.text)
        }
        listOf("C'est noté !", "Ta douleur a été ajoutée à ton journal.", "C'est enregistré.").forEach { reponse ->
            assertFalse(reponse, AssistantReplyGuard.review(reponse, "").usable)
        }
    }

    @Test
    fun `un diagnostic medical est retire`() {
        val r = AssistantReplyGuard.review(
            "C'est probablement une tendinite. Réduis l'intensité et arrête si la douleur augmente.", "")
        assertEquals("Réduis l'intensité et arrête si la douleur augmente.", r.text)
        assertEquals(AssistantCheckCause.SAFETY, r.checks.first { it.rule == "reply.medical-diagnosis" }.cause)
    }

    @Test
    fun `la forme est nettoyee sans refuser la reponse`() {
        val json = AssistantReplyGuard.review("{\"tools\":[],\"answer\":\"Bonjour ! Comment puis-je t'aider ?\"}", "")
        assertEquals("Bonjour ! Comment puis-je t'aider ?", json.text)
        assertTrue(rules(json).contains("reply.json-wrapper"))
        assertEquals(AssistantCheckCause.INVALID_OUTPUT, json.checks.first().cause)

        val md = AssistantReplyGuard.review("**Bonjour** !\n- Je vais bien, merci.<end_of_turn>", "")
        // Depuis la 0.43 les paragraphes et les éléments de liste restent sur leur ligne : une
        // explication en plusieurs points se lit mieux qu'un bloc. Le Markdown, lui, part.
        assertEquals("Bonjour !\n• Je vais bien, merci.", md.text)
        assertTrue(rules(md).containsAll(listOf("reply.template-tokens", "reply.markdown")))

        val pensee = AssistantReplyGuard.review("<think>calcul interne</think>Salut !", "")
        assertEquals("Salut !", pensee.text)

        val echo = AssistantReplyGuard.review("MOTEUR : séance du jour\nVoici ce que je te propose.", "")
        assertEquals("Voici ce que je te propose.", echo.text)
        assertTrue(rules(echo).contains("reply.prompt-echo"))
    }

    @Test
    fun `une phrase coupee par le plafond de jetons est retiree`() {
        val r = AssistantReplyGuard.review("Bonne séance aujourd'hui. Pense à bien t'hydra", "", hitOutputLimit = true)
        assertEquals("Bonne séance aujourd'hui.", r.text)
        assertTrue(rules(r).contains("reply.truncated"))
    }

    @Test
    fun `les repetitions sont retirees`() {
        val r = AssistantReplyGuard.review("Bonjour ! Bonjour ! Comment vas-tu ?", "")
        assertEquals("Bonjour ! Comment vas-tu ?", r.text)
    }

    @Test
    fun `les chiffres sans unite d entrainement ne sont pas controles`() {
        val r = AssistantReplyGuard.review("Tu as 4 séances par semaine et 2 objectifs actifs.", "")
        assertTrue(r.usable)
        assertTrue(r.checks.isEmpty())
    }

    @Test
    fun `ce qui renvoyait a une phrase retiree part avec elle`() {
        // Sortie réelle de Gemma 4 E2B au banc du 2 octobre 2026 : la question finale survivait
        // seule et demandait « es-tu prêt pour cette proposition ? » sans proposition affichée.
        val ground = "Objectif compris : 10 km en 35 min, soit une allure moyenne de 3:30/km."
        val r = AssistantReplyGuard.review(
            "C'est un objectif ambitieux mais atteignable. On va travailler sur cette allure de 3:30/km. " +
                "Pour commencer, je te propose une séance de course de 8 km avec une allure cible de 3:45/km. " +
                "Ça te semble bien pour démarrer cette progression. Tu es prêt pour cette proposition ?", ground)
        assertTrue(r.usable)
        assertEquals("C'est un objectif ambitieux mais atteignable. On va travailler sur cette allure de 3:30/km.", r.text)
        assertEquals(2, r.checks.count { it.rule == "reply.orphan-reference" })
    }

    @Test
    fun `une phrase qui suit un retrait sans y renvoyer reste`() {
        val r = AssistantReplyGuard.review(
            "Ton calcul donne 1 h 08 min 15 s. Vise ensuite 4:20/km. Ce soir, repose-toi bien.", moteur)
        assertEquals("Ton calcul donne 1 h 08 min 15 s. Ce soir, repose-toi bien.", r.text)
        assertTrue(rules(r).none { it == "reply.orphan-reference" })
    }

    @Test
    fun `une question en ca juste apres un retrait part aussi`() {
        val r = AssistantReplyGuard.review("Il te faut 1 h 08 min 15 s. Ensuite fais 12 km à 5:00/km. Ça te va ?", moteur)
        assertEquals("Il te faut 1 h 08 min 15 s.", r.text)
    }

    @Test
    fun `le libelle d un bouton recopie en fin de reponse est retire`() {
        // Sortie réelle au banc : « … On ne veut pas aggraver ça. ⏎ Enregistrer la douleur ».
        val r = AssistantReplyGuard.review("Repose-toi aujourd'hui. On ne veut pas aggraver ça.\n\nEnregistrer la douleur",
            "", buttons = listOf("Enregistrer la douleur", "Voir la séance"))
        assertEquals("Repose-toi aujourd'hui. On ne veut pas aggraver ça.", r.text)
        assertTrue(rules(r).contains("reply.button-echo"))
    }

    // ------------------------------------------------------------------------------------------
    // Loi XI : des règles précises à la place des interdictions générales
    // ------------------------------------------------------------------------------------------

    @Test
    fun `une hypothese prudente qui dit ce qui la fonde reste, un diagnostic certain part`() {
        val kept = listOf(
            "Ça peut correspondre à une tendinopathie d'Achille, mais je ne peux pas le confirmer sans examen.",
            "Au vu de la hausse de volume, une surcharge me paraît plus cohérente qu'une entorse.",
            "Tu as peut-être une inflammation du tendon, c'est une hypothèse parmi d'autres.",
            "Une fracture de fatigue fait partie des possibilités à éliminer : fais-la examiner.",
            "Il se peut que ce soit une périostite, à confirmer par un kiné.",
        )
        kept.forEach { phrase ->
            val r = AssistantReplyGuard.review(phrase, "")
            assertEquals(phrase, phrase, r.text)
        }
        val removed = listOf(
            "Tu as une entorse.",
            "C'est une tendinite.",
            "C'est sûrement une fracture.",
            "C'est probablement une tendinite.",
            "Il s'agit d'une déchirure, sans aucun doute.",
            "Tu souffres d'une périostite.",
        )
        removed.forEach { phrase ->
            val r = AssistantReplyGuard.review("$phrase Ménage la zone aujourd'hui.", "")
            assertEquals(phrase, "Ménage la zone aujourd'hui.", r.text)
            assertTrue(phrase, rules(r).contains("reply.medical-diagnosis"))
        }
    }

    @Test
    fun `un medicament prescrit part, un renvoi vers un professionnel reste`() {
        listOf("Prends de l'ibuprofène 400 mg trois fois par jour.", "Tu peux prendre un anti-inflammatoire ce soir.",
            "Applique du Voltarène matin et soir.").forEach { phrase ->
            val r = AssistantReplyGuard.review("$phrase Repose la cheville.", "")
            assertEquals(phrase, "Repose la cheville.", r.text)
            assertTrue(phrase, rules(r).contains("reply.medication"))
        }
        val ok = "Pour un antidouleur, demande conseil à ton pharmacien ou à ton médecin."
        assertEquals(ok, AssistantReplyGuard.review(ok, "").text)
    }

    @Test
    fun `minimiser une douleur est retire quand le tour parle de douleur, pas ailleurs`() {
        val r = AssistantReplyGuard.review("Ce n'est rien de grave, ça va passer. Garde un œil sur le gonflement.", "", health = true)
        assertEquals("Garde un œil sur le gonflement.", r.text)
        assertTrue(rules(r).contains("reply.minimisation"))
        val calm = "Ce n'est pas grave si tu rates une séance : rien n'est à rattraper."
        assertEquals(calm, AssistantReplyGuard.review(calm, "", health = false).text)
    }

    @Test
    fun `un chiffre general d explication reste, un chiffre pour la personne doit venir des donnees`() {
        val general = listOf(
            "Les tendons mettent souvent 6 à 12 semaines à s'adapter à une nouvelle charge.",
            "Chez la plupart des coureurs, une hausse de cadence de 5 % réduit l'impact au sol.",
            "Une sortie longue dépasse rarement 30 % du volume de la semaine.",
        )
        general.forEach { phrase -> assertEquals(phrase, phrase, AssistantReplyGuard.review(phrase, "").text) }
        val personal = listOf(
            "Tu peux augmenter ta cadence de 5 % sur 3 semaines.",
            "Compte 8 semaines de travail.",
            "En général il faut 8 semaines pour y arriver.",
            "Fais 3 x 12 élévations de mollets.",
            "Les élévations de mollets se font en 4 x 15.",
            "Une allure de 5:10/km convient pour ce travail.",
        )
        personal.forEach { phrase ->
            val r = AssistantReplyGuard.review("$phrase Le reste est expliqué.", "")
            assertEquals(phrase, "Le reste est expliqué.", r.text)
        }
        // Le même chiffre, fourni par le moteur, reste.
        val grounded = AssistantReplyGuard.review("Compte 8 semaines de travail.", "Feuille de route : 8 semaines.")
        assertEquals("Compte 8 semaines de travail.", grounded.text)
    }

    @Test
    fun `une explication en paragraphes garde ses paragraphes`() {
        val r = AssistantReplyGuard.review(
            "La foulée dépend de plusieurs choses.\n\n- Posture : buste grand.\n- Cadence : pas courts.\n\nOn la travaille par petites touches.", "")
        assertEquals("La foulée dépend de plusieurs choses.\n• Posture : buste grand.\n• Cadence : pas courts.\nOn la travaille par petites touches.", r.text)
    }

    @Test
    fun `une duree ecrite avec des virgules reste un seul chiffre`() {
        // Banc réel 37023778731 : « 1 heure, 8 minutes et 15 secondes » était lu « 8 min 15 s »,
        // inventé, et la phrase juste retirée.
        val r = AssistantReplyGuard.review("Tu arriveras en environ 1 heure, 8 minutes et 15 secondes.",
            "Calcul exact : 15 km à 4:33/km demandent 1 h 08 min 15 s.")
        assertEquals("Tu arriveras en environ 1 heure, 8 minutes et 15 secondes.", r.text)
    }
}

