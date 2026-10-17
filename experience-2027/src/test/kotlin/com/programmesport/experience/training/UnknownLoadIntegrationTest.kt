package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class UnknownLoadIntegrationTest {
    @Test fun unknownMachineRequiresExplicitPhysicalLoadAndCanBeReopened() {
        val step = Step("s", "chest_press", Block.MAIN, sets = 2, reps = 8, rest = 60, instruction = "Test", purpose = "Test",
            load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "machine"))
        val inventory = listOf(Equipment("machine", "Machine", LoadKind.MACHINE))
        val draft = SetDraft.seed(step, 1, null).resolveEquipment(inventory)
        assertEquals(LoadKind.MACHINE, draft.load.kind)
        assertNull(draft.load.kg)
        assertNull(draft.build("r", 1L))
        val performed = draft.withLoad(12.5).build("r", 1L)!!
        val encoded = Codec.json.encodeToString(SetResult.serializer(), performed)
        val reopened = Codec.json.decodeFromString(SetResult.serializer(), encoded)
        assertEquals(12.5, reopened.load.kg!!, 0.0)
        val next = SetDraft.seed(step, 2, reopened).resolveEquipment(inventory)
        assertEquals(reopened.load, next.load)
        assertTrue(next.loadFromPrevious)
    }

    @Test fun equipmentConventionAndUnknownTareArePreserved() {
        for (kind in listOf(LoadKind.PAIR, LoadKind.OBJECT, LoadKind.BAR_TOTAL, LoadKind.MACHINE)) {
            val step = Step("s", "exercise", Block.MAIN, sets = 1, reps = 8, rest = 60, instruction = "Test", purpose = "Test",
                load = Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "gear"))
            val draft = SetDraft.seed(step, 1, null).resolveEquipment(listOf(Equipment("gear", "Gear", kind)))
            assertEquals(if (kind == LoadKind.BAR_TOTAL) LoadKind.ADDED_UNKNOWN_TARE else kind, draft.load.kind)
            assertNull(draft.load.kg)
            assertNull(draft.build("r", 1L))
        }
    }
}
