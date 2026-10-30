package com.programmesport.experience.timeline

import com.programmesport.*
import com.programmesport.experience.planning.PlanningFixture
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** Le Fil du temps : des faits datés et sourcés, des intentions distinctes, le brouillard au-delà du planning. */
class LifeTimelineTest {
    private val zone = PlanningFixture.zone
    private val now = PlanningFixture.now
    private fun at(s: String) = PlanningFixture.at(s)
    private fun act(id: String, sport: String, at: Long, duration: Long? = 3600, state: ActivityState = ActivityState.COMPLETED,
        origin: Origin = Origin.MEASURED, name: String = "Montre", distance: Double? = null, review: ReviewState = ReviewState.VERIFIED) =
        Activity(id, sport, at, zone.id, duration, distance, sources = listOf(Source(origin, name, at = at)), state = state, reviewState = review)

    @Test fun anEmptyJournalStillDrawsTodayAndThePlannedFutureWithAnHonestHeadline() {
        val input = TimelineInput(emptyList(), planning = PlanningFixture.input, nowAt = now, zone = zone)
        val scene = LifeTimeline.scene(input, TimeScale.DAYS)
        assertTrue(scene.nowIndex >= 0)
        assertEquals(LocalDate.of(2026, 10, 20), scene.buckets[scene.nowIndex].start)
        assertEquals(0, scene.summary.factCount)
        assertTrue(scene.summary.headlineFr, scene.summary.headlineFr.startsWith("Ton fil commence aujourd'hui"))
        // Judo ce soir, footing proposé demain : des intentions, jamais des faits.
        val events = scene.buckets.flatMap { it.events }
        assertTrue(events.isNotEmpty())
        assertTrue(events.none { it.nature.isFact })
        assertTrue(events.any { it.nature == Nature.PLANNED && it.lane == Lane.COMBAT })
        val run = events.single { it.nature == Nature.PROPOSED }
        assertEquals(Lane.RUN, run.lane)
        assertEquals(45 * 60L, run.seconds)
        assertTrue(run.ref is TimelineRef.ProposalRef)
        // Le jeudi annulé n'apparaît pas comme prévu.
        assertTrue(events.none { it.nature == Nature.PLANNED && it.day == LocalDate.of(2026, 10, 22) })
        assertTrue(scene.buckets.all { it.doneTotalSeconds == 0L })
    }

    // D-10 : une archive Santé seule étend le Fil, sans créer un seul fait sportif.
    @Test fun aHealthArchiveAloneExtendsTheThreadWithoutInventingAnyActivity() {
        val origin = LocalDate.of(2019, 3, 4)
        val input = TimelineInput(emptyList(), planning = PlanningFixture.input, nowAt = now, zone = zone, healthOrigin = origin)
        val scene = LifeTimeline.scene(input, TimeScale.MONTHS)
        assertFalse(scene.buckets.first().start.isAfter(origin))
        assertEquals(origin, scene.healthOrigin)
        assertNull(scene.sportSince)
        assertEquals(0, scene.summary.factCount)
        assertNull(scene.summary.yearsFr)
        assertTrue(scene.summary.headlineFr, scene.summary.headlineFr.startsWith("Ton journal sportif commence aujourd'hui · ta santé remonte au 4 mars 2019"))
        assertNotNull(scene.summary.beforeSportFr)
        assertTrue(scene.buckets.flatMap { it.events }.none { it.nature.isFact })
        val old = scene.buckets.first { it.temporal == Temporal.PAST && it.isEmpty }
        assertTrue(scene.beforeSportJournal(old))
        assertEquals(LifeTimeline.BEFORE_SPORT_FR, LifeTimeline.emptyLensFr(old, scene))
    }

