package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.Plan
import com.programmesport.SessionReducer
import com.programmesport.Step
import com.programmesport.experience.training.LiveBadge
import com.programmesport.experience.training.LiveIdle
import com.programmesport.experience.training.TrainingHero
import com.programmesport.experience.training.TrainingHome
import com.programmesport.experience.training.TrainingHomeInputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Actions du jour (CV-SEANCE-9, CV-SEANCE-10) : un nom par action, le même sur Aujourd'hui et sur Entraînement ;
 * pendant une séance ouverte, « Reprendre la séance » seule, et aucun bouton qui propose d'en commencer une autre.
 */
class DayActionsTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = ZonedDateTime.of(2027, 1, 14, 7, 30, 0, 0, zone)
    private val plan = Plan("p1", "Haut du corps", "strength", listOf(
        Step("s1", "bench", Block.MAIN, 4, reps = 6, rest = 120, instruction = "", purpose = ""),
        Step("s2", "pullup", Block.MAIN, 3, reps = 5, rest = 120, instruction = "", purpose = ""),
    ))
    private val ready = Trajectory.Ready(listOf(PlannedSession(plan, 40, "modérée", "haute", emptyList())))
    private val history = listOf(DayActivity("a1", now.toLocalDate().minusDays(1), "Course", 1800))
    private val live = LiveNote("Haut du corps", "Développé couché · série 2 sur 4", "3 séries sur 7", 3f / 7, "commencée à 07:05")

    private fun scene(trajectory: Trajectory = ready, declined: Boolean = false, live: LiveNote? = null, activities: List<DayActivity> = history) =
        TodayComposer().compose(TodayInputs(now = now, trajectory = trajectory, declined = declined, activities = activities, live = live))

    @Test
    fun theOpeningButtonIsNamedAfterWhatIsPlannedAndTheSheetTakesItsName() {
        val planned = scene().change!!
        assertEquals(SessionEntry("Changer ma séance", "Haut du corps"), planned)
        assertEquals("Changer ma séance", planned.sheetTitleFr)
        // Repos choisi, proposition gardée à portée : elle reste prévue.
        assertEquals("Changer ma séance", scene(declined = true).change!!.labelFr)
        // Rien de prévu : repos réel (le moteur ne rend rien), historique vide, aucune séance, calcul en échec.
        val nothing = listOf(scene(Trajectory.Ready(emptyList()), declined = true), scene(Trajectory.Ready(emptyList()), activities = emptyList()),
            scene(Trajectory.Ready(emptyList(), "Aucune séance compatible.")), scene(Trajectory.Failed("Calcul impossible")))
        nothing.forEach { s ->
            assertEquals(SessionEntry("Choisir une séance", null), s.change)
            assertEquals("Choisir une séance", s.change!!.sheetTitleFr)
        }
        // Pendant le calcul, on ne sait pas encore : pas de bouton qui changerait de nom une seconde plus tard.
        assertNull(scene(Trajectory.Computing).change)
    }

    @Test
    fun anOpenSessionLeavesResumeAloneOnToday() {
        val s = scene(live = live)
        assertNull("pas de « Changer ma séance » pendant une séance ouverte", s.change)
        assertTrue("pas de réglages du jour pendant une séance ouverte", s.actions.isEmpty() && s.settings.isEmpty())
        assertEquals("Reprendre la séance", ((s.pages[s.todayPage] as DayPage.Today).hero as Hero.Live).resumeFr)
        // Appui long et bouton des réglages : rien à ouvrir, donc rien d'annoncé, aucune feuille vide.
        val ui = TodayUi.initial(s)
        assertEquals(ui to emptyList<TodayEffect>(), TodayReducer.reduce(s, ui, TodayEvent.LongPressHero))
        assertEquals(ui to emptyList<TodayEffect>(), TodayReducer.reduce(s, ui, TodayEvent.OpenQuickActions))
        assertEquals(listOf(TodayEffect.ResumeLive), TodayReducer.reduce(s, ui, TodayEvent.TapHero).second)
        // Aucune autre séance n'est mise en avant, même par la page « Ensuite » (qui revient à la fin de la séance).
        val two = Trajectory.Ready(listOf(PlannedSession(plan, 40, "modérée", "haute", emptyList()), PlannedSession(plan.copy(id = "p2", name = "Jambes"), 30, "légère", "normale", emptyList())))
        assertTrue(scene(two).pages.any { it is DayPage.Next })
        assertTrue(scene(two, live = live).pages.none { it is DayPage.Next })
    }

    @Test
    fun theSettingsSheetHasOneNamePerAction() {
        val s = scene()
        assertEquals(listOf("Noter une activité déjà faite", "Signaler une douleur ou une restriction", "Sans matériel aujourd'hui",
            "Me reposer aujourd'hui", "Comprendre ma prochaine séance"), s.settings.map { it.labelFr })
        assertEquals("Revoir les propositions", scene(declined = true).settings.single { it.id == QuickAction.Id.REST }.labelFr)
        // L'appui long annonce le nom de la feuille, le même que son bouton.
        val (open, fx) = TodayReducer.reduce(s, TodayUi.initial(s), TodayEvent.LongPressHero)
        assertTrue(open.quickActions)
        assertEquals(listOf(TodayEffect.Haptic(HapticKind.LONG_PRESS), TodayEffect.Announce("Réglages d'aujourd'hui")), fx)
        // « Noter une activité déjà faite » ouvre le formulaire d'activité existant, rien d'autre.
        assertEquals(listOf(TodayEffect.Modal("activity")), TodayReducer.reduce(s, open, TodayEvent.Quick(QuickAction.Id.OTHER_SPORT)).second)
        // Le repos ne dit plus « activité libre » : le même nom que l'action.
        val rest = (scene(declined = true).let { it.pages[it.todayPage] } as DayPage.Today).hero as Hero.Rest
        assertTrue(rest.bodyFr.endsWith("Une activité déjà faite peut toujours être notée."))
    }

    @Test
    fun everyActionNameIsDistinctAndWrittenForPeople() {
        val names = listOf(DayActions.CHANGE_FR, DayActions.CHOOSE_FR, DayActions.RESUME_FR, DayActions.SETTINGS_FR, DayActions.REST_FR,
            DayActions.REST_UNDO_FR, DayActions.NOTE_ACTIVITY_FR, DayActions.DISMISS_PROPOSAL_FR, DayActions.VIEW_SESSION_FR, DayActions.WHY_FR,
            DayActions.WHY_HIDE_FR)
        assertEquals("un nom par action", names.size, names.toSet().size)
        names.forEach { n ->
            assertFalse(n, Regex("moteur|[a-z]+_[a-z]+|Pas aujourd'hui|autre sport|autre séance").containsMatchIn(n))
            assertTrue("phrase courte : $n", n.length <= 32)
        }
    }

    @Test
    fun theLiveNoteSpeaksLikeTheResumeBar() {
        val badge = LiveBadge("s", "Jambes", "Repos après Squat", 0.25f, "2 séries sur 8", "commencée hier à 18:42", LiveIdle.LEFT_OPEN, null, "")
        assertEquals(LiveNote("Jambes", "Repos après Squat", "2 séries sur 8", 0.25f, "commencée hier à 18:42", leftOpen = true), LiveNote.of(badge))
        assertFalse(LiveNote.of(badge.copy(idle = LiveIdle.QUIET)).leftOpen)
        val hero = (scene(live = LiveNote.of(badge)).let { it.pages[it.todayPage] } as DayPage.Today).hero as Hero.Live
        assertEquals("Séance restée ouverte", hero.overlineFr)
        assertEquals("2 séries sur 8 · commencée hier à 18:42", hero.detailFr)
    }

    @Test
    fun trainingUsesTheSameNamesAndHoldsDuringAnOpenSession() {
        val start = now.toInstant()
        fun training(trajectory: Trajectory, open: Boolean) = TrainingHome.scene(TrainingHomeInputs(trajectory,
            if (open) SessionReducer.start("live", plan, start.toEpochMilli() - 600_000) else null, emptyList(), emptyMap(), start, zone))
        assertEquals(SessionEntry("Changer ma séance", "Haut du corps"), training(ready, false).change)
        assertEquals(SessionEntry("Choisir une séance", null), training(Trajectory.Ready(emptyList()), false).change)
        assertEquals(SessionEntry("Choisir une séance", null), training(Trajectory.Failed("Calcul impossible"), false).change)
        assertNull(training(Trajectory.Computing, false).change)
        // Pendant une séance ouverte : le moteur ne propose rien, et l'accueil ne dit pas « Choisir mes objectifs ».
        val held = training(Trajectory.Ready(emptyList(), "La séance en cours est conservée."), true)
        assertNull(held.change)
        assertEquals(TrainingHero.Held("La prochaine séance sera proposée quand la séance en cours sera terminée."), held.hero)
        assertNull("jamais de bouton de séance à côté de « Reprendre la séance »", training(ready, true).change)
        // Même si le moteur rendait des séances : ni « Voir la séance complète » (et son « Commencer »), ni « Ensuite ».
        val two = Trajectory.Ready(listOf(PlannedSession(plan, 40, "modérée", "haute", emptyList()),
            PlannedSession(plan.copy(id = "p2", name = "Jambes"), 30, "légère", "normale", emptyList())))
        val open = training(two, true)
        assertTrue(open.hero is TrainingHero.Held)
        assertTrue(open.trajectory.isEmpty())
        assertTrue(training(two, false).trajectory.isNotEmpty())
    }

    @Test
    fun theSessionSwitchSheetTakesTheNameOfItsButton() {
        val sports = listOf(com.programmesport.experience.training.SwitchSport(
            com.programmesport.experience.training.SwitchOption("run", "Course à pied"), emptyList(), listOf(30)))
        val choice = com.programmesport.experience.training.SwitchChoice()
        val planned = com.programmesport.experience.training.SessionSwitch.scene(sports, choice, null, scene().change!!.plannedFr)
        assertEquals("Changer ma séance", planned.titleFr)
        assertEquals("Garder « Haut du corps »", planned.keepFr)
        val nothing = scene(Trajectory.Ready(emptyList()), activities = emptyList()).change!!
        val free = com.programmesport.experience.training.SessionSwitch.scene(sports, choice, null, nothing.plannedFr)
        assertEquals(nothing.sheetTitleFr, free.titleFr)
        assertEquals("Choisir une séance", free.titleFr)
        assertEquals("Choisir une séance", com.programmesport.experience.training.SessionSwitch.scene(sports, choice, null, "  ").titleFr)
    }
}
