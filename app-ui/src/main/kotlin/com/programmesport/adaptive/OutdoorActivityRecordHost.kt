package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.experience.journal.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf

/** Les identifiants de provenance font foi ; jamais les noms de sources affichés. */
internal fun outdoorTraceIdentity(a:Activity):String? = a.sources.mapNotNull { it.recordId?.takeIf { id->id.startsWith("outdoor:") }
    ?.removePrefix("outdoor:") }.distinct().singleOrNull()?.takeIf { it.isNotBlank() }

internal fun activityDurationCase(a:Activity):ActivityDurations.Case {
    val v=ActiveDuration.verdict(a)
    return when {
        a.activeDuration==null && a.effortContinuity==EffortContinuity.PAR_DEFAULT -> ActivityDurations.Case.UNDOCUMENTED
        a.activeDuration?.let { it<=0 || v.elapsedSeconds?.let { elapsed->it>elapsed*1.05 }==true }==true -> ActivityDurations.Case.INCOHERENT
        v.continuity==EffortContinuity.DATA_GAPS -> ActivityDurations.Case.DATA_GAPS
        v.activeSeconds==null && v.elapsedSeconds==null -> ActivityDurations.Case.NONE
        v.continuity==EffortContinuity.CONTINUOUS -> if(v.activeSeconds!=null) ActivityDurations.Case.CONTINUOUS_MEASURED else ActivityDurations.Case.CONTINUOUS_ELAPSED_ONLY
        v.continuity==EffortContinuity.PAUSES_DECLARED && v.activeSeconds!=null -> if(a.sport=="run") ActivityDurations.Case.PAUSES_MEASURED_CONTINUOUS_SPORT else ActivityDurations.Case.PAUSES_MEASURED
        v.continuity==EffortContinuity.PAUSES_DECLARED -> if(a.sport=="run") ActivityDurations.Case.PAUSES_UNMEASURED_CONTINUOUS_SPORT else ActivityDurations.Case.PAUSES_UNMEASURED
        else -> ActivityDurations.Case.UNDOCUMENTED
    }
}

internal fun outdoorActivitySheet(a:Activity,link:OutdoorActivityLink?,trace:TraceState2027,removable:Boolean):ActivitySheetScene2027 {
    val fields=mapOf("sport" to SheetField2027.SPORT,"distanceM" to SheetField2027.DISTANCE,
        "duration" to SheetField2027.TOTAL_DURATION,"activeDuration" to SheetField2027.ACTIVE_DURATION,
        "rpe" to SheetField2027.EFFORT,"carriedKg" to SheetField2027.CARRIED_LOAD)
    val provenance=a.fieldSources.mapNotNull { (field,source)->fields[field]?.let { f ->
        val kind=when {
            source.origin==Origin.MANUAL -> SourceKind2027.MANUAL
            source.origin==Origin.ASSISTANT -> SourceKind2027.ASSISTANT
            source.recordId?.startsWith("outdoor:")==true -> if(f==SheetField2027.SPORT) SourceKind2027.USER_CHOICE else SourceKind2027.GPS_TRACE
            else -> SourceKind2027.UNKNOWN
        }
        FieldProvenance2027(f,kind)
    } }
    // qualified est persisté avec l'association ; aucune cause précise n'est reconstruite depuis la trace actuelle.
    val unqualified=link?.qualified==false || link==null && a.reviewState==ReviewState.TO_REVIEW
    val reason=if(unqualified) setOf(NotRetainedReason2027.UNSPECIFIED) else emptySet()
    return ActivitySheet.scene(ActivitySheetInput2027(a.sport,a.at,ActivityCivilTime.zone(a),
        ActivityCivilTime.context(a).ifBlank { null },true,a.distanceM,
        a.fieldSources["distanceM"]?.origin==Origin.MANUAL,a.duration?.toLong(),a.activeDuration,
        activityDurationCase(a),provenance,JournalStatusInput2027(true,reason,a.conflicts.isNotEmpty()),trace,a.corrected,removable))
}

