package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;issue="Tes données Santé sont indisponibles. Réessaie." }
    }
    Page("Sauvegarde des données santé","Retrouve tes données sur un autre appareil") {
        Secondary("Retour",back)
        SignatureSurface(SignatureTone.CALM) {
            Overline("CHANGER D’APPAREIL, GARDER SON HISTOIRE")
            Text("Tes données et tes corrections", style = MaterialTheme.typography.headlineSmall)
            Text("Crée une sauvegarde, puis vérifie son contenu avant de restaurer.")
        }
        SectionHeader("Deux sauvegardes complémentaires")
        Text("Garde une sauvegarde du journal sportif et une sauvegarde Santé.")
        issue?.let { HealthSourceState("L’archive ne peut pas être ouverte", it, failure=true, retry={attempt++}) }
        if(data==null && issue==null)LinearProgressIndicator(Modifier.fillMaxWidth())
        data?.let { HealthBackupPanel(it) }
    }
}
