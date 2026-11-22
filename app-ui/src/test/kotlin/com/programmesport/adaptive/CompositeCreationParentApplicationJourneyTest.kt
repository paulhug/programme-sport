package com.programmesport.adaptive

import androidx.compose.ui.semantics.*
import androidx.compose.ui.test.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.CanonicalProgramContext
import java.time.ZoneOffset
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import org.robolectric.util.ReflectionHelpers

/** Two complete real Main/Room routes. No controller, navigation or adoption shortcut. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CompositeCreationParentApplicationJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val phrase = "Développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; " +
        "100 pompes en 180 s ; améliorer mon grip ; perdre du gras ; améliorer mon cardio."
    private val corrected = phrase.replace("140 kg", "150 kg")
    private val kinds = setOf("goal", "goal_program", "activity", "session", "test", "observation", "benchmark")
    private var retainedModel: AppModel? = null
    private fun model(): AppModel = retainedModel ?: ViewModelProvider(compose.activity)[AppModel::class.java]
        .also { retainedModel = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 30_000, predicate)
    /**
     * ui-test (BOM 2026.09) ne voit plus les racines Compose d'une activité seulement STARTED (« No compose hierarchies »).
     * Pendant la pause on lit donc l'arbre sémantique réel (non fusionné) de toutes les fenêtres, sans rien simuler.
     */
    private fun pausedShows(tag: String? = null, text: String? = null): Boolean {
        var found = false
        fun visit(node: SemanticsNode) {
            val config = node.config
            if (tag != null && config.getOrElseNullable(SemanticsProperties.TestTag) { null } == tag) found = true
            if (text != null && config.getOrElseNullable(SemanticsProperties.Text) { null }?.any { it.text == text } == true) found = true
            node.children.forEach(::visit)
        }
        fun walk(view: android.view.View) {
            if (view is androidx.compose.ui.platform.ViewRootForTest) visit(view.semanticsOwner.unmergedRootSemanticsNode)
            if (view is android.view.ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i))
        }
        compose.runOnUiThread {
            val global = ReflectionHelpers.callStaticMethod<Any>(Class.forName("android.view.WindowManagerGlobal"), "getInstance")
            ReflectionHelpers.callInstanceMethod<Array<String>>(global, "getViewRootNames").forEach { name ->
                walk(ReflectionHelpers.callInstanceMethod<android.view.View>(global, "getRootView",
                    ReflectionHelpers.ClassParameter.from(String::class.java, name)))
            }
        }
        return found
    }
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag); runCatching { node.performScrollTo() }; node.performClick()
    }
    private fun click(text: String) = compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun choose(label: String, value: String) {
        tap("choice-$label"); compose.onNodeWithText(value).performClick()
    }
    private fun captured(tag: String) = compose.onNodeWithTag(tag).performScrollTo().captureApplicationClick()
    private fun capturedText(text: String) = compose.onNodeWithText(text).performScrollTo().captureApplicationClick()
    private fun assertSix(goal: Goal) {
        assertEquals(corrected, goal.name)
        val sheet = CanonicalProgramContext.resolve(goal, model().state.value.goalPrograms, System.currentTimeMillis(),
            ZoneOffset.UTC, model().pack.exercises).sheet
        assertEquals(6, sheet.goals.size)
        assertEquals(60.0, sheet.goals.single { it.exercise == "bench" }.start!!, 0.0)
        assertEquals(listOf(150.0), sheet.goals.single { it.exercise == "bench" }.targets)
        assertEquals(6.0, sheet.goals.single { it.exercise == "pullup" }.start!!, 0.0)
        assertEquals(listOf(25.0), sheet.goals.single { it.exercise == "pullup" }.targets)
        assertEquals(180, sheet.goals.single { it.exercise == "pushup" }.windowSeconds)
        assertTrue(sheet.goals.filter { it.kind in setOf(ProgramSheet.Kind.GRIP, ProgramSheet.Kind.CARDIO, ProgramSheet.Kind.BODY_WEIGHT) }
            .all { it.start == null && it.targets.isEmpty() })
        assertNull(goal.target); assertEquals("", goal.unit)
    }
    private data class Created(val goal: Goal, val parent: GoalProgram, val oldAdoptionConfirm: () -> Unit)
    private fun createAndGroup(later: Boolean, pauseParentCommit: Boolean): Created {
        var vm = model()
        ready("real first opening") { vm.state.value.loaded && has("creation-welcome") }
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"), localAssistantEnabled = false)))
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
        }
        tap("creation-welcome-next")
        if (later) {
            tap("creation-welcome-later")
            ready("Later actually reaches Day") { has("today-2027") && !has("creation-welcome") }
            tap("nav-training"); tap("training-home-create")
        } else tap("creation-welcome-next")
        ready("single free creator ready") { has("ambition-phrase") && vm.ambitionAtelier.creationInputReady.value }
        field("Ton ambition", phrase)
        tap("ambition-confirm-understanding")
        ready("first proposal") { !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.path.canRequestAdoption }
        tap("ambition-prepare-adoption")
        ready("first review, zero goals") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        val obsolete = captured("action-confirm")
        click("Modifier mon ambition")
        field("Ton ambition", corrected)
        compose.runOnIdle { obsolete(); obsolete() }
        assertTrue(vm.state.value.goals.isEmpty()); assertTrue(vm.state.value.goalPrograms.isEmpty())
        compose.activityRule.scenario.recreate(); vm = model()
        ready("same rectified private phrase") { has("ambition-phrase") && vm.ambitionAtelier.presentation.value.phrase == corrected }
        compose.onNodeWithTag("ambition-phrase").assertTextContains(corrected)
        tap("ambition-confirm-understanding")
        ready("rectified proposal") { !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.path.canRequestAdoption }
        assertTrue(vm.ambitionAtelier.clarifications.value.questions.size <= 3)
        compose.onNodeWithTag("creation-program-axis-count").performScrollTo().assertTextEquals("6 axes · un seul programme proposé")
        tap("ambition-prepare-adoption")
        ready("new explicit review") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        val confirm = captured("action-confirm")
        compose.runOnIdle { confirm(); confirm() }
        ready("one actual adoption") { vm.state.value.goals.size == 1 && has("ambition-detail") }
        val adopted = vm.state.value.goals.single()
        assertSix(adopted); assertNotNull(adopted.heldPath)
        assertTrue(vm.state.value.goalPrograms.isEmpty())
        assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.sessions.isEmpty()); assertTrue(vm.state.value.tests.isEmpty())
        val adoptedHead = compose.repositoryFixture { vm.repo.currentKinds(setOf("goal")) }.single()
        ready("adoption receipt completed") { vm.message.value == null }
        compose.openProductDestination("settings"); click("Programmes d'objectifs"); click("Créer un programme")
        field("Titre du programme", "Un seul parent pour les six axes")
        choose("Priorité commune", "HAUTE")
        field("Échéance commune facultative", "18/07/2030")
        click("Rattacher · $corrected")
        click("Sélectionner tous les objectifs")
        click("Valeurs communes pour 1 objectif(s)")
        compose.activityRule.scenario.recreate(); vm = model()
        ready("same parent draft") { has("program-composer-v2") }
        compose.onNodeWithText("Titre du programme").performScrollTo().assertTextContains("Un seul parent pour les six axes")
        assertEquals(listOf(adopted), vm.state.value.goals); assertTrue(vm.state.value.goalPrograms.isEmpty())
        val mutex = ReflectionHelpers.getField<Mutex>(vm.repo, "mutex"); val owner = Any(); var held = false
        try {
            compose.repositoryFixture { mutex.lock(owner); held = true }
            val save = capturedText("Créer le programme et ses objectifs")
            compose.runOnIdle { save(); save() }
            ready("actual group write queued") { vm.busy.value }
            compose.activityRule.scenario.recreate(); vm = model()
            if (pauseParentCommit) compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
            mutex.unlock(owner); held = false
            ready("one canonical parent") { !vm.busy.value && vm.state.value.goalPrograms.size == 1 }
            if (pauseParentCommit) {
                assertTrue("reçu d’enregistrement visible pendant la pause", pausedShows(text = "Enregistrement du programme et de ses objectifs…"))
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            }
            ready("current parent resumed") { !has("program-composer-v2") && has("program-goal-edit-${adopted.id}") }
            val parent = vm.state.value.goalPrograms.single()
            val child = vm.state.value.goals.single()
            assertEquals(listOf(adopted.id), parent.goalOrder)
            assertEquals(adopted.copy(programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true,
                modified = child.modified), child)
            assertEquals(adopted.heldPath, child.heldPath); assertEquals(adopted.ambitionConfiguration, child.ambitionConfiguration)
            val attachedHead = compose.repositoryFixture { vm.repo.currentKinds(setOf("goal")) }.single()
            assertEquals(adoptedHead.source, attachedHead.source); assertEquals(adoptedHead.sourceId, attachedHead.sourceId)
            compose.runOnIdle { save(); confirm() }
            assertEquals(1, vm.state.value.goals.size); assertEquals(1, vm.state.value.goalPrograms.size)
            return Created(child, parent, confirm)
        } finally { if (held) mutex.unlock(owner) }
    }
    private fun weekProposalAndReturn() {
        val vm = model()
        tap("nav-today")
        ready("six current references on Day") { has("today-program") }
        val inProgramme = hasAnyAncestor(hasTestTag("today-program"))
        compose.onAllNodes(hasText("• ", substring = true) and inProgramme, useUnmergedTree = true).assertCountEquals(6)
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        tap("open-week-review")
        // Les sections sont des boutons verticaux avec une action de clic ordinaire (WeekReview2027) : on atteint
        // « Proposition », on l'active, puis on exige qu'elle soit réellement ouverte.
        ready("week-review-section-2") { has("week-review-section-2") }
        // The review keeps composing its later sections after the row first appears: the row can move between a
        // successful scroll and the click. Scroll, require it displayed and activate it in one step, retried until done.
        ready("week-review-section-2 displayed and activated") {
            runCatching { compose.onNodeWithTag("week-review-section-2").performScrollTo().assertIsDisplayed()
                .performSemanticsAction(SemanticsActions.OnClick) }.isSuccess
        }
        ready("proposal section open") { compose.onAllNodesWithText("Proposition · ouvert").fetchSemanticsNodes().isNotEmpty() }
        click("Examiner le planning et les disponibilités")
        ready("actual week planning") { has("sport-planning-live") }
        val proposal = SemanticsMatcher("actual proposal card") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("planning-row-proposal-") == true
        }
        if (compose.onAllNodes(proposal).fetchSemanticsNodes().isEmpty()) {
            tap("planning-next-week")
            ready("actual next-week proposal") { compose.onAllNodes(proposal).fetchSemanticsNodes().isNotEmpty() }
        }
        compose.onAllNodes(proposal).onFirst().performScrollTo().performClick()
        compose.expandPlanningSheet(compose)
        tap("planning-proposal-view")
        ready("current inline preview") { has("training-preview") }
        compose.onNodeWithTag("week-review-current").assertDoesNotExist() // A dialog must not cover the preview.
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        tap("training-preview-close")
        ready("actual return to the source week") { has("week-review-current") }
        compose.onAllNodesWithText("Fermer").onLast().performClick()
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }
    private fun openChild(created: Created) {
        ready("prior receipt cleared") { model().message.value == null }
        compose.openProductDestination("settings"); click("Programmes d'objectifs")
        if (!has("program-goal-edit-${created.goal.id}")) tap("goal-program-${created.parent.id}")
        tap("program-goal-edit-${created.goal.id}")
        compose.onNodeWithText("Unité").assertDoesNotExist()
        compose.onNodeWithTag("goal-priority-provenance").assertTextEquals("Priorité affichée : 1.5 · héritée du programme")
    }
    @Test fun laterRectificationOneAdoptionOneParentThenDayWeekPreviewAndOneOwnChildEditKeepAllSixAxes() {
        val created = createAndGroup(later = true, pauseParentCommit = true)
        weekProposalAndReturn()
        openChild(created)
        choose("Priorité", "FAIBLE"); field("Échéance facultative", "21/07/2031")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("goal-priority-provenance").assertTextEquals("Priorité affichée : 0.5 · choix propre explicite")
        compose.onNodeWithText("Échéance facultative").performScrollTo().assertTextContains("21/07/2031")
        val before = compose.repositoryFixture { model().repo.currentKinds(kinds) }
        val save = capturedText("Enregistrer les réglages de l’ambition")
        compose.runOnIdle { save(); save() }
        ready("one child edit and exact parent returned") { !model().busy.value && !has("goal-inherited-metadata") &&
            model().state.value.goals.single().inheritProgramPriority == false }
        val saved = model().state.value.goals.single()
        val deadline = GoalDates.parse("21/07/2031", ZoneOffset.UTC)
        assertEquals(created.goal.copy(priority = 0.5, deadline = deadline, inheritProgramPriority = false,
            inheritProgramDeadline = false, modified = saved.modified), saved)
        assertSix(saved)
        assertEquals(listOf(created.parent), model().state.value.goalPrograms)
        assertEquals(before.filter { it.kind != "goal" }, compose.repositoryFixture { model().repo.currentKinds(kinds) }.filter { it.kind != "goal" })
        assertEquals(1, compose.repositoryFixture { model().repo.backup().entries.count { it.kind == "goal" && it.supersedes == null } })
        compose.onNodeWithText("Retour aux programmes").assertExists()
    }
    @Test fun firstOpeningAndConcurrentParentDuringChildDraftRequireReloadBeforeOnePausedRotatedReceiptCanReturn() {
        val created = createAndGroup(later = false, pauseParentCommit = false)
        weekProposalAndReturn()
        openChild(created)
        choose("Priorité", "FAIBLE"); field("Échéance facultative", "21/07/2031")
        val old = capturedText("Enregistrer les réglages de l’ambition")
        val parent = created.parent.copy(title = "Même parent actualisé", defaultDeadline = GoalDates.parse("22/07/2032", ZoneOffset.UTC), modified = System.currentTimeMillis())
        compose.repositoryFixture { model().repo.editGoalProgram(created.parent, parent, listOf(created.goal), emptyList()) }
        ready("parent changed without rebasing draft") { has("goal-source-changed") }
        tap("goal-keep-draft")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Échéance facultative").performScrollTo().assertTextContains("21/07/2031")
        val before = compose.repositoryFixture { model().repo.currentKinds(kinds) }
        compose.runOnIdle { old() }
        assertEquals(before, compose.repositoryFixture { model().repo.currentKinds(kinds) })
        val freshStale = capturedText("Enregistrer les réglages de l’ambition"); compose.runOnIdle { freshStale() }
        compose.onNodeWithTag("goal-source-changed").assertExists()
        assertEquals(before, compose.repositoryFixture { model().repo.currentKinds(kinds) })
        tap("goal-reload-source")
        compose.onNodeWithText("Échéance facultative").performScrollTo().assertTextContains("22/07/2032")
        choose("Priorité", "FAIBLE"); field("Échéance facultative", "23/07/2033")
        val vm = model(); val mutex = ReflectionHelpers.getField<Mutex>(vm.repo, "mutex"); val owner = Any(); var held = false
        try {
            compose.repositoryFixture { mutex.lock(owner); held = true }
            val save = capturedText("Enregistrer les réglages de l’ambition")
            compose.runOnIdle { save(); save() }
            ready("actual child edit queued") { model().busy.value && has("goal-editor-submitting") }
            compose.activityRule.scenario.recreate()
            compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
            mutex.unlock(owner); held = false
            ready("child committed while paused") { !model().busy.value && model().state.value.goals.single().inheritProgramPriority == false }
            assertTrue("éditeur en cours d’enregistrement visible pendant la pause", pausedShows(tag = "goal-editor-submitting"))
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            ready("current resumed editor acknowledged exactly once") { !has("goal-editor-submitting") && !has("goal-inherited-metadata") && has("program-goal-edit-${created.goal.id}") }
            val saved = model().state.value.goals.single()
            assertEquals(created.goal.copy(priority = 0.5, deadline = GoalDates.parse("23/07/2033", ZoneOffset.UTC),
                inheritProgramPriority = false, inheritProgramDeadline = false, modified = saved.modified), saved)
            assertSix(saved)
            val after = compose.repositoryFixture { model().repo.currentKinds(kinds) }
            compose.runOnIdle { old(); save(); created.oldAdoptionConfirm() }
            assertEquals(after, compose.repositoryFixture { model().repo.currentKinds(kinds) })
            assertEquals(listOf(parent), model().state.value.goalPrograms)
            assertEquals(before.filter { it.kind !in setOf("goal") }, after.filter { it.kind !in setOf("goal") })
            assertEquals(1, model().state.value.goals.size)
            compose.onNodeWithText("Retour aux programmes").assertExists()
        } finally { if (held) mutex.unlock(owner) }
    }
}
