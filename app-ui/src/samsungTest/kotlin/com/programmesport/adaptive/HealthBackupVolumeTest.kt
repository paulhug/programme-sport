package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Sampled heap is a JVM observation, not a simultaneous allocation proof or Galaxy measurement. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthBackupVolumeTest {
    @Test fun twentyThousandSourcesRestoreExactlyAndCancellationLeavesNoPartialData() {
        val source=SyntheticHealthDatabase();val target=SyntheticHealthDatabase()
        val archive=Files.createTempFile("synthetic-volume-",".pshealth").toFile()
        val spool=Files.createTempFile("synthetic-volume-spool-",".enc").toFile()
        val password="SYNTHETIC volume phrase only".toCharArray()
        val peak=AtomicLong();val sampler=Executors.newSingleThreadScheduledExecutor()
        fun heap()=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory()
        try {
            val records=(0 until 20_000).map { n->EpisodeFixtures.record(n).let { raw->
                // A multi-year history is represented by source measurement time, not arrival order.
                raw.copy(time=MeasureTime(EpisodeFixtures.t.minusSeconds(n.toLong()*7200).toString()))
            } }
            source.data.confirm(EpisodeFixtures.put(source.data,records).id,true)
            val before=heap();peak.set(before)
            sampler.scheduleAtFixedRate({ peak.accumulateAndGet(heap(),::maxOf) },0,10,TimeUnit.MILLISECONDS)
            val exportStart=System.nanoTime()
            val inventory=archive.outputStream().use { HealthPortableStore.export(source.data,it,spool,password) }
            val exportMillis=(System.nanoTime()-exportStart)/1_000_000
            assertEquals(20_000,inventory.revisions)
            var checks=0
            assertThrows(java.util.concurrent.CancellationException::class.java) {
                archive.inputStream().use { HealthPortableStore.restore(target.data,it,password,true) {
                    if(++checks==3)throw java.util.concurrent.CancellationException("SYNTHETIC")
                } }
            }
            assertEquals(0,target.helper.writableDatabase.query("SELECT COUNT(*) FROM revisions").use { it.moveToFirst();it.getInt(0) })
            val restoreStart=System.nanoTime()
            val report=archive.inputStream().use { HealthPortableStore.restore(target.data,it,password,true) }
            val restoreMillis=(System.nanoTime()-restoreStart)/1_000_000
            assertEquals(20_000,report.addedRevisions);assertEquals(20_000,report.addedHeads)
            target.reopen()
            listOf(0,9999,19999).forEach { n->assertEquals(records[n],target.data.history(records[n].key).single().raw) }
            val proof=buildJsonObject {
                put("environment","JVM / Robolectric native SQLite; synthetic data only; not SQLCipher Galaxy")
                put("records",20_000);put("yearsRepresented",4.56);put("encryptedBytes",archive.length())
                put("exportMillis",exportMillis);put("restoreMillis",restoreMillis)
                put("heapBeforeBytes",before);put("sampledHeapMaximumBytes",peak.get());put("heapSamplingMillis",10)
                put("memoryLimit","Sampled total JVM heap, including test fixtures; not an exact allocation peak or Android device bound")
            }
            File("build/reports/health-backup-volume.json").also { it.parentFile!!.mkdirs();it.writeText(proof.toString()) }
        } finally {
            sampler.shutdownNow();password.fill('\u0000');archive.delete();spool.delete();source.helper.close();target.helper.close()
        }
    }
}
