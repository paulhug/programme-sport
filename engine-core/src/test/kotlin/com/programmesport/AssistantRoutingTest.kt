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

    @Test fun onlineReadyMeansTheCloudAnswersAndThePhoneStaysCold() {
        val d = AssistantRouting.decide(facts())
        assertEquals(Responder.ONLINE, d.responder); assertFalse(d.prewarmPhone); assertTrue(d.phoneAsSafetyNet)
    }

    @Test fun eachMissingConditionHandsTheTurnToThePhoneAtOnce() {
        val cases = mapOf(
            facts(enabled = false) to Why.OFF_SWITCH,
            facts(mistral = false, claude = false) to Why.NO_KEY,
            facts(network = false) to Why.NO_NETWORK,
            facts(mb = full, cb = full) to Why.CEILINGS_REACHED,
        )
        for ((f, why) in cases) {
            val d = AssistantRouting.decide(f)
            assertEquals(why.name, Responder.PHONE, d.responder); assertEquals(why, d.why); assertTrue(d.prewarmPhone)
        }
    }

    @Test fun oneProviderWithMarginIsEnough() {
        assertEquals(Responder.ONLINE, AssistantRouting.decide(facts(mb = full)).responder)
        assertEquals(Responder.ONLINE, AssistantRouting.decide(facts(claude = false, cb = full)).responder)
        assertEquals("un plafond ouvert sans clé ne compte pas", Responder.PHONE,
            AssistantRouting.decide(facts(mistral = false, mb = open, cb = full)).responder)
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
}
