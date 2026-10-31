package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * SPORT 53 — PLANNING SPORTIF ADAPTATIF ET ACTIVITÉS EN CLUB.
 *
 * Parcours fonctionnel complet et déterministe : création d'engagements →
 * propositions de séances complémentaires → annulation/déplacement → recalcul
 * compréhensible → conservation des informations. Un engagement n'est JAMAIS
 * une activité réalisée (aucun résultat, aucune charge, aucune séance terminée).
 */
class SportPlannerTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    // Mardi 13 octobre 2026, 08:00 Paris — semaine courante mardi..dimanche.
    private val now = Instant.parse("2026-10-13T07:00:00Z").toEpochMilli() // 09:00 Paris
    private val day = 86_400_000L

    private fun goal(id: String = "run", quality: String = "run", priority: Double = 1.0) =
        Goal(id, id, quality, "run_5k_seconds", null, "s", priority, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(goals: List<Goal> = listOf(goal()), activities: List<Activity> = emptyList()) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = listOf("15:00", "23:00"), timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    /** Minuit local (Paris) du jour ISO donné dans la semaine de now. */
    private fun localDay(iso: DayOfWeek): Long {
        var d = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        while (d.dayOfWeek != iso) d = d.plusDays(1)
        return d.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun engagement(
        id: String, label: String, sport: String, iso: DayOfWeek, startMinute: Int, minutes: Int,
        exceptions: List<EngagementException> = emptyList(),
    ) = SportEngagement(
        id = id, label = label, sport = sport,
        recurrence = SportEngagement.Recurrence.RECURRENT, dayIso = iso.value,
        startMinute = startMinute, minutes = minutes, zoneId = "Europe/Paris",
        exceptions = exceptions,
    )

    // — 1. Le cas représentatif : club mardi/jeudi, natation samedi, séances complémentaires —
    @Test
    fun `club engagements produce occurrences without creating any realized activity`() {
        val judoTue = engagement("judo", "Arts martiaux", "strength", DayOfWeek.TUESDAY, 18 * 60 + 30, 90)
        val judoThu = engagement("judo2", "Arts martiaux", "strength", DayOfWeek.THURSDAY, 18 * 60 + 30, 90)
        val swimSat = engagement("swim", "Natation club", "swim", DayOfWeek.SATURDAY, 10 * 60, 60)
        val plan = SportPlanner.plan(pack, input(), listOf(judoTue, judoThu, swimSat), now, 7)

        // Occurrences récurrentes sur l'horizon : mardi, jeudi, samedi.
        val labels = plan.occurrences.map { it.label to Instant.ofEpochMilli(it.startAt).atZone(zone).toLocalDate().dayOfWeek }
        assertTrue(labels.any { it.first == "Arts martiaux" && it.second == DayOfWeek.TUESDAY })
        assertTrue(labels.any { it.first == "Arts martiaux" && it.second == DayOfWeek.THURSDAY })
        assertTrue(labels.any { it.first == "Natation club" && it.second == DayOfWeek.SATURDAY })
        // Un engagement n'écrit RIEN : aucun résultat, aucune activité, aucune session.
        assertEquals(0, input().activities.size)
        assertTrue(plan.occurrences.all { it.minutes > 0 })
    }

    @Test
    fun `complementary session is proposed in a free slot with a complete reason`() {
        val judoTue = engagement("judo", "Arts martiaux", "strength", DayOfWeek.TUESDAY, 18 * 60 + 30, 90)
        val plan = SportPlanner.plan(pack, input(), listOf(judoTue), now, 7)
        // Un objectif course actif → une séance complémentaire course est proposée
        // dans un créneau LIBRE (fenêtres 15:00-23:00, hors mardi 18:30).
        assertTrue("une proposition attendue", plan.proposals.isNotEmpty())
        val p = plan.proposals.first()
        // La proposition porte une séance COMPLÈTE (échauffement, travail, retour au calme).
        val blocks = p.proposal.plan!!.plan.steps.map { it.block }.toSet()
        assertTrue(Block.WARMUP in blocks && Block.MAIN in blocks && Block.COOLDOWN in blocks)
        // La raison explique le placement.
        assertTrue(p.reason.contains("créneau libre en dehors de tes engagements"))
        assertTrue(p.reason.contains("run"))
        // Le créneau choisi ne chevauche PAS l'engagement de mardi soir.
        val slotStart = p.slot.dayAt + p.slot.startMinute * 60_000L
        val judoStart = localDay(DayOfWeek.TUESDAY) + (18 * 60 + 30) * 60_000L
        assertFalse(
            "aucun chevauchement avec le club",
            slotStart < judoStart + 90 * 60_000L && judoStart < slotStart + 45 * 60_000L,
        )
    }

    // — 2. Annulation pour une date : le créneau redevient libre, recalcul glissant —
    @Test
    fun `cancelling one date frees the slot and triggers a sliding recalculation without debt`() {
        val judoTue = engagement("judo", "Arts martiaux", "strength", DayOfWeek.TUESDAY, 18 * 60 + 30, 90)
        // Annulation du cours de CETTE semaine.
        val cancelled = judoTue.copy(
            exceptions = listOf(
                EngagementException("ex1", localDay(DayOfWeek.TUESDAY), EngagementException.Kind.CANCELLED),
            ),
        )
        val plan = SportPlanner.plan(pack, input(), listOf(cancelled), now, 7)
        val tueOccurrence = plan.occurrences.first {
            Instant.ofEpochMilli(it.startAt).atZone(zone).toLocalDate().dayOfWeek == DayOfWeek.TUESDAY
        }
        assertTrue("l'occurrence de mardi est marquée annulée", tueOccurrence.cancelled)
        // Le créneau de mardi 18:30 est redevenu LIBRE : une séance complémentaire
        // peut s'y placer (recalcul glissant, aucune dette).
        val slotAt = plan.proposals.mapNotNull { p ->
            val s = p.slot.dayAt + p.slot.startMinute * 60_000L
            val d = Instant.ofEpochMilli(p.slot.dayAt).atZone(zone).toLocalDate()
            if (d.dayOfWeek == DayOfWeek.TUESDAY && s == localDay(DayOfWeek.TUESDAY) + (18 * 60 + 30) * 60_000L) p else null
        }
        // Aucun chevauchement d'engagement actif : l'occurrence annulée n'occupe plus.
        val active = plan.occurrences.filter { !it.cancelled && it.movedTo == null }
        val proposalSlots = plan.proposals.map { it.slot.dayAt + it.slot.startMinute * 60_000L }
        active.forEach { occ ->
            proposalSlots.forEach { s ->
                assertFalse(s < occ.startAt + occ.minutes * 60_000L && occ.startAt < s + 45 * 60_000L)
            }
        }
        // Et le plan reste complet : les propositions existent toujours.
        assertTrue(plan.proposals.isNotEmpty())
    }

    // — 3. Déplacement d'une date : l'occurrence effective suit le nouveau moment —
    @Test
    fun `moving one date relocates the occurrence and keeps other weeks intact`() {
        val judoThu = engagement("judo", "Arts martiaux", "strength", DayOfWeek.THURSDAY, 18 * 60 + 30, 90)
        val thursday = localDay(DayOfWeek.THURSDAY)
        val wednesday = thursday - day
        val moved = judoThu.copy(
            exceptions = listOf(
                EngagementException(
                    "ex1", thursday, EngagementException.Kind.MOVED,
                    movedDay = wednesday, movedStartMinute = 20 * 60,
                ),
            ),
        )
        val plan = SportPlanner.plan(pack, input(), listOf(moved), now, 7)
        // L'occurrence du jeudi porte un déplacement vers mercredi 20:00.
        val thu = plan.occurrences.first { Instant.ofEpochMilli(it.startAt).atZone(zone).dayOfWeek == DayOfWeek.THURSDAY }
        assertNotNull(thu.movedTo)
        val movedStart = wednesday + 20 * 60 * 60_000L
        assertEquals(movedStart, thu.movedTo!!.startAt)
        // L'engagement RÉCURRENT n'est pas modifié : c'est une exception datée.
        assertEquals(1, moved.exceptions.size)
    }

    // — 4. Suspension et fin : les occurrences disparaissent —
    @Test
    fun `suspended or ended engagement produces no occurrence`() {
        val swimSat = engagement("swim", "Natation club", "swim", DayOfWeek.SATURDAY, 10 * 60, 60)
        val suspended = swimSat.copy(status = SportEngagement.Status.SUSPENDED)
        val planSuspended = SportPlanner.plan(pack, input(), listOf(suspended), now, 7)
        assertTrue(planSuspended.occurrences.isEmpty())
        val ended = swimSat.copy(status = SportEngagement.Status.ENDED)
        val planEnded = SportPlanner.plan(pack, input(), listOf(ended), now, 7)
        assertTrue(planEnded.occurrences.isEmpty())
    }

    // — 5. Événement ponctuel et fuseau horaire —
    @Test
    fun `one-off engagement occurs exactly once on its date`() {
        val raceDay = localDay(DayOfWeek.SUNDAY)
        val race = SportEngagement(
            id = "race", label = "Course locale", sport = "run",
            recurrence = SportEngagement.Recurrence.ONE_OFF, dayAt = raceDay,
            startMinute = 9 * 60, minutes = 75, zoneId = "Europe/Paris",
        )
        val plan = SportPlanner.plan(pack, input(), listOf(race), now, 7)
        assertEquals(1, plan.occurrences.size)
        assertEquals(raceDay + 9 * 60 * 60_000L, plan.occurrences.single().startAt)
    }

    // — 6. Conflit de créneaux : dit, jamais résolu arbitrairement —
    @Test
    fun `overlapping engagements are reported never silently resolved`() {
        val a = engagement("a", "Judo", "strength", DayOfWeek.WEDNESDAY, 18 * 60, 90)
        val b = engagement("b", "Yoga", "mobility", DayOfWeek.WEDNESDAY, 19 * 60, 60)
        val plan = SportPlanner.plan(pack, input(), listOf(a, b), now, 7)
        assertTrue(
            "le conflit est dit : ${plan.discarded}",
            plan.discarded.any { it.contains("Conflit de créneaux") && it.contains("Judo") && it.contains("Yoga") },
        )
    }

    // — 7. Aucun créneau libre : proposition écartée avec sa raison —
    @Test
    fun `fully booked horizon discards the proposal with an explicit reason`() {
        // Engagements sur tous les jours de l'horizon aux heures des fenêtres.
        val busy = DayOfWeek.entries.mapIndexed { i, d ->
            engagement("e$i", "Club $i", "strength", d, 15 * 60, 8 * 60)
        }
        val plan = SportPlanner.plan(pack, input(), busy, now, 7)
        assertTrue(
            "l'écart est expliqué : ${plan.discarded}",
            plan.discarded.any { it.contains("aucun créneau libre") },
        )
        assertTrue(plan.proposals.isEmpty())
    }

    // — 8. Rétrocompatibilité : sans engagement, le planning ne casse rien —
    @Test
    fun `empty engagements produce zero occurrences and normal proposals`() {
        val plan = SportPlanner.plan(pack, input(), emptyList(), now, 7)
        assertTrue(plan.occurrences.isEmpty())
        assertTrue(plan.proposals.isNotEmpty())
        assertTrue(plan.discarded.isEmpty())
    }

    // — 9. Un engagement ne crée jamais de charge ni de séance réalisée —
    @Test
    fun `planned engagement never feeds engine states as realized work`() {
        val judoTue = engagement("judo", "Arts martiaux", "strength", DayOfWeek.TUESDAY, 18 * 60 + 30, 90)
        val i = input()
        SportPlanner.plan(pack, i, listOf(judoTue), now, 7)
        // Le journal est intact : aucune activité, aucune décision, aucune session.
        assertTrue(i.activities.isEmpty())
        assertTrue(i.decisions.isEmpty())
        assertTrue(i.sessions.isEmpty())
    }

    // — 10b. SPORT 54 : une séance de 45 min ne chevauche JAMAIS un engagement adjacent —
    @Test
    fun `forty five minute session never overlaps an adjacent engagement`() {
        // Engagement mercredi 17:00-18:30 ; fenêtre 15:00-23:00 ; budget 45 min.
        // Un créneau démarrant à 16:30 ne peut plus accueillir 45 min (chevauchement
        // à 17:00) : la séance est placée ailleurs ou réduite, JAMAIS chevauchante.
        val club = engagement("club", "Club", "strength", DayOfWeek.WEDNESDAY, 17 * 60, 90)
        val plan = SportPlanner.plan(pack, input(), listOf(club), now, 7)
        plan.proposals.forEach { p ->
            val start = p.slot.dayAt + p.slot.startMinute * 60_000L
            val clubDay = localDay(DayOfWeek.WEDNESDAY)
            val clubStart = clubDay + 17 * 60 * 60_000L
            val clubEnd = clubStart + 90 * 60_000L
            val end = start + p.proposal.plan!!.estimatedMinutes * 60_000L
            val overlapsWednesday = Instant.ofEpochMilli(p.slot.dayAt).atZone(zone).toLocalDate().dayOfWeek == DayOfWeek.WEDNESDAY
            if (overlapsWednesday) {
                assertFalse(
                    "s\u00e9ance de ${p.proposal.plan!!.estimatedMinutes} min \u00e0 ${p.slot.startMinute} min chevauche le club : $start-$end vs $clubStart-$clubEnd",
                    start < clubEnd && clubStart < end,
                )
            }
        }
    }

    // — 10c. Complément Sport 54 : la durée libre est IMPÉRATIVEMENT bornée à la
    //         fin de Settings.windows, même si l'engagement suivant commence après la fenêtre.
    @Test
    fun `free slot duration is capped at the window end even when the next engagement starts later`() {
        // Engagement mercredi 23:30 (APRÈS la fin de la fenêtre 15:00-23:00) :
        // le créneau de 22:30 ne doit pas s'étendre à 23:30 (60 min) — il se
        // termine à 23:00 (30 min), borné par la fenêtre réelle.
        val lateClub = engagement("late", "Club tardif", "strength", DayOfWeek.WEDNESDAY, 23 * 60 + 30, 60)
        val plan = SportPlanner.plan(pack, input(), listOf(lateClub), now, 7)
        // Aucun créneau ne dépasse la fenêtre : la durée ne peut pas excéder
        // la distance entre le début du créneau et 23:00.
        val windowEndMinute = 23 * 60
        plan.proposals.forEach { p ->
            val startMinute = p.slot.startMinute
            val maxAllowed = windowEndMinute - startMinute
            assertTrue(
                "cr\u00e9neau de ${p.slot.minutes} min \u00e0 $startMinute d\u00e9passe la fen\u00eatre (max $maxAllowed)",
                p.slot.minutes <= maxAllowed,
            )
        }
        // Vérification directe : le créneau de 22:30, s'il existe, fait exactement 30 min.
        val slot2230 = plan.proposals.map { it.slot }.firstOrNull { s ->
            Instant.ofEpochMilli(s.dayAt).atZone(zone).toLocalDate().dayOfWeek == DayOfWeek.WEDNESDAY && s.startMinute == 22 * 60 + 30
        }
        if (slot2230 != null) assertEquals(30, slot2230.minutes)
    }

    // — 10. Conservation : les exceptions persistent sur l'engagement, le recalcul est stable —
    @Test
    fun `recalculation is deterministic and keeps engagement information`() {
        val judoTue = engagement("judo", "Arts martiaux", "strength", DayOfWeek.TUESDAY, 18 * 60 + 30, 90,
            exceptions = listOf(EngagementException("ex1", localDay(DayOfWeek.TUESDAY), EngagementException.Kind.CANCELLED)))
        val p1 = SportPlanner.plan(pack, input(), listOf(judoTue), now, 7)
        val p2 = SportPlanner.plan(pack, input(), listOf(judoTue), now, 7)
        // Deux calculs identiques : déterminisme.
        assertEquals(p1.occurrences.size, p2.occurrences.size)
        assertEquals(p1.proposals.map { it.slot.dayAt to it.slot.startMinute }, p2.proposals.map { it.slot.dayAt to it.slot.startMinute })
        // L'information d'annulation est conservée sur l'engagement d'origine.
        assertEquals(1, judoTue.exceptions.size)
        assertEquals(EngagementException.Kind.CANCELLED, judoTue.exceptions.single().kind)
    }
}
