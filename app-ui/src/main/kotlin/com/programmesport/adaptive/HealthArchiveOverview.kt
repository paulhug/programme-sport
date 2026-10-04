package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

internal data class HealthArchiveChannel(val source:HealthImportSource,val attempts:List<HealthImportRun>,val pending:List<PendingHealthImport>)

/** Shared cards use the existing design system. Loading this overview reads local metadata;
 * it neither requests permission nor initializes a provider SDK or starts an import. */
@Composable internal fun HealthArchiveOverview(openSamsung:(()->Unit)?,openHc:(()->Unit)?,dataOverride:HealthDataStore?=null) {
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
    Text("Archives santé",style=MaterialTheme.typography.titleLarge)
    Text(RecipeIdentity.label,style=MaterialTheme.typography.bodySmall)
    if(error) {
        Text("État local indisponible ; aucune absence de données déduite. Les sources n’ont pas été relues.")
        TextButton(onClick={refresh++}) { Text("Relire l’état local") }
        openSamsung?.let { WideButton("Samsung Health direct",onClick=it) }
        openHc?.let { WideButton("Health Connect · archive multi-sources",onClick=it) }
    } else if(channels==null) {
        LinearProgressIndicator(Modifier.fillMaxWidth());Text("Lecture des derniers bilans locaux…")
        openSamsung?.let { WideButton("Samsung Health direct",onClick=it) }
        openHc?.let { WideButton("Health Connect · archive multi-sources",onClick=it) }
    }
    else channels!!.forEach { channel->
        HealthArchiveChannelCard(channel,if(channel.source==HealthImportSource.SAMSUNG_DIRECT)openSamsung else openHc)
    }
    Text("Une permission accordée ne prouve pas un import. Les autorisations actuelles, familles et fenêtres sont vérifiées dans chaque source. Les fiches réunissent ensuite les observations confirmées des deux canaux.",style=MaterialTheme.typography.bodySmall)
}

@Composable internal fun HealthArchiveChannelCard(channel:HealthArchiveChannel,open:(()->Unit)?) {
    val samsung=channel.source==HealthImportSource.SAMSUNG_DIRECT
    val title=if(samsung)"Samsung direct" else "Health Connect"
    val latest=channel.attempts.firstOrNull()
    val confirmed=channel.attempts.firstOrNull { it.status==HealthImportStatus.CONFIRMED }
    val pending=channel.pending.firstOrNull()
    val zone=ZoneId.systemDefault()
    Panel(title) {
        Text(when {
            pending?.problem!=null->"Import en attente à examiner"
            pending?.run?.partial==true->"Import partiel · action nécessaire"
            pending?.run?.status==HealthImportStatus.REVIEW->"Lecture terminée · confirmation attendue"
            pending!=null->"Lecture en cours ou interrompue · ouvrir pour reprendre"
            confirmed!=null->if(confirmed.partial)"Données confirmées · couverture partielle" else "Données confirmées pour le périmètre lu"
            else->"Aucune importation confirmée dans cette archive"
        },Modifier.testTag("health-archive-state-${channel.source.name}"),style=MaterialTheme.typography.titleMedium)
        latest?.let { run->
            Text("Dernier essai : ${TrustedHealthDisplay.localTime(run.startedAt,zone)}",style=MaterialTheme.typography.bodySmall)
            val request=(run.request["hcChoice"] as? JsonObject) ?: run.request
            val from=(request["from"] as? JsonPrimitive)?.contentOrNull
            val until=(request["until"] as? JsonPrimitive)?.contentOrNull
            if(from!=null && until!=null)Text("Période demandée : $from → $until (fin exclue). Elle ne garantit pas une couverture continue.",style=MaterialTheme.typography.bodySmall)
            Text("${run.pages} pages conservées · ${run.records} enregistrements lus")
            if(run.status==HealthImportStatus.CANCELLED)Text("Dernier essai annulé ; les données confirmées antérieures restent conservées.")
            if(run.partial)Text("Certaines tâches ont échoué : cet essai ne constitue pas un import complet.")
            run.diagnostic?.fault?.let { Text("Diagnostic : ${it.code.name} · ${it.stage.name}",style=MaterialTheme.typography.bodySmall) }
        }
        confirmed?.let { run->
            Text("Dernière lecture confirmée : ${TrustedHealthDisplay.localTime(run.finishedAt ?: run.startedAt,zone)}${if(run.partial)" · partielle" else ""}",style=MaterialTheme.typography.bodySmall)
            run.report?.let { Text("${it.newRecords} nouveaux · ${it.alreadyKnown} déjà connus dans ce canal · ${it.updates} révisions · ${it.conflicts} conflits · ${it.deletions} suppressions source.",style=MaterialTheme.typography.bodySmall) }
        }
        if(channel.pending.size>1)Text("${channel.pending.size} imports en attente pour ce canal.")
        if(open!=null)OutlinedButton(onClick=open,modifier=Modifier.fillMaxWidth()) {
            Text(if(pending!=null)"Examiner / reprendre · $title" else if(samsung)"Samsung Health direct" else "Health Connect · archive multi-sources")
        }
    }
}
