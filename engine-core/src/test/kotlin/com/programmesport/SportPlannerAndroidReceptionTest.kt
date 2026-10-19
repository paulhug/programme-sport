package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * RÉCEPTION ANDROID des PR laboratoire #29 / #31 / #33 — chemins PROPRES à Android :
 * états d'activité Android (PROPOSED, STARTED, PARTIAL, ABANDONED), journal canonique →
 * [SportJournalSnapshot.fromCurrent] (filtre [ActivityFacts.isTrainingInput], Outdoor à
 * revoir exclu) → [SportDirector.overview] (adaptateur du binding), et
 * [SportJournalValidation] (contradictions refusées au stockage).
 *
 * API antérieure seulement (+ [WeeklyBudgetPlannerAdapter]) : exécuté tel quel sur le moteur
 * d'origine 82461af4 (avant) et sur le moteur enrichi (après). DONNÉES SYNTHÉTIQUES.
 */
class SportPlannerAndroidReceptionTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val now = at("2026-11-15", "08:00") // dimanche

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()
    private fun midnight(date: String) = LocalDate.parse(date).atStartOfDay(paris).toInstant().toEpochMilli()
    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }

    private fun goal(n: Long = now) = Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, n + 60 * day, GoalStatus.ACTIVE, n, n)
    private val settings = Settings(easyPace = 390, coachMaxMinutes = 45, windows = listOf("15:00", "23:00"), timeZoneId = "Europe/Paris")
    private fun input(acts: List<Activity>, n: Long = now) = Input(acts, listOf(goal(n)), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        settings, emptyList(), false, false, emptyList())

    private fun run(id: String, t: Long, state: ActivityState = ActivityState.COMPLETED, review: ReviewState = ReviewState.VERIFIED,
                    recordId: String = "synthetic-$id") = Activity(
        id = "synthetic-$id", sport = "run", at = t, zone = "Europe/Paris", duration = 1800, distanceM = 5000.0,
        sources = listOf(Source(Origin.MEASURED, "synthetic-fixture", recordId, t)), state = state, reviewState = review)
    private fun tuesdays(weeks: Int = 6): List<Long> {
        var d = LocalDate.parse("2026-11-14")
        while (d.dayOfWeek != DayOfWeek.TUESDAY) d = d.minusDays(1)
        return (0 until weeks).map { ZonedDateTime.of(d.minusWeeks(it.toLong()), LocalTime.parse("18:00"), paris).toInstant().toEpochMilli() }
    }
    /** Cours hors fenêtres (lundi 07:00) : il déclenche le planning du Director sans occuper de créneau. */
    private val morningClub = SportEngagement("club", "Cours synthétique", "strength", SportEngagement.Recurrence.RECURRENT,
        dayIso = 1, startMinute = 7 * 60, minutes = 60, zoneId = "Europe/Paris")

    private var seq = 0
    private fun entry(kind: String, entity: String, payload: String, t: Long = now) =
        Entry("e-${++seq}", entity, kind, t, now + seq, "Europe/Paris", payload)
    /** Journal canonique → instantané Android (même lecture que le dépôt). */
    private fun snapshot(acts: List<Activity>): SportJournalSnapshot = SportJournalSnapshot.fromCurrent(pack, Journal.visible(
        acts.map { entry("activity", it.id, Codec.json.encodeToString(Activity.serializer(), it), it.at) } +
            entry("goal", "run", Codec.json.encodeToString(Goal.serializer(), goal())) +
            entry("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), settings)) +
            entry("sport_engagement", "club", Codec.json.encodeToString(SportEngagement.serializer(), morningClub))))
    private fun directorRun(s: SportJournalSnapshot, n: Long = now, horizon: Int = 7, budgets: StructuredAvailability.WeeklyAvailability? = null) =
        WeeklyBudgetPlannerAdapter.overview(pack, s.input, n, s.engagements, horizon, budgets).planning!!
            .proposals.single { it.reason.contains("objectif run") }

    // A1 — États Android NON réalisés (prévue, proposée, commencée, partielle, abandonnée, annulée),
    // réguliers le mardi : jamais une préférence → premier créneau compatible, comportement inchangé.
    @Test
    fun `A1 Android non-completed states never create a day preference`() {
        val states = listOf(ActivityState.PLANNED, ActivityState.PROPOSED, ActivityState.STARTED,
            ActivityState.PARTIAL, ActivityState.ABANDONED, ActivityState.CANCELLED)
        val acts = states.flatMapIndexed { k, st -> tuesdays().mapIndexed { w, t -> run("a1-$k-$w", t + k * 60_000L, state = st) } }
        val p = SportPlanner.plan(pack, input(acts), emptyList(), now, 7).proposals.single()
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason, p.reason.contains("historique"))
    }

    // A2 — Chemin Android complet : journal → SportJournalSnapshot → SportDirector.overview.
    // Six mardis réalisés, vérifiés, mesurés → la séance va le mardi (préférence #29).
    @Test
    fun `A2 journal snapshot and director path apply the verified completed history`() {
        val p = directorRun(snapshot(tuesdays().mapIndexed { w, t -> run("a2-$w", t) }))
        assertEquals("2026-11-17 15:00", local(p.proposal.request.at))
        assertTrue(p.reason, p.reason.contains("historique"))
    }

    // A3 — Sorties Outdoor À REVOIR (recordId outdoor:…, non vérifiées) : exclues par l'instantané
    // Android (isTrainingInput) → aucune préférence ; vérifiées et réalisées → comptent.
    @Test
    fun `A3 outdoor recordings needing review never count, verified ones do`() {
        val toReview = directorRun(snapshot(tuesdays().mapIndexed { w, t -> run("a3r-$w", t, review = ReviewState.TO_REVIEW, recordId = "outdoor:a3r-$w") }))
        assertEquals("2026-11-15 15:00", local(toReview.proposal.request.at))
        assertFalse(toReview.reason.contains("historique"))
        val verified = directorRun(snapshot(tuesdays().mapIndexed { w, t -> run("a3v-$w", t, recordId = "outdoor:a3v-$w") }))
        assertEquals("2026-11-17 15:00", local(verified.proposal.request.at))
    }

    // A4 — Budgets par le Director (chemin du binding) : mardi 20 / mercredi 20 / jeudi 60 →
    // course jeudi ; sans budget → strictement l'appel historique.
    @Test
    fun `A4 weekly budgets through SportDirector - Thursday, and null keeps the historic call`() {
        val tue = at("2026-11-17", "08:00")
        val s = snapshot(emptyList())
        val i = input(emptyList(), tue)
        val historic = SportDirector.overview(pack, i, emptyList(), tue, engagements = s.engagements, horizonDays = 3).planning!!
        val none = WeeklyBudgetPlannerAdapter.overview(pack, i, tue, s.engagements, 3, null).planning!!
        assertEquals(historic.proposals.map { it.slot to it.proposal.request }, none.proposals.map { it.slot to it.proposal.request })
        assertEquals(historic.discarded, none.discarded)
        val b = StructuredAvailability.WeeklyAvailability(mapOf(2 to 20, 3 to 20, 4 to 60))
        val run = WeeklyBudgetPlannerAdapter.overview(pack, i, tue, s.engagements, 3, b).planning!!.proposals.single()
        assertEquals("2026-11-19 15:00", local(run.proposal.request.at))
        assertTrue(run.proposal.plan!!.estimatedMinutes <= 60)
    }

    private fun contradictory() = SportEngagement("club2", "Cours synthétique 2", "strength", SportEngagement.Recurrence.RECURRENT,
        dayIso = 4, startMinute = 18 * 60, minutes = 60, zoneId = "Europe/Paris", exceptions = listOf(
            EngagementException("cx", midnight("2026-11-19"), EngagementException.Kind.CANCELLED),
            EngagementException("mv", midnight("2026-11-19"), EngagementException.Kind.MOVED, movedStartMinute = 18 * 60, movedDay = midnight("2026-11-20"))))

    // A5a — Le stockage Android refuse déjà ces états (SportJournalValidation, inchangé) : deux
    // exceptions le même jour, même identiques, sont refusées à l'écriture et à la restauration.
    @Test
    fun `A5a Android storage validation still refuses contradictory or duplicate same-day exceptions`() {
        assertFalse(SportJournalValidation.engagement(contradictory()))
        val dup = contradictory().copy(exceptions = listOf(
            EngagementException("c1", midnight("2026-11-19"), EngagementException.Kind.CANCELLED),
            EngagementException("c2", midnight("2026-11-19"), EngagementException.Kind.CANCELLED)))
        assertFalse(SportJournalValidation.engagement(dup))
        assertTrue(SportJournalValidation.engagement(contradictory().copy(exceptions = contradictory().exceptions.take(1))))
    }

    // A5b — Défense en profondeur : si un appelant passe quand même un tel engagement au Director,
    // aucun des deux créneaux ne reçoit de séance et la contradiction est dite.
    @Test
    fun `A5b director path blocks both slots of a contradictory occurrence and says it`() {
        val thu = at("2026-11-19", "08:00")
        val i = input(emptyList(), thu).copy(settings = settings.copy(windows = listOf("18:00", "19:00")))
        val plan = SportDirector.overview(pack, i, emptyList(), thu, engagements = listOf(contradictory()), horizonDays = 2).planning!!
        plan.proposals.forEach { s ->
            val d = Instant.ofEpochMilli(s.slot.startAt).atZone(paris).toLocalDate().toString()
            assertFalse("séance sur un créneau incertain : ${local(s.slot.startAt)}", d == "2026-11-19" || d == "2026-11-20")
        }
        assertTrue(plan.discarded.toString(), plan.discarded.any { it.contains("contradictoires") && it.contains("cx") && it.contains("mv") })
    }
}
