package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class OfflineRouteState(val route:RunningRoute?=null,val manifest:OfflineMapManifest?=null,
    val estimate:OfflineMapEstimate?=null,val busy:Boolean=false,val progress:String?=null,val error:String?=null,
    val summaries:List<OfflineMapSummary> = emptyList(),val viewport:OfflineMapViewport?=null,
    val verifiedPages:Int=0,val integrityFailure:Boolean=false,val reliefNote:String?=null) {
    val outdated get()=manifest!=null && route?.let { it.points!=manifest.route.points || it.segments!=manifest.route.segments }==true
}

/** A published package stays available while its replacement is estimated/downloaded.
 * Failed opens have no manifest; uncommitted downloads never supply one. Page-read errors
 * remain explicit in viewport.message, independently of the published coverage metadata. */
internal fun OfflineRouteState.coverage2027(): com.programmesport.experience.outdoor.OfflineCoverage = when {
    integrityFailure -> com.programmesport.experience.outdoor.OfflineCoverage.FAILED
    manifest != null && (manifest.pages.isEmpty() || verifiedPages != manifest.pages.size) -> com.programmesport.experience.outdoor.OfflineCoverage.FAILED
    manifest != null && !outdated -> com.programmesport.experience.outdoor.OfflineCoverage.CURRENT
    manifest != null -> com.programmesport.experience.outdoor.OfflineCoverage.OUTDATED
    busy -> com.programmesport.experience.outdoor.OfflineCoverage.DOWNLOADING
    error != null -> com.programmesport.experience.outdoor.OfflineCoverage.FAILED
    else -> com.programmesport.experience.outdoor.OfflineCoverage.NONE
}

/** Public vocabulary only: no raw filesystem path, URL, server body or credential.
 * Business messages come from the unchanged service, geometry and store guards. */
private object OfflineMapPublicFailure {
    private val business = setOf(
        "Estimation trop volumineuse ; r\u00e9duisez la marge",
        "Cette zone contient trop d\u2019extraits ; r\u00e9duisez la marge ou pr\u00e9parez plusieurs parcours",
        "Cette zone contient trop d\u2019objets pour un paquet ; r\u00e9duisez la marge ou pr\u00e9parez plusieurs sorties",
        "L\u2019estimation a expir\u00e9 ; v\u00e9rifiez \u00e0 nouveau la zone",
        "Le transfert d\u00e9passe 256 Mio ; l\u2019ancien paquet reste disponible. R\u00e9duisez la zone.",
        "La source a chang\u00e9 pendant le t\u00e9l\u00e9chargement ; r\u00e9essayez",
        "La source a chang\u00e9 depuis l\u2019estimation ; v\u00e9rifiez \u00e0 nouveau la zone",
        "Extraction interrompue avant la fin ; paquet non publi\u00e9",
        "Page IGN r\u00e9p\u00e9t\u00e9e ; paquet non publi\u00e9",
        "Aucune g\u00e9om\u00e9trie dans cette zone ; aucun paquet cartographique d\u00e9clar\u00e9 disponible",
        "Marge : 250 m \u00e0 5 km",
        "Zone trop \u00e9tendue pour un paquet ; r\u00e9duisez la marge ou pr\u00e9parez plusieurs sorties",
        "Section cartographique trop \u00e9tendue",
        "Parcours trop long : 128 sections maximum ; pr\u00e9parez plusieurs parcours",
        "Section de parcours trop longue",
        "Extraction IGN invalide",
        "G\u00e9om\u00e9trie source trop dense",
        "Paquet cartographique illisible",
        "Vingt paquets maximum ; retirez une ancienne zone",
        "Stockage hors ligne plein (256 Mio) ; retirez une ancienne zone",
        "Ce paquet n\u2019est plus disponible",
    )
    fun message(t: Throwable): String {
        if (t is java.security.GeneralSecurityException) return "Le paquet local n’a pas pu être déchiffré ou authentifié. Il est conservé ; tu peux le retirer explicitement."
        val known=t.message?.takeIf {it.length<=220}
        if ((t is IllegalArgumentException || t is IllegalStateException) && known in business) return requireNotNull(known)
        return "La carte locale n’a pas pu être préparée. Réessaye ; aucun paquet incomplet n’est déclaré prêt."
    }
}

