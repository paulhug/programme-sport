package com.programmesport.adaptive

import android.content.Context
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.programmesport.regional.RegionalLabels
import org.maplibre.android.style.layers.TransitionOptions
import android.os.Build
import android.os.Bundle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.*
import org.maplibre.android.MapLibre
import org.maplibre.android.ModuleProvider
import org.maplibre.android.ModuleProviderImpl
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.http.HttpRequest
import org.maplibre.android.http.HttpResponder
import org.maplibre.android.log.Logger
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.*

/** Per-view admission remains explicit; the official MapLibre HTTP implementation owns
 * scheduling, HTTP/2 and cancellation. Guards retain exact hosts, bounded bodies and no
 * redirects; native offline bulk downloads remain disabled on public OSM. */
/**
 * B3 — user camera gestures read straight from the SDK gesture detector (move, zoom, rotate, tilt).
 *
 * MapLibre's [org.maplibre.android.maps.CameraChangeDispatcher] forwards
 * `onCameraMoveStarted` only while the camera is idle. A product ease (GPS/search centering,
 * angle request) sets it to "moving", so the `REASON_API_GESTURE` start of a gesture that
 * interrupts that ease is swallowed (and coalesced with the pending idle). The renderer then
 * never retired its command and re-framed the camera over the person's viewport.
 * `MapGestureDetector` notifies these listeners on gesture begin, synchronously and
 * independently of the dispatcher, so the person's gesture always wins.
 */
internal class MapUserCameraGestures(private val began: () -> Unit) {
    private val move = object : MapLibreMap.OnMoveListener {
        override fun onMoveBegin(detector: org.maplibre.android.gestures.MoveGestureDetector) = began()
        override fun onMove(detector: org.maplibre.android.gestures.MoveGestureDetector) = Unit
        override fun onMoveEnd(detector: org.maplibre.android.gestures.MoveGestureDetector) = Unit
    }
    private val scale = object : MapLibreMap.OnScaleListener {
        override fun onScaleBegin(detector: org.maplibre.android.gestures.StandardScaleGestureDetector) = began()
        override fun onScale(detector: org.maplibre.android.gestures.StandardScaleGestureDetector) = Unit
        override fun onScaleEnd(detector: org.maplibre.android.gestures.StandardScaleGestureDetector) = Unit
    }
    private val rotate = object : MapLibreMap.OnRotateListener {
        override fun onRotateBegin(detector: org.maplibre.android.gestures.RotateGestureDetector) = began()
        override fun onRotate(detector: org.maplibre.android.gestures.RotateGestureDetector) = Unit
        override fun onRotateEnd(detector: org.maplibre.android.gestures.RotateGestureDetector) = Unit
    }
    private val shove = object : MapLibreMap.OnShoveListener {
        override fun onShoveBegin(detector: org.maplibre.android.gestures.ShoveGestureDetector) = began()
        override fun onShove(detector: org.maplibre.android.gestures.ShoveGestureDetector) = Unit
        override fun onShoveEnd(detector: org.maplibre.android.gestures.ShoveGestureDetector) = Unit
    }
    fun attach(map: MapLibreMap) {
        map.addOnMoveListener(move); map.addOnScaleListener(scale)
        map.addOnRotateListener(rotate); map.addOnShoveListener(shove)
    }
    fun detach(map: MapLibreMap) {
        map.removeOnMoveListener(move); map.removeOnScaleListener(scale)
        map.removeOnRotateListener(rotate); map.removeOnShoveListener(shove)
    }
}

internal object GuardedMapResources {
    /** Aggregate for local diagnostics only; it never authorises a request. */
    val online = AtomicBoolean(false)
    val failures=MutableStateFlow(0)
    /** Tuiles du fond reçues : quelques refus isolés au milieu d'une carte pleine ne sont pas une panne. */
    val successes=MutableStateFlow(0)
    /** Recette 19/11 : le bandeau ne parle que d'un fond réellement absent (plus d'une tuile sur cinq refusée). */
    fun broken(failures:Int,successes:Int):Boolean = failures>0 && failures*4 >= successes
    fun reset() { failures.value=0; successes.value=0 }
    private val gate=Any()
    private val views=mutableMapOf<String,Boolean>()
    private val purgeState=MutableStateFlow(false)
    internal val cachePurge=purgeState.asStateFlow()
    internal class Permit private constructor(val view:String,val cacheOnly:Boolean) {
        internal constructor(view:String):this(view,false)
        val active=AtomicBoolean(true)
        companion object {fun cached(view:String)=Permit(view,true)}
    }
    private val requests=mutableMapOf<GuardedTileRequest,Permit>()
    /** Opaque routing metadata, removed before allowlist validation and every network call. */
    private const val OWNER="__ps_map_view="
    internal var httpAttempt: (() -> Unit)? = null
    class View internal constructor(internal val key:String):AutoCloseable {
        private val epochState=MutableStateFlow(newSdkEpoch())
        internal val sdkEpoch=epochState.asStateFlow()
        fun setOnline(enabled:Boolean) {
            if(update(key,enabled,false) && enabled) epochState.value=newSdkEpoch()
        }
        /** SDK errors belong to its tileset identity, never to canonical HTTP/cache URLs. */
        internal fun refreshSdkIdentity() {
            if(synchronized(gate) {views[key]==true && !purgeState.value}) epochState.value=newSdkEpoch()
        }
        fun tileUrl(url:String)=tileUrl(url,epochState.value)
        internal fun tileUrl(url:String,epoch:String):String {
            require(epoch.length==32 && epoch.all {it in '0'..'9' || it in 'a'..'f'})
            return url+(if('?' in url) "&" else "?")+OWNER+key+"&__ps_map_epoch="+epoch
        }
        override fun close() {update(key,false,true)}
    }
    private fun newSdkEpoch()=java.util.UUID.randomUUID().toString().replace("-","")
    fun openView():View {
        val view=synchronized(gate) {
            val key=java.util.UUID.randomUUID().toString().replace("-","")
            views[key]=false;View(key)
        }
        try {syncSdkResourceAccess()} catch(failure:Throwable) {
            // No caller owns this token yet, so a failed SDK publication must retire it here.
            try {view.close()} catch(cleanup:Throwable) {if(cleanup!==failure)failure.addSuppressed(cleanup)}
            throw failure
        }
        return view
    }
    private fun update(key:String,enabled:Boolean,remove:Boolean):Boolean {
        var changed=false
        val retired=synchronized(gate) {
            if(key !in views)emptyList() else {
                changed=views[key]!=enabled
                if(remove)views.remove(key) else views[key]=enabled
                online.set(views.values.any {it})
                if(!enabled)requests.filterValues {it.view==key && (remove || !it.cacheOnly)}.map { (request,permit)->
                    permit.active.set(false);request to permit
                } else emptyList()
            }
        }
        // Never enter a responder/JNI lock while holding the resource registry lock.
        try {retired.forEach {(request,permit)->request.revokeConsent(permit)}}
        finally {syncSdkResourceAccess()}
        return changed
    }
    fun permitted(permit:Permit?):Boolean=synchronized(gate) {
        !purgeState.value && permit!=null && !permit.cacheOnly && permit.active.get() && views[permit.view]==true
    }
    /** Existing view ownership admits local content; it never grants a new network request. */
    internal fun ownsView(key:String?):Boolean=synchronized(gate) {key!=null && key in views}
    internal fun readable(permit:Permit?):Boolean=synchronized(gate) {
        permit!=null && permit.active.get() && permit.view in views
    }
    internal fun registerCached(request:GuardedTileRequest,key:String?):Permit?=synchronized(gate) {
        if(purgeState.value || key==null || key !in views)null else Permit.cached(key).also {requests[request]=it}
    }
    fun register(request:GuardedTileRequest,key:String?):Permit?=synchronized(gate) {
        if(purgeState.value || key==null || views[key]!=true)null else Permit(key).also {requests[request]=it}
    }
    internal fun hasViews():Boolean=synchronized(gate) {views.isNotEmpty()}
    internal fun remember(permit:Permit?,url:String,response:MapTileResponse):Boolean =
        rememberAt(permit,url,response,System.nanoTime())
    internal fun rememberAt(permit:Permit?,url:String,response:MapTileResponse,receivedAtNanos:Long):Boolean=synchronized(gate) {
        if(!permitted(permit))false else {SeenTiles.keepAt(url,response,receivedAtNanos);true}
    }
    internal fun beginCachePurge():AutoCloseable = try {
        val retired=synchronized(gate) {
            check(!purgeState.value)
            purgeState.value=true
            views.clear();online.set(false)
            SeenTiles.clear()
            requests.map {(request,permit)->permit.active.set(false);request to permit}
        }
        retired.forEach {(request,permit)->request.revokeConsent(permit)}
        val open=AtomicBoolean(true)
        AutoCloseable {if(open.compareAndSet(true,false)) {
            synchronized(gate) {purgeState.value=false}
            syncSdkResourceAccess()
        }}
    } finally {syncSdkResourceAccess()}
    fun unregister(request:GuardedTileRequest) {
        synchronized(gate) {requests.remove(request)?.active?.set(false)}
    }
    internal val activeRequests get()=synchronized(gate) {requests.size}
    internal val activeViews get()=synchronized(gate) {views.values.count {it}}
    internal fun resource(value:String):Pair<String,String>? {
        val match=Regex("([?&])"+OWNER+"([0-9a-f]{32})(?:&__ps_map_epoch=([0-9a-f]{32}))?$").find(value) ?: return null
        return match.groupValues[2] to value.substring(0,match.range.first)
    }
    /** Isolated fixture cleanup only; normal disposal retires exactly its own view. */
    internal fun revokeAll() {
        val retired=synchronized(gate) {views.keys.toList()}
        try {retired.forEach {update(it,false,true)}} finally {syncSdkResourceAccess()}
    }
    private var installed = false
    private var installedFactory:ModuleProvider?=null
    private val localResourceAccess=NativeMapLocalResourceAccess {MapLibre.setConnected(it)}
    @Synchronized private fun syncSdkResourceAccess() {
        val state=synchronized(gate) {views.isNotEmpty() to purgeState.value}
        val factoryOwned=installed && installedFactory!=null && MapLibre.getModuleProvider()===installedFactory
        localResourceAccess.update(factoryOwned,state.first,state.second)
    }
    @Synchronized fun initialize(context: Context): Boolean {
        if (Build.FINGERPRINT.contains("robolectric", ignoreCase = true)) return false
        return runCatching {
            if (!installed) {
                val standard = ModuleProviderImpl()
                val contentCache=MapLibreRasterCaching.contentCache(context.applicationContext)
                val bundledGlyphs=BundledMapGlyphs(context.applicationContext.assets::open)
                val osNetwork=context.applicationContext.getSystemService(ConnectivityManager::class.java)
                val factory=object : ModuleProvider by standard {
                    override fun createHttpRequest(): HttpRequest = GuardedTileRequest().usingContentCache(contentCache).usingBundledGlyphs(bundledGlyphs)
                        .usingNetworkAvailability {nativeMapOsNetworkAvailable(osNetwork)}
                        .usingOfflineAvailability {nativeMapOsConnectivity(osNetwork)==NativeMapOsConnectivity.DISCONNECTED}
                }
                MapLibre.setModuleProvider(factory)
                // SDK resource errors may contain tile URLs (and therefore map coordinates).
                // The product's generic status remains available without a native URL log.
                Logger.setVerbosity(Logger.NONE)
                MapLibre.getInstance(context.applicationContext)
                MapLibreSdkTileTransport.install()
                // SDK13.6.1 requires this before a MapView loads its first style.
                MapLibreRasterCaching.configureSdk(context.applicationContext)
                installedFactory=factory
                installed = true
                syncSdkResourceAccess()
            }
            true
        }.getOrDefault(false)
    }
}

/** Session memory only. A style reload must not download the same visible grid again.
 * Nothing is written to disk and the address is not logged. The key is the tile URL
 * after the per-view owner token has been removed. */
internal object SeenTiles {
    private val bodies = MapTileMemory()
    fun read(url: String): MapTileResponse? = bodies.read(url)
    fun keep(url: String, response: MapTileResponse) = bodies.keep(url, response)
    fun keepAt(url:String,response:MapTileResponse,receivedAtNanos:Long) = bodies.keepAt(url,response,receivedAtNanos)
    fun clear() = bodies.clear()
}

