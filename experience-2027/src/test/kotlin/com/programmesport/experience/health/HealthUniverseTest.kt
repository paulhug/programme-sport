package com.programmesport.experience.health

import com.programmesport.experience.health.HealthDemo.PHONE
import com.programmesport.experience.health.HealthDemo.WATCH
import com.programmesport.experience.health.HealthDemo.now
import com.programmesport.experience.health.HealthDemo.today
import com.programmesport.experience.health.HealthDemo.value
import com.programmesport.experience.health.HealthDemo.zone
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Univers par famille, détail de métrique, navigation et états difficiles. Données : DÉMO synthétiques. */
class HealthUniverseTest {
    private val families = FamilyComposer(zone)
    private val detail = MetricDetailComposer(zone)

    @Test fun eachMetricGetsTheViewOfItsNatureAndEachSourceItsOwnSection() {
        val values = HealthDemo.everything()
        val cardio = families.compose(HealthFamily.CARDIO, values, today.minusDays(29), today, now.toInstant(), previous = values)
        val kinds = cardio.sections.map { it::class.simpleName }
        assertTrue("FC au repos par jour", cardio.sections.any { it is FamilySection.Days && it.key?.metric == "resting_heart_rate" })
        assertTrue("SpO₂ en mesures ponctuelles", cardio.sections.any { it is FamilySection.Series && it.key?.metric == "oxygen" })
        assertEquals("une seule section tension", 1, kinds.count { it == "Pressure" })
        val activity = families.compose(HealthFamily.ACTIVITY, values, today.minusDays(29), today, now.toInstant(), activities = HealthDemo.activities())
        assertTrue(activity.sections.any { it is FamilySection.Days && (it as FamilySection.Days).scene.bars })
        assertTrue(activity.sections.any { it is FamilySection.Sessions })
        // Deux producteurs de pas : deux sections, la plus fournie d'abord, l'autre nommée.
        val watchSteps = HealthDemo.steps(5).map { it.copy(sourceKey = WATCH, source = HealthDemo.WATCH_FR, revision = it.revision + "-w") }.take(10)
        val two = families.compose(HealthFamily.ACTIVITY, HealthDemo.steps() + watchSteps, today.minusDays(6), today, now.toInstant())
        val stepSections = two.sections.filterIsInstance<FamilySection.Days>().filter { it.key?.metric == "steps" }
        assertEquals(2, stepSections.size); assertEquals(PHONE, stepSections.first().key!!.sourceKey)
        assertEquals(listOf(HealthDemo.WATCH_FR), stepSections.first().otherSourcesFr)
    }

    @Test fun sleepUniverseShowsNightsNotDuplicatedDurationSeries() {
        val dur = HealthDemo.nights(20).map { value("sleep_duration", "Sommeil", "Durée de sommeil fournie", it.providedSeconds!!, "s", it.start) }
        val sleep = families.compose(HealthFamily.SLEEP, dur, today.minusDays(13), today, now.toInstant(), nights = HealthDemo.nights(20))
        assertTrue(sleep.sections.first() is FamilySection.Sleep)
        assertTrue(sleep.sections.none { it.key?.metric == "sleep_duration" })
        val empty = families.compose(HealthFamily.BODY, emptyList(), today.minusDays(6), today, now.toInstant())
        assertNotNull(empty.emptyFr); assertTrue(empty.sections.isEmpty())
    }

    @Test fun unreadPhasesAreNeitherDrawnNorDeclaredMissing() {
        // Les synthèses de Work (projection compacte) ne transportent pas les phases : tant qu'elles ne sont pas lues, aucune absence n'est affirmée.
        val nights = HealthDemo.nights(10).map { it.copy(phasesKnown = false) }
        val scene = SleepComposer(zone).compose(nights, today.minusDays(9), today, now.toInstant())
        assertTrue(scene.nights.all { it.phasesPending && !it.hasPhases && it.bands.isEmpty() })
        assertTrue(scene.nights.none { it.descriptionFr.contains("aucune phase reçue") })
        assertTrue(scene.limitsFr.none { it.contains("pas de phases reçues") })
        assertTrue(scene.nights.first().descriptionFr.contains("phases lues à l'ouverture"))
        // Une fois lues, les mêmes nuits disent exactement ce qui a été reçu.
        val read = SleepComposer(zone).compose(HealthDemo.nights(10), today.minusDays(9), today, now.toInstant())
        assertTrue(read.nights.none { it.phasesPending })
        assertTrue(read.nights.any { it.hasPhases })
    }

