package com.programmesport.regional

import com.programmesport.GeoPoint
import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class RegionalMapDeletionIoTest {
    @Test fun aNonemptyUnexpectedDirectoryCannotBeReportedAsACompletedDeletion() {
        val root=Files.createTempDirectory("SYNTHETIC-delete-io-test-").toFile()
        try {
            val store=RegionalMapStore(root)
            val card=RegionalAtlas.Card("synthetic-delete-io","SYNTHETIC",6.96,45.79,6.99,45.82,
                "ODbL-1.0","SYNTHETIC OpenStreetMap attribution","2026-10-15T00:00:00Z","Synthetic deletion probe")
            val bytes=RegionalAtlas.build(card,listOf(RegionalAtlas.Line("roads","residential","SYNTHETIC",
                listOf(GeoPoint(45.800,6.970),GeoPoint(45.801,6.972)))),emptyList(),14..14)
            store.publish(bytes,card)
            assertEquals(RegionalMapStore.Presence.READY,store.presence(card.slug))
            val obstruction=File(root,"${card.slug}/unexpected-nonempty-directory").apply {mkdir()}
            val marker=File(obstruction,"synthetic-only.txt").apply {writeText("SYNTHETIC")}
            try {
                store.delete(card.slug)
                fail("A failed filesystem removal must be reported")
            } catch(failure:IOException) {
                assertEquals("La région n’a pas pu être retirée.",failure.message)
            }
            assertTrue(marker.isFile)
            assertEquals("SYNTHETIC",marker.readText())
        } finally {root.deleteRecursively()}
    }
}