internal class GuardedTileRequest(
    private val fetch:suspend (String,String,String)->MapTileResponse={url,etag,modified->MapLibreSdkTileTransport().response(url,etag,modified)},
    private val load:(suspend (String)->ByteArray?)?=null,
    private val visibleLoad:Boolean=true,
) : HttpRequest {
    private val gate = Any()
    private var job: Job? = null
    private var completion: HttpResponder? = null
    private var permit:GuardedMapResources.Permit?=null
    private var contentCache:MapLibreRasterContentCache?=null
    private var networkAvailable:()->Boolean={true}
    internal fun usingNetworkAvailability(check:()->Boolean):GuardedTileRequest=apply {
        synchronized(gate) {kotlin.check(job==null && completion==null);networkAvailable=check}
    }
    private var offlineAvailable:()->Boolean={false}
    internal fun usingOfflineAvailability(checkDisconnected:()->Boolean):GuardedTileRequest=apply {
        synchronized(gate) {kotlin.check(job==null && completion==null);offlineAvailable=checkDisconnected}
    }
    private var bundledGlyphs:BundledMapGlyphs?=null
    internal fun usingBundledGlyphs(glyphs:BundledMapGlyphs):GuardedTileRequest=apply {
        synchronized(gate) {check(job==null && completion==null);bundledGlyphs=glyphs}
    }
    internal fun usingContentCache(cache:MapLibreRasterContentCache):GuardedTileRequest=apply {
        synchronized(gate) {check(job==null && completion==null);contentCache=cache}
    }
    override fun executeRequest(responder: HttpResponder, nativePtr: Long, resourceUrl: String,
        dataRange: String, etag: String, modified: String, offlineUsage: Boolean) {
        MapCacheDiagnostics.event(MapCacheEvent.SDK_BRIDGE_EXECUTE)
        GuardedMapResources.httpAttempt?.invoke()
        synchronized(gate) {
            job?.cancel()
            GuardedMapResources.unregister(this)
            completion = responder
            val resource=GuardedMapResources.resource(resourceUrl)
            val owner=resource?.first
            var admitted=GuardedMapResources.register(this,owner)
            permit=admitted
            val cacheTicket=contentCache?.ticket()
            job = CoroutineScope(Dispatchers.IO).launch {
                // Font delivery is not a geographic tile success/refusal. In particular a
                // bundled glyph must never clear a failed basemap request's diagnostic.
                val visibleLoad = this@GuardedTileRequest.visibleLoad &&
                    (com.programmesport.map.VectorBasemapSource.resource(resource?.second.orEmpty())?.kind !=
                        com.programmesport.map.VectorBasemapSource.Kind.GLYPH) &&
                    // Altitude tiles only add relief: a missing one never reads as a failed basemap.
                    !resource?.second.orEmpty().let { it.contains("elevation-tiles-prod") || it.contains("tile-cyclosm") || it.contains("waymarkedtrails") || it.contains("tiles.maps.eox.at") || com.programmesport.OpenOrthophotos.ALL.any { o -> it.contains(o.host) } }
                val attempt = MapLoadCenter.retries.value
                var queued = 0L
                var observation: TileObservation? = null
                var started = 0L
                var queueMs = 0L
                var provider = TileProvider.IGN
                try {
                    // Bulk native offline packs remain closed. A cache hit is a local read,
                    // but it must still belong to this live view and pass the exact allowlist.
                    if (!GuardedMapResources.ownsView(owner)) {
                        MapCacheDiagnostics.event(MapCacheEvent.OWNER_DENIED)
                        throw IllegalStateException("Fond distant désactivé")
                    }
                    if(offlineUsage) {
                        MapCacheDiagnostics.event(MapCacheEvent.BULK_USAGE_REFUSED)
                        throw IllegalStateException("Fond distant désactivé")
                    }
                    // Reject style/fonts/sprites, redirects and unapproved hosts before I/O.
                    val url=requireNotNull(resource).second
                    require(nativeTileRequestAllowed(url)) { "Ressource cartographique non autorisée" }
                    require(dataRange.isEmpty()) {"Ressource raster partielle non prise en charge"}
                    provider = when {
                        com.programmesport.map.VectorBasemapSource.resource(url) != null -> TileProvider.OPEN_FREE_MAP
                        url.startsWith("https://tile.openstreetmap.org/") -> TileProvider.OSM
                        url.startsWith("https://s3.amazonaws.com/elevation-tiles-prod/") -> TileProvider.TERRAIN
                        url.contains("tile-cyclosm") || url.contains("waymarkedtrails") || url.contains("tiles.maps.eox.at") || com.programmesport.OpenOrthophotos.ALL.any { url.contains(it.host) } -> TileProvider.OVERLAY
                        else -> TileProvider.IGN
                    }
                    if(admitted==null) {
                        // Register local reads too: close() must retire their responder exactly once.
                        val ongoing=currentCoroutineContext()
                        synchronized(gate) {
                            if(ongoing.isActive && job===ongoing[Job] && completion===responder) {
                                admitted=GuardedMapResources.registerCached(this@GuardedTileRequest,owner)
                                permit=admitted
                            }
                        }
                        require(admitted!=null) {"Fond distant désactivé"}
                    }
                    currentCoroutineContext().ensureActive()
                    if(visibleLoad)MapLoadCenter.expect(attempt)
                    queued = System.nanoTime()
                    var observedAtNanos:Long?=null
                    fun agedResponse(value:MapTileResponse):MapTileResponse =
                        if(value.status==304 && value.cacheControl.isEmpty())value
                        else observedAtNanos?.let {MapTileDeliveryFreshness.afterWait(value,System.nanoTime()-it)} ?: value
                    var revalidation:MapLibreRasterContentCache.Representation?=null
                    var validated:MapLibreRasterContentCache.Representation?=null
                    var renewedFreshness=false
                    suspend fun network(): MapTileResponse {
                        // A live SDK backend can still serve local content while Android is offline.
                        // Do not mistake SDK connectivity override for actual network availability.
                        require(networkAvailable()) {"Réseau cartographique indisponible"}
                        currentCoroutineContext().ensureActive()
                        require(GuardedMapResources.permitted(admitted)) {"Fond distant désactivé"}
                        queueMs = (System.nanoTime() - queued) / 1_000_000
                        if(visibleLoad)MapLoadCenter.noteRequest(attempt)
                        started = System.nanoTime()
                        val previous=revalidation
                        val requestEtag=previous?.response?.etag ?: etag
                        val requestModified=previous?.response?.lastModified ?: modified
                        val received = if (load != null) MapTileResponse(200, requireNotNull(load.invoke(url))) else fetch(url, requestEtag, requestModified)
                        observedAtNanos=System.nanoTime()
                        // A transport can finish after cancellation. No stale body, failure or
                        // diagnostic is allowed to mutate the replacement attempt or session cache.
                        currentCoroutineContext().ensureActive()
                        val result=if(received.status==304 && previous!=null) {
                            if(contentCache?.current(previous)!=true || cacheTicket!==previous.generation)
                                throw CancellationException("Map cached representation retired")
                            validated=previous
                            // Empty 304 freshness never restarts the original deadline. The HTTP
                            // adapter normalizes explicit Expires/Cache-Control into remaining max-age.
                            renewedFreshness=received.cacheControl.isNotEmpty()
                            received.copy(status=200,body=previous.response.body,
                                etag=received.etag.ifEmpty {previous.response.etag},
                                lastModified=received.lastModified.ifEmpty {previous.response.lastModified},
                                cacheControl=received.cacheControl.ifEmpty {previous.response.cacheControl},
                                expires=received.expires.ifEmpty {previous.response.expires},
                                ageSeconds=if(renewedFreshness)received.ageSeconds ?: 0L else previous.response.ageSeconds)
                        } else received
                        observation = TileObservation(provider, result.httpStatus, result.status, result.downloadedBytes,
                            (System.nanoTime() - started) / 1_000_000, queueMs)
                        return result
                    }
                    var diskReuse=false
                    var stale:MapLibreRasterContentCache.Representation?=null
                    val deliveryContext=currentCoroutineContext()
                    fun stalePermitted(record:MapLibreRasterContentCache.Representation):Boolean {
                        // An unavailable network can mean UNKNOWN. Only this separate, positive
                        // OS-disconnection observation can admit stale private content.
                        if(!GuardedMapResources.readable(admitted))return false
                        val disconnected=offlineAvailable()
                        deliveryContext.ensureActive()
                        val expiredBy=contentCache?.expiredBySeconds(record) ?: return false
                        deliveryContext.ensureActive()
                        // Revocation marks this registered permit inactive before waiting for
                        // the responder gate. Recheck that flag after the OS/clock probes.
                        return MapOfflineReusePolicy.allowStale(record.response.cacheControl,expiredBy,
                            admitted?.active?.get()==true && contentCache?.current(record)==true,disconnected)
                    }
                    var bundledReuse=false
                    var diskUnavailable=false
                    fun remembered():MapTileResponse? {
                        // Only after exact resource admission and a live owner. Bundled Latin names
                        // remain available offline; they grant no remote request or sibling consent.
                        bundledGlyphs?.read(url)?.let {
                            bundledReuse=true;MapCacheDiagnostics.event(MapCacheEvent.BUNDLED_HIT);return it
                        }
                        // Validators do not expire a fresh private representation. A cache miss
                        // (including expiry) still reaches the SDK with its original validators.
                        SeenTiles.read(url)?.let {MapCacheDiagnostics.event(MapCacheEvent.MEMORY_HIT);return it}
                        return try {
                            if(contentCache==null) {diskUnavailable=true;MapCacheDiagnostics.event(MapCacheEvent.DISK_CACHE_UNAVAILABLE)}
                            val stored=contentCache?.lookup(url,true)
                            if(stored?.fresh==true)stored.response.also {diskReuse=true;MapCacheDiagnostics.event(MapCacheEvent.DISK_HIT)}
                            else if(stored!=null && stalePermitted(stored)) {
                                stale=stored;diskReuse=true;MapCacheDiagnostics.event(MapCacheEvent.DISK_HIT)
                                stored.response
                            } else {
                                revalidation=stored?.takeIf {it.response.etag.isNotEmpty() || it.response.lastModified.isNotEmpty()}
                                null
                            }
                        } catch(e:CancellationException) {throw e} catch(_:Exception) {null}
                    }
                    val remembered=remembered()
                    if(remembered!=null)observedAtNanos=System.nanoTime()
                    if(remembered==null)MapCacheDiagnostics.event(MapCacheEvent.CACHE_MISS)
                    currentCoroutineContext().ensureActive()
                    // Another view's network permission is never a fallback for a cache miss.
                    if(remembered==null && !GuardedMapResources.permitted(admitted)) {
                        if(visibleLoad)MapLoadCenter.consentAbsent()
                        throw IllegalStateException("Fond distant désactivé")
                    }
                    val response = when {
                        remembered != null -> remembered
                        load != null -> network()
                        else -> network()
                    }
                    val reused=observation==null
                    if(reused) {
                        if(diskReuse)MapLibreRasterCaching.diskHit() else if(!bundledReuse)MapLibreRasterCaching.memoryHit()
                        observation=TileObservation(provider,null,response.status,response.body.size,0,
                            (System.nanoTime()-queued)/1_000_000,memory=!diskReuse)
                    }
                    if(visibleLoad)MapLoadCenter.observe(observation!!, attempt)
                    if (response.status == 200) {
                        if (!MapResourcePayload.cacheable(url,response.body)) {
                            if(visibleLoad)MapLoadCenter.unreadableTile(attempt)
                            throw IllegalArgumentException("Tuile illisible")
                        }
                    }
                    // Conditional 200/304 and refusals can change the server policy too.
                    // Never leave an older secondary copy alive after no-store/revalidation.
                    // Memory hits retain their original deadline instead of refreshing it.
                    if(!reused) {
                        currentCoroutineContext().ensureActive()
                        if(!GuardedMapResources.permitted(admitted))throw CancellationException("Map request retired")
                        val receivedAt=checkNotNull(observedAtNanos)
                        if(!GuardedMapResources.rememberAt(admitted,url,response,receivedAt))throw CancellationException("Map request retired")
                        // A failed disposable cache write cannot hide a valid admitted response.
                        val ongoing=currentCoroutineContext()
                        try {
                            val cache=contentCache
                            if(cacheTicket==null || cache==null) {if(!diskUnavailable)MapCacheDiagnostics.event(MapCacheEvent.DISK_CACHE_UNAVAILABLE)}
                            else {
                                MapCacheDiagnostics.event(MapCacheEvent.DISK_KEEP_REQUESTED)
                                val record=validated
                                val kept=if(record==null)cache.keepAfterWaitFrom(cacheTicket,url,{agedResponse(response)}) {ongoing.isActive && GuardedMapResources.permitted(admitted)}
                                    else cache.keepRevalidatedAfterWaitFrom(cacheTicket,url,record,renewedFreshness,{agedResponse(response)}) {ongoing.isActive && GuardedMapResources.permitted(admitted)}
                                MapCacheDiagnostics.event(if(kept)MapCacheEvent.DISK_KEEP_ACCEPTED else MapCacheEvent.DISK_KEEP_REFUSED)
                            }
                        } catch(_:Exception) {MapCacheDiagnostics.event(MapCacheEvent.DISK_KEEP_EXCEPTION)}
                    }
                    if (response.status == 304 && etag.isEmpty() && modified.isEmpty()) throw IllegalArgumentException("Tuile en cache absente")
                    if(visibleLoad)MapLoadCenter.noteStatus(response.status, attempt)
                    require(response.status == 200 || response.status == 304 || response.status in 400..599)
                    require(response.status!=304 || etag.isNotEmpty() || modified.isNotEmpty()) {"Tuile en cache absente"}
                    // Reused content is not a new HTTP exchange, even though JNI needs a response.
                    observation?.httpStatus?.let {NativeTileDiagnostics.response(it,observation!!.bytes)}
                    if(visibleLoad && response.status>=400 && response.status !in ABSENT_TILE_STATUSES)GuardedMapResources.failures.update {it+1}
                    if(visibleLoad && (response.status<400 || response.status in ABSENT_TILE_STATUSES))GuardedMapResources.successes.update {it+1}
                    currentCoroutineContext().ensureActive()
                    synchronized(gate) {
                        if (isActive && GuardedMapResources.readable(admitted) &&
                            (validated?.let {contentCache?.current(it)==true} ?: true) &&
                            (reused || GuardedMapResources.permitted(admitted)) && completion === responder) {
                            // Re-evaluate AFTER acquiring the responder gate: waiting here must
                            // not outlive stale-if-error or an observed OS disconnection.
                            val current=stale?.let {stalePermitted(it)} ?: (
                                GuardedMapResources.readable(admitted) &&
                                (validated?.let {contentCache?.current(it)==true} ?: true))
                            deliveryContext.ensureActive()
                            completion = null
                            if(!current)responder.handleFailure(1,"Fond cartographique indisponible")
                            else {
                                val delivered=if(response.status==200 || response.status==304)agedResponse(response) else response
                                if(response.status==200 || response.status==304)
                                    MapCacheDiagnostics.observeDeliveryPolicy(delivered.cacheControlForDelivery())
                                responder.onResponse(response.status,response.etag,response.lastModified,delivered.cacheControlForDelivery(),
                                    response.expires,response.retryAfter,response.rateLimitReset,response.body)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    if (visibleLoad && queued != 0L && observation == null) MapLoadCenter.observe(TileObservation(provider, null, null, 0, 0,
                        (System.nanoTime() - queued) / 1_000_000, cancelled = true), attempt)
                    throw e
                } catch (e: Exception) {
                    if (visibleLoad && started != 0L && observation == null) MapLoadCenter.observe(TileObservation(provider, null, null, 0,
                        (System.nanoTime() - started) / 1_000_000, queueMs), attempt)
                    if (visibleLoad && GuardedMapResources.permitted(admitted) && e is java.io.IOException) MapLoadCenter.network(attempt)
                    if(GuardedMapResources.permitted(admitted)) {if(visibleLoad)GuardedMapResources.failures.update {it+1};NativeTileDiagnostics.failure()}
                    synchronized(gate) {
                        if (isActive && completion === responder) {
                            completion = null
                            responder.handleFailure(1, "Fond cartographique indisponible")
                        }
                    }
                } finally {
                    val completed=currentCoroutineContext()[Job]
                    synchronized(gate) {
                        // An old cancelled coroutine must not unregister its replacement.
                        if(job===completed) {job=null;completion=null;GuardedMapResources.unregister(this@GuardedTileRequest)}
                    }
                }
            }
        }
    }
    // SDK cancellation owns native request destruction: never answer that callback.
    override fun cancelRequest() = synchronized(gate) {
        job?.cancel(); job = null; completion = null; permit=null; GuardedMapResources.unregister(this)
    }
    // Product revocation is different: the SDK still owns a pending resource. Finish it
    // with a generic denial before returning; cancelling only IO can leave that resource
    // pending across an identical style reload, preventing its authorized retry.
    internal fun revokeConsent(expected:GuardedMapResources.Permit?=null) {
        val pending = synchronized(gate) {
            if(expected!=null && permit!==expected)return
            val owned = completion
            completion = null
            permit=null
            job?.cancel(); job = null; GuardedMapResources.unregister(this)
            owned
        }
        // The SDK's responder lock/native-pointer check owns the callback lifetime.
        // Do not hold our transport gate while entering that independent lock/JNI.
        pending?.handleFailure(1, "Fond distant désactivé")
    }
}

/** Restrict the specialized engine to the exact published layers and visible raster tile URLs. */
/** Calques thématiques activables : la carte reste lisible, chacun ajoute ce qu'il cherche. */
internal enum class MapTheme(val titleFr: String) {
    CYCLE("Pistes cyclables"), RUN("Chemins et sentiers"), WATER("Points d'eau"), BOUNDARIES("Régions et départements"),
    HUTS("Refuges et abris"), PEAKS("Sommets"), TOILETS("Toilettes"), CAMPING("Campings et bivouacs"),
    HIKING("Itinéraires de randonnée balisés"), MTB("Itinéraires VTT"), CYCLE_ROUTES("Véloroutes et EuroVelo"), SKI("Pistes de ski et ski de randonnée"),
    TRACKS("Pistes et terrains"), FITNESS("Parcs de sport (agrès, street workout)")
}

internal fun nativeTileRequestAllowed(value:String):Boolean =
    com.programmesport.map.VectorBasemapSource.resource(value) != null || runCatching {
    MapNetworkPolicy.url(value,tile=true)
    val uri=URI(value)
    if(MapNetworkPolicy.terrainTile(uri) || MapNetworkPolicy.overlayTile(uri) || MapNetworkPolicy.satelliteTile(uri) || com.programmesport.OpenOrthophotos.tile(uri)) true
    else if(uri.host=="tile.openstreetmap.org") {
        val match=Regex("/([0-9]{1,2})/([0-9]{1,6})/([0-9]{1,6})\\.png").matchEntire(uri.path) ?: return@runCatching false
        val (zText,xText,yText)=match.destructured
        val z=zText.toInt();val x=xText.toInt();val y=yText.toInt()
        z in 0..19 && x in 0 until (1 shl z) && y in 0 until (1 shl z) && value==MapLayer.OSM.url(x,y,z)
    } else {
        val query=uri.rawQuery.orEmpty().split('&').associate { pair->
            val parts=pair.split('=',limit=2);parts[0] to URLDecoder.decode(parts.getOrElse(1){""},"UTF-8")
        }
        val layer=MapLayer.entries.firstOrNull {it!=MapLayer.OSM && it.layer==query["LAYER"]} ?: return@runCatching false
        val z=query["TILEMATRIX"]?.toIntOrNull() ?: return@runCatching false
        val x=query["TILECOL"]?.toIntOrNull() ?: return@runCatching false
        val y=query["TILEROW"]?.toIntOrNull() ?: return@runCatching false
        z in layer.minZoom..layer.maxZoom && x in 0 until (1 shl z) && y in 0 until (1 shl z) &&
            layer.covers(x,y,z) && value==layer.url(x,y,z)
    }
}.getOrDefault(false)

/** UNKNOWN is not disconnection: it must authorize neither wire access nor stale reuse. */
internal enum class NativeMapOsConnectivity {ONLINE,DISCONNECTED,UNKNOWN}
internal fun nativeMapOsConnectivity(manager:ConnectivityManager?):NativeMapOsConnectivity = try {
    if(manager==null)NativeMapOsConnectivity.UNKNOWN else {
        val network=manager.activeNetwork
        if(network==null)NativeMapOsConnectivity.DISCONNECTED else {
            val capabilities=manager.getNetworkCapabilities(network)
            when {
                capabilities==null -> NativeMapOsConnectivity.UNKNOWN
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> NativeMapOsConnectivity.ONLINE
                else -> NativeMapOsConnectivity.DISCONNECTED
            }
        }
    }
} catch(_:SecurityException) {NativeMapOsConnectivity.UNKNOWN}
internal fun nativeMapOsNetworkAvailable(manager:ConnectivityManager?):Boolean =
    nativeMapOsConnectivity(manager)==NativeMapOsConnectivity.ONLINE

internal fun nativeMapSupported(context: Context): Boolean = GuardedMapResources.initialize(context)

@Composable internal fun MapLibreRouteRenderer(
    center: GeoPoint, zoom: Double, layers: List<MapLayer>, online: Boolean,
    route: RunningRoute?, alternatives: List<RunningRoute>, showAll: Boolean,
    origin: GeoPoint?, venue: GeoPoint?, local: Boolean, offlineView: OfflineMapViewport?,
    offlineManifest: OfflineMapManifest?, inspected: GeoPoint?,
    onCamera: (GeoPoint, Double) -> Unit, onViewport: (MapBounds) -> Unit,
    onPick: ((GeoPoint) -> Unit)?, onInspect: (GeoPoint) -> Unit, modifier: Modifier = Modifier,
    liveFix: OutdoorLocationFix? = null, locationEnabled: Boolean = false,
    following: Boolean = false, onUserGesture: () -> Unit = {},
    positionProbe:OutdoorPositionProbe?=null,
    cameraPadding: MapContentInset = MapContentInset(),
    externalChrome: Boolean = false,
    /** Contour d'une commune recherchée (GeoJSON), tracé seulement après une recherche de commune. */
    communeOutlineJson: String? = null,
    /** Mode fantôme : le point gris de la sortie de référence (source « ghost-point »), absent hors mode fantôme. */
    ghostPoint: GeoPoint? = null,
    themes: Set<MapTheme> = emptySet(),
    /** Parcs de sport lus à la demande (GeoJSON), null tant qu'il n'y a rien à montrer. */
    fitnessJson: String? = null,
    northReset: Int = 0,
    onBearing: (Float) -> Unit = {},
    measured: List<List<GeoPoint>> = emptyList(),
    measuredAnchors: List<GeoPoint> = emptyList(),
    regionalMode: Boolean = false,
    regionalFile: File? = null,
    regionalAttribution: String? = null,
    regionalLabels: List<Pair<GeoPoint, String>> = emptyList(),
    cameraRequest: Long = 0L,
    retryRequest: Int = 0,
    onLoading: (Boolean) -> Unit = {},
    pickTarget: String = "point",
    editableWaypoints: List<RouteWaypoint> = emptyList(),
    onMoveWaypoint: ((String, GeoPoint) -> Unit)? = null,
    regionalTypedLabels: List<RegionalLabels.Label> = emptyList(),
    initialCamera: com.programmesport.experience.outdoor.OutdoorCameraPose? = null,
    creationProbe: NativeMapCreationProbe? = null,
    onOpeningUnavailable: (Boolean) -> Unit = {},
    onLongPress: ((GeoPoint) -> Unit)? = null,
    onCameraSnapshot: ((com.programmesport.experience.outdoor.OutdoorCameraPose) -> Unit)? = null,
    searchPlacePoint: GeoPoint? = null,
    searchPlaceLabelFr: String = "",
    onSearchPlaceTap: () -> Unit = {},
    /** Un point d'un calque (eau, toilettes, refuge, camping, sommet) touché : sa fiche. */
    onPoiTap: (MapPoi) -> Unit = {},
    perspectiveControl: NativeMapPerspectiveControl? = null,
    onPerspectiveRequest: () -> Unit = {},
    onPerspectiveChanged: (Double) -> Unit = {},
    /** URL locale « pmtiles://… » du module de relief couvrant la vue ; null garde le serveur en ligne. */
    terrainDemTiles: String? = null,
    terrainDemTilesMaxZoom: Int = 14,
) {
    // SDK ambient clearing owns the renderer admission until its real callback.
    val cachePurging by GuardedMapResources.cachePurge.collectAsState()
    if(cachePurging) {
        androidx.compose.foundation.layout.Box(modifier,contentAlignment=androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Text("Effacement du cache cartographique en cours\u2026",
                modifier=Modifier.testTag("route-map-cache-purge"))
        }
        return
    }
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val density = LocalDensity.current.density
    val motion = rememberSportMotion()
    val searchPlaceTap = rememberUpdatedState(onSearchPlaceTap)
    val poiTap = rememberUpdatedState(onPoiTap)
    val perspectiveRequest = rememberUpdatedState(onPerspectiveRequest)
    val perspectiveChanged = rememberUpdatedState(onPerspectiveChanged)
    val longPress = rememberUpdatedState(onLongPress)
    val pick = rememberUpdatedState(onPick)
    val target = rememberUpdatedState(pickTarget)
    val editable = rememberUpdatedState(editableWaypoints)
    val moveWaypoint = rememberUpdatedState(onMoveWaypoint)
    val inspect = rememberUpdatedState(onInspect)
    val loadingCallback = rememberUpdatedState(onLoading)
    val camera = rememberUpdatedState(onCamera)
    val snapshotCamera = rememberUpdatedState(onCameraSnapshot)
    val bearingCallback = rememberUpdatedState(onBearing)
    val viewport = rememberUpdatedState(onViewport)
    val isLocal = rememberUpdatedState(local)
    val gesture = rememberUpdatedState(onUserGesture)
    val styleEpoch=remember(context,owner) {NativeMapStyleEpoch()}
    val lifetime=remember(context,owner) {NativeMapLifecycle()}
    val cameraPresentation=remember(lifetime) {NativeMapCameraPresentation()}
    val listenerOwner=remember(lifetime) {NativeMapListenerOwner()}
    val styleSession=remember(lifetime) {NativeMapStyleSession<Style>()}
    val cameraCommands=remember(lifetime) {NativeMapCameraCommands()}
    var cameraGesturing by remember(lifetime) {mutableStateOf(false)}
    val foreground=remember(lifetime) {NativeMapForeground(owner.lifecycle.currentState)}
    val cameraActive by foreground::active
    val foregroundGeneration by foreground::generation
    val resources=remember(lifetime) {GuardedMapResources.openView()}
    val sdkEpoch by resources.sdkEpoch.collectAsState()
    val rasterOnline=online && !local && !regionalMode
    val currentRasterOnline=rememberUpdatedState(rasterOnline)
    var map by remember(lifetime) { mutableStateOf<MapLibreMap?>(null) }
    val searchMarker=remember(lifetime) {NativeSearchMarkerPublication()}
    val currentSearchSelection=rememberUpdatedState(searchPlacePoint?.let {NativeSearchMarker.Selection(it,searchPlaceLabelFr)})
    var loaded by remember(lifetime) { mutableStateOf(false) }
    var cameraMoving by remember(lifetime) { mutableStateOf(false) }
    val perspectiveCamera = remember(lifetime) { NativeMapPerspectiveCamera(initialCamera?.tilt) }
    val perspective3D = NativeMapPerspective.inclined(perspectiveCamera.tilt)
    // Recette 19/11 : le relief 3D réinstalle le style ; une marge évite de recharger la carte en boucle
    // quand l'inclinaison oscille autour du seuil (à-coups ressentis).
    var terrain3D by remember { mutableStateOf(perspective3D) }
    val tiltNow = perspectiveCamera.tilt
    if (!terrain3D && tiltNow >= 10.0) terrain3D = true else if (terrain3D && tiltNow < 2.0) terrain3D = false
    var appliedNorthReset by remember(lifetime) { mutableIntStateOf(northReset) }
    var volumesConfigured by remember(lifetime) { mutableStateOf(false) }
    var volumesStyle by remember(lifetime) { mutableStateOf<Style?>(null) }
    fun requestPerspective(threeD: Boolean): Boolean {
        val current = map ?: return false
        if (!lifetime.alive || cameraGesturing || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return false
        if (perspectiveCamera.satisfied(threeD, current.cameraPosition.tilt)) return true
        perspectiveRequest.value()
        // A single camera effect owns center, padding and the requested angle, including newer GPS/search updates.
        perspectiveCamera.request(threeD)
        perspectiveChanged.value(perspectiveCamera.tilt)
        perspectiveControl?.report(lifetime, null)
        return true
    }
    var navigationReadiness by remember(lifetime) {mutableStateOf(MapNavigationReadiness())}
    var renderedPosition by remember(lifetime) {mutableStateOf<GeoPoint?>(null)}
    var pointDraft by remember(lifetime) { mutableStateOf<GeoPoint?>(null) }
    var draftOwner by remember(lifetime) { mutableStateOf<MapPointOwner?>(null) }
    fun available(draft: MapPointOwner?): Boolean = draft?.available(target.value, pick.value != null, editable.value, moveWaypoint.value != null) == true
    var confirmPoint by remember(lifetime) { mutableStateOf(false) }
    val gestureHost = remember(context,owner) { NativeMapGestureHost(context) }
    val renderWitness = remember(lifetime,positionProbe) {
        MapView.OnDidFinishRenderingFrameListener { complete, _, _ ->
            if(lifetime.alive)cameraPresentation.frame(loaded,complete)
            if(lifetime.alive && loaded)navigationReadiness=navigationReadiness.frame(complete)
            if(lifetime.alive && complete)loadingCallback.value(false)
            if(lifetime.alive)positionProbe?.renderer?.frame(complete)
        }
    }
    val tileWitness = remember(lifetime,positionProbe) {
        MapView.OnTileActionListener { operation, _, _, _, _, _, _ ->
            // Only the SDK operation survives; never retain source IDs or tile coordinates.
            if(lifetime.alive)positionProbe?.renderer?.tile(NativeTileOperation.valueOf(operation.name))
        }
    }
    val view = remember(context,owner) {
        creationProbe?.record(NativeMapCreationEvent.VIEW_CONSTRUCTOR_ENTER, alive=lifetime.alive)
        MapView(context, MapLibreMapOptions()
            .camera(CameraPosition.Builder().target(LatLng(center.lat,center.lon)).zoom(zoom).bearing(initialCamera?.bearing ?: 0.0).tilt(NativeMapPerspective.admittedTilt(initialCamera?.tilt)).build())
            .textureMode(true).logoEnabled(false).attributionEnabled(false).crossSourceCollisions(true)
            .compassEnabled(!externalChrome).zoomGesturesEnabled(true).scrollGesturesEnabled(true).rotateGesturesEnabled(true).tiltGesturesEnabled(true)
            .setPrefetchesTiles(true).setPrefetchZoomDelta(1).actionJournalEnabled(false)).apply {
            creationProbe?.record(NativeMapCreationEvent.VIEW_CONSTRUCTOR_RETURN,System.identityHashCode(this),lifetime.alive)
            creationProbe?.record(NativeMapCreationEvent.APP_ON_CREATE_ENTER,System.identityHashCode(this),lifetime.alive)
            onCreate(Bundle())
            // Recette 20/11 : 30 images/s rendaient le glissement saccadé. 60 reste fluide au doigt et deux fois
            // moins coûteux qu'un écran à 120 Hz ; la carte ne redessine rien à l'arrêt.
            runCatching { setMaximumFps(60) }
            creationProbe?.record(NativeMapCreationEvent.APP_ON_CREATE_RETURN,System.identityHashCode(this),lifetime.alive)
            positionProbe?.renderer?.attach()
            addOnDidFinishRenderingFrameListener(renderWitness)
            addOnTileActionListener(tileWitness)
            val failureListener = MapView.OnDidFailLoadingMapListener {
                // Native error text can contain a tile URL. Only count the event locally.
                if(lifetime.alive) { positionProbe?.renderer?.failure(); GuardedMapResources.failures.update { it+1 }; loadingCallback.value(false) }
            }
            listenerOwner.register({ addOnDidFailLoadingMapListener(failureListener) }, { removeOnDidFailLoadingMapListener(failureListener) })
            NativeMapDiagnostics.created.incrementAndGet()
            if(creationProbe==null) lifetime.bind(::onStart,::onResume,::onPause,::onStop,
                { onDestroy(); NativeMapDiagnostics.destroyed.incrementAndGet() },::onLowMemory)
            else lifetime.bind(
                {creationProbe.record(NativeMapCreationEvent.APP_START_ENTER,System.identityHashCode(this),lifetime.alive)
                    onStart();creationProbe.record(NativeMapCreationEvent.APP_START_RETURN,System.identityHashCode(this),lifetime.alive)},
                {creationProbe.record(NativeMapCreationEvent.APP_RESUME_ENTER,System.identityHashCode(this),lifetime.alive)
                    onResume();creationProbe.record(NativeMapCreationEvent.APP_RESUME_RETURN,System.identityHashCode(this),lifetime.alive)},
                {creationProbe.record(NativeMapCreationEvent.APP_PAUSE_ENTER,System.identityHashCode(this),lifetime.alive)
                    onPause();creationProbe.record(NativeMapCreationEvent.APP_PAUSE_RETURN,System.identityHashCode(this),lifetime.alive)},
                {creationProbe.record(NativeMapCreationEvent.APP_STOP_ENTER,System.identityHashCode(this),lifetime.alive)
                    onStop();creationProbe.record(NativeMapCreationEvent.APP_STOP_RETURN,System.identityHashCode(this),lifetime.alive)},
                {creationProbe.record(NativeMapCreationEvent.APP_DESTROY_ENTER,System.identityHashCode(this),lifetime.alive)
                    onDestroy();NativeMapDiagnostics.destroyed.incrementAndGet()
                    creationProbe.record(NativeMapCreationEvent.APP_DESTROY_RETURN,System.identityHashCode(this),lifetime.alive)},::onLowMemory)
            creationProbe?.record(NativeMapCreationEvent.APP_GET_MAP_ASYNC_ENTER,System.identityHashCode(this),lifetime.alive)
            getMapAsync { ready ->
                creationProbe?.record(NativeMapCreationEvent.APP_MAP_READY_CALLBACK_ENTER,System.identityHashCode(this),lifetime.alive)
                if(!lifetime.alive) {
                    creationProbe?.record(NativeMapCreationEvent.APP_MAP_READY_REJECTED_RETIRED,System.identityHashCode(this),lifetime.alive)
                    return@getMapAsync
                }
                map = ready
                ready.setMinZoomPreference(3.0)
                ready.setMaxZoomPreference(18.0)
                ready.setMaxPitchPreference(60.0)
                ready.setPrefetchesTiles(true)
                ready.setPrefetchZoomDelta(1)
                // A person's gesture owns the camera: retire the programmed command and the
                // requested angle, then let the parent free its target. Idempotent per gesture.
                fun userGestureBegan() {
                    if(!lifetime.acceptsCallbacks(owner.lifecycle.currentState))return
                    cameraMoving = true
                    if(cameraGesturing)return
                    navigationReadiness=navigationReadiness.move()
                    cameraCommands.retire()
                    cameraGesturing = true
                    perspectiveCamera.gesture(ready.cameraPosition.tilt)
                    gesture.value()
                }
                val moveStarted = MapLibreMap.OnCameraMoveStartedListener { reason ->
                    if(!lifetime.acceptsCallbacks(owner.lifecycle.currentState))return@OnCameraMoveStartedListener
                    if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) userGestureBegan()
                    else { cameraMoving = true; navigationReadiness=navigationReadiness.move() }
                }
                listenerOwner.register({ ready.addOnCameraMoveStartedListener(moveStarted) }, { ready.removeOnCameraMoveStartedListener(moveStarted) })
                // B3: the dispatcher above swallows a gesture that interrupts a product ease.
                // The SDK gesture detector reports it synchronously, before any camera message.
                val gestures = MapUserCameraGestures(::userGestureBegan)
                listenerOwner.register({ gestures.attach(ready) }, { gestures.detach(ready) })
                val cameraMoved = MapLibreMap.OnCameraMoveListener {
                    if (lifetime.acceptsCallbacks(owner.lifecycle.currentState)) bearingCallback.value(ready.cameraPosition.bearing.toFloat())
                }
                listenerOwner.register({ ready.addOnCameraMoveListener(cameraMoved) }, { ready.removeOnCameraMoveListener(cameraMoved) })
                val cameraIdle = MapLibreMap.OnCameraIdleListener {
                    if(!lifetime.acceptsCallbacks(owner.lifecycle.currentState))return@OnCameraIdleListener
                    cameraMoving = false
                    cameraGesturing = false
                    navigationReadiness=navigationReadiness.idle()
                    val at = ready.cameraPosition
                    val acceptedPose = perspectiveCamera.idle(at.tilt)
                    bearingCallback.value(at.bearing.toFloat())
                    at.target?.takeIf { acceptedPose }?.let {
                        val point=GeoPoint(it.latitude,it.longitude)
                        val listener=snapshotCamera.value
                        if(listener==null)camera.value(point,at.zoom)
                        else listener(com.programmesport.experience.outdoor.OutdoorCameraPose(point,at.zoom,at.bearing,at.tilt))
                    }
                    if (isLocal.value) {
                        val bounds = ready.projection.visibleRegion.latLngBounds
                        val area = MapBounds(bounds.longitudeWest, bounds.latitudeSouth,
                            bounds.longitudeEast, bounds.latitudeNorth)
                        if (area.valid()) viewport.value(area)
                    }
                }
                listenerOwner.register({ ready.addOnCameraIdleListener(cameraIdle) }, { ready.removeOnCameraIdleListener(cameraIdle) })
                val mapClicked = MapLibreMap.OnMapClickListener { at ->
                    if(!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@OnMapClickListener true
                    if (!gestureHost.tapAllowed) return@OnMapClickListener true
                    val markerHits=ready.queryRenderedFeatures(ready.projection.toScreenLocation(at),NativeSearchMarker.LAYER)
                        .mapNotNull {it.getStringProperty(NativeSearchMarker.TOKEN)}
                    if(searchMarker.admits(ready.style,currentSearchSelection.value,markerHits)) {
                        searchPlaceTap.value()
                        return@OnMapClickListener true
                    }
                    // Un point de calque touché (tolérance d'un doigt) ouvre sa fiche, sauf pendant le placement d'un point.
                    if (pick.value == null) {
                        val style = ready.style
                        val poiLayers = MapPoiReading.LAYERS.filter { style?.getLayer(it) != null }
                        if (poiLayers.isNotEmpty()) {
                            val screen = ready.projection.toScreenLocation(at)
                            val slop = 18f * density
                            val hit = ready.queryRenderedFeatures(android.graphics.RectF(screen.x - slop, screen.y - slop, screen.x + slop, screen.y + slop),
                                *poiLayers.toTypedArray()).firstOrNull()
                            val geometry = hit?.geometry() as? org.maplibre.geojson.Point
                            val properties = hit?.properties()?.entrySet()?.associate { (key, value) ->
                                key to (if (value.isJsonPrimitive && value.asJsonPrimitive.isNumber) value.asNumber else if (value.isJsonNull) null else value.asString)
                            }
                            // Une surface (anneau de piste) n'a pas de point : la fiche se place où le doigt a touché.
                            val point = geometry?.let { GeoPoint(it.latitude(), it.longitude()) } ?: hit?.let { GeoPoint(at.latitude, at.longitude) }
                            val poi = if (point != null && properties != null) MapPoiReading.from(properties, point) else null
                            if (poi != null) { poiTap.value(poi); return@OnMapClickListener true }
                        }
                    }
                    val point = GeoPoint(at.latitude, at.longitude)
                    val action = pick.value
                    if (action != null && !confirmPoint && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        draftOwner = MapPointOwner(target.value); pointDraft = point; confirmPoint = true
                    } else inspect.value(point)
                    true
                }
                listenerOwner.register({ ready.addOnMapClickListener(mapClicked) }, { ready.removeOnMapClickListener(mapClicked) })
                val mapLongClicked = MapLibreMap.OnMapLongClickListener { at ->
                    // No projection/JNI access is valid after retirement or while the owner is hidden.
                    if (!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@OnMapLongClickListener false
                    val pixel = ready.projection.toScreenLocation(at)
                    val hits = if (pick.value == null && moveWaypoint.value != null) editable.value.map {
                        val marker = ready.projection.toScreenLocation(LatLng(it.point.lat, it.point.lon))
                        it to hypot((marker.x - pixel.x).toDouble(), (marker.y - pixel.y).toDouble())
                    }.filter { it.second <= 24 * density }.sortedBy { it.second } else emptyList()
                    // Overlapping markers require an explicit choice in the existing step editor.
                    val waypoint = hits.firstOrNull()?.takeIf { first ->
                        hits.getOrNull(1)?.let { it.second - first.second > 8 * density } != false
                    }?.first
                    val point = GeoPoint(at.latitude, at.longitude).takeIf { it.valid() }
                    if (!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                        confirmPoint || point == null) false
                    else if (pick.value == null && waypoint == null) {
                        val callback = longPress.value
                        if (callback == null || hits.isNotEmpty()) false else {
                            gesture.value()
                            callback(point)
                            true
                        }
                    } else if (!gestureHost.beginSelection()) false
                    else {
                        draftOwner = MapPointOwner(target.value, waypoint)
                        pointDraft = GeoPoint(at.latitude, at.longitude).takeIf { it.valid() }
                        gesture.value()
                        true
                    }
                }
                listenerOwner.register({ ready.addOnMapLongClickListener(mapLongClicked) }, { ready.removeOnMapLongClickListener(mapLongClicked) })
                creationProbe?.record(NativeMapCreationEvent.APP_MAP_READY_CALLBACK_RETURN,System.identityHashCode(this),lifetime.alive)
            }
            creationProbe?.record(NativeMapCreationEvent.APP_GET_MAP_ASYNC_RETURN,System.identityHashCode(this),lifetime.alive)
        }
    }
    // A cancelled touch or a lock can end native input without a camera-idle callback.
    // Preserve the actual manual pose before style/resume can reconcile an old model target.
    // The parent still rejects it when a newer explicit destination owns that target.
    fun interruptGesture() {
        if(!lifetime.alive || !cameraGesturing)return
        cameraGesturing=false;cameraMoving=false
        navigationReadiness=navigationReadiness.idle()
        val current=map ?: return
        val pose=interruptedMapGesture(current.cameraPosition,cameraCommands,perspectiveCamera) ?: return
        bearingCallback.value(pose.bearing.toFloat())
        val listener=snapshotCamera.value
        if(listener==null)camera.value(pose.center,pose.zoom) else listener(pose)
    }
    SideEffect {
        gestureHost.onGestureCancelled={
            if(lifetime.acceptsCallbacks(owner.lifecycle.currentState))interruptGesture()
        }
        // Draft coordinates are private view state. No planner callback until confirmation.
        // Logical target and canonical waypoint snapshot survive callback recomposition.
        if (draftOwner != null && !available(draftOwner)) {
            gestureHost.cancelSelection(); pointDraft = null; draftOwner = null; confirmPoint = false
        }
        gestureHost.onSelectionMove = { x, y ->
            if (lifetime.alive && available(draftOwner)) {
                map?.projection?.fromScreenLocation(android.graphics.PointF(x, y))?.let { at ->
                    pointDraft = GeoPoint(at.latitude, at.longitude).takeIf { it.valid() }
                }
            }
        }
        gestureHost.onSelectionEnd = { cancelled ->
            if (cancelled || !lifetime.alive || !available(draftOwner)) {
                pointDraft = null; draftOwner = null; confirmPoint = false
            } else confirmPoint = pointDraft != null
        }
        positionProbe?.capture={fix->
            val current=map
            if(current==null || !lifetime.alive || !loaded)null else {
                val pixel=current.projection.toScreenLocation(LatLng(fix.point.lat,fix.point.lon))
                val back=current.projection.fromScreenLocation(pixel)
                val camera=current.cameraPosition
                NativePositionProjection(renderedPosition,camera.target?.let {GeoPoint(it.latitude,it.longitude)},
                    pixel.x.toDouble(),pixel.y.toDouble(),GeoPoint(back.latitude,back.longitude),camera.bearing,camera.zoom)
            }
        }
        resources.setOnline(rasterOnline && lifetime.alive && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        if (!online) MapLoadCenter.consentAbsent() else MapLoadCenter.clearConsentBlock()
        map?.uiSettings?.setAllVelocityAnimationsEnabled(motion)
    }
    DisposableEffect(perspectiveControl, lifetime) { onDispose { perspectiveControl?.detach(lifetime) } }
    DisposableEffect(view, owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (!lifetime.alive) return@LifecycleEventObserver
            foreground.event(event,owner.lifecycle.currentState)
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                interruptGesture()
                loaded=false
                perspectiveCamera.hold()
                cameraCommands.retire();cameraGesturing=false;cameraMoving=false
                gestureHost.cancelInput(); pointDraft = null; draftOwner = null; confirmPoint = false
            }
            val allowed=lifetime.alive && currentRasterOnline.value && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            // Set this view's gate before onResume can synchronously request a tile.
            resources.setOnline(allowed)
            lifetime.event(event)
            // setOnline already renews this view's sdkEpoch on a visible online resume.
            // A second resume counter would install an old-epoch style before its replacement.
        }
        val memory=object:ComponentCallbacks2 {
            override fun onConfigurationChanged(configuration:Configuration) = Unit
            override fun onLowMemory() {lifetime.lowMemory()}
            override fun onTrimMemory(level:Int) {if(level>=ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)lifetime.lowMemory()}
        }
        fun disposeMapOwner() {
            creationProbe?.record(NativeMapCreationEvent.APP_DISPOSE_ENTER,System.identityHashCode(view),lifetime.alive)
            gestureHost.cancelInput()
            gestureHost.onSelectionMove = null; gestureHost.onSelectionEnd = null; gestureHost.onGestureCancelled = null
            lifetime.disposeOwnedResources({ detachNativeMapOwner(listenerOwner::retire, resources::close) }) {
                detachNativeMapOwner(
                    { owner.lifecycle.removeObserver(observer) },
                    { context.applicationContext.unregisterComponentCallbacks(memory) },
                    { positionProbe?.capture=null },
                    { positionProbe?.renderer?.detach() },
                    { view.removeOnDidFinishRenderingFrameListener(renderWitness) },
                    { view.removeOnTileActionListener(tileWitness) },
                    { foreground.retire();styleSession.retire();cameraCommands.retire();searchMarker.retire();map=null },
                    { if (view.parent === gestureHost) gestureHost.removeView(view) },
                )
            }
            creationProbe?.record(NativeMapCreationEvent.APP_DISPOSE_RETURN,System.identityHashCode(view),lifetime.alive)
        }
        try {
            context.applicationContext.registerComponentCallbacks(memory)
            // LifecycleRegistry immediately replays start/resume. A throwing native replay
            // must not strand its application memory observer before onDispose is installed.
            owner.lifecycle.addObserver(observer)
        } catch (failure: Throwable) {
            try { disposeMapOwner() } catch (cleanup: Throwable) { if (cleanup !== failure) failure.addSuppressed(cleanup) }
            throw failure
        }
        onDispose { disposeMapOwner() }
    }
    // SDK already prefetches its parent zoom. This bounded working set anticipates only
    // neighbouring vector tiles and a prepared route, using the same visible owner.
    var navigationWifi by remember(lifetime) {mutableStateOf(false)}
    val navigationBudget=remember(lifetime) {MapNavigationPrefetch.Budget()}
    val navigationCache=remember(context,lifetime) {MapLibreRasterCaching.contentCache(context.applicationContext)}
    LaunchedEffect(owner,lifetime) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {mapNavigationWifi(context.applicationContext).collect {navigationWifi=it}}
            finally {navigationWifi=false}
        }
    }
    val navigationAnchor=liveFix?.point ?: center
    val navigationCell=remember(navigationAnchor,zoom) {
        MapNavigationPrefetch.plan(navigationAnchor,zoom,emptyList()).tiles.firstOrNull()
    }
    LaunchedEffect(lifetime,loaded,navigationReadiness,navigationWifi,rasterOnline,layers,navigationCell,route) {
        if(!loaded || !navigationReadiness.ready || !navigationWifi || !rasterOnline || MapLayer.OSM !in layers)return@LaunchedEffect
        // Plan off Main. A route change cancels the old executor before using its replacement.
        val plan=withContext(Dispatchers.Default) {
            MapNavigationPrefetch.plan(navigationAnchor,zoom,route?.segments?.takeIf {it.isNotEmpty()}
                ?: listOfNotNull(route?.points))
        }
        MapNavigationPrefetch.run(plan,navigationBudget,
            allowed={navigationWifi && navigationReadiness.ready && currentRasterOnline.value && lifetime.alive &&
                owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}) {tile->
            mapNavigationRequest(resources.tileUrl(tile.url),navigationCache)
        }
    }
    // Structural style preparation stays off Main; dense private geometry has its own source owner below.
    val rasterTile = rasterStyleTileSize(density)
    // Carte toujours claire (recette 18/11) : un fond sombre écrase le relief et les nuances du terrain.
    val darkBasemap = false
    val fundRetry by MapLoadCenter.retries.collectAsState()
    val reload=retryRequest to fundRetry
    var previousReload by remember(resources) {mutableStateOf(reload)}
    SideEffect {
        if(previousReload!=reload) {
            resources.refreshSdkIdentity()
            previousReload=reload
        }
    }
    val styleSdkEpoch=sdkEpoch
    // Structural style is independent of private route/live geometry. Those sources update in place.
    // The relief source is keyed by its URL only: panning inside a covered area never reinstalls the style.
    val styleCalc = computed(styleSdkEpoch,layers,local,offlineManifest,rasterTile,regionalMode,regionalFile?.path,regionalAttribution,resources,darkBasemap,motion,terrain3D,terrainDemTiles,terrainDemTilesMaxZoom) {
        routeMapStyle(layers, null, emptyList(), null, null,
            emptyList(),
            if (local) offlineManifest?.bounds else null, local, rasterTile, if(local)offlineManifest?.let(OfflineMapGeometry::coverage).orEmpty() else emptyList(),
            emptyList(), emptyList(), if (regionalMode) regionalFile?.absolutePath else null, if (regionalMode) regionalAttribution else null,
            emptyList(),regionalMode,{url->resources.tileUrl(url,styleSdkEpoch)},darkBasemap, motion=motion, themes=themes, terrain3D=terrain3D, allThemes=true,
            terrainDemTiles=terrainDemTiles, terrainDemTilesMaxZoom=terrainDemTilesMaxZoom)
    }
    val styleJson = styleCalc.value
    LaunchedEffect(regionalMode, regionalFile, local) {
        // Regional archive or offline pack: the ground is already on the device.
        // Otherwise the style background is the neutral fund; tiles arrive afterwards.
        MapLoadCenter.noteFund(local = local || (regionalMode && regionalFile != null))
    }
    // Turning the authorized background on must retry visible tiles immediately. Without
    // reinstalling the style the SDK may keep the earlier denial until its retry backoff.
    val styleRequestKey=remember(styleJson,styleSdkEpoch,rasterOnline,retryRequest,fundRetry) {
        styleJson?.let {listOf(it,styleSdkEpoch,rasterOnline,retryRequest,fundRetry)}
    }
    LaunchedEffect(map,styleRequestKey,cameraActive,foregroundGeneration) {
        if(!cameraActive || !lifetime.acceptsCallbacks(owner.lifecycle.currentState))return@LaunchedEffect
        val current=map ?: return@LaunchedEffect
        val json=styleJson ?: return@LaunchedEffect
        // Consent/retry can rotate the resource epoch before collectAsState sees it.
        // Never install an obsolete URL identity just before the new calculation arrives.
        if(resources.sdkEpoch.value!=styleSdkEpoch)return@LaunchedEffect
        val request=styleSession.begin(styleRequestKey ?: return@LaunchedEffect) ?: return@LaunchedEffect
        perspectiveCamera.holdForStyle(cameraGesturing)
        volumesConfigured=false
        loadingCallback.value(rasterOnline)
        GuardedMapResources.reset()
        loaded=false
        navigationReadiness=navigationReadiness.reset()
        renderedPosition=null
        val epoch=styleEpoch.next()
        positionProbe?.renderer?.requested(epoch)
        // Callback admission belongs to the view/request, not foreground visibility. The
        // completed Style waits in RAM while paused; only its active owner publishes it below.
        installMapStyleAppearance<Style>(motion,
            install={initial,ready -> current.setStyle(Style.Builder().fromJson(json).withTransition(initial)) {
                if(lifetime.alive && styleEpoch.current(epoch) && styleSession.receive(request,it))ready(it)
            }},
            isCurrent={lifetime.alive && styleEpoch.current(epoch)},
            setTransition={style,details ->
                style.setTransition(details)
            },onReady={positionProbe?.renderer?.ready(epoch)})
    }
    val styleRevision=styleSession.revision
    LaunchedEffect(map,cameraActive,styleRevision,styleRequestKey,foregroundGeneration,cameraGesturing) {
        if(!cameraActive || !lifetime.acceptsCallbacks(owner.lifecycle.currentState))return@LaunchedEffect
        val expected=styleRequestKey ?: return@LaunchedEffect
        if(resources.sdkEpoch.value!=styleSdkEpoch)return@LaunchedEffect
        val actual=map?.style ?: return@LaunchedEffect
        loaded=styleSession.admits(actual,expected)
        if (loaded) perspectiveCamera.styleReady(actual,cameraGesturing)
    }
    val actualStyle=map?.style
    // sdkEpoch is already collected above: its request key drives composition reactively.
    // Recheck the current Flow only when publishing an effect/callback, after any suspension.
    val currentStyleOwner = { lifetime.acceptsCallbacks(owner.lifecycle.currentState) && resources.sdkEpoch.value == styleSdkEpoch }
    val admittedStyle = loaded && styleRequestKey != null &&
        actualStyle?.let {styleSession.admits(it,styleRequestKey)} == true
    SideEffect {
        val currentAdmission = admittedStyle && currentStyleOwner()
        perspectiveControl?.bind(lifetime,
            map != null && lifetime.acceptsCallbacks(owner.lifecycle.currentState) && !cameraGesturing,
            perspective3D, currentAdmission && volumesStyle === map?.style && volumesConfigured, perspectiveCamera.pending, currentAdmission) {
            requestPerspective(it)
        }
    }
    // Transparent pixels still carry an icon collision box; opacity zero could skip placement.
    // This image belongs to the admitted style and is never painted over the position marker.
    var clearanceStyle by remember(lifetime) {mutableStateOf<Style?>(null)}
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,Unit,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        if(clearanceStyle===style)return@NativeMapStyleEffect
        withMapLabelImages { images ->
            val image = withContext(Dispatchers.Default) {
                mapLabelClearanceImage().also { images.add(it) }
            }
            withContext(Dispatchers.Main.immediate) {
                ensureActive()
                if (cameraActive && currentStyleOwner() && map?.style === style) {
                    style.addImage(com.programmesport.map.MapLabelClearance.ICON_ID, image)
                    clearanceStyle=style
                }
            }
        }
    }
    val routeData = remember(route,alternatives,showAll,origin,venue,editableWaypoints,onMoveWaypoint!=null) {
        NativeMapRouteData.read(route,alternatives,showAll,origin,venue,
            (if(onMoveWaypoint!=null)editableWaypoints else route?.waypoints.orEmpty()).map {it.point})
    }
    val routeEncoder = remember(lifetime) { NativeMapRouteEncoder() }
    val routePublication = remember(lifetime) { NativeMapSourcePublication() }
    NativeMapSourceDelivery(actualStyle,admittedStyle,foreground,routeData,
        allowed=currentStyleOwner,currentStyle={map?.style},
        prepare={data ->
            val worker=currentCoroutineContext()
            routeEncoder.prepare(data) {worker.ensureActive()}
        },publish={style,prepared ->
            routePublication.publish(style,prepared) {id,json -> style.getSourceAs<GeoJsonSource>(id)?.setGeoJson(json)}
        })
    // A new local viewport updates data in place. Reloading the entire style at every pan
    // would flash the map and rebuild route/label layers needlessly.
    val labelImages = remember(lifetime) {NativeMapLabelImages()}
    val labelPublication = remember(lifetime) {NativeMapSourcePublication()}
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,
        listOf(local,offlineView,route?.waypoints,density,regionalLabels,regionalTypedLabels,regionalMode,darkBasemap),
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        val previousLabels=labelImages.snapshot(style)
        // Large offline GeoJSON and label bitmaps are CPU work. Keep only MapLibre mutations
        // on the UI thread; cancellation/style identity prevents a late viewport publication.
        withMapLabelImages { images ->
            val prepared = withContext(Dispatchers.Default) {
                val features=if(local)offlineView?.features.orEmpty() else emptyList()
                val base=mapLabels(route,features) + if(regionalMode) regionalLabels else emptyList()
                val typed=if(regionalMode)regionalTypedLabels else emptyList()
                val labels=base + typed.map {it.point to it.text}
                // D48: actual bundled Noto faces, including a real italic; no glyph/network request.
                val imageKeys=labels.mapIndexed {index,label ->
                    NativeMapLabelImageKey(label.second,density,darkBasemap,
                        if(index<base.size)RegionalLabels.Role.SETTLEMENT else typed[index-base.size].role)
                }
                val imagePlan=NativeMapLabelImages.plan(previousLabels,imageKeys)
                val fonts=if(imagePlan.changed.isEmpty())null else NotoMapTypefaces.load(context)
                imagePlan.changed.forEach {index ->
                    ensureActive()
                    val key=imageKeys[index]
                    images.add(localLabelBitmap(key.text,key.density,key.dark,key.role,requireNotNull(fonts)))
                }
                Triple(if(local)offlineFeatureJson(features).toString() else null,mapLabelJson(labels).toString(),imagePlan)
            }
            // The host's continuation interceptor need not dispatch back to Android Main.
            // Own the native thread explicitly after the CPU preparation has suspended.
            withContext(Dispatchers.Main.immediate) {
                ensureActive()
                if(!cameraActive || !currentStyleOwner() || map?.style !== style) return@withContext
                prepared.third.changed.forEachIndexed {bitmapIndex,labelIndex ->
                    style.addImage("local-label-$labelIndex",images[bitmapIndex])
                }
                val sources=linkedMapOf("labels" to prepared.second)
                prepared.first?.let {sources["offline"]=it}
                labelPublication.publish(style,sources) {id,json -> style.getSourceAs<GeoJsonSource>(id)?.setGeoJson(json)}
                prepared.third.removed.forEach {style.removeImage("local-label-$it")}
                labelImages.published(style,prepared.third)
            }
        }
    }
    LaunchedEffect(map, externalChrome) { map?.uiSettings?.isCompassEnabled = !externalChrome }
    // Change layout in place. Only newly visible tiles use the existing resource/consent gate; no style/source is reinstalled.
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,perspective3D,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        val volumeLayers = NativeMapBuildings.layerIds.mapNotNull {style.getLayer(it)}
            .filterIsInstance<org.maplibre.android.style.layers.FillExtrusionLayer>()
        volumesConfigured = volumeLayers.isNotEmpty()
        try {
            volumeLayers.forEach { it.setProperties(org.maplibre.android.style.layers.PropertyFactory.visibility(
                if (perspective3D) org.maplibre.android.style.layers.Property.VISIBLE else org.maplibre.android.style.layers.Property.NONE)) }
            volumesStyle = style
            perspectiveControl?.report(lifetime, null)
        } catch (_: Exception) {
            volumesStyle = null
            volumesConfigured = false
            perspectiveControl?.report(lifetime, "Les volumes ne sont pas disponibles dans ce rendu ; la carte et le tracé restent accessibles.")
        }
    }
    LaunchedEffect(map, northReset, cameraMoving, cameraActive,foregroundGeneration) {
        // A compass tap must not cancel a search/tilt halfway through its destination.
        if (northReset > appliedNorthReset && !cameraMoving && cameraActive && foreground.active &&
            lifetime.acceptsCallbacks(owner.lifecycle.currentState)) map?.let { current ->
            appliedNorthReset = northReset
            val update = CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(current.cameraPosition)
                .bearing(0.0).tilt(perspectiveCamera.tilt).build())
            if (motion) current.easeCamera(update, 280) else current.moveCamera(update)
        }
    }
    MapLibreCameraUpdates(map,center,zoom,motion,cameraRequest,cameraPadding,cameraPresentation,
        requestedTilt=perspectiveCamera.tilt, commands=cameraCommands, gesturing=cameraGesturing, active=cameraActive,
        foregroundGeneration=foregroundGeneration,
        admitted={foreground.active && lifetime.acceptsCallbacks(owner.lifecycle.currentState)},
        perspectiveRevision=perspectiveCamera.revision, styleGeneration=styleRevision,
        onTargetReached={perspectiveCamera.idle(it)}, onInterrupted={perspectiveCamera.interrupted(it)})
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,searchPlacePoint to searchPlaceLabelFr,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        val current = map
        searchMarker.retire()
        if (cameraActive && lifetime.acceptsCallbacks(owner.lifecycle.currentState) && loaded && current != null && searchPlacePoint?.valid() == true) {
            // The same visible SDK pin bitmap now owns a real symbol collision box.
            style.addImage(NativeSearchMarker.ICON,nativeSearchMarkerBitmap(context))
        }
        val selection=searchPlacePoint?.takeIf {it.valid()}?.let {NativeSearchMarker.Selection(it,searchPlaceLabelFr)}
        val source=style.getSourceAs<GeoJsonSource>(NativeSearchMarker.SOURCE)
        if(source!=null)searchMarker.publish(style,selection) {source.setGeoJson(it)}
    }
    // Recette 19/11 : un calque se montre ou se cache sur le style en place ; plus de rechargement ni d'à-coup.
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,themes,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        style.layers.forEach { layer ->
            val theme = mapThemeOfLayer(layer.id) ?: return@forEach
            runCatching { layer.setProperties(org.maplibre.android.style.layers.PropertyFactory.visibility(
                if (theme in themes) org.maplibre.android.style.layers.Property.VISIBLE else org.maplibre.android.style.layers.Property.NONE)) }
        }
    }
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,fitnessJson to Unit,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        style.getSourceAs<GeoJsonSource>("theme-fitness-src")?.setGeoJson(fitnessJson ?: """{"type":"FeatureCollection","features":[]}""")
    }
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,communeOutlineJson to Unit,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        style.getSourceAs<GeoJsonSource>("commune-outline")?.setGeoJson(communeOutlineJson ?: """{"type":"FeatureCollection","features":[]}""")
    }
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,ghostPoint to Unit,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        style.getSourceAs<GeoJsonSource>("ghost-point")?.setGeoJson(mapPointsJson(listOfNotNull(ghostPoint)))
    }
    NativeMapStyleEffect(actualStyle,admittedStyle,foreground,inspected to pointDraft,
        allowed=currentStyleOwner,currentStyle={map?.style}) { style ->
        style.getSourceAs<GeoJsonSource>("inspection")?.setGeoJson(mapPointsJson(listOfNotNull(pointDraft ?: inspected)))
    }
    // Same complete recorded geometry as Canvas. Separate keys avoid re-encoding 20k vertices
    // when only isolated anchors change; a style change reuses the view-local encoded geometry.
    val measuredEncoder = remember(lifetime) {NativeMapMeasuredEncoder()}
    val measuredPublication = remember(lifetime) {NativeMapSourcePublication()}
    NativeMapSourceDelivery(actualStyle,admittedStyle,foreground,measured,
        allowed=currentStyleOwner,currentStyle={map?.style},
        prepare={segments ->
            val worker=currentCoroutineContext()
            mapOf(com.programmesport.outing.MeasuredTrace.MAP_SOURCE to measuredEncoder.trace(segments) {worker.ensureActive()})
        },publish={style,prepared ->
            measuredPublication.publish(style,prepared) {id,json -> style.getSourceAs<GeoJsonSource>(id)?.setGeoJson(json)}
        })
    NativeMapSourceDelivery(actualStyle,admittedStyle,foreground,measuredAnchors,
        allowed=currentStyleOwner,currentStyle={map?.style},
        prepare={anchors ->
            val worker=currentCoroutineContext()
            mapOf(com.programmesport.outing.MeasuredTrace.ANCHOR_SOURCE to measuredEncoder.anchors(anchors) {worker.ensureActive()})
        },publish={style,prepared ->
            measuredPublication.publish(style,prepared) {id,json -> style.getSourceAs<GeoJsonSource>(id)?.setGeoJson(json)}
        })
    // Provider/time metadata does not change marker geometry. A fresh fix at the same point
    // still belongs to the live owner, but does not reallocate 65 accuracy vertices or write JNI.
    val positionGeometry = liveFix?.takeIf {it.valid()}?.let {it.point to it.accuracyM}
    val livePublication = remember(lifetime) {NativeMapSourcePublication()}
    NativeMapSourceDelivery(actualStyle,admittedStyle,foreground,positionGeometry,
        allowed=currentStyleOwner,currentStyle={map?.style},
        prepare={geometry ->
            // Geometry comes from an admitted real fix; the captured fix supplies its exact accuracy disk.
            mapOf("live-position" to mapPointsJson(listOfNotNull(geometry?.first)),
                "live-accuracy" to mapLocationAccuracyJson(liveFix?.takeIf {it.valid()}))
        },publish={style,prepared ->
            livePublication.publish(style,prepared) {id,json -> style.getSourceAs<GeoJsonSource>(id)?.setGeoJson(json)}
            renderedPosition=if(style.getSourceAs<GeoJsonSource>("live-position")!=null)positionGeometry?.first else null
        })
    key(lifetime) {MapOpeningPresentation(initialized=map!=null,modifier=modifier,
        onUnavailableChanged={unavailable->if(lifetime.alive)onOpeningUnavailable(unavailable)}) {
        AndroidView(factory = { gestureHost.apply { addView(view, android.widget.FrameLayout.LayoutParams(-1, -1)) } }, modifier = Modifier.fillMaxSize().testTag("map-gestures").semantics {
        contentDescription = "Carte Outdoor. ${route?.name ?: "Choisis un point de départ"}. ${if(showAll && alternatives.isNotEmpty()) alternatives.size else if(route!=null)1 else 0} parcours affichés." +
            (if (measured.any { it.size >= 2 }) " Trace mesurée." else "") +
            (if (onPick != null || onMoveWaypoint != null) " Maintiens un point puis déplace-le ; confirme ou annule avant de l’utiliser." else "")
        val actions = ((if (onPick != null) listOf(CustomAccessibilityAction("Choisir le centre de la carte") chooseCenter@{
                if (!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@chooseCenter false
                val at = map?.cameraPosition?.target
                val point = at?.let { GeoPoint(it.latitude, it.longitude) }?.takeIf { it.valid() }
                if (!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                    point == null || pick.value == null) false else {
                    pointDraft = point; draftOwner = MapPointOwner(target.value); confirmPoint = true; true
                }
            }) else emptyList()) + if (onPick == null && onMoveWaypoint != null) editableWaypoints.map { stop ->
                CustomAccessibilityAction("Déplacer ${stop.label} au centre de la carte") moveCenter@{
                    if (!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@moveCenter false
                    val at = map?.cameraPosition?.target
                    val point = at?.let { GeoPoint(it.latitude, it.longitude) }?.takeIf { it.valid() }
                    if (!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || point == null) false
                    else { draftOwner = MapPointOwner(target.value, stop); pointDraft = point; confirmPoint = true; true }
                }
            } else emptyList()) + if (searchPlacePoint != null) listOf(
            CustomAccessibilityAction("Afficher la fiche de $searchPlaceLabelFr") {
                if (!lifetime.alive || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) false
                else { searchPlaceTap.value(); true }
            }) else emptyList()
        customActions = actions + CustomAccessibilityAction(if (perspective3D) "Passer en vue 2D" else "Passer en vue 3D") {
            requestPerspective(!perspective3D)
        }
        stateDescription = (if (perspectiveCamera.pending) "Vue ${if (perspective3D) "3D" else "2D"} demandée. "
            else if (perspective3D) "Vue 3D en perspective. " else "Vue 2D. ") + "Zoom %.2f".format(java.util.Locale.ROOT, zoom) +
            if (locationEnabled) " · ${if(liveFix==null) "Position indisponible" else if(loaded && renderedPosition==liveFix.point) "Position transmise à la carte" else "Position reçue · repère en attente"} · ${if(following) "Caméra en suivi" else "Carte libre"}" else " · Localisation inactive"
    })}}
    if (confirmPoint && pointDraft != null) NativeMapPointConfirmation(
        { pointDraft = null; draftOwner = null; confirmPoint = false },
        label = draftOwner?.waypoint?.let { "${editableWaypoints.indexOf(it) + 1}. ${it.label}" }) {
        val point = pointDraft
        val held = draftOwner
        val allowed = available(held)
        pointDraft = null; draftOwner = null; confirmPoint = false
        if (lifetime.alive && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            point != null && point.valid() && allowed) {
            if (held?.waypoint != null) moveWaypoint.value?.invoke(held.waypoint.id, point)
            else pick.value?.invoke(point)
        }
    }
}

private fun mapLabels(route:RunningRoute?,features:List<OfflineMapFeature>):List<Pair<GeoPoint,String>> {
    val waypoints=route?.waypoints.orEmpty().mapIndexed {index,w->w.point to "${index+1}. ${w.label.take(30)}"}
    val places=features.filter {it.layer in offlinePoiLayers && !it.name.isNullOrBlank()}
        .distinctBy {it.name}.take(16).map {feature->
            val at=if(feature.geometry.contains("Point"))feature.paths.first().first() else
                GeoPoint((feature.bounds.north+feature.bounds.south)/2,(feature.bounds.west+feature.bounds.east)/2)
            at to feature.name!!.take(32)
        }
    return waypoints+places
}

private fun mapLabelJson(labels:List<Pair<GeoPoint,String>>)=JsonObject(mapOf("type" to JsonPrimitive("FeatureCollection"),
    "features" to JsonArray(labels.mapIndexed {index,label->JsonObject(mapOf("type" to JsonPrimitive("Feature"),
        "properties" to JsonObject(mapOf("image" to JsonPrimitive("local-label-$index"))),
        "geometry" to JsonObject(mapOf("type" to JsonPrimitive("Point"),"coordinates" to
            JsonArray(listOf(JsonPrimitive(label.first.lon),JsonPrimitive(label.first.lat))))))) })))

/** Font shaping stays on the device. Native symbols use these local bitmaps, no font endpoint. */
internal data class LocalMapLabelStyle(val color:String,val halo:String,val italic:Boolean,val demiBold:Boolean)
internal fun localMapLabelStyle(role:RegionalLabels.Role,dark:Boolean):LocalMapLabelStyle {
    val palette=com.programmesport.map.VectorBasemapStyle.palette(dark)
    return LocalMapLabelStyle(when(role) {
        RegionalLabels.Role.WATER -> palette.waterText
        RegionalLabels.Role.PATH -> palette.pathText
        else -> palette.text
    },palette.halo,role==RegionalLabels.Role.PEAK || role==RegionalLabels.Role.WATER,role==RegionalLabels.Role.SETTLEMENT)
}

private fun localLabelBitmap(label:String,density:Float,dark:Boolean,role:RegionalLabels.Role,
    fonts:NotoMapTypefaces.Faces):Bitmap {
    val style=localMapLabelStyle(role,dark)
    val text=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize=12*density;color=android.graphics.Color.parseColor(style.color)
        typeface=fonts.select(italic=style.italic,bold=style.demiBold)
    }
    val padding=4*density
    val metrics=text.fontMetrics
    val width=kotlin.math.ceil(text.measureText(label)+2*padding).toInt().coerceAtLeast(1)
    val height=kotlin.math.ceil(metrics.descent-metrics.ascent+2*padding).toInt().coerceAtLeast(1)
    val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).apply {this.density=(density*160).toInt()}
    val canvas=Canvas(bitmap)
    val halo=Paint(text).apply {color=android.graphics.Color.parseColor(style.halo);this.style=Paint.Style.STROKE;strokeWidth=3*density;strokeJoin=Paint.Join.ROUND}
    val baseline=padding-metrics.ascent
    canvas.drawText(label,padding,baseline,halo)
    canvas.drawText(label,padding,baseline,text)
    return bitmap
}