/** Cadre de lecture unique : la correction et le retrait restent les commandes canoniques de l'hôte. */
@Composable
internal fun OutdoorActivityRecordHost(activity:Activity,onCorrect:((Activity)->Unit)?,onRemove:(()->Unit)?,
    onOpenTrace:((String)->Unit)?,onRestoreTrace:(()->Unit)?,dismiss:()->Unit,
    onGhostReplay:((GhostReplayPlan)->Unit)?=null) {
    val app=LocalContext.current.applicationContext as SportApplication
    val id=outdoorTraceIdentity(activity)
    val association=remember(app.repo,id) { id?.let { app.repo.outdoorAssociation(it).map { value->value to true } } ?: flowOf(null to true) }
    val receipt by association.collectAsStateWithLifecycle(initialValue=null to false)
    val current=receipt.first?.activity?.takeIf { it.id==activity.id } ?: activity
    val removed=receipt.first?.removed==true
    val currentId=outdoorTraceIdentity(current)
    var reload by remember(currentId) { mutableIntStateOf(0) }
    val trace by produceState(TraceState2027.CHECKING,currentId,reload) {
        value=TraceState2027.CHECKING
        value=if(currentId==null) TraceState2027.UNREADABLE else try {
            if(app.outdoorRecording.hasTrace(currentId)) TraceState2027.PRESENT else TraceState2027.ABSENT
        } catch(c:CancellationException) { throw c } catch(_:Exception) { TraceState2027.UNREADABLE }
    }
    // La mini-carte : le tracé mesuré lu hors du fil principal, une fois par trace présente.
    val segments by produceState<List<List<com.programmesport.GeoPoint>>?>(null,currentId,trace) {
        value=if(trace!=TraceState2027.PRESENT || currentId==null) null else try { app.outdoorRecording.measuredReading(currentId).segments }
            catch(c:CancellationException) { throw c } catch(_:Exception) { null }
    }
    var scene=outdoorActivitySheet(current,receipt.first?.link,trace,onRemove!=null && receipt.second && !removed)
    if(!receipt.second) scene=scene.copy(status=scene.status.copy(labelFr="Vérification du journal…",sentenceFr=null))
    if(scene.trace?.intent==SheetIntent2027.RestoreTrace) scene=scene.copy(trace=scene.trace!!.copy(
        actionFr=if(onRestoreTrace!=null) "Ouvrir Outdoor pour restaurer une trace" else null,
        intent=if(onRestoreTrace!=null) SheetIntent2027.RestoreTrace else null))
    if(scene.trace?.intent==SheetIntent2027.OpenTrace && onOpenTrace==null)
        scene=scene.copy(trace=scene.trace!!.copy(actionFr=null,intent=null))
    FormDialog(scene.titleFr,dismiss) {
        if (!removed) segments?.let { s -> TraceThumb2027(s, universe(Universe.OUTDOOR).accent,
            onOpen=if(onOpenTrace!=null && currentId!=null) ({ onOpenTrace(currentId) }) else null) }
        if (!removed) ActivityCourseSummary(current)
        if(removed) Text("Retirée du journal sportif. La trace reste indépendante.",Modifier.testTag("activity-sheet-removed"))
        ActivitySheet2027(scene,{ intent->when(intent) {
            SheetIntent2027.Correct -> if(receipt.second && !removed) onCorrect?.invoke(current)
            SheetIntent2027.Remove -> if(receipt.second && !removed) onRemove?.invoke()
            SheetIntent2027.OpenTrace -> if(trace==TraceState2027.PRESENT && currentId!=null) onOpenTrace?.invoke(currentId)
            SheetIntent2027.RestoreTrace -> onRestoreTrace?.invoke()
        } },canCorrect=onCorrect!=null && receipt.second && !removed)
        if(!removed && trace==TraceState2027.PRESENT && currentId!=null && onGhostReplay!=null) {
            var preparing by remember(currentId) { mutableStateOf(false) }
            var ghostError by remember(currentId) { mutableStateOf<String?>(null) }
            val scope=rememberCoroutineScope()
            OutlinedButton({
                if(!preparing) {
                    preparing=true;ghostError=null
                    scope.launch {
                        val plan=try {
                            withContext(Dispatchers.IO) { GhostReplay.prepare(app.outdoorRecording.store,currentId,System.currentTimeMillis()) }
                        } catch(c:CancellationException) { throw c } catch(_:Exception) { null }
                        preparing=false
                        if(plan==null) ghostError="Cette trace n'a pas assez de points horodatés pour servir de fantôme."
                        else onGhostReplay(plan)
                    }
                }
            },Modifier.fillMaxWidth().testTag("ghost-replay")) { Text("Refaire avec le fantôme") }
            ghostError?.let { Text(it,Modifier.testTag("ghost-replay-error")) }
        }
        if(trace==TraceState2027.UNREADABLE) TextButton({reload++},Modifier.testTag("activity-sheet-retry-trace")) { Text("Réessayer la lecture de la trace") }
        // Les origines historiques restent consultables, sans changer leur identité ou leur titre dans le stockage.
        var diagnostic by remember { mutableStateOf(false) }
        TextButton({diagnostic=!diagnostic},Modifier.testTag("activity-record-diagnostic")) {Text("Sources et diagnostic")}
        if(diagnostic) Column { current.sources.forEach { source->Text(source.name);Text(source.origin.name) }
            Text(ActiveDuration.verdict(current).reason)
        }
    }
}