    @Test fun aNightReceivedFromTwoUnmergedSourcesCountsOnce() {
        // Work n'a pas rapproché ces deux épisodes (identité ambiguë) : l'écran ne doit ni les additionner ni les compter deux fois.
        val base = HealthDemo.nights(8)
        val n = base.first { it.overview != null }
        val twin = SleepNightInput("twin", n.start.plusSeconds(120), n.end.minusSeconds(60), null, providedSeconds = BigDecimal(23_000),
            sourcesFr = listOf(HealthDemo.PHONE_FR))
        val scene = SleepComposer(zone).compose(base + twin, today.minusDays(7), today, now.toInstant())
        val single = SleepComposer(zone).compose(base, today.minusDays(7), today, now.toInstant())
        assertEquals(single.nights.size, scene.nights.size)
        val view = scene.nights.first { it.id == n.id }
        assertTrue(view.alsoFr!!.contains("non rapprochée par Work"))
        assertTrue(view.alsoFr!!.contains("durée fournie 6 h 23 min"))
        assertEquals(listOf("twin"), view.alsoIds)
        assertEquals(single.trend!!.slots.count { it.nightId != null }, scene.trend!!.slots.count { it.nightId != null })
        // Ouverte par son propre identifiant (recherche), l'autre observation reste consultable telle quelle.
        val opened = SleepComposer(zone).compose(base + twin, today.minusDays(7), today, now.toInstant(), selectedId = "twin")
        assertTrue(opened.nights.any { it.id == "twin" && n.id in it.alsoIds })
    }

    @Test fun aSessionReceivedFromTwoUnmergedSourcesCountsOnce() {
        val run = HealthDemo.activities().first()
        val twin = run.copy(id = "twin-run", start = run.start.plusSeconds(30), end = run.end.plusSeconds(20), distanceMeters = null,
            sourcesFr = listOf("Autre montre (DÉMO)"), observations = 1)
        val day = run.start.atZone(zone).toLocalDate()
        val scene = ActivityComposer(zone).compose(listOf(run, twin), day, day)
        assertEquals(1, scene.sessions.size)
        assertEquals(run.id, scene.sessions.single().id)
        assertTrue(scene.sessions.single().mergedFr!!.contains("non rapprochée par Work"))
        assertEquals(1, scene.weeks.sumOf { it.sessions })
    }

    @Test fun daysBeforeTheArchiveBeginsAreNotAbsences() {
        val key = SeriesKey("resting_heart_rate", "bpm", WATCH)
        val values = HealthDemo.resting()
        // L'archive commence avec la première mesure reçue.
        val start = values.minOf { it.at.atZone(zone).toLocalDate() }
        val year = detail.compose(key, HealthPeriod.YEAR, today, now.toInstant(), values, previous = values, firstDay = start)
        val days = (year.chart as MetricChart.Days).scene
        assertTrue(days.slots.filter { it.day < start }.all { it is DaySlot.BeforeHistory })
        assertTrue(days.slots.none { it is DaySlot.Absent && it.day < start })
        assertTrue(days.slots.count { it is DaySlot.BeforeHistory } > 200)
        assertEquals(days.slots.count { it is DaySlot.Absent }, days.stats!!.daysAbsent)
        assertTrue(days.captionFr.contains("l'archive ne contient rien"))
        val points = SeriesComposer(zone).compose(key, values.filter { it.at.atZone(zone).toLocalDate() >= today.minusDays(3) },
            TimeWindow(today.minusDays(29).atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()), now.toInstant(),
            historyStart = today.minusDays(3).atStartOfDay(zone).toInstant())
        assertTrue(points.gaps.none { it.labelFr.startsWith("Aucune mesure avant") })
    }

