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
 * P2 — JOURS PRIVILÉGIÉS PAR L'HISTORIQUE RÉALISÉ (SportPlanner.preferredDays).
 *
 * Les dix scénarios du propriétaire (S1–S10, sous-cas a/b/c) et deux cas limites (X1, X2), exécutés contre [SportPlanner.plan] avec la SEULE API
 * antérieure (jour du créneau proposé, request.at, texte de raison) : exécutés tels quels
 * contre la base (#28) pour établir le comportement actuel, puis contre l'amélioration.
 *
 * TOUTES LES DONNÉES SONT SYNTHÉTIQUES (ids « synthetic-* », source « synthetic-fixture ») ;
 * modèles canoniques du journal ([Activity], [Entry] + [Journal.visible]).
 */
class SportPlannerPreferredDaysTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L

    // Dimanche 15/11/2026 08:00 Paris : horizon de 7 jours dimanche → samedi.
    private val now = at("2026-11-15", "08:00")

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun runGoal(n: Long = now) = Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, n + 60 * day, GoalStatus.ACTIVE, n, n)
    private fun strengthGoal(n: Long = now) = Goal("str", "str", "strength", "strength_volume", null, "kg", 0.5, n + 60 * day, GoalStatus.ACTIVE, n, n)

    private fun input(activities: List<Activity>, goals: List<Goal> = listOf(runGoal()), windows: List<String> = listOf("15:00", "23:00")) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    /** Course SYNTHÉTIQUE réalisée, mesurée, 5 km en 30 min. */
    private fun run(id: String, atMs: Long, zone: String = "Europe/Paris", state: ActivityState = ActivityState.COMPLETED,
                    origin: Origin = Origin.MEASURED, duration: Long? = 1800, review: ReviewState = ReviewState.VERIFIED,
                    conflicts: Map<String, List<Double>> = emptyMap(), sport: String = "run") = Activity(
        id = "synthetic-$id", sport = sport, at = atMs, zone = zone, duration = duration, distanceM = 5000.0,
        sources = listOf(Source(origin, "synthetic-fixture", "synthetic-$id", atMs)),
        state = state, reviewState = review, conflicts = conflicts,
    )

    /** Six semaines (05/10 → 14/11/2026) : dates civiles du jour de semaine donné, à l'heure donnée. */
    private fun weekly(dow: DayOfWeek, time: String, weeks: Int = 6, zone: ZoneId = paris, lastOnOrBefore: String = "2026-11-14"): List<Long> {
        var d = LocalDate.parse(lastOnOrBefore)
        while (d.dayOfWeek != dow) d = d.minusDays(1)
        return (0 until weeks).map { ZonedDateTime.of(d.minusWeeks(it.toLong()), LocalTime.parse(time), zone).toInstant().toEpochMilli() }.reversed()
    }

    private fun plan(i: Input, n: Long = now, engagements: List<SportEngagement> = emptyList(), horizon: Int = 7) =
        SportPlanner.plan(pack, i, engagements, n, horizon)

    private fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).toLocalDate()
    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }
    private fun runProposal(p: SportPlanner.Plan) = p.proposals.single { it.reason.contains("objectif run") }

    // S1 — Historique régulier, récent, reproductible (mardi + jeudi, 6 semaines) → mardi privilégié.
    @Test
    fun `S1 regular recent history places the session on the habitual weekday`() {
        val acts = (weekly(DayOfWeek.TUESDAY, "18:00") + weekly(DayOfWeek.THURSDAY, "18:00")).mapIndexed { k, t -> run("s1-$k", t) }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-17 15:00", local(p.proposal.request.at))
        assertTrue(p.reason, p.reason.contains("historique"))
    }

    // S2 — Une seule séance un mardi : jamais une préférence → premier créneau compatible inchangé.
    @Test
    fun `S2 a single session never creates a preference`() {
        val p = runProposal(plan(input(listOf(run("s2", at("2026-11-10", "18:00"))))))
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason, p.reason.contains("historique"))
    }

    // S6a — Activités non admissibles (prévue, annulée, estimée, à revoir, conflit non arbitré,
    // GPX sans durée prouvée) : ne comptent pas, même nombreuses et régulières.
    @Test
    fun `S6a non-admissible activities - planned cancelled estimated unreviewed conflicting or unproven - never count`() {
        val ts = weekly(DayOfWeek.TUESDAY, "18:00")
        val acts = ts.mapIndexed { k, t -> run("s3p-$k", t, state = ActivityState.PLANNED) } +
            ts.mapIndexed { k, t -> run("s3c-$k", t + 60_000, state = ActivityState.CANCELLED) } +
            ts.mapIndexed { k, t -> run("s3e-$k", t + 120_000, origin = Origin.ESTIMATED) } +
            ts.mapIndexed { k, t -> run("s3r-$k", t + 180_000, review = ReviewState.TO_REVIEW) } +
            ts.mapIndexed { k, t -> run("s3x-$k", t + 240_000, conflicts = mapOf("duration" to listOf(1800.0, 2400.0))) } +
            ts.mapIndexed { k, t -> run("s3g-$k", t + 300_000, duration = null) }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason.contains("historique"))
    }

    // S6b — Journal canonique : corrections (supersedes) → valeurs ACTUELLES ; suppressions ignorées.
    @Test
    fun `S6b corrected journal entries use current values and removed ones are ignored`() {
        fun entry(id: String, a: Activity, recorded: Long, supersedes: String? = null, deleted: Boolean = false) =
            Entry(id, a.id, "activity", a.at, recorded, a.zone, Codec.json.encodeToString(Activity.serializer(), a), supersedes, deleted, "synthetic-fixture")
        val entries = mutableListOf<Entry>()
        // Saisies d'origine le lundi, CORRIGÉES ensuite au mardi (même entité, valeur actuelle = mardi).
        weekly(DayOfWeek.TUESDAY, "18:00").forEachIndexed { k, tue ->
            val original = run("s4-$k", tue - day)
            entries += entry("e-o-$k", original, original.at)
            entries += entry("e-c-$k", original.copy(at = tue), original.at + 1000, supersedes = "e-o-$k")
        }
        // Séances du lundi supprimées : invisibles.
        weekly(DayOfWeek.MONDAY, "07:00").forEachIndexed { k, mon ->
            val a = run("s4d-$k", mon)
            entries += entry("e-d0-$k", a, a.at)
            entries += entry("e-d1-$k", a, a.at + 1000, supersedes = "e-d0-$k", deleted = true)
        }
        val current = Journal.visible(entries).filter { it.kind == "activity" }
            .map { Codec.json.decodeFromString(Activity.serializer(), it.payload) }
        assertEquals(6, current.size)
        val p = runProposal(plan(input(current)))
        assertEquals("2026-11-17 15:00", local(p.proposal.request.at))
    }

    // S6c — Activités sans lien avec l'objectif (natation pour un objectif course 5 km) : aucun lien fictif.
    @Test
    fun `S6c activities unrelated to the goal never count`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> run("s5-$k", t, sport = "swim") }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason.contains("historique"))
    }

    // S7 — Longue interruption : historique ancien (dernière séance il y a > 21 jours) → aucune
    // préférence, aucune dette, aucune séance de rattrapage (une proposition au plus par objectif).
    @Test
    fun `S7 a long break gives no preference and no catch-up sessions`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00", lastOnOrBefore = "2026-10-13").mapIndexed { k, t -> run("s6-$k", t) }
        val pl = plan(input(acts))
        assertEquals(1, pl.proposals.size)
        assertEquals("2026-11-15 15:00", local(runProposal(pl).proposal.request.at))
        assertFalse(runProposal(pl).reason.contains("historique"))
    }

    // S4b — Jours privilégiés entièrement pris par des cours du club : la préférence ne
    // chevauche jamais un engagement → premier créneau compatible, sans mention d'historique.
    @Test
    fun `S4b preferred days fully booked by club classes fall back without claiming history`() {
        val acts = (weekly(DayOfWeek.TUESDAY, "18:00") + weekly(DayOfWeek.THURSDAY, "18:00")).mapIndexed { k, t -> run("s7-$k", t) }
        val club = listOf(2, 4).map { iso ->
            SportEngagement("club$iso", "Club $iso", "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
                startMinute = 15 * 60, minutes = 8 * 60, zoneId = "Europe/Paris")
        }
        val pl = plan(input(acts), engagements = club)
        val p = runProposal(pl)
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason.contains("historique"))
        pl.occurrences.forEach { o ->
            assertFalse(p.slot.startAt < o.startAt + o.minutes * 60_000L && o.startAt < p.slot.startAt + 45 * 60_000L)
        }
    }

    // S5 — Une séance par jour au plus, aucune séance supplémentaire : deux objectifs, le jour
    // privilégié du premier n'accueille pas aussi le second.
    @Test
    fun `S5 several goals - no duplicate and no extra session on the preferred day`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> run("s8-$k", t) }
        val pl = plan(input(acts, goals = listOf(runGoal(), strengthGoal())))
        assertTrue(pl.proposals.size <= 2)
        assertEquals(pl.proposals.size, pl.proposals.map { date(it.slot.dayAt) }.distinct().size)
        assertEquals("2026-11-17 15:00", local(runProposal(pl).proposal.request.at))
    }

    // X1 — Fuseau : courses le lundi 21:00 à New York (= mardi 03:00 à Paris). Le jour de
    // semaine est celui du lieu de la séance (Activity.zone) : lundi.
    @Test
    fun `X1 weekday is computed in the activity's own time zone`() {
        val ny = ZoneId.of("America/New_York")
        val acts = weekly(DayOfWeek.MONDAY, "21:00", zone = ny, lastOnOrBefore = "2026-11-09").mapIndexed { k, t -> run("s9-$k", t, zone = "America/New_York") }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-16 15:00", local(p.proposal.request.at))
    }

    // S8b — Changement d'heure : dimanches réguliers ; le dimanche 25/10/2026 (25 h) reçoit la
    // séance à 15:00 heure locale EXACTE (CivilInstant), jamais à une heure ambiguë.
    @Test
    fun `S8b preferred Sunday on the autumn transition day keeps exact local time`() {
        val n = at("2026-10-24", "08:00")
        val acts = weekly(DayOfWeek.SUNDAY, "10:00", lastOnOrBefore = "2026-10-18").mapIndexed { k, t -> run("s10-$k", t) }
        val p = runProposal(plan(input(acts, goals = listOf(runGoal(n))), n = n))
        assertEquals("2026-10-25 15:00", local(p.proposal.request.at))
        assertEquals(at("2026-10-25", "15:00"), p.slot.startAt)
    }

    // X2 (limite) — Créneaux passés : mardi 22:50, préférence mardi/jeudi → jamais un créneau
    // passé du mardi ; le prochain jour privilégié (jeudi) est retenu.
    @Test
    fun `X2 past slots of a preferred day are never proposed`() {
        val n = at("2026-11-17", "22:50")
        val acts = (weekly(DayOfWeek.TUESDAY, "18:00", lastOnOrBefore = "2026-11-16") + weekly(DayOfWeek.THURSDAY, "18:00", lastOnOrBefore = "2026-11-16"))
            .mapIndexed { k, t -> run("s11-$k", t) }
        val p = runProposal(plan(input(acts, goals = listOf(runGoal(n))), n = n))
        assertTrue(p.slot.startAt >= n)
        assertEquals("2026-11-19 15:00", local(p.proposal.request.at))
    }

    // — Projection de l'API antérieure (comparaison à l'identique, compilable sur la base) —
    private fun projection(p: SportPlanner.Plan) = listOf(
        p.occurrences.map { listOf(it.engagementId, it.startAt, it.minutes, it.cancelled, it.movedTo?.startAt) },
        p.proposals.map { listOf(it.slot.dayAt, it.slot.startMinute, it.slot.minutes, it.slot.startAt, it.proposal.request.at, it.proposal.request.minutes, it.proposal.plan?.plan?.id, it.reason) },
        p.discarded, p.horizonDays, p.unresolved,
    )

    // S3 — AUCUN historique : plan strictement identique au « premier créneau compatible » d'avant.
    // Valeurs attendues figées depuis la sortie de la base (#28, 242401a) : premier créneau libre
    // de chaque jour non utilisé, raison sans mention d'historique.
    @Test
    fun `S3 no history keeps the exact first-compatible plan of the base`() {
        val club = listOf(SportEngagement("club", "Club", "strength", SportEngagement.Recurrence.RECURRENT, dayIso = 7,
            startMinute = 15 * 60, minutes = 90, zoneId = "Europe/Paris"))
        val pl = plan(input(emptyList(), goals = listOf(runGoal(), strengthGoal())), engagements = club)
        val expectedRun = "Séance complémentaire pour l'objectif run, placée le 2026-11-15 à 16:30 : créneau libre en dehors de tes engagements."
        assertEquals(expectedRun, runProposal(pl).reason)
        assertEquals("2026-11-15 16:30", local(runProposal(pl).proposal.request.at))
        assertTrue(pl.proposals.none { it.reason.contains("historique") })
        // Un historique uniquement non admissible ou non pertinent produit EXACTEMENT le même plan.
        val noise = weekly(DayOfWeek.TUESDAY, "18:00").flatMapIndexed { k, t ->
            listOf(run("s3p-$k", t, state = ActivityState.PLANNED), run("s3s-$k", t + 60_000, sport = "swim"), run("s3g-$k", t + 120_000, duration = null))
        }
        val withNoise = plan(input(noise, goals = listOf(runGoal(), strengthGoal())), engagements = club)
        assertEquals(projection(pl), projection(withNoise))
    }

    // S4a — Cours du club sur le jour habituel : la séance va dans un AUTRE créneau libre de ce
    // jour, jamais par-dessus le cours.
    @Test
    fun `S4a club class on the usual day moves the session to another free slot`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> run("s4a-$k", t) }
        val club = listOf(SportEngagement("club", "Club", "strength", SportEngagement.Recurrence.RECURRENT, dayIso = 2,
            startMinute = 15 * 60, minutes = 90, zoneId = "Europe/Paris"))
        val pl = plan(input(acts), engagements = club)
        val p = runProposal(pl)
        assertEquals("2026-11-17 16:30", local(p.proposal.request.at))
        val o = pl.occurrences.single()
        assertFalse(p.slot.startAt < o.startAt + o.minutes * 60_000L && o.startAt < p.slot.startAt + 45 * 60_000L)
    }

    // S8a — Horizon de 14 jours traversant le 25/10/2026 avec préférence : heures locales EXACTES
    // sur tout l'horizon (occurrences et propositions), séance privilégiée le dimanche de transition.
    @Test
    fun `S8a fourteen-day horizon across the 2026-10-25 transition keeps exact local times with a preference`() {
        val n = at("2026-10-19", "08:00")
        val acts = weekly(DayOfWeek.SUNDAY, "10:00", lastOnOrBefore = "2026-10-18").mapIndexed { k, t -> run("s8a-$k", t) }
        val classes = listOf(7 to 18 * 60, 2 to 18 * 60 + 30).map { (iso, m) ->
            SportEngagement("c$iso", "Cours $iso", "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
                startMinute = m, minutes = 60, zoneId = "Europe/Paris")
        }
        val pl = plan(input(acts, goals = listOf(runGoal(n), strengthGoal(n))), n = n, engagements = classes, horizon = 14)
        assertEquals(4, pl.occurrences.size)
        pl.occurrences.forEach { o ->
            val e = classes.single { it.id == o.engagementId }
            val z = Instant.ofEpochMilli(o.startAt).atZone(paris)
            assertEquals("${o.engagementId} $z", e.startMinute, z.hour * 60 + z.minute)
        }
        pl.proposals.forEach { p ->
            val z = Instant.ofEpochMilli(p.proposal.request.at).atZone(paris)
            assertEquals(p.slot.startMinute, z.hour * 60 + z.minute)
            assertEquals(p.slot.startAt, p.proposal.request.at)
        }
        assertEquals("2026-10-25 15:00", local(runProposal(pl).proposal.request.at))
        assertTrue(pl.unresolved.isEmpty())
    }

    // S9 — Deux calculs avec les mêmes données : résultat identique (déterminisme).
    @Test
    fun `S9 two computations with the same data are identical`() {
        val acts = (weekly(DayOfWeek.TUESDAY, "18:00") + weekly(DayOfWeek.THURSDAY, "18:00")).mapIndexed { k, t -> run("s9-$k", t) }
        val i = input(acts, goals = listOf(runGoal(), strengthGoal()))
        val a = plan(i)
        val b = plan(i)
        assertEquals(projection(a), projection(b))
        // L'ordre des activités dans le journal ne change rien.
        assertEquals(projection(a), projection(plan(i.copy(activities = acts.reversed()))))
    }

    // S10a — Historique cohérent mais AUCUN créneau admissible (horizon entièrement pris) :
    // refus explicite, aucune séance inventée, aucune revendication d'historique.
    @Test
    fun `S10a no admissible slot gives an explicit refusal without invented session or history claim`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> run("s10a-$k", t) }
        val busy = (1..7).map { iso -> SportEngagement("b$iso", "Club $iso", "strength", SportEngagement.Recurrence.RECURRENT,
            dayIso = iso, startMinute = 15 * 60, minutes = 8 * 60, zoneId = "Europe/Paris") }
        val pl = plan(input(acts), engagements = busy)
        assertTrue(pl.proposals.isEmpty())
        assertTrue(pl.discarded.toString(), pl.discarded.any { it.contains("Objectif run") && it.contains("aucun créneau libre") })
        assertTrue(pl.discarded.none { it.contains("historique") })
    }

    // S10b — Seuls des créneaux PASSÉS restent : refus explicite qui dit la VRAIE raison (créneaux
    // déjà passés), pas « les engagements couvrent les disponibilités ».
    @Test
    fun `S10b only past slots left gives an honest refusal naming past slots`() {
        val n = at("2026-11-17", "22:50")
        val acts = weekly(DayOfWeek.TUESDAY, "18:00", lastOnOrBefore = "2026-11-16").mapIndexed { k, t -> run("s10b-$k", t) }
        val pl = plan(input(acts, goals = listOf(runGoal(n))), n = n, horizon = 1)
        assertTrue(pl.proposals.isEmpty())
        val reason = pl.discarded.single { it.contains("Objectif run") }
        assertTrue(reason, reason.contains("déjà passés"))
        assertFalse(reason, reason.contains("couvrent les disponibilités"))
        assertFalse(reason.contains("historique"))
    }

    // S10c — Seuls des activités non admissibles et aucun créneau : refus explicite, aucune préférence dite.
    @Test
    fun `S10c only non-admissible activities and no slot - explicit refusal and nothing invented`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> run("s10c-$k", t, state = ActivityState.CANCELLED) }
        val pl = plan(input(acts, windows = listOf("15:00", "15:20")))
        assertTrue(pl.proposals.isEmpty())
        assertTrue(pl.discarded.toString(), pl.discarded.any { it.contains("Objectif run") && it.contains("aucun créneau libre") })
        assertTrue(pl.discarded.none { it.contains("historique") })
    }
}
