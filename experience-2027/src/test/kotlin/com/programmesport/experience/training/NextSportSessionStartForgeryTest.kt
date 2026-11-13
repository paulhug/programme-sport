package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic independent adversarial inputs; no repository writes or native execution. */
class NextSportSessionStartForgeryTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val source = Session("synthetic-review-source", Plan("synthetic-closed", "Force", "strength", emptyList()),
        now - 3_600_000L, null, stage = Stage.COMPLETE, finished = now - 1_800_000L)
    private val input = Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings(), sessions = listOf(source))
    private val heads = setOf("synthetic-source-head", "synthetic-settings-head")
    private fun request() = NextSportSessionStart.Request(source, 45,
        NextSportSessionStart.identify(NextSportSession.propose(pack, input, now, 45).plan!!,
            NextSportSession.kindOf(source), 45, now), heads)
    private fun approve(r: NextSportSessionStart.Request, shown: Plan = r.shown,
        source: Session? = this.source, currentHeads: Set<String> = heads, input: Input = this.input) =
        NextSportSessionStart.approve(pack, input, emptyList(), source, currentHeads, shown, r, now + 500)

    @Test fun everyPlanMetadataFieldIsCheckedEvenIfTheForgedPreviewProofAgrees() {
        val r = request()
        val mutations = listOf(r.shown.copy(name = "forged name"), r.shown.copy(sport = "swim"),
            r.shown.copy(reasons = r.shown.reasons + "invented reason"), r.shown.copy(calibration = !r.shown.calibration),
            r.shown.copy(engine = "forged engine"), r.shown.copy(parameters = "forged parameters"), r.shown.copy(pack = "forged pack"))
        for (forged in mutations) {
            assertEquals(r.shown.id, forged.id)
            assertNull(approve(r, shown = forged))
            assertNull(approve(r.copy(shown = forged), shown = forged))
        }
        assertEquals(r.shown, approve(r))
    }

    @Test fun changingOnlyOneDoseWithTheSamePlanIdCannotBeApproved() {
        val r = request()
        assertTrue(r.shown.steps.isNotEmpty())
        val forged = r.shown.copy(steps = r.shown.steps.mapIndexed { i, step ->
            if (i == 0) step.copy(rest = step.rest + 1) else step
        })
        assertNull(approve(r, shown = forged))
        assertNull(approve(r.copy(shown = forged)))
        assertEquals(r.shown, approve(r))
    }

    @Test fun deletionOrRevisionOfTheSourceSessionCannotReuseTheSameHeadProof() {
        val r = request()
        assertNull(approve(r, source = null))
        assertNull(approve(r, source = source.copy(plan = source.plan.copy(name = "revised source"))))
        assertNull(approve(r, source = source.copy(finished = source.finished!! + 1)))
        assertEquals(r.shown, approve(r))
    }

    @Test fun aNewPainDeclineOrTimezoneHeadInvalidatesAnOtherwiseIdenticalPlan() {
        val r = request()
        for (newHead in listOf("pain", "declined", "timezone", "equipment")) {
            assertNull(approve(r, currentHeads = heads + "synthetic-$newHead-revision"))
        }
        assertNull(approve(r, currentHeads = heads - "synthetic-source-head"))
        assertEquals(r.shown, approve(r))
    }

    @Test fun forgedIdentityCannotMasqueradeAsAnotherPlanFamilyOrTime() {
        val r = request()
        val kind = NextSportSession.kindOf(source).name.lowercase()
        for (id in listOf("custom-studio-forged", "week-forged", "next-sport-$kind-45-${now + 10000}",
            "next-sport-$kind-45-${source.finished!! - 1}", "next-sport-$kind-45-0$now",
            "next-sport-$kind-30-$now", "on-demand-$kind-$now")) {
            val forged = r.shown.copy(id = id)
            assertNull(id, approve(r.copy(shown = forged)))
        }
        assertEquals(r.shown, approve(r))
    }

    @Test fun currentDeclineCannotBeHiddenByRetainingTheOldRevisionSet() {
        val r = request()
        assertNull(approve(r, input = input.copy(declined = true)))
        assertNull(approve(r, input = input.copy(live = true)))
        assertEquals(r.shown, approve(r))
    }
}