    @Test fun anOlderHealthArchiveGivesTheThreadTwoOriginsButYearsOfPracticeStaySporting() {
        val first = at("2024-05-12T08:00")
        val input = TimelineInput(listOf(act("a", "run", first), act("b", "run", at("2026-10-18T08:00"))),
            nowAt = now, zone = zone, healthOrigin = LocalDate.of(2019, 1, 7))
        val scene = LifeTimeline.scene(input, TimeScale.MONTHS)
        assertTrue(scene.summary.headlineFr, scene.summary.headlineFr.startsWith("Ton fil commence en 2019 · ton journal sportif le 12 mai 2024"))
        assertEquals("2 ans de pratique", scene.summary.yearsFr)
        assertTrue(scene.summary.beforeSportFr!!.startsWith("Avant le 12 mai 2024"))
        assertEquals(LocalDate.of(2024, 5, 12), scene.sportSince)
        // Un mois vide après le premier fait sportif reste « rien d'enregistré », pas « seulement la santé ».
        val after = scene.buckets.first { it.temporal == Temporal.PAST && it.isEmpty && it.start.isAfter(LocalDate.of(2024, 6, 1)) }
        assertFalse(scene.beforeSportJournal(after))
        assertEquals(LifeTimeline.EMPTY_FR, LifeTimeline.emptyLensFr(after, scene))
    }

    @Test fun aHealthArchiveThatDoesNotPrecedeTheSportJournalOrLiesInTheFutureChangesNothing() {
        val activities = listOf(act("a", "run", at("2024-05-12T08:00")))
        val plain = LifeTimeline.scene(TimelineInput(activities, nowAt = now, zone = zone), TimeScale.MONTHS)
        listOf(LocalDate.of(2025, 2, 1), LocalDate.of(2024, 5, 12), LocalDate.of(2027, 1, 1)).forEach { origin ->
            val scene = LifeTimeline.scene(TimelineInput(activities, nowAt = now, zone = zone, healthOrigin = origin), TimeScale.MONTHS)
            assertNull(scene.healthOrigin)
            assertEquals(plain.buckets.first().start, scene.buckets.first().start)
            assertEquals(plain.summary, scene.summary)
        }
    }

    @Test fun beyondThePlanningHorizonOnlyDeadlinesRemainInTheFog() {
        val goal = Goal("g", "10 km en 50 min", null, "time", 3000.0, "s", 1.0, at("2027-04-12T09:00"), GoalStatus.ACTIVE, now, now)
        val input = TimelineInput(emptyList(), goals = listOf(goal), planning = PlanningFixture.input, nowAt = now, zone = zone)
        val scene = LifeTimeline.scene(input, TimeScale.WEEKS)
        val fog = scene.buckets.filter { it.temporal == Temporal.FOG }
        assertTrue(fog.isNotEmpty())
        assertTrue(fog.flatMap { it.events }.all { it.nature == Nature.DEADLINE })
        val deadline = fog.single { it.deadlines == 1 }
        assertTrue(deadline.contains(LocalDate.of(2027, 4, 12)))
        assertEquals(LifeTimeline.FOG_FR, LifeTimeline.emptyLensFr(fog.first { it.isEmpty }))
        assertTrue(scene.horizon == LocalDate.of(2026, 11, 2))
    }

