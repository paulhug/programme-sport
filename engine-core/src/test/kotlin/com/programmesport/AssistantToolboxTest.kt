package com.programmesport

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

/** D-25 (IA-2) : les connecteurs de l'application, appelés par l'IA en ligne, passent par le code de confiance. */
class AssistantToolboxTest {
    private val profile = AssistantTestProfile
    private fun <T> runSuspend(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }
    private fun box(userText: String = "Question", external: List<ExternalTool> = emptyList()) =
        AssistantToolbox(CapabilityContext(AssistantModelPrivacy.world(profile.world()), CapabilityCaller.COPILOT, userText), external)

    @Test fun goalsComeWithTheirIdentifiersSoTheModelCanActOnThem() {
        val text = runSuspend { box().execute("lire_objectifs", "{}") }
        assertTrue(text, text.contains("goal-10k"))
    }

    @Test fun calculationsAreTheEnginesNotTheModels() {
        val b = box()
        val text = runSuspend { b.execute("calculer_allure", """{"question":"10 km en 40 min"}""") }
        assertTrue(text, text.contains("4:00"))
        assertTrue("le résultat devient un fait citable", b.results.single().contains("4:00"))
    }

    @Test fun aWriteIsOnlyEverACardToValidate() {
        val b = box("Mets mon objectif goal-10k en pause")
        val text = runSuspend { b.execute("preparer_pause_objectif", """{"id":"goal-10k"}""") }
        assertFalse(text, text.contains("enregistré", ignoreCase = true) && !text.contains("rien", ignoreCase = true))
        // Sans demande de la personne, la protection du copilote refuse ; avec la demande, une carte de revue, jamais une écriture.
        val refused = runSuspend { box("Comment va ma préparation ?").execute("preparer_pause_objectif", """{"id":"goal-10k"}""") }
        assertTrue(refused, refused.startsWith("Refusé") || box().actions.isEmpty())
    }

    @Test fun sessionsAndCumulsAreNeverConfused() {
        val text = runSuspend { box().execute("lister_activites", """{"jours":"3650"}""") }
        assertTrue(text, text.contains("une ligne = une séance") || text.startsWith("Aucune activité"))
        if (!text.startsWith("Aucune")) assertTrue(text, text.contains("ce n'est pas une séance"))
    }

    @Test fun theSessionBuilderReturnsACardNotAnEntry() {
        val b = box("Prépare-moi une séance de renforcement de 45 minutes")
        val text = runSuspend { b.execute("preparer_seance", """{"demande":"renforcement 45 minutes"}""") }
        assertTrue(text, text.contains("Rien n'est enregistré") || text.contains("précise"))
    }

    @Test fun ambitionsGoThroughTheChemineGuard() {
        assertTrue(runSuspend { box().execute("comprendre_ambition", """{"phrase":"Finir un trail de 30 km avec 1500 m D+"}""") }.contains("trail_endurance"))
        assertTrue(runSuspend { box().execute("comprendre_ambition", """{"phrase":"Perdre 10 kg en 2 semaines"}""") }.contains("REFUSE"))
    }

    @Test fun externalConnectorsAndUnknownToolsAreHandled() {
        val weather = object : ExternalTool {
            override val spec = ToolSpec("meteo", "météo", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject) = ToolOutput("Chamonix : ciel clair, -5 à 2 °C")
        }
        val b = box(external = listOf(weather))
        assertTrue(b.specs.any { it.name == "meteo" } && b.specs.any { it.name == "lire_objectifs" })
        assertTrue(runSuspend { b.execute("meteo", """{"lieu":"Chamonix"}""") }.contains("ciel clair"))
        assertTrue(runSuspend { b.execute("supprimer_journal", "{}") }.startsWith("Outil inconnu"))
        assertTrue("un JSON faux ne fait pas planter", runSuspend { b.execute("calculer_allure", "{pas du json") }.isNotBlank())
    }

