package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.healtharchive.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Parcours de l'univers Santé 2027 sur une vraie archive (SQLite de test, données SYNTHÉTIQUES).
 * Ils reprennent les garanties des anciens parcours de l'écran Santé (C02, I02, I03 de
 * BOUNDARIES-2027) : point exact et sa source, extrêmes réels, absence jamais convertie en zéro,
 * métrique rouverte depuis Aujourd'hui, recherche dans tout l'historique, jours calculés qui
 * s'ouvrent sur leurs mesures originales, nuits sans durée inventée ; s'y ajoutent la nuit par nuit
 * (une nuit non reçue n'est pas une nuit sans sommeil) et la page d'une séance. Les mises en page de l'ancien
 * écran (étiquettes, périodes horaires, ordre des panneaux) ne sont pas reprises.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Health2027JourneyTest {
    // Archive reads resume from IO. The v1 frame interceptor can measure detached
    // nodes on that worker; v2 queues composition and layout on the Android owner.
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private fun q(n: Number, unit: String) = buildJsonObject { put("value", n); put("unit", unit) }

    /** Fréquence cardiaque fine : une mesure par minute à partir de 10:12:34. */
    private fun heart(id: Int, day: LocalDate, vararg bpm: Int): RawHealthRecord {
        val from = day.atTime(10, 0).atZone(zone).toInstant()
        return EpisodeFixtures.record(id, "HeartRateRecord", buildJsonObject {
            putJsonArray("samples") { bpm.forEachIndexed { i, v -> add(buildJsonObject {
                put("time", from.plusSeconds(12 * 60 + 34 + i * 60L).toString()); put("beatsPerMinute", q(v, "bpm"))
            }) } }
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(1800).toString()))
    }

    /** Les données sont « vues » à 12:00 du jour courant : les mesures de 10:12 sont passées, quelle que soit l'heure du test. */
    private val noon: () -> Instant = { today.atTime(12, 0).atZone(zone).toInstant() }

    private fun show(data: HealthDataStore, sources: () -> Unit = {}) = compose.setContent {
        MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            Health2027(sources, {}, { _, _ -> }, data, clock = noon)
        }
    }
    private fun waitTag(tag: String, what: String = tag) {
        val started=System.nanoTime()
        compose.awaitOrDump(what, 20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        println("CONVERGENCE_ROBOLECTRIC health_ready_tag=$tag elapsed_ms="+(System.nanoTime()-started)/1_000_000)
    }
    private fun waitText(text: String, what: String = text) =
        compose.awaitOrDump(what, 20_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun readout() = compose.onNodeWithTag("health-readout")
    private fun openFineHeart() {
        waitTag("health-family-CARDIO"); tap("health-family-CARDIO")
        waitTag("health-fine-heart_rate"); tap("health-fine-heart_rate")
    }

    @Test fun fineHeartRateOpensItsDayAndEachRealExtremeLeadsToItsOriginalRecord() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val raw = heart(99, today, 62, 84, 70)
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            show(data)
            openFineHeart()
            waitTag("health-metric-chart", "la journée de mesures exactes est tracée")
            waitText("3 mesures")
            compose.onNodeWithTag("health-period-DAY").assertIsSelected()
            tap("health-find-min")
            readout().assertTextContains("62 bpm", substring = true).assertTextContains("10:12", substring = true)
            tap("health-find-max")
            readout().assertTextContains("84 bpm", substring = true).assertTextContains("10:13", substring = true)
            tap("health-point-evidence")
            // L'enregistrement original s'ouvre ; rien n'a été réécrit.
            compose.awaitOrDump("la preuve s'ouvre", 20_000) { compose.onAllNodesWithText("Fermer").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(raw, data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun aDayWithoutMeasuresSaysSoAndNeverDrawsAZero() {
        val database = SyntheticHealthDatabase(); val data = database.data
        // L'archive commence trois jours plus tôt : la veille appartient à l'histoire, sans aucune mesure.
        data.confirm(EpisodeFixtures.put(data, listOf(heart(98, today.minusDays(3), 70), heart(99, today, 62, 84, 70))).id, true)
        try {
            show(data)
            openFineHeart()
            waitTag("health-metric-chart")
            tap("health-previous")
            waitText("Aucune mesure ici", "la veille, sans mesure, le dit")
            compose.onNodeWithTag("health-metric-chart").assertDoesNotExist()
            compose.onAllNodesWithText("0 bpm", substring = true).assertCountEquals(0)
        } finally { database.helper.close() }
    }

    @Test fun nothingBeforeTheArchiveBeginsCanBeBrowsedAsIfItWereAbsent() {
        val database = SyntheticHealthDatabase(); val data = database.data
        data.confirm(EpisodeFixtures.put(data, listOf(heart(99, today, 62, 84, 70))).id, true)
        try {
            show(data)
            openFineHeart()
            waitTag("health-metric-chart")
            compose.awaitOrDump("les bornes de l'archive sont connues", 20_000) {
                runCatching { compose.onNodeWithTag("health-previous").assertIsNotEnabled() }.isSuccess
            }
        } finally { database.helper.close() }
    }

    @Test fun aMetricOpenedFromTodayReopensOnEachRequestButNotOnRecreation() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val raw = heart(99, today, 62, 84, 70)
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        val original = data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single()
        val metric = HealthMetricExplorer.value(HealthEpisodes.points(original).first(), raw)!!
        val key = "${metric.metric}|${metric.unit}|${metric.sourceKey}"
        try {
            compose.setContent {
                var health by remember { mutableStateOf(false) }
                var request by remember { mutableLongStateOf(0L) }
                var incoming by remember { mutableStateOf<String?>(null) }
                val state = rememberSaveableStateHolder()
                MaterialTheme {
                    Column {
                        Button({ health = false }, Modifier.testTag("fixture-today")) { Text("Aujourd’hui") }
                        Button({ incoming = key; request++; health = true }, Modifier.testTag("fixture-signal")) { Text("Signal cardio") }
                        Button({ health = true }, Modifier.testTag("fixture-tab")) { Text("Onglet Santé") }
                        if (health) state.SaveableStateProvider("health-tab") { Health2027({}, {}, { _, _ -> }, data, incoming, request, clock = noon) }
                    }
                }
            }
            compose.onNodeWithTag("fixture-signal").performClick()
            waitTag("health-metric-title", "le signal ouvre sa métrique")
            tap("health-back")
            waitTag("health-home-headline", "retour à l'accueil Santé")
            compose.onNodeWithTag("fixture-today").performClick()
            compose.onNodeWithTag("fixture-signal").performClick()
            waitTag("health-metric-title", "le même signal, demandé à nouveau, rouvre la métrique")
            tap("health-back")
            waitTag("health-home-headline")
            // Une recréation sans nouvelle demande ne rouvre rien : la navigation appartient à la personne.
            compose.onNodeWithTag("fixture-today").performClick()
            compose.onNodeWithTag("fixture-tab").performClick()
            waitTag("health-home-headline", "l'onglet revient sur l'accueil")
            compose.waitForIdle()
            compose.onNodeWithTag("health-metric-title").assertDoesNotExist()
        } finally { database.helper.close() }
    }

    @Test fun searchFindsAnOldFineMetricAcrossTheWholeHistoryAndKeepsTheQuery() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val oldDay = today.minusYears(2)
        val old = heart(99, oldDay, 62, 84, 70)
        val recent = EpisodeFixtures.record(100, "WeightRecord", buildJsonObject { put("weight", q(81, "kg")) })
            .copy(time = MeasureTime(today.atTime(8, 0).atZone(zone).toInstant().toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(old, recent)).id, true)
        try {
            show(data)
            waitTag("health-home-headline")
            compose.onNodeWithTag("health-global-search").performTextReplacement("fréquence cardiaque")
            waitTag("health-search-fine", "la mesure fine d'il y a deux ans est retrouvée")
            compose.onAllNodesWithTag("health-search-fine")[0].performScrollTo().performClick()
            waitTag("health-metric-chart")
            waitText("3 mesures")
            tap("health-find-min")
            readout().assertTextContains("62 bpm", substring = true).assertTextContains("${oldDay.year}", substring = true)
            tap("health-back")
            waitTag("health-global-search")
            compose.onNodeWithTag("health-global-search").assertTextContains("fréquence cardiaque")
            assertEquals(old, data.current(Instant.parse(old.time.start), Instant.parse(old.time.end!!)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun allHistoryHasNeitherPreviousWindowNorComparison() {
        val database = SyntheticHealthDatabase(); val data = database.data
        data.confirm(EpisodeFixtures.put(data, listOf(heart(98, today.minusDays(40), 70, 72), heart(99, today, 62, 84, 70))).id, true)
        try {
            show(data)
            openFineHeart()
            waitTag("health-metric-chart")
            tap("health-period-ALL")
            waitTag("health-metric-chart", "toute l'histoire est calculée jour par jour")
            compose.onNodeWithTag("health-period-ALL").assertIsSelected()
            compose.onNodeWithTag("health-previous").assertDoesNotExist()
            compose.onNodeWithTag("health-next").assertDoesNotExist()
            compose.onAllNodesWithText("Par rapport à la période précédente").assertCountEquals(0)
        } finally { database.helper.close() }
    }

    @Test fun aMonthOfCalculatedDaysOpensTheOriginalMeasuresOfADay() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val first = today.minusDays(2)
        val originals = listOf(heart(5, first, 80, 120), heart(6, today, 60))
        data.confirm(EpisodeFixtures.put(data, originals).id, true)
        try {
            show(data)
            waitTag("health-family-CARDIO"); tap("health-family-CARDIO")
            waitTag("health-fine-heart_rate"); tap("health-fine-heart_rate")
            waitTag("health-metric-chart")
            tap("health-period-MONTH")
            waitTag("health-metric-calculation")
            tap("health-metric-calculation")
            waitText("moyenne des mesures du jour · calcul", "un mois de mesures fines devient des jours calculés, dits comme tels")
            tap("health-find-max")
            readout().assertTextContains("100 bpm", substring = true).assertTextContains("2 mesures enregistrées", substring = true)
            tap("health-open-day")
            waitTag("health-metric-chart")
            compose.onNodeWithTag("health-period-DAY").assertIsSelected()
            waitText("2 mesures", "le jour s'ouvre sur ses deux mesures originales")
            tap("health-find-max")
            readout().assertTextContains("120 bpm", substring = true)
            assertEquals(originals.toSet(), data.current(first.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }

    @Test fun healthConnectSleepWindowsSpanThreeMonthsWithoutInventingASleepDuration() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val originals = listOf(1L, 40L).mapIndexed { index, offset ->
            val from = today.minusDays(offset).atTime(23, 0).atZone(zone).toInstant()
            EpisodeFixtures.record(20 + index, "SleepSessionRecord", buildJsonObject {
                putJsonArray("stages") { add(buildJsonObject {
                    put("startTime", from.toString()); put("endTime", from.plusSeconds(3600).toString()); put("stage", 4)
                }) }
            }).let { it.copy(key = it.key.copy(provider = "health_connect"),
                time = MeasureTime(from.toString(), from.plusSeconds((if (index == 0) 8 else 7) * 3600L).toString())) }
        }
        data.confirm(EpisodeFixtures.put(data, originals).id, true)
        try {
            show(data)
            waitTag("health-family-SLEEP"); tap("health-family-SLEEP")
            waitTag("health-family-title")
            tap("health-period-QUARTER")
            compose.awaitOrDump("les deux nuits de trois mois sont listées", 20_000) {
                compose.onAllNodesWithTag("health-night-row").fetchSemanticsNodes().size == 2
            }
            waitText("coucher–réveil seulement")
            compose.onAllNodesWithText("fournies", substring = true).assertCountEquals(0)
            assertEquals(originals.toSet(), data.current(today.minusDays(50).atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }

    @Test fun providedSleepDurationsAndAMarch2024BikeRideAreFoundWithTheirSourceDates() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val sleeps = listOf(1L, 31L, 65L).mapIndexed { i, offset ->
            val at = today.minusDays(offset).atStartOfDay(zone).toInstant()
            EpisodeFixtures.record(i, "SleepType", buildJsonObject { put("DURATION", q(390 + i * 30, "min")) })
                .copy(time = MeasureTime(at.toString(), at.plusSeconds(28800).toString()))
        }
        val bike = EpisodeFixtures.record(100, "ExerciseType", buildJsonObject { put("EXERCISE_TYPE", "BIKING") })
            .copy(time = MeasureTime("2024-03-12T10:00:00Z", "2024-03-12T11:00:00Z"))
        data.confirm(EpisodeFixtures.put(data, sleeps + bike).id, true)
        var sources = false
        try {
            show(data) { sources = true }
            waitTag("health-family-SLEEP"); tap("health-family-SLEEP")
            waitTag("health-family-title")
            tap("health-period-QUARTER")
            compose.awaitOrDump("trois nuits fournies sur trois mois", 20_000) {
                compose.onAllNodesWithTag("health-night-row").fetchSemanticsNodes().size == 3
            }
            waitText("6 h 30 min", "la durée fournie par la source est montrée telle quelle")
            tap("health-back")
            waitTag("health-global-search")
            compose.onNodeWithTag("health-global-search").performTextReplacement("vélo mars 2024")
            waitTag("health-search-episode", "le vélo de mars 2024 est retrouvé")
            compose.onNode(hasTestTag("health-search-episode") and hasText("Vélo", substring = true)).assertExists()
            compose.onNode(hasTestTag("health-search-episode") and hasText("· 1 h ·", substring = true)).assertExists()
            compose.onAllNodesWithText("12 mars 2024", substring = true, useUnmergedTree = true).assertCountEquals(1)
            tap("health-search-episode")
            waitTag("health-session-title", "le vélo retrouvé s'ouvre sur sa page de séance")
            compose.onNodeWithTag("health-session-title").assertTextContains("Vélo", substring = true)
            tap("health-back")
            waitTag("health-search-episode", "le retour rend la recherche telle qu'elle était")
            compose.onNodeWithContentDescription("Effacer").performClick()
            waitText("Sources et imports", "l'accueil revient quand la recherche est effacée")
            compose.onNodeWithText("Sources et imports").performScrollTo().performClick()
            assertTrue(sources)
            assertEquals(bike, data.current(Instant.parse("2024-03-01T00:00:00Z"), Instant.parse("2024-04-01T00:00:00Z")).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun samsungScoresAndSuppliedSkinExtremaStayOpenableAsReceived() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val from = today.atTime(10, 0).atZone(zone).toInstant()
        val energy = EpisodeFixtures.record(7, "EnergyScoreType", buildJsonObject { put("ENERGY_SCORE", q(82, "score Samsung 0..100")) })
            .copy(time = MeasureTime(from.toString()))
        val skin = EpisodeFixtures.record(8, "SkinTemperatureType", buildJsonObject {
            put("SKIN_TEMPERATURE", q(34.2, "degC")); put("MIN_SKIN_TEMPERATURE", q(33.8, "degC")); put("MAX_SKIN_TEMPERATURE", q(34.6, "degC"))
            putJsonArray("SERIES_DATA") { add(buildJsonObject { put("time", from.plusSeconds(600).toString()); put("skinTemperature", q(34.4, "degC")) }) }
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(1800).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(energy, skin)).id, true)
        try {
            show(data)
            waitTag("health-family-RECOVERY"); tap("health-family-RECOVERY")
            waitTag("health-section-energy_score", "le score Samsung a sa propre section")
            waitTag("health-section-skin_temperature_min_source", "le minimum fourni par la source reste une valeur source")
            waitText("33,8")
            compose.onNode(hasAnyAncestor(hasTestTag("health-section-energy_score")) and hasClickAction() and hasText("Détail", substring = true))
                .performScrollTo().performClick()
            waitTag("health-metric-chart")
            tap("health-find-max")
            readout().assertTextContains("82", substring = true)
            tap("health-back")
            waitTag("health-fine-skin_temperature", "la série reçue de température cutanée s'ouvre par journée")
            tap("health-fine-skin_temperature")
            waitTag("health-metric-chart")
            tap("health-find-max")
            readout().assertTextContains("34,4", substring = true)
            assertEquals(setOf(energy, skin), data.current(from, from.plusSeconds(1800)).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }

    @Test fun aPinnedMetricStaysOnTheHomeAcrossReopening() {
        val database = SyntheticHealthDatabase(); val data = database.data
        data.confirm(EpisodeFixtures.put(data, listOf(heart(99, today, 62, 84, 70))).id, true)
        try {
            show(data)
            openFineHeart()
            waitTag("health-metric-chart")
            tap("health-pin")
            waitText("Épinglée à l'accueil Santé")
            tap("health-back"); waitTag("health-family-title")
            tap("health-back")
            waitTag("health-pinned", "la métrique épinglée apparaît sur l'accueil")
            assertNotNull(data.setting("dashboard_favorites"))
            assertTrue(data.setting("dashboard_favorites")!!.contains("heart_rate"))
        } finally { database.helper.close() }
    }

    @Test fun theChartCanBeExploredWithoutTouchThroughAccessibilityActions() {
        val database = SyntheticHealthDatabase(); val data = database.data
        data.confirm(EpisodeFixtures.put(data, listOf(heart(99, today, 62, 84, 70))).id, true)
        try {
            show(data)
            openFineHeart()
            waitTag("health-metric-chart")
            val chart = compose.onNodeWithTag("health-metric-chart")
            chart.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            val next = chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "Mesure suivante" }
            compose.runOnIdle { next.action() }
            compose.awaitOrDump("une mesure exacte est annoncée sans geste", 20_000) {
                compose.onAllNodes(hasTestTag("health-readout") and hasText("bpm", substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
        } finally { database.helper.close() }
    }

    /** Couchers à 23:00 il y a un et trois jours : réveils aujourd'hui et avant-hier ; la nuit d'entre les deux n'a pas été transmise. */
    @Test fun nightsFollowEachOtherByWakeDayAndAMissingNightIsNotANightWithoutSleep() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val nights = listOf(1L, 3L).mapIndexed { index, offset ->
            val from = today.minusDays(offset).atTime(23, 0).atZone(zone).toInstant()
            EpisodeFixtures.record(30 + index, "SleepSessionRecord", buildJsonObject {
                putJsonArray("stages") { add(buildJsonObject {
                    put("startTime", from.toString()); put("endTime", from.plusSeconds(3600).toString()); put("stage", 4)
                }) }
            }).let { it.copy(key = it.key.copy(provider = "health_connect"),
                time = MeasureTime(from.toString(), from.plusSeconds(8 * 3600L).toString())) }
        }
        data.confirm(EpisodeFixtures.put(data, nights).id, true)
        fun wake(daysAgo: Long) = "Réveil le ${DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH).format(today.minusDays(daysAgo))}"
        try {
            show(data)
            waitTag("health-family-SLEEP"); tap("health-family-SLEEP")
            compose.awaitOrDump("les deux nuits de la semaine sont listées", 20_000) {
                compose.onAllNodesWithTag("health-night-row").fetchSemanticsNodes().size == 2
            }
            compose.onAllNodesWithTag("health-night-row")[0].performScrollTo().performClick()
            waitTag("health-night-title"); waitText(wake(0))
            compose.onNodeWithTag("health-next").assertIsNotEnabled()
            tap("health-previous")
            waitText("Pas de nuit enregistrée", "une nuit non transmise reste absente, jamais courte")
            waitText(wake(1))
            compose.onNodeWithTag("health-night-title").assertDoesNotExist()
            tap("health-previous")
            waitTag("health-night-title", "la nuit d'avant-hier s'ouvre"); waitText(wake(2))
            tap("health-previous")
            waitText(wake(3))
            compose.onNodeWithTag("health-previous").assertIsNotEnabled()
            tap("health-back")
            waitTag("health-family-title", "nuit par nuit remplace la page : le retour ramène au sommeil")
        } finally { database.helper.close() }
    }

    @Test fun aSessionOpensOnItsOwnPageWithTheHeartMeasuredDuringIt() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val from = today.atTime(10, 0).atZone(zone).toInstant()
        val bike = EpisodeFixtures.record(101, "ExerciseType", buildJsonObject { put("EXERCISE_TYPE", "BIKING") })
            .copy(time = MeasureTime(from.toString(), from.plusSeconds(3600).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(bike, heart(102, today, 96, 128, 141))).id, true)
        try {
            show(data)
            waitTag("health-family-ACTIVITY"); tap("health-family-ACTIVITY")
            waitTag("health-session", "la séance du jour est listée"); tap("health-session")
            waitTag("health-session-title")
            compose.onNodeWithTag("health-session-title").assertTextContains("Vélo", substring = true)
            waitText("Cœur pendant la séance")
            waitText("3 mesures", "les mesures cardiaques reçues pendant la séance, ni plus ni moins")
            waitTag("health-session-calculation"); tap("health-session-calculation")
            waitText("elles ne déterminent ni une zone ni un effort")
            compose.onNodeWithTag("health-session-episode").performScrollTo().assertIsDisplayed()
            tap("health-back")
            waitTag("health-family-title")
        } finally { database.helper.close() }
    }

    @Test fun aNightChosenOnTheDurationsChartReadsExactlyAndOpens() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val from = today.minusDays(1).atTime(23, 0).atZone(zone).toInstant()
        val night = EpisodeFixtures.record(40, "SleepSessionRecord", buildJsonObject { putJsonArray("stages") {} })
            .let { it.copy(key = it.key.copy(provider = "health_connect"), time = MeasureTime(from.toString(), from.plusSeconds(8 * 3600L).toString())) }
        data.confirm(EpisodeFixtures.put(data, listOf(night)).id, true)
        try {
            show(data)
            waitTag("health-family-SLEEP"); tap("health-family-SLEEP")
            waitTag("health-sleep-trend")
            val chart = compose.onNodeWithTag("health-sleep-trend").performScrollTo()
            // Toucher le graphe choisit une nuit, il n'ouvre rien.
            chart.performTouchInput { click(centerRight - androidx.compose.ui.geometry.Offset(8f, 0f)) }
            waitTag("health-sleep-trend-readout", "le toucher choisit la nuit")
            compose.onNodeWithTag("health-night-title").assertDoesNotExist()
            val previous = chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "Nuit précédente" }
            compose.runOnIdle { previous.action() }
            waitTag("health-sleep-trend-readout", "la nuit choisie sans geste est lue")
            compose.onNodeWithTag("health-sleep-trend-readout").assertTextContains("coucher–réveil 23:00 → 07:00 (8 h)", substring = true)
            compose.onNodeWithTag("health-sleep-trend-readout").assertTextContains("durée de sommeil indisponible", substring = true)
            waitTag("health-sleep-regularity-readout", "la même nuit est choisie dans la régularité")
            compose.onNodeWithTag("health-sleep-regularity-readout").assertTextContains("coucher 23:00 · réveil 07:00", substring = true)
            compose.onNode(hasAnyAncestor(hasTestTag("health-sleep-trend-readout")) and hasText("Ouvrir")).performScrollTo().performClick()
            waitTag("health-night-title", "la nuit lue s'ouvre")
        } finally { database.helper.close() }
    }
    @Test fun revisionExclusionOriginalAndExplicitAssistantContextShareTheIntegratedFacts() {
        val database=SyntheticHealthDatabase();val data=database.data
        val raw=heart(501,today,62,84,70)
        data.confirm(EpisodeFixtures.put(data,listOf(raw)).id,true)
        val from=Instant.parse(raw.time.start);val until=Instant.parse(raw.time.end!!)
        val point=HealthEpisodes.points(data.current(from,until).records.single())[1]
        data.correct(HealthCorrection.exclude(point))
        val revised=raw.copy(provenance=raw.provenance.copy(modifiedAt=until.plusSeconds(1).toString()))
        data.confirm(EpisodeFixtures.put(data,listOf(revised)).id,true)
        var selected:com.programmesport.AssistantContextSelection?=null
        try {
            compose.setContent { MaterialTheme { Health2027({},{},{_,context -> selected=context},data,clock=noon) } }
            openFineHeart();waitTag("health-metric-chart")
            waitText("1 mesure exclue par toi")
            tap("health-find-min");waitText("révisé par la source")
            readout().assertTextContains("62 bpm",substring=true)
            tap("health-point-evidence");waitText("Fermer")
            compose.onNodeWithText("Fermer").performClick();waitTag("health-metric-chart")
            assertNull(selected)
            tap("health-explain")
            assertEquals("health_metric",selected!!.kind)
            assertEquals("heart_rate",selected!!.healthMetric!!.metric)
            assertEquals(HealthMetricExplorer.sourceKey(raw),selected!!.healthMetric!!.sourceKey)
            assertEquals(revised,data.current(from,until).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun chartScrubPeriodAndBackRemainInsideTheRealScrollableHealthPage() {
        val database=SyntheticHealthDatabase();val data=database.data
        data.confirm(EpisodeFixtures.put(data,listOf(heart(502,today,62,84,70),heart(503,today.minusDays(1),65,73))).id,true)
        try {
            show(data);openFineHeart();waitTag("health-metric-chart")
            compose.onNodeWithTag("health-metric-chart").performScrollTo().performTouchInput { swipeLeft() }
            compose.onNodeWithTag("health-period-WEEK").performScrollTo().performClick()
            waitTag("health-metric-chart");compose.onNodeWithTag("health-period-WEEK").assertIsSelected()
            compose.onNodeWithTag("health-metric-chart").performScrollTo().performTouchInput { click(center) }
            waitTag("health-readout")
            tap("health-back");waitTag("health-family-title")
            tap("health-back");waitTag("health-family-CARDIO")
        } finally { database.helper.close() }
    }

    @Test fun longHistorySwitchesSourceThenOpensItsOriginalAndReturnsToTheSameMonth() {
        val database=SyntheticHealthDatabase();val data=database.data
        val older=heart(601,today.minusYears(4),62,84)
        val current=heart(602,today,60,70)
        val other=heart(603,today,120,130).copy(provenance=current.provenance.copy(deviceId="SYNTHETIC-OTHER"))
        data.confirm(EpisodeFixtures.put(data,listOf(older,current,other)).id,true)
        val key=com.programmesport.experience.health.SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(current))
        val otherKey=HealthMetricExplorer.sourceKey(other)
        fun choosePeriod(label:String) {
            val expectedLabel=label.replaceFirstChar { it.uppercase() }
            val actions=compose.onNodeWithTag("health-history-chart").performScrollTo()
                .fetchSemanticsNode().config[SemanticsActions.CustomActions]
            compose.runOnIdle {assertTrue(actions.first {it.label.startsWith(expectedLabel)}.action())}
            tap("health-history-open")
        }
        try {
            compose.setContent {MaterialTheme {Health2027({},{},{_,_->},data,
                initialMetricKey=HealthReading2027.keyText(key),metricRequest=1,clock=noon)}}
            waitTag("health-metric-chart");tap("health-metric-history");waitTag("health-history-chart")
            tap("health-history-source-$otherKey")
            choosePeriod(today.year.toString())
            waitTag("health-history-chart")
            choosePeriod(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.FRENCH).format(today))
            waitTag("health-history-chart")
            choosePeriod(DateTimeFormatter.ofPattern("d MMMM yyyy",Locale.FRENCH).format(today))
            waitTag("health-metric-chart");tap("health-find-min")
            readout().assertTextContains("120 bpm",substring=true) // not 60 bpm from the entry source
            tap("health-point-evidence");waitText("Fermer")
            compose.onNodeWithText("Fermer").performClick();waitTag("health-metric-chart")
            tap("health-back");waitTag("health-history-chart")
            compose.onNodeWithTag("health-history-res-day").assertIsSelected()
            compose.onNodeWithTag("health-history-source-$otherKey").assertIsSelected()
            assertEquals(setOf(older,current,other),data.current(Instant.parse(older.time.start),Instant.parse(other.time.end!!)).records.map {it.raw}.toSet())
        } finally {database.helper.close()}
    }

    // ——— Accueil Santé réel (bêta 0.46, L-CL-21) ———————————————————————————————————————————

    /** Pesées d'une balance il y a 30, 28 et 26 jours, puis une pesée d'une autre source il y a 12 jours. Rien depuis. */
    private fun staleWeights(data: HealthDataStore): RawHealthRecord {
        fun weight(id: Int, daysAgo: Long, kg: Double, provider: String = "samsung_direct") =
            EpisodeFixtures.record(id, "WeightRecord", buildJsonObject { put("weight", q(kg, "kg")) })
                .let { it.copy(key = it.key.copy(provider = provider)) }
                .copy(time = MeasureTime(today.minusDays(daysAgo).atTime(7, 30).atZone(zone).toInstant().toString()))
        val newest = weight(204, 12, 80.5, "health_connect")
        data.confirm(EpisodeFixtures.put(data, listOf(weight(201, 30, 82.0), weight(202, 28, 82.4), weight(203, 26, 82.2), newest)).id, true)
        return newest
    }
    /** These small fixtures must finish the initial index read and scene composition.
     * A limited/known first frame is valid UI, but is not the final empty/full scene. */
    private fun waitHome() {
        waitTag("health-home-headline")
        compose.awaitOrDump("la lecture et la scène d’accueil sont terminées", 20_000) {
            textOf("health-home-headline") !in setOf("Santé", "Tes données enregistrées", "Ouvre une catégorie pour voir tes données.") &&
                compose.onAllNodesWithTag("health-loading").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("health-refresh-state").fetchSemanticsNodes().isEmpty()
        }
    }
    private fun textOf(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = false).fetchSemanticsNode().config
        .getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString(" ") { it.text }

    @Test fun theRealHomeDatesItsSilenceNamesEachSourceOnceAndStopsTheCurveAtItsLastWeighIn() {
        val database = SyntheticHealthDatabase(); val data = database.data
        staleWeights(data)
        try {
            show(data)
            waitHome()
            // Aucun état de lecture connu ici : le silence est daté, aucune cause (« attend ») n'est inventée.
            val headline = textOf("health-home-headline")
            assertTrue(headline, headline.startsWith("Rien de nouveau depuis le ") && !headline.contains("attend"))
            // Le poids montré est le plus récent, toutes sources confondues ; la ligne ne répète pas sa source.
            compose.onNodeWithTag("health-line-weight").performScrollTo().assertTextContains("80,5 kg", substring = true)
            val row = textOf("health-line-weight")
            assertFalse(row, row.contains("Samsung") || row.contains("Health Connect") || row.contains("autre"))
            // La courbe s'arrête à sa dernière pesée et le dit ; elle nomme sa source et celle de la valeur plus récente.
            tap("health-family-BODY")
            waitTag("health-family-chart-weight")
            tap("health-back")
            waitHome()
            compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
            val note = textOf("health-home-trend-note")
            assertTrue(note, note.startsWith("Courbe : ") && note.contains("Aucune pesée de cette source depuis le ") && note.contains("vient de "))
            // Une seule mention de la limite médicale, en bas de page.
            assertEquals(1, compose.onAllNodesWithText("avis médical", substring = true).fetchSemanticsNodes().size)
            // La famille montrée s'ouvre depuis son en-tête ; Explorer ne la répète pas.
            assertEquals(1, compose.onAllNodesWithTag("health-family-BODY").fetchSemanticsNodes().size)
            compose.onAllNodesWithText("Explorer").assertCountEquals(0)
            // Le détail ouvert depuis la ligne dit la même valeur, la même source, sous un surtitre neutre.
            tap("health-line-weight")
            waitTag("health-metric-title")
            compose.onNodeWithText("Corps").assertExists()
            // Lot B : le titre s'affiche dès l'ouverture, la source une fois la mesure lue.
            waitTag("health-metric-source")
            val source = textOf("health-metric-source")
            assertTrue(source, source.isNotBlank() && source != "Source inconnue")
            tap("health-find-max"); readout().assertTextContains("80,5 kg", substring = true).assertTextContains(source, substring = true)
            tap("health-back")
            waitTag("health-family-BODY"); tap("health-family-BODY")
            waitTag("health-family-title")
        } finally { database.helper.close() }
    }

    @Test fun theHomeHoldsAt320dpAndTwiceTheFontSize() {
        val database = SyntheticHealthDatabase(); val data = database.data
        staleWeights(data)
        try {
            compose.setContent {
                val d = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
                    MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                        Box(Modifier.width(320.dp)) { Health2027({}, {}, { _, _ -> }, data, clock = noon) }
                    }
                }
            }
            waitHome()
            compose.onNodeWithTag("health-home-headline").assertIsDisplayed()
            // Chaque cible reste touchable (≥ 48 dp) et atteignable par défilement, la note de courbe comprise.
            val link = compose.onNodeWithTag("health-family-BODY").performScrollTo().assertIsDisplayed().fetchSemanticsNode()
            assertTrue("cible ${link.size.height} px", with(compose.density) { link.size.height.toDp() } >= 48.dp)
            compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
            compose.onNodeWithTag("health-home-trend-note").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("health-line-weight").performScrollTo().assertIsDisplayed().assertTextContains("80,5 kg", substring = true)
            compose.onNodeWithText("avis médical", substring = true).performScrollTo().assertIsDisplayed()
        } finally { database.helper.close() }
    }

    @Test fun anEmptyHomeInventsNothingAndOffersNoFamily() {
        val database = SyntheticHealthDatabase(); val data = database.data
        try {
            show(data)
            waitHome()
            val headline=textOf("health-home-headline")
            assertTrue(headline,headline.startsWith("Aucune donnée Santé reçue sur cette période, depuis le "))
            compose.onNodeWithText("Connecte Samsung Health ou Health Connect", substring = true).assertExists()
            compose.onAllNodesWithText("Tout voir").assertCountEquals(0)
            compose.onAllNodesWithText("Explorer").assertCountEquals(0)
            compose.onAllNodesWithTag("health-home-trend-note").assertCountEquals(0)
        } finally { database.helper.close() }
    }
}
