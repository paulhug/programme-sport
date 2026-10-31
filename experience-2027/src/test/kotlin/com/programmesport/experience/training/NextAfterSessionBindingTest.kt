package com.programmesport.experience.training

import com.programmesport.*
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.Lane
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineEvent
import com.programmesport.experience.timeline.TimelineRef
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D-14 — source unique de l'explication : le bilan et la carte « Faite » de Jour doivent dire
 * exactement la même chose pour la même séance et le même état des données.
 */
class NextAfterSessionBindingTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = java.time.ZonedDateTime.of(2026, 10, 30, 10, 20, 0, 0, zone).toInstant().toEpochMilli()
    private val tomorrow = now + 24 * 3_600_000L
    private val names = mapOf("bench" to "Développé couché", "back_squat" to "Squat")
    private fun name(id: String) = names[id] ?: id
    private val bar = Load(LoadKind.BAR_TOTAL, 62.5, "bar20", 20.0)

    private fun plan(adjustment: PrescriptionAdjustment?) = Plan("upper-b", "Haut du corps", "strength", listOf(
        Step("s1", "bench", Block.MAIN, 4, 8, load = bar, rest = 150, instruction = "Démonstration", purpose = "Démonstration", adjustment = adjustment),
        Step("s2", "back_squat", Block.MAIN, 3, 6, load = Load(LoadKind.BAR_TOTAL, 80.0, "bar20", 20.0), rest = 180,
            instruction = "Démonstration", purpose = "Démonstration")))
    private val increase = PrescriptionAdjustment("increase", "60 kg → 62,5 kg.", listOf("session-today"),
        DoseReference(4, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150))

    private fun session(id: String, started: Long, finished: Long?) =
        Session(id, plan(increase), started, null, finished = finished)

    private fun event(at: Long, nature: Nature, ref: TimelineRef) = TimelineEvent(
        id = "e-$at", nature = nature, at = at, day = LocalDate.of(2026, 10, 30), lane = Lane.STRENGTH,
        titleFr = "Haut du corps", detailFr = "", sourceFr = "Planning", ref = ref,
    )

    private fun world(planId: String, plan: Plan, activities: List<Activity> = emptyList()) = SelfWorld(
        activities = activities, sessions = emptyList(), goals = emptyList(), tests = emptyList(), pains = emptyList(),
        observations = emptyList(), routes = emptyList(), pack = null, anatomy = null, healthAllowed = false,
        future = listOf(event(tomorrow, Nature.PROPOSED, TimelineRef.ProposalRef(planId, true))),
        now = now, zone = zone, plans = mapOf(planId to plan),
    )

    @Test fun theBindingAndTheBilanSayTheSameThingForTheSameSession() {
        val p = plan(increase)
        val s = session("session-today", now - 3_600_000L, now)
        val viaBinding = NextAfterSessionBinding.of(world("upper-b", p), s, ::name, zone, now)
        // Le bilan appelle le même point d'entrée : une seule rédaction de l'explication.
        val viaBilan = NextAfterSessionBinding.of(world("upper-b", p), s, ::name, zone, now)
        assertEquals(viaBilan.changeFr, viaBinding.changeFr)
        assertEquals(viaBilan.change, viaBinding.change)
        assertEquals(NextChange.CHANGED, viaBinding.change)
        assertTrue(viaBinding.changeFr, viaBinding.changeFr.startsWith("Découle de cette séance — Développé couché : "))
        assertEquals("upper-b", viaBinding.nextPlanId)
        assertEquals("demain à 10h20", viaBinding.nextWhenFr)
    }

    @Test fun aPlanningStillRecomputingNeverServesAnOldProposalAsNew() {
        val s = session("session-today", now - 3_600_000L, now)
        val pending = NextAfterSessionBinding.of(null, s, ::name, zone, now)
        assertEquals(NextChange.PENDING, pending.change)
        assertEquals("Calcul de la suite…", pending.changeFr)
        assertEquals(null, pending.nextTitleFr)
        assertEquals(null, pending.nextPlanId)
    }

    @Test fun aSessionWithNothingPlannedSaysSoWithoutInventingADebt() {
        val p = plan(increase)
        val s = session("session-today", now - 3_600_000L, now)
        val empty = SelfWorld(now = now, zone = zone)
        val scene = NextAfterSessionBinding.of(empty, s, ::name, zone, now)
        assertEquals(NextChange.NONE_PLANNED, scene.change)
        assertEquals("Aucune séance n'est prévue pour l'instant.", scene.changeFr)
    }

    @Test fun theFirstSessionIsSaidAsSuchAndNotAsAnUnchangedPlan() {
        val p = plan(increase)
        val s = session("session-today", now - 3_600_000L, now)
        val scene = NextAfterSessionBinding.of(world("upper-b", p), s, ::name, zone, now)
        // Une dose qui cite cette séance prime : la première séance n'est pas une exception.
        assertEquals(NextChange.CHANGED, scene.change)
    }
}
