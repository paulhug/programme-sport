package com.programmesport.experience.training

import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.SportPlanner
import com.programmesport.Stage
import com.programmesport.Step
import com.programmesport.Block
import com.programmesport.SessionOnDemandPlan
import com.programmesport.SessionOnDemandProposal
import com.programmesport.SessionOnDemandRequest
import com.programmesport.SessionKind
import com.programmesport.experience.today.PlannedSession
import com.programmesport.experience.today.Trajectory
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Chantier F — la semaine sportive vivante : identité, justification, ce qui n'est pas placé, et
 * l'absence de dette.
 */
class SportWeek2027Test {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-30T08:20:00Z")

    private fun plan(id: String, name: String, reasons: List<String>) = Plan(id, name, "strength", listOf(
        Step("s1", "bench", Block.MAIN, 4, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150,
            instruction = "Démonstration", purpose = "Démonstration")),
        reasons = reasons)

    private fun goal(id: String) = Goal(id, "Objectif $id", null, "reps", null, "reps", 1.0, null, GoalStatus.ACTIVE, 0L, 0L)

    /** Un créneau placé à 17h00 heure de Paris, le jour de `now` (Paris = UTC+1 le 30/10/2026). */
    private val slotAt = Instant.parse("2026-10-30T16:00:00Z").toEpochMilli()
    private val dayAt = Instant.parse("2026-10-30T00:00:00+01:00").toEpochMilli()

    private fun proposal(plan: Plan, at: Long, reason: String) = SportPlanner.ProposedSession(
        slot = SportPlanner.FreeSlot(dayAt = dayAt, startMinute = 17 * 60, minutes = 60, startAt = at),
        proposal = SessionOnDemandProposal(
            request = SessionOnDemandRequest(SessionKind.STRENGTH, 60, at = now.toEpochMilli()),
            plan = SessionOnDemandPlan(plan, 55, emptyList(), listOf(goal("g1")), listOf("Ta charge progresse.")),
            blockers = emptyList(), notices = emptyList(),
        ),
        reason = reason,
    )

    private fun trajectory(vararg plans: Plan) = Trajectory.Ready(plans.map { PlannedSession(it, 55, "modérée", "haute", listOf("Force"), null) })

    @Test fun everyProposalKeepsItsIdentityAndItsJustification() {
        val coach = plan("coach-1", "Haut du corps", listOf("Tu vises un objectif de force."))
        val placed = plan("placed-1", "Course facile", listOf("Ta course facile est reconstruite sur tes sorties réelles."))
        val scene = SportWeek2027.scene(SportWeekInputs(
            trajectory = trajectory(coach),
            planning = SportPlanner.Plan(emptyList(), listOf(proposal(placed, slotAt, "Séance placée dans un créneau libre.")), emptyList(), 7),
            now = now, zone = zone,
        ))
        assertEquals(2, scene.proposals.size)
        // Le planning passe devant : une proposition n'est comptée qu'une fois.
        assertEquals("placed-1", scene.proposals[0].planId)
        assertEquals(SportWeek2027.SOURCE_PLANNING, scene.proposals[0].sourceFr)
        assertEquals("aujourd'hui à 17h00", scene.proposals[0].whenFr)
        assertTrue(scene.proposals[0].whyFr.first(), scene.proposals[0].whyFr.first().startsWith("Séance placée dans un créneau libre."))
        // La justification du Coach est là, mot pour mot.
        assertEquals("coach-1", scene.proposals[1].planId)
        assertEquals(SportWeek2027.SOURCE_COACH, scene.proposals[1].sourceFr)
        assertEquals(listOf("Tu vises un objectif de force."), scene.proposals[1].whyFr)
        // Une proposition du Coach n'a pas de date inventée.
        assertNull(scene.proposals[1].whenFr)
    }

    @Test fun theSameProposalIsNeverCountedTwice() {
        val p = plan("same", "Haut du corps", listOf("Raison."))
        val scene = SportWeek2027.scene(SportWeekInputs(
            trajectory = trajectory(p),
            planning = SportPlanner.Plan(emptyList(), listOf(proposal(p, slotAt, "Placée.")), emptyList(), 7),
            now = now, zone = zone,
        ))
        assertEquals(1, scene.proposals.size)
        assertEquals("same", scene.proposals[0].planId)
    }

