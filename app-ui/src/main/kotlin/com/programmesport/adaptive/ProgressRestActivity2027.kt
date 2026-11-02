package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.health.SleepNightInput
import com.programmesport.experience.progress.ProgressPeriod
import com.programmesport.experience.progress.RestActivityFacts
import com.programmesport.experience.progress.RestActivityRead
import com.programmesport.experience.progress.RestDayCell
import com.programmesport.healtharchive.HealthDataFiles
import com.programmesport.healtharchive.HealthDataStore
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * « Repos et activité », côte à côte dans l'univers Progrès (PROGRESS-2027 §8) : le journal sportif
 * d'un côté, les nuits reçues de l'archive Santé de l'autre, sur le même calendrier. Deux lectures
 * distinctes — aucune causalité, aucun score. Les nuits sont lues par le lecteur existant
 * (`HealthReading2027.universe`) dans une fenêtre bornée (un an au plus), hors du fil principal,
 * avec la protection de fenêtre Santé ; une période trop dense est refusée honnêtement, jamais
 * résumée à un extrait. Sans données Santé, le côté activité reste complet.
 */
@Composable
internal fun ProgressRestActivity2027(
    activities: List<Activity>,
    period: ProgressPeriod,
    openHealth: () -> Unit,
    dataOverride: HealthDataStore? = null,
    now: Long = System.currentTimeMillis(),
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    // La fenêtre de lecture des nuits reste bornée : « tout » se lit comme la dernière année.
    val effective = if (period.days == null) ProgressPeriod.YEAR else period
    val from = today.minusDays((effective.days ?: 365L) - 1)

    val context = LocalContext.current
    val window = context.healthActivity()?.window
    DisposableEffect(window) { val release = HealthWindowPrivacy.acquire(window); onDispose { release() } }
    var nights by remember { mutableStateOf<List<SleepNightInput>?>(null) }
    var dense by remember { mutableStateOf(false) }
    var healthFailed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(dataOverride, effective, retry) {
        healthFailed = false; dense = false; nights = null
        try {
            val data = withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
            val read = HealthReading2027.universe(data, from, today, zone)
            if (read.limited) dense = true else nights = read.nights
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; healthFailed = true }
    }

    val receivedNights = nights
    val nightsComplete = receivedNights != null && !dense && !healthFailed
    val calculation = computed(activities, receivedNights, effective, nightsComplete) {
        RestActivityFacts.of(activities, receivedNights.orEmpty(), effective, today, zone, now, nightsComplete)
    }
    val read = calculation.value ?: return
    var spokenDay by remember { mutableStateOf<LocalDate?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap), modifier = Modifier.testTag("progress-rest-activity")) {
        SectionHeader("Repos et activité")
        Text("${read.rangeFr} · ${read.period.labelFr}", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Overline("Activité · journal sportif")
                Text("${read.activity.completedCount} séance${if (read.activity.completedCount > 1) "s" else ""} accomplie${if (read.activity.completedCount > 1) "s" else ""}",
                    style = MaterialTheme.typography.titleLarge)
                if (read.activity.partialCount > 0) Text("${read.activity.partialCount} partielle${if (read.activity.partialCount > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${read.activity.activeDays} jour${if (read.activity.activeDays > 1) "s" else ""} actif${if (read.activity.activeDays > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodyMedium)
                Text("Durée enregistrée · ${read.activity.knownRecordedSeconds?.let { HumanDuration.seconds(it) } ?: "aucune durée renseignée"}",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("progress-rest-activity-duration"))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Overline("Repos · nuits reçues")
                Text(when {
                    dense -> "Période trop dense"
                    healthFailed -> "Lecture indisponible"
                    nights == null -> "Lecture des nuits…"
                    else -> "${read.rest.nightsCount} nuit${if (read.rest.nightsCount > 1) "s" else ""} reçue${if (read.rest.nightsCount > 1) "s" else ""}"
                }, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("progress-rest-nights"))
                when {
                    dense -> Text("Trop de nuits à lire d'un coup : essaie 4 semaines ou 3 mois. L'activité, elle, est complète.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress-rest-dense"))
                    healthFailed -> Text("Les nuits n'ont pas pu être lues ; tes données restent dans Santé.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("progress-rest-unavailable"))
                    read.rest.providedNights < read.rest.nightsCount -> Text("Durée de sommeil fournie pour ${read.rest.providedNights} ; fenêtre coucher → réveil seule pour les autres.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(openHealth, Modifier.testTag("progress-rest-open-health")) { Text("Ouvrir Santé →") }
            }
        }
        // Calendrier commun : ce que chaque jour porte réellement. Une case vide ne dit ni « repos »
        // ni « jour manqué » : l'application ne sait pas ce qui s'est passé. Toucher un jour le lit.
        val active = MaterialTheme.colorScheme.primary
        val night = MaterialTheme.colorScheme.tertiary
        val both = MaterialTheme.colorScheme.secondary
        val none = MaterialTheme.colorScheme.outlineVariant
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("progress-rest-calendar")) {
            items(read.days) { day ->
                val color = when {
                    day.active && day.night -> both
                    day.active -> active
                    day.night -> night
                    else -> none
                }
                Box(Modifier.size(14.dp).background(color, CircleShape).clickable { spokenDay = day.day }
                    .semantics { contentDescription = dayLabelFr(day, nightsComplete) })
            }
        }
        val spoken = spokenDay ?: read.days.lastOrNull { it.active || it.night }?.day
        spoken?.let { day -> RestDayDetails(read, day, activities, zone, nightsComplete) }
        read.notesFr.forEach { n ->
            Text(n, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(read.methodFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("progress-rest-method"))
    }
}

@Composable
private fun RestDayDetails(read: RestActivityRead, day: LocalDate, activities: List<Activity>, zone: ZoneId, nightsComplete: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("progress-rest-day")) {
        Text(dayLabelFr(read.days.firstOrNull { it.day == day } ?: RestDayCell(day, false, false, false), nightsComplete),
            style = MaterialTheme.typography.bodyMedium)
        // Les faits du jour côté activité : chaque séance observée ce jour-là, durée connue ou dite inconnue.
        activities.filter { com.programmesport.ActivityFacts.isObserved(it) && ActivityCivilTime.day(it, zone) == day }
            .forEach { a ->
                Text("· ${a.sport} · ${a.duration?.let { HumanDuration.seconds(it.toLong()) } ?: "durée non renseignée"}" +
                    (if (a.state == ActivityState.PARTIAL) " · partielle" else ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        // Le fait du jour côté repos : la nuit reçue, sa fenêtre et la durée fournie par sa source.
        read.rest.nights.filter { it.wakeDay == day }.forEach { n ->
            Text("· Nuit ${n.wakeDay.minusDays(1)} → ${n.wakeDay} · fenêtre ${HumanDuration.seconds(n.windowSeconds)}" +
                (n.providedSeconds?.let { " · durée fournie ${HumanDuration.seconds(it)}" } ?: " · durée de sommeil non fournie") +
                " · ${n.sourcesFr.joinToString(" / ").ifBlank { "source inconnue" }}" +
                (if (n.observations > 1) " · ${n.observations} mesures proches regroupées" else ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun dayLabelFr(day: RestDayCell, nightsComplete: Boolean): String {
    val date = day.day.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))
    val what = when {
        !nightsComplete -> when {
            day.active -> "activité enregistrée · nuits non lues"
            day.review -> "activité à relire · nuits non lues"
            else -> "aucune activité enregistrée · nuits non lues"
        }
        day.active && day.night -> "activité enregistrée et nuit reçue"
        day.active -> "activité enregistrée"
        day.night -> "nuit reçue"
        day.review -> "activité à relire"
        else -> "rien d'enregistré"
    }
    return "$date · $what"
}
