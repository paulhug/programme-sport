package com.programmesport.experience.training

import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class SessionPreviewAuthorityTest {
    private val pack = ContentPack.load()
    private val plan = pack.templates.single { it.id == "foundation" }
    private val heads = setOf("SYNTHETIC-settings-head", "SYNTHETIC-program-head", "SYNTHETIC-equipment-head")
    private val at = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val catalogue by lazy { SessionPreviewAuthority.catalogueDigest(pack) }
    private fun review() = SessionPreviewAuthority.capture(plan, heads, at, zone, catalogue, 7)
    private fun current(review: SessionPreviewReview?, shown: Plan = plan, ids: Set<String> = heads, now: Long = at,
        currentZone: ZoneId = zone, digest: String = catalogue, epoch: Long = 7) =
        SessionPreviewAuthority.isCurrent(review, shown, ids, now, currentZone, digest, epoch)

    @Test fun theFullShownPayloadIsReviewedAndNeverReboundByPlanIdentityAlone() {
        val review = review()
        assertTrue(current(review))
        for (other in listOf(plan.copy(name = "Autre titre"), plan.copy(sport = "mobility"), plan.copy(calibration = !plan.calibration),
            plan.copy(reasons = listOf("Autre source")), plan.copy(parameters = "SYNTHETIC-other-policy")))
            assertFalse(other.toString(), current(review, shown = other))
        val changed = plan.copy(steps = plan.steps.mapIndexed { index, step -> if (index == 1) step.copy(rir = 1, tempo = "3 / 1 / 3") else step })
        assertEquals(plan.id, changed.id)
        assertFalse(current(review, shown = changed))
    }

    @Test fun headsDayZoneAndDataReplacementInvalidateWithoutAnyBlindRecaptureAfterRecreation() {
        val review = review()
        assertFalse(current(review, ids = heads - "SYNTHETIC-equipment-head" + "SYNTHETIC-equipment-tare-changed"))
        assertFalse(current(review, ids = heads - "SYNTHETIC-program-head"))
        assertFalse(current(review, epoch = 8))
        assertFalse(current(review, now = at + 86_400_000))
        assertFalse(current(review, currentZone = ZoneId.of("UTC")))
        assertTrue(current(review, now = at + 60_000))
        assertTrue(current(review, now = at - 3_600_000))
        assertFalse("A process-lost RAM review is never reconstructed from its plan ID", current(null))
        assertEquals(heads, review.headIds)
    }

    @Test fun captureFreezesListsAndAChangedCatalogueCannotHideBehindTheSameVersion() {
        val mutableSteps = plan.steps.toMutableList()
        val mutableHeads = heads.toMutableSet()
        val review = SessionPreviewAuthority.capture(plan.copy(steps = mutableSteps), mutableHeads, at, zone, catalogue, 7)
        mutableSteps[0] = mutableSteps[0].copy(seconds = 999)
        mutableHeads.clear()
        assertEquals(plan, review.shown); assertEquals(heads, review.headIds)
        val otherPack = pack.copy(equipment = pack.equipment.map { if (it.id == "bar20") it.copy(tare = 25.0) else it })
        assertEquals(pack.version, otherPack.version)
        val different = SessionPreviewAuthority.catalogueDigest(otherPack)
        assertNotEquals(catalogue, different)
        assertFalse(current(review, digest = different))
    }

    @Test fun onDemandContextIncludesProgramsBudgetAndTheEntireEquipmentConvention() {
        val gear = pack.equipment.single { it.id == "bar20" }.copy(confirmed = true, values = listOf(40.0, 60.0))
        val program = GoalProgram("SYNTHETIC-program", "Programme synthétique", created = 1, modified = 1)
        val facts = OnDemandLocalFacts(programs = listOf(program), storedEquipment = listOf(gear), settings = Settings(coachMaxMinutes = 45))
        val original = SessionPreviewAuthority.onDemandDigest(facts, false)
        for (changed in listOf(
            facts.copy(settings = facts.settings.copy(coachMaxMinutes = 20)),
            facts.copy(programs = listOf(program.copy(title = "Programme modifié"))),
            facts.copy(storedEquipment = listOf(gear.copy(tare = 25.0))),
            facts.copy(storedEquipment = listOf(gear.copy(kind = LoadKind.ADDED_UNKNOWN_TARE, tare = null))),
            facts.copy(storedEquipment = listOf(gear.copy(bands = listOf("SYNTHETIC-new-band")))),
            facts.copy(storedEquipment = listOf(gear.copy(minKg = 25.0, maxKg = 100.0))),
            facts.copy(sessionEquipmentIds = emptySet())))
            assertNotEquals(changed.toString(), original, SessionPreviewAuthority.onDemandDigest(changed, false))
        assertNotEquals(original, SessionPreviewAuthority.onDemandDigest(facts, true))
        assertEquals(64, original.length)
        assertFalse(original.contains(program.title))
    }

    @Test fun correctedFinishedFactsAndRestrictionsAreNotReducedToOnlyOpenSessionIds() {
        val step = plan.steps.first { it.block == Block.MAIN }
        val result = SetResult("SYNTHETIC-result", step.id, step.exercise, step.block, 1, at, step.load, reps = step.reps,
            seconds = step.seconds, distanceM = step.distanceM, realRest = 80, rpe = 7.5)
        val session = SessionReducer.start("SYNTHETIC-closed", plan, at).copy(actual = listOf(result), finished = at + 1000, stage = Stage.ABORTED)
        val facts = OnDemandLocalFacts(sessions = listOf(session))
        val original = SessionPreviewAuthority.onDemandDigest(facts, true)
        val corrected = session.copy(actual = listOf(result.copy(realRest = 90, rpe = 8.0)))
        assertNotEquals(original, SessionPreviewAuthority.onDemandDigest(facts.copy(sessions = listOf(corrected)), true))
        assertNotEquals(original, SessionPreviewAuthority.onDemandDigest(facts.copy(liveBenchmark = true), true))
        assertNotEquals(original, SessionPreviewAuthority.onDemandDigest(facts.copy(declinedToday = true), true))
        assertEquals(listOf(result), session.actual)
    }

    @Test fun onDemandComparisonKeepsRirTempoSafetyAndPrerequisitesWhileNormalizingOnlyGeneratedIdentities() {
        val first = plan.steps.first { it.block == Block.WARMUP }
        val work = plan.steps.first { it.block == Block.MAIN }.copy(dependsOn = setOf(first.id))
        val shown = plan.copy(steps = listOf(first, work))
        val aliases = shown.steps.associate { it.id to "SYNTHETIC-renamed-${it.id}" }
        val same = shown.copy(id = "SYNTHETIC-other-generated-plan", steps = shown.steps.map { step ->
            step.copy(id = aliases.getValue(step.id), dependsOn = step.dependsOn.map { aliases.getValue(it) }.toSet()) })
        assertTrue(SessionPreviewAuthority.sameOnDemandPrescription(shown, same))
        for (changed in listOf(work.copy(tempo = "3 / 1 / 3"), work.copy(rir = 1), work.copy(hard = !work.hard),
            work.copy(dependsOn = emptySet()), work.copy(perSide = !work.perSide), work.copy(rest = work.rest + 30)))
            assertFalse(changed.toString(), SessionPreviewAuthority.sameOnDemandPrescription(shown, shown.copy(steps = listOf(first, changed))))
        assertFalse(SessionPreviewAuthority.sameOnDemandPrescription(shown, shown.copy(calibration = !shown.calibration)))
        assertFalse(SessionPreviewAuthority.sameOnDemandPrescription(shown, shown.copy(steps = listOf(first, work.copy(dependsOn = setOf("SYNTHETIC-missing"))))))
    }

    @Test fun aRealOnDemandAcceptanceStillMatchesAFreshSolverWithoutRequiringItsGeneratedIds() {
        val facts = OnDemandLocalFacts()
        val request = SessionOnDemandBridge.request(SessionKind.STRENGTH, 30, bodyweightOnly = true, at = at)
        val offered = SessionOnDemandBridge.propose(pack, facts, at, request)
        assertTrue(offered.proposal.blockers.toString(), offered.canAccept())
        val accepted = requireNotNull(SessionOnDemandBridge.accept(offered, at + 1000).started)
        val fresh = requireNotNull(SessionOnDemandBridge.propose(pack, facts, at + 1000, request).proposal.plan).plan
        assertTrue("A real unchanged-domain preview remains startable", SessionPreviewAuthority.sameOnDemandPrescription(fresh, accepted.plan))
        assertTrue(accepted.actual.isEmpty()); assertNull(accepted.finished)
    }
}
