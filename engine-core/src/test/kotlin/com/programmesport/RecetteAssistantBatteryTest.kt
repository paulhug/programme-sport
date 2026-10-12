package com.programmesport

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La batterie de l'Assistant, phrase par phrase, telle que la recette l'impose.
 *
 * ## Pourquoi cette classe existe, et ce qu'elle peut prouver
 *
 * La recette liste sept familles de messages que l'Assistant doit traiter correctement. Trois
 * cycles ont répondu « corrigé » à ce sujet, puis la recette physique a rendu un verdict
 * contraire — parce que ce qui était corrigé et ce qui était essayé n'étaient pas la même
 * chose. Cette classe ferme l'écart pour la part qui **ne dépend pas du modèle** : ce que le
 * moteur déterministe comprend de chaque phrase, et donc ce que l'Assistant est capable de
 * rendre même quand aucun modèle n'est installé.
 *
 * Ce qu'elle ne peut pas prouver est écrit aussi clairement : aucune de ces assertions ne dit
 * que le modèle répond bien. Cet environnement n'en exécute aucun. Le protocole d'appareil
 * vit dans `docs/RECETTE-MEGA-BETA.md` ; ici on vérifie seulement que la phrase arrive au bon
 * endroit et que ce qui peut être répondu sans modèle l'est exactement.
 *
 * **Deux défauts réels ont été trouvés en écrivant ces cas**, tous deux sur des phrases que la
 * recette prescrit mot pour mot, et tous deux invisibles jusque-là : la forme interrogative
 * d'un objectif n'était pas reconnue, et « m'en rapprocher » ne désignait pas l'objectif du
 * tour précédent. Une batterie écrite à partir de la liste du client, et pas à partir du code,
 * trouve ce que le code ne dit pas qu'il manque.
 */
class RecetteAssistantBatteryTest {

    private val now = 1_760_000_000_000L
    private val zone: ZoneId = ZoneId.of("Europe/Paris")

    private fun parse(text: String, goals: List<Goal> = emptyList()) =
        AssistantIntake.parse(text, now, zone, goals)

    private fun mode(text: String, goals: List<Goal> = emptyList()) =
        AssistantPromptRouting.modeFor(text, parse(text, goals).intents.size)

    // -------------------------------------------------------------------------------------
    // 1. Conversation simple — la question part au modèle, pas à l'extracteur
    // -------------------------------------------------------------------------------------

    @Test fun `une salutation et une question de culture vont en conversation`() {
        assertEquals(AssistantPromptMode.CONVERSATION, mode("Bonjour, comment vas-tu ?"))
        assertEquals(AssistantPromptMode.CONVERSATION, mode("Quelle est la capitale de l'Italie ?"))
        assertTrue(AssistantIntake.isGreetingOrHelp("Bonjour, comment vas-tu ?"))
    }

    /** Deux mille jetons de définitions d'outils pour répondre « Rome » : c'est le défaut
     *  corrigé en 0.38, et ce cas le garde fermé. */
    @Test fun `une question de culture n'emporte pas le vocabulaire d'outils`() {
        val instructions = ContentPack.assistantConversationInstructions()
        assertTrue(
            "les instructions de conversation doivent rester courtes : ${instructions.length} caractères",
            instructions.length < ContentPack.assistantInstructions().length / 2,
        )
    }

    // -------------------------------------------------------------------------------------
    // 2. Calcul simple — le moteur répond exactement, avec ou sans modèle
    // -------------------------------------------------------------------------------------

    @Test fun `les deux calculs de la recette sont repondus exactement`() {
        val allure = requireNotNull(PaceQuestions.resolve("Si je cours 5 km en 30 min, quelle est mon allure ?"))
        assertTrue(allure.sentence, allure.sentence.contains("6:00/km"))

        val duree = requireNotNull(PaceQuestions.resolve("Combien de temps pour 15 km à 4:33/km ?"))
        assertTrue(duree.sentence, duree.sentence.contains("1 h 08 min 15 s"))
    }

    // -------------------------------------------------------------------------------------
    // 3. Objectif sportif — la forme interrogative vaut la forme déclarative
    // -------------------------------------------------------------------------------------

