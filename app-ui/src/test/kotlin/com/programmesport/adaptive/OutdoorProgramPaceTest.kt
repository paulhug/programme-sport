package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.SampleUse
import com.programmesport.outing.ActivityRecorder
import com.programmesport.outing.OutdoorKind
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class OutdoorProgramPaceTest {
    private fun plan() = Plan("specific", "Allure spécifique", "run", listOf(
        Step("work", "run", Block.MAIN, 2, seconds = 60, rest = 30, paceLow = 300, paceHigh = 310,
            instruction = "Allure prévue", purpose = "Course")))

    @Test fun prescribedRepetitionsAndRecoveriesKeepExactDose() {
        val controller = OutdoorProgramPaceController()
        val segments = controller.segments(plan())
        assertEquals(listOf(60, 30, 60), segments.map { it.seconds })
        assertEquals(listOf(300, null, 300), segments.map { it.low })
        assertEquals("5:00 à 5:10/km", segments.first().targetFr)
    }

    @Test fun pausesAndMissingSignalNeverCompleteAnUnobservedBlock() {
        val controller = OutdoorProgramPaceController()
        controller.start(plan())
        controller.onFix(1_000)
        controller.onFix(21_000)
        assertEquals(20_000L, controller.state.value.elapsedMs)
        controller.hold()
        controller.onFix(100_000)
        assertEquals(20_000L, controller.state.value.elapsedMs)
        controller.onFix(200_000)
        assertEquals(20_000L, controller.state.value.elapsedMs)
        assertNotNull(controller.state.value.message)
        controller.onFix(220_000)
        val cue = controller.onFix(240_000)
        assertEquals(1, controller.state.value.index)
        assertTrue(cue!!.contains("Récupération"))
        assertEquals(0L, controller.state.value.elapsedMs)
    }

    @Test fun distanceDoseAndOtherSportsAreNeverTurnedIntoInventedDurations() {
        val controller = OutdoorProgramPaceController()
        val plan = plan()
        assertTrue(controller.segments(plan.copy(sport = "bike")).isEmpty())
        val distances = controller.segments(plan.copy(steps = plan.steps.map { it.copy(seconds = null, distanceM = 1000.0) }))
        assertEquals(listOf(1000.0, null, 1000.0), distances.map { it.distanceM })
        assertEquals(listOf(null, 30, null), distances.map { it.seconds })
        assertTrue(controller.segments(plan.copy(steps = plan.steps.map { it.copy(distanceM = 1000.0) })).isEmpty())
        assertTrue(controller.segments(plan.copy(steps = plan.steps.map { it.copy(paceLow = 310, paceHigh = 300) })).isEmpty())
    }

    private fun distancePlan() = plan().let { plan -> plan.copy(steps = plan.steps.map { it.copy(seconds = null, distanceM = 1000.0) }) }

    @Test fun distanceStartsAtFirstNewFixAndNeverConvertsOvershootIntoRecoveryTime() {
        val controller = OutdoorProgramPaceController()
        controller.start(distancePlan())
        controller.onFix(0, 1000.0, SampleUse.ACCEPTED)
        assertEquals(0.0, controller.state.value.measuredM, .001)
        assertEquals(0, controller.state.value.index)
        controller.onFix(1_000, 1050.0, SampleUse.ACCEPTED)
        assertEquals(50.0, controller.state.value.measuredM, .001)
        controller.onFix(11_000, 1500.0, SampleUse.ACCEPTED)
        assertEquals(500.0, controller.state.value.measuredM, .001)
        val cue = controller.onFix(21_000, 2100.0, SampleUse.ACCEPTED)
        assertTrue(cue!!.contains("Récupération"))
        assertEquals(1, controller.state.value.index)
        assertEquals(0L, controller.state.value.elapsedMs)
        controller.onFix(31_000, 2180.0, SampleUse.ACCEPTED)
        controller.onFix(41_000, 2260.0, SampleUse.ACCEPTED)
        controller.onFix(51_000, 2340.0, SampleUse.ACCEPTED)
        assertEquals(2, controller.state.value.index)
        assertEquals(0.0, controller.state.value.measuredM, .001)
        controller.onFix(61_000, 2400.0, SampleUse.ACCEPTED)
        assertEquals(60.0, controller.state.value.measuredM, .001)
    }

    @Test fun rejectedFixesAndPausesCannotBridgeDistanceAcrossMissingEvidence() {
        val controller = OutdoorProgramPaceController()
        controller.start(distancePlan())
        controller.onFix(0, 0.0, SampleUse.ACCEPTED)
        controller.onFix(1_000, 10.0, SampleUse.ACCEPTED)
        controller.onFix(11_000, 110.0, SampleUse.ACCEPTED)
        controller.onFix(21_000, 9000.0, SampleUse.GAP)
        controller.onFix(31_000, 110.0, SampleUse.ACCEPTED)
        assertEquals(110.0, controller.state.value.measuredM, .001)
        controller.onFix(41_000, 160.0, SampleUse.ACCEPTED)
        assertEquals(160.0, controller.state.value.measuredM, .001)
        controller.hold()
        controller.onFix(91_000, 5000.0, SampleUse.ACCEPTED)
        assertEquals(160.0, controller.state.value.measuredM, .001)
        controller.onFix(101_000, 5010.0, SampleUse.ACCEPTED)
        assertEquals(170.0, controller.state.value.measuredM, .001)
        assertEquals(0, controller.state.value.index)
    }

    @Test fun noDistanceIsInferredFromElapsedTimeOrMissingScalar() {
        val controller = OutdoorProgramPaceController()
        controller.start(distancePlan())
        (0L..300_000L step 10_000L).forEach { controller.onFix(it) }
        assertEquals(0, controller.state.value.index)
        assertEquals(0.0, controller.state.value.measuredM, .001)
        assertFalse(controller.state.value.finished)
    }

    @Test fun anotherRecordingCannotAdvanceThePreparedSessionEvenAtTheSameDistance() {
        val controller = OutdoorProgramPaceController()
        controller.start(distancePlan(), "outing-a")
        controller.onFix(0, 0.0, SampleUse.ACCEPTED, "outing-a")
        controller.onFix(1_000, 100.0, SampleUse.ACCEPTED, "outing-a")
        controller.onFix(11_000, 5000.0, SampleUse.ACCEPTED, "outing-b")
        assertEquals(0, controller.state.value.index)
        assertEquals(100.0, controller.state.value.measuredM, .001)
        assertTrue(controller.state.value.message!!.contains("autre sortie"))
        controller.onFix(21_000, 5000.0, SampleUse.ACCEPTED, "outing-a")
        assertEquals(100.0, controller.state.value.measuredM, .001)
        controller.onFix(31_000, 5050.0, SampleUse.ACCEPTED, "outing-a")
        assertEquals(150.0, controller.state.value.measuredM, .001)
    }

    @Test fun recorderFilteredJumpCannotCompleteADistanceBlock() {
        val recorder = ActivityRecorder("outing", OutdoorKind.RUN)
        recorder.start(Instant.EPOCH)
        val controller = OutdoorProgramPaceController()
        val plan = distancePlan().let { plan -> plan.copy(steps = plan.steps.map { it.copy(sets = 1, distanceM = 250.0) }) }
        controller.start(plan, "outing")
        fun feed(at: Long, longitude: Double): SampleUse {
            val sample = recorder.accept(0.0, longitude, Instant.ofEpochMilli(at), 5.0, null)
            val metrics = recorder.metrics()
            controller.onFix(at, metrics.distanceM, sample.use, metrics.id)
            return sample.use
        }
        feed(0, 0.0)
        feed(10_000, .001)
        assertEquals(SampleUse.JUMP, feed(20_000, 1.0))
        assertFalse(controller.state.value.finished)
        assertTrue(controller.state.value.measuredM in 110.0..112.0)
        feed(30_000, .002)
        feed(40_000, .003)
        assertFalse(controller.state.value.finished)
        feed(50_000, .004)
        assertTrue(controller.state.value.finished)
    }

    @Test fun finishingOnlyStopsCuesAndCanBeExplicitlyCleared() {
        val controller = OutdoorProgramPaceController()
        controller.start(plan())
        (0L..150_000L step 10_000L).forEach { controller.onFix(it) }
        assertTrue(controller.state.value.finished)
        assertFalse(controller.state.value.active)
        controller.stop()
        assertNull(controller.state.value.planId)
    }

    @Test fun outcomeKeepsOnlyTheLastExplicitlyLinkedRecordingAndResetErasesIt() {
        val controller = OutdoorProgramPaceController()
        controller.start(plan(), "outing-a")
        controller.onFix(0, 0.0, SampleUse.ACCEPTED, "outing-a")
        controller.onFix(20_000, 20.0, SampleUse.ACCEPTED, "outing-a")
        controller.stop()
        assertEquals("outing-a", controller.lastReading.value?.recordingId)
        assertEquals(20_000L, requireNotNull(controller.lastReading.value).elapsedMs)
        assertFalse(controller.lastReading.value!!.finished)
        assertNull(controller.state.value.planId)
        controller.start(plan(), "outing-b")
        assertNull(controller.lastReading.value)
        controller.stop()
        controller.clear()
        assertNull(controller.lastReading.value)
    }

    @Test fun strengthOrMobilityBetweenRunsCannotBeSilentlySkippedByGps() {
        val run = plan().steps.single().copy(sets = 1, seconds = 10, rest = 0)
        val mobility = Step("mobility", "hip90", Block.MOBILITY, 1, seconds = 30, rest = 0,
            instruction = "Mobilité douce.", purpose = "Conserver la mobilité.")
        val plan = plan().copy(steps = listOf(run, mobility, run.copy(id = "cooldown", block = Block.COOLDOWN)))
        val controller = OutdoorProgramPaceController()
        controller.start(plan)
        controller.onFix(0)
        controller.onFix(10_000)
        assertTrue(controller.state.value.current!!.manual)
        controller.onFix(20_000)
        controller.onFix(30_000)
        assertEquals(1, controller.state.value.index)
        assertEquals(0L, controller.state.value.elapsedMs)
        assertNotNull(controller.continueAfterManual())
        controller.onFix(40_000)
        assertFalse(controller.state.value.finished)
        controller.onFix(50_000)
        assertTrue(controller.state.value.finished)
        assertNull(controller.continueAfterManual())
    }
    @Test fun linkedProgrammeRequiresJournalAdmissionAndNeverCreditsTheUnconfirmedDistanceLater() {
        val controller=OutdoorProgramPaceController()
        controller.start(distancePlan(),"outing")
        controller.onFix(0,0.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(10_000,100.0,SampleUse.ACCEPTED,"outing")
        controller.onFix(20_000,9000.0,null,"outing")
        assertEquals(100.0,controller.state.value.measuredM,.001)
        assertEquals(0,controller.state.value.index)
        assertTrue(controller.state.value.message!!.contains("non confirmée"))
        controller.onFix(30_000,10000.0,SampleUse.ACCEPTED,"outing")
        assertEquals(100.0,controller.state.value.measuredM,.001)
        controller.onFix(40_000,10050.0,SampleUse.ACCEPTED,"outing")
        assertEquals(150.0,controller.state.value.measuredM,.001)
        assertEquals("outing",controller.state.value.recordingId)
        assertFalse(controller.state.value.finished)
    }

}
