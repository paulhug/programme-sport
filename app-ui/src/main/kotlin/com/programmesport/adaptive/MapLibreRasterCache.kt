package com.programmesport.adaptive

import android.content.Context
import com.programmesport.InputLimits
import com.programmesport.MapTileResponse
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.maplibre.android.offline.OfflineManager

/** Stable authorized content, separate from the ephemeral view token required by network I/O.
 * Disposable app-private cache only; it stores no URL, owner, viewport or live location record.
 * Server freshness is never extended by a read or by a new process. */
internal class MapLibreRasterContentCache(
    private val directory:File,
    maxBytes:Long=MapLibreRasterCaching.CACHE_BYTES,
    maxEntries:Int=MapLibreContentWriter.DEFAULT_ENTRIES,
    private val nowMillis:()->Long=System::currentTimeMillis,
) {
    private val writer=MapLibreContentWriter(directory,maxBytes,maxEntries)
    private val cacheLock=ReentrantLock()
    private val generation=AtomicReference<Any>(Any())
    internal fun ticket():Any=generation.get()
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
    private fun key(url:String)=digest(url.toByteArray(Charsets.UTF_8))
    private fun file(key:ByteArray):File {
        // Stable on-disk SHA-256 identity, without allocating a Formatter for each byte under cacheLock.
        val alphabet="0123456789abcdef"
        val hex=CharArray(key.size*2)
        key.forEachIndexed { index,byte ->
            val value=byte.toInt() and 255
            hex[index*2]=alphabet[value ushr 4]
            hex[index*2+1]=alphabet[value and 15]
        }
        return File(directory,String(hex)+".tile")
    }
    private fun safeRoot()=!Files.isSymbolicLink(directory.toPath()) && (!directory.exists() || directory.isDirectory)

    internal class Representation internal constructor(
        val response:MapTileResponse, val fresh:Boolean,
        internal val storedAt:Long, internal val originalAge:Long, internal val expiresAt:Long,
        internal val storedKey:ByteArray, internal val fingerprint:ByteArray, internal val generation:Any,
    )
    fun read(url:String):MapTileResponse?=lookup(url,false)?.response

    /** Expired content is retained within the same quota only for conditional validation.
     * A caller must never deliver an expired record as a local cache hit. */
    internal fun lookup(url:String,includeExpired:Boolean):Representation? {
        cacheLock.lock()
        try {
        val limit=MapResourcePayload.limit(url) ?: return null
        if(!safeRoot())return null
        val key=key(url);val file=file(key)
        if(Files.isSymbolicLink(file.toPath()) || !file.isFile)return null
        return try {
            require(file.length() in 64..(limit+32*1024).toLong())
            val bytes=file.inputStream().use {InputLimits.read(it,limit+32*1024)}
            require(bytes.size>=64)
            val payload=bytes.copyOfRange(0,bytes.size-32)
            require(MessageDigest.isEqual(digest(payload),bytes.copyOfRange(bytes.size-32,bytes.size)))
            DataInputStream(ByteArrayInputStream(payload)).use {input->
                require(input.readInt()==MAGIC)
                val storedKey=ByteArray(32).also(input::readFully)
                require(MessageDigest.isEqual(key,storedKey))
                val at=input.readLong();val originalAge=input.readLong();val expiresAt=input.readLong()
                val now=nowMillis()
                // A backwards wall-clock or the sub-second remainder cannot grant a fresh interval.
                require(at>=0 && now>=at && expiresAt>at)
                val fresh=expiresAt>now && (expiresAt-now)/1000L>=1L
                if(!fresh && !includeExpired)return null
                require(originalAge>=0)
                fun header()=input.readUTF().also {require(it.length<=1024 && '\r' !in it && '\n' !in it)}
                val etag=header();val modified=header();val policy=header()
                val expires=header();val retry=header();val rate=header()
                val size=input.readInt();require(size in 0..limit)
                val body=ByteArray(size).also(input::readFully)
                require(MapResourcePayload.cacheable(url,body))
                require(input.available()==0)
                val elapsed=now-at
                val seconds=elapsed/1000L + if(elapsed%1000L==0L)0L else 1L
                require(originalAge<=Long.MAX_VALUE-seconds)
                val response=MapTileResponse(200,body,etag,modified,policy,expires,retry,rate,
                    downloadedBytes=0,ageSeconds=originalAge+seconds)
                val originalRemaining=requireNotNull(response.copy(ageSeconds=originalAge).freshTileSeconds())
                require(at<=Long.MAX_VALUE-originalRemaining*1000L && expiresAt==at+originalRemaining*1000L)
                if(fresh)require(response.freshTileSeconds()!=null)
                Representation(response,fresh,at,originalAge,expiresAt,storedKey,bytes.copyOfRange(bytes.size-32,bytes.size),generation.get())
            }
        } catch(_:Exception) {try {writer.delete(file)} catch(_:Exception) { };null}

        } finally {cacheLock.unlock()}
    }

    fun keep(url:String,response:MapTileResponse,isCurrent:()->Boolean={true}):Boolean =
        keepFrom(ticket(),url,response,isCurrent)

    internal fun keepFrom(expected:Any,url:String,response:MapTileResponse,isCurrent:()->Boolean={true}):Boolean {
        // The response's residual lifetime starts at admission, never after a lock/IO queue.
        val admittedAt=nowMillis()
        cacheLock.lock()
        try {
        if(expected!==generation.get() || !isCurrent())return false
        if(!nativeTileRequestAllowed(url) || !safeRoot())return false
        val key=key(url);val file=file(key)
        if(Files.isSymbolicLink(file.toPath()))return false
        if(response.status==200 && response.downloadedBytes==0)return false
        val remaining=response.freshTileSeconds()
        val headers=listOf(response.etag,response.lastModified,response.cacheControl,response.expires,response.retryAfter,response.rateLimitReset)
        if(response.status!=200 || remaining==null || !MapResourcePayload.cacheable(url,response.body) ||
            headers.any {it.length>1024 || '\r' in it || '\n' in it}) {
            writer.delete(file);return false
        }
        val now=admittedAt
        if(now<0 || now>Long.MAX_VALUE-remaining*1000L) {writer.delete(file);return false}
        return writeLocked(expected,url,response,now,response.ageSeconds ?: 0L,now+remaining*1000L,isCurrent)

        } finally {cacheLock.unlock()}
    }

    /** Resolve residual age only after waiting for every cache admission monitor. */
    internal fun keepAfterWaitFrom(expected:Any,url:String,response:()->MapTileResponse,isCurrent:()->Boolean):Boolean {
        cacheLock.lock()
        try {
            if(expected!==generation.get() || !isCurrent())return false
            return keepFrom(expected,url,response(),isCurrent)
        } finally {cacheLock.unlock()}
    }
    internal fun keepRevalidatedAfterWaitFrom(expected:Any,url:String,record:Representation,
        freshMetadata:Boolean,response:()->MapTileResponse,isCurrent:()->Boolean):Boolean {
        cacheLock.lock()
        try {
            if(expected!==generation.get() || !current(record) || !isCurrent())return false
            return keepRevalidatedFrom(expected,url,record,response(),freshMetadata,isCurrent)
        } finally {cacheLock.unlock()}
    }

    internal fun current(record:Representation):Boolean=record.generation===generation.get()
    internal fun expiredBySeconds(record:Representation):Long? {
        if(!current(record))return null
        val now=nowMillis()
        if(now<record.storedAt || !current(record))return null
        val elapsed=(now-record.expiresAt).coerceAtLeast(0L)
        return elapsed/1000L + if(elapsed%1000L==0L)0L else 1L
    }

    /** A matching HTTP304 authorizes this response, not arbitrary replay or a new lifetime.
     * With no new freshness metadata, retain the previous deadline while updating validators. */
    internal fun keepRevalidatedFrom(expected:Any,url:String,record:Representation,response:MapTileResponse,
        freshMetadata:Boolean,isCurrent:()->Boolean):Boolean {
        val admittedAt=if(freshMetadata)nowMillis() else 0L
        cacheLock.lock()
        try {
            if(expected!==generation.get() || !current(record) || record.fresh || !isCurrent() ||
                !MessageDigest.isEqual(record.storedKey,key(url)) || response.status!=200 || response.httpStatus!=304 ||
                !response.body.contentEquals(record.response.body) || !nativeTileRequestAllowed(url) || !safeRoot())return false
            val headers=listOf(response.etag,response.lastModified,response.cacheControl,response.expires,response.retryAfter,response.rateLimitReset)
            if(headers.any {it.length>1024 || '\r' in it || '\n' in it} || !MapResourcePayload.cacheable(url,response.body))return false
            if(!freshMetadata) {
                if(response.cacheControl!=record.response.cacheControl)return false
                return writeLocked(expected,url,response,record.storedAt,record.originalAge,record.expiresAt,isCurrent,record.fingerprint)
            }
            val remaining=response.freshTileSeconds()
            if(remaining==null) {writer.deleteIfCurrent(file(key(url)),record.fingerprint);return false}
            val now=admittedAt
            if(now<0 || now>Long.MAX_VALUE-remaining*1000L)return false
            return writeLocked(expected,url,response,now,response.ageSeconds ?: 0L,now+remaining*1000L,isCurrent,record.fingerprint)
        } finally {cacheLock.unlock()}
    }

    private fun writeLocked(expected:Any,url:String,response:MapTileResponse,at:Long,age:Long,expiresAt:Long,
        isCurrent:()->Boolean, fingerprint:ByteArray?=null):Boolean = try {
        val key=key(url);val file=file(key)
        if(Files.isSymbolicLink(file.toPath()))false else {
            val payload=ByteArrayOutputStream()
            DataOutputStream(payload).use {out->
                out.writeInt(MAGIC);out.write(key);out.writeLong(at);out.writeLong(age);out.writeLong(expiresAt)
                listOf(response.etag,response.lastModified,response.cacheControl,response.expires,response.retryAfter,response.rateLimitReset).forEach(out::writeUTF)
                out.writeInt(response.body.size);out.write(response.body)
            }
            val bytes=payload.toByteArray()
            if(expected!==generation.get() || !isCurrent())false else writer.writeIfCurrent(file,bytes+digest(bytes),fingerprint)
        }
    } catch(_:java.io.IOException) {false} catch(_:SecurityException) {false}

    /** Retire pre-purge responses before waiting for the same lock used by reads/writes.
     * A timeout is a refusal, never a successful wipe running concurrently with a writer. */
    suspend fun purge(timeoutMillis:Long=5_000):Boolean {
        require(timeoutMillis in 1..10_000)
        generation.set(Any())
        return withContext(Dispatchers.IO) {
            if(!cacheLock.tryLock(timeoutMillis,TimeUnit.MILLISECONDS))return@withContext false
            try {
                if(!safeRoot())return@withContext false
                if(!directory.exists())return@withContext true
                val files=directory.listFiles() ?: return@withContext false
                if(files.any {Files.isSymbolicLink(it.toPath()) || !it.isFile ||
                    it.canonicalFile.parentFile!=directory.canonicalFile})return@withContext false
                files.all {it.delete() || !it.exists()}.also {if(it)writer.invalidate()}
            } catch(_:java.io.IOException) {false} catch(_:SecurityException) {false}
            finally {cacheLock.unlock()}
        }
    }

    companion object {
        private const val MAGIC=0x50534D31
    }
}

