package com.programmesport.experience.training

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.BenchmarkConditions
import com.programmesport.BenchmarkCourse
import com.programmesport.Block
import com.programmesport.ContentPack
import com.programmesport.EffortContinuity
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.HyroxPrograms
import com.programmesport.Input
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.MultisportOnDemand
import com.programmesport.Origin
import com.programmesport.Pain
import com.programmesport.ReviewState
import com.programmesport.RunSessionsOnDemand
import com.programmesport.RunTrainingZones
import com.programmesport.SessionKind
import com.programmesport.SessionOnDemand
import com.programmesport.SessionOnDemandRequest
import com.programmesport.Settings
import com.programmesport.ShuttleBenchmark
import com.programmesport.Source
import com.programmesport.SportReasons
import com.programmesport.StepPrescriptions
import com.programmesport.TestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/**
 * Le pont est alimenté par les moteurs réels. Aucun rapport n'est écrit à la main :
 * les raisons ne servent de contre-épreuve que lorsqu'elles sortent d'un appel moteur,
 * éventuellement avec un texte historique remplacé pour prouver qu'il ne décide pas.
 *
 * Compatibilité L-CL-26 : `SessionSwitch` / `SessionSwitch2027` ont été lus à
 * `f11af17c2359e1236df4f71a76e3c728212b954e` (`claude/youthful-faraday-jfif52`),
 * absents de cette branche. Le test vérifie le [RefusalScene2027] que
 * `SwitchOption.refusal` et `SwitchProposal.Refused` consomment, sans compiler leur Compose.
 */
class OnDemandTypedAdapterTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = NOW

    @Test fun planAndEffortStayTheEngineDecision() {
        val explained = propose(input(history()), tests = listOf(leger()), kind = SessionKind.RUN, minutes = 45, run = RunSessionsOnDemand.Kind.TEMPO)
        val plan = explained.proposal.plan!!.plan
        val bridge = OnDemandTypedAdapter.from(explained, pack, now)
        assertSame(plan, bridge.plan)
        assertEquals(plan.steps, bridge.plan!!.steps)
        assertEquals(explained.prescriptions, bridge.prescriptions)
        assertEquals(explained.proposal.plan!!.estimatedMinutes, bridge.report.estimatedMinutes)
        assertEquals(explained.proposal.blockers, bridge.report.blockers)
        assertEquals(explained.proposal.blockers, bridge.refusals.map { it.engineText })
        bridge.prescriptions.forEach { prescription ->
            val step = plan.steps.first { it.id == prescription.stepId }
            val intent = explained.intents.getValue(prescription.stepId)
            assertEquals(intent.effort, prescription.effort)
            assertEquals(intent.role, prescription.role)
            assertEquals(intent.workType, prescription.workType)
            assertEquals(step.sets, prescription.sets)
            assertEquals(step.reps, prescription.reps)
            assertEquals(step.seconds, prescription.seconds)
            assertEquals(step.distanceM, prescription.distanceM)
            assertEquals(step.rest, prescription.restSeconds)
            assertEquals(step.tempo, prescription.tempo)
            assertEquals(step.rir, prescription.rir)
            assertEquals(step.load, prescription.load.load)
            assertEquals(step.paceLow, prescription.pace?.lowSecondsPerKm)
            assertEquals(step.paceHigh ?: step.paceLow, prescription.pace?.highSecondsPerKm)
        }
        assertTrue(bridge.prescriptions.any { it.role == StepPrescriptions.Role.WARMUP })
        assertTrue(bridge.prescriptions.any { it.role == StepPrescriptions.Role.WORK && it.block == Block.MAIN })
        assertTrue(bridge.prescriptions.any { it.role == StepPrescriptions.Role.COOLDOWN })
    }

    @Test fun legerMeasurementAndCooperApproximationKeepTheirActualSources() {
        val absent = OnDemandTypedAdapter.from(
            propose(input(history()), tests = emptyList(), kind = SessionKind.RUN, minutes = 40, run = RunSessionsOnDemand.Kind.VMA),
            pack, now,
        )
        assertNull(absent.plan)
        assertEquals(OnDemandTypedAdapter.RunReferenceReading.State.ABSENT, absent.runReference!!.state)
        assertNull(absent.runReference.reference)
        assertNull(absent.report.paceTestAt)
        assertTrue(absent.prescriptions.isEmpty())
        assertEquals(OnDemandRefusal2027.RUN_TEST_MISSING, absent.refusals.first { it.cause == OnDemandRefusal2027.RUN_TEST_MISSING }.cause)

        val expiredTest = leger(daysAgo = 40)
        val expired = OnDemandTypedAdapter.from(
            propose(input(history()), tests = listOf(expiredTest), kind = SessionKind.RUN, minutes = 40, run = RunSessionsOnDemand.Kind.THRESHOLD),
            pack, now,
        )
        assertNull(expired.plan)
        assertEquals(OnDemandTypedAdapter.RunReferenceReading.State.EXPIRED, expired.runReference!!.state)
        assertEquals(SportReasons.ReferenceKind.LEGER_TEST, expired.runReference.reference!!.kind)
        assertEquals(expiredTest.id, expired.runReference.reference.id)
        assertEquals(expiredTest.at, expired.runReference.reference.at)
        assertNull(expired.report.paceTestAt)

        val unusableTest = leger(daysAgo = 2, stage = 1, shuttle = 1)
        assertNull(RunTrainingZones.fromShuttle(1, 1, unusableTest.at))
        val unusable = OnDemandTypedAdapter.from(
            RunSessionsOnDemand.explain(pack, input(history()), listOf(unusableTest), now, RunSessionsOnDemand.Kind.VMA, 40),
            runRequest(40, RunSessionsOnDemand.Kind.VMA), pack, now,
        )
        assertNull(unusable.plan)
        assertEquals(OnDemandTypedAdapter.RunReferenceReading.State.UNUSABLE, unusable.runReference!!.state)
        assertEquals(unusableTest.id, unusable.runReference.reference!!.id)
        assertTrue(unusable.prescriptions.none { it.pace != null })

        val full = leger(daysAgo = 3, stage = 6, shuttle = ShuttleBenchmark.count(6))
        val fullEngine = RunSessionsOnDemand.explain(pack, input(history(), Settings(easyPace = 390)), listOf(full), now, RunSessionsOnDemand.Kind.TEMPO, 45)
        val fullBridge = OnDemandTypedAdapter.from(fullEngine, runRequest(45, RunSessionsOnDemand.Kind.TEMPO), pack, now)
        val measured = RunTrainingZones.fromShuttle(6, ShuttleBenchmark.count(6), full.at)!!
        assertFalse(measured.estimated)
        assertEquals(ShuttleBenchmark.speed(6) / 3.6, measured.vmaMs, 1e-9)
        val window = RunTrainingZones.paceWindow(measured, RunTrainingZones.ZoneKind.TEMPO)!!
        assertEquals(window.fastestKmh, RunTrainingZones.kmh(window.fastestSecondsPerKm), 1e-9)
        val main = fullBridge.prescriptions.first { it.role == StepPrescriptions.Role.WORK }
        val mainPace = main.pace!!
        assertEquals(StepPrescriptions.PaceBasis.LEGER_TEST, mainPace.basis)
        assertEquals(full.at, mainPace.basisAt)
        assertEquals(window.fastestSecondsPerKm, mainPace.lowSecondsPerKm)
        assertEquals(window.slowestSecondsPerKm, mainPace.highSecondsPerKm)
        assertEquals(full.at, fullBridge.report.paceTestAt)
        assertEquals(OnDemandTypedAdapter.RunReferenceReading.State.APPLIED_LEGER, fullBridge.runReference!!.state)
        assertTrue(fullBridge.prescriptions.none { it.pace?.basis == StepPrescriptions.PaceBasis.COOPER_ESTIMATE })

        val partial = leger(daysAgo = 3, stage = 6, shuttle = 1)
        val partialRef = RunTrainingZones.fromShuttle(6, 1, partial.at)!!
        assertEquals(ShuttleBenchmark.speed(5) / 3.6, partialRef.vmaMs, 1e-9)
        assertFalse(partialRef.estimated)
        val partialBridge = OnDemandTypedAdapter.from(
            RunSessionsOnDemand.explain(pack, input(history(), Settings(easyPace = 390)), listOf(partial), now, RunSessionsOnDemand.Kind.VMA, 45),
            runRequest(45, RunSessionsOnDemand.Kind.VMA), pack, now,
        )
        val partialWindow = RunTrainingZones.paceWindow(partialRef, RunTrainingZones.ZoneKind.VMA)!!
        val partialMain = partialBridge.prescriptions.first { it.workType == StepPrescriptions.WorkType.VMA }
        val partialPace = partialMain.pace!!
        assertEquals(partialWindow.fastestSecondsPerKm, partialPace.lowSecondsPerKm)
        assertEquals(partialWindow.slowestSecondsPerKm, partialPace.highSecondsPerKm)
        assertEquals(StepPrescriptions.PaceBasis.LEGER_TEST, partialPace.basis)

        val cooper = cooper(2600.0, 3)
        val cooperReference = RunTrainingZones.fromCooper(2600.0, cooper.at)!!
        assertTrue(cooperReference.estimated)
        assertEquals(13.0, cooperReference.vmaKmh, 1e-9)
        val cooperEngine = RunSessionsOnDemand.explain(pack, input(history()), listOf(cooper), now, RunSessionsOnDemand.Kind.THRESHOLD, 40)
        val cooperBridge = OnDemandTypedAdapter.from(
            cooperEngine,
            runRequest(40, RunSessionsOnDemand.Kind.THRESHOLD), pack, now,
        )
        assertNotNull(cooperBridge.plan)
        assertEquals(OnDemandTypedAdapter.RunReferenceReading.State.APPLIED_COOPER, cooperBridge.runReference!!.state)
        assertEquals(cooper.id, cooperBridge.runReference.reference!!.id)
        assertEquals(cooper.at, cooperBridge.runReference.reference.at)
        assertEquals(cooper.at, cooperBridge.report.paceTestAt)
        assertTrue(cooperBridge.report.paceTestEstimated)
        assertFalse(fullBridge.report.paceTestEstimated)
        val cooperPace = cooperBridge.prescriptions.first { it.role == StepPrescriptions.Role.WORK }.pace!!
        assertEquals(StepPrescriptions.PaceBasis.COOPER_ESTIMATE, cooperPace.basis)
        assertEquals(cooper.at, cooperPace.basisAt)
        assertEquals(315, cooperPace.lowSecondsPerKm)
        assertEquals(346, cooperPace.highSecondsPerKm)
        assertTrue(cooperBridge.prescriptions.none { it.pace?.basis == StepPrescriptions.PaceBasis.LEGER_TEST })
        val cooperWords = OnDemandWords.lines(cooperBridge.report, zone, now)
        assertTrue(cooperWords.linesFr.any { "Cooper" in it && "approximation" in it })
        // SessionChange uses this existing presentation boundary before preview/start/persistence.
        val displayed = OnDemandWords.namedPlan(requireNotNull(cooperBridge.plan), cooperBridge.report.request,
            intents = cooperEngine.intents)
        val saved = com.programmesport.Codec.json.encodeToString(com.programmesport.Plan.serializer(), displayed)
        val reopened = com.programmesport.Codec.json.decodeFromString(com.programmesport.Plan.serializer(), saved)
        assertEquals(displayed.steps, reopened.steps)
        val said = reopened.steps.map { Prescriptions.of(it, pack.exercises.firstOrNull { e -> e.id == it.exercise }) }
        assertTrue(said.any { it.paceSourceFr?.contains("approximation") == true })
        assertTrue(cooperBridge.actions.isEmpty())
    }

    @Test fun aMoreDirectTenKilometreReferenceStaysTypedAndNeverBecomesCooperOrLegerPaces() {
        val older = cooper(2600.0, 3)
        val protocol = pack.tests.single { it.id == "run_10k" }
        val direct = TestResult("SYNTHETIC-direct-10km", protocol.id, 3000.0, now - DAY, true, true,
            context = "standardized", version = protocol.version, attempt = "SYNTHETIC-direct-10km",
            conditions = BenchmarkConditions("Route plate mesurée", warmupDose = 2,
                course = BenchmarkCourse("road", true, true, 300, 420)),
            seconds = 3000.0, distanceM = 10_000.0, lowerIsBetter = true)
        val engine = RunSessionsOnDemand.explain(pack, input(history()), listOf(older, direct), now,
            RunSessionsOnDemand.Kind.THRESHOLD, 40)
        val bridge = OnDemandTypedAdapter.from(engine, runRequest(40, RunSessionsOnDemand.Kind.THRESHOLD), pack, now)
        assertNull(bridge.plan)
        assertEquals(OnDemandTypedAdapter.RunReferenceReading.State.PREFERRED_TEN_KM, bridge.runReference!!.state)
        assertEquals(SportReasons.ReferenceKind.TEN_KM_TEST, bridge.runReference.reference!!.kind)
        assertEquals(direct.id, bridge.runReference.reference.id)
        assertEquals(direct.at, bridge.runReference.reference.at)
        assertNull(bridge.report.paceTestAt)
        assertFalse(bridge.report.paceTestEstimated)
        assertTrue(bridge.prescriptions.isEmpty())
        assertTrue(bridge.context.preferredTenKm)
        assertTrue(bridge.actions.isEmpty())
        assertTrue(bridge.words.actions.isEmpty())
        assertEquals(listOf("Ton test de 10 km est prioritaire ; aucune allure n'est déduite de ton test de Cooper."), bridge.words.linesFr)
    }

    @Test fun anInvalidTenKilometreResultNeverBecomesThePreferredSourceInTheDisplayedRefusal() {
        val expired = cooper(2600.0, 57)
        val protocol = pack.tests.single { it.id == "run_10k" }
        val invalid = TestResult("SYNTHETIC-inexact-10km", protocol.id, 3000.0, now - DAY, true, true,
            context = "standardized", version = protocol.version, attempt = "SYNTHETIC-inexact-10km",
            conditions = BenchmarkConditions("Route plate mesurée", warmupDose = 2,
                course = BenchmarkCourse("road", true, true, 300, 420)),
            seconds = 3000.0, distanceM = 9999.999, lowerIsBetter = true)
        val engine = RunSessionsOnDemand.explain(pack, input(history()), listOf(expired, invalid), now,
            RunSessionsOnDemand.Kind.THRESHOLD, 40)
        val bridge = OnDemandTypedAdapter.from(engine, runRequest(40, RunSessionsOnDemand.Kind.THRESHOLD), pack, now)
        assertNull(bridge.plan)
        assertTrue(bridge.prescriptions.isEmpty())
        assertFalse(bridge.context.preferredTenKm)
        assertNotEquals(OnDemandTypedAdapter.RunReferenceReading.State.PREFERRED_TEN_KM, bridge.runReference!!.state)
        assertEquals(SportReasons.ReferenceKind.COOPER_ESTIMATE, bridge.runReference.reference!!.kind)
        assertEquals(expired.id, bridge.runReference.reference.id)
        assertNull(bridge.report.paceTestAt)
        assertTrue(bridge.words.linesFr.none { "10 km est prioritaire" in it })
    }

    @Test fun decisionsFollowCodesFactsAndAlternativesNotThePhrase() {
        val hyrox = OnDemandTypedAdapter.from(
            propose(input(history(), goals = listOf(goal("gh", "hybrid"))), kind = SessionKind.HYROX, minutes = 45),
            pack, now,
        )
        val budget = hyrox.refusalReasons.single { it.code == SportReasons.Code.BUDGET_TOO_SHORT }
        assertEquals(budget.facts.requiredMinutes, budget.alternative!!.minutes)
        assertEquals(OnDemandRefusal2027.DURATION_TOO_SHORT, OnDemandTypedAdapter.refusalOf(budget).cause)
        assertEquals(budget.facts.requiredMinutes, OnDemandTypedAdapter.refusalOf(budget).neededMinutes)
        assertEquals(OnDemandAction2027.SEE_WITH_MINUTES, hyrox.actions.single().action)
        assertEquals(budget.facts.requiredMinutes, hyrox.actions.single().minutes)
        assertFalse(hyrox.words.predictable)
        assertFalse(OnDemandTypedAdapter.sessionSwitchScene(hyrox).predictable)

        val poisonedBudget = budget.copy(legacyText = "Douleur signalée avec signe d'alerte : aucune séance d'entraînement n'est proposée.")
        assertEquals(OnDemandRefusal2027.DURATION_TOO_SHORT, OnDemandTypedAdapter.refusalOf(poisonedBudget).cause)
        assertEquals(budget.facts.requiredMinutes, OnDemandTypedAdapter.actionsOf(listOf(poisonedBudget)).single().minutes)

        val noGoal = OnDemandTypedAdapter.from(
            HyroxPrograms.explain(pack, input(history(), goals = emptyList()), now),
            request(SessionKind.HYROX, 45), pack, now,
        )
        val goalReason = noGoal.refusalReasons.single()
        assertEquals(SportReasons.Code.HYROX_GOAL_REQUIRED, goalReason.code)
        val poisonedGoal = goalReason.copy(legacyText = "Budget de 10 minutes insuffisant : la séance complète demande 40 minutes.")
        assertEquals(OnDemandRefusal2027.HYROX_NO_GOAL, OnDemandTypedAdapter.refusalOf(poisonedGoal).cause)
        assertNull(OnDemandTypedAdapter.refusalOf(poisonedGoal).neededMinutes)
        assertEquals(OnDemandAction2027.CREATE_HYROX_GOAL, OnDemandTypedAdapter.actionsOf(listOf(poisonedGoal)).single().action)

        val format = OnDemandTypedAdapter.from(
            propose(input(history()), kind = SessionKind.BIKE, minutes = 45, multi = MultisportOnDemand.MultisportSessionKind.HILLY_WALK),
            pack, now,
        )
        assertEquals(SportReasons.Code.SESSION_TYPE_NOT_APPLICABLE, format.refusalReasons.single().code)
        assertEquals(OnDemandRefusal2027.UNKNOWN, format.refusals.single().cause)
        assertTrue(format.actions.isEmpty())
        assertEquals(OnDemandRefusal2027.UNKNOWN, OnDemandPhrases.refusal(format.report.blockers.single()).cause)

        val climb = OnDemandTypedAdapter.from(propose(input(history()), kind = SessionKind.CLIMB, minutes = 45), pack, now)
        assertEquals(OnDemandRefusal2027.CLIMB_NOT_GUIDED, climb.refusals.single().cause)
        assertEquals(OnDemandAction2027.LOG_CLIMB, climb.actions.single().action)

        val noPace = OnDemandTypedAdapter.from(
            HyroxPrograms.explain(pack, input(history(), settings = Settings(), goals = listOf(goal("gh", "hybrid"))), now),
            request(SessionKind.HYROX, 45), pack, now,
        )
        assertNull(noPace.plan)
        assertTrue(noPace.refusalReasons.any { it.code == SportReasons.Code.EASY_PACE_MISSING })
        assertEquals(OnDemandAction2027.SET_EASY_PACE, noPace.actions.single { it.action == OnDemandAction2027.SET_EASY_PACE }.action)

        val withoutPool = input(history()).let { base ->
            base.copy(equipment = base.equipment.map { if (it.id == "pool") it.copy(confirmed = false) else it })
        }
        val pool = OnDemandTypedAdapter.from(propose(withoutPool, kind = SessionKind.SWIM, minutes = 45), pack, now)
        assertEquals(SportReasons.Code.POOL_NOT_CONFIRMED, pool.refusalReasons.single { it.code == SportReasons.Code.POOL_NOT_CONFIRMED }.code)
        assertEquals(OnDemandRefusal2027.UNKNOWN, pool.refusals.single { it.engineText == pool.refusalReasons.single { r -> r.code == SportReasons.Code.POOL_NOT_CONFIRMED }.legacyText }.cause)
        assertTrue(pool.actions.none { it.action == OnDemandAction2027.SEE_WITH_MINUTES })

        val withoutBike = input(history()).let { base ->
            base.copy(equipment = base.equipment.map { if (it.id == "bike") it.copy(confirmed = false) else it })
        }
        val bike = OnDemandTypedAdapter.from(propose(withoutBike, kind = SessionKind.BIKE, minutes = 45), pack, now)
        assertEquals(SportReasons.Code.EQUIPMENT_NOT_CONFIRMED, bike.refusalReasons.single { it.code == SportReasons.Code.EQUIPMENT_NOT_CONFIRMED }.code)
        assertTrue(bike.actions.isEmpty())

        val swim = OnDemandTypedAdapter.from(
            propose(input(history()), kind = SessionKind.SWIM, minutes = 45, multi = MultisportOnDemand.MultisportSessionKind.INTERVALS),
            pack, now,
        )
        assertTrue(swim.refusals.any { it.cause == OnDemandRefusal2027.SWIM_INTERVALS })
        assertTrue(swim.actions.isEmpty())

        val paused = OnDemandTypedAdapter.from(
            RunSessionsOnDemand.explain(
                pack,
                input(history(), Settings(easyPace = 390, availability = mapOf("run" to "paused"))),
                emptyList(), now, RunSessionsOnDemand.Kind.EASY, 30,
            ),
            runRequest(30, RunSessionsOnDemand.Kind.EASY), pack, now,
        )
        assertEquals(OnDemandRefusal2027.SPORT_PAUSED, paused.refusals.single { it.cause == OnDemandRefusal2027.SPORT_PAUSED }.cause)
        assertEquals(listOf(OnDemandAction2027.OPEN_PREFERENCES), paused.actions.map { it.action })

        val live = OnDemandTypedAdapter.from(propose(input(history(), live = true), kind = SessionKind.RUN, minutes = 30), pack, now)
        val declined = OnDemandTypedAdapter.from(propose(input(history(), declined = true), kind = SessionKind.RUN, minutes = 30), pack, now)
        assertEquals(live.report.blockers, declined.report.blockers)
        assertEquals(OnDemandRefusal2027.SESSION_OPEN, live.refusals.single().cause)
        assertEquals(OnDemandAction2027.RESUME_SESSION, live.actions.single().action)
        assertEquals(OnDemandRefusal2027.UNKNOWN, declined.refusals.single().cause)
        assertTrue(declined.actions.isEmpty())
        assertEquals(OnDemandRefusal2027.UNKNOWN, OnDemandPhrases.refusal(declined.report.blockers.single(), sessionOpen = false).cause)
        assertEquals(OnDemandRefusal2027.SESSION_OPEN, OnDemandPhrases.refusal(declined.report.blockers.single(), sessionOpen = true).cause)
    }

    @Test fun aSafetyBanNeverOffersTheForbiddenEffort() {
        val red = OnDemandTypedAdapter.from(
            propose(input(history(), pain = listOf(Pain("pf", "dos", "left", 8, now - DAY, "normal", setOf("zone"), redFlag = true))), kind = SessionKind.RUN, minutes = 40, run = RunSessionsOnDemand.Kind.VMA),
            pack, now,
        )
        assertEquals(SportReasons.Code.RED_FLAG_PAIN, red.refusalReasons.single().code)
        assertEquals(OnDemandRefusal2027.RED_FLAG, red.refusals.single().cause)
        assertTrue(red.actions.isEmpty())
        assertTrue(OnDemandTypedAdapter.sessionSwitchScene(red).actions.isEmpty())
        assertTrue(red.words.actions.isEmpty())
        val budget = OnDemandTypedAdapter.from(
            propose(input(history(), goals = listOf(goal("gh", "hybrid"))), kind = SessionKind.HYROX, minutes = 45),
            pack, now,
        ).refusalReasons.single { it.code == SportReasons.Code.BUDGET_TOO_SHORT }
        assertTrue(OnDemandTypedAdapter.actionsOf(listOf(red.refusalReasons.single(), budget)).isEmpty())

        val knee = OnDemandTypedAdapter.from(
            RunSessionsOnDemand.explain(pack, input(history(), pain = listOf(Pain("pk", "genou", "left", 4, now - DAY, "normal", setOf("zone")))), listOf(leger()), now, RunSessionsOnDemand.Kind.EASY, 30),
            runRequest(30, RunSessionsOnDemand.Kind.EASY), pack, now,
        )
        assertTrue(knee.refusalReasons.all { it.code == SportReasons.Code.PAIN_ZONE_BLOCKS_DISCIPLINE })
        assertTrue(knee.actions.none { it.action in setOf(OnDemandAction2027.SEE_EASY_RUN, OnDemandAction2027.SEE_WITH_MINUTES, OnDemandAction2027.TAKE_LUC_LEGER) })
        assertNull(knee.plan)
    }

    @Test fun unknownLoadEquipmentAndCarriedNeverBecomeZero() {
        val gym = OnDemandTypedAdapter.from(
            propose(input(), kind = SessionKind.STRENGTH, minutes = 45, gym = true),
            pack, now,
        )
        val unknownLoads = gym.noticeReasons.filter { it.code == SportReasons.Code.LOAD_UNKNOWN_EQUIPMENT }
        assertTrue(unknownLoads.isNotEmpty())
        unknownLoads.forEach { reason ->
            val prescription = gym.prescriptions.first { it.stepId == reason.facts.stepId }
            assertEquals(StepPrescriptions.LoadBasis.UNKNOWN_TO_CHOOSE, prescription.load.basis)
            assertFalse(prescription.load.known)
            assertNull(prescription.load.load.kg)
            assertEquals(LoadKind.EQUIPMENT_UNKNOWN, prescription.load.load.kind)
            val said = gym.said[gym.prescriptions.indexOf(prescription)]
            assertFalse(said.loadFr.contains("0 kg"))
            assertTrue(said.issues.contains(PrescriptionIssue.LOAD_MISSING))
        }

        val referenced = OnDemandTypedAdapter.from(
            propose(input(history()), kind = SessionKind.STRENGTH, minutes = 45),
            pack, now,
        )
        val fromReference = referenced.noticeReasons.filter { it.code == SportReasons.Code.LOAD_FROM_REFERENCE }
        assertTrue(fromReference.isNotEmpty())
        fromReference.forEach { reason ->
            val prescription = referenced.prescriptions.first { it.stepId == reason.facts.stepId }
            assertEquals(reason.facts.load, prescription.load.load)
            assertEquals(LoadKind.BODYWEIGHT, prescription.load.load.kind)
            assertNull(prescription.load.load.kg)
            assertTrue(prescription.load.known)
        }

        val remembered = Load(LoadKind.MACHINE, kg = 40.0, equipment = "lat_machine")
        val notConfirmed = OnDemandTypedAdapter.from(
            propose(input(listOf(machineSets("lat", "lat_pulldown", remembered))), kind = SessionKind.STRENGTH, minutes = 45, gym = true),
            pack, now,
        )
        val unconfirmed = notConfirmed.noticeReasons.filter { it.code == SportReasons.Code.LOAD_REFERENCE_NOT_CONFIRMED }
        assertTrue(unconfirmed.isNotEmpty())
        unconfirmed.forEach { reason ->
            assertEquals(40.0, reason.facts.load!!.kg)
            val prescription = notConfirmed.prescriptions.first { it.stepId == reason.facts.stepId }
            assertFalse(prescription.load.known)
            assertNull(prescription.load.load.kg)
            assertEquals(LoadKind.EQUIPMENT_UNKNOWN, prescription.load.load.kind)
            val said = notConfirmed.said[notConfirmed.prescriptions.indexOf(prescription)]
            assertFalse(said.loadFr.contains("40"))
            assertFalse(said.loadFr.contains("0 kg"))
        }

        val declared = OnDemandTypedAdapter.from(
            propose(input(), kind = SessionKind.STRENGTH, minutes = 45, sessionEquipment = setOf("dumbbells", "not_in_catalog")),
            pack, now,
        )
        assertEquals(listOf("not_in_catalog"), declared.unknownEquipmentIds)
        assertTrue(declared.prescriptions.none { it.load.load.kg == 0.0 })
        assertTrue(declared.said.none { "0 kg" in it.loadFr })

        val ruck = OnDemandTypedAdapter.from(
            MultisportOnDemand.explain(pack, input(listOf(activity("ruck0", "ruck", 2.0, 50))), now, SessionKind.RUCK, 45),
            request(SessionKind.RUCK, 45), pack, now,
        )
        assertEquals(SportReasons.Code.CARRIED_LOAD_UNKNOWN, ruck.noticeReasons.single { it.code == SportReasons.Code.CARRIED_LOAD_UNKNOWN }.code)
        assertNull(ruck.report.carried!!.kg)
        assertTrue(ruck.prescriptions.filter { it.carried != null }.all { it.carried!!.kg == null })
        assertTrue(ruck.said.none { it.loadFr.contains("0 kg") })

        val knownRuck = OnDemandTypedAdapter.from(
            MultisportOnDemand.explain(pack, input(listOf(activity("ruck8", "ruck", 2.0, 50, carriedKg = 8.0))), now, SessionKind.RUCK, 45),
            request(SessionKind.RUCK, 45), pack, now,
        )
        assertEquals(8.0, knownRuck.report.carried!!.kg)
        val volume = knownRuck.noticeReasons.single { it.code == SportReasons.Code.VOLUME_FROM_REFERENCE }
        assertEquals(volume.facts.plannedSeconds, knownRuck.report.volume!!.mainSeconds)
        assertEquals(volume.facts.referenceSeconds, knownRuck.report.volume.referenceSeconds)
        assertEquals(volume.facts.factor, knownRuck.report.volume.factor)
        assertEquals(volume.facts.reference!!.at, knownRuck.report.volume.referenceAt)
        assertEquals("ruck", knownRuck.report.volume.sport)
    }

    @Test fun hyroxTransitionsStayUnknownAndTheChainDoesNotAddSteps() {
        val explained = HyroxPrograms.explain(
            pack,
            input(history(), settings = Settings(easyPace = 390), goals = listOf(goal("gh", "hybrid"))),
            now,
        )
        val bridge = OnDemandTypedAdapter.from(explained, request(SessionKind.HYROX, 90), pack, now)
        val plan = bridge.plan!!
        val chain = bridge.chain!!
        assertEquals(plan.id, chain.planId)
        assertEquals(plan.steps.map { it.id }.toSet(), chain.phases.flatMap { it.stepIds }.toSet())
        assertEquals(plan.steps.size, chain.phases.sumOf { it.stepIds.size })
        assertTrue(chain.transitions.isNotEmpty())
        chain.transitions.forEach { transition ->
            assertNull(transition.plannedSeconds)
            assertNull(transition.basis)
        }
        assertTrue(bridge.prescriptions.any { it.role == StepPrescriptions.Role.WARMUP })
        assertTrue(bridge.prescriptions.any { it.role == StepPrescriptions.Role.COOLDOWN || it.block == Block.COOLDOWN })
        assertTrue(bridge.prescriptions.any { it.pace?.basis == StepPrescriptions.PaceBasis.DECLARED_EASY_PACE })
        bridge.prescriptions.forEach { prescription ->
            val step = plan.steps.first { it.id == prescription.stepId }
            assertEquals(step.load, prescription.load.load)
            assertEquals(StepPrescriptions.convention(step.load), prescription.load.convention)
            if (step.load.kg == null) assertNull(prescription.load.load.kg)
        }
    }

    @Test fun longRunKeepsTheDemonstratedReferenceAndRefusesAShortBase() {
        val built = OnDemandTypedAdapter.from(
            RunSessionsOnDemand.explain(pack, input(listOf(continuousRun("run50", 50))), emptyList(), now, RunSessionsOnDemand.Kind.LONG_RUN, 70),
            runRequest(70, RunSessionsOnDemand.Kind.LONG_RUN), pack, now,
        )
        assertNotNull(built.plan)
        val capped = built.noticeReasons.single { it.code == SportReasons.Code.LONG_RUN_CAPPED }
        val reference = capped.facts.reference!!
        val volume = built.report.volume!!
        assertEquals(capped.facts.plannedSeconds, volume.mainSeconds)
        assertEquals(capped.facts.referenceSeconds, volume.referenceSeconds)
        assertNotNull(reference.id)
        assertEquals(reference.at, volume.referenceAt)
        assertTrue(built.report.volume.continuous)
        val main = built.prescriptions.first { it.workType == StepPrescriptions.WorkType.LONG_RUN }
        val pace = main.pace!!
        assertEquals(StepPrescriptions.Effort.EASY, main.effort)
        assertEquals(StepPrescriptions.PaceBasis.DECLARED_EASY_PACE, pace.basis)
        assertNull(built.report.paceTestAt)

        val short = OnDemandTypedAdapter.from(
            RunSessionsOnDemand.explain(pack, input(listOf(continuousRun("run32", 32))), emptyList(), now, RunSessionsOnDemand.Kind.LONG_RUN, 60),
            runRequest(60, RunSessionsOnDemand.Kind.LONG_RUN), pack, now,
        )
        assertNull(short.plan)
        assertEquals(OnDemandRefusal2027.LONG_RUN_BASE_MISSING, short.refusals.first().cause)
        assertEquals(32, short.context.longestConfirmedRunMinutes)
        assertEquals(OnDemandAction2027.SEE_EASY_RUN, short.actions.single().action)
    }

    @Test fun phrasesStayAFallbackAndAreNotDuplicated() {
        val explained = propose(input(history()), tests = listOf(leger()), kind = SessionKind.WALK, minutes = 45)
        val bridge = OnDemandTypedAdapter.from(explained, pack, now)
        assertEquals(bridge.report.notices.distinct(), bridge.report.notices)
        assertEquals(bridge.report.blockers.distinct(), bridge.report.blockers)
        val lines = OnDemandWords.lines(bridge.report, zone, now)
        assertEquals(lines.engineFr.distinct(), lines.engineFr)
        val phraseRefusals = bridge.report.blockers.map { OnDemandPhrases.refusal(it, sessionOpen = false) }
        bridge.refusals.zip(phraseRefusals).forEach { (typed, phrase) ->
            if (phrase.cause != OnDemandRefusal2027.UNKNOWN) {
                assertEquals(phrase.cause, typed.cause)
                assertEquals(phrase.neededMinutes, typed.neededMinutes)
            }
        }
        val direct = OnDemandTypedAdapter.from(
            RunSessionsOnDemand.explain(pack, input(history()), emptyList(), now, RunSessionsOnDemand.Kind.VMA, 40),
            runRequest(40, RunSessionsOnDemand.Kind.VMA), pack, now,
        )
        assertEquals(listOf(OnDemandAction2027.TAKE_LUC_LEGER), direct.actions.map { it.action })
        assertTrue(direct.words.actions.any { it.action == OnDemandAction2027.SEE_EASY_RUN })
        assertEquals(direct.actions, OnDemandTypedAdapter.sessionSwitchScene(direct).actions)
        val throughSession = OnDemandTypedAdapter.from(
            propose(input(history()), kind = SessionKind.RUN, minutes = 40, run = RunSessionsOnDemand.Kind.VMA),
            pack, now,
        )
        assertEquals(
            listOf(OnDemandAction2027.TAKE_LUC_LEGER, OnDemandAction2027.SEE_EASY_RUN),
            throughSession.actions.map { it.action },
        )
        assertTrue(throughSession.words.predictable)
        assertTrue(OnDemandTypedAdapter.sessionSwitchScene(throughSession).predictable)
    }

    @Test fun confirmationsComeOnlyFromAHostProof() {
        val poolReady = propose(input(history()), kind = SessionKind.SWIM, minutes = 45)
        val poolOpen = OnDemandTypedAdapter.from(poolReady, pack, now)
        val poolChecked = OnDemandTypedAdapter.from(poolReady, pack, now, OnDemandTypedAdapter.SessionProof(supervisedPool = true))
        assertNotNull(poolOpen.plan)
        assertSame(poolReady.proposal.plan!!.plan, poolOpen.plan)
        assertSame(poolOpen.plan, poolChecked.plan)
        assertEquals(poolOpen.refusalReasons, poolChecked.refusalReasons)
        assertEquals(poolOpen.noticeReasons.map { it.code }, poolChecked.noticeReasons.map { it.code })
        val poolSlot = poolOpen.confirmation.slots.single()
        assertEquals(OnDemandConfirmation2027.SUPERVISED_POOL, poolSlot.kind)
        assertEquals(OnDemandTypedAdapter.EquipmentAccess.GRANTED, poolSlot.access)
        assertTrue(poolSlot.packRule)
        assertFalse(poolSlot.preselected)
        assertFalse(poolSlot.proven)
        assertTrue(poolSlot.stillRequired)
        assertTrue(poolOpen.report.confirmations.isEmpty())
        assertEquals(setOf(OnDemandConfirmation2027.SUPERVISED_POOL), poolOpen.confirmation.missingBeforeStart)
        assertFalse(said(poolOpen).any { "confirmé" in it })
        assertEquals(setOf(OnDemandConfirmation2027.SUPERVISED_POOL), poolChecked.report.confirmations)
        assertTrue(poolChecked.confirmation.missingBeforeStart.isEmpty())
        assertTrue(said(poolChecked).any { it.startsWith("Piscine surveillée confirmée pour cette séance seulement") })
        assertEquals(1, said(poolChecked).count { it.startsWith("Piscine surveillée confirmée") })

        val poolMissing = OnDemandTypedAdapter.from(propose(without("pool"), kind = SessionKind.SWIM, minutes = 45), pack, now)
        assertNull(poolMissing.plan)
        assertTrue(poolMissing.refusalReasons.any { it.code == SportReasons.Code.POOL_NOT_CONFIRMED })
        assertEquals(OnDemandTypedAdapter.EquipmentAccess.DENIED, poolMissing.confirmation.slots.single().access)
        assertFalse(poolMissing.confirmation.slots.single().packRule)
        assertTrue(poolMissing.report.confirmations.isEmpty())
        assertTrue(poolMissing.confirmation.missingBeforeStart.isEmpty())
        val poolForced = OnDemandTypedAdapter.from(
            propose(without("pool"), kind = SessionKind.SWIM, minutes = 45), pack, now,
            OnDemandTypedAdapter.SessionProof(supervisedPool = true),
        )
        assertNull(poolForced.plan)
        assertTrue(poolForced.confirmation.slots.single().proven)
        assertTrue(poolForced.report.confirmations.isEmpty())

        val bikeReady = propose(input(history()), kind = SessionKind.BIKE, minutes = 45)
        val bikeOpen = OnDemandTypedAdapter.from(bikeReady, pack, now)
        val bikeChecked = OnDemandTypedAdapter.from(bikeReady, pack, now, OnDemandTypedAdapter.SessionProof(indoorBike = true))
        assertNotNull(bikeOpen.plan)
        assertSame(bikeReady.proposal.plan!!.plan, bikeOpen.plan)
        assertSame(bikeOpen.plan, bikeChecked.plan)
        assertTrue(bikeOpen.confirmation.slots.single().preselected)
        assertTrue(bikeOpen.report.confirmations.isEmpty())
        assertEquals(setOf(OnDemandConfirmation2027.INDOOR_BIKE), bikeOpen.confirmation.missingBeforeStart)
        assertFalse(said(bikeOpen).any { "confirmé" in it })
        assertEquals(setOf(OnDemandConfirmation2027.INDOOR_BIKE), bikeChecked.report.confirmations)
        assertTrue(bikeChecked.confirmation.slots.single().preselected)
        assertTrue(said(bikeChecked).any { it.startsWith("Vélo d'intérieur confirmé pour cette séance seulement") })

        val profile = without("bike")
        assertFalse(profile.equipment.first { it.id == "bike" }.confirmed)
        val punctualExplained = propose(profile, kind = SessionKind.BIKE, minutes = 45, sessionEquipment = setOf("bike"))
        val punctual = OnDemandTypedAdapter.from(punctualExplained, pack, now, OnDemandTypedAdapter.SessionProof(indoorBike = true))
        val punctualOpen = OnDemandTypedAdapter.from(punctualExplained, pack, now)
        assertNotNull(punctual.plan)
        assertFalse(profile.equipment.first { it.id == "bike" }.confirmed)
        assertFalse(punctual.confirmation.slots.single().preselected)
        assertTrue(punctual.noticeReasons.any { it.code == SportReasons.Code.SESSION_EQUIPMENT_NOT_PERMANENT && "bike" in it.facts.equipmentIds })
        assertEquals(setOf(OnDemandConfirmation2027.INDOOR_BIKE), punctual.report.confirmations)
        assertTrue(punctualOpen.report.confirmations.isEmpty())
        assertEquals(setOf(OnDemandConfirmation2027.INDOOR_BIKE), punctualOpen.confirmation.missingBeforeStart)
        assertSame(punctualOpen.plan, punctual.plan)

        val bikeMissing = OnDemandTypedAdapter.from(propose(without("bike"), kind = SessionKind.BIKE, minutes = 45), pack, now)
        assertNull(bikeMissing.plan)
        assertTrue(bikeMissing.refusalReasons.any { it.code == SportReasons.Code.EQUIPMENT_NOT_CONFIRMED })
        assertEquals(OnDemandTypedAdapter.EquipmentAccess.DENIED, bikeMissing.confirmation.slots.single().access)
        assertFalse(bikeMissing.confirmation.slots.single().preselected)
        assertTrue(bikeMissing.report.confirmations.isEmpty())
        val bikeForced = OnDemandTypedAdapter.from(
            propose(without("bike"), kind = SessionKind.BIKE, minutes = 45), pack, now,
            OnDemandTypedAdapter.SessionProof(indoorBike = true),
        )
        assertNull(bikeForced.plan)
        assertTrue(bikeForced.confirmation.proof.indoorBike)
        assertTrue(bikeForced.report.confirmations.isEmpty())

        val flagged = propose(
            input(history(), pain = listOf(Pain("pf", "dos", "left", 8, now - DAY, "normal", setOf("zone"), redFlag = true))),
            kind = SessionKind.SWIM, minutes = 45,
        )
        val banned = OnDemandTypedAdapter.from(flagged, pack, now, OnDemandTypedAdapter.SessionProof(supervisedPool = true))
        assertNull(banned.plan)
        assertTrue(banned.refusalReasons.any { it.code == SportReasons.Code.RED_FLAG_PAIN })
        assertTrue(banned.actions.isEmpty())
        assertTrue(banned.report.confirmations.isEmpty())
        assertTrue(banned.confirmation.proof.supervisedPool)
        assertEquals(OnDemandTypedAdapter.EquipmentAccess.NOT_IN_PLAY, banned.confirmation.slots.single().access)
        assertTrue(banned.confirmation.missingBeforeStart.isEmpty())

        val direct = MultisportOnDemand.explain(
            pack, input(history()), now, SessionKind.SWIM, 45,
            input(history()).equipment.filter { it.confirmed }.map { it.id }.toSet(),
        )
        val legacy = OnDemandTypedAdapter.from(direct, request(SessionKind.SWIM, 45), pack, now)
        assertNotNull(legacy.plan)
        assertTrue(legacy.confirmation.slots.single().packRule)
        assertTrue(legacy.report.confirmations.isEmpty())
        assertEquals(setOf(OnDemandConfirmation2027.SUPERVISED_POOL), legacy.confirmation.missingBeforeStart)
        assertFalse(legacy.confirmation.proof.supervisedPool)
        assertFalse(legacy.confirmation.proof.indoorBike)
    }

    private fun said(bridge: OnDemandTypedAdapter.OnDemandBridge): List<String> =
        OnDemandWords.lines(bridge.report, zone, now).linesFr

    private fun without(id: String, base: Input = input(history())) =
        base.copy(equipment = base.equipment.map { if (it.id == id) it.copy(confirmed = false) else it })

    private fun propose(
        input: Input,
        tests: List<TestResult> = emptyList(),
        kind: SessionKind,
        minutes: Int?,
        run: RunSessionsOnDemand.Kind? = null,
        multi: MultisportOnDemand.MultisportSessionKind? = null,
        gym: Boolean = false,
        sessionEquipment: Set<String> = emptySet(),
    ) = SessionOnDemand.proposeExplained(pack, input, now, request(kind, minutes, run, multi, gym, sessionEquipment), tests)

    private fun request(
        kind: SessionKind,
        minutes: Int?,
        run: RunSessionsOnDemand.Kind? = null,
        multi: MultisportOnDemand.MultisportSessionKind? = null,
        gym: Boolean = false,
        sessionEquipment: Set<String> = emptySet(),
    ) = SessionOnDemandRequest(
        kind = kind, minutes = minutes, gymSetup = gym, runKind = run, multisportKind = multi,
        sessionEquipment = sessionEquipment, at = now,
    )

    private fun runRequest(minutes: Int, kind: RunSessionsOnDemand.Kind) = request(SessionKind.RUN, minutes, run = kind)

    private fun input(
        activities: List<Activity> = emptyList(),
        settings: Settings = Settings(easyPace = 390),
        goals: List<Goal> = listOf(goal("run", "run")),
        pain: List<Pain> = emptyList(),
        live: Boolean = false,
        declined: Boolean = false,
    ) = Input(
        activities, goals, pain,
        pack.equipment.map { it.copy(confirmed = true) },
        settings, emptyList(), declined, live, emptyList(),
    )

    private fun goal(id: String, quality: String) =
        Goal(id, "Objectif $id", quality, "general_$quality", null, "qualité", 1.0, now + 60 * DAY, GoalStatus.ACTIVE, now, now)

    private fun activity(id: String, sport: String, daysAgo: Double, minutes: Long, carriedKg: Double? = null): Activity {
        val at = now - (daysAgo * DAY).toLong()
        return Activity(
            id, sport, at, "Europe/Paris", duration = minutes * 60, carriedKg = carriedKg,
            sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
        )
    }

    private fun continuousRun(id: String, minutes: Long): Activity {
        val at = now - 2 * DAY
        val seconds = minutes * 60
        return Activity(
            id, "run", at, "Europe/Paris", duration = seconds, activeDuration = seconds,
            sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
            state = ActivityState.COMPLETED, reviewState = ReviewState.VERIFIED,
            effortContinuity = EffortContinuity.CONTINUOUS,
        )
    }

    private fun history() = listOf(
        activity("run45", "run", 3.0, 45),
        activity("walk40", "walk", 4.0, 40),
        activity("ruck50", "ruck", 5.0, 50, carriedKg = 8.0),
        activity("bike40", "bike", 6.0, 40),
        activity("swim25", "swim", 7.0, 25),
        strength("sq", "squat"),
        strength("pu", "pushup"),
        strength("burpee", "burpee"),
    )

    private fun strength(id: String, exercise: String): Activity = machineSets(id, exercise, Load(LoadKind.BODYWEIGHT))

    private fun machineSets(id: String, exercise: String, load: Load): Activity {
        val at = now - 2 * DAY
        return Activity(
            id, "strength", at, "Europe/Paris", duration = 2400,
            sources = listOf(Source(Origin.MANUAL, "fixture", at = at)),
            sets = (1..3).map { n ->
                com.programmesport.SetResult("$id-$n", "$id-main", exercise, Block.MAIN, n, at, load, reps = 10, rir = 3, techniqueOk = true)
            },
            planned = mapOf("$id-main" to 3),
        )
    }

    private fun leger(daysAgo: Long = 3, stage: Int = 6, shuttle: Int = 9): TestResult {
        val protocol = pack.tests.first { it.id == "leger_20m" }
        val score = ShuttleBenchmark.result(stage, shuttle)
        val at = now - daysAgo * DAY
        return TestResult(
            "ll-$at", protocol.id, score.total.toDouble(), at, true, true, attempt = "ll-$at",
            context = "standardized", version = protocol.version,
            seconds = score.total * 20.0 / ShuttleBenchmark.speed(stage),
            distanceM = score.total * 20.0, lowerIsBetter = false, shuttle = score, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
    }

    private fun cooper(distanceM: Double, daysAgo: Long): TestResult {
        val protocol = pack.tests.first { it.id == "cooper_720" }
        val at = now - daysAgo * DAY
        return TestResult(
            "c-$at", protocol.id, distanceM, at, true, true, context = "standardized", version = protocol.version,
            attempt = "c-$at", seconds = 720.0, distanceM = distanceM,
            conditions = BenchmarkConditions(
                "Piste mesurée", warmupDose = 1,
                course = BenchmarkCourse("track", true, true, 300, 420),
            ),
        )
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val DAY = 86_400_000L
    }
}
