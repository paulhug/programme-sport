package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Cohérence des deux surfaces exposées par [SportDirector.overview] :
 * l'horizon glissant de [Coach.build] et le planning de 14 jours de [SportPlanner.plan].
 *
 * Données synthétiques. Ces cas verrouillent les règles déjà publiées. Ils ne
 * réalignent pas l'ordre des objectifs (identifiant, pas [Goal.priority]).
 */
class CoachPlannerCoherenceTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()

    private fun midnight(date: String): Long =
        LocalDate.parse(date).atStartOfDay(paris).toInstant().toEpochMilli()

    private fun goal(
        id: String, name: String = id, quality: String? = "run", priority: Double = 1.0,
        status: GoalStatus = GoalStatus.ACTIVE, now: Long = 0L,
    ) = Goal(
        id, name, quality, if (quality == "run") "run_5k_seconds" else "metric",
        null, "s", priority, now + 60 * day, status, now, now,
    )

    private fun settings(
        windows: List<String> = listOf("15:00", "21:00"),
        weekly: Map<Int, Int>? = null,
        availability: Map<String, String> = emptyMap(),
        coachMax: Int? = 45,
    ) = Settings(
        easyPace = 390, coachMaxMinutes = coachMax, windows = windows,
        timeZoneId = "Europe/Paris", weeklyMinutes = weekly, availability = availability,
    )

    private fun input(
        goals: List<Goal>, now: Long, activities: List<Activity> = emptyList(),
        windows: List<String> = listOf("15:00", "21:00"), weekly: Map<Int, Int>? = null,
        availability: Map<String, String> = emptyMap(), pain: List<Pain> = emptyList(),
        decisions: List<Decision> = emptyList(), declined: Boolean = false, live: Boolean = false,
        coachMax: Int? = 45,
    ) = Input(
        activities, goals, pain, pack.equipment.map { it.copy(confirmed = true) },
        settings(windows, weekly, availability, coachMax), decisions, declined, live, emptyList(),
    )

    private fun runAct(id: String, atMs: Long, state: ActivityState = ActivityState.COMPLETED, origin: Origin = Origin.MEASURED) =
        Activity(
            id = id, sport = "run", at = atMs, zone = "Europe/Paris", duration = 3_600, distanceM = 8_000.0, rpe = 5.0,
            sources = listOf(Source(origin, "synthetic-fixture", id, atMs)),
            state = state, reviewState = ReviewState.VERIFIED,
        )

    private fun club(
        id: String, label: String, iso: Int, start: Int, minutes: Int,
        exceptions: List<EngagementException> = emptyList(), sport: String = "strength",
    ) = SportEngagement(
        id, label, sport, SportEngagement.Recurrence.RECURRENT, dayIso = iso,
        startMinute = start, minutes = minutes, zoneId = "Europe/Paris", exceptions = exceptions,
    )

    private fun local(ms: Long) =
        Instant.ofEpochMilli(ms).atZone(paris).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }

    private fun localDate(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).toLocalDate()

    /** Créneaux réellement tenus : un déplacement ne confirme pas aussi l'heure d'origine. */
    private fun effective(plan: SportPlanner.Plan): List<Pair<Long, Long>> = plan.occurrences.flatMap { o ->
        val live = o.movedTo ?: o
        if (o.cancelled || live.cancelled) emptyList()
        else listOf(live.startAt to live.startAt + live.minutes * 60_000L)
    }

    private fun overlaps(a0: Long, a1: Long, b0: Long, b1: Long) = a0 < b1 && b0 < a1

    private fun hardServing(plan: Plan, goal: Goal) =
        plan.steps.any { step -> step.hard && Coach.serves(pack, plan.copy(steps = listOf(step)), goal) }

    /**
     * Surfaces présentées. Un fait non observé peut décaler d'un ulp la décroissance
     * de [Engine.replay] (un tick sans dose). Ce n'est pas une seconde séance.
     */
    private fun assertSamePresented(label: String, expected: CoachTrajectory, actual: CoachTrajectory) {
        assertEquals("$label séances", expected.sessions, actual.sessions)
        assertEquals("$label candidats", expected.candidates, actual.candidates)
        assertEquals("$label exclus", expected.excluded, actual.excluded)
        assertEquals("$label notices", expected.notices, actual.notices)
        assertEquals("$label liens", expected.relationships, actual.relationships)
        assertEquals("$label périodes", expected.periodization, actual.periodization)
        assertEquals("$label arbitrages", expected.arbitrations, actual.arbitrations)
        assertEquals("$label reprises", expected.recovery, actual.recovery)
        assertEquals("$label anatomie", expected.anatomy, actual.anatomy)
        assertEquals("$label couverture", expected.coverage, actual.coverage)
        assertEquals("$label qualités", expected.qualities.keys, actual.qualities.keys)
        expected.qualities.forEach { (id, quality) ->
            val other = actual.qualities.getValue(id)
            assertEquals("$label $id dernière", quality.last, other.last)
            assertEquals("$label $id direct", quality.directAt, other.directAt)
            assertEquals("$label $id difficile", quality.hardAt, other.hardAt)
            assertEquals("$label $id opportunités", quality.opportunities, other.opportunities)
            assertEquals("$label $id couverture", quality.coverage, other.coverage, 1e-9)
            assertEquals("$label $id fatigue", quality.fatigue, other.fatigue, 1e-9)
            assertEquals("$label $id urgence", quality.urgency, other.urgency, 1e-9)
        }
    }

    private fun planDelta(a: SportPlanner.Plan, b: SportPlanner.Plan): String = listOfNotNull(
        "propositions".takeIf { a.proposals != b.proposals },
        "écarts".takeIf { a.discarded != b.discarded },
        "refus".takeIf { a.refusals != b.refusals },
        "cours".takeIf { a.occurrences != b.occurrences },
    ).joinToString(" ; ").ifEmpty { "identiques" }

    private fun realizedIds(activities: List<Activity>) = activities
        .filter { ActivityFacts.isCompleted(it) && it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() }
        .distinctBy { it.id }
        .map { it.id }

    private fun view(world: World): SportDirector.SportOverview {
        val built = Coach.build(pack, world.input, emptyList(), world.now)
        assertEquals("Coach.build est déterministe", built, Coach.build(pack, world.input, emptyList(), world.now))
        val before = world.input
        val overview = SportDirector.overview(
            pack, world.input, emptyList(), world.now,
            engagements = world.engagements, horizonDays = world.horizon,
        )
        assertEquals("le journal n'est pas modifié", before, world.input)
        assertNull("pas de troisième séance à la demande", overview.onDemand)
        assertEquals("overview.trajectory est Coach.build, pas un second Coach", built, overview.trajectory)
        val budgets = WeeklyBudgets.availability(world.input.settings)
        if (world.engagements.isEmpty()) {
            assertNull(overview.planning)
            assertTrue(overview.notes.any { it.contains("n'est pas calculé") })
        } else {
            val direct = SportPlanner.plan(pack, world.input, world.engagements, world.now, world.horizon, budgets)
            assertEquals("overview.planning est SportPlanner.plan, pas un second planificateur", direct, overview.planning)
            assertFalse(overview.notes.any { it.contains("n'est pas calculé") })
            checkCalendar(overview.planning!!, world.engagements)
        }
        checkHorizon(overview.trajectory)
        return overview
    }

    private fun checkHorizon(t: CoachTrajectory) {
        if (t.sessions.isNotEmpty()) assertEquals("Prête à vérifier", t.sessions.first().stability)
        t.sessions.forEach {
            assertTrue(it.stability, it.stability in setOf("Prête à vérifier", "Probable", "Prévisionnelle"))
        }
        assertTrue(t.sessions.size <= 5)
    }

    private fun checkCalendar(plan: SportPlanner.Plan, engagements: List<SportEngagement>) {
        assertTrue(plan.proposals.size <= plan.examinedGoalIds.size)
        plan.examinedGoalIds.forEach { id ->
            assertTrue(plan.proposals.count { it.placedForGoalId == id } <= 1)
        }
        val days = plan.proposals.map { localDate(it.slot.startAt) }
        assertEquals("une séance complémentaire par jour", days.size, days.toSet().size)
        val busy = effective(plan)
        plan.proposals.forEach { proposed ->
            assertEquals(SessionProposalState.PROPOSED, proposed.proposal.state)
            assertTrue(proposed.placedForGoalId in plan.examinedGoalIds)
            val composed = assertNotNullPlan(proposed)
            assertTrue(
                "séance de ${composed.estimatedMinutes} min hors du créneau de ${proposed.slot.minutes} min (${local(proposed.slot.startAt)})",
                composed.estimatedMinutes <= proposed.slot.minutes,
            )
            proposed.declaredDayBudgetMinutes?.let { budget ->
                assertTrue(
                    "séance de ${composed.estimatedMinutes} min au-dessus du budget déclaré $budget (${local(proposed.slot.startAt)})",
                    composed.estimatedMinutes <= budget,
                )
            }
            val shown = Instant.ofEpochMilli(proposed.slot.startAt).atZone(paris)
            assertEquals(proposed.slot.startMinute, shown.hour * 60 + shown.minute)
            val end = proposed.slot.startAt + composed.estimatedMinutes * 60_000L
            busy.forEach { (start, stop) ->
                assertFalse(
                    "proposition ${local(proposed.slot.startAt)} (${composed.estimatedMinutes} min) chevauche un engagement tenu ${local(start)}",
                    overlaps(proposed.slot.startAt, end, start, stop),
                )
            }
        }
        plan.proposals.zipWithNext().forEach { (a, b) ->
            val aEnd = a.slot.startAt + a.proposal.plan!!.estimatedMinutes * 60_000L
            val bEnd = b.slot.startAt + b.proposal.plan!!.estimatedMinutes * 60_000L
            assertFalse(overlaps(a.slot.startAt, aEnd, b.slot.startAt, bEnd))
        }
        plan.occurrences.filter { it.cancelled }.forEach { cancelled ->
            assertTrue(busy.none { it.first == cancelled.startAt && it.second == cancelled.startAt + cancelled.minutes * 60_000L })
        }
        engagements.forEach { engagement ->
            plan.occurrences.filter { it.engagementId == engagement.id && it.movedTo == null }.forEach { occurrence ->
                val shown = Instant.ofEpochMilli(occurrence.startAt).atZone(paris)
                assertEquals(engagement.startMinute, shown.hour * 60 + shown.minute)
            }
        }
        for (i in busy.indices) for (j in i + 1 until busy.size) {
            if (overlaps(busy[i].first, busy[i].second, busy[j].first, busy[j].second)) {
                assertTrue(
                    "deux engagements se chevauchent sans conflit dit",
                    plan.refusals.any { it.goalId == null && it.facts.provenSubject == SportPlanner.PlanningRefusal.UnscopedSubject.ENGAGEMENT_CONFLICT },
                )
            }
        }
    }

    private fun assertNotNullPlan(proposed: SportPlanner.ProposedSession) =
        checkNotNull(proposed.proposal.plan) { "proposition sans séance : ${proposed.reason}" }

    private fun dump(name: String, text: String) {
        val dir = File(System.getProperty("java.io.tmpdir"), "coach-planner-coherence")
        dir.mkdirs()
        File(dir, "$name.txt").writeText(text)
    }

    private fun describe(world: World, overview: SportDirector.SportOverview): String = buildString {
        appendLine("SCÉNARIO ${world.name}")
        appendLine("now=${local(world.now)} horizon=${world.horizon} fuseau=Europe/Paris")
        appendLine("fenêtres=${world.input.settings.windows} budgetMax=${world.input.settings.coachMaxMinutes} weekly=${world.input.settings.weeklyMinutes} dispo=${world.input.settings.availability}")
        appendLine("declined=${world.input.declined} live=${world.input.live} douleur=${world.input.pain.map { it.id to it.status to it.redFlag }}")
        appendLine("objectifs=" + world.input.goals.joinToString { "${it.id}/${it.quality}/p=${it.priority}/${it.status}" })
        appendLine("activités=" + world.input.activities.joinToString { "${it.id}/${it.state}/${it.reviewState}/${it.sources.firstOrNull()?.origin}/${local(it.at)}" })
        appendLine("engagements=" + world.engagements.joinToString { "${it.id}/${it.label}/iso=${it.dayIso}/${it.startMinute}min/${it.minutes}min/ex=${it.exceptions.map { e -> e.kind }}" })
        appendLine("décisions=" + world.input.decisions.joinToString { "${it.id}/différé=${it.deferredPlan}" })
        val t = overview.trajectory
        appendLine("-- COACH --")
        if (t.sessions.isEmpty()) appendLine("(aucune séance d'horizon)")
        t.sessions.forEachIndexed { i, s ->
            appendLine("H$i ${s.stability} | ${s.intensity} | ${s.estimatedMinutes} min | ${s.priority} | ${s.plan.id} | sport=${s.plan.sport} | objectifs=${s.goals.map { it.id }} | difficile=${s.plan.steps.any { it.hard }}")
        }
        t.recovery.forEach {
            appendLine("REPRISE ${it.goal.id} | ${it.stage} | écart=${it.gapDays} | dernière=${it.lastRelevantAt?.let(::local)} | volume=${it.volumePercent} | bloqueDifficile=${it.blocksHardWork} | expositions=${it.confirmedExposures}")
            appendLine("  ${it.explanation}")
        }
        t.notices.forEach { appendLine("NOTICE $it") }
        val p = overview.planning
        appendLine("-- PLANNING --")
        if (p == null) {
            appendLine("(non calculé)")
        } else {
            appendLine("examinés=${p.examinedGoalIds}")
            p.occurrences.forEach {
                appendLine("COURS ${it.label} ${local(it.startAt)} ${it.minutes} min annulé=${it.cancelled} déplacé=${it.movedTo?.let { m -> local(m.startAt) }}")
            }
            p.proposals.forEach {
                val composed = it.proposal.plan
                appendLine("PROP ${local(it.slot.startAt)} créneau=${it.slot.minutes} min demande=${it.proposal.request.minutes} estimé=${composed?.estimatedMinutes} état=${it.proposal.state} pour=${it.placedForGoalId} budgetJour=${it.declaredDayBudgetMinutes} préférence=${it.dayPreference?.weekdays} difficile=${composed?.plan?.steps?.any { s -> s.hard }}")
                appendLine("  ${it.reason}")
            }
            p.refusals.forEach {
                appendLine("REFUS goal=${it.goalId} code=${it.code} terminal=${it.terminal} sujet=${it.facts.provenSubject} joursTenus=${it.facts.holdingGoalIds} budget=${it.facts.declaredBudgetMinutes} qualité=${it.facts.quality}")
            }
            p.discarded.forEach { appendLine("ECART $it") }
            p.unresolved.forEach { appendLine("HEURE ${it.issue} ${it.localDate} ${it.localStartMinute} ${it.subject} ${it.reason}") }
            p.contradictions.forEach { appendLine("CONTRADICTION ${it.reason}") }
        }
        overview.notes.forEach { appendLine("NOTE $it") }
        val realized = realizedIds(world.input.activities)
        val intentions = (p?.proposals?.map { "plan:${it.placedForGoalId}@${local(it.slot.startAt)}" } ?: emptyList()) +
            t.sessions.map { "coach:${it.plan.id}" }
        appendLine("DOSE réalisée=${realized} intentions=${intentions}")
        appendLine("intersection réalisée/intentions vide=${realized.intersect(intentions.toSet()).isEmpty()}")
    }

    private data class World(
        val name: String,
        val now: Long,
        val input: Input,
        val engagements: List<SportEngagement>,
        val horizon: Int = 14,
    )

    private fun run(world: World): SportDirector.SportOverview {
        val overview = view(world)
        dump(world.name, describe(world, overview))
        return overview
    }

    private val budgets = mapOf(1 to 45, 2 to 20, 3 to 20, 4 to 60, 5 to 45, 6 to 30)

    private fun goals(now: Long) = listOf(
        goal("aero", "Aérobie", "aerobic", 3.0, now = now),
        goal("course", "Course", "run", 2.0, now = now),
        goal("force", "Force", "strength", 1.0, now = now),
        goal("pause-course", "Course en pause", "run", 4.0, GoalStatus.PAUSED, now),
        goal("souplesse", "Souplesse", "mobility", 0.5, GoalStatus.MAINTAIN, now),
    )

    private fun clubs(tuesdayCancel: Boolean = false) = listOf(
        club(
            "judo-mar", "Judo club", 2, 15 * 60, 6 * 60,
            exceptions = if (tuesdayCancel) listOf(EngagementException("annule-mar", midnight("2026-11-17"), EngagementException.Kind.CANCELLED)) else emptyList(),
        ),
        club("judo-jeu", "Judo club", 4, 18 * 60 + 30, 90),
    )

    private fun baseActivities() = listOf(
        runAct("fait-course", at("2026-11-10", "18:00")),
        runAct("annulee", at("2026-11-12", "18:00"), ActivityState.CANCELLED),
        runAct("ecrite-comme-proposee", at("2026-11-16", "18:00"), ActivityState.PROPOSED),
    )

    @Test fun plusieursObjectifsClubBudgetsEtJournal() {
        val now = at("2026-11-17", "08:00")
        val world = World(
            "01-objectifs-club-budgets", now,
            input(goals(now), now, baseActivities(), weekly = budgets),
            clubs(),
        )
        val overview = run(world)
        val plan = overview.planning!!
        assertEquals(listOf("aero", "course", "force", "souplesse"), plan.examinedGoalIds)
        assertEquals(plan.examinedGoalIds, Coach.focusedGoals(world.input).map { it.id })
        assertFalse(plan.examinedGoalIds.contains("pause-course"))
        assertTrue(overview.trajectory.sessions.all { s -> s.goals.none { it.id == "pause-course" } })
        assertTrue(plan.proposals.none { it.placedForGoalId == "aero" || it.placedForGoalId == "pause-course" })
        val aero = plan.refusals.single { it.goalId == "aero" }
        assertEquals(SportPlanner.PlanningRefusal.Code.NO_COMPATIBLE_DISCIPLINE, aero.code)
        assertEquals(true, aero.terminal)
        assertTrue(plan.occurrences.any { it.engagementId == "judo-mar" && !it.cancelled && localDate(it.startAt) == LocalDate.parse("2026-11-17") })
        assertTrue(plan.proposals.none { localDate(it.slot.startAt) == LocalDate.parse("2026-11-17") })
        val course = overview.trajectory.recovery.single { it.goal.id == "course" }
        assertEquals(at("2026-11-10", "18:00"), course.lastRelevantAt)
        assertFalse(course.blocksHardWork)
        assertTrue(realizedIds(world.input.activities) == listOf("fait-course"))
        plan.proposals.forEach { proposed ->
            assertFalse(proposed.dayPreference?.evidenceActivityIds?.contains("annulee") == true)
            assertFalse(proposed.dayPreference?.evidenceActivityIds?.contains("ecrite-comme-proposee") == true)
        }
    }

    @Test fun unePropositionDeCalendrierNeDevientPasRealisee() {
        val now = at("2026-11-17", "08:00")
        val goals = listOf(goal("course", "Course", now = now))
        val engagements = listOf(club("judo", "Judo club", 4, 19 * 60, 60))
        val done = runAct("fait-course", at("2026-11-10", "18:00"))
        val base = World("02-base-realisee", now, input(goals, now, listOf(done)), engagements)
        val baseView = run(base)
        val sameDay = World(
            "02b-meme-jour", now,
            input(goals, now, listOf(runAct("matin", at("2026-11-17", "07:00")))),
            engagements,
        )
        val same = run(sameDay)
        val proposal = same.planning!!.proposals.single()
        assertEquals(LocalDate.parse("2026-11-17"), localDate(proposal.slot.startAt))
        assertEquals(at("2026-11-17", "07:00"), same.trajectory.recovery.single().lastRelevantAt)
        assertTrue(proposal.slot.startAt > at("2026-11-17", "07:00"))
        assertEquals(listOf("matin"), realizedIds(sameDay.input.activities))
        assertEquals(3_600L, sameDay.input.activities.single().duration)
        assertTrue(proposal.proposal.plan!!.estimatedMinutes > 0)
        assertNotEquals(
            sameDay.input.activities.single().duration,
            sameDay.input.activities.single().duration!! + proposal.proposal.plan!!.estimatedMinutes * 60L,
        )

        ActivityState.entries.forEach { state ->
            val copy = runAct("copie-calendrier", at("2026-11-16", "18:00"), state)
            val world = World(
                "02-etat-$state", now,
                input(goals, now, listOf(done, copy)),
                engagements,
            )
            val overview = run(world)
            val last = overview.trajectory.recovery.single().lastRelevantAt
            val preferenceIds = overview.planning!!.proposals.mapNotNull { it.dayPreference }.flatMap { it.evidenceActivityIds }
            assertFalse(preferenceIds.contains("copie-calendrier") && state != ActivityState.COMPLETED)
            assertFalse(ActivityFacts.isCompleted(copy) && state != ActivityState.COMPLETED)
            when (state) {
                ActivityState.COMPLETED -> {
                    assertTrue(ActivityFacts.isCompleted(copy))
                    assertEquals(copy.at, last)
                    assertTrue(ActivityFacts.isTrainingInput(copy))
                }
                ActivityState.PARTIAL -> {
                    assertFalse(ActivityFacts.isCompleted(copy))
                    assertTrue(ActivityFacts.isTrainingInput(copy))
                    assertEquals("PARTIAL reste une exposition de reprise, pas une séance réalisée", copy.at, last)
                    assertEquals("la préférence de jour ne prend pas le PARTIAL", baseView.planning, overview.planning)
                    assertFalse(preferenceIds.contains("copie-calendrier"))
                }
                else -> {
                    assertFalse(ActivityFacts.isCompleted(copy))
                    assertFalse(ActivityFacts.isTrainingInput(copy))
                    assertEquals(done.at, last)
                    assertSamePresented("$state", baseView.trajectory, overview.trajectory)
                    assertEquals(planDelta(baseView.planning!!, overview.planning!!), baseView.planning, overview.planning)
                }
            }
        }

        val unverified = done.copy(id = "non-verifiee", reviewState = ReviewState.TO_REVIEW, at = at("2026-11-16", "18:00"))
        val conflicted = done.copy(id = "conflit", at = at("2026-11-16", "18:00"), conflicts = mapOf("distance" to listOf(1.0, 2.0)))
        val estimated = runAct("estimee", at("2026-11-16", "18:00"), origin = Origin.ESTIMATED)
        listOf(unverified, conflicted).forEach { extra ->
            val overview = view(World("02-filtre-${extra.id}", now, input(goals, now, listOf(done, extra)), engagements))
            assertEquals(done.at, overview.trajectory.recovery.single().lastRelevantAt)
            assertEquals(baseView.planning, overview.planning)
        }
        val estimatedView = run(World("02-origine-estimee", now, input(goals, now, listOf(estimated)), engagements))
        assertEquals(estimated.at, estimatedView.trajectory.recovery.single().lastRelevantAt)
        assertTrue(estimatedView.planning!!.proposals.all { it.dayPreference == null })
        val tuesdays = listOf("2026-10-20", "2026-10-27", "2026-11-03", "2026-11-10")
        fun series(tag: String, state: ActivityState, origin: Origin) =
            tuesdays.mapIndexed { index, date -> runAct("$tag-$index", at(date, "18:00"), state, origin) }
        val measured = run(World("02-preference-mesuree", now, input(goals, now, series("m", ActivityState.COMPLETED, Origin.MEASURED)), engagements))
        val preference = measured.planning!!.proposals.single().dayPreference
        assertEquals(listOf(2), preference?.weekdays)
        assertEquals(tuesdays.indices.map { "m-$it" }, preference?.evidenceActivityIds)
        val estimatedSeries = run(World("02-preference-estimee", now, input(goals, now, series("e", ActivityState.COMPLETED, Origin.ESTIMATED)), engagements))
        assertTrue(estimatedSeries.planning!!.proposals.all { it.dayPreference == null })
        assertEquals(at("2026-11-10", "18:00"), estimatedSeries.trajectory.recovery.single().lastRelevantAt)
        val partialSeries = run(World("02-preference-partielle", now, input(goals, now, series("p", ActivityState.PARTIAL, Origin.MEASURED)), engagements))
        assertTrue(partialSeries.planning!!.proposals.all { it.dayPreference == null })
        assertEquals(at("2026-11-10", "18:00"), partialSeries.trajectory.recovery.single().lastRelevantAt)
        assertFalse(ActivityFacts.isCompleted(partialSeries.let { series("p", ActivityState.PARTIAL, Origin.MEASURED).last() }))

        val doubled = view(World("02-doublon-id", now, input(goals, now, listOf(done, done.copy())), engagements))
        assertEquals(baseView.trajectory.recovery, doubled.trajectory.recovery)
        assertEquals(baseView.trajectory.qualities, doubled.trajectory.qualities)
    }

    @Test fun annulationRefusEtExceptionNeCreentPasDeDette() {
        val now = at("2026-11-17", "08:00")
        val goals = goals(now)
        val clean = input(goals, now, weekly = budgets)
        val held = World("03-club-tenu", now, clean, clubs(false))
        val freed = World("03-club-annule", now, clean, clubs(true))
        val heldView = run(held)
        val freedView = run(freed)
        assertEquals(heldView.trajectory, freedView.trajectory)
        assertEquals(heldView.planning!!.proposals.size, freedView.planning!!.proposals.size)
        assertTrue(freedView.planning!!.proposals.size <= freedView.planning!!.examinedGoalIds.size)
        val tuesday = freedView.planning!!.occurrences.single { it.engagementId == "judo-mar" && localDate(it.startAt) == LocalDate.parse("2026-11-17") }
        assertTrue(tuesday.cancelled)
        assertTrue(heldView.planning!!.occurrences.single { it.engagementId == "judo-mar" && localDate(it.startAt) == LocalDate.parse("2026-11-17") }.cancelled.not())

        val withCancelledActivity = World(
            "03-activite-annulee", now,
            input(goals, now, listOf(runAct("seance-annulee", at("2026-11-12", "18:00"), ActivityState.CANCELLED)), weekly = budgets),
            clubs(),
        )
        val without = World("03-sans-activite", now, clean, clubs())
        val cancelledView = run(withCancelledActivity)
        val withoutView = run(without)
        assertSamePresented("activité annulée", withoutView.trajectory, cancelledView.trajectory)
        assertEquals(planDelta(withoutView.planning!!, cancelledView.planning!!), withoutView.planning, cancelledView.planning)

        val refused = World("03-repos-choisi", now, clean.copy(declined = true), clubs())
        val refusedView = run(refused)
        assertTrue(refusedView.trajectory.sessions.isEmpty())
        // Root arbitration 13/11: a declared rest is CIVIL, not a ban on the whole horizon.
        // Today stays empty; later admissible slots remain proposals, without catch-up debt.
        val restPlanning = refusedView.planning!!
        val today = localDate(now)
        assertTrue(restPlanning.proposals.none { localDate(it.slot.startAt) == today })
        assertTrue(restPlanning.proposals.any { localDate(it.slot.startAt) > today })
        assertTrue(restPlanning.proposals.all { localDate(it.slot.startAt) > today })
        assertTrue(restPlanning.proposals.size <= restPlanning.examinedGoalIds.size)
        assertTrue(restPlanning.proposals.size <= withoutView.planning!!.proposals.size)
        assertEquals(restPlanning.proposals.size, restPlanning.proposals.map { it.placedForGoalId }.distinct().size)
        assertEquals(restPlanning.proposals.size, restPlanning.proposals.map { localDate(it.slot.startAt) }.distinct().size)
        // The held club covers the entire window today, so there is no today candidate
        // to refuse. The existing cancellation opens that real window and proves the
        // structured civil-rest refusal, without attributing a fictitious refusal to the club.
        val openTodayRest = run(refused.copy(name = "03-repos-creneau-libere", engagements = clubs(true))).planning!!
        assertTrue(openTodayRest.proposals.none { localDate(it.slot.startAt) == today })
        assertTrue(openTodayRest.proposals.any { localDate(it.slot.startAt) > today })
        assertEquals(openTodayRest.proposals.size, openTodayRest.proposals.map { localDate(it.slot.startAt) }.distinct().size)
        assertTrue(openTodayRest.proposals.size <= freedView.planning!!.proposals.size)
        val restRefusals = openTodayRest.refusals.filter { it.facts.declaredRest == true }
        assertTrue(restRefusals.isNotEmpty())
        assertTrue(restRefusals.all {
            it.code == SportPlanner.PlanningRefusal.Code.OTHER && it.terminal == false &&
                it.facts.slotDay == today && it.facts.localDate == today && it.facts.zoneId == paris.id
        })
        assertTrue(refusedView.trajectory.notices.any { it.contains("rattraper") })
        // Absence of duplicate proposals is proved above from actual civil dates and goal ids;
        // a collision notice is not required when no candidate collided.

        val live = World("03-seance-en-direct", now, clean.copy(live = true), clubs())
        val liveView = run(live)
        assertTrue(liveView.trajectory.sessions.isEmpty())
        assertTrue(liveView.planning!!.proposals.isEmpty())
        assertTrue(liveView.trajectory.notices.any { it.contains("en cours") })
        assertTrue(liveView.planning!!.proposals.isEmpty())

        val first = heldView.trajectory.sessions.first().plan.id
        val deferred = World(
            "03-pas-aujourdhui", now,
            clean.copy(decisions = listOf(Decision("refus", now - 1_000, null, listOf("Pas aujourd'hui"), deferredPlan = first))),
            clubs(),
        )
        val deferredView = run(deferred)
        assertEquals(heldView.planning, deferredView.planning)
        assertTrue(deferredView.trajectory.candidates.none { it.id == first })
        assertTrue(deferredView.trajectory.sessions.none { it.plan.id == first })
        assertTrue(deferredView.trajectory.notices.any { it.contains("aucune dette") })
        assertTrue(deferredView.trajectory.sessions.size <= heldView.trajectory.sessions.size)
    }

    @Test fun budgetsEtJoursSansCreneauSontCompatibles() {
        val now = at("2026-11-17", "08:00")
        val goals = listOf(goal("course", "Course", now = now), goal("force", "Force", "strength", 1.0, now = now))
        val closed = World(
            "04-fenetres-inutilisables", now,
            input(goals, now, windows = emptyList(), weekly = budgets),
            listOf(club("judo", "Judo club", 2, 18 * 60, 90)),
        )
        val closedView = run(closed)
        assertTrue(closedView.planning!!.proposals.isEmpty())
        assertTrue(closedView.planning!!.refusals.any { it.code == SportPlanner.PlanningRefusal.Code.NO_USABLE_SLOT })
        assertTrue(closedView.trajectory.sessions.isNotEmpty())
        assertTrue(closedView.trajectory.sessions.none { it.stability == "Confirmée" })

        val paused = World(
            "04-course-en-pause", now,
            input(goals, now, weekly = budgets, availability = mapOf("run" to "paused")),
            clubs(),
        )
        val pausedView = run(paused)
        assertTrue(pausedView.trajectory.sessions.none { it.plan.sport == "run" })
        assertTrue(pausedView.planning!!.proposals.none { it.proposal.request.kind == SessionKind.RUN })
        assertTrue(pausedView.trajectory.notices.any { it.contains("La course est en pause ou indisponible dans tes préférences.") })
        val pauseRefusal = pausedView.planning!!.refusals.single { it.goalId == "course" && it.code == SportPlanner.PlanningRefusal.Code.SESSION_ON_DEMAND_REFUSED }
        assertEquals(true, pauseRefusal.terminal)
        assertTrue(pauseRefusal.facts.sessionOnDemandBlockers.orEmpty().any { it == "La course est en pause ou indisponible dans tes préférences." })

        val today = Instant.ofEpochMilli(now).atZone(paris).dayOfWeek.value
        val before = pausedView.trajectory.sessions
        val report = StructuredAvailability.filterByToday(
            pausedView.trajectory, StructuredAvailability.WeeklyAvailability(budgets), now,
        )
        assertEquals(before, pausedView.trajectory.sessions)
        val budgetToday = budgets.getValue(today)
        pausedView.trajectory.sessions.forEach { session ->
            if (session.estimatedMinutes > budgetToday) assertTrue(report.filtered.any { it.contains(session.plan.name) })
        }
        if (report.filtered.isNotEmpty()) assertTrue(report.filtered.all { it.contains("rattrap") })
    }

    @Test fun maladieRepriseEtChangementDHeure() {
        val now = at("2026-11-17", "08:00")
        val goals = listOf(goal("course", "Course", now = now))
        val engagements = listOf(club("judo", "Judo club", 4, 19 * 60, 60))
        val illness = World(
            "05-maladie", now,
            input(goals, now, pain = listOf(Pain("alerte", "poitrine", "bilateral", 8, now, "effort", setOf("zone"), redFlag = true))),
            engagements,
        )
        val ill = run(illness)
        assertTrue(ill.trajectory.sessions.isEmpty())
        assertTrue(ill.planning!!.proposals.isEmpty())
        assertTrue(ill.trajectory.notices.any { it.contains("évaluation médicale") })
        assertTrue(ill.planning!!.refusals.all { it.terminal == true && it.code == SportPlanner.PlanningRefusal.Code.SESSION_ON_DEMAND_REFUSED })

        val recentAt = at("2026-11-15", "08:00")
        val returnAt = at("2026-11-01", "08:00")
        val recent = World("05-continuite", now, input(goals, now, listOf(runAct("recent", recentAt))), engagements)
        val back = World(
            "05-reprise", now,
            input(
                goals, now, listOf(runAct("ancien", returnAt)),
                pain = listOf(Pain("guéri", "genou", "bilateral", 6, returnAt, "effort", setOf("zone"), status = "resolved", redFlag = true)),
            ),
            engagements,
        )
        val recentView = run(recent)
        val backView = run(back)
        val recovery = backView.trajectory.recovery.single()
        assertEquals(16, recovery.gapDays)
        assertTrue(recovery.blocksHardWork)
        assertEquals(70, recovery.volumePercent)
        assertTrue(recovery.explanation.contains("sans rattrapage"))
        assertFalse(recentView.trajectory.recovery.single().blocksHardWork)
        assertTrue(backView.planning!!.proposals.size <= recentView.planning!!.proposals.size)
        assertTrue(backView.trajectory.sessions.none { hardServing(it.plan, goals.single()) })
        assertTrue(backView.planning!!.proposals.none { hardServing(it.proposal.plan!!.plan, goals.single()) })
        assertTrue(backView.trajectory.sessions.size <= recentView.trajectory.sessions.size)

        dst("06-automne", "2026-10-24", "2026-10-25", CivilInstant.Issue.AMBIGUOUS)
        dst("06-printemps", "2027-03-27", "2027-03-28", CivilInstant.Issue.NONEXISTENT)
        gapAcrossTransition("06-ecart-automne", "2026-10-26", "2026-10-19", 7, true)
        gapAcrossTransition("06-ecart-printemps", "2027-03-29", "2027-03-22", 6, false)
    }

    private fun dst(name: String, nowDate: String, sunday: String, issue: CivilInstant.Issue) {
        val now = at(nowDate, "09:00")
        val goals = listOf(goal("course", "Course", now = now), goal("force", "Force", "strength", now = now))
        val world = World(
            name, now,
            input(goals, now, windows = listOf("15:00", "21:00"), weekly = mapOf(7 to 40, 1 to 45)),
            listOf(
                club("soir", "Natation club", 7, 18 * 60, 60, sport = "swim"),
                club("nuit", "Cours ambigu", 7, 2 * 60 + 30, 45, sport = "mobility"),
            ),
        )
        val overview = run(world)
        val plan = overview.planning!!
        val evening = plan.occurrences.single { it.engagementId == "soir" && localDate(it.startAt) == LocalDate.parse(sunday) }
        assertEquals("$sunday 18:00", local(evening.startAt))
        assertTrue(plan.occurrences.none { it.engagementId == "nuit" && localDate(it.startAt) == LocalDate.parse(sunday) })
        val unresolved = plan.unresolved.single { it.engagementId == "nuit" && it.localDate == LocalDate.parse(sunday) }
        assertEquals(issue, unresolved.issue)
        assertTrue(plan.proposals.none { it.slot.startMinute == 2 * 60 + 30 })
        assertTrue(plan.refusals.any { it.goalId == null && it.facts.provenSubject == SportPlanner.PlanningRefusal.UnscopedSubject.CIVIL_TIME_UNRESOLVED })
        plan.proposals.forEach { proposed ->
            val end = proposed.slot.startAt + proposed.proposal.plan!!.estimatedMinutes * 60_000L
            assertFalse(overlaps(proposed.slot.startAt, end, evening.startAt, evening.startAt + evening.minutes * 60_000L))
        }
    }

    private fun gapAcrossTransition(name: String, nowDate: String, lastDate: String, epochDays: Int, blocks: Boolean) {
        val now = at(nowDate, "09:00")
        val last = at(lastDate, "09:00")
        assertEquals(7, ChronoUnit.DAYS.between(LocalDate.parse(lastDate), LocalDate.parse(nowDate)))
        assertEquals(epochDays.toLong(), (now - last) / day)
        val goals = listOf(goal("course", "Course", now = now))
        val world = World(
            name, now,
            input(goals, now, listOf(runAct("dernier", last))),
            listOf(club("judo", "Judo club", 2, 19 * 60, 60)),
        )
        val overview = run(world)
        val recovery = overview.trajectory.recovery.single()
        assertEquals(epochDays, recovery.gapDays)
        assertEquals(blocks, recovery.blocksHardWork)
        assertTrue(overview.planning!!.proposals.none { hardServing(it.proposal.plan!!.plan, goals.single()) } || !blocks)
        if (blocks) assertTrue(overview.planning!!.proposals.none { hardServing(it.proposal.plan!!.plan, goals.single()) })
        if (blocks) assertTrue(overview.trajectory.sessions.none { hardServing(it.plan, goals.single()) })
    }

    @Test fun ordreParIdentifiantSignaleEtNonCorrige() {
        val now = at("2026-11-17", "08:00")
        val goals = listOf(
            goal("zzz", "Zed", "run", 9.0, now = now),
            goal("aaa", "Aaa", "strength", 0.1, now = now),
        )
        val morning = club("matin", "Footing club", 1, 8 * 60, 60, sport = "run")
        val oneDay = World(
            "07-priorite-un-jour", now,
            input(goals, now, windows = listOf("15:00", "15:30")),
            listOf(morning), 1,
        )
        val overview = run(oneDay)
        val plan = overview.planning!!
        assertEquals(listOf("aaa", "zzz"), plan.examinedGoalIds)
        assertEquals(listOf("zzz", "aaa"), goals.sortedByDescending { it.priority }.map { it.id })
        val placed = plan.proposals.single()
        assertEquals("aaa", placed.placedForGoalId)
        assertEquals(15 * 60, placed.slot.startMinute)
        assertEquals(23, placed.proposal.plan!!.estimatedMinutes)
        assertEquals(LocalDate.parse("2026-11-17"), localDate(placed.slot.startAt))
        val refused = plan.refusals.single { it.goalId == "zzz" }
        assertEquals(SportPlanner.PlanningRefusal.Code.NO_USABLE_SLOT, refused.code)
        assertEquals(true, refused.terminal)
        assertEquals(listOf("aaa"), refused.facts.holdingGoalIds)
        val coachFirst = overview.trajectory.sessions.first()
        assertTrue(
            "le Coach suit la priorité et non l'identifiant : ${coachFirst.plan.id} sert ${coachFirst.goals.map { it.id }}",
            coachFirst.goals.any { it.id == "zzz" } && coachFirst.goals.none { it.id == "aaa" },
        )

        val twoWeeks = World(
            "07-priorite-quatorze-jours", now,
            input(goals, now, windows = listOf("15:00", "15:30")),
            listOf(morning), 14,
        )
        val long = run(twoWeeks)
        assertEquals(listOf("aaa", "zzz"), long.planning!!.examinedGoalIds)
        assertEquals(listOf("aaa", "zzz"), long.planning!!.proposals.map { it.placedForGoalId })
        assertEquals("zzz", long.trajectory.sessions.first().goals.single().id)
    }

    @Test fun engagementsQuiSeChevauchentSontDits() {
        val now = at("2026-11-17", "08:00")
        val world = World(
            "08-conflit-club", now,
            input(listOf(goal("course", "Course", now = now)), now),
            listOf(
                club("judo", "Judo", 3, 18 * 60, 90),
                club("yoga", "Yoga", 3, 19 * 60, 60, sport = "mobility"),
            ),
        )
        val overview = run(world)
        val plan = overview.planning!!
        assertTrue(plan.occurrences.count { it.engagementId == "judo" } >= 1)
        assertTrue(plan.occurrences.count { it.engagementId == "yoga" } >= 1)
        assertTrue(plan.discarded.any { it.contains("Conflit de créneaux") && it.contains("Judo") && it.contains("Yoga") })
        assertTrue(plan.refusals.any { it.goalId == null && it.facts.provenSubject == SportPlanner.PlanningRefusal.UnscopedSubject.ENGAGEMENT_CONFLICT })
        assertTrue(plan.proposals.none { it.proposal.state != SessionProposalState.PROPOSED })
    }

    @Test fun sansEngagementLePlanningNEstPasUneSecondeTrajectoire() {
        val now = at("2026-11-17", "08:00")
        val world = World("09-sans-engagement", now, input(listOf(goal("course", "Course", now = now)), now, weekly = budgets), emptyList())
        val overview = run(world)
        assertNull(overview.planning)
        assertTrue(overview.trajectory.sessions.isNotEmpty())
    }
}
