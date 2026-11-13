package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.HeldPathPlacement
import com.programmesport.chemin.c7.JournalFingerprint
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Real C2/C4/C6/C7 boundaries over synthetic current canonical heads, no Health grant. */
class D38LoadedIntegrationTest {
    private val pack = ContentPack.load()
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val phrase = "Finir la Diagonale des Fous et m'entraîner la nuit"
    private val spec = AmbitionUnderstanding.understand(phrase)
    private val requirements = CheminProjector.requirements(listOf(spec), pack)
    private val ultra = requirements.single { it.selection.capacityId == "energy.ultra_endurance" }
    private val loaded = requirements.single { it.selection.capacityId == "terrain.loaded_carry_endurance" }
    private val ultraChoice = AmbitionProtocolChoice(ultra.id, conditions = mapOf("scope_id" to UltraRunning.SCOPE,
        "cycle_start" to "2026-10-26", "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false",
        "fatigue_current_week" to "false", "race_distance_m" to "165000", "race_duration_hours" to null))
    private val walkFields = mapOf("scope_id" to D38LoadedMethods.WALK_SCOPE, "carried_kg" to "5",
        "terrain" to "FLAT", "change" to "INITIAL", "duration_minutes" to "60",
        "for_civil_day" to "2026-10-26", "heat" to "NOT_STRONG")
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 180,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
    private val activities = listOf(Triple("prior-long-a", 7, 90), Triple("prior-long-b", 4, 90),
        Triple("prior-easy-a", 5, 60), Triple("prior-easy-b", 1, 60), Triple("support-a", -1, 60),
        Triple("support-b", -2, 60), Triple("support-c", -3, 60)).map { (id, ago, minutes) ->
        Activity("SYNTHETIC-$id", "run", at - ago * day, "UTC", duration = minutes * 60L, rpe = 3.0,
            sources = emptyList(), state = if (ago < 0) ActivityState.PLANNED else ActivityState.COMPLETED)
    } + Activity("SYNTHETIC-walk", "walk", at - 8 * day, "UTC", duration = 3600, sources = emptyList())
    private fun activityHead(a: Activity) = Entry("revision-${a.id}", a.id, "activity", a.at, at - 100,
        "UTC", Codec.json.encodeToString(a))
    private val otherHeads = activities.map(::activityHead) + Entry("revision-settings", "preferences", "settings",
        at - 1000, at - 100, "UTC", Codec.json.encodeToString(settings)) + pack.equipment.map { item ->
        Entry("revision-${item.id}", item.id, "equipment", at - 1000, at - 100, "UTC",
            Codec.json.encodeToString(item.copy(confirmed = true)))
    }
    private fun goal(choices: List<AmbitionProtocolChoice>, deadline: Long? = at + 30 * day) =
        Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null, "", 1.0,
            deadline, GoalStatus.ACTIVE, at - 1000, at - 1000,
            ambitionConfiguration = AmbitionProtocols.configure(phrase, pack, choices))
    private fun head(g: Goal, id: String = "revision-goal", recorded: Long = at - 100) =
        Entry(id, g.id, "goal", g.created, recorded, "UTC", Codec.json.encodeToString(g))
    private fun facts(g: Goal, now: Long = at, row: Entry = head(g), others: List<Entry> = otherHeads) =
        AmbitionAdoption.facts(pack, others + row, now)
    private fun project(g: Goal, f: PathFacts = facts(g)) = CheminProjector.project(spec, f, AmbitionProtocols.selections(g, f))
    private fun walkGoal(conditions: Map<String, String?> = walkFields) =
        goal(listOf(ultraChoice, AmbitionProtocolChoice(loaded.id, conditions = conditions)))
    private fun walk(p: PathProject) = p.sessions.single { it.methodId == D38LoadedMethods.WALK_METHOD }
    private fun ready(p: PathProject, f: PathFacts, c: PathSessionCandidate): PathPlacement.Review {
        val result = PathPlacement.prepare(p, f, c.id, PathPlacement.Choice(LocalDate.parse(c.envelope!!.civilDay),
            LocalTime.of(16, 17), "UTC", f.at), f.journal.entries.map { it.id }.sorted())
        assertTrue(result.toString(), result is PathPlacement.Result.Ready)
        return (result as PathPlacement.Result.Ready).review
    }

    @Test fun explicitWalkUsesTheQualifiedDoseAndOnlyItsDeclaredDayThenReplaysAfterTheClockAdvances() {
        val g = walkGoal()
        val f = facts(g)
        val p = project(g, f)
        val c = walk(p)
        assertEquals(1, p.sessions.count { it.methodId == D38LoadedMethods.WALK_METHOD })
        assertEquals("2026-10-26", c.envelope!!.civilDay)
        assertEquals(5.0, c.carriedKg!!, 0.0)
        val direct = LoadedWalkPrograms.build(pack, f.journal, at, at,
            LoadedWalkRequest(5.0, LoadedTerrain.FLAT, CarryChange.INITIAL, 3600,
                LoadedHeatSignal(LocalDate.parse("2026-10-26"), LoadedHeat.NOT_STRONG))).plan!!
        assertEquals(direct.copy(id = c.plan.id, steps = direct.steps.mapIndexed { index, s -> s.copy(id = c.plan.steps[index].id) }), c.plan)
        assertTrue(c.plan.steps.all { it.load.kind == LoadKind.BODYWEIGHT })
        assertTrue(PathPrescriptionCritic.violations(p, f).toString(), PathPrescriptionCritic.violations(p, f).isEmpty())
        val placement = ready(p, f, c)
        assertEquals(5.0, placement.adoption.activities.single().carriedKg!!, 0.0)
        assertTrue(D38LoadedMethods.requiresPlacementReplay(placement.adoption.activities))
        val later = facts(g, at + 3)
        assertEquals(c, walk(project(g, later)))
        assertTrue(D38LoadedMethods.replayPlacement(placement, later, f.journal.entries.map { it.id }.sorted(),
            AmbitionProtocols::selections).toString(), D38LoadedMethods.replayPlacement(placement, later,
            f.journal.entries.map { it.id }.sorted(), AmbitionProtocols::selections).isEmpty())
        assertFalse(f.journal.health.granted)
        assertTrue(f.journal.observations.isEmpty())
    }

    @Test fun noBagUnknownHeatOrUnavailableWalkReferenceProducesNoLoadedPrescription() {
        listOf(walkFields + ("carried_kg" to null), walkFields + ("heat" to "UNKNOWN"),
            walkFields + ("terrain" to null), walkFields + ("change" to null)).forEach { conditions ->
            val g = walkGoal(conditions)
            assertFalse(project(g).sessions.any { it.methodId == D38LoadedMethods.WALK_METHOD })
        }
        val g = walkGoal()
        val noWalk = otherHeads.filterNot { it.kind == "activity" && it.entity == "SYNTHETIC-walk" }
        assertFalse(project(g, facts(g, others = noWalk)).sessions.any { it.methodId == D38LoadedMethods.WALK_METHOD })
        assertEquals(90L, D38LoadedMethods.minutesToSeconds("1,5"))
        assertNull(D38LoadedMethods.minutesToSeconds("0,001"))
        assertNull(D38LoadedMethods.minutesToSeconds("1e6"))
    }

    @Test fun walkHeldMetadataKeepsItsExactMassAndImmutableWitnessWhileAChangedBagIsRejected() {
        val g = walkGoal()
        val old = head(g)
        val f = facts(g)
        val p = project(g, f)
        val held = HeldPathCodec.capture(p, f.journal, pack, at, HeldPathDecision("SYNTHETIC-decision",
            "SYNTHETIC-proposal", PathDecision.ADOPT, at, JournalFingerprint.of(f.journal),
            AmbitionProtocols.packFingerprint(pack), "Adoption volontaire synthétique."))
        assertEquals(p, HeldPathCodec.readProject(held))
        val adopted = g.copy(heldPath = held)
        val later = facts(adopted, at + 10, head(adopted, "revision-held", at + 5))
        val fresh = project(adopted, later)
        val allowed = HeldPathPlacement.review(p, HeldPathCodec.readBefore(held, otherHeads + old), fresh,
            later, held.packFingerprint, held, otherHeads + old)
        assertTrue(allowed.reasonsFr.toString(), allowed.candidates.any { it.methodId == D38LoadedMethods.WALK_METHOD })
        val forged = fresh.copy(sessions = fresh.sessions.map { if (it.methodId == D38LoadedMethods.WALK_METHOD) it.copy(carriedKg = 1.0) else it })
        assertTrue(PathPrescriptionCritic.violations(forged, later).isNotEmpty())
        assertTrue(HeldPathPlacement.review(p, HeldPathCodec.readBefore(held, otherHeads + old), forged,
            later, held.packFingerprint, held, otherHeads + old).candidates.isEmpty())
        val newBag = walkGoal(walkFields + ("carried_kg" to "4"))
        assertTrue(D38LoadedMethods.placementBlockers(walk(fresh), facts(newBag), at + 3_600_000).isNotEmpty())
    }

    private data class Kit(val goal: Goal, val facts: PathFacts, val base: PathSessionCandidate, val project: PathProject)
    private fun kit(deadline: Long? = at + 30 * day): Kit {
        val before = goal(listOf(ultraChoice), deadline)
        val beforeFacts = facts(before)
        val base = project(before, beforeFacts).sessions.single { it.methodId == UltraRunning.METHOD }
        val option = D38LoadedProjection.options(before, beforeFacts).single { it.candidateId == base.id }
        val fields = mapOf("scope_id" to D38LoadedMethods.KIT_SCOPE, "carried_kg" to "2,5",
            "for_civil_day" to option.envelope.civilDay, "heat" to "NOT_STRONG", "candidate_id" to option.candidateId,
            "base_plan_id" to option.planId, "base_hash" to option.baseHash)
        val g = goal(listOf(ultraChoice, AmbitionProtocolChoice(loaded.id, conditions = fields)), deadline)
        val f = facts(g)
        return Kit(g, f, base, project(g, f))
    }

    @Test fun actualKitAnnotatesOneExistingUltraWithoutAnotherRunAndRereadsCadenceAtPlacement() {
        val k = kit()
        val c = k.project.sessions.single { it.methodId == UltraRunning.METHOD }
        assertEquals(k.base.plan, c.plan)
        assertEquals(k.base.envelope, c.envelope)
        assertEquals(k.base.id, c.id)
        assertEquals(2.5, c.carriedKg!!, 0.0)
        assertEquals(1, k.project.sessions.count { it.carriedKg != null })
        val placement = ready(k.project, k.facts, c)
        assertEquals(c.plan.steps, placement.adoption.activities.single().targets)
        assertEquals(2.5, placement.adoption.activities.single().carriedKg!!, 0.0)
        assertTrue(D38LoadedMethods.replayPlacement(placement, facts(k.goal, at + 3),
            k.facts.journal.entries.map { it.id }.sorted(), AmbitionProtocols::selections).isEmpty())
        val priorLoaded = Activity("SYNTHETIC-kit-earlier", "run", at - day, "UTC", duration = 3600,
            carriedKg = 2.5, sources = emptyList())
        val changed = facts(k.goal, others = otherHeads + activityHead(priorLoaded))
        assertFalse(project(k.goal, changed).sessions.any { it.carriedKg != null })
        assertTrue(D38LoadedMethods.replayPlacement(placement, changed,
            changed.journal.entries.map { it.id }.sorted(), AmbitionProtocols::selections).isNotEmpty())
    }

    @Test fun kitCannotCopyAnAbsentOrDistantDeadlineAndMassTamperingNeverPassesTheCritic() {
        listOf(null, at + 84 * day, at - 1).forEach { deadline ->
            val k = kit(deadline)
            assertFalse(k.project.sessions.any { it.carriedKg != null })
        }
        val k = kit()
        val forged = k.project.copy(sessions = k.project.sessions.map { it.copy(carriedKg = 9.0) })
        assertTrue(PathPrescriptionCritic.violations(forged, k.facts).isNotEmpty())
        val unadorned = k.project.copy(sessions = k.project.sessions.map { it.copy(carriedKg = null) })
        assertTrue(PathPrescriptionCritic.violations(unadorned, k.facts).isNotEmpty())
        val unconfigured = goal(listOf(ultraChoice))
        val plainFacts = facts(unconfigured)
        val plain = project(unconfigured, plainFacts)
        assertTrue(PathPrescriptionCritic.violations(plain.copy(sessions = plain.sessions.map { it.copy(carriedKg = 1.0) }), plainFacts).isNotEmpty())
    }

    @Test fun legacyPracticeHashStaysIdenticalWhenMassIsUnknownAndEachKnownMassRequiresItsOwnReview() {
        val k = kit()
        val candidate = k.base
        val legacy = AssistantGateway.digest(Codec.json.encodeToString(listOf(candidate.id, candidate.methodId,
            candidate.methodVersion, Codec.json.encodeToString(candidate.plan), candidate.envelope!!.civilDay,
            candidate.envelope.zoneId, candidate.envelope.estimatedMinutes.toString(),
            candidate.envelope.declaredBudgetMinutes?.toString().orEmpty(), candidate.envelope.committedMinutes.toString()))
            .toByteArray(Charsets.UTF_8))
        assertEquals(legacy, D37PracticeProjection.baseHash(candidate))
        assertNotEquals(legacy, D37PracticeProjection.baseHash(candidate.copy(carriedKg = 2.0)))
        assertNotEquals(D37PracticeProjection.baseHash(candidate.copy(carriedKg = 2.0)),
            D37PracticeProjection.baseHash(candidate.copy(carriedKg = 2.5)))
    }

    @Test fun markerAdoptionCannotEscapeWithAnOrdinaryReviewAndThePlacedMassMustMatch() {
        val g = walkGoal()
        val f = facts(g)
        val p = project(g, f)
        val c = walk(p)
        val review = ready(p, f, c)
        val ordinary = review.copy(candidate = c.copy(methodId = "running-flat", methodVersion = "forged", carriedKg = null))
        assertTrue(D38LoadedMethods.replayPlacement(ordinary, f, f.journal.entries.map { it.id }.sorted(),
            AmbitionProtocols::selections).isNotEmpty())
        val changedActivity = review.adoption.activities.single().copy(carriedKg = 1.0)
        val forged = review.copy(adoption = WeekAdoption.issued(listOf(changedActivity), review.adoption.journalRevisions,
            review.adoption.from, review.adoption.until, review.adoption.reasons))
        assertTrue(D38LoadedMethods.replayPlacement(forged, f, f.journal.entries.map { it.id }.sorted(),
            AmbitionProtocols::selections).isNotEmpty())
    }

    @Test fun futureCanonicalIntentionConstrainsWalkingCadenceAndNeverBecomesItsReference() {
        val g = walkGoal()
        val f = facts(g)
        val p = project(g, f)
        val review = ready(p, f, walk(p))
        val intention = Activity("SYNTHETIC-future-loaded", "ruck", at + 2 * day, "UTC", duration = 3600,
            carriedKg = 5.0, sources = emptyList(), state = ActivityState.PLANNED)
        val changed = facts(g, others = otherHeads + activityHead(intention))
        assertFalse(changed.journal.input.activities.any { it.id == intention.id })
        assertFalse(project(g, changed).sessions.any { it.methodId == D38LoadedMethods.WALK_METHOD })
        assertTrue(D38LoadedMethods.replayPlacement(review, changed, changed.journal.entries.map { it.id }.sorted(),
            AmbitionProtocols::selections).isNotEmpty())
        val noReference = facts(g, others = otherHeads.filterNot { it.entity == "SYNTHETIC-walk" } + activityHead(intention))
        assertFalse(project(g, noReference).sessions.any { it.methodId == D38LoadedMethods.WALK_METHOD })
    }

    @Test fun ultraWithKnownRaceKitCanReceiveNightPracticeOnlyWithTheExactMassBoundChoiceAndHeldWitnesses() {
        val k = kit()
        val loaded = k.project.sessions.single { it.carriedKg != null }
        val night = requirements.single { it.selection.capacityId == "terrain.night" }
        val date = LocalDate.parse(loaded.envelope!!.civilDay)
        val start = date.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli()
        val practice = D37PracticeDeclaration.nightChoice(night.id, loaded, NightRehearsal.Request(start, "UTC",
            "SYNTHETIC-known-public-loop", date, true, NightRehearsal.Checklist(true, true, true, true),
            NightRehearsal.Fatigue.UNKNOWN), at)
        val g = k.goal.copy(ambitionConfiguration = AmbitionProtocols.configure(phrase, pack,
            k.goal.ambitionConfiguration!!.choices + practice), modified = at + 1)
        val entry = head(g, "revision-night-kit", at + 2)
        val f = facts(g, at + 3, entry).copy(practiceRuntime = D37PracticeRuntime(
            "SYNTHETIC-sleep-not-read", at + 3, D37PracticeRuntime.Mode.NOT_READ))
        val p = project(g, f)
        val candidate = p.sessions.single { it.carriedKg != null }
        assertEquals(2.5, candidate.carriedKg!!, 0.0)
        assertEquals(loaded.envelope, candidate.envelope)
        assertTrue(candidate.plan.steps.any { D37PracticeMarkers.read(it.id)?.kind == D37PracticeMarkers.Kind.NIGHT_REHEARSAL })
        val placement = PathPlacement.prepare(p, f, candidate.id, PathPlacement.Choice(date, LocalTime.of(20, 17), "UTC", f.at),
            f.journal.entries.map { it.id }.sorted())
        assertTrue(placement.toString(), placement is PathPlacement.Result.Ready)
        val review = (placement as PathPlacement.Result.Ready).review
        listOf(D41UltraMethods.replayPlacement(review, f, f.journal.entries.map { it.id }.sorted(), AmbitionProtocols::selections),
            D37PracticeProjection.replayPlacement(review, f, f.journal.entries.map { it.id }.sorted(), AmbitionProtocols::selections),
            D38LoadedMethods.replayPlacement(review, f, f.journal.entries.map { it.id }.sorted(), AmbitionProtocols::selections)).forEach {
            assertTrue(it.toString(), it.isEmpty())
        }
        val held = HeldPathCodec.capture(p, f.journal, pack, f.at, HeldPathDecision("SYNTHETIC-kit-night-held",
            "SYNTHETIC-kit-night-proposal", PathDecision.ADOPT, f.at, JournalFingerprint.of(f.journal),
            AmbitionProtocols.packFingerprint(pack), "Adoption volontaire synthétique."))
        val adopted = g.copy(heldPath = held)
        val later = facts(adopted, at + 10, head(adopted, "revision-kit-night-held", at + 5))
            .copy(practiceRuntime = D37PracticeRuntime("SYNTHETIC-sleep-not-read", at + 10, D37PracticeRuntime.Mode.NOT_READ))
        val fresh = project(adopted, later)
        val allowed = HeldPathPlacement.review(p, HeldPathCodec.readBefore(held, otherHeads + entry), fresh,
            later, held.packFingerprint, held, otherHeads + entry)
        assertTrue(allowed.reasonsFr.toString(), allowed.candidates.any { it.carriedKg == 2.5 })
        val changedMass = g.copy(ambitionConfiguration = AmbitionProtocols.configure(phrase, pack,
            g.ambitionConfiguration!!.choices.map { choice -> if (choice.conditions["scope_id"] == D38LoadedMethods.KIT_SCOPE)
                choice.copy(conditions = choice.conditions + ("carried_kg" to "2,6")) else choice }))
        val staleFacts = facts(changedMass, at + 4, head(changedMass, "revision-kit-weight-changed", at + 4))
            .copy(practiceRuntime = D37PracticeRuntime("SYNTHETIC-sleep-not-read", at + 4, D37PracticeRuntime.Mode.NOT_READ))
        assertFalse(project(changedMass, staleFacts).sessions.any { c -> c.plan.steps.any { D37PracticeMarkers.read(it.id) != null } })
    }

    @Test fun aKitAdoptionCannotBecomeOrdinaryByRemovingOnlyItsCandidateMass() {
        val k = kit()
        val c = k.project.sessions.single { it.carriedKg != null }
        val placement = ready(k.project, k.facts, c)
        assertFalse(D38LoadedMethods.requiresPlacementReplay(placement.adoption.activities))
        val ordinary = placement.copy(candidate = c.copy(carriedKg = null))
        assertTrue("The actual adopted mass must trigger the replay even when the supplied candidate hides it",
            D38LoadedMethods.replayPlacement(ordinary, k.facts, k.facts.journal.entries.map { it.id }.sorted(),
                AmbitionProtocols::selections).isNotEmpty())
    }
}
