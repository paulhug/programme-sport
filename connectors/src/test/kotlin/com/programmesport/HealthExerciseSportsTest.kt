package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

/** D-61 : la même règle de distance pour la synchronisation automatique et l'archive. */
class HealthExerciseSportsTest {
    private fun t(s: String) = Instant.parse("2026-11-18T$s:00Z")
    private val samsung = "com.sec.android.app.shealth"

    @Test fun onlyTheSameAppDistancesInsideTheSessionCount() {
        val parts = listOf(
            HealthExerciseSports.DistancePart(t("07:00"), t("07:30"), samsung, 5_100.0),
            HealthExerciseSports.DistancePart(t("07:30"), t("07:52"), samsung, 3_900.0),
            HealthExerciseSports.DistancePart(t("07:10"), t("07:20"), "com.strava", 2_000.0),
            HealthExerciseSports.DistancePart(t("07:50"), t("08:10"), samsung, 1_000.0))
        assertEquals(9_000.0, HealthExerciseSports.sessionDistance(t("07:00"), t("07:52"), samsung, parts)!!, 0.0)
        assertNull(HealthExerciseSports.sessionDistance(t("07:00"), t("07:52"), "com.garmin", parts))
        assertNull(HealthExerciseSports.sessionDistance(t("07:00"), t("07:52"), null, parts))
    }

    @Test fun aDistanceIsWrittenWithItsOriginAndPassesImportValidation() {
        val base = HealthImport.activity("record/x", "run", t("07:00").toEpochMilli(), "UTC", 3120, samsung, 0,
            HealthExerciseSports.notes(null, "run", 56, false, "UTC"))
        val with = HealthExerciseSports.withDistance(base, 9_000.0)
        val a = Codec.json.decodeFromString(Activity.serializer(), with.payload)
        assertEquals(9_000.0, a.distanceM!!, 0.0)
        assertTrue(a.notes!!.contains("même application"))
        assertTrue(HealthImport.validate(with))
        assertSame(base, HealthExerciseSports.withDistance(base, null))
    }

    @Test fun aManualEntryWhoseBoundsDriftByLessThanAMinuteIsKept() {
        // Saisie manuelle Samsung : la distance déborde de 30 s de chaque côté de la séance.
        val parts = listOf(HealthExerciseSports.DistancePart(Instant.parse("2026-11-18T06:59:30Z"), Instant.parse("2026-11-18T08:00:30Z"), samsung, 10_000.0))
        assertEquals(10_000.0, HealthExerciseSports.sessionDistance(t("07:00"), t("08:00"), samsung, parts)!!, 0.0)
        // Une distance qui ne recouvre la séance qu'à moitié reste refusée.
        val half = listOf(HealthExerciseSports.DistancePart(t("07:30"), t("08:30"), samsung, 5_000.0))
        assertNull(HealthExerciseSports.sessionDistance(t("07:00"), t("08:00"), samsung, half))
    }
}
