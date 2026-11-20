package com.programmesport.regional

import com.programmesport.MapBounds
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class DemModuleSourceTest {
    @Test fun coveringModuleGivesALocalPmtilesUrlAndEverythingElseStaysNull() {
        val file = Files.createTempFile("dem-source", ".pmtiles").toFile()
        try {
            val chamonix = InstalledDem("chamonix-relief", 6.80, 45.85, 6.95, 45.98, 0, 12, file)
            // Vue entièrement dans l'emprise : URL locale.
            assertEquals("pmtiles://" + file.absolutePath,
                demSourceFor(MapBounds(6.85, 45.90, 6.90, 45.95), listOf(chamonix)))
            // Vue plus grande que l'emprise, hors emprise ou aucune installation : null.
            assertNull(demSourceFor(MapBounds(6.0, 45.0, 7.0, 46.0), listOf(chamonix)))
            assertNull(demSourceFor(MapBounds(7.5, 45.9, 7.6, 45.95), listOf(chamonix)))
            assertNull(demSourceFor(MapBounds(6.85, 45.90, 6.90, 45.95), emptyList()))
            assertNull(demSourceFor(MapBounds(6.85, 45.90, 6.90, 45.95), listOf(chamonix.copy(file = file, north = 45.5))))
            assertNull(demSourceFor(MapBounds(Double.NaN, 45.90, 6.90, 45.95), listOf(chamonix)))
            // Plusieurs modules : le premier de la liste qui couvre toute la vue gagne.
            val alps = InstalledDem("alpes", 5.0, 43.5, 12.0, 48.0, 0, 12, Files.createTempFile("dem-alps", ".pmtiles").toFile())
            try {
                assertEquals("pmtiles://" + alps.file.absolutePath,
                    demSourceFor(MapBounds(6.85, 45.90, 6.90, 45.95), listOf(alps, chamonix)))
                assertEquals("pmtiles://" + chamonix.file.absolutePath,
                    demSourceFor(MapBounds(6.85, 45.90, 6.90, 45.95), listOf(chamonix, alps)))
            } finally { alps.file.delete() }
        } finally { file.delete() }
    }
}
