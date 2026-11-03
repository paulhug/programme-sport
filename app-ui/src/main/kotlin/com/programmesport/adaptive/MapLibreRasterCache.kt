package com.programmesport.adaptive

import android.content.Context
import com.programmesport.InputLimits
import com.programmesport.MapDiskCache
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
    maxEntries:Int=2048,
    private val nowMillis:()->Long=System::currentTimeMillis,
) {
    private val writer=MapDiskCache(directory,maxBytes,maxEntries)
    private val cacheLock=ReentrantLock()
    private val generation=AtomicReference<Any>(Any())
    internal fun ticket():Any=generation.get()
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
    private fun key(url:String)=digest(url.toByteArray(Charsets.UTF_8))
    private fun file(key:ByteArray)=File(directory,key.joinToString("") {"%02x".format(it)}+".tile")
    private fun safeRoot()=!Files.isSymbolicLink(directory.toPath()) && (!directory.exists() || directory.isDirectory)

    fun read(url:String):MapTileResponse? {
        cacheLock.lock()
        try {
        if(!nativeTileRequestAllowed(url) || !safeRoot())return null
        val key=key(url);val file=file(key)
        if(Files.isSymbolicLink(file.toPath()) || !file.isFile)return null
        return try {
            require(file.length() in 64..MAX_RECORD.toLong())
            val bytes=file.inputStream().use {InputLimits.read(it,MAX_RECORD)}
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
                require(at>=0 && now>=at && expiresAt>now && (expiresAt-now)/1000L>=1L)
                require(originalAge>=0)
                fun header()=input.readUTF().also {require(it.length<=1024 && '\r' !in it && '\n' !in it)}
                val etag=header();val modified=header();val policy=header()
                val expires=header();val retry=header();val rate=header()
                val size=input.readInt();require(size in 1..SafeTileImages.MAX_BYTES)
                val body=ByteArray(size).also(input::readFully)
                require(input.available()==0)
                val elapsed=now-at
                val seconds=elapsed/1000L + if(elapsed%1000L==0L)0L else 1L
                require(originalAge<=Long.MAX_VALUE-seconds)
                MapTileResponse(200,body,etag,modified,policy,expires,retry,rate,
                    downloadedBytes=0,ageSeconds=originalAge+seconds).also {require(it.freshTileSeconds()!=null)}
            }
        } catch(_:Exception) {try {file.delete()} catch(_:Exception) { };null}

        } finally {cacheLock.unlock()}
    }

    fun keep(url:String,response:MapTileResponse,isCurrent:()->Boolean={true}):Boolean =
        keepFrom(ticket(),url,response,isCurrent)

    internal fun keepFrom(expected:Any,url:String,response:MapTileResponse,isCurrent:()->Boolean={true}):Boolean {
        cacheLock.lock()
        try {
        if(expected!==generation.get() || !isCurrent())return false
        if(!nativeTileRequestAllowed(url) || !safeRoot())return false
        val key=key(url);val file=file(key)
        if(Files.isSymbolicLink(file.toPath()))return false
        if(response.status==200 && response.downloadedBytes==0)return false
        val remaining=response.freshTileSeconds()
        val headers=listOf(response.etag,response.lastModified,response.cacheControl,response.expires,response.retryAfter,response.rateLimitReset)
        if(response.status!=200 || remaining==null || !SafeTileImages.acceptable(response.body) ||
            headers.any {it.length>1024 || '\r' in it || '\n' in it}) {
            file.delete();return false
        }
        val now=nowMillis()
        if(now<0 || now>Long.MAX_VALUE-remaining*1000L) {file.delete();return false}
        // Never follow unexpected links while the existing bounded writer enumerates this directory.
        if(directory.listFiles().orEmpty().any {Files.isSymbolicLink(it.toPath())})return false
        return try {
            val payload=ByteArrayOutputStream()
            DataOutputStream(payload).use {out->
                out.writeInt(MAGIC);out.write(key);out.writeLong(now);out.writeLong(response.ageSeconds ?: 0L)
                out.writeLong(now+remaining*1000L)
                headers.forEach(out::writeUTF)
                out.writeInt(response.body.size);out.write(response.body)
            }
            val bytes=payload.toByteArray()
            if(expected!==generation.get() || !isCurrent())return false
            writer.write(file,bytes+digest(bytes))
        } catch(_:java.io.IOException) {false} catch(_:SecurityException) {false}

        } finally {cacheLock.unlock()}
    }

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
                files.all {it.delete() || !it.exists()}
            } catch(_:java.io.IOException) {false} catch(_:SecurityException) {false}
            finally {cacheLock.unlock()}
        }
    }

    companion object {
        private const val MAGIC=0x50534D31
        private const val MAX_RECORD=SafeTileImages.MAX_BYTES+32*1024
    }
}

/** Metadata only: these counters distinguish SDK callbacks/content reuse from actual HTTP.
 * Successful SDK configuration is evidence of the requested limit, never proof of raster pixels. */
internal object MapLibreRasterCaching {
    const val CACHE_BYTES=200L*1024*1024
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
