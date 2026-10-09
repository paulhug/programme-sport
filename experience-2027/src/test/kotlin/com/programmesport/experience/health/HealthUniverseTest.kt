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
        assertEquals(listOf(HealthNav.Place.Home, HealthNav.Place.Night("n1")), HealthNav.decode("N|n1"))
    }

    @Test fun periodsMoveByTheirOwnLength() {
        assertEquals(today.minusDays(6), HealthPeriod.WEEK.from(today, null))
        assertEquals(today.minusDays(7), HealthPeriod.WEEK.move(today, -1))
        assertEquals(today.minusDays(400), HealthPeriod.ALL.from(today, today.minusDays(400)))
        assertNull(HealthPeriod.ALL.days)
    }
}