private fun jsonArrayOf(values: List<GeoPoint>) = JsonArray(values.map { JsonArray(listOf(JsonPrimitive(it.lon), JsonPrimitive(it.lat))) })
internal fun mapPointsJson(points: List<GeoPoint>): String = JsonObject(mapOf("type" to JsonPrimitive("FeatureCollection"),
    "features" to JsonArray(points.filter { it.valid() }.map { point -> JsonObject(mapOf("type" to JsonPrimitive("Feature"),
        "properties" to JsonObject(emptyMap()), "geometry" to JsonObject(mapOf("type" to JsonPrimitive("Point"),
            "coordinates" to JsonArray(listOf(JsonPrimitive(point.lon),JsonPrimitive(point.lat))))))) }))).toString()

/** Geodesic uncertainty disk, not a path or a measured geographical feature. Unknown
 * accuracy stays absent. Longitudes are unwrapped around the fix to preserve a small disk
 * at the date line; they are rendering coordinates only, never routing vertices. */
internal fun mapLocationAccuracyJson(fix: OutdoorLocationFix?): String {
    val radius = fix?.accuracyM?.takeIf { it.isFinite() && it > 0 && fix.valid() }
        ?: return mapPointsJson(emptyList())
    val latitude = Math.toRadians(fix.point.lat)
    val longitude = Math.toRadians(fix.point.lon)
    val angular = radius / 6371000.0
    val ring = (0..64).map { i ->
        val bearing = 2 * PI * i / 64
        val lat = asin((sin(latitude)*cos(angular) + cos(latitude)*sin(angular)*cos(bearing)).coerceIn(-1.0,1.0))
        val lon = longitude + atan2(sin(bearing)*sin(angular)*cos(latitude), cos(angular)-sin(latitude)*sin(lat))
        JsonArray(listOf(JsonPrimitive(Math.toDegrees(lon)),JsonPrimitive(Math.toDegrees(lat))))
    }
    return JsonObject(mapOf("type" to JsonPrimitive("FeatureCollection"),"features" to JsonArray(listOf(
        JsonObject(mapOf("type" to JsonPrimitive("Feature"),"properties" to JsonObject(emptyMap()),
            "geometry" to JsonObject(mapOf("type" to JsonPrimitive("Polygon"),"coordinates" to JsonArray(listOf(JsonArray(ring)))))))
    )))).toString()
}