    @Test fun whatIsNotPlacedIsSaidWithItsReason() {
        val scene = SportWeek2027.scene(SportWeekInputs(
            trajectory = trajectory(),
            planning = SportPlanner.Plan(emptyList(), emptyList(), listOf("Objectif 10 km : aucun créneau libre."), 7,
                refusals = listOf(SportPlanner.PlanningRefusal("g1", SportPlanner.PlanningRefusal.Code.SLOT_TOO_SHORT, terminal = true, facts = SportPlanner.PlanningRefusal.Facts()))),
            now = now, zone = zone,
        ))
        assertEquals(2, scene.notPlacedFr.size)
        assertTrue(scene.notPlacedFr[0], scene.notPlacedFr[0].contains("aucun créneau libre"))
        assertTrue(scene.notPlacedFr[1], scene.notPlacedFr[1].contains("trop court"))
    }

    @Test fun anUnfinishedSessionIsNeverADebt() {
        val stopped = Session("s1", plan("p", "Haut du corps", emptyList()), now.toEpochMilli() - 3_600_000L, null,
            stage = Stage.ABORTED, actual = listOf(), finished = now.toEpochMilli())
        val scene = SportWeek2027.scene(SportWeekInputs(
            trajectory = trajectory(), sessions = listOf(stopped), now = now, zone = zone,
        ))
        assertTrue(scene.noDebtFr!!, scene.noDebtFr.contains("pas à rattraper"))
    }

    @Test fun aCompletedWeekCarriesNoDebtLine() {
        val done = Session("s1", plan("p", "Haut du corps", emptyList()), now.toEpochMilli() - 3_600_000L, null,
            stage = Stage.COMPLETE, actual = listOf(), finished = now.toEpochMilli())
        val scene = SportWeek2027.scene(SportWeekInputs(
            trajectory = trajectory(), sessions = listOf(done), now = now, zone = zone,
        ))
        assertNull(scene.noDebtFr)
    }

    @Test fun anUnfinishedSessionFromEarlierInTheWeekStillCarriesNoDebt() {
        // La séance a été interrompue le jeudi 29 octobre ; on est le vendredi 30 octobre : la
        // semaine la contient. Elle n'a pas à être rattrapée — et le compteur voisin compte la
        // semaine entière, pas la journée.
        val stopped = Session("s1", plan("p", "Haut du corps", emptyList()),
            Instant.parse("2026-10-29T17:00:00Z").toEpochMilli(), null,
            stage = Stage.ABORTED, actual = listOf(), finished = Instant.parse("2026-10-29T17:10:00Z").toEpochMilli())
        val scene = SportWeek2027.scene(SportWeekInputs(
            trajectory = trajectory(), sessions = listOf(stopped), now = now, zone = zone,
        ))
        assertTrue("la séance interrompue de la semaine ne crée pas de dette : ${scene.noDebtFr}",
            scene.noDebtFr != null && scene.noDebtFr!!.contains("pas à rattraper"))
    }
    @Test fun aFutureSessionCannotBelongToTheWeekObservedToday() {
        val tomorrow=now.plusSeconds(24*3600).toEpochMilli()
        val future=Session("SYNTHETIC-future",plan("future","Séance future",emptyList()),tomorrow,null,
            stage=Stage.ABORTED,actual=emptyList(),finished=tomorrow+60_000)
        val scene=SportWeek2027.scene(SportWeekInputs(trajectory=trajectory(),sessions=listOf(future),now=now,zone=zone))
        assertNull("la note cette semaine ne doit jamais inclure demain",scene.noDebtFr)
    }

    @Test fun theWeekCounterCannotIncludeASessionAfterTheObservedDay() {
        val tomorrow=now.plusSeconds(24*3600).toEpochMilli()
        val actual=com.programmesport.SetResult("SYNTHETIC-set","s1","bench",Block.MAIN,1,tomorrow+30_000,
            Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0),reps=8)
        val future=Session("SYNTHETIC-future",plan("future","Séance future",emptyList()),tomorrow,null,
            stage=Stage.COMPLETE,actual=listOf(actual),finished=tomorrow+60_000)
        val scene=TrainingHome.scene(TrainingHomeInputs(trajectory(),null,listOf(future),emptyMap(),now,zone))
        val none=TrainingHome.scene(TrainingHomeInputs(trajectory(),null,emptyList(),emptyMap(),now,zone))
        assertEquals("le compteur cette semaine exclut les jours futurs",none.weekFr,scene.weekFr)
    }

}
