package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
    var importFailure by remember {mutableStateOf<String?>(null)}
    val busy by vm.busy.collectAsState()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null) scope.launch {
            reading=true;error=null;importFailure=null
            preview=emptyList();selected=emptySet()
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
    Page("Importer des activités", "Fichiers TCX, dont les exports Strava · analyse locale, enregistrement après confirmation") {
        Secondary("Retour",dismiss)
        SignatureSurface(SignatureTone.AURORA, Modifier.testTag("activity-file-import-summary-v2")) {
            Icon(SportIcons.Archive,null,Modifier.size(32.dp),MaterialTheme.colorScheme.primary)
            Overline("Votre historique rejoint votre journal")
            Text("Lire. Vérifier. Confirmer.",style=MaterialTheme.typography.headlineMedium)
            Text("Choisissez un export TCX. Vous relirez les activités et déciderez de ce qui entre dans votre journal.",style=MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.75f)) {
                    Text("Lecture locale",Modifier.padding(horizontal=12.dp,vertical=8.dp),style=MaterialTheme.typography.labelMedium)
                }
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.75f)) {
                    Text("16 Mo maximum",Modifier.padding(horizontal=12.dp,vertical=8.dp),style=MaterialTheme.typography.labelMedium)
                }
            }
            if(!reading) WideButton("Choisir un fichier TCX") {picker.launch(arrayOf("application/xml","text/xml","application/octet-stream","*/*"))}
            if(reading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Lecture et analyse du fichier…",style=MaterialTheme.typography.bodyMedium)
            }
        }
        error?.let {message ->
            Surface(shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.errorContainer) {
                Text(message,Modifier.padding(18.dp),color=MaterialTheme.colorScheme.onErrorContainer,style=MaterialTheme.typography.bodyMedium)
            }
        }
        Panel("Ce que vous pourrez retrouver") {
            Text("Date, sport, distance et durée des tours",style=MaterialTheme.typography.titleLarge)
            Empty("Exportez une activité au format TCX depuis sa source, puis choisissez le fichier. Aucune connexion OAuth n’est simulée. Seuls date, sport, distance et durée des tours sont lus ; les coordonnées GPS ne sont pas importées.")
        }
        Panel("Un historique conservé") {
            Empty("Une activité déjà reconnue est enrichie sans remplacer ses valeurs. Les doublons ambigus demandent un arbitrage ; les fichiers déjà importés ne sont pas comptés à nouveau.")
        }
    }
    if(preview.isNotEmpty()) FormDialog("Relire l’import", {preview=emptyList();selected=emptySet()}, actions={
        Text("${selected.size} activité(s) sélectionnée(s)",style=MaterialTheme.typography.labelLarge)
        importFailure?.let {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyMedium)}
        if(busy) {LinearProgressIndicator(Modifier.fillMaxWidth());Text("Opération en cours…",style=MaterialTheme.typography.bodySmall)}
        if(selected.isNotEmpty()) WideButton("Confirmer l’import",enabled=!busy) {
            val chosen=preview.filter {it.id in selected}
            importFailure=null
            vm.run(onError={importFailure=it}) {
                val count=vm.repo.importActivityFile(chosen)
                preview=emptyList();selected=emptySet()
                vm.message.value="$count activité(s) importée(s) ; les données existantes sont conservées."
            }
        }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Text("${preview.size} activité${if(preview.size>1) "s" else ""} lue${if(preview.size>1) "s" else ""}",style=MaterialTheme.typography.headlineSmall)
            Text("Vérifiez les dates et les valeurs. Les champs absents restent inconnus ; aucun effort n’est déduit.",style=MaterialTheme.typography.bodyMedium)
        }
        preview.forEach {raw ->
            Surface(shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Checkbox(raw.id in selected,{checked ->selected=if(checked)selected+raw.id else selected-raw.id},enabled=!busy)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text(assistantSportLabel(raw.activity.sport),style=MaterialTheme.typography.titleLarge)
                            Text(date(raw.activity.at),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                            Text("Inclure cette activité",style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
                    Text("${raw.activity.distanceM?.let {number(it/1000)+" km"} ?: "Distance inconnue"} · ${raw.activity.duration?.let {HumanDuration.seconds(it.toLong())} ?: "Durée inconnue"}",style=MaterialTheme.typography.bodyLarge)
                    Empty("Source : fichier TCX · UTC · effort non déduit")
                    Text("Date affichée dans le fuseau du téléphone. Lecture : ${date(raw.receivedAt)}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
