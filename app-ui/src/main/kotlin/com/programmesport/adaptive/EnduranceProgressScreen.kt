package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EnduranceProgressScreen(state: Snapshot, history: () -> Unit) {
    var sport by rememberSaveable { mutableStateOf("run") }
    var period by rememberSaveable { mutableStateOf("90") }
    var selectedActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var chartActivity by rememberSaveable { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()
    val review = EnduranceProgress.build(state.activities, sport, now)
    val days = period.toIntOrNull()
    val rows =
        review.rows.filter { days == null || now - it.at <= days * 86_400_000L }

    Page(
        if (sport == "run") "Progression course" else "Progression marche chargée",
        "Faits déclarés uniquement : distance, durée, allure et charge restent séparées.",
    ) {
        Choose(
            "Discipline d’endurance",
            sport,
            linkedMapOf("run" to "Course", "ruck" to "Marche chargée"),
        ) {
            sport = it
        }
        Choose(
            "Période affichée",
            period,
            linkedMapOf(
                "28" to "28 jours",
                "90" to "90 jours",
                "365" to "1 an",
                "all" to "Tout l’historique",
            ),
        ) {
            period = it
        }
        Secondary("Consulter et corriger le journal", history)

        SignatureSurface(SignatureTone.CALM) {
            Overline("DERNIÈRE ACTIVITÉ")
            val latest = review.latest
            if (latest == null) {
                Empty("Aucune activité enregistrée pour cette discipline.")
            } else {
                Text(
                    enduranceSummary(latest, sport),
                    Modifier.testTag("endurance-latest"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(date(latest.at), style = MaterialTheme.typography.bodyMedium)
                Empty("Contexte : ${contextLabel(latest.context)}")
                latest.rpe?.let { Text("RPE déclaré : ${number(it)} / 10") }
                TextButton({ selectedActivity=latest.activity }) { Text("Voir cette activité et ses sources") }
                if (latest.paceSecondsPerKm == null)
                    Empty(
                        "Distance ou durée inconnue : cette dernière activité reste visible mais ne fournit aucun repère d’allure."
                    )
                if (sport == "ruck" && latest.carriedKg == null)
                    Empty(
                        "Charge portée inconnue : aucune comparaison de marche chargée n’est calculée."
                    )
            }
        }

        Panel("Repères comparables à la dernière activité") {
            val latest = review.latest
            val historical = review.fastestHistorical
            val recent = review.fastestRecent
            if (historical == null || latest == null) {
                Text("Comparaison indisponible", Modifier.testTag("endurance-comparison"))
                Empty(
                    "Il faut une dernière activité avec distance et durée connues, en contexte habituel ou test. La marche chargée exige aussi une charge déclarée."
                )
            } else {
                Text(
                    "Meilleure allure comparable : ${endurancePace(historical.paceSecondsPerKm)} · ${date(historical.at)}",
                    Modifier.testTag("endurance-comparison"),
                )
                Text(
                    "Meilleure des 28 derniers jours : " +
                        (recent?.let { "${endurancePace(it.paceSecondsPerKm)} · ${date(it.at)}" }
                            ?: "inconnue")
                )
                TextButton({selectedActivity=historical.activity}) {Text("Explorer le meilleur repère")}
                recent?.let { point -> TextButton({selectedActivity=point.activity}) {Text("Explorer le repère récent")} }
                review.comparable?.let { comparison ->
                    Text(
                        "Médiane récente : ${endurancePace(comparison.medianPaceSecondsPerKm)}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val change = comparison.paceChangeSecondsPerKm.roundToInt()
                    Text(
                        when {
                            change < 0 -> "Écart première → dernière : ${-change} s/km plus rapide"
                            change > 0 -> "Écart première → dernière : $change s/km plus lent"
                            else -> "Écart première → dernière : allure identique"
                        }
                    )
                    ProductChart(comparison.points.map { point -> ProductChartPoint(
                        point.activity, date(point.at), point.paceSecondsPerKm,
                        "${endurancePace(point.paceSecondsPerKm)} · ${contextLabel(point.context)}", point.at)
                    }, "s/km", tag = "endurance-comparable-chart", onInspect = { point -> chartActivity=point.id })
                    chartActivity?.takeIf { id -> comparison.points.any {it.activity==id} }?.let { id ->
                        TextButton({selectedActivity=id}) {Text("Explorer l’activité sélectionnée")}
                    }
                    Empty(
                        "${comparison.points.size} activités comparables sur 28 jours. Une allure plus basse est plus rapide."
                    )
                } ?: Empty(
                    "La médiane exige au moins trois activités comparables dans les 28 derniers jours, dont la dernière."
                )
                Empty(
                    "Comparaison descriptive : même contexte, distance à ±5 % de la dernière" +
                        if (sport == "ruck") " et charge portée strictement identique. Elle ne prédit pas une performance future."
                        else ". Elle ne prédit pas une performance future."
                )
            }
        }

        Panel("Volume sur la période") {
            Text("${rows.size} activité${if (rows.size > 1) "s" else ""}")
            val distances = rows.mapNotNull { it.distanceM }
            val durations = rows.mapNotNull { it.durationSeconds }
            Text("Distance connue : ${if (distances.isEmpty()) "inconnue" else "${number(distances.sum() / 1_000)} km"} · durée connue : ${if (durations.isEmpty()) "inconnue" else enduranceDuration(durations.sum())}")
            val incomplete = rows.count { it.paceSecondsPerKm == null }
            if (incomplete > 0)
                Empty(
                    "$incomplete activité${if (incomplete > 1) "s ont" else " a"} une distance ou une durée inconnue ; aucune valeur n’est complétée automatiquement."
                )
            review.longest?.let {
                Text(
                    "Plus longue distance de tout l’historique : ${number(it.distanceM!! / 1_000)} km · ${date(it.at)}"
                )
                Empty("Contexte : ${contextLabel(it.context)}")
                TextButton({selectedActivity=it.activity}) {Text("Explorer la plus longue activité")}
            }
        }

        Panel("Activités et contexte") {
            if (rows.isEmpty()) Empty("Aucune activité sur la période choisie.")
            rows.takeLast(30).asReversed().forEach { point ->
                Text(date(point.at), style = MaterialTheme.typography.titleSmall)
                Text(enduranceSummary(point, sport))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(contextLabel(point.context))
                    Text(point.rpe?.let { "RPE ${number(it)}" } ?: "RPE inconnu")
                }
                TextButton({selectedActivity=point.activity}) {Text("Voir cette activité et ses sources")}
            }
            if (rows.size > 30)
                Empty("Les 30 dernières activités sont affichées ; les repères utilisent l’historique applicable.")
        }
    }
    selectedActivity?.let { id -> state.activities.firstOrNull {it.id==id}?.let { activity ->
        ActivityRecordDetails(activity, dismiss = { selectedActivity=null })
    } }
}

private fun enduranceSummary(point: EndurancePoint, sport: String): String =
    listOfNotNull(
            point.distanceM?.let { "${number(it / 1_000)} km" },
            point.durationSeconds?.let(::enduranceDuration),
            point.paceSecondsPerKm?.let(::endurancePace),
            point.carriedKg?.takeIf { sport == "ruck" }?.let { "${number(it)} kg portés" },
        )
        .joinToString(" · ")
        .ifBlank { "Distance et durée inconnues" }

internal fun endurancePace(seconds: Double?): String =
    seconds?.takeIf { it.isFinite() && it > 0 }?.roundToInt()?.let(::pace) ?: "inconnue"

private fun enduranceDuration(seconds: Long): String {
    val hours = seconds / 3_600
    val minutes = seconds % 3_600 / 60
    val remaining = seconds % 60
    return if (hours > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, remaining)
    else String.format(Locale.ROOT, "%d:%02d", minutes, remaining)
}
