package com.programmesport.adaptive

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.EncryptedOutingPersistence
import com.programmesport.outing.*
import java.io.File
import java.io.RandomAccessFile
import java.security.KeyStore
import java.time.Instant
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Journal Outdoor chiffré sur le vrai runtime Android : stockage privé de l'UID de l'application,
 * SELinux de l'application, AndroidKeyStore réel. Données exclusivement synthétiques.
 * Les clés de test utilisent un alias dédié ; l'alias de production n'est jamais supprimé.
 */
@RunWith(AndroidJUnit4::class)
class OutdoorJournalDeviceTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val alias="grok-instrumented-outdoor-journal-test"
    private lateinit var root: File
    private val password get()="SYNTHETIC instrumented trace passphrase".toCharArray()

    private fun keystore()=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
    private fun deviceKey(name:String=alias):SecretKey {
        (keystore().getKey(name,null) as? SecretKey)?.let {return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(name,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            generateKey()
        }
    }
    @Before fun setUp() {
        root=File(context.noBackupFilesDir,"grok-instrumented-outdoor").apply {deleteRecursively();mkdirs()}
        listOf(alias,"$alias-b").forEach {if(keystore().containsAlias(it)) keystore().deleteEntry(it)}
    }
    @After fun tearDown() {
        root.deleteRecursively()
        listOf(alias,"$alias-b").forEach {if(keystore().containsAlias(it)) keystore().deleteEntry(it)}
    }
    private fun persistence(dir:File=File(root,"journal"),key:()->SecretKey={deviceKey()})=EncryptedOutingPersistence(dir,key)

    /** Builds a terminated trace through the production runtime, as the foreground service would. */
    private fun recorded(store:OutingStore):String = runBlocking {
        var now=Instant.ofEpochMilli(1_800_000_000_000L)
        val runtime=OutdoorRecordingRuntime(store) {now}
        runtime.start(OutdoorKind.RUN,"SYNTHETIC instrumented",5000.0,null,true,true)
        for(i in 0 until 40) {runtime.accept(45.0+i*0.0001,6.0,now,4.0,200.0+i);now=now.plusSeconds(2)}
        runtime.pause();now=now.plusSeconds(30);runtime.resume(true,true)
        for(i in 40 until 60) {runtime.accept(45.0+i*0.0001,6.0,now,4.0,null);now=now.plusSeconds(2)}
        runtime.finish()
        runtime.state.value.metadata!!.id
    }

    @Test fun framesSurviveNewInstancesWithTheRealAndroidKeystoreAndStayCiphered() {
        val dir=File(root,"journal")
        val id=recorded(OutingStore(persistence(dir)))
        val reopened=OutingStore(persistence(dir))
        assertEquals(60,reopened.readJournal(id).size)
        assertEquals(RecorderPhase.STOPPED,reopened.loadRecording(id)!!.phase)
        val raw=File(dir,"$id.outdoor").readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(raw.contains("45.00"));assertFalse(raw.contains("SYNTHETIC"))
        // Production default key provider (real alias) works in the app UID on a disposable fixture root.
        val production=OutingStore(EncryptedOutingPersistence(File(root,"default-key")))
        production.create(OutingMetadata("grok-default-key-probe",OutdoorKind.WALK,"SYNTHETIC",1L))
        assertEquals("grok-default-key-probe",OutingStore(EncryptedOutingPersistence(File(root,"default-key"))).metadata("grok-default-key-probe")!!.id)
    }

    @Test fun tornFinalFrameOnDeviceStorageIsDroppedThenOverwrittenWithoutLosingCommittedFrames() {
        val dir=File(root,"journal");val store=OutingStore(persistence(dir))
        store.create(OutingMetadata("torn",OutdoorKind.WALK,"SYNTHETIC",1L))
        store.appendMark("torn",OutingMark(OutingMarkKind.START,1L))
        store.appendJournal("torn",GpsSample(45.0,6.0,2L,4.0,null,SampleUse.ACCEPTED))
        val file=File(dir,"torn.outdoor");val committed=file.length()
        RandomAccessFile(file,"rw").use {it.seek(committed);it.writeInt(400);it.write(ByteArray(37) {7});it.fd.sync()}
        val reopened=OutingStore(persistence(dir))
        assertEquals(1,reopened.readJournal("torn").size)
        reopened.appendJournal("torn",GpsSample(45.0001,6.0,3L,4.0,null,SampleUse.ACCEPTED))
        assertEquals(2,OutingStore(persistence(dir)).readJournal("torn").size)
        assertTrue(file.length()>committed)
    }

    @Test fun corruptedCiphertextFailsClosedAndNeverRewritesTheFile() {
        val dir=File(root,"journal");val store=OutingStore(persistence(dir))
        store.create(OutingMetadata("bad",OutdoorKind.WALK,"SYNTHETIC",1L))
        store.appendMark("bad",OutingMark(OutingMarkKind.START,1L))
        val file=File(dir,"bad.outdoor")
        RandomAccessFile(file,"rw").use {it.seek(file.length()-3);val b=it.read();it.seek(file.length()-3);it.write(b xor 0x40);it.fd.sync()}
        val before=file.readBytes()
        val fresh=OutingStore(persistence(dir))
        assertTrue(runCatching {fresh.readJournal("bad")}.isFailure)
        assertTrue(runCatching {fresh.appendJournal("bad",GpsSample(45.0,6.0,2L,4.0,null,SampleUse.ACCEPTED))}.isFailure)
        assertArrayEquals(before,file.readBytes())
    }

    @Test fun lostKeystoreKeyFailsClosedWithoutOverwritingOrInventingFrames() {
        val dir=File(root,"journal")
        val id=recorded(OutingStore(persistence(dir)))
        val before=File(dir,"$id.outdoor").readBytes()
        keystore().deleteEntry(alias) // Simulates a key invalidated/removed by the platform.
        val afterLoss=OutingStore(persistence(dir))
        assertTrue(runCatching {afterLoss.readJournal(id)}.isFailure)
        assertTrue(runCatching {afterLoss.appendJournal(id,GpsSample(45.0,6.0,9L,4.0,null,SampleUse.ACCEPTED))}.isFailure)
        assertArrayEquals(before,File(dir,"$id.outdoor").readBytes())
        // A new recording under the regenerated key remains possible: loss is confined, not global.
        afterLoss.create(OutingMetadata("after-loss",OutdoorKind.WALK,"SYNTHETIC",2L))
        assertEquals("after-loss",OutingStore(persistence(dir)).metadata("after-loss")!!.id)
    }

    @Test fun portableBackupRestoresIntoAppPrivateStorageUnderAppSelinux() {
        val source=OutingStore(persistence(File(root,"source")))
        val id=recorded(source)
        val encrypted=OutdoorTraceBackup.export(source,id,password)
        val target=OutingStore(EncryptedOutingPersistence(File(root,"target")) {deviceKey("$alias-b")})
        val first=runCatching {OutdoorTraceBackup.restore(target,encrypted,password)}
        assertTrue("restauration refusée sur stockage Android : ${first.exceptionOrNull()?.javaClass?.name}",first.getOrNull()==true)
        assertEquals(source.recover(id),target.recover(id))
        assertEquals(RecordedGpx.write(source.readJournal(id),source.readMarks(id)),RecordedGpx.write(target.readJournal(id),target.readMarks(id)))
        assertFalse(OutdoorTraceBackup.restore(target,encrypted,password))
        assertEquals(listOf("$id.outdoor"),File(root,"target").list()!!.filter {!it.startsWith(".")}.sorted())
    }

    @Test fun restoreNeverReplacesAnExistingDifferentIdentityOnDevice() {
        val source=OutingStore(persistence(File(root,"source")))
        val id=recorded(source)
        val encrypted=OutdoorTraceBackup.export(source,id,password)
        val targetDir=File(root,"target")
        val target=OutingStore(EncryptedOutingPersistence(targetDir) {deviceKey("$alias-b")})
        target.create(OutingMetadata(id,OutdoorKind.WALK,"SYNTHETIC original",1L))
        val before=File(targetDir,"$id.outdoor").readBytes()
        assertTrue(runCatching {OutdoorTraceBackup.restore(target,encrypted,password)}.isFailure)
        assertArrayEquals(before,File(targetDir,"$id.outdoor").readBytes())
        assertTrue(targetDir.list()!!.none {it.endsWith(".pending")})
    }
}