    @Test fun severalYearsOfHistoryAggregateByLaneWithoutEverCountingAnUnknownDuration() {
        val acts = buildList {
            // Trois ans : une course hebdomadaire de 40 min depuis 2023, de la force sans durée connue.
            var d = LocalDate.of(2023, 10, 2)
            while (d.isBefore(LocalDate.of(2026, 10, 19))) {
                add(act("r-$d", "run", d.atTime(7, 0).atZone(zone).toInstant().toEpochMilli(), 2400, distance = 8000.0))
                d = d.plusWeeks(1)
            }
            add(act("s-1", "strength", at("2026-10-05T18:00"), duration = null, origin = Origin.MANUAL, name = ""))
            add(act("j-1", "martial_arts", at("2026-10-06T18:30"), 5400))
            add(act("x-1", "run", at("2026-10-07T18:30"), 1800, state = ActivityState.ABANDONED))
        }
        val input = TimelineInput(acts, nowAt = now, zone = zone)
        val months = LifeTimeline.scene(input, TimeScale.MONTHS)
        assertEquals(LocalDate.of(2023, 10, 1), months.buckets.first().start)
        val oct = months.buckets.single { it.start == LocalDate.of(2026, 10, 1) }
        assertEquals(1, oct.unknownDuration)
        assertEquals(1, oct.doneCount[Lane.STRENGTH])
        assertNull(oct.doneSeconds[Lane.STRENGTH])
        assertEquals(5400L, oct.doneSeconds[Lane.COMBAT])
        // L'abandon n'est pas un fait du journal réalisé.
        assertTrue(oct.events.none { it.id == "act-x-1" })
        assertEquals(listOf(Lane.STRENGTH, Lane.RUN, Lane.COMBAT), months.lanes)
        val summary = months.summary
        assertEquals("2 octobre 2023", summary.sinceFr)
        assertEquals("3 ans de pratique", summary.yearsFr)
        // Les ans et les jours couvrent la même histoire : rien ne se perd au changement d'échelle.
        val days = LifeTimeline.scene(input, TimeScale.DAYS)
        val years = LifeTimeline.scene(input, TimeScale.YEARS)
        listOf(days, months, years).forEach { s -> assertEquals(acts.size - 1, s.buckets.sumOf { it.factCount }) }
        assertEquals(days.buckets.sumOf { it.doneTotalSeconds }, years.buckets.sumOf { it.doneTotalSeconds })
        assertTrue(years.buckets.size < 60)
    }

    @Test fun eachFactKeepsItsProvenanceAndItsCaveat() {
        val acts = listOf(
            act("a", "run", at("2026-10-18T08:00"), 1800, origin = Origin.IMPORTED, name = "Samsung Health", review = ReviewState.TO_REVIEW),
            act("b", "strength", at("2026-10-19T18:00"), 2700, state = ActivityState.PARTIAL, origin = Origin.MANUAL, name = "Programme Sport"),
        )
        val events = LifeTimeline.events(TimelineInput(acts, nowAt = now, zone = zone))
        val a = events.single { it.id == "act-a" }
        assertEquals("Importé · Samsung Health", a.sourceFr)
        assertEquals("Import à vérifier", a.caveatFr)
        val b = events.single { it.id == "act-b" }
        assertEquals("Saisi · Programme Sport", b.sourceFr)
        assertEquals("Séance partielle", b.caveatFr)
        assertEquals(TimelineRef.ActivityRef("b"), b.ref)
    }

    @Test fun testsPainsAndTheLiveSessionAreMarkersNotVolume() {
        val test = TestResult("t1", "pushups_max", 32.0, at("2026-10-19T10:00"), warmupDone = true, respected = true)
        val pain = Pain("p1", "genou", "gauche", 3, at("2026-10-19T12:00"), "course", emptySet())
        val input = TimelineInput(emptyList(), tests = listOf(test), pains = listOf(pain), live = "live-1" to at("2026-10-20T08:45"),
            nowAt = now, zone = zone, testNameFr = { if (it == "pushups_max") "Pompes max" else it })
        val scene = LifeTimeline.scene(input, TimeScale.DAYS)
        val yesterday = scene.buckets.single { it.start == LocalDate.of(2026, 10, 19) }
        assertEquals(1, yesterday.tests); assertEquals(1, yesterday.pains)
        assertEquals(0L, yesterday.doneTotalSeconds)
        assertEquals("Pompes max", yesterday.events.first { it.nature == Nature.TEST }.titleFr)
        assertTrue(scene.buckets[scene.nowIndex].live)
        assertTrue(LifeTimeline.describeFr(scene.buckets[scene.nowIndex]).contains("maintenant"))
    }

