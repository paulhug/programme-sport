package com.programmesport.experience.outdoor

import com.programmesport.outing.OutingPersistence
import org.junit.Assert.*
import org.junit.Test

class AtomicOutdoorRecoveryTest {
    private class Disk : OutingPersistence {
        val data = linkedMapOf<String, List<String>>()
        var fail: String? = null
        override fun ids() = data.keys.toList()
        override fun lines(id: String) = data[id] ?: emptyList()
        override fun append(id: String, line: String) { data[id] = lines(id) + line }
        override fun delete(id: String) = data.remove(id) != null
        override fun importAbsent(id: String, lines: List<String>) {
            if (id == fail) throw java.io.IOException("injected disk failure")
            check(id !in data); data[id] = lines
        }
    }
    @Test fun secondSaveCannotDestroyTheOnlyStageAfterVisiblePublicationFailed() {
        val disk = Disk(); val id = "xu-e-abcdefgh"
        AtomicOutdoorDocuments.publish(disk, id, listOf("old"), true)
        disk.fail = id
        assertTrue(runCatching { AtomicOutdoorDocuments.publish(disk, id, listOf("accepted stage"), true) }.isFailure)
        assertFalse(id in disk.ids())
        assertEquals(listOf("accepted stage"), disk.lines(AtomicOutdoorDocuments.stageId(id)))
        assertTrue(runCatching { AtomicOutdoorDocuments.publish(disk, id, listOf("later"), true) }.isFailure)
        assertEquals(listOf("accepted stage"), disk.lines(AtomicOutdoorDocuments.stageId(id)))
        disk.fail = null
        AtomicOutdoorDocuments.recover(disk)
        assertEquals(listOf("accepted stage"), disk.lines(id))
        AtomicOutdoorDocuments.publish(disk, id, listOf("later"), true)
        assertEquals(listOf("accepted stage"), disk.lines("xu-z-$id"))
        assertEquals(listOf("later"), disk.lines(id))
    }
    @Test fun firstSaveFailureDoesNotCreateAnEmptyVisibleDocument() {
        val disk = Disk(); val id = "xu-p-abcdefgh"
        disk.fail = AtomicOutdoorDocuments.stageId(id)
        assertTrue(runCatching { AtomicOutdoorDocuments.publish(disk, id, listOf("photo"), true) }.isFailure)
        assertTrue(disk.ids().isEmpty())
    }
}
