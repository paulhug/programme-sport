package com.programmesport.healtharchive

import java.nio.file.Files
import java.io.File
import javax.crypto.KeyGenerator
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC data and ephemeral JVM test keys. No Android Keystore claim. */
class EncryptedArchiveTest {
    private fun key()=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey()
    private fun batch(page:Long=0,token:String?=null):ArchiveBatch {
        val before=ArchiveCursor("hc.weight","TEST-generation",token,page)
        val r=RawHealthRecord(RecordKey("health_connect","WeightRecord","TEST-$page"),
            MeasureTime("2000-01-01T00:00:00.123456789Z"),Provenance("test.synthetic",sdkVersion="TEST"),
            "2026-01-01T00:00:00Z",buildJsonObject{put("TEST-SENSITIVE",72.0)})
        return ArchiveBatch(before,before.copy(page=page+1,token="TEST-token-${page+1}"),listOf(r))
    }
    private fun directory()=Files.createTempDirectory("health-SYNTHETIC-test-").toFile()
    @Test fun restartRecoversDataAndCursorTogether() {
        val d=directory();val k=key();val s=EncryptedArchiveJournal(d,"test-archive"){k};s.append(batch())
        val reopened=EncryptedArchiveJournal(d,"test-archive"){k};assertEquals(1L,reopened.cursor("hc.weight")!!.page)
        val values=mutableListOf<ArchiveBatch>();reopened.replay{values+=it};assertEquals(batch(),values.single())
        assertFalse(d.listFiles()!!.filter{it.extension=="hpage"}.any{it.readText().contains("TEST-SENSITIVE")})
    }
    @Test fun duplicateCommitDoesNotAppendAgain() {
        val d=directory();val k=key();val s=EncryptedArchiveJournal(d,"test-archive"){k};s.append(batch())
        assertThrows(IllegalStateException::class.java){s.append(batch())};assertEquals(1L,s.cursor("hc.weight")!!.page)
    }
    @Test fun wrongKeyFailsClosedAndDoesNotResetFiles() {
        val d=directory();val k=key();EncryptedArchiveJournal(d,"test"){k}.append(batch())
        val before=File(d,"000000000000.hpage").readBytes();val wrong=key()
        assertThrows(Exception::class.java){EncryptedArchiveJournal(d,"test"){wrong}.cursor("hc.weight")}
        assertArrayEquals(before,File(d,"000000000000.hpage").readBytes())
    }
    @Test fun ciphertextTamperingDetected() {
        val d=directory();val k=key();val s=EncryptedArchiveJournal(d,"test"){k};s.append(batch())
        val f=File(d,"000000000000.hpage");val b=f.readBytes();b[b.lastIndex]=(b.last().toInt() xor 1).toByte();f.writeBytes(b)
        assertThrows(Exception::class.java){s.cursor("hc.weight")}
    }
    @Test fun copiedPageFromOtherArchiveDetected() {
        val d=directory();val k=key();EncryptedArchiveJournal(d,"original"){k}.append(batch())
        assertThrows(Exception::class.java){EncryptedArchiveJournal(d,"other"){k}.cursor("hc.weight")}
    }
    @Test fun missingInteriorPageDetected() {
        val d=directory();val k=key();val s=EncryptedArchiveJournal(d,"test"){k};s.append(batch());s.append(batch(1,"TEST-token-1"))
        File(d,"000000000000.hpage").delete();assertThrows(IllegalArgumentException::class.java){s.cursor("hc.weight")}
    }
    @Test fun orphanEncryptedTemporaryDoesNotAdvanceCursor() {
        val d=directory();File(d,"pending-interrupted.tmp").writeBytes(byteArrayOf(1,2,3));val k=key()
        assertNull(EncryptedArchiveJournal(d,"test"){k}.cursor("hc.weight"))
    }
    @Test fun maliciousDeepJsonRejectedBeforeDecode() {
        val nested=("[".repeat(10000)+"0"+"]".repeat(10000)).toByteArray()
        assertThrows(IllegalArgumentException::class.java){ArchiveCodec.decode(nested)}
    }
    @Test fun largePayloadIsRejectedWithoutCursorCommit() {
        val d=directory();val k=key();val s=EncryptedArchiveJournal(d,"test"){k}
        val b=batch();val huge=b.copy(upserts=listOf(b.upserts.single().copy(fields=buildJsonObject{put("huge","x".repeat(70000))})))
        assertThrows(IllegalArgumentException::class.java){s.append(huge)};assertNull(s.cursor("hc.weight"))
    }
    @Test fun unknownRawMetricAndRevisionRoundTrip() {
        val b=batch();assertEquals(b,ArchiveCodec.decode(ArchiveCodec.encode(b)))
    }
    @Test fun totalPageNodeBudgetCannotCreateAnUnreadableJournal() {
        val d=directory();val k=key();val s=EncryptedArchiveJournal(d,"test"){k};val b=batch()
        val records=(0 until 250).map { i -> b.upserts.single().let { r ->
            r.copy(key=r.key.copy(externalId="TEST-large-$i"),
                fields=buildJsonObject{put("samples",JsonArray(List(1300){JsonPrimitive(1)}))})
        } }
        assertThrows(IllegalArgumentException::class.java){s.append(b.copy(upserts=records))}
        assertNull(s.cursor("hc.weight"))
    }
    @Test fun malformedUtf8CannotSilentlyChangeProvenance() {
        assertThrows(java.nio.charset.CharacterCodingException::class.java){
            ArchiveCodec.decode(byteArrayOf(0xc3.toByte(),0x28))
        }
    }
    @Test fun impossibleTimestampAndOffsetNeverCommit() {
        val b=batch();val r=b.upserts.single()
        assertThrows(java.time.DateTimeException::class.java){ArchiveCodec.encode(
            b.copy(upserts=listOf(r.copy(time=MeasureTime("not-an-instant"))))) }
        assertThrows(java.time.DateTimeException::class.java){ArchiveCodec.encode(
            b.copy(upserts=listOf(r.copy(time=r.time.copy(startOffsetSeconds=86400))))) }
    }
    @Test fun canonicalHashIgnoresImportTimeButDetectsChangedValue() {
        val r=batch().upserts.single();assertEquals(ArchiveCodec.sourceFingerprint(r),ArchiveCodec.sourceFingerprint(r.copy(importedAt="2026-02-01T00:00:00Z")))
        assertNotEquals(ArchiveCodec.sourceFingerprint(r),ArchiveCodec.sourceFingerprint(r.copy(fields=buildJsonObject{put("TEST-SENSITIVE",73)})))
    }
    @Test fun tombstoneRoundTripPreservesDetectionTime() {
        val b=batch();val d=b.copy(upserts=emptyList(),deletions=listOf(RawDeletion(b.upserts.single().key,"2026-01-02T00:00:00Z")),mode=ImportMode.ORDERED_CHANGES)
        assertEquals(d,ArchiveCodec.decode(ArchiveCodec.encode(d)))
    }
    @Test fun symlinkPageRejected() {
        val d=directory();val k=key();val outside=Files.createTempFile("untrusted",".tmp");Files.createSymbolicLink(File(d,"000000000000.hpage").toPath(),outside)
        assertThrows(IllegalArgumentException::class.java){EncryptedArchiveJournal(d,"test"){k}.cursor("hc.weight")}
    }

    /** Structural volume proof: no wall-clock threshold (machine-dependent). */
    @Test fun largeScaleHistoricalArchiveKeepsCursorAndEveryPageReadable() {
        val d=directory();val k=key();val s=EncryptedArchiveJournal(d,"test"){k}
        val pages=40;val perPage=50
        for (i in 0 until pages) {
            val records=(0 until perPage).map { j ->
                val r=batch(i.toLong()).upserts.single()
                r.copy(key=r.key.copy(externalId="TEST-historical-${i}-${j}"),
                    time=MeasureTime("2020-01-01T00:00:00.123456789Z"))
            }
            val page=batch(i.toLong(), if (i == 0) null else "TEST-token-${i}").copy(upserts=records)
            s.append(page)
        }
        assertEquals(pages.toLong(),s.cursor("hc.weight")!!.page)
        val replayed=mutableListOf<ArchiveBatch>();s.replay { replayed+=it }
        assertEquals(pages,replayed.size)
        assertEquals(pages*perPage,replayed.sumOf { it.upserts.size })
        assertFalse(d.listFiles()!!.filter{it.extension=="hpage"}.any{it.readText().contains("TEST-SENSITIVE")})
    }
}
