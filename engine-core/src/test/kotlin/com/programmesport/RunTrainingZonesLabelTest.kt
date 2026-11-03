package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Before
import org.junit.After
import java.util.Locale
import kotlin.math.roundToInt

/**
 * PaceWindow.labelFr collait « /km » après [RunningGoals.paceLabel], qui rend déjà « m:ss/km ».
 * Les secondes/km, les km/h et les bornes Léger restent inchangés ; D-44 qualifie séparément Cooper.
 */
class RunTrainingZonesLabelTest {
    private lateinit var previousLocale: Locale
    @Before fun useRecordedLabelLocale() { previousLocale = Locale.getDefault(Locale.Category.FORMAT); Locale.setDefault(Locale.Category.FORMAT, Locale.US) }
    @After fun restoreLocale() { Locale.setDefault(Locale.Category.FORMAT, previousLocale) }
    private val at = 1_800_000_000_000L

    @Test fun stageSixLabelsUseOneMinutePerKilometreUnit() {
        val ref = RunTrainingZones.fromShuttle(6, ShuttleBenchmark.count(6), at)!!
        assertEquals(11.0, ref.vmaKmh, 0.0)
        assertEquals(11.0 / 3.6, ref.vmaMs, 1e-12)
        assertFalse(ref.estimated)
        val labels = mapOf(
            RunTrainingZones.ZoneKind.ENDURANCE to "Endurance fondamentale : 7:35/km à 9:05/km · 6.6 à 7.9 km/h",
            RunTrainingZones.ZoneKind.TEMPO to "Tempo / fond actif : 6:39/km à 7:35/km · 7.9 à 9.0 km/h",
            RunTrainingZones.ZoneKind.SEUIL to "Seuil : 5:56/km à 6:39/km · 9.0 à 10.1 km/h",
            RunTrainingZones.ZoneKind.VMA to "VMA : 5:12/km à 5:56/km · 10.1 à 11.5 km/h",
        )
        val seconds = mapOf(
            RunTrainingZones.ZoneKind.ENDURANCE to (455 to 545),
            RunTrainingZones.ZoneKind.TEMPO to (399 to 455),
            RunTrainingZones.ZoneKind.SEUIL to (356 to 399),
            RunTrainingZones.ZoneKind.VMA to (312 to 356),
        )
        for (kind in RunTrainingZones.ZoneKind.entries) {
            val window = RunTrainingZones.paceWindow(ref, kind)!!
            val (fast, slow) = seconds.getValue(kind)
            assertEquals(fast, window.fastestSecondsPerKm)
            assertEquals(slow, window.slowestSecondsPerKm)
            assertEquals(3600.0 / fast, window.fastestKmh, 1e-9)
            assertEquals(3600.0 / slow, window.slowestKmh, 1e-9)
            assertEquals(RunningGoals.paceLabel(fast.toDouble()), pace(fast))
            assertEquals(labels.getValue(kind), window.labelFr())
            assertFalse(window.labelFr().contains("/km/km"))
            assertEquals(2, Regex("/km").findAll(window.labelFr()).count())
            val before = "${kind.label} : ${pace(fast)} à ${pace(slow)}/km · ${"%.1f".format(window.slowestKmh)} à ${"%.1f".format(window.fastestKmh)} km/h"
            assertFalse(window.labelFr() == before)
        }
    }

    @Test fun paceSecondsAndZoneBoundsStayOnTheStageFormula() {
        assertEquals(0.60, RunTrainingZones.ZoneKind.ENDURANCE.lowFraction, 0.0)
        assertEquals(0.72, RunTrainingZones.ZoneKind.ENDURANCE.highFraction, 0.0)
        assertEquals(0.72, RunTrainingZones.ZoneKind.TEMPO.lowFraction, 0.0)
        assertEquals(0.82, RunTrainingZones.ZoneKind.TEMPO.highFraction, 0.0)
        assertEquals(0.82, RunTrainingZones.ZoneKind.SEUIL.lowFraction, 0.0)
        assertEquals(0.92, RunTrainingZones.ZoneKind.SEUIL.highFraction, 0.0)
        assertEquals(0.92, RunTrainingZones.ZoneKind.VMA.lowFraction, 0.0)
        assertEquals(1.05, RunTrainingZones.ZoneKind.VMA.highFraction, 0.0)
        val ref = RunTrainingZones.fromShuttle(6, ShuttleBenchmark.count(6), at)!!
        for (kind in RunTrainingZones.ZoneKind.entries) {
            val window = RunTrainingZones.paceWindow(ref, kind)!!
            assertEquals((1000.0 / (kind.highFraction * ref.vmaMs)).roundToInt(), window.fastestSecondsPerKm)
            assertEquals((1000.0 / (kind.lowFraction * ref.vmaMs)).roundToInt(), window.slowestSecondsPerKm)
            assertEquals(RunTrainingZones.kmh(window.fastestSecondsPerKm), window.fastestKmh, 0.0)
            assertEquals(RunTrainingZones.secondsPerKm(window.fastestKmh), window.fastestSecondsPerKm)
        }
        assertEquals(13.0, RunTrainingZones.fromCooper(2600.0, at)!!.vmaKmh, 1e-12)
        assertNull(RunTrainingZones.fromShuttle(1, 1, at))
        val partial = RunTrainingZones.fromShuttle(6, 1, at)!!
        assertEquals(ShuttleBenchmark.speed(5), partial.vmaKmh, 0.0)
    }

    private fun pace(seconds: Int) = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}/km"
}
