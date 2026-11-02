package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35LegacyMethods
import org.junit.Assert.*
import org.junit.Test

/** CW039 uses only the approved C2 families and a person's confirmed protocol; no intent hint or frontend parser. */
class CW039ProtocolChoicesTest {
    private val pack = ContentPack.load()
    private val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
        Settings(timeZoneId = "UTC", coachMaxMinutes = 60))), 1_800_000_000_000L, "synthetic-cw039", false)
    private fun repetitions(text: String) = AmbitionProtocols.catalogue(facts, text)
        .single { it.requirement.selection.capacityId == "muscle.strength_endurance" }
    private fun choose(text: String, protocolId: String): CapacitySelection {
        val question = repetitions(text)
        val p = question.options.single { it.protocol.id == protocolId }.protocol
        val c = AmbitionProtocols.configure(text, pack, listOf(AmbitionProtocolChoice(question.requirement.id,
            p.id, p.version, mapOf("description" to "SYNTHETIC · conditions confirmées"))))
        return AmbitionProtocols.selections(text, pack, c).getValue(question.requirement.id)
    }

    @Test fun genericRepetitionNeedsOfferPushupAndDipsEquallyWithoutAnyDefault() {
        for (text in listOf("Je veux faire 20 pompes.", "Je veux faire 12 dips.")) {
            val q = repetitions(text)
            assertEquals(emptyMap<String, String>(), q.requirement.selection.facets)
            assertEquals(setOf("pushup_max", "pushup_120", "dips_max"), q.options.filter { option -> D35LegacyMethods.bindings.any { D35LegacyMethods.supports(option.protocol, it) } }.map { it.protocol.id }.toSet())
            assertNull(q.selected)
            assertTrue(AmbitionProtocols.selections(text, pack, null).isEmpty())
            assertTrue(q.options.filter { it.protocol.id in setOf("pushup_max", "pushup_120", "dips_max") }.all { it.conditionKeys == setOf("description") })
        }
    }

    @Test fun anExplicitProtocolChoiceDefinesTheNamedScopeWithoutChangingTheRepetitionTarget() {
        val text = "Je veux faire 20 pompes."
        val q = repetitions(text)
        assertEquals("20", q.requirement.target!!.value)
        val pushup = choose(text, "pushup_max")
        val dips = choose(text, "dips_max")
        assertEquals("muscle.strength_endurance:pushup_repetitions", pushup.scopeId)
        assertEquals("muscle.strength_endurance:dips_repetitions", dips.scopeId)
        assertNotNull(D35LegacyMethods.descriptor(pushup)); assertNotNull(D35LegacyMethods.descriptor(dips))
        assertEquals(q.requirement.target, repetitions(text).requirement.target)
        assertTrue(facts.journal.tests.isEmpty()); assertTrue(facts.journal.input.activities.isEmpty())
    }

    @Test fun verticalRepetitionsNeverOfferPushupOrDipsAndFirstPullupRemainsDistinct() {
        val text = "Je veux faire 15 tractions strictes."
        val q = repetitions(text)
        assertEquals(mapOf("pattern" to "vertical"), q.requirement.selection.facets)
        assertEquals(listOf("pullup_max"), q.options.map { it.protocol.id })
        assertEquals("muscle.strength_endurance:pullup_repetitions", choose(text, "pullup_max").scopeId)
        for (phrase in listOf("Je veux faire ma première traction.", "Je veux faire 1 traction stricte.")) {
            val first = AmbitionProtocols.catalogue(facts, phrase)
                .single { it.requirement.selection.capacityId == "muscle.pull_strength" }
            assertTrue(first.options.isNotEmpty())
            assertTrue(first.options.all { it.conditionKeys == setOf("grip_category", "strict", "kipping") })
            assertTrue(first.options.all { it.measureLabelFr == null })
            first.requirement.target?.let { assertEquals("reps", it.unit); assertEquals("1", it.value) }
        }
    }

    @Test fun partialUnknownAndStaleChoicesDoNotAcquireAScopeOrInventAMeasurement() {
        val text = "Je veux faire 12 dips."
        val q = repetitions(text)
        val p = q.options.single { it.protocol.id == "dips_max" }.protocol
        for (choice in listOf(AmbitionProtocolChoice(q.requirement.id),
            AmbitionProtocolChoice(q.requirement.id, p.id, p.version, mapOf("description" to null)))) {
            val cfg = AmbitionProtocols.configure(text, pack, listOf(choice))
            assertNull(AmbitionProtocols.selections(text, pack, cfg).getValue(q.requirement.id).scopeId)
        }
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.configure(text, pack,
            listOf(AmbitionProtocolChoice(q.requirement.id, p.id, "future", mapOf("description" to "SYNTHETIC")))) }
        assertTrue(facts.journal.tests.isEmpty())
    }
}
