package com.programmesport.adaptive
/** Stubs de vérification de types : signatures exactes d'app-ui (fichiers non compilables hors Android), corps vides. */
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.programmesport.healtharchive.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Copie de Page (MainActivity.kt), sans le fondu d'entrée. */
@Composable fun Page(title: String, subtitle: String? = null, scrollState: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth().verticalScroll(scrollState).padding(horizontal = Spacing.pageMargin, vertical = 14.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.pageGap),
    ) {
        if (title.isNotBlank()) androidx.compose.material3.Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        content()
        androidx.compose.foundation.layout.Spacer(Modifier.height(24.dp))
    }
}
@Composable fun WideButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    androidx.compose.material3.Button(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) { androidx.compose.material3.Text(text) }
}
@Composable fun FormDialog(title: String, onDismiss: () -> Unit, actions: (@Composable ColumnScope.() -> Unit)? = null, maxHeightFraction: Float = .9f, content: @Composable ColumnScope.() -> Unit) {}
@Composable internal fun HealthDataCoverageScreen(dismiss: () -> Unit, archive: () -> Unit, sources: () -> Unit, dataOverride: HealthDataStore? = null, initialMonth: YearMonth = YearMonth.now()) {}
@Composable internal fun HealthDataCoverageEntry(onOpen: () -> Unit, dataOverride: HealthDataStore? = null) {}
@Composable internal fun HealthEpisodeBrowser(data: HealthDataStore, overview: HealthEpisode, source: (String) -> Unit, correct: suspend (HealthCorrection) -> Unit, dismiss: () -> Unit) {}
@Composable internal fun SamsungRecordDetail(record: RawHealthRecord, position: String? = null, previous: (() -> Unit)? = null, next: (() -> Unit)? = null, revisions: (() -> Unit)? = null, dismiss: () -> Unit) {
    androidx.compose.material3.TextButton(dismiss) { androidx.compose.material3.Text("Fermer") }
}
internal object HealthWindowPrivacy { fun acquire(window: android.view.Window?): () -> Unit = {} }
internal fun android.content.Context.healthActivity(): android.app.Activity? = null
internal fun healthViewLimit(t:Throwable)=t.message in setOf("HEALTH_VIEW_LIMIT","HEALTH_VIEW_BYTE_LIMIT",
    "HEALTH_CONTEXT_POINT_LIMIT","HEALTH_IDENTITY_COMPARISON_LIMIT","HEALTH_VIEW_SESSION_LIMIT",
    "HEALTH_VIEW_SUMMARY_LIMIT","HEALTH_DETAIL_ELEMENT_LIMIT")
internal val LocalSportHaptics = staticCompositionLocalOf { true }
@Composable internal fun rememberForegroundMotion(): Boolean = true
internal fun coverageSourceName(source: HealthImportSource): String = ""
internal fun metricLabel(metric: String): String = metric

/** Signature exacte de Field (Forms.kt) ; corps réduit à OutlinedTextField (sans les rôles surfaceContainer*). */
@Composable fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    hint: String? = null,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    help: String? = null,
    invalid: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 6,
) {
    androidx.compose.material3.OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text(label) },
        placeholder = hint?.let { { androidx.compose.material3.Text(it) } }, singleLine = singleLine, maxLines = maxLines, isError = invalid,
        supportingText = help?.let { { androidx.compose.material3.Text(it) } })
}
