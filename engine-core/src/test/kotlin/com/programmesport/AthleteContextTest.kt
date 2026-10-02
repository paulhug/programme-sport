package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/**
 * Le contexte sportif permanent : ce que l'Assistant sait de vous sans que vous ayez à le
 * redire, et ce qu'il refuse d'envoyer.
 */
class AthleteContextTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_764_000_000_000L // 24 novembre 2025, 16:40 UTC
    private fun daysAgo(n: Long) = now - n * 86_400_000L

    private fun run(daysAgo: Long, km: Double, minutes: Long, rpe: Double? = null) = Activity(
        id = "a-$daysAgo", sport = "course", at = daysAgo(daysAgo), zone = zone.id,
        duration = minutes * 60, distanceM = km * 1000, rpe = rpe,
        sources = listOf(Source(Origin.MANUAL, "manuel", at = daysAgo(daysAgo))),
    )

    private val goal = Goal(
        id = "g1", name = "23 km en 1h45", quality = null, metric = "time", target = 6300.0,
        unit = "s", priority = 1.0, deadline = daysAgo(-60), status = GoalStatus.ACTIVE,
        created = daysAgo(90), modified = daysAgo(90), baseline = 7200.0,
    )

    private val hipPain = Pain(
        id = "p1", zone = "hanche", side = "gauche", intensity = 4, at = daysAgo(2),
        context = "course", rules = setOf("pas d'impact"), status = "active",
    )

    private val sources = AthleteSources(
        goals = listOf(goal),
        activities = listOf(run(1, 8.0, 48, 6.0), run(3, 12.0, 74, 7.0), run(20, 5.0, 30)),
        pain = listOf(hipPain),
        observations = listOf(
            Observation("o1", "weight", 78.4, "kg", daysAgo(4), zone.id, Source(Origin.IMPORTED, "Health Connect", at = daysAgo(4))),
            Observation("o2", "sleep", 7.2, "h", daysAgo(1), zone.id, Source(Origin.IMPORTED, "Health Connect", at = daysAgo(1))),
        ),
    )

    private fun text(question: String, budget: Int = 4000) =
        AthleteContext.compose(question, sources, budget, now, zone)

    // -----------------------------------------------------------------------------------
    // Le socle : ce qui part toujours
    // -----------------------------------------------------------------------------------

    @Test fun `a question that names nothing still carries who you are`() {
        // Le cas exact de la demande : « Qu'est-ce que tu me conseilles aujourd'hui ? » doit
        // partir avec les objectifs, l'état actuel et les douleurs — sans que rien ne soit
        // réexpliqué. Avant ce cycle, le mode conversation envoyait la date et le message.
        val context = text("Qu'est-ce que tu me conseilles aujourd'hui ?")
        assertTrue(context.contains("23 km en 1h45"))
        assertTrue(context.contains("hanche gauche"))
        assertTrue(context.contains("sept derniers jours"))
    }

    @Test fun `an open pain travels even when the question never mentions it`() {
        val context = text("Quelle séance de course pour demain ?")
        assertTrue(context.contains("hanche gauche"))
        assertTrue(context.contains("pas d'impact"))
    }

    @Test fun `a resolved pain does not travel`() {
        val resolved = sources.copy(pain = listOf(hipPain.copy(status = "resolved")))
        assertFalse(AthleteContext.compose("j'ai mal ?", resolved, 4000, now, zone).contains("hanche"))
    }

    @Test fun `only the latest report per body zone travels`() {
        val many = sources.copy(pain = listOf(
            hipPain.copy(id = "p0", at = daysAgo(9), intensity = 8),
            hipPain,
        ))
        val context = AthleteContext.compose("j'ai mal à la hanche", many, 4000, now, zone)
        assertTrue(context.contains("intensité 4/10"))
        assertFalse("un ancien relevé ne doit pas coexister avec le dernier", context.contains("intensité 8/10"))
    }

    // -----------------------------------------------------------------------------------
    // Ce que la question réclame en plus
    // -----------------------------------------------------------------------------------

    @Test fun `a pace question brings the recent runs, a strength question does not`() {
        assertTrue(AthleteContext.topics("Si je suis à 6:00/km, combien de temps ?")
            .contains(ContextTopic.ENDURANCE))
        val context = text("Si actuellement je suis à 6:00/km, combien de temps pour m'en rapprocher ?")
        assertTrue(context.contains("Sorties récentes"))
        assertTrue("l'allure réelle doit être calculée depuis les séances", context.contains("/km"))
    }

    @Test fun `a fatigue question brings recovery data`() {
        assertTrue(AthleteContext.topics("je suis fatigué aujourd'hui").contains(ContextTopic.RECOVERY))
        assertTrue(text("Je suis fatigué aujourd'hui").contains("sommeil :"))
    }

    @Test fun `a measurement question brings the measurements`() {
        assertTrue(AthleteContext.topics("mon poids a changé ?").contains(ContextTopic.MEASUREMENTS))
        assertTrue(text("Est-ce que mon poids a changé ?").contains("poids :"))
    }

    @Test fun `the phrase from the recette is understood as pain, fatigue and planning`() {
        val topics = AthleteContext.topics(
            "Je suis fatigué aujourd'hui, j'ai mal à la hanche gauche et à l'épaule gauche " +
                "mais j'aimerais quand même m'entraîner."
        )
        assertTrue(topics.contains(ContextTopic.PAIN))
        assertTrue(topics.contains(ContextTopic.RECOVERY))
        assertTrue(topics.contains(ContextTopic.PLANNING))
    }

    // -----------------------------------------------------------------------------------
    // Le budget : compact, borné, et honnête sur ce qui n'a pas tenu
    // -----------------------------------------------------------------------------------

    @Test fun `the context stays inside its budget`() {
        listOf(200, 400, 800, 1500, 4000).forEach { budget ->
            val context = text("Qu'est-ce que tu me conseilles aujourd'hui ?", budget)
            assertTrue("budget $budget dépassé : ${context.length}", context.length <= budget)
        }
    }

    @Test fun `what did not fit is named, never silently dropped`() {
        // Un contexte amputé en silence fait raisonner le modèle sur une semaine vide et
        // présente le résultat comme complet : la version discrète du faux succès que ce
        // projet corrige partout ailleurs.
        val context = text("Je suis fatigué, j'ai mal, quelle séance aujourd'hui ?", 420)
        assertTrue(context.length <= 420)
        assertTrue(context.contains("Non joint faute de place"))
    }

    @Test fun `the most relevant slices survive the smallest budget`() {
        val context = text("J'ai mal à la hanche gauche, je peux courir ?", 420)
        assertTrue("la douleur ouverte doit survivre au budget le plus serré", context.contains("hanche"))
    }

    @Test fun `a budget too small for anything yields nothing rather than a stump`() {
        assertEquals("", text("et aujourd'hui ?", 40))
    }

    @Test fun `an empty journal says so instead of implying an empty week`() {
        val context = AthleteContext.compose(
            "qu'est-ce que tu me conseilles aujourd'hui ?", AthleteSources(), 4000, now, zone)
        assertTrue(context.contains("aucune séance enregistrée"))
    }

    // -----------------------------------------------------------------------------------
    // Ce que le contexte n'est pas
    // -----------------------------------------------------------------------------------

    @Test fun `the context never carries a prescription, only facts`() {
        // Le moteur déterministe décide ; le contexte décrit. Un contexte qui prescrit ferait
        // du modèle la source de vérité, ce que l'architecture interdit.
        val context = text("Qu'est-ce que tu me conseilles aujourd'hui ?")
        listOf("tu devrais", "je recommande", "il faut que", "prescription").forEach {
            assertFalse("le contexte ne doit pas prescrire : « $it »", context.lowercase().contains(it))
        }
    }

    @Test fun `measurements keep their provenance`() {
        assertTrue(text("mon poids ?").contains("source Health Connect"))
    }

    @Test fun `a paused goal is not presented as active`() {
        val paused = sources.copy(goals = listOf(goal.copy(status = GoalStatus.PAUSED)))
        assertFalse(AthleteContext.compose("mes objectifs ?", paused, 4000, now, zone)
            .contains("23 km en 1h45"))
    }

    @Test fun `effort travels on one scale, the engine's, and says when it was derived`() {
        // Envoyer tantôt un RPE, tantôt un RIR ferait raisonner le modèle sur deux échelles
        // inverses sans le lui dire. La relation est celle du moteur : RPE ≈ 10 − RIR.
        val set = SetResult(
            id = "s1", step = "st", exercise = "Tractions", block = Block.MAIN, ordinal = 1,
            at = daysAgo(2), load = Load(LoadKind.BODYWEIGHT), reps = 6, rir = 2,
        )
        val strength = sources.copy(
            activities = listOf(run(2, 0.0, 0).copy(distanceM = null, duration = null, sets = listOf(set)))
        )
        val context = AthleteContext.compose("quelle charge au squat ?", strength, 4000, now, zone)
        assertTrue(context.contains("effort 8/10"))
        assertTrue(context.contains("déduit du RIR"))
    }

    @Test fun `slices are ordered by relevance, most relevant first`() {
        val slices = AthleteContext.build("j'ai mal à la hanche", sources, now, zone)
        assertEquals(slices.map { it.weight }.sortedDescending(), slices.map { it.weight })
        assertTrue(slices.isNotEmpty())
    }
}

