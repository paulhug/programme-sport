package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.Plan
import com.programmesport.Step
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.HighlightRole
import com.programmesport.editorial.EditorialCorpus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class TodayComposerTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = ZonedDateTime.of(2027, 1, 14, 7, 30, 0, 0, zone) // jeudi, semaine 2
    private val today = now.toLocalDate()
    private val corpus = EditorialCorpus.default
    private val composer = TodayComposer(AnatomyV2.default.exercises)

    private fun step(id: String, exercise: String, block: Block, sets: Int, reps: Int? = 8, seconds: Int? = null) =
        Step(id, exercise, block, sets, reps = reps, seconds = seconds, rest = 90, instruction = "", purpose = "")

    private val upper = Plan("p-upper", "Haut du corps — force", "strength", listOf(
        step("s1", "scap_pushup", Block.WARMUP, 1, reps = 10),
        step("s2", "bench", Block.MAIN, 4, reps = 6),
        step("s3", "pullup", Block.MAIN, 3, reps = 5),
        step("s4", "side_plank", Block.CORE, 2, reps = null, seconds = 30),
        step("s5", "breathing", Block.COOLDOWN, 1, reps = null, seconds = 60),
    ), reasons = listOf("Dernière séance du haut du corps il y a 4 jours"))
    private val legs = Plan("p-legs", "Jambes", "strength", listOf(step("l1", "squat", Block.MAIN, 4)))
    private val ready = Trajectory.Ready(listOf(
        PlannedSession(upper, 45, "modérée", "haute", listOf("Force")),
        PlannedSession(legs, 35, "soutenue", "normale", emptyList()),
    ), "Séance proposée d'après vos dernières séances.")

    private fun input(vararg acts: DayActivity, trajectory: Trajectory = ready, declined: Boolean = false) = TodayInputs(
        now = now, trajectory = trajectory, declined = declined, activities = acts.toList(),
        daily = corpus["got-winter"], weekTitle = corpus["wk-silence-pousse"],
        pastPhrases = mapOf(today.minusDays(1) to corpus["nemo-swimming"]!!),
        exerciseNames = mapOf("bench" to "Développé couché", "pullup" to "Traction"),
    )

    @Test
    fun aRetiredPhraseIsSaidNotReplaced() {
        // La phrase d'avant-hier a été retirée de la bibliothèque : la page le dit, sans autre phrase à sa place.
        val scene = composer.compose(input().copy(retiredPhraseDays = setOf(today.minusDays(2), today.minusDays(1))))
        val past = scene.pages.filterIsInstance<DayPage.Past>().associateBy { it.date }
        assertTrue(past.getValue(today.minusDays(2)).phraseRetired)
        assertNull(past.getValue(today.minusDays(2)).epigraph)
        // Une phrase présente l'emporte toujours sur la marque « retirée ».
        assertFalse(past.getValue(today.minusDays(1)).phraseRetired)
        assertNotNull(past.getValue(today.minusDays(1)).epigraph)
    }

    @Test
    fun headerAndEpigraphCarryDateWeekAndFullAttribution() {
        val scene = composer.compose(input())
        assertEquals("Jeudi 14 janvier", scene.header.dateFr)
        assertEquals("Semaine 2", scene.header.weekFr)
        assertEquals(Line("wk-silence-pousse", "Silence, on pousse", "Programme Sport"), scene.header.weekTitle)
        val todayPage = scene.pages[scene.todayPage] as DayPage.Today
        assertEquals(EpigraphSize.LARGE, todayPage.epigraph!!.size)
        assertEquals("Eddard Stark — Game of Thrones (2011)", todayPage.epigraph!!.line.attributionFr)
        assertTrue(scene.contentDescriptionFr.contains("Phrase du jour : « L'hiver vient. » — Eddard Stark"))
    }

    @Test
    fun sessionHeroShowsStructureFromThePrescriptionNotInventedTimes() {
        val hero = (composer.compose(input()).pages[2] as DayPage.Today).hero as Hero.Session
        assertEquals("p-upper", hero.planId)
        assertEquals("Prochaine séance", hero.overlineFr)
        assertEquals("Priorité haute", hero.priorityFr)
        val t = hero.timeline
        assertEquals(11, t.totalSets)
        assertEquals(listOf("Échauffement", "Principal", "Gainage", "Retour au calme"), t.blocks.map { it.labelFr })
        assertEquals(0f, t.segments.first().start, 0f)
        assertEquals(1f, t.segments.last().end, 1e-6f)
        t.segments.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start, 1e-6f) }
        // Largeur = part des séries : 4 séries de développé sur 11.
        val bench = t.segments.first { it.exerciseId == "bench" }
        assertEquals(4f / 11, bench.end - bench.start, 1e-6f)
        assertEquals("Développé couché", bench.nameFr)
        assertTrue(bench.prescriptionFr.startsWith("4 × 6 répétitions"))
        assertEquals("scap_pushup", t.segments.first().nameFr) // nom inconnu : l'identifiant, jamais un nom inventé
        assertEquals(listOf("Dernière séance du haut du corps il y a 4 jours"), hero.reasonsFr)
    }

    @Test
    fun muscleFocusComesFromTheAnatomyCatalogWeightedBySets() {
        val focus = ((composer.compose(input()).pages[2] as DayPage.Today).hero as Hero.Session).focus
        assertNotNull(focus); focus!!
        assertEquals(3, focus.total) // principal + gainage seulement
        assertEquals(3, focus.coverage)
        assertTrue(focus.primaryFr.size in 2..5)
        val pecs = AnatomyV2.default.taxonomy.find(com.programmesport.anatomy.StructureId("muscle:pectoralis_major"))!!.labelFr
        assertTrue("le « pousser » est nommé : ${focus.primaryFr}", pecs in focus.primaryFr)
        assertTrue("le « tirer » aussi : ${focus.primaryFr}", "Grand dorsal" in focus.primaryFr)
        assertTrue(focus.highlights.any { it.role == HighlightRole.PRIMARY && it.intensity == 1f })
        assertTrue(focus.highlights.all { it.intensity in 0.35f..1f })
        assertFalse(focus.descriptionFr.contains("partielle"))

        val unknown = Plan("p-x", "Mystère", "strength", listOf(step("a", "bench", Block.MAIN, 3), step("b", "exercice_inconnu", Block.MAIN, 3)))
        val partial = SessionFocus.of(unknown, AnatomyV2.default.exercises)!!
        assertEquals(1, partial.coverage)
        assertTrue(partial.descriptionFr.endsWith("Carte partielle : 1 exercices sur 2 ont une anatomie connue."))
        assertNull(SessionFocus.of(Plan("p-w", "Échauffement seul", "mobility", listOf(step("w", "breathing", Block.WARMUP, 1))), AnatomyV2.default.exercises))
    }

    @Test
    fun everyHeroStateIsTruthful() {
        fun hero(i: TodayInputs) = (composer.compose(i).pages.single { it is DayPage.Today } as DayPage.Today).hero
        assertEquals(Hero.Computing("Calcul des propositions…"), hero(input(trajectory = Trajectory.Computing)))
        assertEquals("Réessayer le calcul", (hero(input(trajectory = Trajectory.Failed("Pack absent"))) as Hero.Failure).retryFr)
        val rest = hero(input(declined = true)) as Hero.Rest
        assertEquals("p-upper", rest.next!!.planId) // la proposition reste à portée
        assertTrue(hero(input(trajectory = Trajectory.Ready(emptyList()))) is Hero.Start)
        val act = DayActivity("a1", today.minusDays(3), "Course", 1800)
        assertEquals("Aucune séance proposée pour l'instant.", (hero(input(act, trajectory = Trajectory.Ready(emptyList()))) as Hero.Empty).messageFr)
    }

    @Test
    fun pagesTraversePastDaysTodayAndUndatedNextSessions() {
        val scene = composer.compose(input(
            DayActivity("a1", today.minusDays(1), "Course", 2700),
            DayActivity("a2", today.minusDays(1), "Vélo", null),
            DayActivity("a3", today.minusDays(1), "Natation", 1200, needsReview = true),
        ))
        assertEquals(listOf("Avant-hier", "Hier", "Aujourd'hui", "Ensuite"), scene.pages.map { it.titleFr })
        assertEquals(2, scene.todayPage)
        val yesterday = scene.pages[1] as DayPage.Past
        assertEquals("3 activités · 45 min vérifiées · 1 à relire", yesterday.summaryFr)
        assertEquals(listOf("45 min", "durée non renseignée", "données à relire"), yesterday.activities.map { it.detailFr })
        assertEquals("nemo-swimming", yesterday.epigraph!!.line.entryId) // la phrase réellement montrée ce jour-là
        assertNull((scene.pages[0] as DayPage.Past).epigraph) // pas d'historique : pas de phrase inventée
        val next = scene.pages[3] as DayPage.Next
        assertEquals(listOf(2), next.sessions.map { it.rank })
        assertTrue(next.noteFr.contains("sans date"))
        assertFalse("repos choisi : pas de « Ensuite » qui pousse à s'entraîner", composer.compose(input(declined = true)).pages.any { it is DayPage.Next })
    }

    @Test
    fun rhythmCountsOnlyVerifiedDurationsAndNeverTurnsUnknownIntoZero() {
        val r = composer.compose(input(
            DayActivity("a", today, "Course", 900),                              // 15 min
            DayActivity("b", today.minusDays(2), "Vélo", 5400),                  // 1 h 30
            DayActivity("c", today.minusDays(2), "Marche", null),                // durée inconnue
            DayActivity("d", today.minusDays(4), "Natation", 3600, needsReview = true),
            DayActivity("e", today.minusDays(10), "Course", 1800),               // hors des 7 jours
        )).rhythm!!
        assertEquals(14, r.days.size)
        assertTrue(r.days.last().isToday)
        assertEquals(5400L, r.scaleSeconds)
        assertEquals(900f / 5400, r.days.last().height, 1e-6f)
        val d2 = r.days[11]
        assertEquals(1, d2.unknownDuration)
        assertEquals(5400L, d2.verifiedSeconds)
        val d4 = r.days[9]
        assertEquals(0L, d4.verifiedSeconds); assertEquals(1, d4.toReview); assertEquals(0f, d4.height, 0f)
        assertTrue(d4.detailFr.endsWith("1 à relire, exclues du volume"))
        assertEquals(3, r.activeDays7)
        assertEquals("1 h 45 min", r.verified7Fr)
        assertEquals(1, r.toReview7)
        assertEquals("3 jours actifs sur les 7 derniers", r.headlineFr)
        assertTrue(r.descriptionFr.endsWith("Ce n'est pas un objectif."))
        // Une courte sortie ne remplit pas la barre : échelle minimale de 45 min.
        val short = composer.compose(input(DayActivity("s", today, "Marche", 900))).rhythm!!
        assertEquals(1f / 3, short.days.last().height, 1e-6f)
        assertEquals("Chaque mouvement compte", composer.compose(input()).rhythm!!.headlineFr)
        assertNull(composer.compose(input().copy(sections = setOf("recent"))).rhythm)
    }

    @Test
    fun signalsKeepInstantSourceAndAskForASecureWindow() {
        val signals = listOf(
            ObservedSignal("resting_hr", "Fréquence cardiaque au repos", "52 bpm", now.minusHours(1).toInstant(), "Samsung Health"),
            ObservedSignal("sleep", "Sommeil", "7 h 10 min", now.minusDays(1).withHour(23).withMinute(5).toInstant(), "Samsung Health"),
            ObservedSignal("steps", "Pas", "8 412", now.minusDays(3).toInstant(), "Health Connect"),
        )
        val view = composer.compose(input().copy(signals = SignalsInput.Ready(signals))).signals as SignalsView.Ready
        assertTrue(view.secureWindow)
        assertEquals(listOf("aujourd'hui 06:30", "hier 23:05", "11 janv. 07:30"), view.cards.map { it.whenFr })
        assertEquals(listOf(Freshness.FRESH, Freshness.OLDER, Freshness.OLDER), view.cards.map { it.freshness })
        assertEquals(SignalsView.Hidden, composer.compose(input()).signals)
        assertEquals(SignalsView.Loading, composer.compose(input().copy(signals = SignalsInput.Loading)).signals)
        assertTrue(composer.compose(input().copy(signals = SignalsInput.Failed)).signals is SignalsView.Failed)
    }

    @Test
    fun capAndQuickActionsKeepEveryCapabilityOfTheOldScreen() {
        val goals = listOf(TodayGoal("g-late", "Traction stricte"), TodayGoal("g-10k", "10 km en moins d'une heure", today.plusDays(9)),
            TodayGoal("g-old", "Gainage 2 min", today.minusDays(3)), TodayGoal("g-4", "Mobilité des hanches", today.plusDays(60)))
        val scene = composer.compose(input(DayActivity("a", today.minusDays(1), "Course", 1800, sportKey = "run")).copy(goals = goals, withoutEquipment = true))
        val cap = scene.cap!!
        // Échéances d'abord, la plus proche en tête ; sans échéance en dernier ; trois au plus, le reste compté.
        assertEquals(listOf("g-old", "g-10k", "g-4"), cap.goals.map { it.id })
        assertEquals(listOf("échéance passée de 3 jours", "échéance dans 9 jours", "échéance dans 60 jours"), cap.goals.map { it.deadlineFr })
        assertEquals(listOf(true, true, false), cap.goals.map { it.soon })
        assertEquals("et 1 autre objectif", cap.moreFr)
        assertEquals("Course · hier · 30 min", scene.rhythm!!.last!!.textFr)
        assertEquals(QuickAction.Id.entries.toList(), scene.actions.map { it.id })
        assertEquals("Rétablir mon matériel", scene.actions.first { it.id == QuickAction.Id.EQUIPMENT }.labelFr)
        assertEquals("Revoir les propositions", composer.compose(input(declined = true)).actions.first { it.id == QuickAction.Id.REST }.labelFr)
        // Sans objectif : une invitation, pas une rangée générique ; sections masquées : rien.
        assertNotNull(composer.compose(input()).cap!!.inviteFr)
        assertEquals("Ancienne liste de noms encore lue", "Force", composer.compose(input().copy(activeGoalsFr = listOf("Force"))).cap!!.goals.single().nameFr)
        assertNull(composer.compose(input().copy(sections = emptySet())).cap)
        assertNull(composer.compose(input(DayActivity("a", today, "Course", 60)).copy(sections = setOf("week"))).rhythm!!.last)
    }

    @Test
    fun theWeekIsSplitBySportFamilyFromVerifiedDurationsOnly() {
        val r = composer.compose(input(
            DayActivity("a", today, "Course", 1800, sportKey = "run"),
            DayActivity("b", today, "Musculation", 2700, sportKey = "strength"),
            DayActivity("c", today, "Marche", null, sportKey = "walk"),
            DayActivity("d", today, "Natation", 3600, needsReview = true, sportKey = "swim"),
            DayActivity("e", today.minusDays(9), "Vélo", 3600, sportKey = "bike"),
        )).rhythm!!
        val d = r.days.last()
        assertEquals(listOf(SportFamily.STRENGTH, SportFamily.RUN), d.segments.map { it.family })
        assertEquals(1f, d.segments.sumOf { it.height.toDouble() }.toFloat() / d.height, 0.001f)
        assertEquals(listOf(SportFamily.WALK), d.unknownFamilies)
        // À relire : ni barre ni point ; la famille reste dans la légende (l'activité existe).
        assertEquals(listOf(SportFamily.STRENGTH, SportFamily.RUN, SportFamily.WALK, SportFamily.BIKE, SportFamily.SWIM), r.families)
        assertEquals(1, r.previousActiveDays7)
    }

    @Test
    fun theGestureOfTheDayComesFromTheNextSessionAndChangesWithTheDay() {
        val facts = mapOf(
            "bench" to GestureFacts(listOf("Omoplates serrées", "Pieds ancrés"), listOf("Fesses décollées" to "Gardez le bassin au banc"), "Guide complet"),
            "pullup" to GestureFacts(listOf("Épaules basses"), emptyList(), "Fiche essentielle"),
        )
        val withPedagogy = TodayComposer(null, GestureSource { facts[it] })
        val g = withPedagogy.compose(input()).gesture!!
        assertTrue(g.exerciseId in facts.keys)
        assertTrue(g.whyFr.startsWith("Au programme de votre prochaine séance : "))
        val other = withPedagogy.compose(input().copy(now = now.plusDays(1))).gesture!!
        assertTrue("Le geste change d'un jour à l'autre", other.exerciseId != g.exerciseId)
        // Pas de séance proposée (repos choisi) ou pas de fiche : pas de geste inventé.
        assertNull(withPedagogy.compose(input(declined = true)).gesture)
        assertNull(composer.compose(input()).gesture)
        assertNull(TodayComposer(null, GestureSource { null }).compose(input()).gesture)
    }

    /** CV-GUIDES-8 : guide, puis démonstration rédigée, puis ancienne planche, puis le reste ; sans dessin, pas de cadre. */
    @Test
    fun theGestureOfTheDayPrefersWhatTheSheetCanShow() {
        fun facts(bench: GestureFigure, pullup: GestureFigure) = mapOf(
            "bench" to GestureFacts(listOf("Omoplates serrées", "Pieds ancrés"), emptyList(), "Fiche essentielle", bench),
            "pullup" to GestureFacts(listOf("Épaules basses"), emptyList(), "Fiche essentielle", pullup),
        )
        fun pick(f: Map<String, GestureFacts>, days: Long) = TodayComposer(null, GestureSource { f[it] }).compose(input().copy(now = now.plusDays(days))).gesture!!
        val week = 0L..6L
        // Un seul exercice illustré : il est le geste de chaque jour, et la carte montre son dessin.
        listOf(GestureFigure.GUIDE, GestureFigure.AUTHORED, GestureFigure.LEGACY).forEach { shown ->
            week.map { pick(facts(GestureFigure.NONE, shown), it) }.forEach { g ->
                assertEquals(shown.name, "pullup", g.exerciseId); assertTrue(g.illustrated)
            }
        }
        // Guide avant démonstration rédigée, démonstration rédigée avant ancienne planche.
        week.forEach { assertEquals("bench", pick(facts(GestureFigure.GUIDE, GestureFigure.AUTHORED), it).exerciseId) }
        week.forEach { assertEquals("pullup", pick(facts(GestureFigure.LEGACY, GestureFigure.AUTHORED), it).exerciseId) }
        // Même rang : la rotation du jour reste.
        assertEquals(2, week.map { pick(facts(GestureFigure.AUTHORED, GestureFigure.AUTHORED), it).exerciseId }.toSet().size)
        // Aucun exercice illustré : un geste quand même, sans cadre de croquis.
        week.map { pick(facts(GestureFigure.NONE, GestureFigure.NONE), it) }.forEach { assertFalse(it.illustrated) }
    }

    @Test
    fun anOpenSessionIsResumedByTheHeroNotStartedAgain() {
        val live = LiveNote("Haut du corps", "Développé couché · série 2 sur 4", "3 séries sur 14", 3f / 14, "commencée à 18:42")
        // Pendant une séance ouverte, le moteur ne propose rien (« La séance en cours est conservée. ») : sans historique,
        // l'ancien héros disait alors « Votre historique est vide » et proposait un test guidé (CV-SEANCE-9).
        val heldByEngine = Trajectory.Ready(emptyList(), "La séance en cours est conservée.")
        listOf(input(), input(trajectory = heldByEngine), input(declined = true), input(trajectory = Trajectory.Computing)).forEach { base ->
            val scene = composer.compose(base.copy(live = live))
            val hero = (scene.pages[scene.todayPage] as DayPage.Today).hero as Hero.Live
            assertEquals(Hero.Live("Séance en cours", "Haut du corps", "Développé couché · série 2 sur 4", "3 séries sur 14 · commencée à 18:42", 3f / 14), hero)
            assertEquals("Reprendre la séance", hero.resumeFr)
            assertTrue(scene.contentDescriptionFr.contains("Séance en cours : Haut du corps, Développé couché · série 2 sur 4."))
            assertEquals(listOf(TodayEffect.ResumeLive), TodayReducer.reduce(scene, TodayUi.initial(scene), TodayEvent.TapHero).second)
            assertNull("aucune autre séance proposée", scene.gesture)
        }
        assertEquals(listOf(TodayEffect.OpenPlan("p-upper")), TodayReducer.reduce(composer.compose(input()), TodayUi.initial(composer.compose(input())), TodayEvent.TapHero).second)
        // Restée ouverte : on le dit, sans inventer de durée.
        val old = (composer.compose(input().copy(live = LiveNote("Jambes", "En pause", leftOpen = true))).let { it.pages[it.todayPage] } as DayPage.Today).hero as Hero.Live
        assertEquals("Séance restée ouverte", old.overlineFr)
        assertNull(old.detailFr)
        assertNull(old.progress)
    }

    /** Fidélité du journal : une séance partiellement réalisée et une correction se disent sur la ligne du jour. */
    @Test
    fun aPartialSessionAndACorrectionAreSaidOnTodaysLine() {
        val partial = DayActivity("a1", today, "Musculation", 1500, sportKey = "strength",
            outcome = com.programmesport.experience.journal.ActivityOutcome.PARTIAL, corrected = true)
        val done = DayActivity("a2", today, "Course", 1800, sportKey = "run")
        val page = composer.compose(input(partial, done)).pages.filterIsInstance<DayPage.Today>().single()
        assertEquals(listOf("partiellement réalisée · 25 min · corrigée", "30 min"), page.doneToday.map { it.detailFr })
    }
}