    /**
     * Le défaut trouvé ici. « Comment courir un 10 km en 40 min ? » ne produisait AUCUNE
     * intention — ni objectif, ni plan — alors que « mon objectif est 10 km en 40 min » créait
     * l'objectif et sa feuille de route. La même intention, deux formes, deux résultats.
     */
    @Test fun `la question de la recette cree bien un objectif de course`() {
        val parsed = parse("Comment courir un 10 km en 40 min ?")
        val goal = parsed.intents.filterIsInstance<AssistantIntent.RunningGoal>().singleOrNull()
        assertNotNull("« Comment courir un 10 km en 40 min ? » doit être compris", goal)
        assertEquals(10_000.0, goal!!.request.distanceM, 1.0)
        assertEquals(2400.0, goal.request.targetSeconds!!, 0.5)
        assertTrue("demander COMMENT, c'est demander la méthode, donc la feuille de route", goal.planRequested)
    }

    @Test fun `la forme declarative donne le meme objectif`() {
        val declared = parse("Mon objectif est 10 km en 40 min.")
            .intents.filterIsInstance<AssistantIntent.RunningGoal>().single()
        val asked = parse("Comment courir un 10 km en 40 min ?")
            .intents.filterIsInstance<AssistantIntent.RunningGoal>().single()
        assertEquals(declared.request.distanceM, asked.request.distanceM, 1.0)
        assertEquals(declared.request.targetSeconds, asked.request.targetSeconds)
    }

    @Test fun `les formulations voisines aboutissent au meme endroit`() {
        listOf(
            "Comment je peux faire un marathon en 4h ?",
            "Comment descendre sous 45 min sur 10 km ?",
            "Que faut-il pour courir un semi en 1h45 ?",
        ).forEach { question ->
            assertTrue(
                "« $question » doit produire un objectif de course",
                parse(question).intents.any { it is AssistantIntent.RunningGoal },
            )
        }
    }

    /** Élargir un déclencheur ne doit pas lui faire reconnaître n'importe quoi. */
    @Test fun `une question sans performance ne cree aucun objectif`() {
        listOf(
            "Comment ça marche ?",
            "Comment vas-tu ?",
            "Comment je peux supprimer une mesure ?",
        ).forEach { question ->
            assertTrue(
                "« $question » ne doit créer aucun objectif",
                parse(question).intents.none { it is AssistantIntent.RunningGoal },
            )
        }
    }

    // -------------------------------------------------------------------------------------
    // 4. Contexte conversationnel — le référent du tour précédent
    // -------------------------------------------------------------------------------------

    /**
     * Un objectif de course construit comme la production le construit.
     *
     * Écrire un `Goal` à la main ici aurait produit un objet qui ressemble à un objectif de
     * course sans en être un : `FollowUpQueries` retrouve la distance par la métrique du
     * protocole, pas par le nom. Un test qui se fabrique son propre objet vérifie son objet,
     * pas le produit — c'est exactement l'écart que ce cycle passe son temps à fermer.
     */
    private fun runningGoal(distanceM: Double, seconds: Double, id: String = "goal-course"): Goal =
        RunningGoals.timedGoal(
            ContentPack.load(), RunningGoalRequest(distanceM, seconds, null), now, id,
        ).copy(modified = now - 3_600_000L)

    /**
     * Le second défaut. « m'en rapprocher » — la formulation exacte du second tour imposé —
     * ne désignait pas l'objectif du tour précédent, donc la question tombait dans l'ensemble
     * vide : pas de suivi, et rien du tout si aucun modèle n'est installé.
     */
    @Test fun `le second tour de la recette resout son referent sans modele`() {
        val pack = ContentPack.load()
        val goal = runningGoal(23_000.0, 6300.0)
        val answer = FollowUpQueries.resolve(
            "Et si je suis actuellement à 6:00/km, combien de temps me faudrait-il pour m'en rapprocher ?",
            pack,
            listOf(goal),
        )
        assertNotNull("« m'en rapprocher » désigne l'objectif du tour précédent", answer)
        assertTrue(
            "la réponse doit porter sur l'objectif, pas sur une allure nue : ${answer!!.sentence}",
            answer.sentence.contains("6:00/km"),
        )
    }

    @Test fun `les autres facons de designer l'objectif resolvent pareil`() {
        val pack = ContentPack.load()
        val goals = listOf(runningGoal(23_000.0, 6300.0))
        listOf(
            "À 6:00/km, combien de temps pour l'atteindre ?",
            "Si je tourne à 6:00/km, combien de temps pour m'en rapprocher ?",
            "Combien de temps à 6 min/km pour y arriver ?",
            "Combien de temps pour tenir ce chrono à 5:30/km ?",
        ).forEach { question ->
            assertNotNull("« $question » doit être rattachée à l'objectif", FollowUpQueries.resolve(question, pack, goals))
        }
    }

