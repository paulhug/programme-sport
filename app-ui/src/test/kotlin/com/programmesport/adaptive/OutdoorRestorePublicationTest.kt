package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.*
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Publication de restauration sans lien physique (link(2) refusé par SELinux Android, prouvé par
 * OutdoorJournalDeviceTest sur émulateur). Vérifie le moniteur partagé par racine et le non-remplacement.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorRestorePublicationTest {
    private val password get()="SYNTHETIC restore publication phrase".toCharArray()
    private fun key()=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
    private fun backup():Pair<String,ByteArray> = runBlocking {
        val k=key();val store=OutingStore(EncryptedOutingPersistence(Files.createTempDirectory("pub-src").toFile()) {k})
        var now=Instant.ofEpochMilli(1_800_000_000_000L)
        val r=OutdoorRecordingRuntime(store) {now};r.start(OutdoorKind.RUN,"SYNTHETIC",null,null,true,true)
        repeat(5) {r.accept(45.0+it*0.0001,6.0,now,4.0,null);now=now.plusSeconds(3)};r.finish()
        val id=r.state.value.metadata!!.id
        id to OutdoorTraceBackup.export(store,id,password)
    }

    @Test fun concurrentRestoresOfOneIdentityPublishExactlyOneReadableJournal() {
        val (id,bytes)=backup();val root=Files.createTempDirectory("pub-race").toFile();val k=key()
        val stores=List(4) {OutingStore(EncryptedOutingPersistence(root) {k})}
        val gate=CountDownLatch(1);val pool=Executors.newFixedThreadPool(4)
        val results=stores.map {s -> pool.submit<Result<Boolean>> {gate.await();runCatching {OutdoorTraceBackup.restore(s,bytes,password)}}}
        gate.countDown();pool.shutdown();assertTrue(pool.awaitTermination(120,TimeUnit.SECONDS))
        val outcomes=results.map {it.get()}
        assertEquals(1,outcomes.count {it.getOrNull()==true})
        assertTrue(outcomes.none {it.exceptionOrNull() is java.nio.channels.OverlappingFileLockException})
        assertEquals(listOf("$id.outdoor"),root.list()!!.filter {it.endsWith(".outdoor")})
        assertTrue(root.list()!!.none {it.endsWith(".pending")})
        assertEquals(listOf(id),OutingStore(EncryptedOutingPersistence(root) {k}).ids())
        assertEquals(5,OutingStore(EncryptedOutingPersistence(root) {k}).readJournal(id).size)
    }

    @Test fun symlinkAtTheDestinationIsNeverReplacedNorFollowed() {
        val (id,bytes)=backup();val root=Files.createTempDirectory("pub-link").toFile();val k=key()
        val outside=File(Files.createTempDirectory("pub-outside").toFile(),"victim").apply {writeText("SYNTHETIC")}
        Files.createSymbolicLink(File(root,"$id.outdoor").toPath(),outside.toPath())
        assertTrue(runCatching {OutdoorTraceBackup.restore(OutingStore(EncryptedOutingPersistence(root) {k}),bytes,password)}.isFailure)
        assertTrue(Files.isSymbolicLink(File(root,"$id.outdoor").toPath()))
        assertEquals("SYNTHETIC",outside.readText())
        assertTrue(root.list()!!.none {it.endsWith(".pending")})
    }
}
