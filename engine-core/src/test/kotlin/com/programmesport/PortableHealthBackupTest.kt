package com.programmesport

import java.io.*
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class PortableHealthBackupTest {
    private val password="SYNTHETIC recovery phrase only".toCharArray()
    private fun archive(plain:ByteArray):ByteArray {
        val file=Files.createTempFile("synthetic-parts-",".enc").toFile()
        return ByteArrayOutputStream().also { output->
            PortableHealthBackup.write(output,file,password) { it.write(plain) };assertFalse(file.exists())
        }.toByteArray()
    }
    private fun restore(bytes:ByteArray,pass:CharArray=password)=PortableHealthBackup.read(ByteArrayInputStream(bytes),pass) { input,_->input.readBytes() }
    @Test fun genuineTwoPartArchiveRestoresExactBytesOnDistinctReaderWithoutPlainSpool() {
        val plain=ByteArray(PortableHealthBackup.PART_BYTES+173) { (it%251).toByte() }
        val expected=MessageDigest.getInstance("SHA-256").digest(plain)
        val encrypted=archive(plain);plain.fill(0)
        val restored=restore(encrypted)
        assertArrayEquals(expected,MessageDigest.getInstance("SHA-256").digest(restored))
        PortableHealthBackup.read(ByteArrayInputStream(encrypted),password) { input,info->
            assertEquals(2,info.parts);assertEquals(restored.size.toLong(),info.plainBytes)
            val buffer=ByteArray(32768);while(input.read(buffer)>=0)Unit
        }
        restored.fill(0)
    }
    @Test fun emptyArchiveIsAuthenticatedAndEveryWriteIsRandomized() {
        val a=archive(byteArrayOf());val b=archive(byteArrayOf())
        assertFalse(a.contentEquals(b));assertArrayEquals(byteArrayOf(),restore(a))
    }
    @Test fun wrongPasswordAndTamperedManifestNeverReachTheConsumer() {
        val bytes=archive("SYNTHETIC DATA".toByteArray());var called=false
        assertThrows(IllegalArgumentException::class.java) {
            PortableHealthBackup.read(ByteArrayInputStream(bytes),"SYNTHETIC wrong phrase".toCharArray()) { _,_->called=true }
        };assertFalse(called)
        bytes[20]=(bytes[20].toInt() xor 1).toByte()
        assertThrows(IllegalArgumentException::class.java) {
            PortableHealthBackup.read(ByteArrayInputStream(bytes),password) { _,_->called=true }
        };assertFalse(called)
    }
    @Test fun corruptedPartTruncatedArchiveAndAppendedBytesCannotSucceed() {
        val original=archive("SYNTHETIC DATA".toByteArray())
        val corrupted=original.copyOf();corrupted[corrupted.lastIndex]=(corrupted.last().toInt() xor 1).toByte()
        assertThrows(IllegalArgumentException::class.java) { restore(corrupted) }
        assertThrows(EOFException::class.java) { restore(original.copyOf(original.size-1)) }
        assertThrows(IllegalArgumentException::class.java) { restore(original+byteArrayOf(0)) }
    }
    @Test fun partFromAnotherValidArchiveCannotBeSplicedUnderAnAuthenticatedManifest() {
        val a=archive("SYNTHETIC FIRST".toByteArray());val b=archive("SYNTHETIC OTHER".toByteArray())
        val aHeader=13+ByteBuffer.wrap(a,9,4).int;val bHeader=13+ByteBuffer.wrap(b,9,4).int
        val spliced=a.copyOfRange(0,aHeader)+b.copyOfRange(bHeader,b.size)
        assertThrows(IllegalArgumentException::class.java) { restore(spliced) }
    }
    @Test fun partialConsumerAndOldJournalFormatAreExplicitlyRejected() {
        val bytes=archive("SYNTHETIC DATA".toByteArray())
        assertThrows(IllegalArgumentException::class.java) { PortableHealthBackup.read(ByteArrayInputStream(bytes),password) { input,_->input.read() } }
        val old=EncryptedBackup.encrypt("SYNTHETIC OLD JOURNAL".toByteArray(),password)
        assertThrows(IllegalArgumentException::class.java) { restore(old) }
        assertEquals("SYNTHETIC OLD JOURNAL",String(EncryptedBackup.decrypt(old,password)))
    }
    @Test fun hostileEnvelopeLengthIsRejectedBeforeAnyLargeAllocation() {
        val bytes=archive(byteArrayOf(1));ByteBuffer.wrap(bytes,9,4).putInt(Int.MAX_VALUE)
        assertThrows(IllegalArgumentException::class.java) { restore(bytes) }
    }
    @Test fun sourceOrDestinationFailureCleansEncryptedTemporaryFile() {
        val sourceFile=Files.createTempFile("synthetic-failed-",".enc").toFile()
        assertThrows(IOException::class.java) {
            PortableHealthBackup.write(ByteArrayOutputStream(),sourceFile,password) { out->out.write(byteArrayOf(1));throw IOException("SYNTHETIC") }
        };assertFalse(sourceFile.exists())
        val destFile=Files.createTempFile("synthetic-dest-failed-",".enc").toFile()
        assertThrows(IOException::class.java) {
            PortableHealthBackup.write(object:OutputStream() { override fun write(value:Int) { throw IOException("SYNTHETIC") } },destFile,password) { it.write(byteArrayOf(1)) }
        };assertFalse(destFile.exists())
    }
}
