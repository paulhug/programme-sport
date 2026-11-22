package com.programmesport.adaptive

import java.io.File
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real AES/GCM and AtomicFile format tests. Public fixture bytes, no Android Keystore claim or key creation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=android.app.Application::class)
class NativeFiveContinuityVaultTest {
    private lateinit var directory:File
    private val source="a".repeat(40)
    private val run="continuity_fixture_001"
    private val uid=12345
    // Fixed public test material, never installed in a Keystore or used for a native checkpoint.
    private val fixtureKey:SecretKey=SecretKeySpec(ByteArray(32) {it.toByte()},"AES")
    @Before fun before() {directory=Files.createTempDirectory(File(System.getProperty("java.io.tmpdir")).toPath(),"five-vault-").toFile()}
    @After fun after() {
        directory.listFiles().orEmpty().forEach {file ->
            check(file.isFile && file.canonicalFile.parentFile==directory.canonicalFile)
            check(file.delete())
        }
        check(directory.delete())
    }
    private fun vault(s:String=source,r:String=run,u:Int=uid):NativeFiveContinuityVault {
        val constructor=NativeFiveContinuityVault::class.java.getDeclaredConstructor(SecretKey::class.java,
            String::class.java,String::class.java,Int::class.javaPrimitiveType).apply {isAccessible=true}
        return constructor.newInstance(fixtureKey,s,r,u)
    }
    @Test fun exactRoundTripPreservesUnicodeAndHasNoPlaintextFile() {
        val file=File(directory,"original.enc")
        val text="SYNTHETIC · conditions et chemin tenu, sans données personnelles."
        val codec=vault()
        codec.write(file,NativeFiveContinuityVault.Purpose.ORIGINAL,text)
        assertFalse(file.readBytes().contentEquals(text.toByteArray(Charsets.UTF_8)))
        assertEquals(text,codec.read(file,NativeFiveContinuityVault.Purpose.ORIGINAL))
        assertEquals(64,NativeFiveContinuityVault.sha256(file).length)
        assertEquals(listOf("original.enc"),directory.list()!!.toList())
    }
    @Test fun changedSourceRunUidOrPurposeCannotAuthenticateTheSameCiphertext() {
        val file=File(directory,"state.enc")
        vault().write(file,NativeFiveContinuityVault.Purpose.STATE,"SYNTHETIC state")
        val before=file.readBytes()
        for(other in listOf(vault(s="b".repeat(40)),vault(r="another_fixture_002"),vault(u=uid+1)))
            assertThrows(Exception::class.java) {other.read(file,NativeFiveContinuityVault.Purpose.STATE)}
        assertThrows(Exception::class.java) {vault().read(file,NativeFiveContinuityVault.Purpose.ORIGINAL)}
        assertArrayEquals(before,file.readBytes())
    }
    @Test fun tamperedAuthenticationTagRefusesAdmissionAndCannotScheduleAnyCleanupMutation() {
        val file=File(directory,"original.enc")
        val codec=vault();codec.write(file,NativeFiveContinuityVault.Purpose.ORIGINAL,"SYNTHETIC original")
        val bytes=file.readBytes();bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte();file.writeBytes(bytes)
        val admission=NativeFixtureAdmission()
        var mutations=0
        assertThrows(Exception::class.java) {admission.verify {codec.read(file,NativeFiveContinuityVault.Purpose.ORIGINAL)}}
        if(admission.admitted)mutations++
        assertFalse(admission.admitted);assertEquals(0,mutations)
    }
    @Test fun stateCannotBeSubstitutedForTheInitialOriginalEvenWithTheSameSourceAndUid() {
        val original=File(directory,"original.enc");val state=File(directory,"state.enc")
        val codec=vault()
        codec.write(original,NativeFiveContinuityVault.Purpose.ORIGINAL,"SYNTHETIC original")
        codec.write(state,NativeFiveContinuityVault.Purpose.STATE,"SYNTHETIC five goals")
        original.writeBytes(state.readBytes())
        assertThrows(Exception::class.java) {codec.read(original,NativeFiveContinuityVault.Purpose.ORIGINAL)}
        assertEquals("SYNTHETIC five goals",codec.read(state,NativeFiveContinuityVault.Purpose.STATE))
    }
    @Test fun truncatedOrUnknownVersionNeverProducesAnOriginalBackup() {
        val file=File(directory,"original.enc")
        file.writeBytes(byteArrayOf(0x46,0x49,0x56))
        assertThrows(IllegalStateException::class.java) {vault().read(file,NativeFiveContinuityVault.Purpose.ORIGINAL)}
        val unknown=File(directory,"unknown.enc")
        vault().write(unknown,NativeFiveContinuityVault.Purpose.ORIGINAL,"SYNTHETIC original")
        val bytes=unknown.readBytes();bytes[4]=2;unknown.writeBytes(bytes)
        assertThrows(IllegalStateException::class.java) {vault().read(unknown,NativeFiveContinuityVault.Purpose.ORIGINAL)}
    }
    @Test fun oversizedOriginalIsRefusedBeforeAnyCheckpointFileIsCreated() {
        val file=File(directory,"original.enc")
        assertThrows(IllegalStateException::class.java) {vault().write(file,NativeFiveContinuityVault.Purpose.ORIGINAL,
            "S".repeat(NativeFiveContinuityVault.MAX_PLAIN_BYTES+1))}
        assertFalse(file.exists());assertTrue(directory.listFiles().orEmpty().isEmpty())
    }
    @Test fun committedCheckpointIsNeverOverwrittenByASecondWriter() {
        val file=File(directory,"original.enc")
        val codec=vault();codec.write(file,NativeFiveContinuityVault.Purpose.ORIGINAL,"SYNTHETIC original")
        val before=file.readBytes()
        assertThrows(IllegalStateException::class.java) {codec.write(file,NativeFiveContinuityVault.Purpose.ORIGINAL,"replacement")}
        assertArrayEquals(before,file.readBytes())
        assertEquals("SYNTHETIC original",codec.read(file,NativeFiveContinuityVault.Purpose.ORIGINAL))
    }
}
