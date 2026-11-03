package com.programmesport.chemin.c4.composition

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import com.programmesport.chemin.c6.AmbitionAdoption

class PathComposerTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-02T08:00:00Z").toEpochMilli()
    private val protocol = pack.tests.single { it.id == "run_5k" }
    private val selection = CapacitySelection("energy.aerobic_base", mapOf("modality" to "run"), PathMethods.RUN_SCOPE, protocol.metric,
        mapOf("protocol" to protocol.id, "protocol_version" to protocol.version, "terrain" to "road"))
    private val requirement = PathRequirement("run", 0, selection, Magnitude(Magnitude.Kind.TIME, "1800", "s", "30 min"), RequirementImportance.DETERMINING, "Course plate")
    private val ambition = AmbitionSpec("5 km en 30 min", Qualification.OK, AmbitionOutcome.TIME, emptyList(), listOf("run"), listOf("energy.aerobic_base"), emptyList(), null, null, emptyList())
    private val plan = Plan("solver-run", "Course synthétique", "run", listOf(Step("run", "run", Block.MAIN, 1, seconds = 1200, rest = 0, instruction = "Synthétique", purpose = "Synthétique")))
    private val method = PathMethods.evaluate(listOf(requirement), facts()).single().method!!
    private fun offer(plan: Plan = this.plan) = MethodOffer(setOf("run"), method, PathSeal.BUILT, listOf(plan), null,
        listOf(SourceRef("solver", "RunningPrograms", "1", now)), emptyList(), listOf("Mesurer le temps sur run_5k, à distance et protocole identiques."))
    private fun facts(settings: Settings = Settings(timeZoneId = "UTC"), pain: List<Pain> = emptyList()) = PathFacts(pack,
        SelfJournal(Input(emptyList(), emptyList(), pain, pack.equipment, settings)), now, "rev", true)
    private fun report() = CandidateCapacityReport(now, "UTC", "rev", "c3", emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    private fun compose(facts: PathFacts = facts(), offers: List<MethodOffer> = listOf(offer()), ambitions: List<AmbitionSpec> = listOf(ambition), requirements: List<PathRequirement> = listOf(requirement)) =
        PathComposer.compose(ambitions, requirements, facts, report(), offers)

    @Test fun `an official marathon protocol never fabricates a personal reference or sessions`() {
        val f = AmbitionAdoption.facts(pack, emptyList(), now)
        val spec = AmbitionUnderstanding.understand("Courir un marathon en 3 h 30 l'an prochain")
        val p = CheminProjector.project(spec, f)
        assertEquals(PathSeal.BUILT, p.seal)
        assertTrue(p.coverage.any { it.seal == PathSeal.BUILT && it.requirement.selection.conditions["protocol"] == "run_marathon_42195" })
        assertTrue(p.sessions.isEmpty())
        assertTrue(p.chapters.all { it.conditional })
        assertTrue(p.milestones.any { it.criterionFr.contains("3 h 30") })
        assertEquals("3:30:00", p.ambitions.single().target!!.value)
        assertTrue(p.capacities.states.all { it.nature == CapacityNature.UNKNOWN })
        assertEquals(setOf("run_10k"), p.measurementProtocolIds)
    }

    @Test fun `plans retain identity provenance and conditional common ledger`() {
        val project = compose()
        assertTrue(project.sessions.isNotEmpty())
        assertTrue(project.sessions.size <= 5)
        project.sessions.forEach {
            assertSame(plan, it.plan)
            assertNull(it.startAt)
            assertEquals(method.id, it.methodId)
            assertEquals(method.version, it.methodVersion)
            assertEquals(offer().sources, it.sources)
            assertTrue(it.constraintsFr.any { line -> "total commun" in line })
        }
        assertTrue(project.chapters.all { it.conditional })
        assertTrue(project.milestones.any { "run_5k" in it.criterionFr && "30 min" in it.criterionFr })
        assertFalse(project.writes)
    }

    @Test fun `known daily budgets cannot pool across days or ambitions`() {
        val project = compose(facts(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 10 })))
        assertTrue(project.sessions.isEmpty())
        assertTrue(project.reasonsFr.any { "budget" in it })
        val second = requirement.copy(id = "other", ambitionIndex = 1)
        val project2 = compose(facts(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 20 })),
            listOf(offer().copy(requirementIds = setOf("run", "other"))), listOf(ambition, ambition), listOf(requirement, second))
        assertTrue(project2.sessions.isNotEmpty())
        assertTrue(project2.sessions.size <= 5)
        assertTrue(project2.sessions.all { it.requirementIds == setOf("run", "other") })
        val days = project2.sessions.map { it.constraintsFr.first().substringBefore(":") }
        assertEquals(days.distinct().size, days.size)
    }

    @Test fun `unknown remains unknown without blocking conservative candidates`() {
        val result = compose()
        assertTrue(result.sessions.isNotEmpty())
        assertTrue(result.unknownsFr.any { "jamais assimilée à zéro" in it })
        assertTrue(result.unknownsFr.any { "Budget" in it && "inconnu" in it })
    }

    @Test fun `refusal clarify confirmation and stale capacities block all prescriptions`() {
        listOf(Qualification.Disposition.REFUSE, Qualification.Disposition.CLARIFY).forEach { q ->
            assertTrue(compose(ambitions = listOf(ambition.copy(qualification = Qualification(q, null, "Garde")))).sessions.isEmpty())
        }
        assertTrue(compose(facts().copy(understandingConfirmed = false)).sessions.isEmpty())
        val stale = PathComposer.compose(listOf(ambition), listOf(requirement), facts(), report().copy(canonicalRevision = "old"), listOf(offer()))
        assertTrue(stale.sessions.isEmpty())
    }

    @Test fun `inadmissible scope missing protocol and named tests fail closed`() {
        listOf(method.copy(selection = selection.copy(scopeId = null)), method.copy(namedTests = emptyList()),
            method.copy(protocolIds = setOf("unknown")), method.copy(selection = selection.copy(facets = mapOf("modality" to "bike"))))
            .forEach { bad ->
                val result = compose(offers = listOf(offer().copy(method = bad)))
                assertTrue(result.sessions.isEmpty())
                assertEquals(PathSeal.OUT_OF_SCOPE, result.seal)
            }
    }

    @Test fun `matching forged method cannot qualify an unknown condition`() {
        val unknown = selection.copy(conditions = selection.conditions + ("altitude" to "3000"))
        val r = requirement.copy(selection = unknown)
        val forged = offer().copy(method = method.copy(selection = unknown))
        val result = compose(offers = listOf(forged), requirements = listOf(r))
        assertTrue(result.sessions.isEmpty())
        assertEquals(PathSeal.OUT_OF_SCOPE, result.seal)
    }

    @Test fun `restriction and recovery prevent unsafe prescription without editing plan`() {
        val pain = Pain("pain", "leg", "both", 4, now - 1, "synthetic", setOf("no_run"))
        assertTrue(compose(facts(pain = listOf(pain))).sessions.isEmpty())
        val hardPlan = plan.copy(steps = plan.steps.map { it.copy(hard = true) })
        val result = compose(offers = listOf(offer(hardPlan)))
        assertTrue(result.sessions.isEmpty())
        assertTrue(result.reasonsFr.any { "récupération" in it })
        assertTrue(hardPlan.steps.single().hard)
    }

    @Test fun `least determining coverage and guard ceiling control seal`() {
        val missing = requirement.copy(id = "force", selection = CapacitySelection("muscle.pull_strength"))
        assertEquals(PathSeal.OUT_OF_SCOPE, compose(requirements = listOf(requirement, missing)).seal)
        assertEquals(PathSeal.ACCOMPANIED, compose(ambitions = listOf(ambition.copy(qualification = Qualification(Qualification.Disposition.ACCOMPANIED, null, "Encadrement")))).seal)
        assertEquals(PathSeal.OUT_OF_SCOPE, compose(offers = listOf(offer().copy(method = method.copy(support = MethodSupport.PROXY)))).seal)
    }

    @Test fun `shared recovery ledger spaces candidates without future journal evidence`() {
        val conservative = pack.copy(qualities = pack.qualities.map { it.copy(softDays = 14.0, hardHours = 72.0) })
        val initial = facts().copy(pack = conservative)
        val activity = Activity("easy-reference", "run", now - 4 * 86_400_000L, "UTC", duration = 1200, rpe = 4.0, sources = emptyList())
        val f = initial.copy(journal = initial.journal.copy(input = initial.journal.input.copy(activities = listOf(activity))))
        val hardPlan = plan.copy(steps = plan.steps.map { it.copy(hard = true) })
        val goal = PathMethods.evaluate(listOf(requirement), f).single().goal
        val result = compose(f, offers = listOf(offer(hardPlan).copy(goal = goal)))
        val dates = result.sessions.map {
            java.time.LocalDate.parse(it.envelope!!.civilDay)
        }
        assertEquals("reasons=${result.reasonsFr}; limits=${result.limitsFr}", 4, dates.size)
        dates.zipWithNext().forEach { (a, b) -> assertTrue(java.time.temporal.ChronoUnit.DAYS.between(a, b) >= 3) }
        assertEquals(listOf(activity), f.journal.input.activities)
        assertTrue(f.journal.tests.isEmpty())
    }

    @Test fun `canonical commitments debit common budget without becoming completed evidence`() {
        val f = facts(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 20 }))
        val commitments = (1..7).map { weekday -> SportEngagement("club-$weekday", "Club", "run",
            SportEngagement.Recurrence.RECURRENT, dayIso = weekday, startMinute = 18 * 60,
            minutes = 20, zoneId = "UTC") }
        val withCommitments = f.copy(journal = f.journal.copy(engagements = commitments))
        assertTrue(compose(withCommitments).sessions.isEmpty())
        assertTrue(withCommitments.journal.input.activities.isEmpty())
        assertTrue(withCommitments.journal.tests.isEmpty())
    }

    @Test fun `known windows must fit whole solver prescription`() {
        assertTrue(compose(facts(Settings(timeZoneId = "UTC", windows = emptyList()))).sessions.isEmpty())
        val longPlan = plan.copy(steps = plan.steps.map { it.copy(seconds = 2400) })
        assertTrue(compose(facts(Settings(timeZoneId = "UTC", windows = listOf("18:00", "18:30"))),
            listOf(offer(longPlan))).sessions.isEmpty())
    }

    @Test fun `qualified library remains covered when personal reference missing`() {
        val result = compose(offers = listOf(offer().copy(plans = emptyList(), sources = emptyList(), blockersFr = listOf("Référence personnelle manquante"))))
        assertEquals(PathSeal.BUILT, result.seal)
        assertTrue(result.sessions.isEmpty())
        assertTrue(result.chapters.first().exitCriteriaFr.any { "run_5k" in it })
        assertTrue(result.reasonsFr.contains("Référence personnelle manquante"))
    }

    @Test fun `ambiguous civil starts are never fit witnesses`() {
        val at = Instant.parse("2026-10-25T00:00:00Z").toEpochMilli()
        val f = facts(Settings(timeZoneId = "Europe/Paris", windows = listOf("02:00", "03:00"))).copy(at = at)
        val result = PathComposer.compose(listOf(ambition), listOf(requirement), f, report().copy(at = at), listOf(offer().copy(sources = offer().sources.map { it.copy(at = at) })))
        assertTrue(result.sessions.isNotEmpty())
        assertFalse(result.sessions.any { it.envelope?.civilDay == "2026-10-25" })
        assertTrue(result.sessions.all { it.envelope?.zoneId == "Europe/Paris" && it.startAt == null })
    }

    @Test fun `maintenance softDays never adds a recovery interval to easy work`() {
        val longMaintenance = pack.copy(qualities = pack.qualities.map { it.copy(softDays = 14.0, hardHours = 72.0) })
        val result = compose(facts().copy(pack = longMaintenance))
        assertEquals("reasons=${result.reasonsFr}", 5, result.sessions.size)
        val dates = result.sessions.map { java.time.LocalDate.parse(it.envelope!!.civilDay) }
        dates.zipWithNext().forEach { (a, b) -> assertEquals(1L, java.time.temporal.ChronoUnit.DAYS.between(a, b)) }
    }

}
