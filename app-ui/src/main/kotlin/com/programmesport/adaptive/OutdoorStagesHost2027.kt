package com.programmesport.adaptive

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.OutdoorLocationFix
import com.programmesport.RunningRoute
import com.programmesport.experience.outdoor.*
import com.programmesport.outing.*
import java.time.ZoneId
import java.util.UUID

@Composable
internal fun OutdoorStagesHost2027(runtime:OutdoorGuidanceRuntime,view:OutdoorGuidanceView,here:OutdoorLocationFix?,
    route:RunningRoute,kind:OutdoorKind,paused:Boolean) {
    val scene=outdoorStagesScene(view,runtime.roadbook,ZoneId.systemDefault()) ?: return
    var undo by remember(runtime,route.id) { mutableStateOf<Pair<Roadbook,Roadbook>?>(null) }
    var receipt by remember(runtime,route.id) { mutableStateOf<String?>(null) }
    // Un fix ancien ne permet jamais de placer un nouveau point. Aucune position demandée ici.
    val fix=here?.takeIf { it.fresh(SystemClock.elapsedRealtimeNanos()) }
    fun intent(action:StagesIntent2027) {
        val before=runtime.roadbook ?: return
        val ok=when(action) {
            StagesIntent2027.AddPauseHere,StagesIntent2027.AddSupplyHere -> {
                if(!paused || !view.active || fix==null || !fix.fresh(SystemClock.elapsedRealtimeNanos())) return
                val pause=action==StagesIntent2027.AddPauseHere
                runtime.declare(Roadbook.Point("stage-"+UUID.randomUUID().toString().take(12),
                    if(pause) Roadbook.Role.PAUSE else Roadbook.Role.SUPPLY,
                    if(pause) "Pause" else "Ravitaillement",fix.point.lat,fix.point.lon))
            }
            is StagesIntent2027.Remove -> {
                if(before.points.none { it.id==action.id }) return
                runtime.remove(action.id);true
            }
            StagesIntent2027.Forget -> { runtime.forgetRoadbook(route,kind);true }
        }
        val after=runtime.roadbook
        if(ok && after!=null && after!=before) {
            undo=after to before
            val added=after.points.map { it.id }.toSet()-before.points.map { it.id }.toSet()
            receipt=if(runtime.state.value.sheet?.points.orEmpty().any { it.id in added && it.attach!=RoadbookSheet.Attach.ON_TRACE })
                "Point hors du tracé : étape non retenue." else OutdoorStages.receiptFr(action)
        }
    }
    OutdoorStages2027(scene,::intent)
    if(paused) OutdoorStageActions2027(OutdoorStages.pausedActions(fix!=null && view.active),::intent)
    else Text("Mettez le guidage ou l’enregistrement en pause pour ajouter une étape ici.",Modifier.testTag("stages-pause-first"))
    receipt?.let { text -> Row(Modifier.fillMaxWidth().padding(top=8.dp)) {
        Text(text,Modifier.weight(1f).testTag("stages-receipt"))
        if(undo!=null) TextButton({
            val held=undo ?: return@TextButton
            if(runtime.restoreDeclared(held.first,held.second)) {undo=null;receipt="Modification annulée"}
            else {undo=null;receipt="Les étapes ont changé : annulation non appliquée."}
        },Modifier.testTag("stages-undo")) {Text(OutdoorStages.UNDO_FR)}
    } }
    view.message?.let {Text(it)}
}

/** Avant de partir : lecture du même roadbook ; aucune commande de guidage n'est nécessaire. */
@Composable
internal fun OutdoorPreparedStages2027(runtime:OutdoorGuidanceRuntime,route:RunningRoute) {
    val view by runtime.state.collectAsState()
    val kind=when(route.travel) { com.programmesport.TravelMode.WALK->OutdoorKind.WALK
        com.programmesport.TravelMode.RUN->OutdoorKind.RUN;com.programmesport.TravelMode.BIKE->OutdoorKind.BIKE }
    var failure by remember(route) { mutableStateOf(false) }
    val prepared by produceState<StagesScene2027?>(null,runtime,route,view.sheet) {
        value=null;failure=false
        try {
            value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val (book,sheet)=runtime.previewStages(route,kind)
                OutdoorStages.scene(outdoorStagesInput(sheet,book,ZoneId.systemDefault())).let {
                    it.copy(rows=it.rows.map { row->row.copy(removable=false) },forgetFr=null)
                }
            }
        } catch(c:kotlinx.coroutines.CancellationException) {throw c}
          catch(t:Throwable) {if(com.programmesport.ScreenFailures.fatal(t)) throw t;failure=true}
    }
    prepared?.let {OutdoorStages2027(it,{})}
    if(failure) Text("Étapes non lisibles : aucun point ni horaire n’a été reconstitué.",Modifier.testTag("stages-preview-error"))
}
