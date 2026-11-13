package com.programmesport

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class LoadedWalkProgramsTest {
    private val f = LoadedCarryFixture()
    private fun request(kg: Double? = 5.0, change: CarryChange = CarryChange.INITIAL, seconds: Long? = null,
        terrain: LoadedTerrain? = LoadedTerrain.FLAT, at: Long = f.now) = LoadedWalkRequest(kg, terrain, change, seconds, f.heat(at))
    private fun build(j: SelfJournal, r: LoadedWalkRequest = request(), start: Long = f.now) = LoadedWalkPrograms.build(f.pack, j, f.now, start, r)

    @Test fun loadedWalkChangesOneVariableAtATime() {
        val j = f.journal(listOf(f.walk(kg = 5.0)))
        val before = j.toString()
        val load = build(j, request(7.0, CarryChange.LOAD))
        assertNotNull(load.blockers.toString(), load.plan)
        assertEquals(3600L, load.dose!!.totalSeconds); assertEquals(7.0, load.dose!!.carriedKg, 0.0)
        val duration = build(j, request(5.0, CarryChange.DURATION, 4320))
        assertNotNull(duration.blockers.toString(), duration.plan)
        assertEquals(4320L, duration.dose!!.totalSeconds); assertEquals(5.0, duration.dose!!.carriedKg, 0.0)
        assertNull(build(j, request(7.0, CarryChange.LOAD, 4320)).plan)
        assertNull(build(j, request(7.01, CarryChange.LOAD)).plan)
        assertNull(build(j, request(5.0, CarryChange.DURATION, 4321)).plan)
        assertNull(build(j, request(5.0, CarryChange.DURATION)).plan)
        assertEquals(before, j.toString()); assertFalse(load.writes)
        assertTrue(Validator(f.pack).errors(load.plan!!, j.input.equipment).isEmpty())
    }

    @Test fun loadedWalkRespectsBodyweightCap() {
        val known = f.journal(observations = listOf(f.weight(50.0)))
        assertNotNull(build(known, request(5.0)).plan)
        assertNull(build(known, request(5.01)).plan)
        assertTrue(build(known, request(10.01)).accompanied)
        val unknown = f.journal()
        assertNotNull(build(unknown, request(5.0)).plan)
        assertNull(build(unknown, request(5.01)).plan)
        assertTrue(build(unknown, request(15.01)).accompanied)
        val practiced = listOf(f.walk(kg = 13.0))
        assertNotNull(build(f.journal(practiced), request(15.0, CarryChange.LOAD)).plan)
        assertTrue(build(f.journal(practiced), request(15.01, CarryChange.LOAD)).accompanied)
        val withKnown = f.journal(listOf(f.walk(kg = 8.0)), listOf(f.weight(50.0)))
        assertNotNull(build(withKnown, request(10.0, CarryChange.LOAD)).plan)
        assertTrue(build(withKnown, request(10.01, CarryChange.LOAD)).accompanied)
    }

    @Test fun inaccessibleHealthWeightStaysUnknownAndNoGrantOrMeasurementIsInvented() {
        val measured = f.weight(20.0, health = true)
        val withheld = f.journal(observations = listOf(measured))
        val unknown = build(withheld)
        assertNotNull(unknown.blockers.toString(), unknown.plan)
        assertTrue(unknown.notes.any { it.contains("5 kg") && it.contains("15 kg") })
        assertFalse(unknown.sources.any { it.id == measured.id })
        assertFalse(withheld.health.granted)
        val admitted = f.journal(observations = listOf(measured), access = true, grant = HealthReadGrant.window(measured.at - 1, f.now + 1))
        assertTrue(build(admitted).accompanied) // Known20kg: 20%=4kg, so5kg is above the final cap.
        assertTrue(admitted.health.granted)
    }

    @Test fun noHistoryFutureCompletionsAndStrengthCarriesNeverFabricateStartingDuration() {
        assertNull(build(f.journal(emptyList())).plan)
        val farmer = f.walk(sport = "strength", seconds = 7200, kg = 20.0).copy(sets = listOf(
            SetResult("SYNTHETIC-set", "farmer", "farmer", Block.MAIN, 1, f.now - f.day, Load(LoadKind.PAIR, 20.0), seconds = 45)))
        assertNull(build(f.journal(listOf(farmer))).plan)
        assertNull(build(f.journal(listOf(farmer.copy(id = "SYNTHETIC-suitcase", sets = farmer.sets.map { it.copy(exercise = "suitcase") })))).plan)
        val future = f.walk("SYNTHETIC-future", seconds = 7200, kg = 15.0, at = f.now + f.day)
        assertNull(build(f.journal(listOf(future))).plan)
        val short = f.walk("SYNTHETIC-short", seconds = 1200)
        assertEquals(1200L, build(f.journal(listOf(short, future))).dose!!.totalSeconds)
        assertNull(build(f.journal(listOf(f.walk(seconds = 300)))).plan) // Existing complete frame cannot fit; no extra minutes.
        val long = build(f.journal(listOf(f.walk(seconds = 10_800))))
        assertNotNull(long.blockers.toString(), long.plan)
        assertTrue(long.dose!!.totalSeconds <= 7200)
    }

    @Test fun cadenceIncludesPlannedHeadsButNeverCountsAFutureCompletionAsDemonstrated() {
        val threeDays = f.journal(listOf(f.walk(kg = 5.0, at = f.now - 3 * f.day)))
        assertNull(build(threeDays, request(change = CarryChange.MAINTAIN)).plan)
        val fourDays = f.journal(listOf(f.walk(kg = 5.0, at = f.now - 4 * f.day)))
        assertNotNull(build(fourDays, request(change = CarryChange.MAINTAIN)).plan)
        val planned = f.walk("SYNTHETIC-planned", kg = 5.0, at = f.now + 3 * f.day, state = ActivityState.PLANNED)
        val j = f.journal(listOf(f.walk(), planned))
        assertTrue(j.input.activities.none { it.id == planned.id })
        assertNull(build(j).plan)
        val futureActual = planned.copy(state = ActivityState.COMPLETED)
        assertNotNull(build(f.journal(listOf(f.walk(), futureActual))).plan)
    }

    @Test fun oneVariableBudgetIsCheckedAcrossTheDeclaredCivilIsoWeek() {
        val sunday = LoadedCarryFixture(Instant.parse("2026-11-22T12:00:00Z").toEpochMilli())
        val old = sunday.walk("SYNTHETIC-prior-week", kg = 5.0, at = sunday.now - 8 * sunday.day)
        val durationChanged = sunday.walk("SYNTHETIC-tuesday", seconds = 4320, kg = 5.0, at = sunday.now - 5 * sunday.day)
        val j = sunday.journal(listOf(old, durationChanged))
        fun proposed(start: Long) = LoadedWalkPrograms.build(sunday.pack, j, sunday.now, start,
            LoadedWalkRequest(7.0, LoadedTerrain.FLAT, CarryChange.LOAD, heat = sunday.heat(start)))
        assertNull(proposed(sunday.now).plan)
        assertNotNull(proposed(sunday.now + sunday.day).blockers.toString(), proposed(sunday.now + sunday.day).plan)
    }

    @Test fun hillyLoadedWalkNeedsTwoRevisionBoundFlatPainFreeDeclarationsAndExistingHealthAuthorization() {
        val a = f.walk("SYNTHETIC-flat-one", kg = 5.0, at = f.now - 12 * f.day)
        val b = f.walk("SYNTHETIC-flat-two", kg = 5.0, at = f.now - 6 * f.day)
        val claims = f.flatClaims(a) + f.flatClaims(b)
        val j = f.journal(listOf(a, b), claims, access = true, grant = HealthReadGrant.window(0, f.now + 1))
        val r = request(change = CarryChange.MAINTAIN, terrain = LoadedTerrain.HILLY)
        assertNotNull(build(j, r).blockers.toString(), build(j, r).plan)
        assertNull(build(j.copy(health = HealthReadGrant.revoked()), r).plan)
        val proseOnly = f.journal(listOf(a.copy(notes = "plat sans douleur"), b.copy(notes = "plat sans douleur")))
        assertNull(build(proseOnly, r).plan)
        val amended = j.copy(entries = j.entries.map { if (it.kind == "activity" && it.entity == b.id) it.copy(id = "changed-event-id") else it })
        assertNull(build(amended, r).plan)
        val falseLater = claims.last().copy(id = "SYNTHETIC-later-pain", value = 0.0, at = claims.last().at + 1000,
            source = claims.last().source.copy(at = claims.last().at + 1000))
        assertNull(build(f.journal(listOf(a, b), claims + falseLater, access = true, grant = HealthReadGrant.window(0, f.now + 1)), r).plan)
    }

    @Test fun heatPainUnknownDeclarationsAndContradictoryHeadsRemainActualRefusals() {
        val j = f.journal()
        assertNull(build(j, request(kg = null)).plan)
        assertNull(build(j, request(terrain = null)).plan)
        assertNull(build(j, request().copy(heat = null)).plan)
        assertNull(build(j, request().copy(heat = f.heat().copy(heat = LoadedHeat.STRONG))).plan)
        assertNull(build(j, request().copy(heat = f.heat(f.now + f.day))).plan)
        for (zone in listOf("dos", "hanche", "genou", "pied", "epaule")) {
            val pain = Pain("SYNTHETIC-pain", zone, "left", 1, f.now - 1000, "effort", emptySet())
            assertNull(zone, build(f.journal(pain = listOf(pain))).plan)
        }
        assertNull(build(j.copy(input = j.input.copy(live = true))).plan)
        assertNull(build(j.copy(entries = j.entries + j.entries.first())).plan)
        val conflict = f.journal(observations = listOf(f.weight(50.0), f.weight(80.0, id = "SYNTHETIC-conflict")))
        assertNull(build(conflict).plan)
    }

    @Test fun absentZoneUsesThePhoneForHeatAndTheSameCivilWeekWithoutChangingCanonicalSettings() {
        val nearBoundary = LoadedCarryFixture(Instant.parse("2026-11-23T00:30:00Z").toEpochMilli())
        val phone = ZoneId.of("Pacific/Honolulu")
        val old = nearBoundary.walk("SYNTHETIC-old", kg = 5.0, at = Instant.parse("2026-11-14T12:00:00Z").toEpochMilli())
        val changed = nearBoundary.walk("SYNTHETIC-changed", seconds = 4320, kg = 5.0,
            at = Instant.parse("2026-11-17T12:00:00Z").toEpochMilli())
        fun facts(zone: String?): SelfJournal {
            val j = nearBoundary.journal(listOf(old, changed))
            val settings = j.input.settings.copy(timeZoneId = zone)
            return j.copy(input = j.input.copy(settings = settings), entries = j.entries.map {
                if (it.kind == "settings") it.copy(payload = Codec.json.encodeToString(settings)) else it })
        }
        val j = facts(null); val before = j.toString()
        val heat = LoadedHeatSignal(Instant.ofEpochMilli(nearBoundary.now).atZone(phone).toLocalDate(), LoadedHeat.NOT_STRONG)
        val request = LoadedWalkRequest(7.0, LoadedTerrain.FLAT, CarryChange.LOAD, heat = heat)
        val report = LoadedWalkPrograms.build(nearBoundary.pack, j, nearBoundary.now, nearBoundary.now, request, phone)
        assertNull(report.plan)
        assertEquals("Cette semaine, tu as déjà changé la durée. Garde l'autre identique.", report.blockers.single())
        assertEquals(before, j.toString()); assertNull(j.input.settings.timeZoneId)
        val utc = LoadedWalkPrograms.build(nearBoundary.pack, facts("UTC"), nearBoundary.now, nearBoundary.now,
            request.copy(heat = nearBoundary.heat()), phone)
        assertNotNull(utc.blockers.toString(), utc.plan)
        assertNull(LoadedWalkPrograms.build(nearBoundary.pack, facts("invalid/zone"), nearBoundary.now, nearBoundary.now, request, phone).plan)
        val simple = f.journal().let { j ->
            val settings = j.input.settings.copy(timeZoneId = null)
            j.copy(input = j.input.copy(settings = settings), entries = j.entries.map {
                if (it.kind == "settings") it.copy(payload = Codec.json.encodeToString(settings)) else it })
        }
        val realPhoneHeat = LoadedHeatSignal(Instant.ofEpochMilli(f.now).atZone(ZoneId.systemDefault()).toLocalDate(), LoadedHeat.NOT_STRONG)
        assertNotNull(LoadedWalkPrograms.build(f.pack, simple, f.now, f.now, LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.INITIAL, heat = realPhoneHeat)).plan)
    }

    @Test fun theNextWalkingDateUsesEveryRelevantActualAndPlannedInstantRatherThanToday() {
        val actual = f.walk("SYNTHETIC-recent", kg = 5.0, at = f.now - 3 * f.day)
        val first = f.walk("SYNTHETIC-planned-one", kg = 5.0, at = f.now + 4 * f.day, state = ActivityState.PLANNED)
        val second = f.walk("SYNTHETIC-planned-two", kg = 5.0, at = f.now + 11 * f.day, state = ActivityState.PLANNED)
        val future = f.walk("SYNTHETIC-future-completed", kg = 5.0, at = f.now + 17 * f.day)
        val j = f.journal(listOf(actual, first, second, future))
        val report = build(j, request(change = CarryChange.MAINTAIN))
        assertNull(report.plan)
        assertEquals("Prochaine sortie avec sac possible le 1 décembre 2026 à 12:00.", report.blockers.single())
        assertTrue(report.sources.any { it.id == first.id }); assertTrue(report.sources.any { it.id == second.id })
        assertFalse(report.sources.any { it.id == future.id })
        val allowed = f.now + 15 * f.day
        val next = build(j, request(change = CarryChange.MAINTAIN, at = allowed), allowed)
        assertNotNull(next.blockers.toString(), next.plan)
    }

    @Test fun visibleLimitsUseTheActualCapDurationAndChosenWeekWithoutEngineFieldNames() {
        val maximum = build(f.journal(observations = listOf(f.weight(50.0))), request(11.0))
        assertEquals("Au-delà de 10 kg, fais-le avec un club ou un guide.", maximum.blockers.single())
        val fractional = build(f.journal(observations = listOf(f.weight(50.5))), request(11.0))
        assertEquals("Au-delà de 10,1 kg, fais-le avec un club ou un guide.", fractional.blockers.single())
        val duration = build(f.journal(listOf(f.walk(kg = 5.0))), request(5.0, CarryChange.DURATION))
        assertEquals("Choisis ta durée (au plus 72 min).", duration.blockers.single())
        val sunday = LoadedCarryFixture(Instant.parse("2026-11-22T12:00:00Z").toEpochMilli())
        val baseline = sunday.walk("SYNTHETIC-baseline-for-limit", kg = 5.0, at = sunday.now - 8 * sunday.day)
        val prior = sunday.walk("SYNTHETIC-last-for-limit", seconds = 4320, kg = 5.0, at = sunday.now - 5 * sunday.day)
        val longest = sunday.walk("SYNTHETIC-long-unloaded", seconds = 6600, at = sunday.now - 20 * sunday.day)
        val prompt = LoadedWalkPrograms.build(sunday.pack, sunday.journal(listOf(longest, baseline, prior)), sunday.now, sunday.now,
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.DURATION, heat = sunday.heat()))
        assertEquals("Choisis ta durée (au plus 72 min).", prompt.blockers.single())
        assertTrue(prompt.sources.any { it.id == baseline.id && it.revision == "revision-activity-${baseline.id}" })
        val planned = f.walk("SYNTHETIC-later-week", seconds = 4320, kg = 5.0,
            at = Instant.parse("2026-11-25T12:00:00Z").toEpochMilli(), state = ActivityState.PLANNED)
        val later = Instant.parse("2026-11-29T12:00:00Z").toEpochMilli()
        val report = build(f.journal(listOf(f.walk(kg = 5.0), planned)), request(7.0, CarryChange.LOAD, at = later), later)
        assertEquals("La semaine du 23 novembre 2026, tu as déjà prévu de changer la durée. Garde l'autre identique.", report.blockers.single())
        assertTrue(report.sources.any { it.id == planned.id })
        assertTrue((report.blockers + report.notes).none { "canonique" in it || "D38" in it || "Activity." in it || "fabriqu" in it })
    }
}