    @Test fun eachNightOfTheSleepChartsReadsExactlyAndANightAfterMidnightKeepsItsEve() {
        fun at(day: LocalDate, h: Int, m: Int) = day.atTime(h, m).atZone(zone).toInstant()
        val y = today.minusDays(1)
        val eve = SleepNightInput("eve", at(y.minusDays(1), 23, 30), at(y, 7, 0), null, providedSeconds = BigDecimal(25_200), providedSourceFr = "Montre (DÉMO)")
        val late = SleepNightInput("late", at(today, 0, 20), at(today, 7, 10), null)
        val nap = SleepNightInput("nap", at(today, 14, 0), at(today, 14, 40), null)
        val scene = SleepComposer(zone).compose(listOf(eve, late, nap), today.minusDays(2), today, now.toInstant())
        val trend = scene.trend!!.slots.associateBy { it.wakeDay }
        assertTrue(trend.getValue(today.minusDays(2)).readoutFr.endsWith("aucune nuit reçue."))
        assertTrue(trend.getValue(y).readoutFr.contains("7 h fournies par Montre (DÉMO)"))
        assertTrue(trend.getValue(y).readoutFr.contains("fenêtre 23:30 → 07:00 (7 h 30 min)"))
        assertTrue(trend.getValue(today).readoutFr.contains("aucune durée fournie"))
        val regularity = scene.regularity!!.slots.associateBy { it.wakeDay }
        assertTrue(regularity.getValue(today).readoutFr.endsWith("coucher 00:20 · réveil 07:10"))
        assertTrue(regularity.getValue(today.minusDays(2)).readoutFr.endsWith("aucune nuit reçue."))
        // Coucher après minuit : toujours la nuit de la veille au réveil ; le sommeil de jour garde son nom.
        val short = java.time.format.DateTimeFormatter.ofPattern("EEE d", java.util.Locale.FRENCH)
        assertTrue(scene.nights.first { it.id == "late" }.titleFr.startsWith("Nuit du ${short.format(y)} au "))
        assertTrue(scene.nights.first { it.id == "nap" }.titleFr.startsWith("Sommeil du "))
    }

    @Test fun durationAxesStartAtZeroHours() {
        val trend = SleepComposer(zone).compose(HealthDemo.nights(20), today.minusDays(13), today, now.toInstant()).trend!!
        assertTrue(trend.yTicks.any { it.labelFr == "0 h" })
        assertTrue(trend.yTicks.none { it.labelFr == "0 s" })
    }

    @Test fun metricDetailChoosesPointsOrDaysByNatureAndComparesHonestly() {
        val values = HealthDemo.resting()
        val key = SeriesKey("resting_heart_rate", "bpm", WATCH)
        val week = detail.compose(key, HealthPeriod.WEEK, today, now.toInstant(), values, previous = values)
        assertTrue(week.chart is MetricChart.Points)
        val c = week.comparison!!
        assertEquals(7, c.currentCount); assertTrue(c.textFr.contains("pas une amélioration ni une dégradation établie"))
        val quarter = detail.compose(key, HealthPeriod.QUARTER, today, now.toInstant(), values, previous = values)
        assertTrue(quarter.chart is MetricChart.Days)
        assertTrue((quarter.chart as MetricChart.Days).scene.slots.any { it is DaySlot.Absent })
        assertTrue(!quarter.canGoNext)
        val past = detail.compose(key, HealthPeriod.WEEK, today.minusDays(14), now.toInstant(), values, previous = values)
        assertTrue(past.canGoNext)
        // Point inspecté : valeur exacte, instant, source, révision pour ouvrir l'original.
        val target = values.first { it.id == (week.chart as MetricChart.Points).scene.points.last().obs.id }
        val inspected = detail.compose(key, HealthPeriod.WEEK, today, now.toInstant(), values, inspectedId = target.id).inspected!!
        assertEquals(target.revision, inspected.revision)
        assertTrue(inspected.textFr.contains(HealthDemo.WATCH_FR))
    }

    @Test fun longWindowsUseWorkAggregatesWithoutTurningSingleMeasuresIntoCalculations() {
        val zoneDay = { d: LocalDate -> d.atStartOfDay(zone).toInstant() }
        fun agg(values: List<com.programmesport.healtharchive.HealthDashboardValue>) = values.groupBy { it.at.atZone(zone).toLocalDate() }.map { (d, l) ->
            com.programmesport.healtharchive.HealthMetricDayAccumulator(d, zoneDay(d), zoneDay(d.plusDays(1))).apply { add(l) }.build()!! }
        val weights = HealthDemo.weight()
        val key = SeriesKey("weight", "kg", HealthDemo.SCALE)
        val year = detail.compose(key, HealthPeriod.YEAR, today, now.toInstant(), emptyList(), aggregates = agg(weights))
        val pts = (year.chart as MetricChart.Points).scene.points
        assertTrue("des pesées réelles, pas des moyennes", pts.all { p -> weights.any { it.id == p.obs.id } })
        val resting = HealthDemo.resting()
        val q = detail.compose(SeriesKey("resting_heart_rate", "bpm", WATCH), HealthPeriod.QUARTER, today, now.toInstant(), emptyList(), aggregates = agg(resting))
        val days = (q.chart as MetricChart.Days).scene
        assertTrue(days.slots.filterIsInstance<DaySlot.Present>().all { it.kind == DayValueKind.OBSERVED })
        assertTrue(days.expectsDaily)
        val heart = detail.compose(SeriesKey("heart_rate", "bpm", WATCH), HealthPeriod.WEEK, today, now.toInstant(), emptyList(), aggregates = agg(HealthDemo.heartToday()))
        assertEquals(DayValueKind.MEAN_OF_DAY, ((heart.chart as MetricChart.Days).scene.slots.last() as DaySlot.Present).kind)
    }

