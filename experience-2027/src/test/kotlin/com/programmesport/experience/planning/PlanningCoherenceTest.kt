package com.programmesport.experience.planning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La cohérence du planning : cours, objectifs, disponibilités et entraînements réellement effectués.
 *
 *  - une séance calculée pour un objectif et utile à un autre est dite comme telle (jamais « calculée
 *    pour l'autre ») ;
 *  - un budget déclaré ne touche aucun cours enregistré, et un jour non renseigné n'est ni libre ni
 *    indisponible ;
 *  - une séance proposée ne devient pas réalisée parce qu'une activité du même sport existe ; l'activité
 *    reste comptée une seule fois ;
 *  - l'agenda ne calcule rien : il lit les occurrences du moteur, il n'a pas de deuxième vérité.
 */
class PlanningCoherenceTest {
    private val input = PlanningFixture.withGoals

    /** Une séance du moteur : placée pour un objectif, utile à un autre. */
    private fun mixed() = ProposedSession2027(
        FreeSlot2027(
            PlanningFixture.day(PlanningFixture.date(10, 26)), 17 * 60, 45,
            PlanningFixture.day(PlanningFixture.date(10, 26)) + 17 * 60 * 60_000L,
        ),
        SessionProposal2027("Force et cardio", 45, "Musculation", "strength", "plan-mix",
            goalsServed = listOf("g-pull", "g-10k")),
        "Séance complémentaire placée le 2026-10-26 à 17:00.",
        placedForGoalId = "g-pull",
    )

    @Test fun aSessionPlacedForOneGoalAndUsefulToAnotherIsSaidAsSuch() {
        val text = PlanningGoals.servesFr(mixed(), input)
        assertTrue("la séance est dite pour son objectif : $text", text != null && text.startsWith("Pour : Tractions"))
        assertTrue("elle est dite utile à l'autre, pas calculée pour lui : $text",
            text != null && text.contains("utile aussi à : 10 km en 50 min"))
    }

    @Test fun aGoalServedByAnotherSessionIsNotSaidToHaveItsOwn() {
        // La séance est placée pour les tractions ; le 10 km n'a pas de séance à lui.
        val withPlacement = input.copy(proposals = listOf(mixed()))
        val band = PlanningGoals.band(withPlacement)!!
        val pull = band.groups.flatMap { it.goals }.first { it.goalId == "g-pull" }
        val tenK = band.groups.flatMap { it.goals }.first { it.goalId == "g-10k" }
        assertTrue("les tractions ont leur séance : ${pull.detailFr}", pull.detailFr != null && pull.detailFr.contains("pour cet objectif"))
        assertTrue("le 10 km n'a pas de séance à lui : ${tenK.detailFr}",
            tenK.detailFr != null && tenK.detailFr.startsWith("Pas de séance pour cet objectif"))
        assertTrue("le 10 km sait que celle d'un autre lui sert aussi : ${tenK.detailFr}",
            tenK.detailFr != null && tenK.detailFr.contains("d'un autre objectif"))
    }

    @Test fun aDeclaredBudgetNeverShortensARegisteredCourse() {
        // 45 min déclarés pour les séances complémentaires : le cours de club de 90 min reste intact.
        val withBudget = input.copy(weeklyBudget = WeeklyBudget2027(mapOf(3 to 45)))
        val scene = PlanningAgenda.scene(withBudget)
        val thursday = scene.days.first { it.date == PlanningFixture.date(10, 22) }
        val course = thursday.rows.filterIsInstance<PlannedRow>().firstOrNull { it.titleFr == "Judo" }
        assertTrue("le cours est toujours là", course != null)
        assertTrue("le cours garde ses 90 minutes : ${course!!.timeFr}",
            course.timeFr.startsWith("18:30") && course.timeFr.endsWith("20:00"))
    }

    @Test fun anUndeclaredDayIsNeitherFreeNorUnavailable() {
        val section = WeeklyBudgets.section(WeeklyBudget2027(mapOf(3 to 45)))
        val tuesday = section.rows.first { it.dayIso == 2 }
        assertEquals("mardi : non renseigné", WeeklyBudgets.UNSET_FR, tuesday.valueFr)
        assertTrue("mardi n'est pas déclaré", !tuesday.declared)
    }

    @Test fun aProposalIsNotMadeDoneByAnActivityOfTheSameSport() {
        // Une activité « Course » a bien eu lieu : la séance proposée reste une proposition.
        val withActivity = input.copy(activities = listOf(
            DoneActivity2027("act-run", "run", "Course à pied", PlanningFixture.at("2026-10-21T17:05"), durationSeconds = 40 * 60L),
        ))
        val scene = PlanningAgenda.scene(withActivity)
        val wednesday = scene.days.first { it.date == PlanningFixture.date(10, 21) }
        val proposals = wednesday.rows.filterIsInstance<ProposedRow>()
        val done = wednesday.rows.filterIsInstance<DoneRow>()
        assertTrue("la séance reste proposée : ${wednesday.rows}", proposals.isNotEmpty())
        assertEquals("la proposition garde sa nature", PlanningAgenda.PROPOSED, proposals.first().natureFr)
        assertEquals("l'activité est comptée une seule fois", 1, done.size)
    }

    @Test fun theAgendaFollowsTheEngineAndNeverKeepsASecondTruth() {
        // L'Experience ne recalcule pas le planning : elle lit les occurrences du moteur.
        val day = PlanningFixture.day(PlanningFixture.date(10, 20))
        val written = PlanningWrites.apply(
            input.engagements,
            PlanningIntent.CancelOn("judo-tue", day, "ex-new"),
        )
        assertTrue("l'écriture a bien porté sur le cours",
            written.first { it.id == "judo-tue" }.exceptions.any { it.kind == EngagementException2027.Kind.CANCELLED })

        // Tant que le moteur n'a pas recalculé, l'agenda ne dit pas autre chose que le moteur.
        val unchanged = PlanningAgenda.scene(input.copy(engagements = written))
        val tuesdayUnchanged = unchanged.days.first { it.date == PlanningFixture.date(10, 20) }
        assertTrue("l'agenda suit le moteur, sans propre calcul : ${tuesdayUnchanged.rows}",
            tuesdayUnchanged.rows.any { it is PlannedRow && it.state == PlannedState.ON })

        // Le moteur a recalculé : l'occurrence est annulée, l'agenda le dit.
        val cancelled = input.copy(
            engagements = written,
            occurrences = input.occurrences.map {
                if (it.startAt == day + (18 * 60 + 30) * 60_000L) it.copy(cancelled = true) else it
            },
        )
        val tuesdayAfter = PlanningAgenda.scene(cancelled).days.first { it.date == PlanningFixture.date(10, 20) }
        assertTrue("le cours annulé est barré : ${tuesdayAfter.rows}",
            tuesdayAfter.rows.any { it is PlannedRow && it.state == PlannedState.CANCELLED })
    }
}
