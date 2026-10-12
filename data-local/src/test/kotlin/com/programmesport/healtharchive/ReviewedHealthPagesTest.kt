package com.programmesport.healtharchive

import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC receipts, ephemeral JVM keys, no phone storage/Keystore claim. */
class ReviewedHealthPagesTest {
    private val id="1".repeat(32)
    private fun key()=KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private fun batch(page: Long=0,complete: Boolean=true): ArchiveBatch {
        val c=ArchiveCursor("samsung.TEST",id,if(page==0L)null else "TEST-$page",page)
        val raw=RawHealthRecord(RecordKey("samsung_direct","Weight","TEST-${page}"),MeasureTime("2026-10-02T12:00:00Z"),
            Provenance("test.synthetic",sdkVersion="TEST"),"2026-10-02T12:01:00Z",buildJsonObject { put("value",72) })
        return ArchiveBatch(c,c.copy(token=if(complete)null else "TEST-${page+1}",page=page+1,complete=complete),listOf(raw),
            requestContext=buildJsonObject { put("kind","RECORD:BODY_COMPOSITION") })
    }
    @Test fun browsingPagesNeverRewritesEncryptedArchiveOrLosesLaterRecords() {
        val root=Files.createTempDirectory("SYNTHETIC-browse-").toFile(); val k=key(); val s=ReviewedHealthPages(root){k}
        s.confirm(id,batch(complete=false),true);s.confirm(id,batch(1),true)
        val files=root.walkTopDown().filter{it.isFile}.associate{it to it.readBytes()}
        assertEquals(batch(complete=false),s.page(id,0));assertEquals(batch(1),s.page(id,1));assertNull(s.page(id,2))
        assertThrows(IllegalArgumentException::class.java){s.page(id,-1)}
        assertThrows(IllegalArgumentException::class.java){s.page(id,ReviewedHealthPages.MAX_PAGES)}
        files.forEach{(file,bytes)->assertArrayEquals(bytes,file.readBytes())}
        val last=root.walkTopDown().filter{it.name.endsWith("hpage")}.sortedBy{it.name}.last()
        val damaged=last.readBytes();damaged[damaged.lastIndex]=(damaged.last().toInt() xor 1).toByte();last.writeBytes(damaged)
        assertThrows(Exception::class.java){s.page(id,0)} // Earlier page cannot hide later integrity failure.
    }
    @Test fun noWriteWithoutConfirmation() {
        val root=Files.createTempDirectory("SYNTHETIC-confirm-").resolve("archive").toFile()
        val s=ReviewedHealthPages(root,::key)
        assertThrows(IllegalArgumentException::class.java){s.confirm(id,batch(),false)}
        assertFalse(root.exists())
    }
    @Test fun reopenPreservesContextAndCursorAndFineValues() {
        val root=Files.createTempDirectory("SYNTHETIC-reopen-").toFile();val k=key()
        ReviewedHealthPages(root){k}.confirm(id,batch(complete=false),true)
        val s=ReviewedHealthPages(root){k};val receipt=s.receipts().single()
        assertEquals(batch(complete=false).after,receipt.cursor)
        assertEquals(batch().requestContext,receipt.context)
        var read: ArchiveBatch?=null;s.read(id){read=it};assertEquals(batch(complete=false),read)
        s.confirm(id,batch(1),true);assertEquals(2,s.receipts().single().records)
        assertFalse(root.walkTopDown().filter{it.isFile}.any{it.readText().contains("test.synthetic")})
    }
    @Test fun repeatedConfirmationAndChangedQueryCannotOverwritePages() {
        val root=Files.createTempDirectory("SYNTHETIC-cas-").toFile();val k=key();val s=ReviewedHealthPages(root){k}
        s.confirm(id,batch(complete=false),true)
        assertThrows(IllegalArgumentException::class.java){s.confirm(id,batch(complete=false),true)}
        assertThrows(IllegalArgumentException::class.java){s.confirm(id,batch(1).copy(requestContext=buildJsonObject{put("kind","different")}),true)}
        assertEquals(1,s.receipts().single().records)
    }
    @Test fun wrongKeyFailsWithoutReplacingCiphertext() {
        val root=Files.createTempDirectory("SYNTHETIC-key-").toFile();val k=key()
        ReviewedHealthPages(root){k}.confirm(id,batch(),true)
        val file=root.walkTopDown().single{it.name.endsWith("hpage")};val before=file.readBytes()
        assertThrows(Exception::class.java){ReviewedHealthPages(root,::key).receipts()}
        assertArrayEquals(before,file.readBytes())
    }
    @Test fun deletionRequiresConfirmationAndIsVerifiableAfterReopen() {
        val root=Files.createTempDirectory("SYNTHETIC-delete-").toFile();val k=key();val s=ReviewedHealthPages(root){k}
        s.confirm(id,batch(),true)
        assertThrows(IllegalArgumentException::class.java){s.delete(id,false)}
        s.delete(id,true);assertFalse(ReviewedHealthPages(root){k}.hasData());assertNull(s.read(id))
    }
    @Test fun pathTraversalAndSymlinksFailClosed() {
        val root=Files.createTempDirectory("SYNTHETIC-path-").toFile();val k=key();val s=ReviewedHealthPages(root){k}
        assertThrows(IllegalArgumentException::class.java){s.read("../outside")}
        val other=Files.createTempDirectory("SYNTHETIC-outside-")
        Files.createSymbolicLink(root.resolve(id).toPath(),other)
        assertThrows(IllegalArgumentException::class.java){s.delete(id,true)}
        assertTrue(Files.exists(other))
    }
    @Test fun explicitPageLimitDoesNotDiscardConfirmedHistory() {
        val root=Files.createTempDirectory("SYNTHETIC-limit-").toFile();val k=key();val s=ReviewedHealthPages(root){k}
        repeat(ReviewedHealthPages.MAX_PAGES){s.confirm(id,batch(it.toLong(),false),true)}
        assertThrows(IllegalArgumentException::class.java){s.confirm(id,batch(20),true)}
        assertEquals(20,s.read(id)!!.pages)
    }
}
