package com.programmesport.adaptive

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

/** Only the CSV confirmation button receives this launcher. No payload/URI in SavedState. */
@Composable internal fun rememberCsvExportPicker(vm:AppModel,
    authorizeForTest:((()->Unit)->Unit)?=null):()->Unit {
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val authority=LocalJournalGestureAuthority.current
    val owner=remember(vm,lifecycle,authority) {CsvExportRequestOwner({vm.dataEpoch.value},vm.repo::captureJournalSource,
        vm.repo::journalSourceCurrent,{
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && (authority==null || authority.capture()!=null)
        })}
    val revision by owner.revision.collectAsState()
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val dataEpoch by vm.dataEpoch.collectAsState()
    val sourceRevision by vm.repo.journalExportRevision.collectAsState()
    val gesture=remember(owner,revision,lifecycleState,dataEpoch,sourceRevision) {owner.capture()}
    var ticket by remember {mutableStateOf<CsvExportRequestOwner.Ticket?>(null)}
    var result by remember {mutableStateOf<Uri?>(null)}
    var authenticating by remember {mutableStateOf<CsvExportRequestOwner.Ticket?>(null)}
    val authentication=rememberProtectedAction {message->
        val expected=authenticating
        if(expected!=null) {
            val current=owner.current(expected)
            owner.finish(expected)
            if(ticket===expected) {ticket=null;result=null}
            authenticating=null
            if(current)vm.message.value=message
        }
    }
    fun finish(expected:CsvExportRequestOwner.Ticket) {
        if(authenticating===expected) {authenticating=null;authentication.cancel()}
        owner.finish(expected)
        if(ticket===expected) {ticket=null;result=null}
    }
    DisposableEffect(owner,lifecycle) {
        val observer=LifecycleEventObserver {_,event->
            if(event==Lifecycle.Event.ON_PAUSE)owner.pause()?.let(::finish)
        }
        lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer);owner.close()}
    }
    key(ticket) {
        val rendered=ticket
        val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {uri->
            if(rendered!=null && owner.returned(rendered)) {
                if(uri==null)finish(rendered) else result=uri
            } else if(rendered!=null)finish(rendered)
        }
        LaunchedEffect(rendered) {
            if(rendered!=null) {
                if(!owner.launch(rendered)) {finish(rendered);return@LaunchedEffect}
                try {picker.launch("programme-sport-${LocalDate.now()}.csv")}
                catch(cancelled:CancellationException) {throw cancelled}
                catch(error:Exception) {
                    val current=owner.current(rendered);finish(rendered)
                    if(current)vm.message.value="Le sélecteur de fichier n’a pas pu être ouvert. Réessaie."
                }
            }
        }
    }
    LaunchedEffect(ticket,result,lifecycleState) {
        val expected=ticket ?: return@LaunchedEffect
        val uri=result ?: return@LaunchedEffect
        if(!lifecycleState.isAtLeast(Lifecycle.State.RESUMED))return@LaunchedEffect
        if(!owner.current(expected)) {finish(expected);return@LaunchedEffect}
        if(owner.authenticate(expected)) {
            authenticating=expected
            val confirmed={
                if(authenticating===expected)authenticating=null
                if(owner.current(expected))vm.exportCsv(uri,owner,expected)
                else finish(expected)
            }
            if(authorizeForTest!=null)authorizeForTest(confirmed)
            else authentication.request("Exporter les données personnelles en CSV",confirmed)
        }
    }
    // The VM retires a completed/rejected ticket; clear only the exact old UI slot.
    LaunchedEffect(ticket,vm.busy.collectAsState().value,sourceRevision,dataEpoch) {
        val expected=ticket ?: return@LaunchedEffect
        if(!owner.current(expected))finish(expected)
    }
    return {
        val requested=owner.begin(gesture)
        if(requested!=null) {result=null;ticket=requested}
    }
}