internal class OfflineRouteController(private val scope:CoroutineScope,private val store:OfflineMapStore,
    private val service:OfflineMapService,private val prepareAltitude:(suspend (RunningRoute)->String)?=null,
    private val saveRoute:suspend (RunningRoute)->Unit) {
    companion object { private val downloadGate=Mutex() }
    private val mutable=MutableStateFlow(OfflineRouteState())
    val state=mutable.asStateFlow()
    private var task:Job?=null;private var viewTask:Job?=null;private var generation=0L;private var viewGeneration=0L
    private fun error(t:Throwable)=OfflineMapPublicFailure.message(t)
    private fun execute(action:suspend (Long)->Unit) {
        task?.cancel();val token=++generation
        mutable.update { it.copy(busy=true,error=null) }
        task=scope.launch {
            try { action(token) }
            catch(c:CancellationException) { throw c }
            catch(t:Throwable) { if(ScreenFailures.fatal(t))throw t;update(token) { it.copy(error=error(t)) } }
            finally { update(token) { it.copy(busy=false,progress=null) } }
        }
    }
    private fun update(token:Long,change:(OfflineRouteState)->OfflineRouteState) { if(token==generation)mutable.update(change) }
    fun select(route:RunningRoute?,force:Boolean=false) {
        if(!force && mutable.value.route==route)return
        viewTask?.cancel();viewGeneration++
        mutable.update { it.copy(route=route,manifest=null,estimate=null,viewport=null,verifiedPages=0,integrityFailure=false,reliefNote=null) }
        execute { token->
            val manifest=withContext(Dispatchers.IO) { route?.let { store.manifest(it.id) } }
            val context=currentCoroutineContext()
            val pages=withContext(Dispatchers.IO) { manifest?.let { store.verify(it) { context.ensureActive() } } ?: 0 }
            val summaries=withContext(Dispatchers.IO) { store.summaries() }
            update(token) { it.copy(manifest=manifest,summaries=summaries,verifiedPages=pages,integrityFailure=false) }
        }
    }
    fun refresh() { select(mutable.value.route,force=true) }
    fun estimate(marginM:Int) {
        val route=mutable.value.route ?: return
        execute { token->
            val result=service.estimate(route,marginM) { message->update(token) { it.copy(progress=message) } }
            update(token) { it.copy(estimate=result) }
        }
    }
    fun clearEstimate() { cancel();mutable.update { it.copy(estimate=null) } }
    fun download() {
        val estimate=mutable.value.estimate ?: return
        execute { token->downloadGate.withLock {
            withContext(Dispatchers.IO) { store.discardUncommitted(estimate.route.id) }
            try {
                val m=service.download(estimate,{ layer,page->withContext(Dispatchers.IO) { store.writePage(estimate.route.id,layer,page) } }) {
                    message->update(token) { it.copy(progress=message) }
                }
                currentCoroutineContext().ensureActive()
                withContext(NonCancellable+Dispatchers.IO) { store.publish(m);saveRoute(m.route) } // also findable in the normal route hub, not just in the package list
                val relief=prepareAltitude?.let { prepare ->
                    try { withContext(Dispatchers.IO) { prepare(m.route) } }
                    catch (c: CancellationException) { throw c }
                    catch (t: Throwable) {
                        if (ScreenFailures.fatal(t)) throw t
                        "Altitude du corridor non enregistrée. La carte locale reste disponible. L'échec du réseau n'est pas une absence de relief."
                    }
                }
                val summaries=withContext(Dispatchers.IO) { store.summaries() }
                update(token) { it.copy(manifest=m,estimate=null,summaries=summaries,viewport=null,verifiedPages=m.pages.size,integrityFailure=false,reliefNote=relief) }
            } finally {
                withContext(NonCancellable+Dispatchers.IO) { store.discardUncommitted(estimate.route.id) }
            }
        } }
    }
    fun viewport(box:MapBounds) {
        val m=mutable.value.manifest?.takeUnless { mutable.value.outdated } ?: return
        viewTask?.cancel();val token=++viewGeneration
        viewTask=scope.launch {
            try {
                delay(180)
                val context=currentCoroutineContext()
                val view=withContext(Dispatchers.IO) { store.viewport(m,box) { context.ensureActive() } }
                if(token==viewGeneration)mutable.update { if(it.manifest==m) it.copy(viewport=view) else it }
            } catch(c:CancellationException) { throw c }
            catch(t:Throwable) {
                if(ScreenFailures.fatal(t))throw t
                if(token==viewGeneration)mutable.update { if(it.manifest==m)
                    it.copy(viewport=OfflineMapViewport(emptyList(),message=error(t)),integrityFailure=true,error=error(t)) else it }
            }
        }
    }
    fun openSaved(id:String,onOpen:(RunningRoute)->Unit) {
        execute { token->
            val m=withContext(Dispatchers.IO) { requireNotNull(store.manifest(id)) { "Ce paquet n’est plus disponible" }.also { store.verify(it) } }
            if(token==generation)onOpen(m.route)
        }
    }
    fun delete(id:String) {
        viewGeneration++;viewTask?.cancel()
        execute { token->downloadGate.withLock {
            withContext(Dispatchers.IO) { store.delete(id) }
            val summaries=withContext(Dispatchers.IO) { store.summaries() }
            update(token) { it.copy(summaries=summaries,manifest=it.manifest?.takeUnless { m->m.route.id==id },viewport=null) }
        } }
    }
    fun cancel() {
        generation++;task?.cancel();task=null
        mutable.update { it.copy(busy=false,progress=null) }
    }
    fun deleteAll() {
        viewGeneration++;viewTask?.cancel()
        execute { token->downloadGate.withLock {
            withContext(Dispatchers.IO) { store.deleteAll() }
            update(token) { it.copy(manifest=null,estimate=null,viewport=null,summaries=emptyList()) }
        } }
    }
    suspend fun stopAndJoin() { val old=task;cancel();viewGeneration++;viewTask?.cancelAndJoin();old?.join();downloadGate.withLock { } }
}
