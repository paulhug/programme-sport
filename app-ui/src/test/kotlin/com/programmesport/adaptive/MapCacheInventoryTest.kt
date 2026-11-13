package com.programmesport.adaptive

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class MapCacheInventoryTest {
    private fun tile(root:File,index:Int=1,expiry:Long=100_000L,bodyBytes:Int=256*1024):File {
        val buffer=ByteArrayOutputStream()
        DataOutputStream(buffer).use {out ->
            out.writeInt(0x50534D31);out.write(ByteArray(32));out.writeLong(1_000L);out.writeLong(12L);out.writeLong(expiry)
            listOf("SYNTHETIC-private-etag","SYNTHETIC-private-validator","public,max-age=90","SYNTHETIC-private-expiry","","").forEach(out::writeUTF)
            out.writeInt(bodyBytes);out.write(ByteArray(bodyBytes){0x5a});out.write(ByteArray(32))
        }
        return File(root,index.toString(16).padStart(64,'0')+".tile").apply {writeBytes(buffer.toByteArray())}
    }
    @Test fun actualHashedTileFilesAreCountedWithoutReadingTheirBodyOrChangingTheirBytes() {
        val root=Files.createTempDirectory("cache-inventory-test-").toFile()
        try {
            val file=tile(root);val bytes=file.readBytes();val modified=file.lastModified()
            val result=MapCacheInventory.snapshot(root,nowMillis=2_000L,nanoTime={0L})
            assertEquals(true,result["inventory_complete"]);assertEquals(1,result["tile_files_observed"])
            assertEquals(file.length(),result["tile_file_bytes_observed"]);assertEquals(1,result["metadata_files_read"])
            assertEquals(1,result["metadata_expiry_in_future"])
            assertTrue((result["metadata_bytes_read"] as Int)<1024)
            assertEquals(false,result["body_or_checksum_validated"])
            assertFalse(result.toString().contains(root.absolutePath));assertFalse(result.toString().contains(file.name))
            assertFalse(result.toString().contains("SYNTHETIC"))
            assertArrayEquals(bytes,file.readBytes());assertEquals(modified,file.lastModified())
        } finally {root.deleteRecursively()}
    }
    @Test fun anIncompleteInventoryIsNotAnEmptyCacheAndMissingDirectoryIsExplicit() {
        val root=Files.createTempDirectory("cache-inventory-test-").toFile()
        try {
            tile(root,bodyBytes=0);var calls=0
            val partial=MapCacheInventory.snapshot(root,nanoTime={if(calls++==0)0L else MapCacheInventory.MAX_ELAPSED_NS+1})
            assertEquals(false,partial["inventory_complete"]);assertEquals(true,partial["entry_or_time_limit_reached"])
            val absent=MapCacheInventory.snapshot(File(root,"missing"))
            assertEquals("ABSENT",absent["status"]);assertEquals(true,absent["inventory_complete"])
            assertEquals(0,absent["tile_files_observed"])
        } finally {root.deleteRecursively()}
    }
    @Test fun expiredAndBackwardsClockMetadataAreSeparateAndNoSymlinkIsFollowed() {
        val root=Files.createTempDirectory("cache-inventory-test-").toFile()
        val link=File(root.parentFile,root.name+"-link")
        try {
            tile(root,expiry=1_500L,bodyBytes=0)
            assertEquals(1,MapCacheInventory.snapshot(root,2_000L,nanoTime={0L})["metadata_not_fresh_at_observation"])
            assertEquals(1,MapCacheInventory.snapshot(root,500L,nanoTime={0L})["metadata_clock_before_stored_at"])
            Files.createSymbolicLink(link.toPath(),root.toPath())
            val refused=MapCacheInventory.snapshot(link)
            assertEquals("ROOT_SYMLINK_REFUSED",refused["status"]);assertEquals(false,refused["inventory_complete"])
        } finally {Files.deleteIfExists(link.toPath());root.deleteRecursively()}
    }
    @Test fun metadataSamplingLimitDoesNotTruncateTheFileCountOrPretendBodyValidation() {
        val root=Files.createTempDirectory("cache-inventory-test-").toFile()
        try {
            repeat(MapCacheInventory.MAX_METADATA_FILES+1) {tile(root,it+1,bodyBytes=0)}
            val result=MapCacheInventory.snapshot(root,2_000L,nanoTime={0L})
            assertEquals(true,result["inventory_complete"])
            assertEquals(MapCacheInventory.MAX_METADATA_FILES+1,result["tile_files_observed"])
            assertEquals(MapCacheInventory.MAX_METADATA_FILES,result["metadata_files_read"])
            assertEquals(true,result["metadata_limit_reached"])
            assertEquals(false,result["body_or_checksum_validated"])
        } finally {root.deleteRecursively()}
    }
}
