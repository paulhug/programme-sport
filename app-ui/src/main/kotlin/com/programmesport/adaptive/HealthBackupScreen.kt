package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.programmesport.healtharchive.*
import kotlinx.coroutines.*

/** Accessible independently of provider availability or permissions on a replacement phone. */
@Composable internal fun HealthBackupScreen(dataOverride:HealthDataStore?=null,back:()->Unit) {
    val context=LocalContext.current;val activity=context.healthActivity()
    var data by remember { mutableStateOf<HealthDataStore?>(null) }
    var issue by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    DisposableEffect(activity) { val release=HealthWindowPrivacy.acquire(activity?.window);onDispose { release() } }
    LaunchedEffect(attempt) {
        issue=null
        try { data=withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) } }
        catch(c:CancellationException) { throw c }
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;issue="Stockage santé indisponible. Aucune donnée ou clé réinitialisée." }
    }
    Page("Sauvegarde des données santé","Retrouver ses sources et décisions sur un autre appareil") {
        Secondary("Retour",back)
        Text("Le journal sportif et les sources santé utilisent deux sauvegardes complémentaires. Conservez les deux fichiers avant de changer de téléphone.")
        issue?.let { Text(it);TextButton(onClick={attempt++}) { Text("Réessayer l’ouverture locale") } }
        if(data==null && issue==null)LinearProgressIndicator()
        data?.let { HealthBackupPanel(it) }
    }
}
