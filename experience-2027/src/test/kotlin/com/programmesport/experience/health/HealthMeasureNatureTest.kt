package com.programmesport.experience.health

import org.junit.Assert.assertEquals
import org.junit.Test

/** La nature d'une valeur affichée : DÉMONSTRATION, aucune donnée réelle. */
class HealthMeasureNatureTest {
    @Test fun aPartialDayIsNeverPresentedAsObserved() {
        assertEquals(ValueNature.PARTIAL, HealthMeasureNature.of(DayValueKind.OBSERVED, partial = true))
        assertEquals(ValueNature.OBSERVED, HealthMeasureNature.of(DayValueKind.LATEST_OF_DAY, partial = false))
        assertEquals(ValueNature.CALCULATED, HealthMeasureNature.of(DayValueKind.MEAN_OF_DAY, partial = false))
        assertEquals(ValueNature.CALCULATED, HealthMeasureNature.of(DayValueKind.SUM_OF_INTERVALS, partial = false))
        assertEquals(ValueNature.RECEIVED_UNVERIFIED, HealthMeasureNature.of(DayValueKind.RECEIVED_UNVERIFIED, partial = false))
    }

    @Test fun aQuantityLineNamesAnIntervalNotADayTotal() {
        assertEquals("Dernière période enregistrée", HealthMeasureNature.lineCaptionFr(MetricNature.INTERVAL_QUANTITY))
        assertEquals("Dernière mesure", HealthMeasureNature.lineCaptionFr(MetricNature.SPOT))
    }

    @Test fun coverageSaysAbsenceWithoutZero() {
        assertEquals("14 jours sur 30 avec une mesure", HealthMeasureNature.coverageFr(14, 30))
        assertEquals("Aucun jour avec une mesure sur 7", HealthMeasureNature.coverageFr(0, 7))
        assertEquals("1 jour sur 1 avec une mesure", HealthMeasureNature.coverageFr(1, 1))
    }
}
