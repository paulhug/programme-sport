package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.Plan
import com.programmesport.Step
import com.programmesport.editorial.EditorialCorpus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TodayInteractionTest {
    private val now = ZonedDateTime.of(2027, 1, 14, 7, 30, 0, 0, ZoneId.of("Europe/Paris"))
    private val corpus = EditorialCorpus.default
    private val plan = Plan("p1", "Haut du corps", "strength", listOf(
        Step("s1", "bench", Block.MAIN, 4, reps = 6, rest = 120, instruction = "", purpose = ""),
        Step("s2", "pullup", Block.MAIN, 3, reps = 5, rest = 120, instruction = "", purpose = ""),
    ))
    private val scene = TodayComposer().compose(TodayInputs(
        now = now,
        trajectory = Trajectory.Ready(listOf(PlannedSession(plan, 40, "modérée", "haute", emptyList()), PlannedSession(plan.copy(id = "p2"), 30, "légère", "normale", emptyList()))),
        activities = listOf(DayActivity("a1", now.toLocalDate().minusDays(1), "Course", 1800)),
        daily = corpus["got-winter"], weekTitle = corpus["wk-silence-pousse"],
        pastPhrases = mapOf(now.toLocalDate().minusDays(1) to corpus["nemo-swimming"]!!),
        exerciseNames = mapOf("bench" to "Développé couché"),
    ))
    private fun run(vararg events: TodayEvent, from: TodayUi = TodayUi.initial(scene)): Pair<TodayUi, List<TodayEffect>> =
        events.fold(from to emptyList()) { (ui, fx), e -> TodayReducer.reduce(scene, ui, e).let { (n, f) -> n to fx + f } }

    @Test
    fun swipingBetweenDaysSettlesWithOneHapticAndAnnouncesTheDay() {
        assertEquals(2, TodayUi.initial(scene).page)
        val (ui, fx) = run(TodayEvent.SettlePage(1))
        assertEquals(1, ui.page)
        assertEquals(listOf(TodayEffect.Haptic(HapticKind.PAGE), TodayEffect.Announce("Hier")), fx)
        assertEquals(emptyList<TodayEffect>(), run(TodayEvent.SettlePage(2)).second) // même page : rien
        assertEquals(scene.pages.lastIndex, run(TodayEvent.SettlePage(99)).first.page)
    }

    @Test
    fun theEpigraphFollowsTheDayItWasShownOn() {
        assertEquals(listOf(TodayEffect.OpenQuote("got-winter")), run(TodayEvent.TapEpigraph).second)
        assertEquals(TodayEffect.OpenQuote("nemo-swimming"), run(TodayEvent.SettlePage(1), TodayEvent.TapEpigraph).second.last())
        val (ui, fx) = run(TodayEvent.LongPressEpigraph)
        assertEquals(listOf(TodayEffect.Haptic(HapticKind.CONFIRM), TodayEffect.ToggleFavorite("got-winter")), fx)
        assertEquals(null, ui.sheet)
        assertEquals("wk-silence-pousse", run(TodayEvent.TapWeekTitle).first.sheet)
        assertEquals(null, run(TodayEvent.TapEpigraph, TodayEvent.DismissSheet).first.sheet)
        assertEquals("pas d'épigraphe sur « Ensuite »", emptyList<TodayEffect>(), run(TodayEvent.SettlePage(3), TodayEvent.TapEpigraph).second.drop(2))
    }

    @Test
    fun heroOpensTheSessionAndLongPressOffersEveryQuickAction() {
        assertEquals(listOf(TodayEffect.OpenPlan("p1")), run(TodayEvent.TapHero).second)
        assertEquals(TodayEffect.OpenPlan("p2"), run(TodayEvent.SettlePage(3), TodayEvent.TapHero).second.last())
        val (menu, fx) = run(TodayEvent.LongPressHero)
        assertTrue(menu.quickActions)
        assertEquals(TodayEffect.Haptic(HapticKind.LONG_PRESS), fx.first())
        val (closed, applied) = run(TodayEvent.Quick(QuickAction.Id.EQUIPMENT), from = menu)
        assertFalse(closed.quickActions)
        assertEquals(listOf(TodayEffect.Haptic(HapticKind.CONFIRM), TodayEffect.ToggleEquipment), applied)
        assertEquals(listOf(TodayEffect.Modal("activity")), run(TodayEvent.Quick(QuickAction.Id.OTHER_SPORT)).second)
        assertEquals(listOf(TodayEffect.Modal("pain")), run(TodayEvent.Quick(QuickAction.Id.PAIN)).second)
        assertEquals(TodayEffect.ToggleRest, run(TodayEvent.Quick(QuickAction.Id.REST)).second.last())
        assertEquals(listOf(TodayEffect.AskAssistant("Pourquoi cette séance aujourd'hui ?")), run(TodayEvent.Quick(QuickAction.Id.ASK_WHY)).second)
        assertEquals(emptyList<TodayEffect>(), run(TodayEvent.SettlePage(1), TodayEvent.LongPressHero).second.drop(2)) // pas de menu sur un jour passé
    }

    /** La feuille s'ouvre par le bouton, sans promettre une séance produite par le moteur. */
    @Test
    fun changeMySessionOpensTheSameSheetWithoutAGesture() {
        val (ui, fx) = run(TodayEvent.OpenQuickActions)
        assertTrue(ui.quickActions)
        assertTrue(fx.isEmpty())
        assertFalse(run(TodayEvent.SettlePage(1), TodayEvent.OpenQuickActions).first.quickActions)
        val after = run(TodayEvent.OpenQuickActions, TodayEvent.Quick(QuickAction.Id.OTHER_SPORT))
        assertFalse(after.first.quickActions)
        assertEquals(listOf(TodayEffect.Modal("activity")), after.second)
    }

    @Test
    fun scrubbingTicksOnlyWhenTheItemUnderTheFingerChanges() {
        val (ui, fx) = run(TodayEvent.ScrubRhythm(13), TodayEvent.ScrubRhythm(13), TodayEvent.ScrubRhythm(12), TodayEvent.ScrubRhythm(null))
        assertEquals(12, ui.rhythmFocus)
        assertEquals(2, fx.count { it == TodayEffect.Haptic(HapticKind.TICK) })
        assertTrue((fx[1] as TodayEffect.Announce).textFr.startsWith("Jeudi 14 janvier"))
        val (seg, sfx) = run(TodayEvent.ScrubSegment(0), TodayEvent.ScrubSegment(0), TodayEvent.ScrubSegment(null))
        assertEquals(0, seg.segmentFocus)
        assertEquals(TodayEffect.Announce("Développé couché : 4 × 6 répétitions · poids du corps · repos 2 min"), sfx[1])
        assertEquals(null, run(TodayEvent.ScrubSegment(0), TodayEvent.ScrubSegment(7)).first.segmentFocus)
    }

    @Test
    fun signalsProgressAndGoalsNavigate() {
        assertEquals(listOf(TodayEffect.OpenMetric("sleep")), run(TodayEvent.TapSignal("sleep")).second)
        assertEquals(listOf(TodayEffect.Navigate("progress")), run(TodayEvent.OpenProgress).second)
        // Un objectif inconnu de la scène ouvre la trajectoire entière, jamais un objet inventé.
        assertEquals(listOf(TodayEffect.OpenGoal(null)), run(TodayEvent.TapGoal("absent")).second)
        assertEquals(listOf(TodayEffect.OpenGoal(null)), run(TodayEvent.TapGoal(null)).second)
        assertEquals(listOf(TodayEffect.OpenActivity("a1")), run(TodayEvent.OpenActivity("a1")).second)
    }

    @Test
    fun reducedMotionShowsTheFinalStateImmediately() {
        assertTrue(TodayMotion.entrance(true).all { it.delayMs == 0 && it.durationMs == 0 && it.riseDp == 0f })
        assertEquals(null, TodayMotion.pageSpring(true))
        assertEquals(0, TodayMotion.heroOpenMs(true))
        assertEquals(1f, TodayMotion.pressScale(true), 0f)
        val normal = TodayMotion.entrance(false)
        assertEquals(TodayMotion.Element.entries.toList(), normal.map { it.element })
        assertTrue("tout est en place en moins d'une seconde", normal.all { it.delayMs + it.durationMs <= 900 })
        assertTrue(normal.zipWithNext().all { (a, b) -> a.delayMs <= b.delayMs })
        assertEquals(0, TodayMotion.rhythmBarDelayMs(13, true))
    }
}