/**
 * Le profil voyage-t-il réellement jusqu'à la requête envoyée au modèle ?
 *
 * [AthleteContextTest] vérifie ce qui est construit ; ces tests vérifient ce qui est **envoyé**.
 * Les deux sont nécessaires : le cycle 0.38 avait un contexte correct côté extraction et une
 * requête de conversation qui n'en portait rien, et rien ne le signalait.
 */
class AthleteContextInRequestTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_764_000_000_000L
    private val profile = "PROFIL SPORTIF — Objectifs actifs\n - 23 km en 1h45 · échéance dans 60 j"

    @Test fun `the conversation request carries the profile`() {
        val request = assistantConversationRequest(
            "Qu'est-ce que tu me conseilles aujourd'hui ?", emptyList(), now, zone, 4000, profile)
        assertTrue(request.contains("profil"))
        assertTrue(request.contains("23 km en 1h45"))
    }

    @Test fun `an empty profile adds no empty field`() {
        val request = assistantConversationRequest("bonjour", emptyList(), now, zone, 4000, "")
        assertFalse(request.contains("profil"))
    }

    @Test fun `the conversation request never exceeds its budget, profile included`() {
        val long = (1..40).joinToString("\n") { "ligne de profil numéro $it, avec du détail" }
        val request = assistantConversationRequest(
            "et aujourd'hui ?", emptyList(), now, zone, 700, long)
        assertTrue("budget dépassé : ${request.length}", request.length <= 700)
    }

    @Test fun `history is dropped before the profile`() {
        // Perdre l'historique de conversation coûte moins cher que perdre ce que la personne
        // est : c'est ce que l'ordre de dégraissage doit refléter.
        val turns = (1..4).map {
            AssistantTurn(id = "t$it", conversation = "c", userText = "message $it ".repeat(30),
                answer = "réponse $it ".repeat(30), at = now, model = "test")
        }
        val request = assistantConversationRequest("et demain ?", turns, now, zone, 900, profile)
        assertTrue(request.length <= 900)
        assertTrue("le profil doit survivre à l'historique", request.contains("23 km en 1h45"))
    }

    @Test fun `the extraction request carries the profile alongside canonical identifiers`() {
        val goal = Goal("g1", "23 km en 1h45", null, "time", 6300.0, "s", 1.0, null,
            GoalStatus.ACTIVE, now, now)
        val request = AssistantOrchestrator.request(
            "je suis fatigué", listOf(goal), emptyList(), emptyList(), emptyList(), now, zone,
            4000, profile)
        assertTrue(request.contains("profil"))
        assertTrue(request.contains("canonical_goals"))
    }

    @Test fun `canonical identifiers outlive the profile when space runs out`() {
        // Sans identifiants canoniques, le modèle proposerait des écritures sur des objets
        // inexistants ; sans profil, il répond moins bien. Le second est sacrifié d'abord.
        val goal = Goal("g1", "23 km en 1h45", null, "time", 6300.0, "s", 1.0, null,
            GoalStatus.ACTIVE, now, now)
        val long = (1..60).joinToString("\n") { "ligne de profil numéro $it, avec du détail" }
        val request = AssistantOrchestrator.request(
            "je suis fatigué", listOf(goal), emptyList(), emptyList(), emptyList(), now, zone,
            700, long)
        assertTrue(request.length <= 700)
        assertTrue(request.contains("canonical_goals"))
    }
}
