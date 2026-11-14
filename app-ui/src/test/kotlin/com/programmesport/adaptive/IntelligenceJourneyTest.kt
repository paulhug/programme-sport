package com.programmesport.adaptive

import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P1/P2 dans l'application réelle (journal, catalogues et planning réels, aucun modèle de langage installé) :
 * la lentille « Demander » sur un muscle, un évènement du Fil, une série ; le retour depuis le Copilote ; le brief et
 * l'orbe selon la situation (journal vide, longue pause, objectif dépassé avec restriction). Captures avec
 * `INTELLIGENCE_TOUR=1` et `INTELLIGENCE_OUT=<dossier>`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class IntelligenceJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private val out = File(System.getenv("INTELLIGENCE_OUT") ?: "build/screenshots/intelligence")
    private var n = 0
    private fun capture(name: String) {
        if (System.getenv("INTELLIGENCE_TOUR") != "1") return
        compose.waitForIdle(); out.mkdirs()
        // Robolectric ne recopie pas les fenêtres de dialogue (la lentille est une feuille) : on dessine leur vue.
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf { it.isShowing && has("ask-sheet") }?.window?.decorView
        val bitmap = if (dialog != null && dialog.width > 0) Bitmap.createBitmap(dialog.width, dialog.height, Bitmap.Config.ARGB_8888).also {
            it.eraseColor(android.graphics.Color.BLACK); dialog.draw(android.graphics.Canvas(it)) }
            else compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        File(out, "%02d-%s.png".format(++n, name)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun await(tag: String, ms: Long = 30_000) = compose.awaitOrDump(tag, ms) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun action(tag: String, label: String) = compose.runOnIdle {
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().first { SemanticsActions.CustomActions in it.config }.config[SemanticsActions.CustomActions].first { it.label.startsWith(label) }.action()
    }
    private fun click(tag: String) { await(tag); compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle() }

    private val zone = ZoneId.systemDefault()
    private val now = System.currentTimeMillis()
    private val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    private fun at(daysAgo: Long, h: Int) = today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun seed(block: suspend (Repository) -> Unit = {}) {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        compose.repositoryFixture { block(model.repo) }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        compose.onNodeWithTag("nav-today").performClick(); compose.waitForIdle()
    }
    private suspend fun Repository.act(a: Activity) = put("activity", a.id, Codec.json.encodeToString(a))
    private fun run(id: String, daysAgo: Long, h: Int = 7, review: ReviewState = ReviewState.VERIFIED) =
        Activity(id, "run", at(daysAgo, h), zone.id, 2700, 8000.0, sources = listOf(Source(Origin.IMPORTED, "Samsung Health", at = at(daysAgo, h))), reviewState = review)
    /** Un exercice du catalogue qui a une fiche anatomique : il allume le corps. */
    private fun mappedExercise() = vm().pack.exercises.first { TodayAnatomy.shared.catalog[it.id] != null }

    private suspend fun Repository.guided(id: String, daysAgo: Long, ex: Exercise, kg: Double) {
        val start = at(daysAgo, 18)
        val sets = (1..3).map { SetResult("$id-s$it", "st-${ex.id}", ex.id, Block.MAIN, it, start + it * 300_000L, Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 8) }
        val plan = Plan("plan-$id", "Force bas du corps", "strength", listOf(Step("st-${ex.id}", ex.id, Block.MAIN, 3, 8, rest = 120, instruction = "", purpose = "")))
        put("session", id, Codec.json.encodeToString(Session(id, plan, start, null, actual = sets, finished = start + 3_000_000L)))
        act(Activity(id, "strength", start, zone.id, 3000, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = start)), sets = sets))
    }

    private fun lens(prefix: String) {
        val ex = mappedExercise()
        seed { repo ->
            for (w in 1..120L) repo.act(run("run-$w", w * 7))
            repo.guided("g-old", 8, ex, 50.0); repo.guided("g-new", 1, ex, 55.0)
        }
        await("brief")
        compose.onNodeWithTag("brief").performScrollTo(); capture("$prefix-brief")
        compose.awaitOrDump("un fait d'hier dans le brief de la révision courante") {
            compose.onAllNodes(hasTestTag("brief-item-happened-g-new") or hasTestTag("brief-item-happened-run-1"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        // Le « Pourquoi » ouvre les faits et leurs sources.
        val first = compose.onAllNodes(hasTestTagStartingWith("brief-why-toggle-"), useUnmergedTree = true).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]
        click(first); await(first.replace("brief-why-toggle-", "brief-why-")); capture("$prefix-brief-pourquoi")
        // Le corps → un muscle → la lentille, sans quitter Jour.
        compose.onNodeWithTag("living-body").performScrollTo().performClick(); await("living-body-sheet")
        val muscle = compose.onAllNodes(hasTestTagStartingWith("living-body-muscle-"), useUnmergedTree = true).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]
        action(muscle, "Demander à propos de")
        await("ask-sheet"); await("ask-title")
        compose.onNodeWithTag("ask-intent-muscle-why").assertExists()
        assertTrue(has("live-card-comparison") || has("live-card-figures"))
        capture("$prefix-lentille-muscle")
        click("ask-intent-muscle-exercises"); capture("$prefix-lentille-muscle-exercices")
        val title = compose.onNodeWithTag("ask-title", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        // Confier au Copilote : l'objet reste joint, le retour ramène à la lentille de l'objet.
        click("ask-copilot-muscle-exercises")
        await("assistant-origin")
        // L'objet reste visible dans le bandeau, la question arrive préremplie et nomme l'objet.
        assertTrue(compose.onAllNodes(hasAnyAncestor(hasTestTag("assistant-origin")) and hasText(title), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("assistant-input").assertTextContains("« $title »", substring = true)
        compose.onNodeWithTag("assistant-selected-context").assertTextContains(title,substring=true)
        click("assistant-send"); await("assistant-reply")
        compose.onNodeWithTag("assistant-reply").assertTextContains(title,substring=true)
        capture("$prefix-copilote-origine")
        click("assistant-origin-back")
        // La feuille peut paraître avant son titre (machine chargée) : on attend le titre lui-même, avec le bon texte.
        await("ask-sheet")
        compose.awaitOrDump("le titre de la lentille revient : $title", 30_000) {
            compose.onAllNodesWithTag("ask-title", useUnmergedTree = true).fetchSemanticsNodes()
                .any { n -> n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().any { it.text == title } }
        }
        compose.onNodeWithTag("ask-title", useUnmergedTree = true).assertTextEquals(title)
    }

    @Test fun aMuscleIsQuestionedInPlaceAndTheCopilotReturnsToIt() = lens("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun darkLens() = lens("sombre")
    @Test @Config(fontScale = 2f) fun largeLens() = lens("grand")

    @Test fun liveSessionExerciseGuideAndReturnKeepTheSameSessionAndSets() {
        seed()
        val plan=Plan("guide-plan","Force synthétique","strength",listOf(Step("squat-step","back_squat",Block.MAIN,3,8,rest=120,instruction="",purpose="")))
        val model=vm()
        // The journey starts from an existing canonical session. AppModel.start correctly refuses
        // an arbitrary fixture plan which was never offered by the Coach.
        val clock=model.benchmarkClock()
        val live=SessionReducer.start("guide-session",plan,clock.wall,clock)
        compose.repositoryFixture {model.repo.put("session",live.id,Codec.json.encodeToString(live))}
        compose.awaitOrDump("séance chargée") {model.state.value.live?.id==live.id}
        // LivePresence may reopen or leave the explicit resume entry according to the clock.
        // Exercise the real visible entry, without assuming either launch policy.
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("séance ou reprise visible") {has("training-live") || has("today-open-session")}
        if(has("training-live")) compose.onNodeWithTag("training-minimize").performClick()
        await("today-open-session")
        // Today embeds a horizontal pager: scroll its vertical ancestor explicitly.
        // performScrollTo targets the pager and can leave this button below the dock.
        val resume=compose.onNodeWithTag("today-open-session")
        val page=compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        repeat(12) {
            if (!resume.isDisplayed()) {
                val height=page.fetchSemanticsNode().boundsInRoot.height
                page.performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f,height/2f) }
                compose.waitForIdle()
            }
        }
        resume.assertIsDisplayed().assertIsEnabled().performClick();await("training-live")
        val before=compose.repositoryFixture {Snapshot(model.repo.current(),true).live!!}
        compose.onNodeWithTag("training-exercise").performClick();await("exercise-explorer")
        compose.onNodeWithTag("exercise-explorer-next").performScrollTo().performClick()
        capture("clair-seance-guide")
        compose.onNodeWithText("← Retour à la séance").performScrollTo().assertIsDisplayed().performClick();await("training-live")
        val after=compose.repositoryFixture {Snapshot(model.repo.current(),true).live!!}
        assertEquals(before.id,after.id);assertEquals(before.actual,after.actual);assertEquals(before.plan,after.plan)
    }
    @Test fun aTimelineEventIsLongPressedAndTheGraphIsTraversed() {
        seed { repo -> for (w in 1..10L) repo.act(run("run-$w", w * 7)) }
        compose.onNodeWithTag("space-tab-thread").performClick(); await("timeline-river")
        compose.runOnIdle { compose.onNodeWithTag("timeline-river").fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "Période précédente" }.action() }
        await("timeline-event-act-run-1")
        // Le vrai geste : un appui long ouvre la lentille ; il n'ouvre pas la fiche en plus.
        compose.onNodeWithTag("timeline-event-act-run-1").performScrollTo().performTouchInput { longClick() }
        await("ask-sheet"); compose.onNodeWithTag("ask-title", useUnmergedTree = true).assertTextEquals("Course")
        assertFalse("l'appui long n'ouvre pas la fiche", has("activity-record-details"))
        compose.onNodeWithTag("ask-intent-activity-compare").assertExists()
        capture("clair-lentille-activite")
        // Les objets liés s'ouvrent dans la même lentille, avec un retour.
        val neighbour = compose.onAllNodes(hasTestTagStartingWith("ask-neighbour-"), useUnmergedTree = true).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]
        click(neighbour); await("ask-back"); click("ask-back")
        compose.onNodeWithTag("ask-title", useUnmergedTree = true).assertTextEquals("Course")
        // La période elle-même se questionne.
        compose.onNodeWithTag("ask-sheet").performTouchInput { swipeDown() }; compose.waitForIdle()
        if (has("ask-sheet")) compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        click("timeline-lens-ask"); await("ask-intent-period-summary"); capture("clair-lentille-periode")
    }

    @Test fun anEmptyJournalKeepsTheBriefQuietAndTheOrbCalmWithoutAnyModel() {
        seed()
        await("brief")
        compose.onNodeWithTag("brief-lead").assertTextContains("Ton journal est vide", substring = true)
        compose.onNodeWithTag("dock-orb").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Rien n'attend"))
        capture("clair-brief-vide")
        // Sans modèle installé, le Fil et la lentille de période répondent quand même (moteur seul).
        compose.onNodeWithTag("space-tab-thread").performClick(); await("timeline-futures")
        compose.onNodeWithTag("timeline-futures").performScrollTo()
        // Le simulateur « Et si » est relie (P6) : la section des avenirs porte le panneau de simulation,
        // qui n'calcule aucun avenir automatiquement. Le texte « pas encore relie » a disparu.
        compose.onNodeWithTag("simulation-panel").assertExists()
        compose.onNodeWithTag("simulation-idle").assertExists()
        capture("clair-fil-avenirs")
        click("timeline-lens-ask"); await("ask-intent-period-summary")
        compose.onNodeWithText("Aucune activité enregistrée sur cette période.").assertExists()
    }

    @Test fun aLongPauseIsSaidWithoutReproachAndLeadsToTheThread() {
        seed { repo -> repo.act(run("old", 20)) }
        await("brief-item-happened-gap")
        compose.onNodeWithText("Dernière activité il y a 20 jours").assertExists()
        capture("clair-brief-pause")
        click("brief-why-toggle-happened-gap"); click("brief-action-happened-gap")
        await("timeline-river")
    }

    @Test fun aLateGoalWithARestrictionPutsTheDecisionFirstAndTheOrbOpensIt() {
        seed { repo ->
            repo.put("goal", "g", Codec.json.encodeToString(Goal("g", "Semi en 1 h 50", "endurance", "half_time", 6600.0, "s", 1.0, at(5, 9), GoalStatus.ACTIVE, now, now)))
            repo.put("pain", "p", Codec.json.encodeToString(Pain("p", "genou", "gauche", 4, at(10, 10), "course", setOf("no_run"), reviewAt = at(1, 9))))
            repo.act(run("r", 2))
        }
        await("brief-item-decision-goal-g")
        await("dock-orb-decision")
        compose.onNodeWithTag("dock-orb").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Une décision t'attend"))
        capture("clair-brief-decision")
        // L'objectif dépassé se questionne : retard, compatibilité avec la douleur, décision préparée.
        action("brief-item-decision-goal-g", "Demander à propos de")
        await("ask-intent-goal-late"); compose.onNodeWithTag("ask-intent-goal-pain").assertExists()
        click("ask-intent-goal-pain"); compose.onNodeWithText("sans course", useUnmergedTree = true).assertExists(); capture("clair-lentille-objectif-restriction")
        compose.activity.onBackPressedDispatcher.onBackPressed(); compose.waitForIdle()
        // Le toucher de l'orbe ouvre la décision (l'objectif), pas une séance.
        if (has("ask-sheet")) compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.onNodeWithTag("dock-orb").performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        assertFalse(has("brief"))
        assertFalse("aucune séance lancée", has("training-live"))
    }

    @Test fun reducedMotionFreezesTheLensAndTheOrbButKeepsEverythingReadable() {
        Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            seed { repo -> repo.act(run("r", 1)) }
            await("brief-item-happened-r")
            action("brief-item-happened-r", "Demander à propos de")
            await("ask-intent-activity-compare"); compose.onNodeWithTag("ask-known").assertExists()
        } finally { Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    }
}

private fun hasTestTagStartingWith(prefix: String) = SemanticsMatcher("TestTag commence par $prefix") {
    it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(prefix) == true
}
