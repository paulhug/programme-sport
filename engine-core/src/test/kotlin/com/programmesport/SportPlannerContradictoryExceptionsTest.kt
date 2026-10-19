package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * P2 — EXCEPTIONS CONTRADICTOIRES sur une même occurrence d'engagement (SportPlanner.plan).
 *
 * Cas C1–C8, exécutés contre le VRAI [SportPlanner.plan] avec la SEULE API antérieure
 * (occurrences, proposals, discarded, unresolved) : identiques sur la base #31 (avant) et
 * sur la correction (après). [EngagementException] ne porte ni horodatage ni révision : le
 * moteur ne peut pas savoir quelle exception est la plus récente et ne doit pas le deviner.
 *
 * TOUTES LES DONNÉES SONT SYNTHÉTIQUES.
 */
class SportPlannerContradictoryExceptionsTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()
    private fun midnight(date: String) = LocalDate.parse(date).atStartOfDay(paris).toInstant().toEpochMilli()
    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }

    private fun goals(n: Long) = listOf(
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, n + 60 * day, GoalStatus.ACTIVE, n, n),
        Goal("str", "str", "strength", "strength_volume", null, "kg", 0.5, n + 60 * day, GoalStatus.ACTIVE, n, n),
    )
    private fun input(n: Long, windows: List<String> = listOf("18:00", "19:00")) = Input(
        emptyList(), goals(n), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    private fun cancel(id: String, origin: String) = EngagementException(id, midnight(origin), EngagementException.Kind.CANCELLED)
    private fun move(id: String, origin: String, target: String, minute: Int) =
        EngagementException(id, midnight(origin), EngagementException.Kind.MOVED, movedStartMinute = minute, movedDay = midnight(target))
    /** Cours de club hebdomadaire SYNTHÉTIQUE (jour ISO, 18:00, 60 min, Paris). */
    private fun club(iso: Int, vararg ex: EngagementException, minute: Int = 18 * 60) =
        SportEngagement("club", "Cours synthétique", "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
            startMinute = minute, minutes = 60, zoneId = "Europe/Paris", exceptions = ex.toList())

    private fun plan(n: Long, e: SportEngagement, horizon: Int, windows: List<String> = listOf("18:00", "19:00")) =
        SportPlanner.plan(pack, input(n, windows), listOf(e), n, horizon)

    /** Aucune séance proposée ne chevauche [from, until). */
    private fun assertNoProposalOver(p: SportPlanner.Plan, from: Long, until: Long) = p.proposals.forEach { s ->
        val end = s.slot.startAt + s.proposal.plan!!.estimatedMinutes * 60_000L
        assertFalse("séance ${local(s.slot.startAt)} sur un créneau dont la disponibilité n'est pas établie (${local(from)})",
            s.slot.startAt < until && from < end)
    }
    /** La contradiction est dite, avec les identifiants des exceptions en cause. */
    private fun assertContradictionSaid(p: SportPlanner.Plan, vararg ids: String) =
        assertTrue(p.discarded.toString(), p.discarded.any { d -> d.contains("contradictoires") && ids.all { d.contains(it) } })
    /** Aucune occurrence n'est placée pour l'origine contradictoire (ni annulée « et » déplacée). */
    private fun assertOriginNotPlaced(p: SportPlanner.Plan, originAt: Long) =
        assertTrue(p.occurrences.toString(), p.occurrences.none { it.startAt == originAt })

    // C1 — Même occurrence (jeudi 19/11 18:00) annulée ET déplacée (vendredi 20/11 18:00).
    @Test
    fun `C1 cancelled and moved on the same origin - no slot of uncertain availability is used`() {
        val n = at("2026-11-19", "08:00")
        val e = club(4, cancel("cx", "2026-11-19"), move("mv", "2026-11-19", "2026-11-20", 18 * 60))
        val p = plan(n, e, horizon = 2)
        assertOriginNotPlaced(p, at("2026-11-19", "18:00"))
        assertNoProposalOver(p, at("2026-11-19", "18:00"), at("2026-11-19", "19:00"))
        assertNoProposalOver(p, at("2026-11-20", "18:00"), at("2026-11-20", "19:00"))
        assertContradictionSaid(p, "cx", "mv")
        assertEquals("aucune exception historique supprimée", 2, e.exceptions.size)
    }

    // C2 — Deux déplacements concurrents de la même occurrence (vendredi 18:00 / samedi 18:00).
    @Test
    fun `C2 two competing moves - none is silently chosen`() {
        val n = at("2026-11-19", "08:00")
        val e = club(4, move("mvA", "2026-11-19", "2026-11-20", 18 * 60), move("mvB", "2026-11-19", "2026-11-21", 18 * 60))
        val p = plan(n, e, horizon = 3)
        assertOriginNotPlaced(p, at("2026-11-19", "18:00"))
        for (d in listOf("2026-11-19", "2026-11-20", "2026-11-21")) assertNoProposalOver(p, at(d, "18:00"), at(d, "19:00"))
        assertContradictionSaid(p, "mvA", "mvB")
        // Ordre de la liste indifférent : aucune « dernière volonté » déduite de la position.
        val swapped = plan(n, club(4, move("mvB", "2026-11-19", "2026-11-21", 18 * 60), move("mvA", "2026-11-19", "2026-11-20", 18 * 60)), horizon = 3)
        assertEquals(p.occurrences, swapped.occurrences)
        assertEquals(p.proposals.map { it.slot }, swapped.proposals.map { it.slot })
    }

    // C3 — Doublons SÉMANTIQUEMENT identiques (3 annulations ; 2 déplacements identiques) :
    // dédoublonnés, résultat = exception unique ; aucune contradiction inventée.
    @Test
    fun `C3 identical duplicates behave exactly like a single exception`() {
        val n = at("2026-11-19", "08:00")
        val single = plan(n, club(4, cancel("c1", "2026-11-19")), horizon = 2)
        val triple = plan(n, club(4, cancel("c1", "2026-11-19"), cancel("c2", "2026-11-19"), cancel("c3", "2026-11-19")), horizon = 2)
        assertEquals(single.occurrences, triple.occurrences)
        assertEquals(single.proposals.map { it.slot }, triple.proposals.map { it.slot })
        assertEquals(single.discarded, triple.discarded)
        assertTrue(triple.occurrences.single().cancelled)
        val mv1 = plan(n, club(4, move("m1", "2026-11-19", "2026-11-20", 18 * 60)), horizon = 2)
        val mv2 = plan(n, club(4, move("m1", "2026-11-19", "2026-11-20", 18 * 60), move("m2", "2026-11-19", "2026-11-20", 18 * 60)), horizon = 2)
        assertEquals(mv1.occurrences, mv2.occurrences)
        assertEquals(mv1.proposals.map { it.slot }, mv2.proposals.map { it.slot })
        assertFalse(mv2.discarded.toString(), mv2.discarded.any { it.contains("contradictoires") })
    }

    // C4 — « Déplacé puis annulé après modification » : le modèle n'a NI horodatage NI révision
    // par exception. Les deux ordres de liste donnent le MÊME plan : contradiction dite, rien deviné.
    @Test
    fun `C4 move then cancel - no ordering information so no guess in either list order`() {
        val n = at("2026-11-19", "08:00")
        val a = plan(n, club(4, move("mv", "2026-11-19", "2026-11-20", 18 * 60), cancel("cx", "2026-11-19")), horizon = 2)
        val b = plan(n, club(4, cancel("cx", "2026-11-19"), move("mv", "2026-11-19", "2026-11-20", 18 * 60)), horizon = 2)
        assertEquals(a.occurrences, b.occurrences)
        assertEquals(a.proposals.map { it.slot }, b.proposals.map { it.slot })
        assertEquals(a.discarded, b.discarded)
        assertContradictionSaid(a, "cx", "mv")
        assertNoProposalOver(a, at("2026-11-20", "18:00"), at("2026-11-20", "19:00"))
    }

    // C5 — Origine HORS horizon (mercredi 18/11) déplacée DANS l'horizon (jeudi 19/11 07:00) et annulée.
    @Test
    fun `C5 out-of-horizon origin moved into the horizon and cancelled`() {
        val n = at("2026-11-19", "00:30")
        val e = club(3, cancel("cx", "2026-11-18"), move("mv", "2026-11-18", "2026-11-19", 18 * 60))
        val p = plan(n, e, horizon = 1)
        assertTrue(p.occurrences.toString(), p.occurrences.none { it.movedTo != null && it.cancelled })
        assertNoProposalOver(p, at("2026-11-19", "18:00"), at("2026-11-19", "19:00"))
        assertContradictionSaid(p, "cx", "mv")
        // Témoin : le déplacement SEUL entre bien dans l'horizon (#28 inchangé).
        val only = plan(n, club(3, move("mv", "2026-11-18", "2026-11-19", 18 * 60)), horizon = 1)
        assertEquals("2026-11-19 18:00", local(only.occurrences.single().movedTo!!.startAt))
    }

    // C6a — Cible de déplacement à heure AMBIGUË (dim 25/10/2026 02:30) + annulation de l'origine
    // (sam 24/10 18:00) : ni l'origine ni l'intervalle d'incertitude de la cible ne reçoivent de séance.
    @Test
    fun `C6a move target on the ambiguous fall-back hour plus a cancel`() {
        val n = at("2026-10-24", "08:00")
        val e = club(6, cancel("cx", "2026-10-24"), move("mv", "2026-10-24", "2026-10-25", 2 * 60 + 30))
        val p = plan(n, e, horizon = 2, windows = listOf("18:00", "19:00"))
        assertNoProposalOver(p, at("2026-10-24", "18:00"), at("2026-10-24", "19:00"))
        assertContradictionSaid(p, "cx", "mv")
        val night = plan(n, e, horizon = 2, windows = listOf("00:00", "05:00"))
        // Intervalle conservateur : de la 1re lecture de 02:30 (00:30Z) à la fin de la 2e (02:30Z).
        assertNoProposalOver(night, Instant.parse("2026-10-25T00:30:00Z").toEpochMilli(), Instant.parse("2026-10-25T02:30:00Z").toEpochMilli())
    }

    // C6b — Cible INEXISTANTE (dim 28/03/2027 02:30) + second déplacement concurrent (dim 18:00).
    @Test
    fun `C6b move target on the skipped spring-forward hour competing with another move`() {
        val n = at("2027-03-27", "08:00")
        val e = club(6, move("mvA", "2027-03-27", "2027-03-28", 2 * 60 + 30), move("mvB", "2027-03-27", "2027-03-28", 18 * 60))
        val p = plan(n, e, horizon = 2)
        assertNoProposalOver(p, at("2027-03-27", "18:00"), at("2027-03-27", "19:00"))
        assertNoProposalOver(p, at("2027-03-28", "18:00"), at("2027-03-28", "19:00"))
        assertContradictionSaid(p, "mvA", "mvB")
    }

    // C7 — Restauration d'exceptions anciennes contradictoires : le laboratoire n'a pas de chemin de
    // sauvegarde des engagements ; on rejoue la désérialisation JSON canonique (Codec) d'un payload
    // restauré. Rien n'est supprimé, la contradiction est traitée comme en C1.
    @Test
    fun `C7 restored contradictory exceptions are kept intact and treated conservatively`() {
        val n = at("2026-11-19", "08:00")
        val original = club(4, cancel("old-cx", "2026-11-19"), move("old-mv", "2026-11-19", "2026-11-20", 18 * 60))
        val restored = Codec.json.decodeFromString(SportEngagement.serializer(), Codec.json.encodeToString(SportEngagement.serializer(), original))
        assertEquals(original, restored)
        val p = plan(n, restored, horizon = 2)
        assertEquals(original.exceptions, restored.exceptions)
        assertNoProposalOver(p, at("2026-11-19", "18:00"), at("2026-11-19", "19:00"))
        assertNoProposalOver(p, at("2026-11-20", "18:00"), at("2026-11-20", "19:00"))
        assertContradictionSaid(p, "old-cx", "old-mv")
    }

    // C8 — Correction par les actions EXISTANTES : « rétablir la date » (retirer les exceptions de ce
    // jour, comme RestoreOn côté Android) puis annuler OU déplacer → comportement normal, sans contradiction.
    @Test
    fun `C8 correction through existing restore then cancel or move gives the normal behaviour`() {
        val n = at("2026-11-19", "08:00")
        val contradictory = club(4, cancel("cx", "2026-11-19"), move("mv", "2026-11-19", "2026-11-20", 18 * 60))
        val restoredDay = contradictory.copy(exceptions = contradictory.exceptions.filterNot { it.day == midnight("2026-11-19") })
        val cancelled = plan(n, restoredDay.copy(exceptions = listOf(cancel("cx2", "2026-11-19"))), horizon = 2)
        assertTrue(cancelled.occurrences.single().cancelled)
        assertFalse(cancelled.discarded.any { it.contains("contradictoires") })
        assertEquals("2026-11-19 18:00", local(cancelled.proposals.first().slot.startAt))
        val moved = plan(n, restoredDay.copy(exceptions = listOf(move("mv2", "2026-11-19", "2026-11-20", 18 * 60))), horizon = 2)
        assertEquals("2026-11-20 18:00", local(moved.occurrences.single().movedTo!!.startAt))
        assertNoProposalOver(moved, at("2026-11-20", "18:00"), at("2026-11-20", "19:00"))
    }
}