    @Test fun aLateImportOfOldMeasuresLandsOnItsMeasureDateNotOnToday() {
        // Import d'aujourd'hui de pesées vieilles de deux ans : elles vont à leur date de mesure.
        val old = (0 until 5).map { value("weight", "Corps", "Poids", 80 + it, "kg", today.minusYears(2).minusDays(it * 7L).atTime(7, 0).atZone(zone).toInstant(), HealthDemo.SCALE_FR, HealthDemo.SCALE) }
        val recent = HealthDemo.weight()
        val key = SeriesKey("weight", "kg", HealthDemo.SCALE)
        val month = detail.compose(key, HealthPeriod.MONTH, today, now.toInstant(), old + recent)
        assertTrue((month.chart as MetricChart.Points).scene.points.none { it.obs.value >= BigDecimal(80) })
        val all = detail.compose(key, HealthPeriod.ALL, today, now.toInstant(), old + recent, firstDay = today.minusYears(2).minusDays(40))
        val scene = (all.chart as MetricChart.Points).scene
        assertTrue(scene.points.first().obs.value >= BigDecimal(80))
        // Plusieurs années : le grand silence entre les deux époques est une lacune dite.
        assertTrue(scene.gaps.any { java.time.Duration.between(it.from, it.until).toDays() > 300 })
        assertTrue(scene.xTicks.isNotEmpty())
    }

    @Test fun numbersReadTheSameWayWhateverTheirSizeOrOrigin() {
        val nb = "\u202F"
        fun f(v: String, metric: String, unit: String, calculated: Boolean = false) = HealthCatalog.format(BigDecimal(v), unit, HealthCatalog.spec(metric), calculated)
        // Un quartile de pas n'a pas de décimale ; une moyenne de fréquence cardiaque en garde une.
        assertEquals("9721 pas", f("9720.8", "steps", "count", calculated = true))
        assertEquals("10${nb}176 pas", f("10176.3", "steps", "count", calculated = true))
        assertEquals("55,3 bpm", f("55.33", "heart_rate", "bpm", calculated = true))
        // Mesure : ses décimales à elle, jamais inventées ; milliers groupés même avec une décimale.
        assertEquals("74,3 kg", f("74.3", "weight", "kg"))
        assertEquals("72 kg", f("72", "weight", "kg"))
        assertEquals("12${nb}345,6 kg", f("12345.6", "weight", "kg"))
        assertEquals("-12${nb}345 pas", f("-12345", "steps", "count"))
    }

    @Test fun shortWindowsAreGraduatedAtTheScaleOfTheirMinutes() {
        val at = today.atTime(7, 3).atZone(zone).toInstant()
        fun labels(minutes: Long) = HealthAxes.timeTicks(TimeWindow(at, at.plusSeconds(minutes * 60)), zone).map { it.labelFr }
        assertEquals(listOf("07:05", "07:10", "07:15"), labels(15))
        assertEquals(listOf("07:15", "07:30"), labels(40))
        assertEquals(listOf("08 h", "09 h", "10 h", "11 h", "12 h", "13 h"), labels(6 * 60))
        assertEquals(listOf("09 h", "12 h", "15 h"), labels(8 * 60))
        // Une journée garde ses repères de six heures, toujours dans la fenêtre.
        val day = TimeWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
        assertEquals(listOf("00 h", "06 h", "12 h", "18 h"), HealthAxes.timeTicks(day, zone).map { it.labelFr })
        assertTrue(HealthAxes.timeTicks(day, zone).all { it.position in 0f..1f })
    }

