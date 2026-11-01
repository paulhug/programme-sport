package com.programmesport.experience.planning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L'agenda du planning vivant : ce qui est prévu, ce qui a réellement eu lieu, ce qui est déplacé.
 *
 * Trois frontières, trois preuves :
 *  - un cours récurrent a plusieurs occurrences ; une activité n'en confirme qu'une (L1) ;
 *  - un cours déplacé hors d'aujourd'hui n'est pas annoncé pour aujourd'hui, et le planning des
 *    quatorze jours ne se croit pas vide quand l'historique est hors horizon (L2).
 */
class PlanningAgendaTest {
    private val zone = PlanningFixture.zone

    /** Un cours « Judo » récurrent : le même engagement porte plusieurs occurrences (mardi, jeudi). */
    private val judo = Engagement2027("judo", "Judo", "martial_arts", Engagement2027.Recurrence.RECURRENT,
        dayIso = 2, startMinute = 18 * 60 + 30, minutes = 90, zoneId = PlanningFixture.ZONE)

    private fun occurrence(id: String, at: String, minutes: Int = 90, movedTo: Long? = null) = Occurrence2027(
        id, "Judo", "martial_arts", PlanningFixture.at(at), minutes,
        movedTo = movedTo?.let { Occurrence2027(id, "Judo", "martial_arts", it, minutes) },
    )

    private fun input(
        engagements: List<Engagement2027> = listOf(judo),
        occurrences: List<Occurrence2027> = emptyList(),
        activities: List<DoneActivity2027> = emptyList(),
        proposals: List<ProposedSession2027> = emptyList(),
    ) = PlanningInput2027(
        engagements = engagements, occurrences = occurrences, proposals = proposals,
        discarded = emptyList(), activities = activities, nowAt = PlanningFixture.now, zoneId = PlanningFixture.ZONE,
    )

    @Test fun aRecurringCourseIsConfirmedOnlyByItsOwnOccurrence() {
        // Judo tous les mardis et jeudis : le mardi 20 octobre, le jeudi 22 octobre (même cours).
        // Le mardi, rien n'a été fait. Le jeudi, une séance réalisée liée à ce cours.
        val input = input(
            occurrences = listOf(
                occurrence("judo", "2026-10-20T18:30"),
                occurrence("judo", "2026-10-22T18:30"),
            ),
            activities = listOf(
                DoneActivity2027("act-thu", "martial_arts", "Judo", PlanningFixture.at("2026-10-22T18:40"),
                    durationSeconds = 85 * 60L, engagementId = "judo"),
            ),
        )
        val scene = PlanningAgenda.scene(input)
        val tuesday = scene.days.first { it.date == PlanningFixture.date(10, 20) }
        val thursday = scene.days.first { it.date == PlanningFixture.date(10, 22) }

        assertTrue("le mardi reste prévu : ${tuesday.rows}", tuesday.rows.any { it is PlannedRow && it.natureFr == "Prévu" })
        assertTrue("le mardi ne reçoit aucune réalisation : ${tuesday.rows}", tuesday.rows.none { it is DoneRow })
        assertTrue("l'activité du jeudi est une réalisation : ${thursday.rows}", thursday.rows.any { it is DoneRow })
        assertTrue("l'activité du jeudi confirme le jeudi : ${thursday.rows}",
            thursday.rows.filterIsInstance<DoneRow>().any { it.engagementId == "judo" })
    }

    @Test fun anUnlinkedActivityStillConfirmsTheCourseOfItsDay() {
        // Sans lien explicite, l'activité confirme le cours du même jour, même discipline.
        val input = input(
            occurrences = listOf(occurrence("judo", "2026-10-22T18:30")),
            activities = listOf(
                DoneActivity2027("act-thu", "martial_arts", "Judo", PlanningFixture.at("2026-10-22T18:40"),
                    durationSeconds = 85 * 60L),
            ),
        )
        val thursday = PlanningAgenda.scene(input).days.first { it.date == PlanningFixture.date(10, 22) }
        assertTrue("l'activité du jeudi confirme le cours du jeudi : ${thursday.rows}",
            thursday.rows.any { it is DoneRow && it.engagementId == "judo" })
    }

    @Test fun aCourseMovedAwayIsNotAnnouncedForToday() {
        // Un cours prévu aujourd'hui 18:30, déplacé au mois prochain.
        val input = input(
            occurrences = listOf(
                occurrence("judo", "2026-10-20T18:30", movedTo = PlanningFixture.at("2026-11-17T18:30")),
            ),
        )
        assertNull("aujourd'hui n'annonce pas un cours déplacé : ${PlanningAgenda.todayLine(input)}",
            PlanningAgenda.todayLine(input))

        val scene = PlanningAgenda.scene(input)
        val today = scene.days.first { it.isToday }
        val row = today.rows.filterIsInstance<PlannedRow>().firstOrNull()
        assertNotNull("le cours déplacé reste consultable aujourd'hui", row)
        assertEquals("le cours déplacé reste un cours déplacé", PlannedState.MOVED, row!!.state)
        assertTrue("la vraie date du déplacement est dite : ${row.natureFr}", row.natureFr.contains("Déplacé"))
    }

    @Test fun thePlanningShowsAnHonestEmptyStateWhenTheHorizonIsEmpty() {
        // Aucun cours dans les quatorze jours ; une activité du journal, mais hors horizon.
        val input = input(
            engagements = emptyList(),
            activities = listOf(
                DoneActivity2027("act-old", "run", "Course à pied", PlanningFixture.at("2026-06-01T18:00"),
                    durationSeconds = 45 * 60L),
            ),
        )
        val scene = PlanningAgenda.scene(input)
        assertNotNull("la période consultée donne son état vide : ${scene.emptyFr}", scene.emptyFr)
        assertTrue("aucun jour n'est annoncé : ${scene.days}", scene.days.none { it.rows.isNotEmpty() })
    }
}
