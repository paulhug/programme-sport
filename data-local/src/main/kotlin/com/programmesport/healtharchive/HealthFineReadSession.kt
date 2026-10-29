package com.programmesport.healtharchive

/** Request-scoped decoded pages, never a global plaintext cache. Encoded weight bounds retention,
 * not JVM heap size. Current heads and page metadata are still read on every window.
 * close drops all references, including on cancellation; immutable JSON strings cannot be zeroed. */
class HealthFineReadSession internal constructor(private val owner: HealthDataStore, val profile: HealthReadProfile? = null) : AutoCloseable {
    private data class Cached(val bytes: Int,val digest: String,val batch: ArchiveBatch)
    private val pages=LinkedHashMap<String,Cached>(4,.75f,true)
    private var closed=false
    @Synchronized internal fun checkOwner(store: HealthDataStore) { check(!closed && owner===store) { "HEALTH_READ_SESSION_INVALID" } }
    @Synchronized internal fun read(store: HealthDataStore,id: String,bytes: Int,digest: String,load: ()->ArchiveBatch): ArchiveBatch {
        checkOwner(store)
        pages[id]?.takeIf { it.bytes==bytes && it.digest==digest }?.let { profile?.add(HealthReadProfile.Phase.PAGE_HIT); return it.batch }
        pages.remove(id)
        profile?.add(HealthReadProfile.Phase.PAGE_MISS)
        val batch=load()
        profile?.add(HealthReadProfile.Phase.DECODED_BYTES,count=bytes.toLong())
        if(bytes<=MAX_ENCODED_BYTES) {
            pages[id]=Cached(bytes,digest,batch)
            while(pages.size>MAX_PAGES || pages.values.sumOf { it.bytes.toLong() }>MAX_ENCODED_BYTES)pages.remove(pages.keys.first())
        }
        return batch
    }
    @Synchronized override fun close() { closed=true;pages.clear() }
    companion object {
        const val MAX_ENCODED_BYTES=2*1024*1024
        const val MAX_PAGES=2
    }
}
