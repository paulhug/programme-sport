package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*

/** Small source observations, never a readiness score or a total inferred from incomplete days. */
internal data class TodayHealthSignal(val key: String, val label: String, val value: String,
    val source: String, val at: Instant) {
    override fun toString() = "TodayHealthSignal(REDACTED)"
}

internal suspend fun readTodayHealthSignals(data: HealthDataStore, now: Instant, zone: ZoneId): List<TodayHealthSignal> =
    withContext(Dispatchers.Default) {
        val today = now.atZone(zone).toLocalDate()
        val first = today.minusDays(7)
        withContext(Dispatchers.IO) { data.prepareDashboardIndex() }
        val corrections = withContext(Dispatchers.IO) { data.corrections() }
        val observations = linkedMapOf<String, HealthDashboardValue>()
        var day = first
        while (day <= today) {
            ensureActive()
            val from = day.atStartOfDay(zone).toInstant()
            val until = day.plusDays(1).atStartOfDay(zone).toInstant()
            val window = withContext(Dispatchers.IO) {
                while (data.indexBrowsePage(from, until)) { ensureActive(); yield() }
                data.overviewRecords(from, until, limit = 1000,
                    types = setOf("SleepType", "SleepSessionRecord", "RestingHeartRateRecord", "HeartRateType", "StepsRecord"))
            }
            check(!window.limited) { "HEALTH_VIEW_LIMIT" }
            window.records.forEach { record ->
                HealthDashboard.values(record, corrections).filter { it.at >= first.atStartOfDay(zone).toInstant() && it.at <= now }
                    .forEach { observations[it.id] = it }
            }
            check(observations.size <= 5000) { "HEALTH_VIEW_LIMIT" }
            day = day.plusDays(1)
        }
        fun signal(metric: String, label: String, maxAge: Duration): TodayHealthSignal? =
            observations.values.filter { it.metric == metric && Duration.between(it.at, now) <= maxAge }
                .maxByOrNull { it.at }?.let { observation ->
                    TodayHealthSignal("${observation.metric}|${observation.unit}|${observation.sourceKey}", label,
                        healthMetricValue(observation.value, observation.unit) + if (observation.unit == "s") "" else " ${observation.unit}",
                        observation.source, observation.at)
                }
        listOfNotNull(
            signal("sleep_duration", "Sommeil fourni", Duration.ofHours(48)),
            signal("resting_heart_rate", "FC au repos · source", Duration.ofDays(3))
                ?: signal("heart_rate", "Dernier cardio fourni", Duration.ofHours(24)),
            signal("steps", "Pas · dernier intervalle", Duration.ofHours(24)),
        )
    }

@Composable internal fun TodayHealthSignals(openMetric: (String) -> Unit, modifier: Modifier = Modifier,
    dataOverride: HealthDataStore? = null) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    var signals by remember { mutableStateOf<List<TodayHealthSignal>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(dataOverride, retry) {
        failed = false; signals = null
        try {
            val data = withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.open(context) }
            signals = readTodayHealthSignals(data, Instant.now(), zone)
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t; failed = true }
    }
    if (failed) {
        TextButton({ retry++ }, modifier.testTag("today-health-signals-retry")) { Text("Réessayer la lecture de mes signaux") }
        return
    }
    val current = signals ?: return
    if (current.isEmpty()) return
    val window = context.healthActivity()?.window
    DisposableEffect(window) {
        val release = HealthWindowPrivacy.acquire(window)
        onDispose { release() }
    }
    Column(modifier.fillMaxWidth().testTag("today-health-signals"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Overline("Signaux observés")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            current.forEach { signal ->
                Card(onClick = { openMetric(signal.key) }, modifier = Modifier.widthIn(min = 144.dp, max = 240.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(signal.label, style = MaterialTheme.typography.labelMedium)
                        Text(signal.value, style = MaterialTheme.typography.titleLarge)
                        Text(signal.at.atZone(zone).format(DateTimeFormatter.ofPattern("d MMM · HH:mm", Locale.FRENCH)), style = MaterialTheme.typography.bodySmall)
                        Text(signal.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
