package com.programmesport.adaptive

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import com.programmesport.outing.OutingMetadata
import com.programmesport.outing.RecordedTraceExport
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean

/** Source types never cross: a measured document is prepared only by RecordedTraceExport's runtime reader. */
internal data class OutdoorPlannedGpxSource(val route:RunningRoute,val operation:RouteOperation?) {
    override fun toString()="OutdoorPlannedGpxSource(REDACTED)"
}
internal class OutdoorMeasuredGpxSource(val metadata:OutingMetadata,val target:OutdoorRecordingCommandTarget)
internal class OutdoorGpxFiles(val session:LongGpx.Session,val measured:Boolean=false,val singlePlan:Boolean=false) {
    fun notice(saved:Int,cancelled:Boolean=false):String = when {
        measured -> if(cancelled)RecordedTraceExport.CANCELLED else if(saved==1)RecordedTraceExport.WRITTEN else RecordedTraceExport.INTERRUPTED
        singlePlan -> if(cancelled)"Export annulé ; aucun parcours exporté." else if(saved==1)"Parcours GPX exporté ; aucune activité réalisée n’a été créée" else "Export interrompu ; aucun export complet confirmé."
        else -> session.copy(saved=saved,cancelled=cancelled).noticeFr()
    }
}
internal fun plannedOutdoorGpxFiles(route:RunningRoute):OutdoorGpxFiles {
    if(!LongGpx.needsParts(route)) {
        require(RouteMath.valid(route)) {"Parcours invalide."}
        return OutdoorGpxFiles(LongGpx.Session(listOf(RouteMath.gpx(route).toByteArray(Charsets.UTF_8)),
            listOf("programme-sport-parcours.gpx"),0,false),singlePlan=true)
    }
    val exchange=LongGpx.exchange(route.segments.ifEmpty {listOf(route.points)},route.name.ifBlank {"Parcours prévu"})
    require(exchange.rejoined!=null && exchange.parts.isNotEmpty()) {
        exchange.noticesFr.lastOrNull() ?: "Pas de tracé exportable : aucune géométrie n'est inventée."
    }
    return OutdoorGpxFiles(LongGpx.session(exchange))
}
internal suspend fun measuredOutdoorGpxFiles(runtime:OutdoorRecordingRuntime,source:OutdoorMeasuredGpxSource):OutdoorGpxFiles {
    val id=source.metadata.id
    val name=runtime.exportName(id)
    val xml=runtime.export(id)
    return OutdoorGpxFiles(LongGpx.Session(listOf(xml.toByteArray(Charsets.UTF_8)),listOf(name),0,false),measured=true)
}
internal class OutdoorGpxRetired:CancellationException("OUTDOOR_GPX_SOURCE_RETIRED")
internal class OutdoorGpxPicker<S>(val pending:Boolean,val start:(S)->Unit)
private class OutdoorGpxRequest<S>(val source:S,val epoch:Long) {
    val registration=java.util.UUID.randomUUID().toString()
    var files by mutableStateOf<OutdoorGpxFiles?>(null)
    var part by mutableIntStateOf(0)
    var uri by mutableStateOf<Uri?>(null)
    var launchedPart=-1
    var returnedPart=-1
    var authenticating=false
    var writing=false
}

