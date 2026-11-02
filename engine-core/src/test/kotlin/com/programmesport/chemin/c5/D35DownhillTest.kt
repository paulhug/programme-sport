package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString
import java.time.Instant
import java.time.ZoneId

class D35DownhillTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-12T10:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val request = D35Downhill.Request("road", 8.0, false)
    private val context = ManualProtocolConditions("run_continuous_minutes", terrain = "road")
    private val test = TestResult("base", context.protocol, 60.0, now - 1000, true, true,
        context = "standardized", version = D35ManualProtocols.VERSION, conditions = D35ManualProtocols.benchmarkConditions(context))
    private fun <T> entry(kind: String, id: String, at: Long, payload: T, encode: (T) -> String) =
        Entry("revision-$id", id, kind, at, at, "UTC", encode(payload))
    private fun activityEntry(a: Activity) = entry("activity", a.id, a.at, a) { Codec.json.encodeToString(it) }
    private fun observationEntry(o: Observation) = entry("observation", o.id, o.at, o) { Codec.json.encodeToString(it) }
    private fun journal() = SelfJournal(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = "UTC", easyPace = 390, coachMaxMinutes = 60)),
        tests = listOf(test), entries = listOf(entry("test", test.id, test.at, test) { Codec.json.encodeToString(it) }))
    private fun build(j: SelfJournal = journal()) = RunSessionsOnDemand.downhillExposure(pack, j, now, request)
    private fun segment(p: Plan) = p.steps.single { it.id == D35Downhill.SEGMENT }
    private fun prior(seconds: Int = 600, at: Long = now - 8 * day): Activity {
        val plan = build().plan!!
        val step = segment(plan).copy(seconds = seconds)
        return Activity("prior", "run", at, "UTC", duration = 3000,
            sources = listOf(Source(Origin.MANUAL, "Séance réalisée", at = at)), targets = listOf(step),
            sets = listOf(SetResult("done", step.id, "run", Block.MAIN, 1, at + 1000, step.load,
                seconds = seconds, techniqueOk = true)))
    }
    private fun history(seconds: Int = 600, score: Double? = 2.0, grant: Boolean = true): SelfJournal {
        val a = prior(seconds)
        val j2At = a.at + 2 * day
        val o = score?.let { D35Downhill.j2Observation("j2", a.id, it, j2At, "UTC", "Vraies courbatures saisies volontairement") }
        val j = journal()
        return j.copy(input = j.input.copy(activities = listOf(a)), observations = listOfNotNull(o),
            entries = j.entries + activityEntry(a) + listOfNotNull(o?.let(::observationEntry)),
            health = if (grant) HealthReadGrant.window(0, now + 1) else HealthReadGrant.absent())
    }
    private fun requirement() = PathRequirement("downhill", 0, CapacitySelection("muscle.eccentric_tolerance",
        mapOf("modality" to "run"), D35Downhill.SCOPE, D35Downhill.METRIC, mapOf("protocol" to context.protocol,
            "protocol_version" to D35Downhill.VERSION, "terrain" to "road", "slope_percent" to "8", "technical" to "false")),
        null, RequirementImportance.DETERMINING, "Exposition descente exacte")

    @Test fun eccentricExposureSpacingAndCap() {
        val initial = build()
        assertEquals(initial.blockers.toString(), emptyList<String>(), initial.blockers)
        assertEquals(600, segment(initial.plan!!).seconds)
        val direct = RunSessionsOnDemand.build(pack, journal().input, journal().tests, now, RunSessionsOnDemand.Kind.EASY, 60).plan!!
        assertEquals(direct.steps.filter { it.block != Block.MAIN }, initial.plan!!.steps.filter { it.block != Block.MAIN })
        assertEquals(direct.steps.filter { it.block == Block.MAIN }.sumOf { it.seconds!! * it.sets },
            initial.plan!!.steps.filter { it.block == Block.MAIN }.sumOf { it.seconds!! * it.sets })
        assertEquals(Coach.estimateMinutes(direct), Coach.estimateMinutes(initial.plan!!))
        for (seconds in listOf(600, 900, 1200, 1500, 1800)) {
            val report = build(history(seconds))
            assertEquals(report.blockers.toString(), (seconds + 300).coerceAtMost(1800), segment(report.plan!!).seconds)
            assertTrue(report.sources.any { it.kind == "observation" && it.id == "j2" && it.revision == "revision-j2" })
        }
        val close = prior(at = now - 6 * day)
        val j = journal().let { it.copy(input = it.input.copy(activities = listOf(close)), entries = it.entries + activityEntry(close)) }
        assertNull(build(j).plan)
        val lateSet = prior().let { it.copy(sets = it.sets.map { set -> set.copy(at = now - 6 * day) }) }
        val late = journal().let { it.copy(input = it.input.copy(activities = listOf(lateSet)), entries = it.entries + activityEntry(lateSet)) }
        assertNull(build(late).plan) // Actual exposure time governs recovery, not the older activity start.
        val r = requirement(); val f = PathFacts(pack, journal(), now, "canonical", true)
        val offer = PathMethods.evaluate(listOf(r), f).single()
        assertEquals(listOf(initial.plan), offer.plans); assertTrue(PathMethods.admits(offer.method!!))
        assertEquals(setOf("run_continuous_minutes"), offer.method!!.protocolIds)
    }

    @Test fun absentOrWithheldJ2NeverBecomesNoSorenessAndNeverGrantsHealthAccess() {
        for (j in listOf(history(score = null), history(grant = false), history().copy(health = HealthReadGrant.revoked()),
            history().let { it.copy(input = it.input.copy(settings = it.input.settings.copy(assistantHealthAccess = false))) })) {
            val report = build(j)
            assertEquals(600, segment(report.plan!!).seconds)
            assertTrue(report.notes.any { "courbatures inconnues" in it })
            assertTrue(report.sources.none { it.kind == "observation" })
        }
        assertEquals(600, segment(build(history(score = 4.0)).plan!!).seconds)
        assertNull(build(history(score = 6.0)).plan)
        assertNull(build(history(score = 10.0)).plan)
    }

    @Test fun canonicalCorrectionsDeletionsAndMalformedLinksInvalidateProgression() {
        val j = history(); val o = j.observations.single()
        val wrong = listOf(o.copy(source = o.source.copy(recordId = "unrelated")), o.copy(unit = "rpe"),
            o.copy(value = -1.0), o.copy(at = o.at - day), o.copy(zone = "Europe/Paris"),
            o.copy(source = o.source.copy(origin = Origin.ESTIMATED)), o.copy(source = o.source.copy(dataDomain = null)))
        for (bad in wrong) {
            val changed = j.copy(observations = listOf(bad), entries = j.entries.filter { it.kind != "observation" } + observationEntry(bad))
            assertEquals(600, segment(build(changed).plan!!).seconds)
        }
        for (heads in listOf(j.entries.filter { it.kind != "observation" }, j.entries.map {
            if (it.kind == "observation") it.copy(deleted = true, payload = "") else it }, j.entries.map {
            if (it.kind == "activity") it.copy(id = "corrected-activity", recorded = now - 1000) else it })) {
            assertEquals(600, segment(build(j.copy(entries = heads)).plan!!).seconds)
        }
        val corrected = o.copy(value = 9.0)
        val stale = j.copy(entries = j.entries.filter { it.kind != "observation" } + observationEntry(corrected))
        assertEquals(600, segment(build(stale).plan!!).seconds)
        assertNull(build(stale.copy(observations = listOf(corrected))).plan)
        val conflict = o.copy(id = "j2-other", value = 9.0)
        assertNull(build(j.copy(observations = listOf(o, conflict), entries = j.entries + observationEntry(conflict))).plan)
        assertNull(build(j.copy(entries = j.entries + j.entries.first())).plan)
        assertNull(build(j.copy(entries = j.entries.map { if (it.kind == "activity") it.copy(deleted = true, payload = "") else it })).plan)
        assertTrue(runCatching { D35Downhill.j2Observation("bad", "prior", Double.NaN, now, "UTC", null) }.isFailure)
    }

    @Test fun j2UsesTheDeclaredCivilDayAcrossDstAndKeepsTheHealthTag() {
        val j = journal()
        val a = prior(at = Instant.parse("2026-10-24T10:00:00Z").toEpochMilli()).copy(zone = "Europe/Paris")
        val at = Instant.parse("2026-10-26T11:00:00Z").toEpochMilli() // 49 h later, civil J+2 through DST.
        val o = D35Downhill.j2Observation("j2-dst", a.id, 2.0, at, a.zone, "Contexte humain non parsé")
        assertEquals(Origin.MANUAL, o.source.origin); assertEquals(SourceDataDomain.HEALTH, o.source.dataDomain)
        assertEquals(a.id, o.source.recordId); assertEquals("Contexte humain non parsé", o.context)
        val dst = j.copy(input = j.input.copy(activities = listOf(a), settings = j.input.settings.copy(timeZoneId = a.zone)),
            observations = listOf(o), entries = j.entries + activityEntry(a) + observationEntry(o),
            health = HealthReadGrant.window(0, now + 1))
        assertEquals(900, segment(build(dst).plan!!).seconds)
    }

    @Test fun placementsCountPlannedExposuresOnTheActualChosenDateWithoutSimulatingRealizedWork() {
        val plan = build().plan!!
        val tomorrow = now + day
        val planned = Activity("planned", "run", tomorrow, "UTC", duration = 2700,
            sources = listOf(Source(Origin.MANUAL, "Prévue", at = now)), targets = plan.steps, state = ActivityState.PLANNED)
        val j = journal().copy(entries = journal().entries + activityEntry(planned))
        assertTrue(j.input.activities.isEmpty())
        assertTrue(D35Downhill.placementBlockers(plan, j, now, tomorrow + 3_600_000).isNotEmpty())
        assertTrue(D35Downhill.placementBlockers(plan, j, now, tomorrow + 7 * day).isEmpty())
        assertNull(build(j).plan)
        val candidate = PathSessionCandidate("candidate", "eccentric-downhill-run", D35Downhill.VERSION,
            setOf("downhill"), plan, null, emptyList(), emptyList(), emptyList())
        assertTrue(PathMethods.placementBlockers(candidate, PathFacts(pack, j, now, "revision", true), tomorrow).isNotEmpty())
        assertTrue(D35Downhill.placementBlockers(plan.copy(steps = plan.steps.map {
            if (it.id == D35Downhill.SEGMENT) it.copy(seconds = 2100) else it }), journal(), now, now).isNotEmpty())
    }

    @Test fun exactProtocolScopeBudgetAndPainRefusalsRemainHonest() {
        val j = journal()
        assertNull(build(j.copy(tests = emptyList())).plan)
        assertNull(build(j.copy(tests = listOf(test.copy(version = "future")))).plan)
        assertNull(build(j.copy(tests = listOf(test.copy(value = 5.0)))).plan)
        assertNull(build(j.copy(entries = emptyList())).plan)
        assertNull(build(j.copy(entries = j.entries.map { it.copy(payload = Codec.json.encodeToString(test.copy(value = 50.0))) })).plan)
        assertNull(build(j.copy(input = j.input.copy(settings = j.input.settings.copy(coachMaxMinutes = null)))).plan)
        assertNull(build(j.copy(input = j.input.copy(settings = j.input.settings.copy(coachMaxMinutes = 15)))).plan)
        for (zone in listOf("genou", "cuisse", "cheville", "other")) {
            val pain = Pain("p", zone, "gauche", 1, now - 1, "effort", emptySet())
            assertNull(build(j.copy(input = j.input.copy(pain = listOf(pain)))).plan)
        }
        assertNull(RunSessionsOnDemand.downhillExposure(pack, j, now, request.copy(slopePercent = 11.0)).plan)
        assertNull(RunSessionsOnDemand.downhillExposure(pack, j, now, request.copy(technical = true)).plan)
        val r = requirement(); val method = D35Downhill.descriptor(r.selection)!!
        assertFalse(PathMethods.admits(method.copy(solverId = "invented")))
        assertNull(D35Downhill.descriptor(r.selection.copy(facets = mapOf("modality" to "walk"))))
        assertNull(D35Downhill.descriptor(r.selection.copy(conditions = r.selection.conditions + ("protocol_version" to "future"))))
        val registry = PathEvidenceRegistry.read()
        assertTrue(registry.scopes.getValue(D35Downhill.SCOPE).protocolIds.isEmpty())
        assertTrue(registry.tests.values.flatMap { it.links }.none { it.scopeId == D35Downhill.SCOPE })
    }
}
