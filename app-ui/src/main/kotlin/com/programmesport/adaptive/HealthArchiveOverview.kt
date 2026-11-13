package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

internal data class HealthArchiveChannel(val source:HealthImportSource,val attempts:List<HealthImportRun>,val pending:List<PendingHealthImport>)

/** Presentation only: the immutable source timestamp remains available in diagnostics. */
internal fun importDisplayDate(value:String?,zone:ZoneId=ZoneId.systemDefault()):String {
    if(value==null)return "Date non renseignée"
    return runCatching {Instant.parse(value).atZone(zone).format(DateTimeFormatter.ofPattern("d MMMM yyyy · HH:mm",Locale.FRENCH))}
        .getOrElse {runCatching {LocalDate.parse(value).format(DateTimeFormatter.ofPattern("d MMMM yyyy",Locale.FRENCH))}.getOrDefault("Date non interprétée")}
}
internal fun importDisplayZone(request:JsonObject):ZoneId = runCatching {
    ZoneId.of((request["zone"] as? JsonPrimitive)?.contentOrNull)
}.getOrDefault(ZoneId.systemDefault())

/** Shared cards use the existing design system. Loading this overview reads local metadata;
 * it neither requests permission nor initializes a provider SDK or starts an import. */
/** Les bilans locaux des deux canaux, relus à chaque reprise de l'écran ; [retry] relit sur demande. */
internal class HealthArchiveChannels(val channels:List<HealthArchiveChannel>?,val error:Boolean,val retry:()->Unit)

/** Lecture des seules métadonnées locales (jalons et imports en attente), fenêtre protégée tant qu'elle est montrée.
 * Ni permission demandée, ni SDK initialisé, ni import lancé. */
@Composable internal fun rememberHealthArchiveChannels(dataOverride:HealthDataStore?=null):HealthArchiveChannels {
    val context=LocalContext.current
    val window=context.healthActivity()?.window
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var refresh by remember { mutableIntStateOf(0) }
    var channels by remember { mutableStateOf<List<HealthArchiveChannel>?>(null) }
    var error by remember { mutableStateOf(false) }
    DisposableEffect(window,lifecycle) {
        val release=HealthWindowPrivacy.acquire(window)
        val observer=LifecycleEventObserver { _,event->if(event==Lifecycle.Event.ON_RESUME)refresh++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer);release() }
    }
    LaunchedEffect(refresh,dataOverride) {
        error=false
        try { channels=withContext(Dispatchers.IO) {
            val data=dataOverride ?: HealthDataFiles.open(context)
            val milestones=data.importMilestones()
            listOf(HealthImportSource.SAMSUNG_DIRECT,HealthImportSource.HEALTH_CONNECT).map { source->
                HealthArchiveChannel(source,milestones[source].orEmpty(),data.pendingImports(source))
            }
        } } catch(c:CancellationException) { throw c }
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;error=true }
    }
    return HealthArchiveChannels(channels,error) { refresh++ }
}

/** Ce que la page « Données et sources » dit d'un canal : les mêmes cas que [HealthArchiveChannelCard]. */
internal fun HealthArchiveChannel.sourcesFacts():com.programmesport.experience.health.ArchiveChannelFacts {
    fun instant(v:String?)=v?.let { runCatching { Instant.parse(it) }.getOrNull() }
    fun HealthImportRun.attempt()=com.programmesport.experience.health.ArchiveAttempt(instant(startedAt),instant(finishedAt),status,partial,records)
    val latest=attempts.firstOrNull()
    val confirmed=attempts.firstOrNull { it.status==HealthImportStatus.CONFIRMED }
    val first=pending.firstOrNull()
    val kind=when {
        first==null->null
        first.problem!=null->com.programmesport.experience.health.ArchivePending.PROBLEM
        first.run?.partial==true->com.programmesport.experience.health.ArchivePending.PARTIAL
        first.run?.status==HealthImportStatus.REVIEW->com.programmesport.experience.health.ArchivePending.REVIEW
        else->com.programmesport.experience.health.ArchivePending.INTERRUPTED
    }
    return com.programmesport.experience.health.ArchiveChannelFacts(latest?.attempt(),
        if(confirmed===latest)latest?.attempt() else confirmed?.attempt(),kind,pending.size)
}

@Composable internal fun HealthArchiveOverview(openSamsung:(()->Unit)?,openHc:(()->Unit)?,dataOverride:HealthDataStore?=null) {
    val read=rememberHealthArchiveChannels(dataOverride)
    val channels=read.channels
    val error=read.error
    SignatureSurface(SignatureTone.AURORA) {
        Text("Archives santé",style=MaterialTheme.typography.labelLarge)
        Text("Tes sources, en clair.",style=MaterialTheme.typography.headlineLarge)
        Text("Retrouve la dernière lecture, les données confirmées et les imports à examiner.",style=MaterialTheme.typography.bodyLarge)
    }
    // Keep navigation at the same composition slot and position during metadata IO.
    // A slow/failed overview must never block the historical reader or lose a tap
    // when the loading placeholder is replaced by the durable channel summaries.
    openSamsung?.let { WideButton("Samsung Health",onClick=it) }
    openHc?.let { WideButton("Health Connect",onClick=it) }
    if(error) {
        HealthSourceState("État local indisponible","Réessaie pour voir le bilan de tes données.",failure=true)
        TextButton(onClick=read.retry) { Text("Relire l’état local") }
    } else if(channels==null) {
        HealthSourceState("Lecture des derniers bilans locaux…",busy=true)
    }
    else channels.forEach { channel->
        HealthArchiveChannelCard(channel)
    }

    var version by rememberSaveable {mutableStateOf(false)}
    TextButton({version=!version}) {Text(if(version)"Masquer les informations de version" else "Informations de cette version")}
    if(version)Text("Programme Sport",style=MaterialTheme.typography.bodySmall)
    Disclosure("Comment c’est calculé", "health-archive-calculation") {
        HealthArchiveCalculation()
    }
}

