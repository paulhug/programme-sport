package com.programmesport.experience.health

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Historique long sur des cases SYNTHÉTIQUES au format de la synthèse de Work (`readHealthSummary`). */
class HealthHistoryTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 11)
    private fun bucket(metric: String, unit: String, source: String, from: LocalDate, through: LocalDate, count: Long, mean: Int, lo: Int, hi: Int,
                       verifiedTotal: Long? = null, verifiedDays: Int? = null) =
        HistoryBucket(SeriesKey(metric, unit, source), if (source == "samsung") "Samsung Health" else "Health Connect", from, through, count,
            BigDecimal(mean.toLong() * count), BigDecimal(lo), BigDecimal(hi), BigDecimal(mean), Instant.parse("${through}T07:00:00Z"),
            verifiedTotal?.let { BigDecimal(it) }, verifiedDays)

    /** FC au repos par année : 2021–2026, 2023 sans mesure ; une seconde source plus maigre. */
    private val yearly = listOf(2021, 2022, 2024, 2025, 2026).map { y ->
        bucket("resting_heart_rate", "bpm", "samsung", LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31), 300, 60 - (y - 2021), 50, 72)
    } + bucket("resting_heart_rate", "bpm", "hc", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), 20, 48, 45, 52)

    private fun input(read: HistoryRead, from: LocalDate = LocalDate.of(2021, 1, 1), through: LocalDate = today,
                      resolution: HistoryResolution = HistoryResolution.YEAR, metric: String = "resting_heart_rate", unit: String = "bpm", source: String? = null) =
        HistoryInputs(metric, unit, "FC au repos", from, through, resolution, read, source, today, zone)

    @Test fun yearsShowEachSourceSeparatelyAndAGapIsSaidNeverZero() {
        val s = HealthHistory.scene(input(HistoryRead.Ready(yearly)))
        assertEquals(listOf("samsung", "hc"), s.sources.map { it.key })
        assertTrue("La source la plus fournie est montrée d'abord", s.sources.first().selected)
        assertEquals(listOf("2021", "2022", "2023", "2024", "2025", "2026"), s.columns.map { it.labelFr })
        val gap = s.columns.single { it.labelFr == "2023" }
        assertNull(gap.low); assertNull(gap.high); assertNull(gap.mid); assertNull(gap.drill)
        assertEquals("2023 : aucune mesure de cette source", gap.detailFr)
        assertEquals("Mesures sur 5 années des 6 de la période · 1500 mesures · 2 sources, montrées séparément", s.coverageFr)
        // Jamais de moyenne entre producteurs : l'autre source a sa propre vue.
        val hc = HealthHistory.scene(input(HistoryRead.Ready(yearly), source = "hc"))
        assertEquals(1, hc.columns.count { it.count > 0 })
        assertTrue(hc.columns.single { it.count > 0 }.detailFr.contains("moyenne des mesures 48 bpm"))
        // Descendre : une année ouvre ses mois.
        assertEquals(HistoryResolution.MONTH, s.columns.first().drill!!.resolution)
        assertEquals(LocalDate.of(2021, 12, 31), s.columns.first().drill!!.through)
        assertNotNull(s.summaryFr)
        assertTrue(s.summaryFr!!, s.summaryFr!!.contains("la plus basse : 55 bpm (2026)"))
    }

    @Test fun resolutionsAreOfferedByWhatFitsAScreenNotRefusedAsTooDense() {
        val s = HealthHistory.scene(input(HistoryRead.Ready(yearly)))
        assertEquals(HistoryResolution.YEAR, s.resolutions.single { it.recommended }.resolution)
        val day = s.resolutions.single { it.resolution == HistoryResolution.DAY }
        assertFalse(day.enabled)
        assertTrue(day.whyNotFr!!, day.whyNotFr!!.endsWith("jours : choisissez d'abord une période plus courte"))
        assertEquals(HistoryResolution.DAY, HealthHistory.recommended(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)))
        assertEquals(HistoryResolution.MONTH, HealthHistory.recommended(LocalDate.of(2024, 1, 1), LocalDate.of(2026, 9, 30)))
        val crumbs = HealthHistory.breadcrumb(Crumb("Tout l'historique", LocalDate.of(2021, 1, 1), today, HistoryResolution.YEAR),
            LocalDate.of(2024, 3, 1), LocalDate.of(2024, 3, 31), HistoryResolution.DAY)
        assertEquals(listOf("Tout l'historique", "2024", "mars 2024"), crumbs.map { it.labelFr })
    }

    @Test fun readingRefusalAndEmptinessAreSaidPlainly() {
        assertEquals("Lecture de l'archive : 120 000 enregistrements parcourus…", HealthHistory.scene(input(HistoryRead.Reading(120_000))).statusFr)
        val refused = HealthHistory.scene(input(HistoryRead.Refused))
        assertTrue(refused.retry)
        assertTrue(refused.statusFr!!.contains("archive a changé"))
        assertFalse(refused.statusFr!!.contains("trop dense"))
        val dense = HealthHistory.scene(input(HistoryRead.TooDense))
        assertTrue(dense.retry)
        assertTrue(dense.statusFr!!.contains("choisissez une échelle plus large"))
        assertFalse(dense.statusFr!!.contains("archive a changé"))
        assertTrue(refused.columns.isEmpty())
        val empty = HealthHistory.scene(input(HistoryRead.Ready(emptyList())))
        assertTrue(empty.statusFr!!.contains("Ce n'est pas une valeur nulle"))
    }

    @Test fun intervalQuantitiesShowOnlyVerifiedDailyTotals() {
        val months = listOf(
            bucket("steps", "count", "samsung", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31), 2900, 300, 0, 2000),
            bucket("steps", "count", "samsung", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), 2800, 300, 0, 2000, verifiedTotal = 270_000, verifiedDays = 30),
        )
        val s = HealthHistory.scene(input(HistoryRead.Ready(months), LocalDate.of(2026, 8, 1), LocalDate.of(2026, 9, 30), HistoryResolution.MONTH, "steps", "count"))
        val aug = s.columns[0]; val sep = s.columns[1]
        assertNull("Pas de total inventé depuis une somme d'intervalles", aug.mid)
        assertTrue(aug.detailFr, aug.detailFr.contains("total non vérifié à cette échelle"))
        val total = HealthCatalog.format(BigDecimal(270_000), "count", HealthCatalog.spec("steps"))
        assertTrue(sep.detailFr, sep.detailFr.endsWith("9000 pas par jour en moyenne sur 30 jours vérifiés, total $total"))
        assertNull(sep.low)
        assertTrue(s.legendFr.startsWith("Moyenne par jour des totaux journaliers vérifiés"))
    }
}
