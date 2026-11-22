package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Audit bêta : une semaine civile qui enjambe le Nouvel An reste UNE semaine.
 * Jeux synthétiques, aucune donnée réelle.
 */
class SelfFrequencyIsoWeekTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")

    @Test fun `one training week across new year is not counted as two weeks`() {
        // Lundi 28/12/2026 → dimanche 03/01/2027 : semaine ISO 2026-W53. Puis lundi 04/01/2027 : 2027-W01.
        val rows = listOf("2026-12-28", "2027-01-01", "2027-01-04").mapIndexed { i, d -> run("r$i", d) }
        val frequency = SelfModel.read(pack, journal(rows), at("2027-01-05")).findings.single { it.method == "FREQUENCY" }
        assertEquals(2.0, frequency.values.single { it.code == "family" && it.eventId == "run" }.amount)
        assertNotEquals("Deux semaines ne sont pas une habitude de trois semaines", RepetitionLevel.HABIT, frequency.sample.repetition)
    }

    @Test fun `first weeks of two different years are not merged into one week`() {
        // 30/12/2024 appartient à 2025-W01 ; 01/01/2024 à 2024-W01 ; 08/01/2024 à 2024-W02.
        val rows = listOf("2024-01-01", "2024-01-08", "2024-12-30").mapIndexed { i, d -> run("r$i", d) }
        val frequency = SelfModel.read(pack, journal(rows), at("2025-01-02")).findings.single { it.method == "FREQUENCY" }
        assertEquals(3.0, frequency.values.single { it.code == "family" && it.eventId == "run" }.amount)
        assertEquals(RepetitionLevel.HABIT, frequency.sample.repetition)
    }

    private fun journal(activities: List<Activity>) = SelfJournal(
        Input(activities, emptyList(), emptyList(), emptyList(), Settings(timeZoneId = "Europe/Paris", easyPace = 390, coachMaxMinutes = 60)),
        emptyList(), emptyList(), emptyList(), emptyList(), HealthReadGrant.absent(),
    )
    private fun run(id: String, date: String) = Activity(id = id, sport = "run", at = at(date, "07:30"), zone = "Europe/Paris",
        duration = 1_800, distanceM = 5_000.0, sources = listOf(Source(Origin.MANUAL, "synthétique", id, 0, SourceDataDomain.USER_FILE)))
    private fun at(date: String, time: String = "09:00"): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()
}
