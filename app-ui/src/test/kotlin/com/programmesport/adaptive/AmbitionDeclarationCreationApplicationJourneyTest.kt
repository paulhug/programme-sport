package com.programmesport.adaptive

import android.app.KeyguardManager
import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import com.programmesport.experience.actions.ActionPhase
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import org.robolectric.shadows.ShadowBiometricPrompt

/** Real product source creation, never a seeded Goal masquerading as a declaration. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionDeclarationCreationApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun creationKeepsThePhraseAndProposedPathAheadOfOptionalEvidenceAndSources() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("product ready", 20_000) {
            vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").assertExists()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement("Courir un marathon en 3 h 15")
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("proposed path composed", 20_000) { !vm.ambitionAtelier.busy.value }
        compose.onNodeWithTag("ambition-demand-source").assertDoesNotExist()
        compose.onNodeWithTag("ambition-path-summary").performScrollTo().assertIsDisplayed()
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-declarations-toggle").performScrollTo().assertIsDisplayed()
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-demands").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-demand-source").performScrollTo().assertIsDisplayed()
        assertTrue(vm.state.value.goals.isEmpty())
        assertNull(vm.ambitionAtelier.action.value)
    }

    @Test fun theFirstDeclarationIsCreatedEditedDeletedUndoneThenExplicitlyChosenAndAdoptedWithoutAProfileGoal() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val kind = AmbitionDeclarationDrafts.SOURCE_KIND
        val sports = setOf("test", "activity", "session", "observation", "benchmark")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, coachMaxMinutes = 180,
                timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
        }
        compose.runOnIdle { Shadows.shadowOf(compose.activity.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true) }
        val before = compose.repositoryFixture { vm.repo.ambitionFacts(vm.pack) }
        val beforeCoach = Coach.build(vm.pack, before.journal.input, before.journal.tests, now, zone = ZoneOffset.UTC)
        val sportBefore = compose.repositoryFixture { vm.repo.currentKinds(sports) }
        compose.awaitOrDump("product ready", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-declarations-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-label").performScrollTo().performTextReplacement("SYNTHETIC · mon vélo puis course")
        compose.onNodeWithTag("ambition-declaration-kind-personal_multisport_brick").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-sequence-bike→run").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-prepare").performScrollTo().performClick()
        compose.awaitOrDump("source P4 prepared, no source written", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf(kind, "goal")) }.isEmpty())
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("source draft restored without its P4 review", 20_000) {
            vm.ambitionDeclarations.action.value == null && compose.onAllNodesWithTag("ambition-declaration-prepare").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf(kind, "goal")) }.isEmpty())
        compose.assertTagShowsText("ambition-declaration-label", "SYNTHETIC · mon vélo puis course")
        compose.runOnIdle { Shadows.shadowOf(compose.activity.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true) }
        compose.onNodeWithTag("ambition-declaration-prepare").performScrollTo().performClick()
        compose.awaitOrDump("fresh source P4 after recreation", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.PREPARED }
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("first actual source", 20_000) { vm.ambitionDeclarations.records.value.size == 1 && vm.ambitionDeclarations.action.value?.phase == ActionPhase.DONE }
        val initial = compose.repositoryFixture { vm.repo.currentKinds(setOf(kind)).single() }
        val original = Codec.json.decodeFromString<AmbitionConfiguration>(initial.payload)
        assertNull(vm.ambitionAtelier.configuration.value)
        val afterSource = compose.repositoryFixture { vm.repo.ambitionFacts(vm.pack) }
        assertEquals(before.journal.input, afterSource.journal.input)
        val actualCoach = Coach.build(vm.pack, afterSource.journal.input, afterSource.journal.tests, now, zone = ZoneOffset.UTC)
        assertEquals(beforeCoach.periodization, actualCoach.periodization)
        assertEquals(beforeCoach.candidates, actualCoach.candidates)
        assertTrue(vm.state.value.goals.isEmpty())

        compose.onNodeWithTag("ambition-declaration-edit-${initial.entity}").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-label").performScrollTo().performTextReplacement("SYNTHETIC · modification volontaire")
        compose.onNodeWithTag("ambition-declaration-sequence-run→bike").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-prepare").performScrollTo().performClick()
        compose.awaitOrDump("edit P4 prepared", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.PREPARED }
        assertEquals(initial.id, compose.repositoryFixture { vm.repo.currentKinds(setOf(kind)).single().id })
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("edit written with canonical undo", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.DONE && vm.journalUndoSecondsLeft.value > 0 }
        compose.onNodeWithTag("action-undo").performScrollTo().performClick()
        compose.awaitOrDump("source edit undone", 20_000) {
            vm.ambitionDeclarations.records.value.singleOrNull()?.configuration == original && vm.journalUndo.value == null
        }

        compose.onNodeWithTag("ambition-declaration-delete-${initial.entity}").performScrollTo().performClick()
        compose.awaitOrDump("delete P4 prepared", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.PREPARED }
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("system authentication requested without deletion", 20_000) { ShadowBiometricPrompt.getCurrentPrompt() != null }
        assertEquals(1, compose.repositoryFixture { vm.repo.currentKinds(setOf(kind)).size })
        compose.runOnIdle { ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully() }
        compose.awaitOrDump("delete only after system proof", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.DONE && vm.ambitionDeclarations.records.value.isEmpty() }
        compose.onNodeWithTag("action-undo").performScrollTo().performClick()
        compose.awaitOrDump("deleted source restored by canonical undo", 20_000) { vm.ambitionDeclarations.records.value.singleOrNull()?.configuration == original }
        val restored = compose.repositoryFixture { vm.repo.currentKinds(setOf(kind)).single() }
        assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf("goal")) }.isEmpty())

        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-declarations-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(DeclarationReferenceFixtures.PHRASE)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("new canonical source offered without a default", 20_000) { !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.clarifications.value.questions.any { it.declarations.isNotEmpty() } }
        val question = vm.ambitionAtelier.clarifications.value.questions.single { it.declarations.isNotEmpty() }
        val option = question.declarations.single()
        assertNull(question.selected)
        assertEquals(restored.id, option.reference.revision)
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-known").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-option-${question.requirementId}-${restored.entity}-${option.reference.sourceRequirementId}").performScrollTo().performClick()
        compose.awaitOrDump("exact new source chosen", 20_000) { !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.singleOrNull()?.declarationRef == option.reference }
        val chosen = vm.ambitionAtelier.configuration.value
        assertTrue(chosen!!.choices.single().conditions.isEmpty())
        assertNull(chosen.choices.single().protocolId)
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("adoption P4 distinct from source creation", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("one actual ambition, no profile Goal", 20_000) { vm.state.value.goals.size == 1 && vm.ambitionPage.value?.goalId == vm.state.value.goals.single().id }
        val goal = vm.state.value.goals.single()
        assertNotEquals(restored.entity, goal.id)
        assertEquals(chosen, goal.ambitionConfiguration)
        val body = compose.repositoryFixture { BodyAmbitionBinding.read(vm.repo, vm.pack, com.programmesport.anatomy.AnatomyV2.default.taxonomy) }
        val bodyGoal = body.goals.single()
        assertEquals(goal.id, bodyGoal.id)
        assertNull(bodyGoal.unavailableFr)
        val declaredDemand = bodyGoal.demands.single { it.selection.capacityId == "skill.hybrid_transitions" }
        assertEquals(restored.id, declaredDemand.selection.conditions["declaration_revision"])
        assertNull(declaredDemand.proof!!.value)
        assertEquals(com.programmesport.experience.body.BodyAmbitionMark.UNKNOWN, declaredDemand.mark)
        assertEquals(sportBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val second = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val reopened = Repository(second)
            val read = compose.repositoryFixture { reopened.readAmbitionPath(goal.id, vm.pack) }
            assertEquals(chosen, read.goal.ambitionConfiguration)
            assertEquals(listOf(restored), compose.repositoryFixture { reopened.currentKinds(setOf(kind)) })
            assertEquals(1, read.facts.journal.input.goals.size)
            assertTrue(read.facts.journal.tests.isEmpty())
        } finally { second.close() }
    }

    @Test fun aPackUpgradeRefusesOldChoicesUntilSourceAndGoalAreExplicitlyReviewedAgain() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("bootstrap complete before constructing old canonical data", 20_000) {
            vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty()
        }
        val oldPack = ContentPack.parse(requireNotNull(javaClass.classLoader!!.getResource("chemin/base-fr-before-d37.json")).readText())
        assertNotEquals(com.programmesport.chemin.c6.AmbitionProtocols.packFingerprint(oldPack),
            com.programmesport.chemin.c6.AmbitionProtocols.packFingerprint(vm.pack))
        val now = System.currentTimeMillis()
        val kind = AmbitionDeclarationDrafts.SOURCE_KIND
        val pair = compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, coachMaxMinutes = 180,
                timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })), now)
            oldPack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val sourceConfig = AmbitionDeclarationDrafts.configure("SYNTHETIC · source avant nouveau catalogue",
                com.programmesport.chemin.c5.D35CanonicalDeclarations.BRICK, mapOf("sequence" to "bike→run"), oldPack)
            val gateway = AssistantGateway()
            val sourceReview = vm.repo.prepareAmbitionDeclaration(sourceConfig, oldPack)
            val receipt = vm.repo.confirmAmbitionDeclaration(sourceReview, gateway,
                gateway.approveReviewed(sourceReview.request, false), oldPack)
            val facts = vm.repo.ambitionFacts(oldPack)
            val phrase = DeclarationReferenceFixtures.PHRASE
            val question = com.programmesport.chemin.c6.AmbitionProtocols.catalogue(facts, phrase)
                .single { q -> q.declarations.any { it.reference.id == receipt.entity } }
            val reference = question.declarations.single().reference
            val config = com.programmesport.chemin.c6.AmbitionProtocols.configure(phrase, oldPack,
                listOf(AmbitionProtocolChoice(question.requirement.id, declarationRef = reference)))
            val project = com.programmesport.chemin.c4.CheminProjector.project(
                com.programmesport.chemin.AmbitionUnderstanding.understand(phrase), facts,
                com.programmesport.chemin.c6.AmbitionProtocols.selections(phrase, facts, config))
            val review = vm.repo.prepareAmbition(project, 0, oldPack, configuration = config)
            val adoption = vm.repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), oldPack)
            val goal = Codec.json.decodeFromString<Goal>(vm.repo.currentHead("goal", adoption.entity)!!.payload)
            receipt.entity to goal
        }
        val (sourceId, oldGoal) = pair
        val before = compose.repositoryFixture { vm.repo.backup().entries }
        assertTrue(compose.repositoryFixture { runCatching {
            com.programmesport.chemin.c6.AmbitionProtocols.selections(oldGoal, vm.repo.ambitionFacts(vm.pack)) }.isFailure })
        val stale = compose.repositoryFixture { AmbitionPageBinding.read(vm.repo, vm.pack, oldGoal.id) }
        assertFalse(stale.isCurrent)
        assertTrue(stale.path.sessions.isEmpty())
        compose.awaitOrDump("product ready", 20_000) { vm.state.value.loaded && vm.state.value.goals.size == 1 }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-goal-${oldGoal.id}").performScrollTo().performClick()
        compose.awaitOrDump("stale page loaded before opening details", 20_000) {
            compose.onAllNodesWithTag("ambition-detail-toggle-details").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openAmbitionProgramDetails()
        compose.awaitOrDump("stale page and its real repair action loaded", 20_000) {
            vm.ambitionPage.value?.goalId == oldGoal.id &&
                compose.onAllNodesWithTag("ambition-detail-clarify").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openAmbitionProgramDetails()
        compose.onNodeWithTag("ambition-detail-clarify").performScrollTo().performClick()
        compose.awaitOrDump("stale configuration stays editable without a current path", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.editingGoalId.value == oldGoal.id && vm.ambitionAtelier.notice.value != null
        }
        assertEquals(oldGoal.ambitionConfiguration, vm.ambitionAtelier.configuration.value)
        assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-declarations-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-edit-$sourceId").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-prepare").performScrollTo().performClick()
        compose.awaitOrDump("source rereview is P4 only", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.PREPARED }
        assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("source requalified only after confirmation", 20_000) {
            vm.ambitionDeclarations.action.value?.phase == ActionPhase.DONE && vm.ambitionDeclarations.records.value.singleOrNull()?.needsReview == false
        }
        val freshSource = compose.repositoryFixture { vm.repo.currentKinds(setOf(kind)).single() }
        val untouched = compose.repositoryFixture { Codec.json.decodeFromString<Goal>(vm.repo.currentHead("goal", oldGoal.id)!!.payload) }
        assertEquals(oldGoal, untouched)
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-declarations-toggle").performScrollTo().performClick()
        compose.awaitOrDump("fresh source offered for an explicit new choice", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.clarifications.value.questions.any { q -> q.declarations.any { it.reference.revision == freshSource.id } }
        }
        val question = vm.ambitionAtelier.clarifications.value.questions.single { q -> q.declarations.any { it.reference.revision == freshSource.id } }
        val option = question.declarations.single { it.reference.revision == freshSource.id }
        compose.onNodeWithTag("ambition-declaration-option-${question.requirementId}-$sourceId-${option.reference.sourceRequirementId}").performScrollTo().performClick()
        compose.awaitOrDump("fresh exact reference chosen", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.singleOrNull()?.declarationRef == option.reference
        }
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("goal conditions rereview is a second P4", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertEquals(oldGoal, compose.repositoryFixture { Codec.json.decodeFromString<Goal>(vm.repo.currentHead("goal", oldGoal.id)!!.payload) })
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("goal configuration updated voluntarily", 20_000) {
            vm.state.value.goals.singleOrNull()?.ambitionConfiguration?.choices?.singleOrNull()?.declarationRef == option.reference
        }
        val after = vm.state.value.goals.single()
        assertEquals(oldGoal.copy(ambitionConfiguration = after.ambitionConfiguration, modified = after.modified), after)
        assertEquals(vm.pack.version, after.ambitionConfiguration!!.packVersion)
        assertEquals(before.filter { it.kind !in setOf(kind, "goal") }, compose.repositoryFixture { vm.repo.backup().entries }.filter { it.kind !in setOf(kind, "goal") })
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val second = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try { assertEquals(after, compose.repositoryFixture { Repository(second).readAmbitionPath(after.id, vm.pack).goal }) }
        finally { second.close() }
    }

}