/** Every LineString is an existing connected source segment. No flatten/reconnect operation. */
internal fun mapRouteJson(routes: List<RunningRoute>): String = mapRouteSegmentsJson(routes.flatMap(RouteMath::segments))

internal fun mapRouteSegmentsJson(segments: List<List<GeoPoint>>, checkActive: () -> Unit = {}): String {
    checkActive()
    val json=StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[")
    var first=true
    for(segment in segments) {
        checkActive()
        if(segment.size<2)continue
        if(!first)json.append(',')
        first=false
        json.append("{\"type\":\"Feature\",\"properties\":{},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[")
        for((index,point) in segment.withIndex()) {
            checkActive()
            if(index>0)json.append(',')
            // Exactly the same JsonPrimitive double representation as the previous tree encoder.
            json.append('[').append(JsonPrimitive(point.lon).toString()).append(',')
                .append(JsonPrimitive(point.lat).toString()).append(']')
        }
        json.append("]}}")
    }
    checkActive()
    return json.append("]}").toString()
}

/** Rebuild polygon nesting from retained rings for rendering only. This preserves holes and
 * disconnected areas; it never changes source geometry or creates routing connections. */
private fun polygonCoordinates(paths:List<List<GeoPoint>>):JsonArray {
    val rings=paths.filter {it.size>=3}.map { if(it.first()==it.last())it else it+it.first() }
    fun inside(p:GeoPoint,ring:List<GeoPoint>):Boolean {
        var result=false
        ring.zipWithNext().forEach { (a,b)->
            if((a.lat>p.lat)!=(b.lat>p.lat) && p.lon<(b.lon-a.lon)*(p.lat-a.lat)/(b.lat-a.lat)+a.lon)result=!result
        }
        return result
    }
    val containers=rings.indices.associateWith {index->rings.indices.filter {it!=index && inside(rings[index].first(),rings[it])} }
    return JsonArray(rings.indices.filter {containers.getValue(it).size%2==0}.map {outer->
        val holes=rings.indices.filter {index->containers.getValue(index).size==containers.getValue(outer).size+1 && outer in containers.getValue(index)}
        JsonArray(listOf(jsonArrayOf(rings[outer]))+holes.map {jsonArrayOf(rings[it])})
    })
}

internal fun offlineFeatureJson(features: List<OfflineMapFeature>): JsonObject = JsonObject(mapOf("type" to JsonPrimitive("FeatureCollection"),
    "features" to JsonArray(features.flatMap { feature ->
        val polygon=feature.geometry.contains("Polygon")
        val point=feature.geometry.contains("Point")
        val kind=if(polygon)"MultiPolygon" else if(point)"Point" else "LineString"
        val geometries=if(polygon)listOf(polygonCoordinates(feature.paths)) else feature.paths.filter {it.isNotEmpty()}.map {path->
            if(point)JsonArray(listOf(JsonPrimitive(path.first().lon),JsonPrimitive(path.first().lat))) else jsonArrayOf(path)
        }
        geometries.map {coordinates->JsonObject(mapOf("type" to JsonPrimitive("Feature"), "properties" to JsonObject(mapOf(
                "layer" to JsonPrimitive(feature.layer.name),"name" to JsonPrimitive(feature.name.orEmpty()),
                "kind" to JsonPrimitive(kind))), "geometry" to JsonObject(mapOf("type" to JsonPrimitive(kind),"coordinates" to coordinates)))) }
    })))

internal fun routeMapStyle(layers: List<MapLayer>, route: RunningRoute?, alternatives: List<RunningRoute>,
    origin: GeoPoint?, venue: GeoPoint?, features: List<OfflineMapFeature>, bounds: MapBounds?, local: Boolean,
    tileSize: Int = 256, coverageAreas: List<MapBounds> = emptyList(),
    measured: List<List<GeoPoint>> = emptyList(), measuredAnchors: List<GeoPoint> = emptyList(),
    regionalPath: String? = null, regionalAttribution: String? = null,
    regionalLabelPoints: List<Pair<GeoPoint, String>> = emptyList(),regionalMode:Boolean=false,
    tileResource:(String)->String={it},dark:Boolean=false,regionalMetadataJson:String?=null,motion:Boolean=true, themes: Set<MapTheme> = emptySet(), terrain3D: Boolean = false,
    /** URL « pmtiles://… » du module de relief couvrant la vue, sinon null (serveur admis en ligne). */
    terrainDemTiles: String? = null,
    /** Zoom maximal du module local ; sans module, le serveur en ligne sert jusqu'à z14. */
    terrainDemTilesMaxZoom: Int = 14,
    /** Tous les calques construits, masqués sauf [themes] : basculer un calque ne réinstalle plus le style. */
    allThemes: Boolean = false): String {
    val visibleThemes = themes
    @Suppress("NAME_SHADOWING") val themes = if (allThemes) MapTheme.entries.toSet() else themes
    val sources = linkedMapOf<String, JsonElement>()
    val rendered = mutableListOf<JsonElement>()
    val buildingCandidates = mutableListOf<JsonObject>()
    var glyphs:String?=null
    fun layer(id:String,type:String,source:String?=null,paint:JsonObject,filter:JsonElement?=null,minzoom:Int?=null,sourceLayer:String?=null) {
        rendered += JsonObject(buildMap {
            put("id",JsonPrimitive(id));put("type",JsonPrimitive(type));source?.let {put("source",JsonPrimitive(it))}
            sourceLayer?.let { put("source-layer", JsonPrimitive(it)) }
            put("paint",paint);filter?.let {put("filter",it)};minzoom?.let {put("minzoom",JsonPrimitive(it))}
            if(type=="line")put("layout",JsonObject(mapOf("line-cap" to JsonPrimitive("round"),"line-join" to JsonPrimitive("round"))))
        })
    }
    fun paint(vararg pairs:Pair<String,JsonElement>)=JsonObject(mapOf(*pairs))
    fun literal(value:String)=JsonPrimitive(value)
    fun data(id:String,json:String) {sources[id]=JsonObject(mapOf("type" to literal("geojson"),"data" to Codec.json.parseToJsonElement(json)))}
    fun line(id:String,source:String,color:String,width:Float,opacity:Float=1f) { layer(id,"line",source,paint(
        "line-color" to literal(color),"line-width" to JsonPrimitive(width),"line-opacity" to JsonPrimitive(opacity))) }
    layer("warm-ground","background",paint=paint("background-color" to literal(com.programmesport.map.VectorBasemapStyle.palette(dark).ground)))
    if (!local && !regionalMode && regionalPath == null) {
        // Keep text above opaque raster overlays. Photo IGN shares the already
        // admitted vector provider for names, without covering the image in fills.
        val vector = if (MapLayer.OSM in layers || MapLayer.PHOTO in layers || themes.isNotEmpty())
            com.programmesport.map.VectorBasemapStyle.fragments(dark,tileResource) else null
        val vectorLabels = vector?.layers?.filter {
            it.jsonObject["type"]?.jsonPrimitive?.content == "symbol"
        }.orEmpty()
        if (vector != null) {
            sources.putAll(vector.sources);glyphs=vector.glyphs
            buildingCandidates.addAll(vector.layers.map { it.jsonObject })
            if (MapLayer.OSM in layers) rendered.addAll(vector.layers.filter {
                it.jsonObject["type"]?.jsonPrimitive?.content != "symbol"
            })
        }
        // Recette 19/11 : satellite partout. Sentinel-2 (monde, ~10 m) sous les photos IGN (France, 20 cm) : hors de France,
        // l'IGN ne répond pas et l'imagerie mondiale reste visible ; en France, les photos IGN la recouvrent.
        if (MapLayer.PHOTO in layers) {
            sources["world-satellite"]=JsonObject(mapOf("type" to literal("raster"),"tiles" to JsonArray(listOf(literal(tileResource(MapNetworkPolicy.SATELLITE_TILES)))),
                "tileSize" to JsonPrimitive(256),"maxzoom" to JsonPrimitive(15)))
            layer("world-satellite","raster","world-satellite",paint("raster-saturation" to JsonPrimitive(.08f),"raster-fade-duration" to JsonPrimitive(if(motion)150 else 0)))
            // Orthophotos nationales ouvertes (10–60 cm) : chacune bornée à son emprise, donc aucune requête ailleurs.
            com.programmesport.OpenOrthophotos.ALL.forEach { o ->
                sources[o.id]=JsonObject(buildMap {
                    put("type",literal("raster")); put("tiles",JsonArray(listOf(literal(tileResource(o.template)))))
                    put("tileSize",JsonPrimitive(256)); put("maxzoom",JsonPrimitive(o.maxzoom))
                    put("bounds",JsonArray(o.bounds.map { JsonPrimitive(it) }))
                    if (o.tms) put("scheme",literal("tms"))
                })
                layer(o.id,"raster",o.id,paint("raster-fade-duration" to JsonPrimitive(if(motion)150 else 0)))
            }
        }
        layers.filter {it!=MapLayer.OSM}.distinct().forEach { choice ->
        val id="tiles-${choice.name}"
        val template=choice.url(17001,17002,17).replace("TILEMATRIX=17","TILEMATRIX={z}").replace("TILEROW=17002","TILEROW={y}").replace("TILECOL=17001","TILECOL={x}")
        val rasterPaint = paint("raster-opacity" to JsonPrimitive(if(choice==MapLayer.RELIEF).4f else 1f),
            "raster-saturation" to JsonPrimitive(if(choice==MapLayer.IGN).12f else if(choice==MapLayer.PHOTO).08f else 0f),
            "raster-contrast" to JsonPrimitive(if(choice==MapLayer.IGN).1f else if(choice==MapLayer.PHOTO).06f else 0f),"raster-fade-duration" to JsonPrimitive(if(motion)150 else 0))
        // Recette 19/11 : tuiles fines (écran dense) seulement à partir du zoom rue, où la netteté compte ; en vue d'ensemble,
        // des tuiles 256 quatre fois moins nombreuses gardent le glissement fluide et ménagent le serveur. Pas de rechargement.
        val fineFrom = SHARP_RASTER_FROM_ZOOM
        // Recette S21+ passe 4 : le relief ombré (semi-transparent, mélangé à chaque image) faisait 49 % d'images saccadées
        // et 44 °C ; un ombrage est flou par nature, il reste en tuiles 256 à tous les zooms (quatre fois moins de tuiles).
        val coarse = choice == MapLayer.RELIEF
        val split = !coarse && tileSize < 256 && choice.maxZoom > fineFrom
        sources[id]=JsonObject(mapOf("type" to literal("raster"),"tiles" to JsonArray(listOf(literal(tileResource(template)))),
            "tileSize" to JsonPrimitive(if (coarse) 256 else tileSize.coerceIn(64, 512)),"minzoom" to JsonPrimitive(choice.minZoom),"maxzoom" to JsonPrimitive(choice.maxZoom)))
        if (split) {
            sources["$id-wide"]=JsonObject(mapOf("type" to literal("raster"),"tiles" to JsonArray(listOf(literal(tileResource(template)))),
                "tileSize" to JsonPrimitive(256),"minzoom" to JsonPrimitive(choice.minZoom),"maxzoom" to JsonPrimitive(choice.maxZoom)))
            rendered += JsonObject(mapOf("id" to literal("$id-wide"),"type" to literal("raster"),"source" to literal("$id-wide"),
                "maxzoom" to JsonPrimitive(fineFrom),"paint" to rasterPaint))
            rendered += JsonObject(mapOf("id" to literal(id),"type" to literal("raster"),"source" to literal(id),
                "minzoom" to JsonPrimitive(fineFrom),"paint" to rasterPaint))
        } else layer(id,"raster",id,rasterPaint)
        }
        sources["commune-outline"]=JsonObject(mapOf("type" to literal("geojson"),"data" to Codec.json.parseToJsonElement("""{"type":"FeatureCollection","features":[]}""")))
        rendered += JsonObject(mapOf("id" to literal("commune-outline-halo"),"type" to literal("line"),"source" to literal("commune-outline"),
            "paint" to paint("line-color" to literal("#FFFFFF"),"line-width" to JsonPrimitive(5),"line-opacity" to JsonPrimitive(.85f))))
        rendered += JsonObject(mapOf("id" to literal("commune-outline"),"type" to literal("line"),"source" to literal("commune-outline"),
            "paint" to paint("line-color" to literal("#D93A2B"),"line-width" to JsonPrimitive(2.5f),
                "line-dasharray" to JsonArray(listOf(JsonPrimitive(2),JsonPrimitive(1.5))))))
        if (vector != null && themes.isNotEmpty()) {
            val src = com.programmesport.map.VectorBasemapSource.SOURCE_ID
            // Recette 18/11 : sur le Plan IGN, des traits fins sans liseré se perdaient dans le dessin IGN. Chaque calque a
            // désormais un liseré blanc, un trait qui grossit avec le zoom et apparaît plus tôt ; filtres en expressions.
            fun any(vararg f:JsonElement)=JsonArray(listOf(literal("any"))+f)
            fun field(key:String,vararg values:String)=JsonArray(listOf(literal("in"),JsonArray(listOf(literal("get"),literal(key))),
                JsonArray(listOf(literal("literal"),JsonArray(values.map(::literal))))))
            fun either(vararg values:String)=any(field("class",*values),field("subclass",*values))
            fun frName()=JsonArray(listOf(literal("coalesce"),JsonArray(listOf(literal("get"),literal("name:fr"))),
                JsonArray(listOf(literal("get"),literal("name"))),literal("")))
            fun width(at10:Float,at16:Float)=JsonArray(listOf(literal("interpolate"),JsonArray(listOf(literal("linear"))),JsonArray(listOf(literal("zoom"))),
                JsonPrimitive(10),JsonPrimitive(at10),JsonPrimitive(16),JsonPrimitive(at16)))
            fun cased(id:String,sourceLayer:String,filter:JsonElement,color:String,at10:Float,at16:Float,minzoom:Int,dash:JsonArray?=null) {
                layer("theme-$id-casing","line",src,paint("line-color" to literal("#FFFFFF"),"line-width" to width(at10+2.5f,at16+3f),
                    "line-opacity" to JsonPrimitive(.9f)),filter,minzoom=minzoom,sourceLayer=sourceLayer)
                layer("theme-$id","line",src,JsonObject(buildMap {
                    put("line-color",literal(color));put("line-width",width(at10,at16));put("line-opacity",JsonPrimitive(1))
                    dash?.let { put("line-dasharray",it) }
                }),filter,minzoom=minzoom,sourceLayer=sourceLayer)
            }
            // Audit des tuiles (19/11, Chamonix, Yosemite, Banff, Blue Mountains, Paris, New York, Londres) : les chemins sont
            // class=path (footway, pedestrian, steps, cycleway, bridleway…) ou track ; quais et couloirs n'en sont pas.
            val runnable = JsonArray(listOf(literal("all"),field("class","path","track"),JsonArray(listOf(literal("!"),field("subclass","platform","corridor")))))
            // Les points (eau, toilettes, refuges) n'existent qu'au niveau de tuile 14 : une source jumelle, déclarée en 256 px,
            // charge ce niveau dès le zoom 13 de la carte, sans aucune autre requête que les tuiles du même fond.
            val dense = "$src-dense-poi"
            if (MapTheme.WATER in themes || MapTheme.HUTS in themes || MapTheme.TOILETS in themes || MapTheme.CAMPING in themes || MapTheme.TRACKS in themes) sources[dense] = JsonObject(buildMap {
                putAll(sources.getValue(src).jsonObject); put("tileSize", JsonPrimitive(256)); put("minzoom", JsonPrimitive(13))
            })
            if (MapTheme.RUN in themes) cased("run","transportation",runnable,"#B5531F",1.2f,3.2f,11,
                JsonArray(listOf(JsonPrimitive(2),JsonPrimitive(1.2))))
            // Au zoom de marche, le nom de chaque chemin suit son tracé.
            if (MapTheme.RUN in themes) rendered += JsonObject(buildMap {
                put("id",literal("theme-run-names"));put("type",literal("symbol"));put("source",literal(src))
                put("source-layer",literal("transportation_name"));put("minzoom",JsonPrimitive(14))
                put("filter",runnable)
                put("layout",JsonObject(mapOf("symbol-placement" to literal("line"),"text-field" to frName(),
                    "text-font" to JsonArray(listOf(literal(com.programmesport.map.VectorBasemapSource.FONT_BOLD))),
                    "text-size" to JsonPrimitive(11),"text-optional" to JsonPrimitive(true))))
                put("paint",paint("text-color" to literal("#7A3A16"),"text-halo-color" to literal("#FFFFFF"),"text-halo-width" to JsonPrimitive(1.6)))
            })
            if (MapTheme.WATER in themes) layer("theme-water","circle",dense,paint("circle-radius" to width(4f,7f),
                "circle-color" to literal("#1E6FD9"),"circle-stroke-color" to literal("#FFFFFF"),"circle-stroke-width" to JsonPrimitive(2.5)),
                either("drinking_water","water_point","spring"),minzoom=13,sourceLayer="poi")
            if (MapTheme.BOUNDARIES in themes) cased("boundaries","boundary",
                JsonArray(listOf(literal("all"),JsonArray(listOf(literal("<="),JsonArray(listOf(literal("get"),literal("admin_level"))),JsonPrimitive(6))),
                    JsonArray(listOf(literal("!="),JsonArray(listOf(literal("get"),literal("maritime"))),JsonPrimitive(1))))),
                "#7A3FB0",1.4f,3f,4,JsonArray(listOf(JsonPrimitive(3),JsonPrimitive(2))))
            // Calques de randonnée (refuges, sommets, toilettes) : des repères nets, posés sur n'importe quel fond, avec leur nom.
            fun marker(id:String,sourceLayer:String?,filter:JsonElement?,color:String,radius:Float,minzoom:Int,text:JsonElement?,textMinzoom:Int,
                source:String=src) {
                layer("theme-$id","circle",source,paint("circle-radius" to JsonPrimitive(radius),"circle-color" to literal(color),
                    "circle-stroke-color" to literal("#FFFFFF"),"circle-stroke-width" to JsonPrimitive(2)),filter,minzoom=minzoom,sourceLayer=sourceLayer)
                text?.let { field -> rendered += JsonObject(buildMap {
                    put("id",literal("theme-$id-labels"));put("type",literal("symbol"));put("source",literal(source))
                    sourceLayer?.let { put("source-layer",literal(it)) };put("minzoom",JsonPrimitive(textMinzoom));filter?.let { put("filter",it) }
                    put("layout",JsonObject(mapOf("text-field" to field,"text-font" to JsonArray(listOf(literal(com.programmesport.map.VectorBasemapSource.FONT_BOLD))),
                        "text-size" to JsonPrimitive(12),"text-offset" to JsonArray(listOf(JsonPrimitive(0),JsonPrimitive(1.1))),"text-anchor" to literal("top"),
                        "text-optional" to JsonPrimitive(true))))
                    put("paint",paint("text-color" to literal(color),"text-halo-color" to literal("#FFFFFF"),"text-halo-width" to JsonPrimitive(1.6)))
                }) }
            }
            if (MapTheme.HUTS in themes) marker("huts","poi",either("alpine_hut","wilderness_hut","shelter"),"#B5532A",6.5f,13,frName(),14,dense)
            if (MapTheme.PEAKS in themes) marker("peaks","mountain_peak",null,"#6B4E2E",4.5f,9,
                // Le fond vectoriel nomme déjà ses sommets ; sur IGN, le calque ajoute nom et altitude.
                if (MapLayer.OSM in layers || MapLayer.PHOTO in layers) null else JsonArray(listOf(literal("case"),
                    JsonArray(listOf(literal("has"),literal("ele"))),
                    JsonArray(listOf(literal("concat"),frName(),literal(" · "),JsonArray(listOf(literal("to-string"),JsonArray(listOf(literal("get"),literal("ele"))))),literal(" m"))),
                    frName())),11)
            if (MapTheme.TOILETS in themes) marker("toilets","poi",either("toilets"),"#3B6EA8",5.5f,13,literal("WC"),15,dense)
            if (MapTheme.CAMPING in themes) marker("camping","poi",either("camp_site","caravan_site"),"#2E7A28",6f,13,frName(),14,dense)
            // Audit des tuiles (19/11, Paris-Bercy, New York, Berlin, Sydney, Lille) : l'anneau de piste est un polygone
            // landuse class=track au niveau 14, et le stade un point poi athletics (ou pitch/athletics).
            if (MapTheme.FITNESS in themes) {
                sources["theme-fitness-src"] = JsonObject(mapOf("type" to literal("geojson"),
                    "data" to Codec.json.parseToJsonElement("""{"type":"FeatureCollection","features":[]}""")))
                marker("fitness",null,null,"#6A4BB5",6f,13,frName(),14,"theme-fitness-src")
            }
            if (MapTheme.TRACKS in themes) {
                val ring = JsonArray(listOf(literal("=="),JsonArray(listOf(literal("get"),literal("class"))),literal("track")))
                layer("theme-tracks-fill","fill",dense,paint("fill-color" to literal("#C8553D"),"fill-opacity" to JsonPrimitive(.35)),ring,minzoom=13,sourceLayer="landuse")
                layer("theme-tracks","line",dense,paint("line-color" to literal("#C8553D"),"line-width" to width(1.5f,3f)),ring,minzoom=13,sourceLayer="landuse")
                marker("tracks-points","poi",JsonArray(listOf(literal("any"),field("class","athletics"),field("subclass","athletics"))),"#C8553D",6f,13,frName(),14,dense)
                // Terrains de football nommés des tuiles (poi pitch, subclass soccer ou liste « soccer;… »).
                marker("tracks-pitches","poi",JsonArray(listOf(literal("all"),field("class","pitch"),
                    field("subclass","soccer","soccer;basketball","soccer;american_football","soccer;rugby","soccer;handball"))),"#2E7A28",5f,14,frName(),15,dense)
            }
        }
        // Surcouches complètes (monde entier, très fournies en Europe) : toutes peuvent s'empiler.
        fun overlay(theme:MapTheme,id:String,template:String,maxzoom:Int,opacity:Float) {
            if (theme !in themes) return
            sources[id]=JsonObject(mapOf("type" to literal("raster"),"tiles" to JsonArray(listOf(literal(tileResource(template)))),
                "tileSize" to JsonPrimitive(256),"maxzoom" to JsonPrimitive(maxzoom)))
            layer(id,"raster",id,paint("raster-opacity" to JsonPrimitive(opacity),"raster-fade-duration" to JsonPrimitive(if(motion)150 else 0)))
        }
        overlay(MapTheme.CYCLE,"overlay-cycle",MapNetworkPolicy.CYCLE_TILES,18,.95f)
        overlay(MapTheme.HIKING,"overlay-hiking",MapNetworkPolicy.HIKING_TILES,17,.9f)
        overlay(MapTheme.MTB,"overlay-mtb",MapNetworkPolicy.MTB_TILES,17,.9f)
        overlay(MapTheme.CYCLE_ROUTES,"overlay-cycle-routes",MapNetworkPolicy.CYCLE_ROUTE_TILES,17,.9f)
        overlay(MapTheme.SKI,"overlay-ski",MapNetworkPolicy.SKI_TILES,17,.9f)
        // Terrain 3D seulement quand la caméra est inclinée : à plat, ni grille d'altitude ni calcul GPU.
        // (La source elle-même est choisie plus bas : module local couvrant la vue, sinon ce serveur.)
        // Recette 20/11 : plus d'ombrage tiré de ce relief. Il contient le fond marin et dessinait des taches sombres
        // sur l'eau (New York) ; le volume du terrain suffit à la profondeur.
        // Sur le Plan IGN, ses propres noms suffisent : pas de deuxième jeu d'étiquettes.
        if (MapLayer.OSM in layers || MapLayer.PHOTO in layers) rendered.addAll(vectorLabels)
    }
    if (local) {
        sources["offline"]=JsonObject(mapOf("type" to literal("geojson"),"data" to offlineFeatureJson(features)))
        val colors=linkedMapOf(OfflineMapLayer.VEGETATION to "#CDDCC8",OfflineMapLayer.WATER to "#8DBDCF",
            OfflineMapLayer.BUILDINGS to "#C9BFB2",OfflineMapLayer.CONTOURS to "#C2AD89",
            OfflineMapLayer.STREAMS to "#79AFC5",OfflineMapLayer.ROADS to "#8A7D6C")
        colors.forEach { (kind,color) ->
            val filter=JsonArray(listOf(literal("=="),literal("layer"),literal(kind.name)))
            val type=if(kind in setOf(OfflineMapLayer.VEGETATION,OfflineMapLayer.WATER,OfflineMapLayer.BUILDINGS))"fill" else "line"
            layer("local-${kind.name}",type,"offline",if(type=="fill")paint("fill-color" to literal(color),"fill-opacity" to JsonPrimitive(.9f))
                else paint("line-color" to literal(color),"line-width" to JsonPrimitive(if(kind==OfflineMapLayer.CONTOURS).65f else 1.8f)),filter)
        }
        val pointFilter=JsonArray(listOf(literal("=="),literal("kind"),literal("Point")))
        layer("local-poi","circle","offline",paint("circle-radius" to JsonPrimitive(3),"circle-color" to literal("#527364"),
            "circle-stroke-color" to literal("#FFFDF7"),"circle-stroke-width" to JsonPrimitive(1.5)),pointFilter,minzoom=12)
    }
    if (regionalPath != null) {
        // The product caller calculates this style off Main. Read the same bounded,
        // immutable archive metadata that the store admitted, rather than guessing
        // that every PMTiles source uses the old regional roads/paths schema.
        val metadata = regionalMetadataJson ?: com.programmesport.regional.PmTiles.Archive(File(regionalPath)).metadataJson()
        val regional = com.programmesport.regional.RegionalMapStyle.fragments(
            regionalPath, metadata, regionalAttribution.orEmpty(), dark)
        sources.putAll(regional.sources)
        rendered.addAll(regional.layers)
        buildingCandidates.addAll(regional.layers.map { it.jsonObject })
    }
    // Terrain 3D seulement quand la caméra est inclinée : à plat, ni grille d'altitude ni calcul GPU.
    // Le module de relief local prime dès qu'il couvre toute la vue (« pmtiles://… », aucune requête
    // réseau) ; sinon le serveur Terrarium déjà admis — mais seulement tant qu'un fond en ligne est
    // possible. Hors ligne sans module couvrant : pas de relief du tout, jamais de requête cachée.
    if (terrain3D) {
        val localTiles = terrainDemTiles
        if (localTiles != null || (!local && !regionalMode && regionalPath == null)) {
            sources["terrain-dem"] = JsonObject(mapOf("type" to literal("raster-dem"),
                "tiles" to JsonArray(listOf(literal(localTiles ?: tileResource(MapNetworkPolicy.TERRAIN_TILES)))),
                "encoding" to literal("terrarium"), "tileSize" to JsonPrimitive(256),
                "maxzoom" to JsonPrimitive(if (localTiles != null) terrainDemTilesMaxZoom else 14)))
        }
    }
    // Use the already admitted building source. The field filter keeps missing heights as flat footprints.
    // Private routes, measured traces and markers remain after this native volume layer.
    val volumes = NativeMapBuildings.layers(buildingCandidates, dark, photo = MapLayer.PHOTO in layers)
    val firstLabel = rendered.indexOfFirst { it.jsonObject["type"] == JsonPrimitive("symbol") }
    if (firstLabel < 0) rendered.addAll(volumes) else rendered.addAll(firstLabel, volumes)
    data("alternatives",mapRouteJson(alternatives.filter {it.id!=route?.id}));line("alternative-halo","alternatives","#FFFDF7",5f,.85f);line("alternative-lines","alternatives","#8C8198",2.5f,.72f)
    val tracePalette = com.programmesport.map.RouteOverlayStyle.palette(dark)
    data("route",mapRouteJson(listOfNotNull(route)))
    line("route-halo","route",tracePalette.contour,com.programmesport.map.RouteOverlayStyle.haloWidth(4f))
    line("route-line","route",tracePalette.route,4f)
    data(com.programmesport.outing.MeasuredTrace.MAP_SOURCE, com.programmesport.outing.MeasuredTrace.geoJson(measured))
    line("measured-halo", com.programmesport.outing.MeasuredTrace.MAP_SOURCE, tracePalette.contour, com.programmesport.map.RouteOverlayStyle.haloWidth(4.5f))
    line("measured-line", com.programmesport.outing.MeasuredTrace.MAP_SOURCE, tracePalette.measured, 4.5f)
    data(com.programmesport.outing.MeasuredTrace.ANCHOR_SOURCE, com.programmesport.outing.MeasuredTrace.anchorJson(measuredAnchors))
    layer("measured-anchor","circle",com.programmesport.outing.MeasuredTrace.ANCHOR_SOURCE,paint("circle-radius" to JsonPrimitive(6),"circle-color" to literal("#7051CA"),
        "circle-stroke-width" to JsonPrimitive(2.5),"circle-stroke-color" to literal("#FFFDF7")))
    data("waypoints",mapPointsJson(route?.waypoints?.map {it.point}.orEmpty()))
    data("origin",mapPointsJson(listOfNotNull(origin)));data("venue",mapPointsJson(listOfNotNull(venue)));data("inspection",mapPointsJson(emptyList()))
    data("ghost-point",mapPointsJson(emptyList()))
    layer("ghost-point-marker","circle","ghost-point",paint("circle-radius" to JsonPrimitive(7),"circle-color" to literal("#8A8F98"),
        "circle-stroke-width" to JsonPrimitive(2.5),"circle-stroke-color" to literal("#FFFDF7")))
    listOf("waypoints" to "#FFFDF7","origin" to "#237E73","venue" to "#C06D45","inspection" to "#7051CA").forEach { (id,color)->
        layer("$id-marker","circle",id,paint("circle-radius" to JsonPrimitive(if(id=="inspection")7 else if(id=="origin")9 else 5),"circle-color" to literal(color),
            "circle-stroke-width" to JsonPrimitive(2.5),"circle-stroke-color" to literal("#FFFDF7")))
    }
    val labels=mapLabels(route,features) + if(regionalPath!=null) regionalLabelPoints else emptyList()
    sources["labels"]=JsonObject(mapOf("type" to literal("geojson"),"data" to mapLabelJson(labels)))
    rendered+=JsonObject(mapOf("id" to literal("place-labels"),"type" to literal("symbol"),"source" to literal("labels"),"minzoom" to JsonPrimitive(12.5),
        "layout" to JsonObject(mapOf("icon-image" to JsonArray(listOf(literal("get"),literal("image"))),"icon-anchor" to literal("left"),
            "icon-offset" to JsonArray(listOf(JsonPrimitive(8),JsonPrimitive(-8))),"icon-allow-overlap" to JsonPrimitive(false),"icon-padding" to JsonPrimitive(4)))))
    data("live-accuracy",mapPointsJson(emptyList()))
    layer("live-accuracy-disk","fill","live-accuracy",paint("fill-color" to literal("#267BC4"),
        "fill-opacity" to JsonPrimitive(.18f),"fill-outline-color" to literal("#267BC4")))
    data("live-position",mapPointsJson(emptyList()))
    layer("live-position-halo","circle","live-position",paint("circle-radius" to JsonPrimitive(11),
        "circle-color" to literal("#267BC4"),"circle-opacity" to JsonPrimitive(.18f)))
    layer("live-position-dot","circle","live-position",paint("circle-radius" to JsonPrimitive(6),
        "circle-color" to literal("#267BC4"),"circle-stroke-width" to JsonPrimitive(2.5),"circle-stroke-color" to literal("#FFFFFF")))
    data(NativeSearchMarker.SOURCE,NativeSearchMarker.data(null,""))
    rendered.add(NativeSearchMarker.layer())
    // SDK places symbol layers from last to first: reserve these real geometries before labels.
    rendered.addAll(com.programmesport.map.MapLabelClearance.layers("route",
        com.programmesport.outing.MeasuredTrace.MAP_SOURCE, "live-position"))
    (coverageAreas.ifEmpty { listOfNotNull(bounds) }).takeIf { it.isNotEmpty() }?.let { areas ->
        val rings=areas.map { area->listOf(GeoPoint(area.south,area.west),GeoPoint(area.north,area.west),GeoPoint(area.north,area.east),GeoPoint(area.south,area.east),GeoPoint(area.south,area.west)) }
        sources["coverage"]=JsonObject(mapOf("type" to literal("geojson"),"data" to JsonObject(mapOf("type" to literal("Feature"),"properties" to JsonObject(emptyMap()),
            "geometry" to JsonObject(mapOf("type" to literal("MultiLineString"),"coordinates" to JsonArray(rings.map { jsonArrayOf(it) })))))))
        line("coverage-border","coverage","#9483A6",1.5f,.75f)
    }
    val shownLayers = if (!allThemes) rendered else rendered.map { el ->
        val o = el.jsonObject
        val theme = mapThemeOfLayer(o["id"]?.jsonPrimitive?.content.orEmpty())
        if (theme == null || theme in visibleThemes) el
        else JsonObject(o + ("layout" to JsonObject((o["layout"]?.jsonObject ?: JsonObject(emptyMap())) + ("visibility" to literal("none")))))
    }
    val document=linkedMapOf<String,JsonElement>("version" to JsonPrimitive(8),"name" to literal("Programme Sport · Outdoor"),
        "sources" to JsonObject(sources),"layers" to JsonArray(shownLayers),
        "transition" to JsonObject(mapOf("duration" to JsonPrimitive(0),"delay" to JsonPrimitive(0))))
    if ("terrain-dem" in sources) document["terrain"]=JsonObject(mapOf("source" to literal("terrain-dem"),"exaggeration" to JsonPrimitive(1.6)))
    glyphs?.let {document["glyphs"]=literal(it)}
    regionalAttribution?.let { document["metadata"]=JsonObject(mapOf("attribution" to literal(it))) }
    return JsonObject(document).toString()
}

/** Zoom à partir duquel le fond raster passe aux tuiles fines sur écran dense. */
internal const val SHARP_RASTER_FROM_ZOOM = 14

/** Tuile absente (hors couverture, mer, zoom non publié) : ni panne ni refus — recette 20/11, satellite à l'étranger. */
internal val ABSENT_TILE_STATUSES = setOf(204, 400, 404, 410)

/** Le calque auquel appartient une couche du style (theme-*, overlay-*), ou null pour le fond et le tracé. */
internal fun mapThemeOfLayer(id: String): MapTheme? = when {
    id == "overlay-cycle" -> MapTheme.CYCLE
    id == "overlay-cycle-routes" -> MapTheme.CYCLE_ROUTES
    id == "overlay-hiking" -> MapTheme.HIKING
    id == "overlay-mtb" -> MapTheme.MTB
    id == "overlay-ski" -> MapTheme.SKI
    id.startsWith("theme-run") -> MapTheme.RUN
    id.startsWith("theme-water") -> MapTheme.WATER
    id.startsWith("theme-boundaries") -> MapTheme.BOUNDARIES
    id.startsWith("theme-huts") -> MapTheme.HUTS
    id.startsWith("theme-peaks") -> MapTheme.PEAKS
    id.startsWith("theme-toilets") -> MapTheme.TOILETS
    id.startsWith("theme-camping") -> MapTheme.CAMPING
    id.startsWith("theme-tracks") -> MapTheme.TRACKS
    id.startsWith("theme-fitness") -> MapTheme.FITNESS
    else -> null
}

/** Same confirmation component as the planner; the renderer never commits on gesture release. */
@Composable
internal fun NativeMapPointConfirmation(dismiss: () -> Unit, label: String? = null, confirm: () -> Unit) =
    Confirm(label?.let { "Déplacer $it ?" } ?: "Choisir ce point ?", "Le parcours reste inchangé si tu annules.", "Confirmer", dismiss, confirm)

/** Logical destination of a private map preview; never a callback identity. */
internal data class MapPointOwner(val selection: String, val waypoint: RouteWaypoint? = null) {
    fun available(target: String, canPick: Boolean, waypoints: List<RouteWaypoint>, canMove: Boolean): Boolean =
        selection == target && if (waypoint == null) canPick else !canPick && canMove && waypoint in waypoints
}

/** Initial palette installation precedes detail fades; a retired style callback has no effect. */
internal fun <T> installMapStyleAppearance(motion:Boolean,
    install:(TransitionOptions,(T)->Unit)->Unit,isCurrent:()->Boolean,
    setTransition:(T,TransitionOptions)->Unit,onReady:()->Unit) {
    install(TransitionOptions(0,0,false)) { style ->
        if(isCurrent()) {
            setTransition(style,TransitionOptions(if(motion)150 else 0,0,motion))
            onReady()
        }
    }
}
