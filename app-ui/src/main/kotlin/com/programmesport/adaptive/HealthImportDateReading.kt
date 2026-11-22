package com.programmesport.adaptive

import com.programmesport.healtharchive.ArchiveBatch
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Immutable run identity, avoiding deep task/payload equality on the UI thread. */
internal class HealthImportReadOwner(private val value:Any) {
    override fun equals(other:Any?)=other is HealthImportReadOwner && other.value===value
    override fun hashCode()=System.identityHashCode(value)
    override fun toString()="HealthImportReadOwner(REDACTED)"
}

/** One composition/run/source epoch. Retains only one instant per displayed family,
 * an ordinal and a page-metadata digest; never a record, fields or decoded batch. */
internal class HealthImportDateReading(families:Set<String>) {
    // A Map.keys view would retain the whole run/task map behind those strings.
    private val families=families.toSet()
    private val gate=Mutex()
    private var pages=0
    private var prefix:String?=null
    private var latest:Map<String,Instant> = emptyMap()

    suspend fun read(expectedPages:Int,stamp:(Int)->String?,page:(Int)->ArchiveBatch):Map<String,Instant> = gate.withLock {
        require(expectedPages>=0)
        withContext(Dispatchers.IO) {
            val owner=currentCoroutineContext()
            fun current()=owner.ensureActive()
            current()
            val before=checkNotNull(stamp(expectedPages)) {"HEALTH_IMPORT_CHANGED"}
            val reuse=pages<=expectedPages && prefix!=null && (if(pages==expectedPages)before else stamp(pages))==prefix
            val values=if(reuse)latest.toMutableMap() else mutableMapOf<String,Instant>()
            val from=if(reuse)pages else 0
            for(ordinal in from until expectedPages) {
                current()
                // Only scalar dates survive this iteration; one raw batch at a time.
                page(ordinal).upserts.forEach {record->
                    current()
                    if(record.key.type in families) {
                        val measured=Instant.parse(record.time.end ?: record.time.start)
                        if(values[record.key.type]?.let {measured>it}!=false)values[record.key.type]=measured
                    }
                }
                yield()
            }
            current()
            check(stamp(expectedPages)==before) {"HEALTH_IMPORT_CHANGED"}
            current()
            latest=values.toMap();pages=expectedPages;prefix=before
            latest
        }
    }
}
