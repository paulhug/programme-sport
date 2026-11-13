package com.programmesport.adaptive

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.channels.Channels
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption

/** Read-only bounded inventory of app content-cache metadata. Never reads bodies/checksums,
 * admits a cached response, creates/deletes a file, follows a symlink, or returns names/paths. */
internal object MapCacheInventory {
    private const val MAGIC=0x50534D31
    const val MAX_ENTRIES=32_768
    const val MAX_METADATA_FILES=256
    const val MAX_METADATA_BYTES=512*1024
    const val MAX_ELAPSED_NS=500_000_000L
    private val tileName=Regex("[0-9a-f]{64}\\.tile")
    private class BudgetExceeded:IOException()
    private class Budget(var remaining:Int=MAX_METADATA_BYTES)
    private class Bounded(private val source:InputStream,private val budget:Budget):InputStream() {
        var consumed=0L
        override fun read():Int {if(budget.remaining<=0)throw BudgetExceeded();val v=source.read();if(v>=0){budget.remaining--;consumed++};return v}
        override fun read(bytes:ByteArray,offset:Int,length:Int):Int {
            if(length==0)return 0
            if(budget.remaining<=0)throw BudgetExceeded()
            val n=source.read(bytes,offset,minOf(length,budget.remaining))
            if(n>0){budget.remaining-=n;consumed+=n};return n
        }
    }
    fun snapshot(directory:File,nowMillis:Long=System.currentTimeMillis(),nanoTime:()->Long=System::nanoTime):Map<String,Any> {
        val began=nanoTime();val budget=Budget();val headers=MapCacheCounters()
        var scanned=0;var tiles=0;var tileBytes=0L;var other=0;var unsafe=0;var read=0
        var expired=0;var futureClock=0;var freshMetadata=0;var unreadable=0
        var truncated=false;var metadataLimited=false;var status="COMPLETE"
        try {
            if(Files.isSymbolicLink(directory.toPath()))status="ROOT_SYMLINK_REFUSED"
            else if(!directory.exists())status="ABSENT"
            else if(!directory.isDirectory)status="ROOT_NOT_DIRECTORY"
            else Files.newDirectoryStream(directory.toPath()).use { entries ->
                for(path in entries) {
                    if(scanned>=MAX_ENTRIES || nanoTime()-began>=MAX_ELAPSED_NS){truncated=true;break}
                    scanned++
                    if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)){unsafe++;continue}
                    if(!tileName.matches(path.fileName.toString())){other++;continue}
                    val bytes=Files.size(path);tiles++;tileBytes=Math.addExact(tileBytes,bytes)
                    if(read>=MAX_METADATA_FILES || budget.remaining<=0){metadataLimited=true;continue}
                    try {
                        Files.newByteChannel(path,setOf(StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)).use { channel ->
                            val bounded=Bounded(Channels.newInputStream(channel),budget)
                            val input=DataInputStream(bounded)
                            require(input.readInt()==MAGIC)
                            require(input.skipBytes(32)==32) // hashed identity is skipped, never returned
                            val storedAt=input.readLong();val age=input.readLong();val expiresAt=input.readLong()
                            require(storedAt>=0 && age>=0)
                            fun header(keep:Boolean):String? {
                                val n=input.readUnsignedShort();require(n<=3072)
                                val bytes=ByteArray(n+2);bytes[0]=(n ushr 8).toByte();bytes[1]=n.toByte()
                                input.readFully(bytes,2,n)
                                return if(keep)DataInputStream(ByteArrayInputStream(bytes)).readUTF().also {require(it.length<=1024)} else null
                            }
                            header(false);header(false) // validators are neither decoded nor retained
                            val policy=header(true);val expires=header(true)
                            header(false);header(false)
                            val bodyBytes=input.readInt();require(bodyBytes>=0)
                            require(channel.size()==bounded.consumed+bodyBytes.toLong()+32L)
                            read++
                            // The format has no original Date field; do not invent it from storedAt.
                            headers.observeResponseHeaders(200,policy,age.toString(),null,expires)
                            when {
                                nowMillis<storedAt->futureClock++
                                expiresAt<=nowMillis || (expiresAt-nowMillis)/1000L<1L->expired++
                                else->freshMetadata++
                            }
                        }
                    } catch(_:BudgetExceeded) {metadataLimited=true}
                    catch(_:Exception) {unreadable++}
                }
            }
        } catch(_:Exception) {status="IO_UNAVAILABLE"}
        return mapOf("schema" to "map-content-cache-inventory-v1","status" to status,
            "inventory_complete" to (status in setOf("COMPLETE","ABSENT") && !truncated),
            "scanned_entries" to scanned,"tile_files_observed" to tiles,"tile_file_bytes_observed" to tileBytes,
            "other_regular_files_observed" to other,"non_regular_entries_refused" to unsafe,
            "metadata_files_read" to read,"metadata_not_fresh_at_observation" to expired,
            "metadata_clock_before_stored_at" to futureClock,"metadata_expiry_in_future" to freshMetadata,
            "metadata_unreadable" to unreadable,"entry_or_time_limit_reached" to truncated,
            "metadata_limit_reached" to metadataLimited,"metadata_bytes_read" to MAX_METADATA_BYTES-budget.remaining,
            "maximum_entries" to MAX_ENTRIES,"maximum_metadata_files" to MAX_METADATA_FILES,
            "maximum_metadata_bytes" to MAX_METADATA_BYTES,"elapsed_ns" to (nanoTime()-began).coerceAtLeast(0),
            "body_or_checksum_validated" to false,"atomic_filesystem_snapshot" to false,"original_server_date_persisted_by_this_format" to false,
            "not_a_cache_admission" to true,"header_categories" to headers.snapshot().filterKeys {it in MapCacheHeaderCategory.entries.filterNot {c->c.name.startsWith("RESPONSE_") || c.name.startsWith("DATE_") || c.name.startsWith("DELIVERY_")}.map {c->c.name}})
    }
}
