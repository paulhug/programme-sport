package com.programmesport

import com.programmesport.AssistantRouting.Facts
import com.programmesport.AssistantRouting.Responder
import com.programmesport.AssistantRouting.Why
import org.junit.Assert.*
import org.junit.Test

/** DIRECTION-IA §10 — la matrice « qui répond » : une seule décision, jamais deux moteurs à la fois. */
class AssistantRoutingTest {
    private val open = CloudRouting.Budget(true, 0.2)
    private val full = CloudRouting.Budget(false, 1.0)
    private fun facts(enabled: Boolean = true, mistral: Boolean = true, claude: Boolean = true, network: Boolean = true,
                      mb: CloudRouting.Budget = open, cb: CloudRouting.Budget = open, phone: Boolean = true) =
        Facts(enabled, mistral, claude, network, mb, cb, phone)

    /** V1.1 lot 2 : en Auto, le téléphone d'abord — gratuit, hors ligne — même quand l'IA en ligne est prête. */
    @Test fun autoPrefersTheInstalledPhoneModelEvenWhenOnlineIsReady() {
        val d = AssistantRouting.decide(facts())
        assertEquals(Responder.PHONE, d.responder); assertEquals(Why.LOCAL_FIRST, d.why); assertTrue(d.prewarmPhone); assertFalse(d.phoneAsSafetyNet)
    }

    @Test fun withoutPhoneModelOnlineReadyAnswersAndThePhoneStaysCold() {
        val d = AssistantRouting.decide(facts(phone = false))
        assertEquals(Responder.ONLINE, d.responder); assertFalse(d.prewarmPhone); assertFalse(d.phoneAsSafetyNet)
    }

    @Test fun eachMissingConditionWithoutPhoneModelLeavesTheEngineAlone() {
        val cases = mapOf(
            facts(enabled = false, phone = false) to Why.OFF_SWITCH,
            facts(mistral = false, claude = false, phone = false) to Why.NO_KEY,
            facts(network = false, phone = false) to Why.NO_NETWORK,
            facts(mb = full, cb = full, phone = false) to Why.CEILINGS_REACHED,
        )
        for ((f, why) in cases) {
            val d = AssistantRouting.decide(f)
            assertEquals(why.name, Responder.ENGINE_ONLY, d.responder); assertEquals(why, d.why); assertFalse(d.prewarmPhone)
        }
    }

    @Test fun oneProviderWithMarginIsEnough() {
        assertEquals(Responder.ONLINE, AssistantRouting.decide(facts(mb = full, phone = false)).responder)
        assertEquals(Responder.ONLINE, AssistantRouting.decide(facts(claude = false, cb = full, phone = false)).responder)
        assertEquals("un plafond ouvert sans clé ne compte pas", Responder.ENGINE_ONLY,
            AssistantRouting.decide(facts(mistral = false, mb = open, cb = full, phone = false)).responder)
    }

    @Test fun withoutAnyModelTheEngineAnswersAloneAndNothingIsPrewarmed() {
        val d = AssistantRouting.decide(facts(network = false, phone = false))
        assertEquals(Responder.ENGINE_ONLY, d.responder); assertEquals(Why.NO_NETWORK, d.why); assertFalse(d.prewarmPhone)
        assertEquals(Responder.ONLINE, AssistantRouting.decide(facts(phone = false)).responder)
    }

    @Test fun aForcedProviderNeverBorrowsAnotherProviderOrThePhone() {
        for (choice in listOf(AssistantRouting.Choice.MISTRAL, AssistantRouting.Choice.CLAUDE)) {
            val missing = if (choice == AssistantRouting.Choice.MISTRAL) facts(mistral = false) else facts(claude = false)
            assertEquals(Responder.ENGINE_ONLY, AssistantRouting.decide(missing.copy(choice = choice)).responder)
            for ((f, why) in listOf(facts(enabled = false) to Why.OFF_SWITCH, facts(network = false) to Why.NO_NETWORK,
                facts(mb = full, cb = full) to Why.CEILINGS_REACHED)) {
                val decision = AssistantRouting.decide(f.copy(choice = choice))
                assertEquals(Responder.ENGINE_ONLY, decision.responder); assertEquals(why, decision.why)
                assertFalse(decision.prewarmPhone); assertFalse(decision.phoneAsSafetyNet)
            }
            val online = AssistantRouting.decide(facts().copy(choice = choice))
            assertEquals(Responder.ONLINE, online.responder); assertFalse(online.phoneAsSafetyNet)
        }
    }

    @Test fun phoneAndApplicationChoicesNeverStartOnlineOrPrewarm() {
        val phone = AssistantRouting.decide(facts().copy(choice = AssistantRouting.Choice.PHONE))
        assertEquals(Responder.PHONE, phone.responder); assertFalse(phone.prewarmPhone)
        assertEquals(Responder.ENGINE_ONLY, AssistantRouting.decide(facts(phone = false).copy(choice = AssistantRouting.Choice.PHONE)).responder)
        assertEquals(Responder.ENGINE_ONLY, AssistantRouting.decide(facts().copy(choice = AssistantRouting.Choice.ENGINE)).responder)
    }

    @Test fun autoSendsToolRequestsOnlineAndKeepsConversationOnThePhone() {
        val phone = facts(phone = true)
        // Conversation, explication, coaching : le téléphone, gratuit.
        assertEquals(Responder.PHONE, AssistantRouting.decide(phone.copy(needsTools = AssistantRouting.needsTools("Explique-moi la VMA"))).responder)
        // Itinéraire, lieu, trek : l'IA en ligne, qui seule sait appeler les outils.
        for (q in listOf("Propose-moi une boucle de 10 km", "Prépare un trek de 3 jours", "Trouve une piste d'athlétisme près de moi", "Quelle météo demain ?"))
            assertEquals(q, Responder.ONLINE, AssistantRouting.decide(phone.copy(needsTools = AssistantRouting.needsTools(q))).responder)
        // Sans réseau ou sans budget, la demande reste sur le téléphone (et sur le planificateur sans modèle).
        assertEquals(Responder.PHONE, AssistantRouting.decide(phone.copy(network = false, needsTools = true)).responder)
        assertEquals(Responder.PHONE, AssistantRouting.decide(facts(phone = true, mb = full, cb = full).copy(needsTools = true)).responder)
        // Un choix explicite du téléphone reste respecté.
        assertEquals(Responder.PHONE, AssistantRouting.decide(facts(phone = true).copy(choice = AssistantRouting.Choice.PHONE, needsTools = true)).responder)
    }
}