    /** Un suivi ne prédit pas : il compare une allure à une cible, il ne promet pas une date. */
    @Test fun `un suivi ne promet aucune progression`() {
        val answer = requireNotNull(
            FollowUpQueries.resolve(
                "À 6:00/km, combien de temps pour m'en rapprocher ?",
                ContentPack.load(),
                listOf(runningGoal(23_000.0, 6300.0)),
            )
        )
        listOf("semaines", "d'ici", "vous y arriverez", "probable").forEach {
            assertTrue("un suivi ne promet rien : ${answer.sentence}", !answer.sentence.contains(it, ignoreCase = true))
        }
    }

    // -------------------------------------------------------------------------------------
    // 5. Contexte utilisateur — ce que l'application sait part avec la question
    // -------------------------------------------------------------------------------------

    @Test fun `le profil sportif part avec une question de conseil`() {
        val sources = AthleteSources(
            goals = listOf(runningGoal(23_000.0, 6300.0)),
            programs = emptyList(),
            activities = listOf(
                Activity("a1", "run", now - 86_400_000L, "Europe/Paris", duration = 3_600L,
                    distanceM = 12_000.0, sources = emptyList(), state = ActivityState.COMPLETED),
            ),
            observations = emptyList(),
            pain = listOf(Pain("p1", "hanche", "gauche", 4, now - 172_800_000L, "normal", emptySet())),
            tests = emptyList(),
            settings = Settings(),
        )
        val profile = AthleteContext.compose("Qu'est-ce que tu me conseilles aujourd'hui ?", sources, 1200, now, zone)
        assertTrue("le profil doit être non vide", profile.isNotBlank())
        assertTrue("l'objectif actif doit y être : $profile", profile.contains("1h45") || profile.contains("23"))
        assertTrue("la douleur ouverte doit y être : $profile", profile.contains("hanche", ignoreCase = true))
    }

    /** Ce qui a été construit doit tenir dans ce qui est accordé — la règle de la 0.38. */
    @Test fun `le profil respecte le budget qu'on lui donne`() {
        val sources = AthleteSources(
            goals = (1..40).map { runningGoal(10_000.0, 2400.0 + it, "goal-$it") },
            programs = emptyList(),
            activities = (1..60).map {
                Activity("a$it", "run", now - it * 3_600_000L, "Europe/Paris", duration = 2_700L,
                    distanceM = 8_000.0, sources = emptyList(), state = ActivityState.COMPLETED)
            },
            observations = emptyList(),
            pain = (1..10).map { Pain("p$it", "hanche", "gauche", 4, now - it * 3_600_000L, "normal", emptySet()) },
            tests = emptyList(),
            settings = Settings(),
        )
        listOf(400, 900, 2000).forEach { budget ->
            val profile = AthleteContext.compose("Qu'est-ce que tu me conseilles aujourd'hui ?", sources, budget, now, zone)
            assertTrue("budget $budget dépassé : ${profile.length}", profile.length <= budget)
        }
    }

    // -------------------------------------------------------------------------------------
    // 6. Contraintes multiples — deux douleurs et une demande d'adaptation
    // -------------------------------------------------------------------------------------

    @Test fun `deux douleurs et une demande de seance adaptee sont toutes comprises`() {
        val parsed = parse("J'ai mal à la hanche et à l'épaule gauche mais j'aimerais quand même m'entraîner aujourd'hui.")
        val pains = parsed.intents.filterIsInstance<AssistantIntent.PainReport>()
        assertEquals("les deux douleurs doivent être reconnues", 2, pains.size)
        pains.forEach {
            assertTrue("« ${it.zone} » doit être une zone canonique", BodyLocation.zones.containsKey(it.zone))
        }
        assertTrue(
            "la demande de séance adaptée doit survivre aux douleurs",
            parsed.intents.any { it is AssistantIntent.AdaptedSessionRequest },
        )
    }

    /** Un message qui touche au journal passe par la revue : c'est l'invariant d'écriture. */
    @Test fun `un message declaratif reste en extraction`() {
        assertEquals(AssistantPromptMode.EXTRACTION, mode("Mon objectif est 23 km en 1h45."))
        assertEquals(
            AssistantPromptMode.EXTRACTION,
            mode("J'ai mal à la hanche et à l'épaule gauche mais j'aimerais quand même m'entraîner aujourd'hui."),
        )
    }
}