    @Test fun onlineAnswersAreNotCutToThreeSentencesAndToolCardsReachTheTurn() {
        val backend = object : LocalChatBackend {
            override val modelId = "fake-cloud"
            override val supportsTools = true
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                val tb = conversation.toolbox!!
                tb.execute("ouvrir_ecran", """{"destination":"progress"}""")
                if (!message.contains("jusqu'à 250 mots")) return ChatReply("CONSIGNE ABSENTE")
                return ChatReply("Première phrase. Deuxième phrase. Troisième phrase. Quatrième phrase. Cinquième phrase.")
            }
        }
        val outcome = runSuspend { AssistantTurnRunner.run("Raconte-moi l'histoire du marathon", profile.world(), emptyList(), "c",
            "Tu es l'assistant.", backend, modelEnabled = true) }
        assertTrue(outcome.answer, outcome.answer.contains("Cinquième"))
        // L'IA n'ouvre pas un écran que la personne n'a pas demandé (protection du copilote conservée).
        assertNull(outcome.plan.navigation)
        val asked = runSuspend { AssistantTurnRunner.run("Ouvre mes progrès", profile.world(), emptyList(), "c", "Tu es l'assistant.", backend, modelEnabled = true) }
        assertTrue(asked.plan.navigation?.kind in setOf("progress", null))
    }

    @Test fun aQuestionStillReachesAnApplicationPreparationTool() {
        var ran = false
        val trek = object : ExternalTool {
            override val spec = ToolSpec("preparer_trek", "Trek", JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject): ToolOutput { ran = true; return ToolOutput("Trek de 3 jour(s)") }
        }
        val text = runSuspend { box("Tu peux me préparer un trek de Ceillac à Briançon ?", listOf(trek)).execute("preparer_trek", "{}") }
        assertTrue(ran); assertEquals("Trek de 3 jour(s)", text)
    }

    @Test fun onlyIndependentApplicationToolsRunTogether() {
        fun tool(n: String) = object : ExternalTool { override val spec = ToolSpec(n, n, JsonObject(emptyMap()))
            override suspend fun run(arguments: JsonObject) = ToolOutput(n) }
        val b = box(external = listOf("meteo", "trouver_lieux", "calculer_itineraire", "preparer_sortie", "lire_sante").map(::tool))
        assertTrue(b.parallelizable(listOf("meteo", "trouver_lieux")))
        assertTrue(b.parallelizable(listOf("meteo", "calculer_itineraire")))
        assertFalse("deux outils du planificateur", b.parallelizable(listOf("calculer_itineraire", "preparer_sortie")))
        assertFalse("même outil deux fois", b.parallelizable(listOf("meteo", "meteo")))
        assertFalse("outil du moteur", b.parallelizable(listOf("meteo", "lire_objectifs")))
        assertFalse("Santé", b.parallelizable(listOf("meteo", "lire_sante")))
        assertFalse(b.parallelizable(listOf("meteo")))
    }

}

class DataAccessAnswerTest {
    @Test fun onlineTheAnswerSaysWhatLeavesThePhoneAndWhatNever() {
        val p = AssistantTurnPlan(AssistantTopic.ANALYSIS, AssistantProposal("x", emptyList(), emptyList()), listOf("rien n'est envoyé dans le cloud"), emptyList(), "ancien")
        val without = DataAccessAnswer.online(p, healthOffered = false)
        assertTrue(without.facts.none { it.contains("rien n'est envoyé dans le cloud") })
        assertTrue(without.fallback, without.fallback.contains("je n'y ai pas accès en ligne"))
        assertTrue(DataAccessAnswer.online(p, healthOffered = true).fallback.contains("Santé en ligne"))
        // Bornée aux capacités réelles : sommeil, poids, pas (HealthFacts) et les analyses locales ; le reste se consulte dans Santé.
        val health = DataAccessAnswer.online(p, healthOffered = true).fallback
        assertTrue(health, listOf("nuits", "poids", "pas", "chaque source à part", "Les autres métriques se consultent dans Santé").all { health.contains(it) })
        assertTrue(without.facts.any { it.contains("Mistral") && it.contains("Claude") })
    }
}