    @Test fun aHugeHistoryNeverDrawsMoreThanTheBudgetAndKeepsExtremes() {
        val start = today.minusDays(365).atStartOfDay(zone).toInstant()
        val r = kotlin.random.Random(1)
        val many = (0 until 150_000).map { i -> value("heart_rate", "Cardio", "FC", 50 + r.nextInt(0, 120), "bpm", start.plusSeconds(i * 210L), revision = "big").copy(path = "fields.samples[$i]") }
        val t0 = System.nanoTime()
        val scene = SeriesComposer(zone, budget = 240).compose(SeriesKey("heart_rate", "bpm", WATCH), many, TimeWindow(start, today.plusDays(1).atStartOfDay(zone).toInstant()), now.toInstant())
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue(scene.dense); assertTrue(scene.points.size <= 240)
        assertEquals(many.maxOf { it.value }, scene.stats!!.max.value)
        assertEquals(150_000, scene.stats!!.count)
        println("Santé · 150 000 mesures → ${scene.points.size} points tracés en $ms ms (JVM de développement, pas un téléphone)")
        assertTrue("composition bornée (JVM)", ms < 5_000)
    }

    @Test fun missingProvenanceStaysVisibleAsSuch() {
        val v = value("weight", "Corps", "Poids", 70, "kg", now.minusHours(2).toInstant(), "Producteur non fourni · Health Connect", "[\"health_connect\",null,null,null,null]")
        val scene = SeriesComposer(zone).compose(SeriesKey.of(v), listOf(v), TimeWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()), now.toInstant())
        assertEquals("Producteur non fourni · Health Connect", scene.sourceFr)
        assertTrue(scene.descriptionFr.contains("Producteur non fourni"))
    }

    @Test fun navigationRestoresExactPlacesAndSurvivesCorruption() {
        val key = SeriesKey("resting_heart_rate", "bpm", "[\"a|b\",null]")
        var stack = listOf<HealthNav.Place>(HealthNav.Place.Home)
        stack = HealthNav.open(stack, HealthNav.Place.Family(HealthFamily.CARDIO, HealthPeriod.QUARTER, today))
        stack = HealthNav.open(stack, HealthNav.Place.Metric(key, HealthPeriod.WEEK, today, "rev:fields.x"))
        stack = HealthNav.replace(stack, HealthNav.Place.Metric(key, HealthPeriod.MONTH, today.minusDays(30), null))
        assertEquals(stack, HealthNav.decode(HealthNav.encode(stack)))
        stack = HealthNav.back(stack)
        assertEquals(HealthNav.Place.Family(HealthFamily.CARDIO, HealthPeriod.QUARTER, today), stack.last())
        assertEquals(listOf(HealthNav.Place.Home), HealthNav.back(HealthNav.back(stack)))
        assertEquals(listOf(HealthNav.Place.Home), HealthNav.decode("F|NOPE|WEEK|"))
        assertEquals(listOf(HealthNav.Place.Home), HealthNav.decode(null))
        val night = HealthNav.Place.Night("ep|1", today)
        assertEquals(listOf(HealthNav.Place.Home, night), HealthNav.decode(HealthNav.encode(listOf(HealthNav.Place.Home, night))))
        assertEquals(listOf(HealthNav.Place.Home), HealthNav.decode("N|n1"))
        assertEquals(listOf(HealthNav.Place.Home), HealthNav.decode("N|2026-10-09|"))
        val session = HealthNav.Place.Session("run|7", today)
        val anyNight = HealthNav.Place.Night(HealthNav.ANY_NIGHT, today.minusDays(1))
        assertEquals(listOf(HealthNav.Place.Home, session, anyNight), HealthNav.decode(HealthNav.encode(listOf(HealthNav.Place.Home, session, anyNight))))
        assertEquals(listOf(HealthNav.Place.Home), HealthNav.decode("A|pas-une-date|x"))
    }

    @Test fun navigationDepthStaysBounded() {
        var stack = listOf<HealthNav.Place>(HealthNav.Place.Home)
        repeat(100) { stack = HealthNav.open(stack, HealthNav.Place.Source("rev$it")) }
        assertTrue(stack.size <= HealthNav.MAX_DEPTH)
        assertEquals(HealthNav.Place.Home, stack.first())
        assertEquals(HealthNav.Place.Source("rev99"), stack.last())
        assertEquals(HealthNav.Place.Source("rev98"), HealthNav.back(stack).last())
        assertEquals(listOf(HealthNav.Place.Home), HealthNav.decode((1..30).joinToString("\n") { "S|r$it" }))
    }

    @Test fun periodsMoveByTheirOwnLength() {
        assertEquals(today.minusDays(6), HealthPeriod.WEEK.from(today, null))
        assertEquals(today.minusDays(7), HealthPeriod.WEEK.move(today, -1))
        assertEquals(today.minusDays(400), HealthPeriod.ALL.from(today, today.minusDays(400)))
        assertNull(HealthPeriod.ALL.days)
    }
}
