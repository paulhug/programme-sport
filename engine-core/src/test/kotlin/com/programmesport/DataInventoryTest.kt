package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class DataInventoryTest {

    private fun entry(kind: String, id: String = kind, deleted: Boolean = false) =
        Entry(id, id, kind, 1L, 1L, "Europe/Paris", "{}", deleted = deleted)

    @Test fun `no category claims the settings, which a selective erase must never touch`() {
        // Les effacer déconnecterait les intégrations et remettrait les garde-fous à leurs
        // valeurs par défaut sans que personne ne l'ait demandé.
        DataInventory.categories.forEach { assertFalse(it.id, "settings" in it.kinds) }
    }

    @Test fun `no kind belongs to two categories`() {
        val all = DataInventory.categories.flatMap { it.kinds }
        assertEquals(all.size, all.distinct().size)
    }

    @Test fun `every kind the application writes belongs to a category or is preserved`() {
        // Le point de ce test : un `kind` ajouté demain et oublié ici serait effacé sans être
        // annoncé, ou conservé sans qu'on le sache. Les deux sont des défauts.
        val written = listOf(
            "goal", "goal_program", "activity", "raw_activity", "session", "decision",
            "observation", "pain", "test", "benchmark", "assessment_battery", "battery_result_link", "sport_engagement", "route", "equipment",
            "assistant_turn", "conversation_meta", "settings", "sync_run",
        ).map { entry(it) }
        assertEquals(emptySet<String>(), DataInventory.uncategorisedKinds(written))
    }

    @Test fun `an unknown kind is reported rather than silently ignored`() {
        assertEquals(setOf("nouveau_truc"), DataInventory.uncategorisedKinds(listOf(entry("nouveau_truc"))))
    }

    @Test fun `counts ignore tombstoned entries`() {
        val entries = listOf(entry("goal", "g1"), entry("goal", "g2", deleted = true), entry("pain", "p1"))
        val byId = DataInventory.counts(entries).associate { (category, n) -> category.id to n }
        assertEquals(1, byId["goals"])
        assertEquals(1, byId["measures"])
        assertEquals(0, byId["routes"])
        assertEquals(2, DataInventory.totalErasable(entries))
    }

    @Test fun `every category says what is lost and what is kept`() {
        DataInventory.categories.forEach {
            assertTrue(it.id, it.consequence.length in 30..400)
            assertTrue(it.id, it.title.isNotBlank())
            assertTrue(it.id, it.kinds.isNotEmpty())
        }
    }
}
