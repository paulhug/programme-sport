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
    var preview by vm.activityImportPreview
    var selected by vm.activityImportSelected
    val reading by vm.activityImportReading
    val error by vm.activityImportError
    var importFailure by vm.activityImportFailure
    val busy by vm.busy.collectAsState()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri!=null) vm.readActivityFile(uri)
    }
    Page("Importer des activités", "Retrouve tes activités dans ton journal") {
        Secondary("Retour",dismiss)
        SignatureSurface(SignatureTone.AURORA, Modifier.testTag("activity-file-import-summary-v2")) {
            Icon(SportIcons.Archive,null,Modifier.size(32.dp),MaterialTheme.colorScheme.primary)
            Overline("Ton historique rejoint ton journal")
            Text("Tes activités, au même endroit",style=MaterialTheme.typography.headlineMedium)
            Text("Choisis un export TCX. Tu reliras les activités et décideras de ce qui entre dans ton journal.",style=MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.75f)) {
                    Text("TCX",Modifier.padding(horizontal=12.dp,vertical=8.dp),style=MaterialTheme.typography.labelMedium)
                }
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.75f)) {
                    Text("16 Mo maximum",Modifier.padding(horizontal=12.dp,vertical=8.dp),style=MaterialTheme.typography.labelMedium)
                }
            }
            if(!reading) WideButton("Choisir un fichier TCX",enabled=!busy) {picker.launch(arrayOf("application/xml","text/xml","application/octet-stream","*/*"))}
            if(reading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Ouverture du fichier…",style=MaterialTheme.typography.bodyMedium)
                Secondary("Annuler la lecture", vm::cancelActivityFileRead)
            }
        }
        error?.let {message ->
            Surface(shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.errorContainer) {
                Text(message,Modifier.padding(18.dp),color=MaterialTheme.colorScheme.onErrorContainer,style=MaterialTheme.typography.bodyMedium)
            }
        }
        Disclosure("Comment c’est calculé", "activity-file-calculation") {
            Text("Exporte une activité au format TCX depuis sa source, puis choisis le fichier. Aucune connexion au compte source n’est simulée.")
            Text("Seuls la date, le sport, la distance et la durée des tours sont lus. Les coordonnées GPS ne sont pas importées et aucun effort n’est déduit.")
            Text("Une activité déjà reconnue est enrichie sans remplacer ses valeurs. Les doublons ambigus demandent ton choix ; un fichier déjà importé n’est pas compté à nouveau.")
        }
    }
    if(preview.isNotEmpty()) FormDialog("Relire l’import", {preview=emptyList();selected=emptySet()}, actions={
        Text("${selected.size} activité(s) sélectionnée(s)",style=MaterialTheme.typography.labelLarge)
        importFailure?.let {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyMedium)}
        if(busy) {LinearProgressIndicator(Modifier.fillMaxWidth());Text("Opération en cours…",style=MaterialTheme.typography.bodySmall)}
        if(selected.isNotEmpty()) WideButton("Confirmer l’import",enabled=!busy) {
            val reviewed=preview
            val chosen=reviewed.filter {it.id in selected}
            importFailure=null
            vm.run(onError={ if(preview === reviewed) importFailure=it }) {
                val count=vm.repo.importActivityFile(chosen)
                // A late provider result or a new review must not be cleared by this older commit.
                if(preview === reviewed) {preview=emptyList();selected=emptySet()}
                vm.message.value="$count activité(s) ajoutée(s) à ton journal."
            }
        }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Text("${preview.size} activité${if(preview.size>1) "s" else ""} lue${if(preview.size>1) "s" else ""}",style=MaterialTheme.typography.headlineSmall)
            Text("Vérifie les dates et les valeurs avant de confirmer.",style=MaterialTheme.typography.bodyMedium)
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
                    Empty("TCX")
                    Text("Fichier ouvert le ${date(raw.receivedAt)}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Disclosure("Comment c’est calculé", "activity-file-review-calculation") {
            Text("Les dates d’activité sont affichées dans le fuseau de ton téléphone. La date d’ouverture indique quand le fichier a été lu.")
            Text("Les champs absents restent inconnus et aucun effort n’est déduit. Tes données existantes sont conservées.")
        }
    }
}
