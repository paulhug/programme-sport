package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.*
import java.nio.file.Files
import java.time.Instant
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorTraceBackupTest {
    private fun assertProblem(expected:OutdoorTraceProblem,operation:()->Unit) {
        val error=runCatching(operation).exceptionOrNull()
        assertTrue("Refus typé attendu",error is OutdoorTraceFailure)
        assertEquals(expected,(error as OutdoorTraceFailure).problem)
    }
    private val password get()="SYNTHETIC long backup passphrase".toCharArray()
    private fun key()=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
    private val sourceRoot=Files.createTempDirectory("trace-source").toFile()
    private val sourceKey=key()
    private val source=OutingStore(EncryptedOutingPersistence(sourceRoot){sourceKey})
    private var now=Instant.ofEpochMilli(1_800_000_000_000L)
    private suspend fun recorded():Pair<OutdoorRecordingRuntime,String> {
        val r=OutdoorRecordingRuntime(source){now};r.start(OutdoorKind.RUN,"SYNTHETIC",15000.0,"planned",true,true)
        r.accept(45.0,6.0,now,4.0,null);now=now.plusSeconds(10);r.accept(45.0001,6.0,now,4.0,20.0)
        r.pause();now=now.plusSeconds(20);r.resume(true,true)
        r.accept(45.01,6.0,now,4.0,21.0);now=now.plusSeconds(10);r.accept(45.0101,6.0,now,4.0,null);r.finish()
        return r to r.state.value.metadata!!.id
    }
    @Test fun explicitPortableEncryptedTraceRestoresWithAnotherDeviceKeyAndPreservesSegments()=runBlocking {
        val (r,id)=recorded();val encrypted=r.backupTrace(id,password)
        assertTrue(EncryptedBackup.isEncrypted(encrypted));assertFalse(encrypted.toString(Charsets.ISO_8859_1).contains("45.0101"))
        val targetRoot=Files.createTempDirectory("trace-destination").toFile();val targetKey=key()
        val target=OutingStore(EncryptedOutingPersistence(targetRoot){targetKey})
        assertTrue(OutdoorTraceBackup.restore(target,encrypted,password))
        assertFalse(OutdoorTraceBackup.restore(target,encrypted,password))
        val xml=RecordedGpx.write(target.readJournal(id),target.readMarks(id))
        assertEquals(r.export(id),xml);assertEquals(2,Regex("<trkseg>").findAll(xml).count())
        assertEquals(source.recover(id),target.recover(id));assertEquals(0L,target.loadRecording(id)!!.elapsedMs)
        assertEquals(40_000L,target.recover(id)!!.elapsedMs)
        assertFalse(targetRoot.listFiles()!!.single().readBytes().toString(Charsets.ISO_8859_1).contains("45.0101"))
        assertTrue(runCatching {OutingStore(EncryptedOutingPersistence(targetRoot){sourceKey}).recover(id)}.isFailure)
    }
    @Test fun wrongPasswordTamperingAndTruncationLeaveDestinationUntouched()=runBlocking {
        val (_,id)=recorded();val bytes=OutdoorTraceBackup.export(source,id,password)
        val target=OutingStore(EncryptedOutingPersistence(Files.createTempDirectory("trace-reject").toFile()){key()})
        assertProblem(OutdoorTraceProblem.AUTHENTICATION_OR_DAMAGE) {OutdoorTraceBackup.restore(target,bytes,"WRONG synthetic phrase".toCharArray())}
        val damaged=bytes.clone();damaged[damaged.lastIndex]=(damaged.last().toInt() xor 1).toByte()
        for(file in listOf(damaged,bytes.copyOf(bytes.size-1))) assertProblem(OutdoorTraceProblem.AUTHENTICATION_OR_DAMAGE) {OutdoorTraceBackup.restore(target,file,password)}
        assertTrue(target.ids().isEmpty())
    }
    @Test fun existingDifferentIdentityIsNeverOverwrittenAndNoPendingFileBecomesAnActivity()=runBlocking {
        val (_,id)=recorded();val encrypted=OutdoorTraceBackup.export(source,id,password)
        val root=Files.createTempDirectory("trace-conflict").toFile();val targetKey=key()
        val target=OutingStore(EncryptedOutingPersistence(root){targetKey})
        target.create(OutingMetadata(id,OutdoorKind.WALK,"SYNTHETIC conflicting original",now.toEpochMilli()))
        val before=root.listFiles()!!.single().readBytes()
        java.io.File(root,"restore-interrupted.pending").writeText("SYNTHETIC incomplete temporary file")
        assertProblem(OutdoorTraceProblem.IDENTITY_CONFLICT) {OutdoorTraceBackup.restore(target,encrypted,password)}
        assertArrayEquals(before,java.io.File(root,"$id.outdoor").readBytes());assertEquals(listOf(id),target.ids())
        assertEquals("SYNTHETIC conflicting original",target.metadata(id)!!.title)
    }
    @Test fun authenticatedButInvalidStructureAndOversizeFilesAreRefusedBeforePublication()=runBlocking {
        val (_,id)=recorded();val encrypted=OutdoorTraceBackup.export(source,id,password)
        val plain=EncryptedBackup.decrypt(encrypted,password)
        val archive=Codec.json.parseToJsonElement(InputLimits.utf8(plain)).jsonObject
        val invalid=JsonObject(archive+("recordingId" to JsonPrimitive("../escape"))).toString().toByteArray()
        val target=OutingStore(EncryptedOutingPersistence(Files.createTempDirectory("trace-invalid").toFile()){key()})
        assertTrue(runCatching {OutdoorTraceBackup.restore(target,EncryptedBackup.encrypt(invalid,password),password)}.isFailure)
        assertProblem(OutdoorTraceProblem.TOO_LARGE) {OutdoorTraceBackup.restore(target,ByteArray(OutdoorTraceBackup.MAX_FILE_BYTES+1),password)}
        assertProblem(OutdoorTraceProblem.FORMAT) {OutdoorTraceBackup.restore(target,"SYNTHETIC not a backup".toByteArray(),password)}
        val frames=archive.getValue("frames").jsonArray.toMutableList()
        frames[1]=JsonPrimitive("{".repeat(65)+"}".repeat(65))
        val tooDeep=JsonObject(archive+("frames" to JsonArray(frames))).toString().toByteArray()
        assertTrue(runCatching {OutdoorTraceBackup.restore(target,EncryptedBackup.encrypt(tooDeep,password),password)}.isFailure)
        assertTrue(target.ids().isEmpty());plain.fill(0)
    }
    @Test fun tooManyFramesRefuseWholeExportWithoutCreatingPartialArchive() {
        val storage=object:OutingPersistence {
            override fun append(id:String,line:String)=Unit
            override fun lines(id:String)=List(OutdoorTraceBackup.MAX_FRAMES+1) {"{}"}
            override fun ids()=listOf("synthetic")
            override fun delete(id:String)=false
        }
        assertProblem(OutdoorTraceProblem.TOO_LARGE) {OutdoorTraceBackup.export(OutingStore(storage),"synthetic",password)}
    }
    @Test fun interruptedProcessFinishedImmediatelyRemainsUnqualifiedAfterPrivateAndPortableRestore()=runBlocking {
        val first=OutdoorRecordingRuntime(source){now};first.start(OutdoorKind.RUN,"SYNTHETIC",null,null,true,true)
        first.accept(45.0,6.0,now,4.0,null);now=now.plusSeconds(10);first.accept(45.0001,6.0,now,4.0,null)
        val id=first.state.value.metadata!!.id
        val recovered=OutdoorRecordingRuntime(source){now};recovered.refresh();recovered.finish()
        val reopened=OutdoorRecordingRuntime(source){now};reopened.refresh()
        assertFalse(reopened.publication(id).qualified)
        val target=OutingStore(EncryptedOutingPersistence(Files.createTempDirectory("trace-recovered").toFile()){sourceKey})
        OutdoorTraceBackup.restore(target,reopened.backupTrace(id,password),password)
        val restored=OutdoorRecordingRuntime(target){now};restored.refresh()
        assertFalse(restored.publication(id).qualified);assertTrue(restored.state.value.incomplete)
    }
}
