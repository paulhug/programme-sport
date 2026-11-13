package com.programmesport

import java.io.*
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

/** Container proof with legacy writers, not a phone or a logical Health store migration. */
class BackupBundleTest {
    private fun files(block:(File,Map<BackupBundle.Part,File>,CharArray,ByteArray,ByteArray)->Unit) {
        val directory=Files.createTempDirectory("SYNTHETIC-bundle-").toFile()
        val phrase="SYNTHETIC single recovery phrase".toCharArray()
        val journal="{\"schema\":1,\"at\":1000,\"entries\":[]}".toByteArray()
        val health="SYNTHETIC health logical bytes".toByteArray()
        try {
            val j=File(directory,"journal.psbackup").apply {writeBytes(EncryptedBackup.encrypt(journal,phrase))}
            val h=File(directory,"health.pshealth")
            h.outputStream().use {out->PortableHealthBackup.write(out,File(directory,"parts.enc"),phrase) {it.write(health)}}
            block(directory,mapOf(BackupBundle.Part.JOURNAL to j,BackupBundle.Part.HEALTH to h),phrase,journal,health)
        } finally {phrase.fill('\u0000');directory.deleteRecursively()}
    }
    @Test fun bothExistingCiphertextsRoundTripWithOnePhraseAndTheirOwnUnchangedReaders()=files {directory,members,phrase,journal,health->
        val out=ByteArrayOutputStream();BackupBundle.write(out,members,phrase)
        val restored=BackupBundle.read(ByteArrayInputStream(out.toByteArray()),phrase,directory)
        try {
            assertEquals(members.keys,restored.keys)
            assertArrayEquals(journal,EncryptedBackup.decrypt(restored.getValue(BackupBundle.Part.JOURNAL).readBytes(),phrase))
            val actual=restored.getValue(BackupBundle.Part.HEALTH).inputStream().use {PortableHealthBackup.read(it,phrase) {input,_->input.readBytes()}}
            assertArrayEquals(health,actual)
            members.forEach {(part,file)->assertArrayEquals(file.readBytes(),restored.getValue(part).readBytes())}
        } finally {restored.values.forEach {it.delete()}}
    }
    @Test fun wrongPhraseCorruptionTruncationAndTrailingBytesNeverDeliverAHalfBundle()=files {directory,members,phrase,_,_->
        val output=ByteArrayOutputStream();BackupBundle.write(output,members,phrase)
        val original=output.toByteArray();val before=directory.listFiles()!!.map {it.name}.toSet()
        val wrong="SYNTHETIC wrong recovery phrase".toCharArray()
        try {assertThrows(IllegalArgumentException::class.java) {BackupBundle.read(ByteArrayInputStream(original),wrong,directory)}}finally {wrong.fill('\u0000')}
        val bad=original.copyOf().also {it[it.lastIndex]=(it.last().toInt() xor 1).toByte()}
        listOf(bad,original.copyOf(original.size-1),original+byteArrayOf(1)).forEach {bytes->
            assertThrows(Exception::class.java) {BackupBundle.read(ByteArrayInputStream(bytes),phrase,directory)}
            assertEquals(before,directory.listFiles()!!.map {it.name}.toSet())
        }
        members.values.forEach {assertTrue(it.isFile)}
    }
}
