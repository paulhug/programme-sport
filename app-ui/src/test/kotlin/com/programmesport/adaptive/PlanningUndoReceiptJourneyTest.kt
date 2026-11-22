package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * D-824-02 : après chaque écriture d'engagement, le reçu et « Annuler la modification » doivent survivre au recalcul
 * du planning (nouvelle révision du journal), et la commande d'annulation doit disparaître dès qu'elle ne s'applique plus.
 * Chaque geste produit exactement une révision du même engagement, jamais d'activité réalisée.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningUndoReceiptJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    @After fun clear() { compose.runOnIdle { models.clear() } }

    private val zone = ZoneId.of("Europe/Paris")
    // Lundi 2 novembre 2026, 08:00 à Paris : hors des journées de changement d'heure.
    private val now = LocalDate.of(2026, 11, 2).atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
    private val wednesday = LocalDate.of(2026, 11, 4).atStartOfDay(zone).toInstant().toEpochMilli()
    private val undo = "Annuler la modification"

    private fun model(): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("planning", vm)
        compose.repositoryFixture {
            vm.repo.reset()
            // `wednesday` est le minuit du 4 novembre 2026 à Paris. L'écran n'utilise ce fuseau
            // que s'il est déclaré : sinon il prend celui du processus.
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)), now)
        }
        compose.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { now }) } }
        compose.awaitOrDump("agenda calculé", 20_000) { compose.onAllNodesWithTag("planning-add").fetchSemanticsNodes().isNotEmpty() }
        return vm
    }

    private fun journal(vm: AppModel) = compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind == "sport_engagement" } }
    private fun stored(vm: AppModel) = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack) }

    /** Attendre la vraie fin de l'écriture : dépôt libre, UI à la révision du journal, planning recalculé. */
    private fun settled(vm: AppModel, what: String) {
        compose.awaitOrDump(what, 20_000) {
            if (vm.busy.value) return@awaitOrDump false
            val head = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).revision }
            vm.sportState.value?.revision == head && compose.onAllNodesWithTag("sport-planning-live").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun assertReceiptAndUndo(contains: String? = null) {
        val receipt = compose.onNodeWithTag("planning-receipt").performScrollTo().assertIsDisplayed()
        if (contains != null) receipt.assertTextContains(contains, substring = true)
        compose.onNodeWithText(undo).performScrollTo().assertIsDisplayed().assertIsEnabled()
    }

    private fun openRow(key: String) {
        compose.onNodeWithTag("planning-row-$key").performScrollTo().performClick()
        compose.awaitOrDump("feuille du cours", 10_000) { compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isNotEmpty() }
        compose.expandPlanningSheet(compose)
    }
    private fun sheetAction(tag: String) { compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick(); compose.expandPlanningSheet(compose) }

    /** Une écriture = une révision de plus du même engagement, et rien d'autre dans le journal sportif. */
    private fun assertOneMoreRevision(before: List<Entry>, after: List<Entry>, id: String) {
        assertEquals(before.size + 1, after.size)
        assertEquals(setOf(id), after.map { it.entity }.toSet())
        assertEquals(before.map { it.id }, after.map { it.id }.take(before.size))
        assertEquals(after.size, after.map { it.id }.distinct().size)
    }

    @Test fun addEditMoveCancelRestoreThenUndoKeepReceiptsAndWriteOnceEach() {
        val vm = model()
        assertTrue(journal(vm).isEmpty())
        compose.onAllNodesWithText(undo).assertCountEquals(0)

        // 1. Ajouter : chaque mercredi 18:30, 1 h.
        compose.onNodeWithTag("planning-add").performScrollTo().performClick(); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-name").performScrollTo().assertIsDisplayed().performTextReplacement("SYNTHETIC club")
        compose.onNodeWithTag("planning-form-sport-swim").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-form-day-3").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-form-time").performScrollTo().assertIsDisplayed().performTextReplacement("18:30")
        compose.onNodeWithTag("planning-form-minutes-60").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "ajout écrit")
        val j1 = journal(vm)
        assertEquals(1, j1.size)
        val id = j1.single().entity
        val added = stored(vm).engagements.single()
        assertEquals(id, added.id)
        assertEquals(1110, added.startMinute)
        assertEquals(SportEngagement.Recurrence.RECURRENT, added.recurrence)
        assertReceiptAndUndo()
        compose.onAllNodesWithTag("planning-form").assertCountEquals(0)
        val key = "course-$id-$wednesday"

        // 2. Modifier (tous les cours) : 19:00.
        openRow(key)
        sheetAction("planning-action-edit")
        compose.onNodeWithTag("planning-form-time").performScrollTo().assertIsDisplayed().performTextReplacement("19:00")
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "modification écrite")
        val j2 = journal(vm)
        assertOneMoreRevision(j1, j2, id)
        assertEquals(1140, stored(vm).engagements.single().startMinute)
        assertReceiptAndUndo()

        // 3. Déplacer ce jour-là : mercredi 4/11 → jeudi 5/11 à 20:00.
        openRow(key)
        sheetAction("planning-action-move_day")
        compose.onNodeWithTag("planning-move-date").performScrollTo().assertIsDisplayed().performTextReplacement("05/11/2026")
        compose.onNodeWithTag("planning-move-time").performScrollTo().assertIsDisplayed().performTextReplacement("20:00")
        compose.onNodeWithTag("planning-move-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "déplacement écrit")
        val j3 = journal(vm)
        assertOneMoreRevision(j2, j3, id)
        val moved = stored(vm).engagements.single().exceptions.single()
        assertEquals(EngagementException.Kind.MOVED, moved.kind)
        assertEquals(wednesday, moved.day)
        assertEquals(1200, moved.movedStartMinute)
        assertReceiptAndUndo()

        // 4. Rétablir le jour déplacé, puis 5. l'annuler ce jour-là.
        openRow(key)
        sheetAction("planning-action-restore_day")
        settled(vm, "rétablissement écrit")
        val j4 = journal(vm)
        assertOneMoreRevision(j3, j4, id)
        assertTrue(stored(vm).engagements.single().exceptions.isEmpty())
        assertReceiptAndUndo()

        openRow(key)
        sheetAction("planning-action-cancel_day")
        // L'annulation d'un jour se confirme désormais dans la feuille même (« Confirmer l’annulation »).
        compose.onNodeWithTag("planning-cancel-confirmation").assertExists()
        assertEquals(j4, journal(vm))
        compose.onNodeWithTag("planning-cancel-confirm").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "annulation du jour écrite")
        val j5 = journal(vm)
        assertOneMoreRevision(j4, j5, id)
        val cancelled = stored(vm).engagements.single()
        assertEquals(EngagementException.Kind.CANCELLED, cancelled.exceptions.single().kind)
        assertReceiptAndUndo()

        // 6. Rétablir depuis la ligne elle-même, puis « Annuler la modification » : retour exact à l'état annulé.
        compose.onNodeWithTag("planning-restore-$key").performScrollTo().performClick()
        settled(vm, "rétablissement depuis la ligne écrit")
        val j6 = journal(vm)
        assertOneMoreRevision(j5, j6, id)
        assertTrue(stored(vm).engagements.single().exceptions.isEmpty())
        assertReceiptAndUndo()

        compose.onNodeWithText(undo).performScrollTo().performClick()
        settled(vm, "annulation de la modification écrite")
        val j7 = journal(vm)
        assertOneMoreRevision(j6, j7, id)
        assertEquals(listOf(cancelled), stored(vm).engagements)
        compose.onNodeWithTag("planning-receipt").performScrollTo().assertTextEquals("Modification annulée")
        // La commande ne s'applique plus : elle disparaît, et aucun second appui ne peut écrire.
        compose.onAllNodesWithText(undo).assertCountEquals(0)
        compose.waitForIdle()
        assertEquals(j7.map { it.id }, journal(vm).map { it.id })
        assertTrue(stored(vm).input.activities.isEmpty())
        assertTrue(Journal.validate(compose.repositoryFixture { vm.repo.backup().entries }).isEmpty())
    }

    @Test fun undoOfAnAddEndsTheSameIdentityAndUndoDisappearsWhenTheJournalChangedElsewhere() {
        val vm = model()
        compose.onNodeWithTag("planning-add").performScrollTo().performClick(); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-name").performScrollTo().performTextReplacement("SYNTHETIC judo")
        compose.onNodeWithTag("planning-form-day-3").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("18:30")
        compose.onNodeWithTag("planning-form-minutes-60").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "ajout écrit")
        assertReceiptAndUndo()
        val added = stored(vm).engagements.single()
        compose.onNodeWithText(undo).performScrollTo().performClick()
        settled(vm, "ajout annulé")
        val ended = stored(vm).engagements.single()
        assertEquals(added.id, ended.id)
        assertEquals(SportEngagement.Status.ENDED, ended.status)
        assertEquals(2, journal(vm).size)
        compose.onAllNodesWithText(undo).assertCountEquals(0)

        // Nouvelle écriture depuis l'écran, puis changement du journal hors de l'écran : l'annulation ne s'applique plus.
        compose.onNodeWithTag("planning-add").performScrollTo().performClick(); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-name").performScrollTo().performTextReplacement("SYNTHETIC natation")
        compose.onNodeWithTag("planning-form-day-5").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("07:00")
        compose.onNodeWithTag("planning-form-minutes-45").performScrollTo().performClick()
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "second ajout écrit")
        assertReceiptAndUndo()
        val current = stored(vm).engagements
        val other = current.single { it.id != added.id }
        compose.repositoryFixture { vm.repo.replaceSportEngagements(current, current.map { if (it.id == other.id) it.copy(startMinute = 450) else it }, zone.id) }
        settled(vm, "changement extérieur reçu")
        val before = journal(vm)
        compose.onAllNodesWithText(undo).assertCountEquals(0)
        assertEquals(before.map { it.id }, journal(vm).map { it.id })
        assertTrue(stored(vm).input.activities.isEmpty())
    }

    @Test fun unchangedEditClearsUndoAndKeepsTheJournalUnchanged() {
        val vm = model()
        val course = SportEngagement("synthetic-noop", "SYNTHETIC inchangé", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = 3, startMinute = 1110, minutes = 60, zoneId = zone.id)
        compose.repositoryFixture { vm.repo.replaceSportEngagements(emptyList(), listOf(course), zone.id) }
        settled(vm, "cours initial lu")
        val key = "course-${course.id}-$wednesday"
        val initial = journal(vm)
        openRow(key)
        sheetAction("planning-action-edit")
        compose.onNodeWithTag("planning-form-time").performScrollTo().performTextReplacement("19:00")
        compose.onNodeWithTag("planning-form-submit").performScrollTo().performClick()
        settled(vm, "modification écrite")
        assertOneMoreRevision(initial, journal(vm), course.id)
        assertReceiptAndUndo()
        val before = journal(vm)
        val stateBefore = stored(vm)

        // Saving the same declaration must clear the previous undo, not offer a phantom correction.
        openRow(key)
        sheetAction("planning-action-edit")
        compose.onNodeWithTag("planning-form-submit").performScrollTo().performClick()
        settled(vm, "édition inchangée relue")
        compose.onNodeWithTag("planning-receipt").performScrollTo().assertTextEquals("Rien n'a été modifié.")
        assertEquals(before, journal(vm))
        assertEquals(stateBefore.engagements, stored(vm).engagements)
        assertEquals(stateBefore.input.activities, stored(vm).input.activities)
        compose.onAllNodesWithText(undo).assertCountEquals(0)
    }

    @Test fun endingACourseOffersNoUndoAndKeepsItsReceipt() {
        val vm = model()
        val course = SportEngagement("synthetic-end", "SYNTHETIC fin", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = 3, startMinute = 1110, minutes = 60, zoneId = zone.id)
        compose.repositoryFixture { vm.repo.replaceSportEngagements(emptyList(), listOf(course), zone.id) }
        settled(vm, "cours initial lu")
        val j0 = journal(vm)
        openRow("course-${course.id}-$wednesday")
        sheetAction("planning-action-end")
        // Une seule confirmation, dans la feuille : l'hôte ne repose plus la question (« Arrêter »).
        compose.onNodeWithTag("planning-end-confirmation").assertExists()
        assertEquals(j0, journal(vm))
        compose.onNodeWithTag("planning-end-confirm").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "arrêt écrit")
        compose.onAllNodesWithText("Arrêter").assertCountEquals(0)
        assertOneMoreRevision(j0, journal(vm), course.id)
        assertEquals(SportEngagement.Status.ENDED, stored(vm).engagements.single().status)
        compose.onNodeWithTag("planning-receipt").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText(undo).assertCountEquals(0)
        assertTrue(stored(vm).input.activities.isEmpty())
    }
}
