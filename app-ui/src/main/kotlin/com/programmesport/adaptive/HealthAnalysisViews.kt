package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.time.*
import kotlinx.coroutines.*

@Composable internal fun HealthPeriodAnalysis(episodes:List<HealthEpisode>,from:String,until:String) {
    var open by rememberSaveable { mutableStateOf(false) }
    var report by remember { mutableStateOf<HealthEvidenceReport?>(null) }
    var issue by remember { mutableStateOf<String?>(null) }
    TextButton(onClick={open=!open}) { Text(if(open)"Masquer les observations de la période" else "Observations et tendances de la période") }
    LaunchedEffect(open,episodes,from,until) {
        if(!open)return@LaunchedEffect
        report=null;issue=null
        try {
            val zone=ZoneId.systemDefault();val a=LocalDate.parse(from).atStartOfDay(zone).toInstant();val b=LocalDate.parse(until).atStartOfDay(zone).toInstant()
            report=withContext(Dispatchers.Default) { EpisodeEvidenceQuery.analyze(episodes,a,b) }
        } catch(c:CancellationException) { throw c }
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;issue="Analyse indisponible pour cette fenêtre. Choisissez au plus un an ; les données restent conservées." }
    }
    if(open) {
        Text("Calcul local, sans Assistant ni modification du programme. Comparaison de la seconde moitié de la période avec la première.",style=MaterialTheme.typography.bodySmall)
        Text("Périmètre initial : sommeil avec phases complètes ; FC moyenne à activité, vitesse (classes de 0,5 m/s) et durée (classes de 15 min) comparables. Sources, appareils et méthodes déclarés sont comparés séparément. Un appareil non précisé ne prouve pas l’usage du même capteur. Terrain, météo et ressenti non fournis restent inconnus.",style=MaterialTheme.typography.bodySmall)
        issue?.let { Text(it) }
        if(report==null && issue==null)LinearProgressIndicator()
        report?.let { r->
            SignatureSurface(SignatureTone.CALM) {
                Overline("Votre évolution observée")
                Text("${r.observations} observation(s) utilisable(s) · ${r.baselines.size} référence(s) personnelle(s)", style = MaterialTheme.typography.titleLarge)
                Text("La comparaison conserve les mêmes sources, appareils et conditions connues.", style = MaterialTheme.typography.bodySmall)
            }
            r.findings.forEach { f->
                Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Overline(when(f.nature) { HealthFindingNature.HYPOTHESIS->"Hypothèse";HealthFindingNature.TREND->"Tendance descriptive";HealthFindingNature.INSUFFICIENT_DATA->"Données comparables absentes";else->"Observation" })
                        Text(f.text, style = MaterialTheme.typography.titleMedium)
                        f.limitations.forEach { Text(it,style=MaterialTheme.typography.bodySmall) }
                        Text("${f.events.size} événement(s) référencé(s) · ${f.references.size} preuve(s) source",style=MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if(r.limited)Text("Rapport borné : certaines observations supplémentaires ne sont pas affichées.")
            r.baselines.forEach { b->Text("${if(b.metric=="sleep_duration")"Durée du sommeil" else metricLabel(b.metric)} : médiane ${TrustedHealthDisplay.decimal(b.median)} ${b.unit} ; dispersion absolue médiane ${TrustedHealthDisplay.decimal(b.medianAbsoluteDeviation)} (${b.count} références).",style=MaterialTheme.typography.bodySmall) }
        }
    }
}
