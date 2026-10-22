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
        assertEquals("2110 jours sur cette période : ouvrez un mois pour lire ses jours", day.whyNotFr)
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
        assertTrue(refused.statusFr!!, refused.statusFr!!.startsWith("Lecture interrompue : l'archive a changé"))
        assertFalse("une archive modifiée n'est pas une période trop dense", refused.statusFr!!.contains("dense") || refused.statusFr!!.contains("Trop de mesures"))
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

    // ---------------------------------------------------------------- Santé longitudinale (lot L-CL-12)

    /** Trop dense : jamais une demi-lecture ; on dit où lire en entier, et on y va d'un geste. */
    @Test fun aTooDenseReadOffersWhereToReadItWhole() {
        val months = HealthHistory.scene(input(HistoryRead.TooDense, from = LocalDate.of(2024, 1, 1), resolution = HistoryResolution.MONTH))
        assertTrue(months.statusFr!!, months.statusFr!!.startsWith("Trop de mesures sur cette période"))
        assertEquals("Voir par année", months.fallbackFr)
        assertEquals(HistoryResolution.YEAR, months.fallback!!.resolution)
        assertEquals(LocalDate.of(2024, 1, 1), months.fallback!!.from)
        assertFalse("un geste qui marche plutôt qu'un « Réessayer » qui échouera pareil", months.retry)
        val years = HealthHistory.scene(input(HistoryRead.TooDense))
        assertEquals("Ouvrir 2026", years.fallbackFr)
        assertEquals(HistoryResolution.MONTH, years.fallback!!.resolution)
        assertEquals(LocalDate.of(2026, 1, 1) to today, years.fallback!!.from to years.fallback!!.through)
        assertTrue(years.columns.isEmpty())
    }

    /** L'échelle montrée est celle qui est choisie, même quand le fil d'Ariane reste « Tout l'historique ». */
    @Test fun theSelectedScaleIsTheOneShownNotTheBreadcrumbs() {
        val s = HealthHistory.scene(input(HistoryRead.Ready(emptyList()), from = LocalDate.of(2024, 1, 1), resolution = HistoryResolution.MONTH),
            Crumb("Tout l'historique", LocalDate.of(2021, 1, 1), today, HistoryResolution.YEAR))
        assertEquals(listOf(HistoryResolution.MONTH), s.resolutions.filter { it.selected }.map { it.resolution })
    }

    /** L'année et le mois en cours, la première année commencée en mars : dits incomplets, jamais comparés comme entiers sans le dire. */
    @Test fun incompletePeriodsAreSaid() {
        val s = HealthHistory.scene(input(HistoryRead.Ready(yearly), from = LocalDate.of(2021, 3, 4)))
        assertEquals("depuis le 4 mars 2021", s.columns.first().partialFr)
        assertTrue(s.columns.first().detailFr, s.columns.first().detailFr.endsWith("(période incomplète : depuis le 4 mars 2021)"))
        assertEquals("en cours", s.columns.last().partialFr)
        assertNull(s.columns.single { it.labelFr == "2024" }.partialFr)
        val past = HealthHistory.scene(input(HistoryRead.Ready(yearly), through = LocalDate.of(2025, 6, 30)))
        assertEquals("jusqu'au 30 juin 2025", past.columns.last().partialFr)
        val daily = (1..11).map { d -> LocalDate.of(2026, 10, d).let { bucket("resting_heart_rate", "bpm", "samsung", it, it, 1, 56, 56, 56) } }
        val days = HealthHistory.scene(input(HistoryRead.Ready(daily), from = LocalDate.of(2026, 10, 1), resolution = HistoryResolution.DAY))
        assertEquals("aujourd'hui est en cours, les jours passés sont entiers", listOf("en cours"), days.columns.mapNotNull { it.partialFr })
        assertNull("au jour, une mesure quotidienne seule ne produit pas un avertissement par jour", days.columns.last().compareFr)
    }

    /** Écart avec la période précédente : arrondi comme les valeurs, avec les effectifs ; rien sur trop peu de mesures. */
    @Test fun aPeriodIsComparedWithThePreviousOneWithoutInventedPrecision() {
        val s = HealthHistory.scene(input(HistoryRead.Ready(yearly)))
        // 2024 (57) après un vide en 2023 : comparée à 2022 (59), la précédente qui a des mesures.
        assertEquals("Écart avec 2022 : −2 bpm de moyenne (300 et 300 mesures).", s.columns.single { it.labelFr == "2024" }.compareFr)
        assertEquals("Écart avec 2024 : −1 bpm de moyenne (300 et 300 mesures).", s.columns.single { it.labelFr == "2025" }.compareFr)
        assertNull("la première n'a rien avant elle", s.columns.first().compareFr)
        assertNull("un vide ne se compare pas", s.columns.single { it.labelFr == "2023" }.compareFr)
        val thin = HealthHistory.scene(input(HistoryRead.Ready(listOf(
            bucket("resting_heart_rate", "bpm", "samsung", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), 2, 60, 58, 62),
            bucket("resting_heart_rate", "bpm", "samsung", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), 300, 55, 50, 60)))))
        assertEquals("Trop peu de mesures pour comparer avec 2025.", thin.columns.last().compareFr)
        val same = HealthHistory.scene(input(HistoryRead.Ready(listOf(
            bucket("resting_heart_rate", "bpm", "samsung", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), 10, 60, 58, 62),
            bucket("resting_heart_rate", "bpm", "samsung", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), 10, 60, 50, 70)))))
        assertEquals("Écart avec 2025 : aucun à l'arrondi (10 et 10 mesures).", same.columns.last().compareFr)
    }

    /** Une quantité par intervalle ne se compare que sur des totaux journaliers vérifiés. */
    @Test fun intervalQuantitiesCompareOnlyVerifiedDailyTotals() {
        val s = HealthHistory.scene(input(HistoryRead.Ready(listOf(
            bucket("steps", "count", "samsung", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31), 2900, 300, 0, 2000),
            bucket("steps", "count", "samsung", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31), 2900, 300, 0, 2000, verifiedTotal = 248_000, verifiedDays = 31),
            bucket("steps", "count", "samsung", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), 2800, 300, 0, 2000, verifiedTotal = 270_000, verifiedDays = 30),
        )), from = LocalDate.of(2026, 7, 1), resolution = HistoryResolution.MONTH, metric = "steps", unit = "count"))
        assertNull("juillet n'a pas de total vérifié : août ne s'y compare pas", s.columns.single { it.labelFr == "août" }.compareFr)
        val sept = s.columns.single { it.labelFr == "sept" }.compareFr!!
        assertTrue(sept, sept.startsWith("Écart avec août 2026 : +") && sept.endsWith("(30 et 31 jours vérifiés)."))
    }
    @Test fun aReadFailureDoesNotPretendTheArchiveChangedOrInventAnEmptyHistory() {
        val s = HealthHistory.scene(input(HistoryRead.Failed))
        assertTrue(s.retry)
        assertEquals("Lecture impossible : l'archive locale n'a pas pu être lue. Rien n'a été effacé.", s.statusFr)
        assertTrue(s.columns.isEmpty())
    }

}
