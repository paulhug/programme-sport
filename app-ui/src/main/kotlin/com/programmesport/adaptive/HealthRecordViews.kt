package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.*
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.serialization.json.*
import kotlinx.coroutines.*

/** Small pages keep long archives/series navigable without composing every sample. */
@Composable
internal fun SamsungRecordList(records: List<RawHealthRecord>, onOpen: (RawHealthRecord) -> Unit) {
    var page by rememberSaveable(records.firstOrNull()?.key,records.size) { mutableIntStateOf(0) }
    val zone = ZoneId.systemDefault()
    Text("${records.size} éléments sur cette page source · heure locale ${zone.id}")
    records.drop(page * 20).take(20).forEachIndexed { i, record ->
        Card(onClick = { onOpen(record) }, modifier = Modifier.fillMaxWidth().testTag("samsung-record-${page * 20 + i}"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${page * 20 + i + 1}. ${SamsungPresentation.title(record)}", style = MaterialTheme.typography.titleMedium)
                Text(TrustedHealthDisplay.localTime(record.time.start, zone), style = MaterialTheme.typography.bodySmall)
                val summary = SamsungPresentation.summary(record).take(3).joinToString(" · ") { it.second.text }
                if (summary.isNotEmpty()) Text(summary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    PageControls(page, (records.size + 19) / 20) { page = it }
}

@Composable
private fun PageControls(page: Int, count: Int, change: (Int) -> Unit) {
    if (count > 1) {
        Text("Page ${page + 1} / $count")
        // Stacked controls remain reachable on narrow phones with large fonts.
        if (page > 0) TextButton(onClick = { change(page - 1) }) { Text("Page précédente") }
        if (page + 1 < count) TextButton(onClick = { change(page + 1) }) { Text("Page suivante") }
    }
}

private data class FieldLocation(val key: String, val path: String, val value: JsonElement)

@Composable
internal fun SamsungRecordDetail(record: RawHealthRecord, position: String? = null,
    previous: (() -> Unit)? = null, next: (() -> Unit)? = null, revisions: (() -> Unit)? = null, dismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    var technical by rememberSaveable(record.key) { mutableStateOf(false) }
    var audit by remember(record) { mutableStateOf<DisplayEvidence?>(null) }
    var route by remember(record) { mutableStateOf<List<FieldLocation>>(emptyList()) }
    var page by remember(record, route, technical) { mutableIntStateOf(0) }
    var raw by remember(record,technical) { mutableStateOf<String?>(null) }
    var rawLoaded by remember(record,technical) { mutableStateOf(false) }
    LaunchedEffect(record,technical) {
        if(technical) {
            raw=withContext(Dispatchers.Default) {HealthTechnicalPreview.text(record)}
            rawLoaded=true
        }
    }
    FormDialog(if (technical) "Données techniques brutes" else SamsungPresentation.title(record), dismiss) {
        if (!technical && audit == null && route.isEmpty()) {
            position?.let { Text(it) }
            revisions?.let { TextButton(onClick=it) { Text("Historique des révisions source") } }
            previous?.let { TextButton(onClick = it) { Text("Donnée précédente") } }
            next?.let { TextButton(onClick = it) { Text("Donnée suivante") } }
        }
        if (technical) {
            TextButton(onClick = { technical = false }) { Text("Retour à la fiche lisible") }
            val json=raw
            if(!rawLoaded) {LinearProgressIndicator(Modifier.fillMaxWidth());Text("Préparation de la vue technique…")}
            else if(json==null)Text("Record trop volumineux pour la vue JSON complète. Revenez à la fiche lisible : ses champs et tableaux sont consultables par pages, sans modifier ni supprimer la source.",Modifier.testTag("health-technical-limit"))
            else {
                Text("Projection complète des champs SDK conservés, avec provenance. Aucune valeur n’est remplacée par sa présentation. Les blocs suivants couvrent tout le JSON, sans troncature.", style = MaterialTheme.typography.bodySmall)
                val size=4000
                val shownPage=page.coerceIn(0,((json.length-1)/size).coerceAtLeast(0))
                Text("Bloc ${shownPage+1} / ${(json.length+size-1)/size}")
                Text(json.substring(shownPage*size,minOf((shownPage+1)*size,json.length)),Modifier.testTag("samsung-raw-json"),style=MaterialTheme.typography.bodySmall)
                PageControls(shownPage,(json.length+size-1)/size) {page=it}
            }
        } else if (audit != null) {
            val e = requireNotNull(audit)
            TextButton(onClick = { audit = null }) { Text("Retour aux mesures") }
            Text("Vérification de la conversion", style = MaterialTheme.typography.titleMedium)
            Text("Champ source : ${e.path}")
            Text("Valeur et unité brutes : ${e.raw}")
            Text("Valeur normalisée : ${e.normalizedValue?.toPlainString() ?: "non interprétée"} ${e.normalizedUnit.orEmpty()}")
            Text("Affichage : ${e.text}")
            Text("Règle : ${e.rule}")
            Text("Source : ${e.source.provider} / ${e.source.type} / ${e.source.externalId}")
            Text("Horodatage source exact : ${e.timestamp}")
            Text("Décalage fourni au début du record : ${e.sourceOffsetSeconds?.let { ZoneOffset.ofTotalSeconds(it).id } ?: "non fourni"}")
            Text("Projection : ${e.mapperVersion} · ${e.provenance.sdkVersion}")
        } else {
            TextButton(onClick = { technical = true }) { Text("Données techniques brutes") }
            if (route.isEmpty()) {
                SignatureSurface(SignatureTone.CALM) {
                    Overline("Donnée originale")
                    Text("Source : ${SamsungPresentation.application(record)}", style = MaterialTheme.typography.titleMedium)
                    Text("Début : ${TrustedHealthDisplay.localTime(record.time.start, zone)}")
                    record.time.end?.let { Text("Fin : ${TrustedHealthDisplay.localTime(it, zone)}", style = MaterialTheme.typography.bodySmall) }
                }
                val timeAudit=remember(record) { HealthTimeAudit.inspect(record) }
                Text("Import local (audit) : ${TrustedHealthDisplay.localTime(timeAudit.importedAt,zone)}",style=MaterialTheme.typography.bodySmall)
                timeAudit.modifiedAt?.let { Text("Mise à jour chez le fournisseur (audit) : ${TrustedHealthDisplay.localTime(it,zone)}",style=MaterialTheme.typography.bodySmall) }
                Text("Les dates d’audit ne déterminent jamais la date de l’activité.",style=MaterialTheme.typography.bodySmall)
                if(timeAudit.issues.isNotEmpty())Text("Horodatages source à vérifier : ${timeAudit.issues.joinToString()}. Aucune date devinée.",color=MaterialTheme.colorScheme.error)
                var datesOpen by rememberSaveable(record.key) { mutableStateOf(false) }
                if(timeAudit.sessionIntervals.isNotEmpty())TextButton(onClick={datesOpen=!datesOpen}) { Text("Comparer les dates brutes des sessions (${timeAudit.sessionIntervals.size})") }
                if(datesOpen) {
                    Text("Enveloppe source UTC : ${timeAudit.sourceStart} → ${timeAudit.sourceEnd ?: "instant"}")
                    timeAudit.sessionIntervals.take(256).forEachIndexed { i,(a,b)->Text("Session ${i+1} UTC : $a → $b",style=MaterialTheme.typography.bodySmall) }
                    if(timeAudit.sessionIntervals.size>256)Text("Premières 256 sessions ; suite dans les champs paginés de la fiche.")
                }
                record.provenance.deviceId?.let { Text("Identifiant appareil fourni : $it", style = MaterialTheme.typography.bodySmall) }
                record.provenance.model?.let { Text("Modèle : $it") }
                record.provenance.manufacturer?.let { Text("Fabricant : $it") }
                SamsungPresentation.summary(record).forEach { (label, evidence) ->
                    Card(onClick = { audit = evidence }, modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("$label : ${evidence.text}", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { audit = evidence }) { Text("Vérifier · $label") }
                        }
                    }
                }
                Text("Heures converties dans le fuseau du téléphone. Valeurs absentes masquées ; elles ne valent pas zéro.", style = MaterialTheme.typography.bodySmall)
            } else {
                TextButton(onClick = { route = route.dropLast(1) }) { Text("Retour au niveau précédent") }
                Text(SamsungPresentation.label(route.last().key), style = MaterialTheme.typography.titleMedium)
            }
            val current = route.lastOrNull()?.value ?: record.fields
            val path = route.lastOrNull()?.path ?: "fields"
            val count=remember(current) {when(current) {
                is JsonObject->current.values.count(SamsungPresentation::visible)
                is JsonArray->current.count(SamsungPresentation::visible)
                else->0
            } }
            val fields=remember(current,path,page) {when(current) {
                is JsonObject->current.entries.asSequence().filter {SamsungPresentation.visible(it.value)}.drop(page*20).take(20).map {FieldLocation(it.key,"$path.${it.key}",it.value)}.toList()
                is JsonArray->current.asSequence().withIndex().filter {SamsungPresentation.visible(it.value)}.drop(page*20).take(20).map {FieldLocation("Élément ${it.index+1}","$path[${it.index}]",it.value)}.toList()
                else->emptyList()
            } }
            if(count==0)Text("Aucune valeur fournie dans cette section.")
            fields.forEach { field ->
                val value = field.value
                val label = if (current is JsonArray) field.key else SamsungPresentation.label(field.key)
                val quantity = value is JsonObject && (value.containsKey("unit") || value.containsKey("iso8601"))
                if (quantity) {
                    // A fine-series sample has its own instant, which must not become the record start.
                    val sourceTime = (listOf(current) + route.asReversed().map { it.value }).firstNotNullOfOrNull { parent ->
                        (parent as? JsonObject)?.let { ((it["timestamp"] ?: it["time"] ?: it["startTime"]) as? JsonPrimitive)?.contentOrNull }
                    } ?: record.time.start
                    val evidence = TrustedHealthDisplay.quantity(record, field.path, value as JsonObject, sourceTime)
                    if (evidence != null) {
                        Text("$label : ${evidence.text}")
                        if (field.key == "meanSpeed") TrustedHealthDisplay.pace(value)?.let { Text("Allure calculée : $it", style = MaterialTheme.typography.bodySmall) }
                        TextButton(onClick = { audit = evidence }) { Text("Vérifier · $label") }
                    }
                } else when (value) {
                    is JsonPrimitive -> Text("$label : ${SamsungPresentation.scalar(field.key, value, zone,record.key.type)}")
                    is JsonArray -> OutlinedButton(onClick = { route = route + field }, modifier = Modifier.fillMaxWidth()) { Text("$label · ${value.size} éléments — ouvrir") }
                    is JsonObject -> OutlinedButton(onClick = { route = route + field }, modifier = Modifier.fillMaxWidth()) {
                        val sport = (value["exerciseType"] as? JsonPrimitive)?.contentOrNull?.let(SamsungPresentation::sport)
                        Text("$label${sport?.let { " · $it" } ?: ""} — ouvrir")
                    }
                }
            }
            PageControls(page, (count + 19) / 20) { page = it }
        }
    }
}