/** Metadata only: these counters distinguish SDK callbacks/content reuse from actual HTTP.
 * Successful SDK configuration is evidence of the requested limit, never proof of raster pixels. */
internal object MapLibreRasterCaching {
    const val CACHE_BYTES=500L*1024*1024
    private val ownedGate=Any()
    private var owned:MapLibreRasterContentCache?=null
    internal fun contentCache(context:Context):MapLibreRasterContentCache=synchronized(ownedGate) {
        owned ?: MapLibreRasterContentCache(File(context.applicationContext.cacheDir,"maplibre-authorized-raster-v1")).also {owned=it}
    }
    private val purgeMutex=Mutex()
    private val sdkPurgePending=AtomicBoolean()
    private val requested=AtomicBoolean()
    private val configured=AtomicLong()
    private val failed=AtomicBoolean()
    private val disk=AtomicLong()
    private val memory=AtomicLong()
    private fun increment(value:AtomicLong) {value.updateAndGet {if(it==Long.MAX_VALUE)it else it+1}}
    fun diskHit()=increment(disk)
    fun memoryHit()=increment(memory)
    fun snapshot()=MapLibreRasterCacheSnapshot(configured.get(),failed.get(),disk.get(),memory.get())

    /** SDK acknowledgment is separate from the private-cache proof. Never erase its database file.
     * No native clear is attempted with a live MapView; a slow SDK call retains the admission
     * barrier until its actual callback. The caller receives PENDING within the bounded wait. */
    suspend fun purge(context:Context,timeoutMillis:Long=5_000):MapLibreRasterPurgeResult=purgeMutex.withLock {
        require(timeoutMillis in 1..10_000)
        if(sdkPurgePending.get())return@withLock MapLibreRasterPurgeResult(false,MapLibreSdkPurge.PENDING)
        val hold=withContext(Dispatchers.Main.immediate) {GuardedMapResources.beginCachePurge()}
        var sdkOwnsHold=false
        try {
            if(!contentCache(context).purge(timeoutMillis))
                return@withLock MapLibreRasterPurgeResult(false,MapLibreSdkPurge.NOT_ATTEMPTED)
            if(!withContext(Dispatchers.Main.immediate) {GuardedMapResources.initialize(context)})
                return@withLock MapLibreRasterPurgeResult(true,MapLibreSdkPurge.UNAVAILABLE_RUNTIME)
            val done=CompletableDeferred<MapLibreSdkPurge>()
            val finished=AtomicBoolean()
            withContext(NonCancellable+Dispatchers.Main.immediate) {
                // Compose creates/destroys MapViews on Main; admission stays closed through callback.
                if(NativeMapDiagnostics.created.get()!=NativeMapDiagnostics.destroyed.get() || GuardedMapResources.hasViews()) {
                    done.complete(MapLibreSdkPurge.ACTIVE_VIEWS)
                    return@withContext
                }
                sdkPurgePending.set(true)
                sdkOwnsHold=true
                fun finish(result:MapLibreSdkPurge) {
                    if(!finished.compareAndSet(false,true))return
                    hold.close()
                    sdkPurgePending.set(false)
                    done.complete(result)
                }
                try {
                    OfflineManager.getInstance(context.applicationContext).clearAmbientCache(object:OfflineManager.FileSourceCallback {
                        override fun onSuccess() {finish(MapLibreSdkPurge.ACKNOWLEDGED)}
                        override fun onError(message:String) {finish(MapLibreSdkPurge.FAILED)}
                    })
                } catch(failure:Throwable) {
                    finish(MapLibreSdkPurge.FAILED)
                    if(com.programmesport.ScreenFailures.fatal(failure))throw failure
                }
            }
            MapLibreRasterPurgeResult(true,withTimeoutOrNull(timeoutMillis) {done.await()} ?: MapLibreSdkPurge.PENDING)
        } finally {if(!sdkOwnsHold)hold.close()}
    }

    fun configureSdk(context:Context) {
        if(!requested.compareAndSet(false,true))return
        try {
            OfflineManager.getInstance(context.applicationContext).setMaximumAmbientCacheSize(CACHE_BYTES,
                object:OfflineManager.FileSourceCallback {
                    override fun onSuccess() {configured.set(CACHE_BYTES)}
                    override fun onError(message:String) {failed.set(true)}
                })
        } catch(failure:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(failure))throw failure
            failed.set(true)
        }
    }
}

internal data class MapLibreRasterCacheSnapshot(
    val sdkConfiguredBytes:Long,
    val sdkConfigurationFailed:Boolean,
    val contentDiskHits:Long,
    val sessionMemoryHits:Long,
)

/** ACKNOWLEDGED is the official ambient-clear callback, not a guarantee for future map activity.
 * Offline SDK regions, if any, are deliberately outside clearAmbientCache's contract. */
internal enum class MapLibreSdkPurge { ACKNOWLEDGED, PENDING, ACTIVE_VIEWS, UNAVAILABLE_RUNTIME, FAILED, NOT_ATTEMPTED }
internal data class MapLibreRasterPurgeResult(val contentCleared:Boolean,val sdk:MapLibreSdkPurge)
