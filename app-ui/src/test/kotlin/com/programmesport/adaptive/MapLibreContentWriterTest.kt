package com.programmesport.adaptive

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class MapLibreContentWriterTest {
    private fun name(index:Int)=index.toString(16).padStart(64,'0')+".tile"
    @Test fun effectiveCapacityExceedsOldEntryCeilingWithoutRepeatedDirectoryScans() {
        val root=Files.createTempDirectory("SYNTHETIC-content-index-").toFile()
        try {
            val writer=MapLibreContentWriter(root,500L*1024*1024,MapLibreContentWriter.DEFAULT_ENTRIES)
            repeat(2055) {assertTrue(writer.write(File(root,name(it)),ByteArray(16)))}
            val before=writer.stats()
            val reopened=MapLibreContentWriter(root,500L*1024*1024,MapLibreContentWriter.DEFAULT_ENTRIES)
            val start=System.nanoTime()
            repeat(20) {assertTrue(reopened.write(File(root,name(3000+it)),ByteArray(16)))}
            val after=reopened.stats()
            println("SYNTHETIC content index: entries=${after.entries}, warm20ns=${System.nanoTime()-start}, scans=${after.indexScans}, inspections=${after.entryInspections}, evictions=${after.evictionChecks}")
            assertEquals(2075,after.entries)
            assertEquals(1L,after.indexScans)
            assertEquals(before.entryInspections,after.entryInspections)
            assertEquals(0L,after.evictionChecks)
        } finally {root.deleteRecursively()}
    }
    @Test fun compareWarmWritesAgainstThePreviousDirectoryScanningWriterOnALongFixture() {
        val root=Files.createTempDirectory("SYNTHETIC-content-benchmark-").toFile()
        try {
            val old=File(root,"old").also {it.mkdir()};val indexed=File(root,"indexed").also {it.mkdir()}
            val bytes=ByteArray(1024)
            repeat(3000) {File(old,name(it)).writeBytes(bytes);File(indexed,name(it)).writeBytes(bytes)}
            val legacy=com.programmesport.MapDiskCache(old,500L*1024*1024,32768)
            val current=MapLibreContentWriter(indexed,500L*1024*1024,32768)
            assertTrue(current.write(File(indexed,name(3000)),bytes)) // One startup index scan.
            val inspections=current.stats().entryInspections
            val before=System.nanoTime()
            repeat(20) {assertTrue(legacy.write(File(old,name(4000+it)),bytes))}
            val oldNs=System.nanoTime()-before
            val after=System.nanoTime()
            repeat(20) {assertTrue(current.write(File(indexed,name(4000+it)),bytes))}
            val currentNs=System.nanoTime()-after
            println("SYNTHETIC 3000-entry cache warm20: oldNs=$oldNs indexedNs=$currentNs startupInspections=$inspections")
            assertEquals(3000L,inspections)
            assertEquals(inspections,current.stats().entryInspections)
            assertEquals(1L,current.stats().indexScans)
            // Timing is reported, never used as a flaky host/device performance oracle.
        } finally {root.deleteRecursively()}
    }
    @Test fun replacementAndEvictionRespectBothBudgetsAndRejectSymlinkTargets() {
        val root=Files.createTempDirectory("SYNTHETIC-content-budget-").toFile()
        try {
            val writer=MapLibreContentWriter(root,12,2)
            assertTrue(writer.write(File(root,name(1)),ByteArray(6)))
            assertTrue(writer.write(File(root,name(2)),ByteArray(6)))
            assertTrue(writer.write(File(root,name(1)),ByteArray(6)))
            assertEquals(2,writer.stats().entries)
            assertTrue(writer.write(File(root,name(3)),ByteArray(8)))
            assertTrue(writer.stats().bytes<=12)
            assertTrue(writer.stats().entries<=2)
            val victim=File(root,name(4))
            Files.createSymbolicLink(victim.toPath(),File(root,name(3)).toPath())
            assertFalse(writer.write(victim,byteArrayOf(1)))
            assertTrue(writer.stats().evictionChecks<=MapLibreContentWriter.MAX_EVICTIONS_PER_WRITE)
        } finally {root.deleteRecursively()}
    }
}
