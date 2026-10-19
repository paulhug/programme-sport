package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hôte des budgets hebdomadaires : persistance rétrocompatible, reçus, et application
 * par [SportDirector] à partir de [Settings.weeklyMinutes]. Le moteur #29/#31/#33 n'est pas réécrit.
 * Données synthétiques.
 */
class WeeklyBudgetsHostTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val legacyJson =
        """{"theme":"dark","haptics":false,"easyPace":390,"coachMaxMinutes":45,"timeZoneId":"Europe/Paris"}"""

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()

    private fun legacyExpected() = Settings(
        theme = "dark", haptics = false, easyPace = 390, coachMaxMinutes = 45, timeZoneId = "Europe/Paris",
    )

    private fun runGoal(n: Long) =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, n + 60 * day, GoalStatus.ACTIVE, n, n)

    private fun settings(minutes: Map<Int, Int>? = null, windows: List<String> = listOf("15:00", "23:00")) =
        legacyExpected().copy(windows = windows, weeklyMinutes = minutes)

    private fun input(now: Long, minutes: Map<Int, Int>? = null, windows: List<String> = listOf("15:00", "23:00")) =
        Input(emptyList(), listOf(runGoal(now)), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, settings(minutes, windows))

    private fun club() = SportEngagement(
        "club", "SYNTHETIC", "swim", SportEngagement.Recurrence.RECURRENT,
        dayIso = 1, startMinute = 8 * 60, minutes = 45, zoneId = "Europe/Paris",
    )

    private fun plan(now: Long, minutes: Map<Int, Int>?, horizon: Int, windows: List<String> = listOf("15:00", "23:00"),
        explicit: StructuredAvailability.WeeklyAvailability? = null): SportPlanner.Plan {
        val i = input(now, minutes, windows)
        return SportDirector.overview(
            pack, i, emptyList(), now, engagements = listOf(club()), horizonDays = horizon, weeklyAvailability = explicit,
        ).planning!!
    }

    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }

    private fun signature(p: SportPlanner.Plan) =
        p.proposals.map { it.slot to it.proposal.request to it.reason to it.declaredDayBudgetMinutes to it.dayPreference } to p.discarded

    private fun settingsEntry(id: String, payload: String) =
        Entry(id, "preferences", "settings", 1_000, 1_000, "UTC", payload)

    @Test fun oldSettingsWithoutTheFieldRereadExactlyIncludingRewrite() {
        val decoded = Codec.json.decodeFromString<Settings>(legacyJson)
        assertEquals(legacyExpected(), decoded)
        assertNull(decoded.weeklyMinutes)
        val rewritten = Codec.json.encodeToString(decoded)
        assertEquals(decoded, Codec.json.decodeFromString<Settings>(rewritten))
        assertEquals(decoded, Codec.json.decodeFromString<Settings>(Codec.json.encodeToString(Codec.json.decodeFromString<Settings>(rewritten))))
        val explicitNull = Codec.json.decodeFromString<Settings>(legacyJson.dropLast(1) + ""","weeklyMinutes":null}""")
        assertEquals(decoded, explicitNull)
        val backup = Backup(Versions.DB, 1_000, listOf(settingsEntry("legacy", legacyJson)))
        val restored = Codec.json.decodeFromString<Backup>(Codec.json.encodeToString(backup))
        assertTrue(Journal.validate(restored.entries).isEmpty())
        assertEquals(decoded, Codec.json.decodeFromString<Settings>(restored.entries.single().payload))
        val roundTrip = settingsEntry("round", rewritten)
        assertTrue(Journal.validate(listOf(roundTrip)).isEmpty())
        assertEquals(decoded, Codec.json.decodeFromString<Settings>(roundTrip.payload))
    }

    @Test fun emptyMapIsNoBudgetAndInvalidPayloadsAreRejectedByTheJournal() {
        val empty = legacyExpected().copy(weeklyMinutes = emptyMap())
        assertEquals(empty, Codec.json.decodeFromString<Settings>(Codec.json.encodeToString(empty)))
        assertNull(WeeklyBudgets.availability(empty))
        assertNull(WeeklyBudgets.consult(empty).before)
        assertTrue(Journal.validate(listOf(settingsEntry("empty", Codec.json.encodeToString(empty)))).isEmpty())
        val stored = legacyExpected().copy(weeklyMinutes = mapOf(1 to 10, 7 to 180))
        assertEquals(stored, Codec.json.decodeFromString<Settings>(Codec.json.encodeToString(stored)))
        listOf(mapOf(1 to 9), mapOf(1 to 181), mapOf(0 to 10), mapOf(8 to 30), mapOf(1 to 0), mapOf(3 to 10, 9 to 20)).forEach { bad ->
            val entry = settingsEntry("bad", Codec.json.encodeToString(legacyExpected().copy(weeklyMinutes = bad)))
            assertTrue(bad.toString(), Journal.validate(listOf(entry)).isNotEmpty())
        }
    }

    @Test fun callbacksAcceptBoundsAndRefuseWithoutChangingTheInputSettings() {
        val base = legacyExpected()
        val tooLow = WeeklyBudgets.record(base, 1, 9)
        val tooHigh = WeeklyBudgets.record(base, 7, 181)
        val badDay = WeeklyBudgets.record(base, 0, 10)
        val both = WeeklyBudgets.record(base, 8, 9)
        listOf(tooLow, tooHigh, badDay, both).forEach {
            assertFalse(it.receipt.accepted)
            assertEquals(it.receipt.before, it.receipt.after)
            assertTrue(it.receipt.reason!!.isNotBlank())
            assertSame(base, it.settings)
            assertNull(it.settings.weeklyMinutes)
        }
        assertTrue(tooLow.receipt.reason!!.contains("9"))
        assertTrue(tooHigh.receipt.reason!!.contains("181"))
        assertTrue(badDay.receipt.reason!!.contains("0"))
        val monday = WeeklyBudgets.record(base, 1, 10)
        val bothDays = WeeklyBudgets.record(monday.settings, 7, 180)
        assertTrue(monday.receipt.accepted && bothDays.receipt.accepted)
        assertNull(monday.receipt.reason)
        assertNull(monday.receipt.before)
        assertEquals(mapOf(1 to 10), monday.receipt.after)
        assertEquals(mapOf(1 to 10, 7 to 180), bothDays.settings.weeklyMinutes)
        assertEquals("dark", bothDays.settings.theme)
        assertEquals(390, bothDays.settings.easyPace)
        assertEquals("Europe/Paris", bothDays.settings.timeZoneId)
        assertEquals(setOf(1, 7), bothDays.receipt.after!!.keys)
        val same = WeeklyBudgets.record(bothDays.settings, 7, 180)
        assertTrue(same.receipt.accepted)
        assertEquals(bothDays.settings, same.settings)
        val clearedMonday = WeeklyBudgets.clearDay(bothDays.settings, 1)
        assertEquals(mapOf(7 to 180), clearedMonday.settings.weeklyMinutes)
        assertTrue(clearedMonday.receipt.accepted)
        val absent = WeeklyBudgets.clearDay(clearedMonday.settings, 3)
        assertTrue(absent.receipt.accepted)
        assertNull(absent.receipt.reason)
        assertEquals(clearedMonday.settings, absent.settings)
        assertFalse(WeeklyBudgets.clearDay(base, 8).receipt.accepted)
        assertSame(base, WeeklyBudgets.clearDay(base, 8).settings)
        val none = WeeklyBudgets.clearAll(clearedMonday.settings)
        assertTrue(none.receipt.accepted)
        assertNull(none.settings.weeklyMinutes)
        assertNull(none.receipt.after)
        assertEquals(mapOf(7 to 180), none.receipt.before)
        val already = WeeklyBudgets.clearAll(none.settings)
        assertEquals(none.settings, already.settings)
        assertNull(WeeklyBudgets.consult(already.settings).before)
        val corrupt = base.copy(weeklyMinutes = mapOf(2 to 9))
        val refused = WeeklyBudgets.record(corrupt, 4, 60)
        assertFalse(refused.receipt.accepted)
        assertSame(corrupt, refused.settings)
        assertEquals(WeeklyBudgets.INVALID_STORED, refused.receipt.reason)
        val reset = WeeklyBudgets.clearAll(corrupt)
        assertTrue(reset.receipt.accepted)
        assertNull(reset.settings.weeklyMinutes)
        assertEquals(mapOf(2 to 9), reset.receipt.before)
    }

    @Test fun directorAppliesDeclaredSettingsAndAnExplicitArgumentStillWins() {
        val tue = at("2026-11-17", "08:00")
        val historic = plan(tue, null, 3)
        val empty = plan(tue, emptyMap(), 3)
        assertEquals(signature(historic), signature(empty))
        empty.proposals.forEach { assertNull(it.declaredDayBudgetMinutes) }
        val moved = plan(tue, mapOf(2 to 20, 3 to 60), 3)
        val run = moved.proposals.single()
        assertEquals("2026-11-18 15:00", local(run.slot.startAt))
        assertEquals(60, run.declaredDayBudgetMinutes)
        assertTrue(run.proposal.plan!!.estimatedMinutes <= 60)
        assertTrue((run.proposal.request.minutes ?: Int.MAX_VALUE) <= 60)
        val facts = WeeklyBudgets.facts(moved)
        assertEquals(60, facts.proposals.single().declaredDayBudgetMinutes)
        assertNull(facts.proposals.single().dayPreference)
        assertTrue(facts.contradictions.isEmpty())
        val impossible = plan(tue, mapOf(2 to 20, 3 to 20, 4 to 20), 3)
        assertTrue(impossible.proposals.isEmpty())
        assertTrue(impossible.discarded.any { it.contains("budgets déclarés") })
        val forced = plan(tue, mapOf(4 to 60), 3, explicit = StructuredAvailability.WeeklyAvailability(mapOf(2 to 20, 3 to 20, 4 to 20)))
        assertTrue(forced.proposals.isEmpty())
        val clearedDay = WeeklyBudgets.clearDay(settings(mapOf(2 to 20, 3 to 20, 4 to 60)), 4).settings.weeklyMinutes
        val afterClear = plan(tue, clearedDay, 3)
        assertEquals("2026-11-19 15:00", local(afterClear.proposals.single().slot.startAt))
        assertNull(afterClear.proposals.single().declaredDayBudgetMinutes)
        assertEquals(45, afterClear.proposals.single().proposal.request.minutes)
        val cleared = WeeklyBudgets.clearAll(settings(mapOf(2 to 20, 4 to 60))).settings
        assertNull(cleared.weeklyMinutes)
        assertEquals(signature(historic), signature(plan(tue, cleared.weeklyMinutes, 3)))
        assertTrue(input(tue).activities.isEmpty())
        assertTrue(club().exceptions.isEmpty())
    }

    @Test fun mondayAndSundayBudgetsLeaveUndeclaredDaysUnknown() {
        val monday = at("2026-11-16", "08:00")
        val partial = plan(monday, mapOf(1 to 10, 7 to 180), 7)
        val run = partial.proposals.single()
        assertEquals("2026-11-17 15:00", local(run.slot.startAt))
        assertNull(run.declaredDayBudgetMinutes)
        assertNull(run.dayPreference)
        val onlySunday = plan(monday, (1..6).associateWith { 20 } + (7 to 180), 7)
        val sunday = onlySunday.proposals.single()
        assertEquals("2026-11-22 15:00", local(sunday.slot.startAt))
        assertEquals(180, sunday.declaredDayBudgetMinutes)
        assertTrue(sunday.proposal.plan!!.estimatedMinutes <= 180)
        assertEquals(setOf(1, 7), WeeklyBudgets.declared(mapOf(7 to 180, 1 to 10))!!.keys)
    }

    @Test fun civilDayNearMidnightUsesParisOnBothDstTransitions() {
        val windows = listOf("00:30", "02:00")
        for ((date, utcDay) in listOf("2026-10-25" to 6, "2027-03-28" to 6)) {
            val now = at(date, "00:05")
            val placed = plan(now, mapOf(6 to 20, 7 to 60), 1, windows)
            val run = placed.proposals.single()
            assertEquals("$date 00:30", local(run.slot.startAt))
            assertEquals(7, Instant.ofEpochMilli(run.slot.startAt).atZone(paris).dayOfWeek.value)
            assertEquals(utcDay, Instant.ofEpochMilli(run.slot.startAt).atZone(ZoneOffset.UTC).dayOfWeek.value)
            assertEquals(60, run.declaredDayBudgetMinutes)
            assertTrue(run.proposal.plan!!.estimatedMinutes <= 60)
            val refused = plan(now, mapOf(6 to 60, 7 to 20), 1, windows)
            assertTrue(refused.proposals.toString(), refused.proposals.isEmpty())
            assertTrue(refused.discarded.toString(), refused.discarded.any { it.contains("dimanche") && it.contains("20 min") })
        }
    }

    @Test fun contradictionsStayReadableAndStorageValidationIsUnchanged() {
        val thu = at("2026-11-19", "08:00")
        val contradictory = SportEngagement(
            "club2", "Cours synthétique", "strength", SportEngagement.Recurrence.RECURRENT,
            dayIso = 4, startMinute = 18 * 60, minutes = 60, zoneId = "Europe/Paris",
            exceptions = listOf(
                EngagementException("cx", at("2026-11-19", "00:00"), EngagementException.Kind.CANCELLED),
                EngagementException("mv", at("2026-11-19", "00:00"), EngagementException.Kind.MOVED, movedStartMinute = 18 * 60, movedDay = at("2026-11-20", "00:00")),
            ),
        )
        assertFalse(SportJournalValidation.engagement(contradictory))
        val i = input(thu, mapOf(4 to 60)).copy(settings = settings(mapOf(4 to 60), listOf("18:00", "19:00")))
        val planned = SportDirector.overview(pack, i, emptyList(), thu, engagements = listOf(contradictory), horizonDays = 2).planning!!
        val facts = WeeklyBudgets.facts(planned)
        assertEquals(planned.contradictions, facts.contradictions)
        assertTrue(facts.contradictions.isNotEmpty())
        assertTrue(planned.discarded.any { it.contains("contradictoires") })
        assertTrue(i.activities.isEmpty())
    }
}
