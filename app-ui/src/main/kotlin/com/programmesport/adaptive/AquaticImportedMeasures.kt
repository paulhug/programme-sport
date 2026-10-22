package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.SamsungPresentation
import kotlinx.coroutines.*
import java.time.Instant

/** Reads only confirmed local records, through the existing encrypted archive. No watch connection. */
@Composable
internal fun AquaticImportedMeasures() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf<List<RawHealthRecord>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var inspected by remember { mutableStateOf<RawHealthRecord?>(null) }
    Text("Samsung Galaxy Watch Ultra 2 : les mesures transmises à Samsung Health ou Health Connect peuvent être consultées après import. Aucune application montre supplémentaire n’est nécessaire pour préparer ou faire le bilan.")
    WideButton("Consulter les mesures de natation déjà importées", !busy) {
        busy = true
        scope.launch {
            try {
                val window = withContext(Dispatchers.IO) {
                    val end = Instant.now()
                    HealthDataFiles.open(context).current(end.minusSeconds(31L * 86400), end,
                        limit = 512, types = setOf("ExerciseType", "ExerciseSessionRecord"))
                }
                records = window.records.map { it.raw }.filter { EventProjection.activity(it) == "SWIM" }
                    .sortedByDescending { it.time.start }
                message = if (window.limited) "Lecture partielle des 31 derniers jours. Consultez Santé pour l’historique complet."
                    else "Données confirmées des 31 derniers jours. Sources conservées séparément : ne les additionnez pas comme des séances distinctes."
            } catch (c: CancellationException) { throw c }
            catch (_: Exception) { records = null; message = "L’archive locale ne peut pas être lue. Consultez Sources et imports dans Santé ; aucune connexion à la montre n’a été lancée." }
            finally { busy = false }
        }
    }
    message?.let { Text(it) }
    if (records?.isEmpty() == true) Text("Aucune séance de natation dans cette lecture. Cela ne prouve pas une absence de pratique ni de données sur la montre.")
    records?.take(20)?.forEach { record ->
        Text("${SamsungPresentation.title(record)} · ${record.time.start} · ${SamsungPresentation.application(record)}")
        SamsungPresentation.summary(record).take(8).forEach { (label, evidence) -> Text("$label : ${evidence.text}") }
        Secondary("Voir les données source du ${record.time.start}") { inspected = record }
    }
    if ((records?.size ?: 0) > 20) Text("20 séances affichées ; la suite reste consultable dans Santé.")
    Text("Une durée est un temps, une longueur est une donnée source et un cardio est une mesure physiologique. Aucun de ces éléments ne valide la flottaison, la coordination ou l’aisance. Les unités non vérifiées restent signalées dans la fiche source.")
    inspected?.let { SamsungRecordDetail(it, dismiss = { inspected = null }) }
}