/** One immutable preparation and one Android registration per request/part. No global 'latest export' slot. */
@Composable internal fun <S:Any> rememberOutdoorGpxDocumentPicker(epoch:()->Long,sourceCurrent:(S)->Boolean,
    prepare:suspend (S)->OutdoorGpxFiles,description:String,onNotice:(String)->Unit,
    authorizeForTest:((()->Unit)->Unit)?=null):OutdoorGpxPicker<S> {
    val context=LocalContext.current.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val authority=LocalJournalGestureAuthority.current
    val authorityRevision=authority?.revision?.collectAsState()?.value
    val renderedLease=remember(authority,authorityRevision,lifecycleState) {authority?.capture()}
    val owner=remember(lifecycle,authority) {AtomicBoolean(true)}
    val scope=rememberCoroutineScope()
    val latestEpoch=rememberUpdatedState(epoch)
    val latestCurrent=rememberUpdatedState(sourceCurrent)
    val latestPrepare=rememberUpdatedState(prepare)
    val notice=rememberUpdatedState(onNotice)
    var request by remember(owner) {mutableStateOf<OutdoorGpxRequest<S>?>(null)}
    var authRequest by remember(owner) {mutableStateOf<OutdoorGpxRequest<S>?>(null)}
    fun current(expected:OutdoorGpxRequest<S>,part:Int=expected.part)=owner.get() && request===expected &&
        expected.part==part && latestEpoch.value()==expected.epoch && latestCurrent.value(expected.source)
    fun allowed()=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && (authority==null || authority.capture()!=null)
    fun finish(expected:OutdoorGpxRequest<S>,message:String?) {
        if(authRequest===expected)authRequest=null
        if(request===expected) {
            request=null
            if(owner.get() && message!=null)notice.value(message)
        }
    }
    val protection=rememberProtectedAction {message ->authRequest?.let {finish(it,message)}}
    DisposableEffect(owner) {onDispose {owner.set(false);request=null;authRequest=null}}
    val expected=request
    val part=expected?.part ?: 0
    val sourceStillCurrent=expected?.let {current(it)} ?: true
    LaunchedEffect(expected,part,sourceStillCurrent) {
        if(expected!=null && !sourceStillCurrent)finish(expected,
            if(expected.writing) "Export GPX interrompu : la source a changé et le fichier peut être incomplet."
            else "La source GPX a changé. Recommence depuis sa fiche.")
    }
    val registry=requireNotNull(LocalActivityResultRegistryOwner.current).activityResultRegistry
    var launcher by remember(registry,expected,part) {mutableStateOf<ActivityResultLauncher<String>?>(null)}
    DisposableEffect(registry,expected,part) {
        // Full random key is owned by this volatile request, never restored into a new source.
        // In particular, a recreated host cannot register B under A's saved Compose picker key.
        val registered=expected?.let {source ->registry.register("outdoor-gpx-${source.registration}-$part",
            ActivityResultContracts.CreateDocument("application/gpx+xml")) {uri ->
                if(source.part==part && source.returnedPart!=part) {
                    if(current(source,part) && source.launchedPart==part) {
                        source.returnedPart=part
                        if(uri==null)finish(source,source.files?.notice(part,true)) else source.uri=uri
                    } else finish(source,"La source GPX a changé. Choisis à nouveau le parcours ou la trace.")
                }
            }
        }
        launcher=registered
        onDispose {registered?.unregister()}
    }
    LaunchedEffect(expected,expected?.files,part,lifecycleState,launcher) {
        val files=expected?.files ?: return@LaunchedEffect
        val picker=launcher ?: return@LaunchedEffect
        if(!allowed())return@LaunchedEffect
        if(!current(expected,part)) {finish(expected,"La source GPX a changé. Recommence depuis sa fiche.");return@LaunchedEffect}
        if(expected.launchedPart==part)return@LaunchedEffect
        expected.launchedPart=part
        try {picker.launch(files.session.names[part])}
        catch(cancelled:CancellationException) {throw cancelled}
        catch(_:Exception) {finish(expected,"Le sélecteur GPX n’a pas pu être ouvert. Réessaie.")}
    }
    LaunchedEffect(expected,expected?.uri,part,lifecycleState) {
        val uri=expected?.uri ?: return@LaunchedEffect
        if(!allowed() || expected.authenticating || expected.writing)return@LaunchedEffect
        if(!current(expected,part)) {finish(expected,"La source GPX a changé. Aucun document écrit.");return@LaunchedEffect}
        expected.authenticating=true;authRequest=expected
        val confirmed=confirmed@{
            if(expected.writing)return@confirmed
            if(current(expected,part) && allowed()) {
                expected.writing=true
                scope.launch {
                    try {
                        val bytes=requireNotNull(expected.files).session.bytes[part]
                        withContext(Dispatchers.IO) {
                            val job=currentCoroutineContext()
                            fun check() {job.ensureActive();if(!current(expected,part) || !allowed())throw OutdoorGpxRetired()}
                            check()
                            requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use {out ->
                                var offset=0
                                while(offset<bytes.size) {check();val count=minOf(8192,bytes.size-offset);out.write(bytes,offset,count);offset+=count}
                                check();out.flush()
                            }
                            check()
                        }
                        if(current(expected,part)) {
                            val files=requireNotNull(expected.files)
                            notice.value(files.notice(part+1))
                            if(part+1==files.session.bytes.size)finish(expected,null)
                            else {expected.uri=null;expected.authenticating=false;expected.writing=false;expected.part=part+1}
                        } else finish(expected,"La source GPX a changé. Aucun export complet confirmé.")
                    } catch(_:OutdoorGpxRetired) {finish(expected,"Export GPX interrompu : sa source n’est plus actuelle. Le document externe n’a pas été supprimé.")}
                    catch(cancelled:CancellationException) {
                        finish(expected,"Export GPX interrompu : aucun export complet confirmé.");throw cancelled
                    }
                    catch(_:Exception) {finish(expected,"Export GPX interrompu : aucun export complet confirmé.")}
                }
            } else if(expected.part==part)finish(expected,"La source GPX a changé. Aucun document écrit.")
            Unit
        }
        if(authorizeForTest!=null)authorizeForTest(confirmed) else protection.request(description,confirmed)
    }
    return OutdoorGpxPicker(request!=null) {source ->
        request?.takeIf {!current(it)}?.let {finish(it,null)}
        if(request==null && owner.get() && allowed() && (authority==null || authority.accepts(renderedLease)) && latestCurrent.value(source)) {
            val next=OutdoorGpxRequest(source,latestEpoch.value());request=next
            scope.launch {
                try {
                    val files=withContext(Dispatchers.Default) {latestPrepare.value(source)}
                    if(current(next))next.files=files else finish(next,"La source GPX a changé. Recommence depuis sa fiche.")
                } catch(cancelled:CancellationException) {
                    finish(next,"Préparation GPX interrompue. Recommence depuis sa fiche.");throw cancelled
                }
                catch(error:Exception) {finish(next,(error as? RecordedTraceExport.Refused)?.message ?: "Cette source ne peut pas être exportée en GPX.")}
            }
        }
    }
}
