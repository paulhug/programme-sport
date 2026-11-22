package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.progress.ProgressPeriod
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/**
 * Parcours « Progrès longitudinal » (PROGRESS-2027 §8) : repos et activité côte à côte, puis
 * évolution corporelle au même graphe-instrument — données synthétiques, deux producteurs Santé,
 * jours sans mesure, semaine sport-seule, correction d'une observation déclarée, période changée,
 * contexte conservé. Aucune donnée personnelle ; les lectures Santé passent par les lecteurs
 * existants sur un magasin injecté (jamais le réseau, jamais un journal technique).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ProgressLongitudinalJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("Europe/Paris")
    private val today: LocalDate = LocalDate.now(zone)
    private val now = System.currentTimeMillis()
    private val day = 86_400_000L
    private val source = listOf(Source(Origin.MANUAL, "Démonstration", at = now))

    // ——— Magasin Santé synthétique : deux producteurs, nuits, poids, composition ————————————

    private fun open() = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
            override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
        }).build())

    private fun put(data: HealthDataStore, records: List<RawHealthRecord>) = runBlocking {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC") }
        var run = data.begin(spec, listOf(HealthImportTask("synthetic", spec)))
        records.chunked(200).forEachIndexed { index, page ->
            val before = run.tasks.single().cursor ?: ArchiveCursor("synthetic", run.id, null)
            val end = index == records.chunked(200).lastIndex
            run = data.append(run.id, "synthetic", ArchiveBatch(before, before.copy(page = before.page + 1,
                token = if (end) null else "SYNTHETIC-${index + 1}", complete = end), page, requestContext = spec))
        }
        data.confirm(run.id, true)
    }

    private fun provenance(id: String, producer: Int) = Provenance("synthetic.producer.$producer",
        deviceId = "SYNTHETIC-DEVICE-$producer", manufacturer = "SYNTHETIC",
        model = if (producer == 0) "montre" else "téléphone", clientRecordId = "SYNTHETIC-$id",
        clientRecordVersion = 1, modifiedAt = "2026-10-01T00:00:00Z", sdkVersion = "SYNTHETIC")

    private fun record(id: String, type: String, start: Instant, end: Instant?, producer: Int, fields: JsonObject) =
        RawHealthRecord(RecordKey("health_connect", type, "SYNTHETIC-progress-$id"),
            MeasureTime(start.toString(), end?.toString()), provenance(id, producer), "2026-10-02T00:00:00Z", fields)

    private fun quantity(value: String, unit: String) = buildJsonObject { put("value", JsonPrimitive(BigDecimal(value))); put("unit", unit) }

    private fun night(id: String, wakeDay: LocalDate, producer: Int, providedMinutes: Long?) = record(
        id, "SleepSessionRecord", wakeDay.minusDays(1).atTime(23, 0).atZone(zone).toInstant(),
        wakeDay.atTime(7, 0).atZone(zone).toInstant(), producer,
        buildJsonObject {
            put("title", "SYNTHETIC nuit")
            providedMinutes?.let { put("duration", quantity((it * 60).toString(), "s")) }
        })

    private fun weight(id: String, daysAgo: Long, kg: String, producer: Int) = record(
        id, "WeightRecord", today.minusDays(daysAgo).atTime(8, 0).atZone(zone).toInstant(), null, producer,
        buildJsonObject { put("weight", quantity(kg, "kg")) })

    private fun bodyFat(id: String, daysAgo: Long, pct: String, producer: Int) = record(
        id, "BodyFatRecord", today.minusDays(daysAgo).atTime(8, 0).atZone(zone).toInstant(), null, producer,
        buildJsonObject { put("percentage", quantity(pct, "%")) })

    /** Santé : cinq nuits montre (durée fournie), la deuxième superposée par le téléphone (fusionnée
     *  en une nuit multi-sources), une nuit téléphone chevauchante distincte sans durée, poids et gras. */
    private fun healthFixture(): List<RawHealthRecord> = buildList {
        (1..5).forEach { n -> add(night("w-$n", today.minusDays(n.toLong()), 0, (440 + n).toLong())) }
        add(night("p-1", today.minusDays(2), 1, null))       // même fenêtre que w-2 : fusion, comptée une fois
        add(record("p-2", "SleepSessionRecord",
            today.minusDays(5).atTime(22, 30).atZone(zone).toInstant(),
            today.minusDays(4).atTime(6, 30).atZone(zone).toInstant(), 1,
            buildJsonObject { put("title", "SYNTHETIC nuit") }))   // chevauchante mais distincte
        add(weight("hw-1", 60, "83.9", 0))
        add(weight("hw-2", 20, "82.4", 0))
        add(weight("hw-3", 3, "81.6", 0))
        add(bodyFat("hf-1", 3, "17.8", 0))
    }

    // ——— Journal sportif et mesures déclarées ——————————————————————————————————————

    private fun run(id: String, daysAgo: Long, seconds: Long?) =
        Activity(id, "run", now - daysAgo * day, zone.id, duration = seconds, distanceM = 5000.0, sources = source)

    private fun activities() = listOf(
        run("r1", 8, 1800), run("r2", 5, 1500),
        run("r3", 2, null),                       // durée non renseignée : jamais zéro
    )

    private fun observation(id: String, daysAgo: Long, value: Double, origin: Origin, name: String) =
        Observation(id, "weight", value, "kg", now - daysAgo * day, zone.id, Source(origin, name, at = now))

    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()

    private fun shown(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun theme(content: @Composable () -> Unit) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { content() }
    }

    // ——— L1 : repos et activité, côte à côte ————————————————————————————————————————————

    @Test fun restAndActivityAreReadSideBySideWithSourcesAndHonestAbsences() {
        val helper = open()
        try {
            put(HealthDataStore(helper.writableDatabase), healthFixture())
            var opened = false
            theme { ProgressRestActivity2027(activities(), ProgressPeriod.MONTHS3, { opened = true },
                dataOverride = HealthDataStore(helper.writableDatabase), now = now) }
            compose.waitUntil(15_000) { runCatching { text("progress-rest-nights").contains("6 nuits reçues") }.getOrDefault(false) }
            // Les deux dimensions, leurs chiffres et la méthode annoncée.
            assertTrue(text("progress-rest-activity-duration"), text("progress-rest-activity-duration").contains("Durée enregistrée"))
            // La nuit superposée par deux producteurs est fusionnée et comptée une seule fois ; la
            // chevauchante distincte reste sa propre nuit, sans durée fournie.
            assertTrue(shown("comptée une seule fois"))
            assertTrue(shown("1 nuit sans durée de sommeil fournie"))
            assertTrue(shown("1 activité sans durée renseignée"))
            assertTrue(text("progress-rest-method").contains("somme des durées connues"))
            // Un chiffre conduit à son explication : le dernier jour porteur se lit, sources comprises.
            assertTrue(shown("nuit"))
            compose.onNodeWithTag("progress-rest-open-health").performClick()
            assertTrue(opened)
        } finally { helper.close() }
    }

    @Test fun sportOnlyPeriodSaysItAndStaysComplete() {
        val helper = open()
        try {
            // Aucune nuit dans l'archive : le côté activité reste complet, Santé reste proposé sans insister.
            put(HealthDataStore(helper.writableDatabase), listOf(weight("hw-1", 3, "81.6", 0)))
            theme { ProgressRestActivity2027(activities(), ProgressPeriod.WEEKS4, {}, dataOverride = HealthDataStore(helper.writableDatabase), now = now) }
            compose.waitUntil(15_000) { runCatching { text("progress-rest-nights").isNotBlank() }.getOrDefault(false) }
            compose.waitUntil(15_000) { shown("Aucune nuit reçue") }
            assertTrue(text("progress-rest-activity-duration"), text("progress-rest-activity-duration").contains("Durée enregistrée"))
            assertTrue(shown("3 séances accomplies"))
        } finally { helper.close() }
    }

    // ——— L2 : évolution corporelle au graphe-instrument ——————————————————————————————————

    @Test fun bodyProgressReadsJournalAndHealthTogetherAndOpensTheExactPoint() {
        val helper = open()
        try {
            put(HealthDataStore(helper.writableDatabase), healthFixture())
            val observations = listOf(
                observation("j1", 30, 84.2, Origin.MANUAL, "Balance"),
                observation("j2", 6, 82.9, Origin.IMPORTED, "Samsung Health"),
            )
            theme { BodyProgress2027(observations, {}, {}, {}, {}, dataOverride = HealthDataStore(helper.writableDatabase), now = now) }
            // The journal point shows first; the Health store answers off Main. Wait for its newer point.
            compose.waitUntil(15_000) { runCatching { text("body-progress-readout").contains("81,6") }.getOrDefault(false) }
            // Dernier point lu : la mesure Santé la plus récente (81,6 kg il y a 3 jours), sa nature dite.
            assertTrue(text("body-progress-readout"), text("body-progress-readout").contains("81,6"))
            assertTrue(text("body-progress-readout"), text("body-progress-readout").contains("import Santé"))
            // Le graphe-instrument est bien celui de Progrès, points et description compris.
            val chart = compose.onNodeWithTag("progress-chart").fetchSemanticsNode()
            val description = chart.config[SemanticsProperties.ContentDescription].joinToString()
            assertTrue(description, description.startsWith("5 points"))
            // Le journal reste visible au même instrument : une source à la fois si besoin.
            compose.onNodeWithTag("body-progress-sources").performScrollTo()
            // Métrique de composition : le taux de gras Santé rejoint la clé du journal, sans fusion des valeurs.
            compose.onNodeWithTag("body-progress-metric-fat_pct").performScrollTo().performClick()
            compose.waitUntil(15_000) { runCatching { text("body-progress-title").contains("Masse grasse") }.getOrDefault(false) }
            assertTrue(shown("17,8"))
        } finally { helper.close() }
    }

    @Test fun periodChangeAndCorrectionUpdateTheFacts() {
        val helper = open()
        try {
            put(HealthDataStore(helper.writableDatabase), healthFixture())
            var observations by mutableStateOf(listOf(
                observation("j1", 30, 84.2, Origin.MANUAL, "Balance"),
                observation("j2", 6, 82.9, Origin.IMPORTED, "Samsung Health"),
            ))
            theme { BodyProgress2027(observations, {}, {}, {}, {}, dataOverride = HealthDataStore(helper.writableDatabase), now = now) }
            compose.waitUntil(15_000) { runCatching { text("body-progress-readout").contains("81,6") }.getOrDefault(false) }
            fun chartDescription() = compose.onNodeWithTag("progress-chart").fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription].joinToString()
            // 4 semaines : la mesure de 60 jours (Santé) et la saisie de 30 jours sortent de la période —
            // trois points restent, dit par l'instrument.
            compose.onNodeWithTag("body-progress-period-WEEKS4").performClick()
            var seen = ""
            try { compose.waitUntil(15_000) { runCatching { seen = chartDescription(); seen.startsWith("3 points") }.getOrDefault(false) } }
            catch (e: Throwable) { fail("apres clic WEEKS4 description=[$seen]") }
            compose.onNodeWithTag("body-progress-period-MONTHS3").performClick()
            compose.waitUntil(15_000) { runCatching { chartDescription().startsWith("5 points") }.getOrDefault(false) }
            // Le point choisi s'ouvre par l'action « Point précédent » : la saisie personnelle de 30 jours.
            fun previous() {
                val action = compose.onNodeWithTag("progress-chart").fetchSemanticsNode()
                    .config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first { it.label == "Point précédent" }
                compose.runOnIdle { action.action() }
            }
            repeat(3) { previous() }
            compose.waitUntil(15_000) { runCatching { text("body-progress-readout").contains("84,2") }.getOrDefault(false) }
            assertTrue(text("body-progress-readout"), text("body-progress-readout").contains("saisie personnelle"))
            // Correction de la mesure déclarée : la valeur à jour remplace l'ancienne, sans toucher à Santé.
            compose.runOnIdle { observations = listOf(observation("j1", 30, 84.0, Origin.MANUAL, "Balance"), observation("j2", 6, 82.9, Origin.IMPORTED, "Samsung Health")) }
            var corrected = ""
            try { compose.waitUntil(15_000) { runCatching { corrected = text("body-progress-readout"); corrected.contains("84 kg") }.getOrDefault(false) } }
            catch (e: Throwable) { fail("apres correction readout=[$corrected]") }
            assertFalse(corrected, corrected.contains("84,2"))
        } finally { helper.close() }
    }

    @Test fun selectionSurvivesRestorationWithoutLosingContext() {
        val helper = open()
        try {
            put(HealthDataStore(helper.writableDatabase), healthFixture())
            val restoration = StateRestorationTester(compose)
            restoration.setContent {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    BodyProgress2027(listOf(observation("j1", 6, 82.9, Origin.MANUAL, "Balance")), {}, {}, {}, {},
                        dataOverride = HealthDataStore(helper.writableDatabase), now = now)
                }
            }
            compose.waitUntil(15_000) { runCatching { text("body-progress-readout").contains("81,6") }.getOrDefault(false) }
            compose.onNodeWithTag("body-progress-metric-fat_pct").performScrollTo().performClick()
            compose.waitUntil(15_000) { runCatching { text("body-progress-title").contains("Masse grasse") }.getOrDefault(false) }
            restoration.emulateSavedInstanceStateRestore()
            var restored = ""
            try { compose.waitUntil(15_000) { runCatching { restored = text("body-progress-title"); restored.contains("Masse grasse") }.getOrDefault(false) } }
            catch (e: Throwable) { fail("apres restauration titre=[$restored]") }
        } finally { helper.close() }
    }
}