    @Test fun lensFiguresSayWhatIsKnownAndNameWhatIsNot() {
        val acts = listOf(act("a", "run", at("2026-10-19T08:00"), 3000, distance = 10_500.0), act("b", "walk", at("2026-10-19T18:00"), null))
        val scene = LifeTimeline.scene(TimelineInput(acts, nowAt = now, zone = zone), TimeScale.DAYS)
        val b = scene.buckets.single { it.start == LocalDate.of(2026, 10, 19) }
        val figs = LifeTimeline.lensFiguresFr(b).toMap()
        assertEquals("activités", figs["2"])
        assertEquals("connues", figs["50 min"])
        assertEquals("sans durée", figs["1"])
        assertEquals("km", figs["10,5"])
        assertEquals("durée non renseignée", b.events.single { it.id == "act-b" }.detailFr)
    }
    @Test fun extendedCommitmentsDoNotExtendCoachProposalsOrFillUnknownPeriods() {
        val short=PlanningFixture.input
        val far=short.occurrences.first { !it.cancelled }.copy(startAt=at("2027-06-08T18:00"),movedTo=null)
        val long=short.copy(occurrences=short.occurrences+far,horizonDays=1096)
        val base=TimelineInput(emptyList(),planning=short,nowAt=now,zone=zone)
        val extended=base.copy(commitments=long)
        val events=LifeTimeline.events(extended)
        assertEquals(LifeTimeline.events(base).count {it.nature==Nature.PROPOSED},events.count {it.nature==Nature.PROPOSED})
        assertEquals(events.size,events.map {it.id}.distinct().size)
        assertEquals(1,events.count {it.at==far.startAt && it.nature==Nature.PLANNED})
        assertTrue(events.none {it.nature.isFact})
        for(scale in TimeScale.entries) {
            val scene=LifeTimeline.scene(extended,scale)
            val bucket=scene.buckets.single {it.contains(LocalDate.parse("2027-06-08"))}
            assertEquals(Temporal.KNOWN_FUTURE,bucket.temporal)
            assertTrue(scene.buckets.any {it.temporal==Temporal.FOG})
            assertEquals(LocalDate.of(2026,11,2),scene.horizon)
        }
    }

    @Test fun fiveYearJournalKeepsAllTwoThousandFactsAtEveryScale() {
        val today=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val first=today.minusYears(5)
        val days=java.time.temporal.ChronoUnit.DAYS.between(first,today)
        val activities=(0 until 2000).map {i ->
            act("SYNTHETIC-five-$i",if(i%2==0)"run" else "strength",
                first.plusDays(i.toLong()*days/2000).atTime(9,0).atZone(zone).toInstant().toEpochMilli(),
                duration=if(i%10==0)null else 1800,origin=Origin.MANUAL)
        }
        val input=TimelineInput(activities,nowAt=now,zone=zone)
        val eventStart=System.nanoTime()
        val events=LifeTimeline.events(input)
        println("P5_JVM_TIMELINE_EVENTS computeNanos=${System.nanoTime()-eventStart} activities=2000; shared by four scales, not Galaxy")
        for(scale in TimeScale.entries) {
            val start=System.nanoTime();val scene=LifeTimeline.scene(input,scale,events)
            val nanos=System.nanoTime()-start
            assertEquals(2000,scene.buckets.sumOf {it.factCount})
            assertEquals(200,scene.buckets.sumOf {it.unknownDuration})
            assertEquals(1800L*1800,scene.buckets.sumOf {it.doneTotalSeconds})
            println("P5_JVM_TIMELINE scale=$scale computeNanos=$nanos buckets=${scene.buckets.size} activities=2000; not Galaxy")
        }
    }

    @Test fun movedBeyondTheShortHorizonIsNeverCountedOnItsOriginalDay() {
        val short=PlanningFixture.input
        val origin=short.occurrences.first { !it.cancelled }
        val target=at("2027-02-08T18:00")
        val occurrence=origin.copy(movedTo=origin.copy(startAt=target,movedTo=null))
        val plan=short.copy(occurrences=listOf(occurrence),proposals=emptyList())
        val input=TimelineInput(emptyList(),planning=plan,commitments=plan.copy(horizonDays=1096),nowAt=now,zone=zone)
        val event=LifeTimeline.events(input).single {it.nature==Nature.PLANNED}
        assertEquals(LocalDate.parse("2027-02-08"),event.day)
        assertEquals(target,event.at)
        val scene=LifeTimeline.scene(input,TimeScale.MONTHS)
        assertEquals(1,scene.buckets.single {it.contains(event.day)}.plannedCount)
        assertTrue(scene.buckets.filterNot {it.contains(event.day)}.all {it.plannedCount==0})
    }

}
