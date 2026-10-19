package com.programmesport.experience.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** « Changer ma séance » : DÉMONSTRATION sur un catalogue synthétique (les vrais choix viennent du moteur). */
class SessionSwitchTest {
    companion object {
        val sports = listOf(
            SwitchSport(SwitchOption("strength", "Musculation"), listOf(
                SwitchOption("full", "Full Body", "Tout le corps, une séance"),
                SwitchOption("upper", "Haut du corps"),
                SwitchOption("lower", "Bas du corps", unavailableFr = "Douleur au genou ouverte dans le journal"),
            ), listOf(20, 30, 45, 60)),
            SwitchSport(SwitchOption("run", "Course à pied"), listOf(SwitchOption("easy", "Footing facile")), listOf(30, 45, 60, 75)),
            SwitchSport(SwitchOption("mobility", "Mobilité"), listOf(SwitchOption("mob", "Mobilité et contrôle")), listOf(15)),
            SwitchSport(SwitchOption("swim", "Natation", unavailableFr = "Aucun lieu de baignade connu"), emptyList(), emptyList()),
        )
        val ready = SwitchProposal.Ready("Full Body — force", 44, "modérée", listOf("Échauffement", "Force", "Retour au calme"),
            listOf("Squat barre", "Développé couché", "Tractions"), "Vos jambes ont récupéré depuis mardi.")
    }

    @Test fun theOwnersPathTakesThreeTouchesAndSaysWhereItIs() {
        var c = SwitchChoice()
        var s = SessionSwitch.scene(sports, c, null, "Haut du corps — force")
        assertEquals(SwitchStep.SPORT, s.step)
        assertEquals("Quel sport ?", s.questionFr)
        assertEquals(1, s.questionIndex)
        assertNull(s.crumbFr)
        assertEquals("Fermer", s.backFr)
        assertEquals("Garder « Haut du corps — force »", s.keepFr)
        // Indisponible : visible, désactivé, avec sa raison.
        assertEquals(SwitchTile("swim", "Natation", "Aucun lieu de baignade connu", false, false), s.tiles.last())

        c = SessionSwitch.pickSport(sports, "strength")
        s = SessionSwitch.scene(sports, c, null, null)
        assertEquals(SwitchStep.TYPE, s.step)
        assertEquals("Quel type de séance ?", s.questionFr)
        assertEquals("Musculation", s.crumbFr)
        assertFalse(s.tiles.single { it.id == "lower" }.enabled)
        assertEquals("Douleur au genou ouverte dans le journal", s.tiles.single { it.id == "lower" }.detailFr)

        c = SessionSwitch.pickType(sports, c, "full")
        s = SessionSwitch.scene(sports, c, null, null)
        assertEquals(SwitchStep.DURATION, s.step)
        assertEquals(listOf("20 min", "30 min", "45 min", "1 h"), s.tiles.map { it.titleFr })

        c = SessionSwitch.pickMinutes(c, 45)
        s = SessionSwitch.scene(sports, c, null, null)
        assertEquals(SwitchStep.PROPOSAL, s.step)
        assertEquals("Préparation de votre séance…", s.questionFr)
        assertEquals(SwitchProposal.Preparing, s.proposal)
        assertEquals("Musculation · Full Body · 45 min", s.crumbFr)

        s = SessionSwitch.scene(sports, c, ready, null)
        assertEquals("Proposition prête", s.questionFr)
        assertEquals(ready, s.proposal)
        assertEquals(3, s.questionIndex)
    }

    @Test fun aSingleChoiceIsSkippedForwardAndBackward() {
        // Course : un seul type → la durée vient directement ; le fil le dit.
        val run = SessionSwitch.pickSport(sports, "run")
        assertEquals(SwitchStep.DURATION, SessionSwitch.step(run))
        assertEquals("Course à pied · Footing facile", SessionSwitch.scene(sports, run, null, null).crumbFr)
        assertEquals(SwitchChoice(), SessionSwitch.back(sports, run))
        // Mobilité : un type, une durée → la proposition ; « retour » revient au choix du sport.
        val mob = SessionSwitch.pickSport(sports, "mobility")
        assertEquals(SwitchStep.PROPOSAL, SessionSwitch.step(mob))
        assertEquals("Mobilité · Mobilité et contrôle · 15 min", SessionSwitch.scene(sports, mob, null, null).crumbFr)
        assertEquals(SwitchChoice(), SessionSwitch.back(sports, mob))
        assertNull("à la première étape, retour = fermer", SessionSwitch.back(sports, SwitchChoice()))
    }

    @Test fun backKeepsTheEarlierAnswers() {
        val c = SwitchChoice("strength", "full", 45)
        assertEquals(SwitchChoice("strength", "full", null), SessionSwitch.back(sports, c))
        assertEquals(SwitchChoice("strength", null, null), SessionSwitch.back(sports, SwitchChoice("strength", "full", null)))
        assertEquals("Étape précédente", SessionSwitch.scene(sports, SwitchChoice("strength"), null, null).backFr)
        val none = SessionSwitch.scene(sports, c, SwitchProposal.None("Aucune séance de 20 min ne couvre tout le corps."), null)
        assertEquals("Rien ne tient dans ces choix", none.questionFr)
    }

    @Test fun durationsAreWrittenTheWayTheyAreSaid() {
        assertEquals(listOf("15 min", "45 min", "1 h", "1 h 15", "1 h 05"), listOf(15, 45, 60, 75, 65).map(SessionSwitch::minutesFr))
    }
}
