package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.experience.planning.*
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Le planning vivant (décisions §A) sur le banc de DÉMONSTRATION ([Planning2027Demo]) : l'agenda montre les trois
 * natures, une raison se déplie, un cours s'annule ce jour-là puis se rétablit, un cours s'ajoute (validation, reçu,
 * « Annuler ») ; les feuilles et « Cette semaine » sont capturées ; à 360 dp × 200 % rien n'est coupé. Les écritures
 * sont celles du prototype (en mémoire) ; l'écran le dit.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Planning2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val dir = File(System.getProperty("captures.dir") ?: System.getenv("PLANNING_CAPTURES_DIR")
        ?: "/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/ui-captures/planning2027")
    private val writes = mutableListOf<PlanningIntent>()
    private val demo = Planning2027Demo
    private val scene = PlanningAgenda.scene(demo.input)

    private fun themed(scale: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface(Modifier.fillMaxSize()) { content() }
            }
        }
    }

    private fun host(scale: Float = 1f) = themed(scale) { Planning2027Prototype(demo.input, demo.ids(), onWrite = { writes += it }) }

    private fun capture(name: String) {
        compose.waitForIdle()
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    private fun assertNothingCut() {
        compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layouts = mutableListOf<TextLayoutResult>()
            n.config.getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }?.action?.invoke(layouts)
            layouts.forEach { l ->
                assertFalse("« ${l.layoutInput.text} » coupé", l.didOverflowHeight)
                (0 until l.lineCount).forEach { i -> assertFalse("« ${l.layoutInput.text} » : ellipse", l.isLineEllipsized(i)) }
            }
        }
    }

    /** Une feuille posée sur l'agenda, dans une seule fenêtre (la vraie feuille est une fenêtre à part : la capture la refait). */
    @Composable
    private fun SheetOver(sheet: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            Page(scene.titleFr, scene.subtitleFr) { Planning2027(scene, {}, {}, {}, {}, prototypeFr = PLANNING_PROTOTYPE_FR) }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .32f)))
            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 840.dp),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(32.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .4f), RoundedCornerShape(2.dp)))
                    Spacer(Modifier.height(20.dp))
                    sheet()
                }
            }
        }
    }

    @Test fun theAgendaShowsTheThreeNaturesAndWhyThisSlot() {
        host()
        compose.onNodeWithText(PLANNING_PROTOTYPE_FR).assertExists()
        compose.onNodeWithTag("planning-add").assertTextEquals("Ajouter un cours ou une activité").assertHeightIsAtLeast(48.dp)
        listOf("Hier", "Aujourd'hui", "Demain").forEach { compose.onNodeWithText(it).assertExists() }
        // Fait (journal), Prévu (cours), Proposé (Coach) : trois mots, jamais confondus.
        text("planning-nature-${demo.ranYesterday}").assertTextEquals("Fait · 52 min")
        text("planning-title-${demo.ranYesterday}").assertTextEquals("Course à pied")
        text("planning-nature-${demo.judoToday}").assertTextEquals("Prévu")
        text("planning-title-${demo.judoToday}").assertTextEquals("Judo")
        compose.onAllNodesWithText("18:30\u00A0–\u00A020:00", useUnmergedTree = true).onFirst().assertExists()
        text("planning-nature-${demo.footing}").assertTextEquals("Proposée par le Coach · Course · 45 min")
        capture("agenda")

        // « Pourquoi ce créneau ? » déplie la raison du moteur, ses dates en mots locaux.
        compose.onAllNodesWithTag("planning-reason-${demo.footing}", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("planning-why-${demo.footing}").performScrollTo().assertTextEquals("Pourquoi ce créneau ?").performClick()
        text("planning-reason-${demo.footing}").assertTextEquals(
            "Séance complémentaire pour l'objectif 10 km en 50 min, placée le mer. 21 oct. à 17:00 : créneau libre en dehors de vos engagements.")
        capture("agenda-raison")

        // Le cours annulé jeudi reste visible, barré, avec « Rétablir » ; un jour vide le dit.
        text("planning-nature-${demo.judoCancelled}").assertTextEquals("Annulé ce jour-là")
        compose.onNodeWithTag("planning-restore-${demo.judoCancelled}").assertExists()
        compose.onNodeWithTag("planning-day-2026-10-23").performScrollTo()
        assertTrue(compose.onAllNodesWithText("Rien de prévu").fetchSemanticsNodes().isNotEmpty())

        // La séance non placée : une ligne repliée, puis sa raison.
        compose.onNodeWithTag("planning-unplaced-toggle").performScrollTo().assertTextContains("1 séance non placée · Pourquoi ?", substring = true).performClick()
        compose.onNodeWithTag("planning-unplaced-reason-0").performScrollTo().assertTextEquals(demo.UNSERVED)
        capture("agenda-bas")
        assertTrue("lire n'écrit rien", writes.isEmpty())
    }

    @Test fun cancelThisDayOnlyThenRestoreItThenAddACourse() {
        host()
        // Toucher le Judo de ce soir ouvre sa feuille en deux groupes.
        compose.onNodeWithTag("planning-row-${demo.judoToday}").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planning-course-sheet").assertExists()
        compose.onNodeWithText("CE JOUR-LÀ SEULEMENT").assertExists()
        compose.onNodeWithText("TOUS LES COURS").assertExists()
        compose.onNodeWithTag("planning-action-cancel_day").assertTextEquals("Annuler ce jour-là").performClick()
        compose.waitForIdle()
        assertEquals(PlanningIntent.CancelOn("judo-tue", demo.day(10, 20), "demo-1"), writes.last())
        text("planning-receipt-text").assertTextEquals("Judo annulé mar. 20 oct.")
        compose.onNodeWithTag("planning-receipt-undo").assertTextEquals("Annuler")
        text("planning-nature-${demo.judoToday}").assertTextEquals("Annulé ce jour-là")
        // Rétablir, sur la ligne même.
        compose.onNodeWithTag("planning-restore-${demo.judoToday}").performScrollTo().assertTextEquals("Rétablir").performClick()
        compose.waitForIdle()
        assertEquals(PlanningIntent.RestoreOn("judo-tue", demo.day(10, 20)), writes.last())
        text("planning-receipt-text").assertTextEquals("Judo rétabli mar. 20 oct.")
        text("planning-nature-${demo.judoToday}").assertTextEquals("Prévu")

        // Ajouter : valider vide dit ce qui manque, champ par champ.
        compose.onNodeWithTag("planning-add").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertTextEquals("Ajouter au planning").performClick()
        text("planning-form-name-error").assertTextEquals("Donnez un nom au cours.")
        text("planning-form-error-days").assertTextEquals("Choisissez au moins un jour.")
        text("planning-form-time-error").assertTextEquals("Indiquez l'heure de début.")
        compose.onNodeWithTag("planning-form-name").performScrollTo().performTextInput("Yoga")
        compose.onNodeWithTag("planning-form-sport-other").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-day-3").performScrollTo().assertContentDescriptionEquals("mercredi").performClick()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextInput("07:30")
        compose.onNodeWithTag("planning-form-minutes-60").performScrollTo().assertIsSelected()
        compose.onAllNodesWithTag("planning-form-name-error", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("planning-form-submit").performScrollTo().performClick()
        compose.waitForIdle()
        val add = writes.last() as PlanningIntent.AddEngagement
        val yoga = add.engagements.single()
        assertEquals(listOf("Yoga", "other"), listOf(yoga.label, yoga.sport))
        assertEquals(Engagement2027.Recurrence.RECURRENT, yoga.recurrence)
        assertEquals(3, yoga.dayIso)
        assertEquals(7 * 60 + 30, yoga.startMinute)
        assertEquals(60, yoga.minutes)
        text("planning-receipt-text").assertTextEquals("Ajouté au planning")
        val yogaRow = "course-${yoga.id}-${demo.day(10, 21)}"
        text("planning-title-$yogaRow").assertTextEquals("Yoga")
        text("planning-nature-$yogaRow").assertTextEquals("Prévu")
        compose.onNodeWithTag("planning-row-$yogaRow").performScrollTo()
        capture("agenda-apres-ajout")
        // « Annuler » du reçu retire l'ajout, et le dit.
        compose.onNodeWithTag("planning-receipt-undo").performClick()
        compose.waitForIdle()
        assertEquals(PlanningIntent.Undo(add), writes.last())
        compose.onAllNodesWithTag("planning-row-$yogaRow").assertCountEquals(0)
        text("planning-receipt-text").assertTextEquals("Modification annulée")
        compose.onAllNodesWithTag("planning-receipt-undo").assertCountEquals(0)
    }

    @Test fun aProposedSessionOpensItsSheetAndSaysItFollowsTheCourses() {
        var viewed: String? = null
        themed { Planning2027Prototype(demo.input, demo.ids(), onViewSession = { viewed = it }) }
        compose.onNodeWithTag("planning-row-${demo.footing}").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planning-proposal-sheet").assertExists()
        compose.onNodeWithText("Le Coach la replace si vos cours changent.").assertExists()
        compose.onAllNodesWithTag("planning-proposal-start").assertCountEquals(0) // pas le jour même
        compose.onNodeWithTag("planning-proposal-view").assertTextEquals("Voir la séance").performClick()
        compose.waitForIdle()
        assertEquals("demo-footing", viewed)
    }

    @Test fun captureTheCourseSheetAndItsStopConfirmation() {
        val judo = scene.days.flatMap { it.rows }.single { it.key == demo.judoToday } as PlannedRow
        val actions = mutableListOf<CourseAction>()
        themed { SheetOver { CourseSheet2027(PlanningAgenda.courseSheet(judo, demo.input), { actions += it }) } }
        listOf("Annuler ce jour-là", "Déplacer ce jour-là", "Modifier", "Suspendre", "Arrêter ce cours").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("mar. 20 oct. · 18:30\u00A0–\u00A020:00").assertExists()
        listOf("cancel_day", "move_day", "edit", "suspend", "end").forEach { compose.onNodeWithTag("planning-action-$it").assertHeightIsAtLeast(48.dp) }
        capture("feuille-cours")
        compose.onNodeWithTag("planning-action-end").performScrollTo().performClick()
        compose.onNodeWithText("Les séances passées restent dans votre journal.").assertExists()
        assertTrue("arrêter se confirme avant", actions.isEmpty())
        capture("feuille-cours-arreter")
        compose.onNodeWithTag("planning-end-confirm").performScrollTo().performClick()
        assertEquals(listOf(CourseAction.END), actions)
    }

    @Test fun captureTheAddSheetEmptyWithItsErrorsThenFilled() {
        var draft by mutableStateOf(EngagementDraft())
        var checked by mutableStateOf(true)
        themed {
            SheetOver {
                EngagementForm2027(PlanningForm.TITLE_ADD, draft, { draft = it }, if (checked) PlanningForm.check(draft, demo.today) else null,
                    "Ajouter au planning", {}, {})
            }
        }
        text("planning-form-name-error").assertTextEquals("Donnez un nom au cours.")
        capture("feuille-ajout-erreurs")
        draft = EngagementDraft(name = "Judo", sport = "martial_arts", days = setOf(2, 4), timeText = "18:30", minutes = 90)
        compose.waitForIdle()
        compose.onAllNodesWithTag("planning-form-name-error", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("planning-form-day-2").assertIsSelected()
        compose.onNodeWithTag("planning-form-day-4").assertIsSelected()
        compose.onNodeWithTag("planning-form-minutes-90").assertIsSelected()
        capture("feuille-ajout")
    }

    @Test fun captureThisWeekInTrainingAndTheTodayLine() {
        val week = PlanningAgenda.week(scene)
        val line = PlanningAgenda.todayLine(demo.input)!!
        var opened = 0
        themed {
            Page("Entraînement") {
                PlanningTodayLine2027(line, {})
                PlanningWeek2027(week, { opened++ }, {})
            }
        }
        compose.onNodeWithTag("planning-today-line").assertTextEquals("Ce soir : Judo · 18:30\u00A0–\u00A020:00")
        listOf("AUJOURD'HUI", "DEMAIN", "JEU. 22 OCT.").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onAllNodesWithText("Hier").assertCountEquals(0)
        compose.onAllNodesWithText("18:30\u00A0–\u00A020:00 · Judo", useUnmergedTree = true).assertCountEquals(2) // ce soir, et jeudi annulé
        compose.onNodeWithText("17:00\u00A0–\u00A017:45 · Footing facile", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Annulé ce jour-là", useUnmergedTree = true).assertExists()
        capture("cette-semaine")
        compose.onNodeWithTag("planning-week-open").assertTextEquals("Voir le planning").performClick()
        assertEquals(1, opened)
    }

    @Test fun eachProposedSessionSaysWhichGoalItServesAndAGoalLeftOutLeadsToTheReasons() {
        var openedGoal: String? = null
        var chose = 0
        themed { Planning2027Prototype(demo.withGoals, demo.ids(), onWrite = { writes += it }, onOpenGoal = { openedGoal = it }, onChooseGoals = { chose++ }) }
        // Sur la ligne même : pour quel objectif est la séance (objectifs servis du moteur), sans ouvrir la raison.
        text("planning-serves-${demo.footing}").assertTextEquals("Utile à : 10 km en 50 min")
        text("planning-serves-${demo.strength}").assertTextEquals("Utile à : Tractions : 10 répétitions")
        // « Pour vos objectifs » : le programme dans son ordre, puis les objectifs hors programme.
        compose.onNodeWithTag("planning-goals").performScrollTo()
        text("planning-goals-subtitle").assertTextEquals("Tous vos objectifs actifs")
        text("planning-goals-group-0").assertTextEquals("Programme Prépa printemps")
        text("planning-goals-group-1").assertTextEquals("Sans programme")
        text("planning-goal-detail-demo-10k").assertTextEquals("1 séance proposée utile")
        text("planning-goal-detail-demo-endurance").assertTextEquals("Aucune séance proposée utile sur 14 jours")
        compose.onNodeWithTag("planning-goal-demo-endurance").assertHeightIsAtLeast(48.dp)
        capture("agenda-objectifs")

        // L'objectif laissé de côté : sa feuille le dit et mène aux raisons du moteur.
        compose.onNodeWithTag("planning-goal-demo-endurance").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planning-goal-sheet").assertExists()
        text("planning-goal-sheet-none").assertTextEquals("Aucune séance proposée utile sur 14 jours")
        compose.onAllNodesWithText("priorit", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onNodeWithTag("planning-goal-sheet-unplaced").performScrollTo().assertTextEquals("Voir les séances non placées").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("planning-goal-sheet").assertCountEquals(0)
        text("planning-unplaced-reason-0").assertTextEquals(demo.UNSERVED)

        // Comprendre ou changer : la fiche de l'objectif, le choix des objectifs du Coach (écrans existants de l'hôte).
        compose.onNodeWithTag("planning-goal-demo-pull").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planning-goal-sheet-open").performScrollTo().assertTextEquals("Voir l'objectif").performClick()
        compose.waitForIdle()
        assertEquals("demo-pull", openedGoal)
        compose.onNodeWithTag("planning-goals-choose").performScrollTo().assertTextEquals("Choisir les objectifs du Coach").performClick()
        assertEquals(1, chose)

        // L'objectif servi : sa séance, son jour ; touchée, la feuille de la séance dit à quoi elle sert et son programme.
        compose.onNodeWithTag("planning-goal-demo-10k").performScrollTo().performClick()
        compose.waitForIdle()
        text("planning-goal-sheet-program").assertTextEquals("Programme Prépa printemps")
        compose.onAllNodesWithTag("planning-goal-sheet-none", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("17:00\u00A0–\u00A017:45 · Footing facile", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("planning-goal-session-0").performScrollTo().performClick()
        compose.waitForIdle()
        text("planning-proposal-serves").assertTextEquals("Utile à : 10 km en 50 min")
        text("planning-proposal-program").assertTextEquals("Programme Prépa printemps")
        capture("feuille-seance-objectif")
        assertTrue("comprendre n'écrit rien", writes.isEmpty())
    }

    @Test fun captureTheGoalSheetsServedAndLeftOut() {
        val s = PlanningAgenda.scene(demo.withGoals)
        var which by mutableStateOf("demo-10k")
        themed { SheetOver { GoalSheet2027(PlanningGoals.sheet(which, s, demo.withGoals)!!, {}, {}, {}, {}) } }
        compose.onNodeWithText("10 km en 50 min").assertExists()
        capture("feuille-objectif")
        which = "demo-endurance"
        compose.waitForIdle()
        text("planning-goal-sheet-none").assertExists()
        capture("feuille-objectif-sans-seance")
    }

    @Config(qualifiers = "fr-rFR-w360dp-h2000dp")
    @Test fun atLargeTextOnASmallScreenNothingIsCut() {
        var view by mutableIntStateOf(0)
        val judo = scene.days.flatMap { it.rows }.single { it.key == demo.judoToday } as PlannedRow
        themed(2f) {
            when (view) {
                0 -> Planning2027Prototype(demo.input, demo.ids())
                1 -> Page("Entraînement") { PlanningWeek2027(PlanningAgenda.week(scene), {}, {}) }
                2 -> SheetOver { CourseSheet2027(PlanningAgenda.courseSheet(judo, demo.input), {}) }
                4 -> Planning2027Prototype(demo.withGoals, demo.ids())
                5 -> SheetOver { GoalSheet2027(PlanningGoals.sheet("demo-endurance", PlanningAgenda.scene(demo.withGoals), demo.withGoals)!!, {}, {}, {}, {}) }
                6 -> SheetOver { ProposalSheet2027(PlanningAgenda.proposalSheet(PlanningAgenda.scene(demo.withGoals).days.flatMap { it.rows }
                    .single { it.key == demo.footing } as ProposedRow, demo.withGoals), {}, {}) }
                3 -> SheetOver { EngagementForm2027(PlanningForm.TITLE_ADD, EngagementDraft(name = "Judo", sport = "martial_arts", days = setOf(2, 4),
                    timeText = "18:30", minutes = 90), {}, null, "Ajouter au planning", {}, {}) }
                else -> {}
            }
        }
        compose.onNodeWithTag("planning-why-${demo.footing}").performScrollTo().performClick()
        assertNothingCut()
        compose.onNodeWithTag("planning-add").assertHeightIsAtLeast(48.dp)
        capture("agenda-360dp-200")
        listOf(1 to "cette-semaine-360dp-200", 2 to "feuille-cours-360dp-200", 3 to "feuille-ajout-360dp-200",
            4 to "agenda-objectifs-360dp-200", 5 to "feuille-objectif-360dp-200", 6 to "feuille-seance-objectif-360dp-200").forEach { (v, name) ->
            view = v
            compose.waitForIdle()
            if (v == 4) compose.onNodeWithTag("planning-goals").performScrollTo()
            assertNothingCut()
            capture(name)
        }
    }
}
