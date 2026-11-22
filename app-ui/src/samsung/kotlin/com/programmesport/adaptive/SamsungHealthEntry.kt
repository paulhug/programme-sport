package com.programmesport.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.error.*
import java.time.*
import kotlinx.coroutines.*

internal fun Context.samsungActivity(): Activity? = when(this) {
    is Activity -> this
    is ContextWrapper -> baseContext.samsungActivity()
    else -> null
}
internal val samsungLabels = mapOf(
    "BLOOD_GLUCOSE" to "Glycémie", "BLOOD_OXYGEN" to "Oxygène sanguin", "BLOOD_PRESSURE" to "Tension",
    "BODY_COMPOSITION" to "Poids et composition", "BODY_TEMPERATURE" to "Température corporelle",
    "ENERGY_SCORE" to "Score d’énergie", "EXERCISE" to "Séances sportives", "FLOORS_CLIMBED" to "Étages",
    "HEART_RATE" to "Fréquence cardiaque", "IRREGULAR_HEART_RHYTHM_NOTIFICATION" to "Rythme irrégulier",
    "NUTRITION" to "Nutrition", "SKIN_TEMPERATURE" to "Température cutanée", "SLEEP_APNEA" to "Apnée",
    "SLEEP" to "Sommeil", "WATER_INTAKE" to "Hydratation")

private fun samsungAggregateLabel(kind: SamsungAggregateKind): String = when(kind) {
    SamsungAggregateKind.ACTIVE_CALORIES_BURNED_GOAL_LAST -> "Objectif d’énergie active"
    SamsungAggregateKind.ACTIVE_TIME_GOAL_LAST -> "Objectif de temps actif"
    SamsungAggregateKind.ACTIVITY_SUMMARY_TOTAL_ACTIVE_CALORIES_BURNED -> "Énergie active totale"
    SamsungAggregateKind.ACTIVITY_SUMMARY_TOTAL_CALORIES_BURNED -> "Énergie totale"
    SamsungAggregateKind.ACTIVITY_SUMMARY_TOTAL_ACTIVE_TIME -> "Temps actif total"
    SamsungAggregateKind.ACTIVITY_SUMMARY_TOTAL_DISTANCE -> "Distance totale"
    SamsungAggregateKind.EXERCISE_TOTAL_CALORIES -> "Énergie des activités"
    SamsungAggregateKind.EXERCISE_TOTAL_DURATION -> "Durée totale des activités"
    SamsungAggregateKind.FLOORS_CLIMBED_TOTAL -> "Étages montés"
    SamsungAggregateKind.HEART_RATE_MIN -> "Fréquence cardiaque minimale"
    SamsungAggregateKind.HEART_RATE_MAX -> "Fréquence cardiaque maximale"
    SamsungAggregateKind.NUTRITION_GOAL_LAST_CALORIES -> "Objectif d’énergie alimentaire"
    SamsungAggregateKind.NUTRITION_TOTAL_CALORIES -> "Énergie alimentaire totale"
    SamsungAggregateKind.SLEEP_GOAL_LAST_BED_TIME -> "Objectif d’heure de coucher"
    SamsungAggregateKind.SLEEP_GOAL_LAST_WAKE_UP_TIME -> "Objectif d’heure de réveil"
    SamsungAggregateKind.SLEEP_TOTAL_DURATION -> "Durée totale de sommeil"
    SamsungAggregateKind.STEPS_GOAL_LAST -> "Objectif de pas"
    SamsungAggregateKind.STEPS_TOTAL -> "Total de pas"
    SamsungAggregateKind.WATER_INTAKE_GOAL_LAST -> "Objectif d’hydratation"
    SamsungAggregateKind.WATER_INTAKE_TOTAL -> "Hydratation totale"
}

/** No exception payload is logged or shown: an SDK message may contain health data. */
internal fun samsungError(error: Throwable): String {
    if(error is HealthImportFailure)return "La lecture s’est arrêtée pendant : ${importStageLabel(error.fault.stage)}."
    val code=(error as? HealthDataException)?.errorCode
    val detail=when(code) {
        ErrorCode.ERR_INVALID_CALLER,ErrorCode.ERR_ACCESS_CONTROL -> "Samsung Health n’autorise pas cette version de l’application."
        ErrorCode.ERR_NO_USER_PERMISSION -> "Autorisation Samsung refusée ou retirée."
        ErrorCode.ERR_PLATFORM_NOT_INSTALLED -> "Samsung Health n’est pas installé."
        ErrorCode.ERR_OLD_VERSION_PLATFORM -> "Mets Samsung Health à jour (6.30.2 minimum)."
        ErrorCode.ERR_PLATFORM_NOT_INITIALIZED -> "Ouvre Samsung Health et termine son initialisation."
        ErrorCode.ERR_PLATFORM_DISABLED -> "Réactive Samsung Health dans les réglages Android."
        ErrorCode.ERR_OUT_OF_SPACE -> "Espace disponible insuffisant."
        else -> when(error.message) {
            "SAMSUNG_PERMISSION_REQUIRED","SAMSUNG_PERMISSION_REVOKED" -> "Autorisation absente ou retirée ; aperçu effacé."
            "HEALTH_ARCHIVE_PAGE_LIMIT","HEALTH_ARCHIVE_RUN_LIMIT","HEALTH_ARCHIVE_STORAGE_LIMIT" -> "Cet historique est trop volumineux pour être ouvert ici."
            "SAMSUNG_ARCHIVE_KEY_MISSING" -> "Clé locale indisponible : archive conservée sans réinitialisation."
            else -> "Lecture indisponible. Vérifie les dates, les autorisations et Samsung Health."
        }
    }
    return detail
}

