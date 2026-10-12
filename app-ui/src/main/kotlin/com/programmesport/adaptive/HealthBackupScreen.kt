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
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;issue="Stockage santé indisponible. Aucune donnée ou clé réinitialisée." }
    }
    Page("Sauvegarde des données santé","Retrouver ses sources et décisions sur un autre appareil") {
        Secondary("Retour",back)
        SignatureSurface(SignatureTone.CALM) {
            Overline("CHANGER D’APPAREIL, GARDER SON HISTOIRE")
            Text("Vos sources et vos décisions", style = MaterialTheme.typography.headlineSmall)
            Text("Créez un fichier chiffré, puis vérifiez ses ajouts avant de restaurer. La restauration conserve les données déjà présentes.")
        }
        SectionHeader("Deux sauvegardes complémentaires")
        Text("Le journal sportif conserve vos séances, programmes et objectifs. La sauvegarde santé conserve vos sources et vos corrections. Conservez les deux fichiers avant de changer de téléphone.")
        issue?.let { HealthSourceState("L’archive ne peut pas être ouverte", it, failure=true, retry={attempt++}) }
        if(data==null && issue==null)LinearProgressIndicator(Modifier.fillMaxWidth())
        data?.let { HealthBackupPanel(it) }
    }
}
