package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.programmesport.*
import kotlinx.coroutines.*

@Composable
fun ActivityFileImportScreen(vm: AppModel, dismiss:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var preview by remember {mutableStateOf<List<RawActivityObservation>>(emptyList())}
    var selected by remember {mutableStateOf<Set<String>>(emptySet())}
    var reading by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf<String?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null) scope.launch {
            reading=true;error=null
            try {
                val bytes=withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openInputStream(uri)).use {it.readNBytes(TcxActivityImport.MAX_BYTES+1)}
                }
                preview=withContext(Dispatchers.Default) {TcxActivityImport.parse(bytes,System.currentTimeMillis())}
                selected=preview.map {it.id}.toSet()
            } catch(e:CancellationException) {throw e}
            catch(_:Exception) {error="Fichier non importé : vérifiez le format TCX, ses dates et sa taille (16 Mo maximum)."}
            finally {reading=false}
        }
    }
    Page("Importer des activités", "Fichiers TCX, dont les exports Strava · lecture locale après confirmation") {
        Secondary("Retour",dismiss)
        Empty("Exportez une activité au format TCX depuis sa source, puis choisissez le fichier. Aucune connexion OAuth n’est simulée. Seuls date, sport, distance et durée des tours sont lus ; les coordonnées GPS ne sont pas importées.")
        if(!reading) WideButton("Choisir un fichier TCX") {picker.launch(arrayOf("application/xml","text/xml","application/octet-stream","*/*"))}
        if(reading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
        Empty("Une activité déjà reconnue est enrichie sans remplacer ses valeurs. Les doublons ambigus demandent un arbitrage ; les fichiers déjà importés ne sont pas comptés à nouveau.")
    }
    if(preview.isNotEmpty()) FormDialog("Relire l’import", {preview=emptyList()}, actions={
        Text("${selected.size} activité(s) sélectionnée(s)")
        if(selected.isNotEmpty()) WideButton("Confirmer l’import") {
            val chosen=preview.filter {it.id in selected}
            vm.run {
                val count=vm.repo.importActivityFile(chosen)
                preview=emptyList();selected=emptySet()
                vm.message.value="$count activité(s) importée(s) ; les données existantes sont conservées."
            }
        }
    }) {
        preview.forEach {raw ->
            Panel("${raw.activity.sport} · ${date(raw.activity.at)}") {
                Row {
                    Checkbox(raw.id in selected,{checked -> selected=if(checked) selected+raw.id else selected-raw.id})
                    Text("Inclure cette activité")
                }
                Empty("${raw.activity.distanceM?.let {number(it/1000)+" km"} ?: "Distance inconnue"} · ${raw.activity.duration?.let {number(it/60.0)+" min"} ?: "Durée inconnue"}")
                Empty("Source : fichier TCX · UTC · effort non déduit")
            }
        }
    }
}