@Composable
fun SamsungHealthDiagnosticEntry(archiveOverride: ReviewedHealthPages? = null, archivesOnly:Boolean=false, dismiss: () -> Unit) {
    val context=LocalContext.current
    val activity=context.samsungActivity()
    val scope=rememberCoroutineScope()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val archive=remember { archiveOverride ?: SamsungArchiveFiles.open(context) }
    // Lazy: a missing service or class is reported by the action boundary, not during composition.
    val store=remember { lazy { HealthDataService.getStore(context.applicationContext,scope) } }
    val transport=remember { lazy { SdkSamsungReadTransport(store.value) } }
    var kind by rememberSaveable { mutableStateOf("RECORD:EXERCISE") }
    var from by rememberSaveable { mutableStateOf(LocalDate.now().minusDays(6).toString()) }
    var until by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var route by rememberSaveable { mutableStateOf(false) }
    var choose by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf("RECORD") }
    var message by remember { mutableStateOf("Choisissez une famille et autorisez sa lecture.") }
    var session by remember { mutableStateOf<SamsungReadSession?>(null) }
    var preview by remember { mutableStateOf<ArchiveBatch?>(null) }
    var receipts by remember { mutableStateOf<List<ReviewedHealthPages.Receipt>>(emptyList()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var resolution by remember { mutableStateOf<ResolvablePlatformException?>(null) }
    var detail by remember { mutableStateOf<RawHealthRecord?>(null) }
    var openedArchive by remember { mutableStateOf<ReviewedHealthPages.Receipt?>(null) }
    var archivedPage by remember { mutableStateOf<ArchiveBatch?>(null) }
    var archivePageIndex by rememberSaveable { mutableIntStateOf(0) }
    var openedArchiveId by rememberSaveable { mutableStateOf<String?>(null) }
    var archivedRecordIndex by rememberSaveable { mutableIntStateOf(-1) }
    var resumeTick by remember { mutableIntStateOf(0) }
    val busy=job!=null
    fun action(block: suspend () -> Unit) {
        if(job!=null)return
        // Publish the Job before starting: a synchronous validation failure must
        // not leave a completed Job assigned forever after finally has cleared it.
        val task=scope.launch(start=CoroutineStart.LAZY) {
            try { block() }
            catch(c: CancellationException) { message="Lecture interrompue ; pages confirmées conservées.";throw c }
            catch(e: Throwable) {
                if(com.programmesport.ScreenFailures.fatal(e))throw e
                session?.discardPreview();preview=null;detail=null;openedArchive=null;archivedPage=null
                resolution=(e as? ResolvablePlatformException)?.takeIf { it.hasResolution }
                message=samsungError(e)
            } finally { job=null }
        }
        job=task
        task.start()
    }
    fun plan()=SamsungReadPlan(kind,from,until,ZoneId.systemDefault().id,route)
    suspend fun refreshArchives() { receipts=withContext(Dispatchers.IO) { archive.receipts() } }
    LaunchedEffect(resumeTick) { action {
        refreshArchives()
        openedArchiveId?.let { id ->
            openedArchive=receipts.firstOrNull { it.id==id }
            if(openedArchive!=null) {
                archivedPage=withContext(Dispatchers.IO) { archive.page(id,archivePageIndex) }
                detail=archivedPage?.upserts?.getOrNull(archivedRecordIndex)
            }
        }
    } }
    DisposableEffect(lifecycle,activity) {
        val releasePrivacy=HealthWindowPrivacy.acquire(activity?.window)
        val observer=LifecycleEventObserver { _, event ->
            if(event==Lifecycle.Event.ON_STOP) {
                job?.cancel();session?.discardPreview();preview=null
                // Confirmed local navigation survives a comparison in Samsung Health.
                // The window remains secure in recents. Unconfirmed previews are still cleared.
                if(openedArchive==null)detail=null
            }
            if(event==Lifecycle.Event.ON_RESUME)resumeTick++
            if(event==Lifecycle.Event.ON_RESUME && job==null && session!=null) action {
                if(session?.checkPermission()==false) { preview=null;message="Autorisation retirée ; aperçu effacé." }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer);session?.discardPreview();job?.cancel();releasePrivacy() }
    }
    Page(if(archivesOnly)"Anciennes archives" else "Samsung Health", "Retrouve tes données sur ton téléphone") {
        Secondary("Retour") { job?.cancel();dismiss() }
        Text(message)
        if(busy) { LinearProgressIndicator(Modifier.fillMaxWidth());Secondary("Arrêter") { job?.cancel() } }
        if(!archivesOnly) {
        if(resolution!=null && activity!=null) Button(enabled=!busy,onClick={action { resolution?.resolve(activity);resolution=null }}) { Text("Ouvrir la résolution Samsung") }
        OutlinedButton(enabled=!busy,onClick={choose=!choose}) { Text("Catégorie : ${samsungLabels[kind.substringAfter(':')] ?: SamsungAggregateKind.entries.firstOrNull { it.name == kind.substringAfter(':') }?.let(::samsungAggregateLabel) ?: "Autres mesures"}") }
        if(choose && !busy) {
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                listOf("RECORD" to "Mesures","TOTAL" to "Totaux","CHANGES" to "Changements").forEach { (key,label) ->
                    TextButton(onClick={mode=key}) { Text(label) }
                }
            }
            val choices=if(mode=="TOTAL") SamsungAggregateKind.entries.map { "TOTAL:${it.name}" to samsungAggregateLabel(it) }
                else SamsungRecordType.entries.map { "$mode:${it.name}" to (samsungLabels[it.name] ?: it.name) }
            choices.forEach { (id,label) -> TextButton(onClick={kind=id;route=false;session=null;preview=null;choose=false}) { Text(label) } }
            TextButton(onClick={kind="PROFILE";route=false;session=null;preview=null;choose=false}) { Text("Profil Samsung") }
        }
        OutlinedTextField(from,{from=it;session=null;preview=null},enabled=!busy,label={Text("Du (AAAA-MM-JJ)")})
        OutlinedTextField(until,{until=it;session=null;preview=null},enabled=!busy,label={Text("Jusqu’au (exclu, AAAA-MM-JJ)")})
        Text("Choisis une période de 1 à 28 jours.",style=MaterialTheme.typography.bodySmall)
        if(kind.endsWith(":EXERCISE")) Row {
            Checkbox(route,{route=it;session=null;preview=null},enabled=!busy,modifier=Modifier.testTag("samsung-gps-consent"))
            Text("Inclure la localisation GPS (autorisation distincte)")
        }
        Button(enabled=!busy && activity!=null,onClick={action {
            val selected=plan();val requested=selected.permissions()
            val granted=store.value.requestPermissions(requested,requireNotNull(activity))
            currentCoroutineContext().ensureActive()
            if(!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                message="Reviens sur cet écran pour vérifier les autorisations avant de lire."
                return@action
            }
            if(selected!=plan()) {
                message="La sélection a changé. Vérifie la famille et la période avant de lire."
                return@action
            }
            message=if(granted.containsAll(requested))"Lecture autorisée pour cette sélection." else "Autorisation partielle ou refusée. Aucune lecture effectuée."
        }}) { Text("Autoriser cette famille") }
        Button(enabled=!busy && preview==null && session?.cursor?.complete!=true,onClick={action {
            val current=session ?: SamsungReadSession(plan(),transport.value,archive).also { session=it }
            preview=current.preview()
            message="${preview!!.upserts.size} enregistrement(s), ${preview!!.deletions.size} suppression(s) lus. ${if(preview!!.after.complete)"Fin de la requête." else "D’autres pages restent à lire."} Rien n’est encore conservé pour cette page."
        }}) { Text(if(session==null)"Lire une page" else "Lire la page suivante") }
        if(session?.cursor?.complete==true) TextButton(enabled=!busy,onClick={session=null;preview=null;detail=null}) { Text("Nouvelle lecture") }
        preview?.let { page ->
            SamsungRecordList(page.upserts) { detail=it }
            if(page.deletions.isNotEmpty()) Text("Suppressions source : conservées comme événements d’audit, sans effacer tes autres archives.")
            Button(enabled=!busy,onClick={action {
                val receipt=requireNotNull(session).confirm();preview=null;refreshArchives()
                message="${receipt.records} enregistrement(s) source conservés chiffrés dans ${receipt.pages} page(s). ${if(receipt.cursor.complete)"Requête terminée." else "La lecture peut reprendre."}"
            }}) { Text("Confirmer et conserver cette page") }
            TextButton(enabled=!busy,onClick={session?.discardPreview();preview=null;detail=null;message="Page écartée ; aucune écriture."}) { Text("Écarter l’aperçu") }
        }
        }
        Text("Archives confirmées (${receipts.size})",style=MaterialTheme.typography.titleMedium)
        receipts.forEach { receipt ->
            val saved=SamsungReadPlan.decode(receipt.context)
            Text("${samsungLabels[saved.kind.substringAfter(':')] ?: SamsungAggregateKind.entries.firstOrNull { it.name == saved.kind.substringAfter(':') }?.let(::samsungAggregateLabel) ?: "Autres mesures"} · ${saved.from} → ${saved.until} · ${receipt.records} éléments / ${receipt.pages} page(s)")
            TextButton(enabled=!busy,onClick={action {
                val first=withContext(Dispatchers.IO) { requireNotNull(archive.page(receipt.id,0)) }
                archivePageIndex=0;archivedPage=first;openedArchive=receipt;openedArchiveId=receipt.id;archivedRecordIndex=-1
            }}) { Text("Voir les ${receipt.records} éléments") }
            if(!archivesOnly && !receipt.cursor.complete) TextButton(enabled=!busy,onClick={action {
                kind=saved.kind;from=saved.from;until=saved.until;route=saved.route
                session=SamsungReadSession(saved,transport.value,archive,receipt.id,receipt);preview=null
                message="Archive prête à reprendre la page suivante."
            }}) { Text("Reprendre la lecture") }
            TextButton(enabled=!busy,onClick={deleting=receipt.id}) { Text("Effacer cette archive") }
        }
        Disclosure("Comment c’est calculé", "samsung-legacy-calculation") {
            Text(if(archivesOnly)"Ces archives sont consultées sur ce téléphone, sans nouvelle lecture Samsung Health ni envoi à l’Assistant. Leurs données et sources restent conservées."
                else "Cette lecture n’envoie rien à l’Assistant. Les pages restent en mémoire jusqu’à ta confirmation ; les mesures détaillées et leurs sources restent conservées.")
            Text("Ces archives sont chiffrées sur cet appareil et exclues des sauvegardes générales. Elles ne créent pas de séance dans le journal et ne fusionnent pas avec Health Connect. Une date ancienne peut être choisie ; Samsung Health décide de l’historique accessible.")
        }
    }
    openedArchive?.let { receipt ->
        if(detail==null) FormDialog("Archive · ${receipt.records} éléments",{openedArchive=null;openedArchiveId=null;archivedPage=null;archivedRecordIndex=-1}) {
            Text("Page source ${archivePageIndex+1} / ${receipt.pages}. Consultation locale de l’archive chiffrée ; aucune nouvelle lecture Samsung.")
            archivedPage?.let { batch ->
                SamsungRecordList(batch.upserts) { archivedRecordIndex=batch.upserts.indexOf(it);detail=it }
                if(batch.deletions.isNotEmpty()) Text("${batch.deletions.size} suppression(s) source dans cette page (événements d’audit).")
            }
            suspend fun load(index: Int) {
                val selected=withContext(Dispatchers.IO) { requireNotNull(archive.page(receipt.id,index)) }
                archivePageIndex=index;archivedPage=selected;archivedRecordIndex=-1
            }
            if(archivePageIndex>0) TextButton(enabled=!busy,onClick={action { load(archivePageIndex-1) }}) { Text("Page source précédente") }
            if(archivePageIndex+1<receipt.pages) TextButton(enabled=!busy,onClick={action { load(archivePageIndex+1) }}) { Text("Page source suivante") }
        }
    }
    detail?.let { record ->
        val records=(if(openedArchive!=null) archivedPage else preview)?.upserts.orEmpty()
        val index=records.indexOf(record)
        SamsungRecordDetail(record, position=if(index>=0)"Élément ${index+1} / ${records.size}" else null,
            previous=if(index>0) ({ detail=records[index-1];if(openedArchiveId!=null)archivedRecordIndex=index-1 }) else null,
            next=if(index>=0 && index+1<records.size) ({ detail=records[index+1];if(openedArchiveId!=null)archivedRecordIndex=index+1 }) else null) { detail=null;archivedRecordIndex=-1 }
    }
    deleting?.let { id -> AlertDialog(onDismissRequest={deleting=null},title={Text("Effacer cette archive Samsung ?")},
        text={Text("Ses pages locales seront supprimées. Les données dans Samsung Health et le journal Programme Sport restent inchangés.")},
        confirmButton={TextButton(onClick={deleting=null;action {
            withContext(Dispatchers.IO){archive.delete(id,true)}
            if(session?.id==id){session=null;preview=null;detail=null};refreshArchives();message="Archive effacée ; absence vérifiée."
        }}){Text("Effacer")}},dismissButton={TextButton(onClick={deleting=null}){Text("Annuler")}}) }
}