@Composable internal fun HealthArchiveChannelCard(channel:HealthArchiveChannel) {
    val samsung=channel.source==HealthImportSource.SAMSUNG_DIRECT
    val title=if(samsung)"Samsung Health" else "Health Connect"
    val latest=channel.attempts.firstOrNull()
    val confirmed=channel.attempts.firstOrNull { it.status==HealthImportStatus.CONFIRMED }
    val pending=channel.pending.firstOrNull()
    val zone=ZoneId.systemDefault()
    var diagnostic by rememberSaveable(channel.source.name) {mutableStateOf(false)}
    SignatureSurface(SignatureTone.CALM) {
        Text(title,style=MaterialTheme.typography.titleLarge)
        Text(when {
            pending?.problem!=null->"Import en attente à examiner"
            pending?.run?.partial==true->"Import partiel · action nécessaire"
            pending?.run?.status==HealthImportStatus.REVIEW->"Lecture terminée · confirmation attendue"
            pending!=null->"Lecture en cours ou interrompue · ouvrir pour reprendre"
            confirmed!=null->if(confirmed.partial)"Données confirmées · couverture partielle" else "Données confirmées pour le périmètre lu"
            else->"Aucune importation confirmée dans cette archive"
        },Modifier.testTag("health-archive-state-${channel.source.name}"),style=MaterialTheme.typography.titleMedium)
        latest?.let { run->
            Text("Dernier essai : ${importDisplayDate(run.startedAt,zone)}",style=MaterialTheme.typography.bodyMedium)
            val request=(run.request["hcChoice"] as? JsonObject) ?: run.request
            val from=(request["from"] as? JsonPrimitive)?.contentOrNull
            val until=(request["until"] as? JsonPrimitive)?.contentOrNull
            val requestedZone=importDisplayZone(request)
            if(from!=null && until!=null)Text("Période demandée : ${importDisplayDate(from,requestedZone)} → ${importDisplayDate(until,requestedZone)}",style=MaterialTheme.typography.bodySmall)
            Text("${run.records} enregistrements lus",style=MaterialTheme.typography.headlineSmall)
            if(run.status==HealthImportStatus.CANCELLED)Text("Dernier essai annulé.")
            if(run.partial)Text("Import partiel : certaines étapes ont échoué.")
        }
        confirmed?.let { run->
            Text("Dernière lecture confirmée : ${importDisplayDate(run.finishedAt ?: run.startedAt,zone)}${if(run.partial)" · partielle" else ""}",style=MaterialTheme.typography.bodyMedium)
            if(run.finishedAt!=null && run.finishedAt!=run.startedAt) Text("Cette lecture a commencé : ${importDisplayDate(run.startedAt,zone)}.",style=MaterialTheme.typography.bodySmall)
            run.report?.let { Text("${it.newRecords} nouveaux · ${it.alreadyKnown} déjà connus dans ce canal · ${it.updates} révisions · ${it.conflicts} conflits · ${it.deletions} suppressions source.",style=MaterialTheme.typography.bodySmall) }
        }
        if(channel.pending.size>1)Text("${channel.pending.size} imports en attente pour ce canal.")
        if(pending!=null)Text("Ouvre $title avec le bouton en haut pour examiner ou reprendre cet import.",style=MaterialTheme.typography.bodySmall)
        if(latest!=null)TextButton({diagnostic=!diagnostic}) {Text(if(diagnostic)"Masquer le détail $title" else "Détail des lectures · $title")}
        if(diagnostic)latest?.let {run->
            Text("Dernier essai : ${run.startedAt}",style=MaterialTheme.typography.bodySmall)
            val request=(run.request["hcChoice"] as? JsonObject) ?: run.request
            val from=(request["from"] as? JsonPrimitive)?.contentOrNull
            val until=(request["until"] as? JsonPrimitive)?.contentOrNull
            if(from!=null && until!=null)Text("Période demandée : $from → $until (fin exclue) · ${(request["zone"] as? JsonPrimitive)?.contentOrNull ?: "fuseau non renseigné"}",style=MaterialTheme.typography.bodySmall)
            Text("${run.pages} pages conservées · ${run.records} enregistrements lus",style=MaterialTheme.typography.bodySmall)
            run.diagnostic?.fault?.let {Text("La lecture s’est arrêtée pendant cette étape.",style=MaterialTheme.typography.bodySmall)}
            confirmed?.let {Text("Fin de la lecture confirmée : ${it.finishedAt ?: it.startedAt}",style=MaterialTheme.typography.bodySmall)}
        }
    }
}

@Composable internal fun HealthArchiveCalculation() {
    Text("Les autorisations et les données importées restent distinctes. Chaque source vérifie les catégories et les périodes autorisées ; les fiches réunissent ensuite leurs observations confirmées.")
    Text("Une période demandée ne prouve pas une présence continue des données. La date de fin est exclue. La dernière lecture confirmée date la fin des pages lues, pas ton geste de confirmation. Les données déjà confirmées restent conservées après une annulation.")
}
