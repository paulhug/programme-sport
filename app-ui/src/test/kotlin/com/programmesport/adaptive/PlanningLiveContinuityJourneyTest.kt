package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/**
 * D-28 — le parcours intégrateur du planning vivant, dans la vraie application (hôte Android de Codex
 * utilisé en lecture seule).
 *
 * Le scénario enchaîne : un cours récurrent ajouté depuis l'écran, ses occurrences sur le planning, une
 * occurrence déplacée, une activité réellement faite pour l'autre occurrence du même cours, un temps
 * disponible modifié, le reçu réel du changement, et la relecture de la même situation — sans doublon ni
 * information inventée.
 *
 * Banc synthétique : lundi 2 novembre 2026, 08:00, Europe/Paris.
 *
 * ## Ce que la réalisation prouve (et ne prouve pas)
 *
 * Un mot « Fait » affiché ne prouve pas qu'une activité a confirmé **le bon cours** : il prouve seulement
 * qu'une activité est dans le journal. Ce parcours montre donc trois choses distinctes :
 *
 *  1. la réalisation est **attachée au cours** (elle porte le libellé du cours, pas celui de l'activité) ;
 *  2. elle est **datée du jour de l'occurrence** concernée, et cette occurrence-là n'est plus « Prévu » ;
 *  3. **l'autre occurrence du même cours reste prévue** — rien n'a été reporté sur elle.
 *
 * Et une contre-épreuve : à la même heure, une activité **d'une autre discipline** ne confirme pas ce
 * cours. La correspondance n'est donc pas une simple coïncidence de date.
 *
 * ## Frontière transmise à Codex (raccord Android restant)
 *
 * Les cas positifs ci-dessous portent maintenant le lien canonique explicite ActivityCourseRef.
 * Les activités sans lien restent indépendantes ; le choix humain dans le formulaire est exercé par
 * PlanningJournalCourseJourneyTest. Aucun rapprochement temporel ne vaut confirmation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class PlanningLiveContinuityJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    @After fun clear() { compose.runOnIdle { models.clear() } }

    private val zone = ZoneId.of("Europe/Paris")
    /** Lundi 2 novembre 2026, 08:00 : hors des journées de changement d'heure. */
    private val now = LocalDate.of(2026, 11, 2).atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
    private val wednesday = LocalDate.of(2026, 11, 4).atStartOfDay(zone).toInstant().toEpochMilli()
    private val nextWednesday = LocalDate.of(2026, 11, 11).atStartOfDay(zone).toInstant().toEpochMilli()
    private val thursday = LocalDate.of(2026, 11, 12)

    private fun model(): AppModel {
        val vm = AppModel(ApplicationProvider.getApplicationContext<Application>())
        models.put("planning", vm)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)), now)
        }
        compose.setContent { MaterialTheme { SportPlanningScreen(vm, {}, {}, nowMillis = { now }) } }
        compose.awaitOrDump("agenda calculé", 20_000) { compose.onAllNodesWithTag("planning-add").fetchSemanticsNodes().isNotEmpty() }
        return vm
    }

    /** La fin réelle de l'écriture : dépôt libre, UI à la révision du journal, planning recalculé. */
    private fun settled(vm: AppModel, what: String) {
        compose.awaitOrDump(what, 20_000) {
            if (vm.busy.value) return@awaitOrDump false
            val head = compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).revision }
            vm.sportState.value?.revision == head && compose.onAllNodesWithTag("sport-planning-live").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun engagementId(vm: AppModel): String =
        compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).engagements.single().id }

    /**
     * La nature affichée d'une ligne (« Prévu », « Fait », « Déplacé · … »).
     * La ligne est cliquable : ses enfants sont fusionnés dans l'arbre sémantique, il faut l'arbre non fusionné.
     */
    private fun natureOf(key: String): String =
        compose.onNodeWithTag("planning-nature-$key", useUnmergedTree = true).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            ?.joinToString(" ") { it.text } ?: ""

    /** Le libellé affiché d'une ligne : le nom du cours pour une réalisation confirmée, celui de l'activité sinon. */
    private fun titleOf(key: String): String =
        compose.onNodeWithTag("planning-title-$key", useUnmergedTree = true).fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
            ?.joinToString(" ") { it.text } ?: ""

    /** La ligne est-elle dans le bloc du jour donné (« 2026-11-04 ») ? */
    private fun isInDay(day: String, key: String): Boolean =
        compose.onAllNodes(hasTestTag("planning-row-$key") and hasAnyAncestor(hasTestTag("planning-day-$day")))
            .fetchSemanticsNodes().isNotEmpty()

    private fun showNextWeek(vm: AppModel) {
        compose.onNodeWithTag("planning-next-week").performScrollTo().performClick()
        settled(vm, "semaine suivante relue")
        compose.awaitOrDump("seconde semaine visible") { compose.onAllNodesWithTag("planning-day-2026-11-11").fetchSemanticsNodes().isNotEmpty() }
    }
    private fun showCurrentWeek(vm: AppModel) {
        compose.onNodeWithTag("planning-current-week").performScrollTo().performClick()
        settled(vm, "semaine courante relue")
        compose.awaitOrDump("première semaine visible") { compose.onAllNodesWithTag("planning-day-2026-11-04").fetchSemanticsNodes().isNotEmpty() }
    }

    /** Une ligne n'existe plus du tout (une occurrence confirmée ne reste pas « Prévu » à côté). */
    private fun isAbsent(key: String): Boolean =
        compose.onAllNodesWithTag("planning-row-$key", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()

    /** Le cours récurrent du parcours : natation, chaque mercredi 18:30, 1 h. Rend son identifiant. */
    private fun addRecurringSwimCourse(vm: AppModel): String {
        compose.onNodeWithTag("planning-add").performScrollTo().performClick(); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-form-name").performScrollTo().assertIsDisplayed().performTextReplacement("CLUB SYNTHETIQUE")
        compose.onNodeWithTag("planning-form-sport-swim").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-form-day-3").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-form-time").performScrollTo().assertIsDisplayed().performTextReplacement("18:30")
        compose.onNodeWithTag("planning-form-minutes-60").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("planning-form-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "cours écrit")
        return engagementId(vm)
    }

    /** Une activité canonique du journal, écrite comme le journal l'écrit (aucun identifiant fabriqué). */
    private fun recordActivity(vm: AppModel, activity: Activity) {
        compose.repositoryFixture { vm.repo.put("activity", activity.id, Codec.json.encodeToString(activity), activity.at) }
        settled(vm, "activité ${activity.id} enregistrée")
    }

    private fun syntheticActivity(id: String, sport: String, at: Long, minutes: Int): Activity =
        Activity(id, sport, at, zone.id, duration = minutes * 60L,
            sources = listOf(Source(Origin.IMPORTED, "synthetic", at = at)))

    @Test fun aRecurringCourseIsAddedMovedAndConfirmedOnlyWhereItHappened() {
        val vm = model()

        // 1. Ajouter un cours récurrent : chaque mercredi 18:30, 1 h.
        val id = addRecurringSwimCourse(vm)
        val first = "course-$id-$wednesday"
        val second = "course-$id-$nextWednesday"

        // 2. Ses occurrences sont sur le planning (mercredi 4 puis mercredi 11 novembre).
        compose.onNodeWithTag("planning-row-$first").assertExists()
        assertEquals("le premier mercredi est prévu", "Prévu", natureOf(first))
        showNextWeek(vm)
        compose.onNodeWithTag("planning-row-$second").assertExists()
        showCurrentWeek(vm)

        // 3. Une activité réellement faite le premier mercredi : seule cette occurrence est réalisée.
        val activity = syntheticActivity("act-synth-1", "swim", wednesday + 18 * 3600_000L + 35 * 60_000L, 55).copy(course = ActivityCourseRef(id, wednesday))
        recordActivity(vm, activity)

        // 3a. La réalisation porte le libellé du cours : elle est attachée à ce cours, pas à une autre ligne.
        assertTrue("la réalisation porte le nom du cours : ${titleOf("done-${activity.id}")}",
            titleOf("done-${activity.id}").contains("CLUB SYNTHETIQUE"))
        // 3b. Elle est dans le jour de l'occurrence concernée, et nulle part ailleurs.
        assertTrue("la réalisation est dans le jour du premier mercredi", isInDay("2026-11-04", "done-${activity.id}"))
        showNextWeek(vm)
        assertFalse("la réalisation n'est pas dans le jour du second mercredi", isInDay("2026-11-11", "done-${activity.id}"))
        showCurrentWeek(vm)
        // 3c. L'occurrence confirmée n'est plus « prévue » : elle est faite, elle n'est pas comptée deux fois.
        assertTrue("l'occurrence confirmée n'est plus une ligne prévue", isAbsent(first))
        assertTrue("le premier mercredi est réalisé : ${natureOf("done-${activity.id}")}", natureOf("done-${activity.id}").startsWith("Fait"))
        // 3d. L'autre occurrence du même cours reste prévue.
        showNextWeek(vm)
        assertEquals("le second mercredi reste prévu", "Prévu", natureOf(second))
        compose.onNodeWithTag("planning-row-$second").assertExists()

        // 4. Déplacer la seconde occurrence : mercredi 11 → jeudi 12 novembre à 20:00.
        compose.onNodeWithTag("planning-row-$second").performScrollTo().performClick()
        compose.awaitOrDump("feuille du cours", 10_000) { compose.onAllNodesWithTag("planning-course-sheet").fetchSemanticsNodes().isNotEmpty() }
        compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-action-move_day").performScrollTo().assertIsDisplayed().performClick(); compose.expandPlanningSheet(compose)
        compose.onNodeWithTag("planning-move-date").performScrollTo().assertIsDisplayed().performTextReplacement("12/11/2026")
        compose.onNodeWithTag("planning-move-time").performScrollTo().assertIsDisplayed().performTextReplacement("20:00")
        compose.onNodeWithTag("planning-move-submit").performScrollTo().assertIsDisplayed().performClick()
        settled(vm, "déplacement écrit")

        // Le cours déplacé est dit déplacé, à sa nouvelle date, et n'est pas déclaré réalisé.
        compose.onNodeWithTag("planning-nature-$second", useUnmergedTree = true).assertExists()
        assertTrue("le cours déplacé est dit déplacé : ${natureOf(second)}", natureOf(second).startsWith("Déplacé"))
        assertTrue("le cours déplacé n'est pas réalisé", !natureOf(second).contains("Fait"))

        // 5. Le reçu réel du changement.
        val receipt = compose.onNodeWithTag("planning-receipt").performScrollTo().assertIsDisplayed()
        receipt.assertTextContains("déplacé", substring = true)

        // 6. Un temps disponible déclaré ne touche aucun cours enregistré.
        compose.repositoryFixture {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(
                Settings(timeZoneId = zone.id, weeklyMinutes = mapOf(3 to 45))), now)
        }
        settled(vm, "temps disponible écrit")
        // Le cours déplacé garde ses 60 minutes : les 45 min déclarés ne le raccourcissent pas.
        compose.onNodeWithTag("planning-row-course-$id-$nextWednesday").assertTextContains("21:00", substring = true)
        showCurrentWeek(vm)
        assertTrue("le cours garde sa nature : ${natureOf("done-${activity.id}")}", natureOf("done-${activity.id}").startsWith("Fait"))

        // 7. Relecture : une seule activité, aucune ligne en double.
        compose.onAllNodesWithTag("planning-nature-done-${activity.id}", useUnmergedTree = true).assertCountEquals(1)
        showNextWeek(vm)
        compose.onAllNodesWithTag("planning-row-course-$id-$nextWednesday").assertCountEquals(1)
        assertTrue("le jeudi 12 est bien la nouvelle date du cours déplacé",
            compose.onAllNodesWithTag("planning-day-2026-11-12").fetchSemanticsNodes().isNotEmpty())
    }

    /**
     * Contre-épreuve : une activité d'une autre discipline, à la même heure, ne confirme pas le cours.
     * Sans elle, « la réalisation existe » prouverait n'importe quoi.
     */
    @Test fun anActivityOfAnotherDisciplineDoesNotConfirmTheCourse() {
        val vm = model()
        val id = addRecurringSwimCourse(vm)
        val first = "course-$id-$wednesday"
        val second = "course-$id-$nextWednesday"

        // Une course à pied, exactement à l'heure du cours de natation, le même jour.
        val other = syntheticActivity("act-other", "run", wednesday + 18 * 3600_000L + 35 * 60_000L, 45)
        recordActivity(vm, other)

        // Elle est bien notée comme réalisée…
        assertTrue("l'activité d'une autre discipline est notée : ${natureOf("done-${other.id}")}",
            natureOf("done-${other.id}").startsWith("Fait"))
        // … mais elle ne porte pas le nom du cours, et surtout elle ne confirme pas le cours.
        assertFalse("une autre discipline ne porte pas le nom du cours : ${titleOf("done-${other.id}")}",
            titleOf("done-${other.id}").contains("CLUB SYNTHETIQUE"))
        assertEquals("le cours reste prévu : une autre discipline ne le confirme pas", "Prévu", natureOf(first))
        compose.onNodeWithTag("planning-row-$first").assertExists()

        // L'activité de la discipline du cours, le même jour, confirme cette occurrence-là.
        val swim = syntheticActivity("act-synth-2", "swim", wednesday + 18 * 3600_000L + 35 * 60_000L, 55).copy(course = ActivityCourseRef(id, wednesday))
        recordActivity(vm, swim)
        assertTrue("la réalisation porte le nom du cours : ${titleOf("done-${swim.id}")}",
            titleOf("done-${swim.id}").contains("CLUB SYNTHETIQUE"))
        assertTrue("l'occurrence confirmée n'est plus prévue", isAbsent(first))
        assertTrue("la réalisation est dans le jour du premier mercredi", isInDay("2026-11-04", "done-${swim.id}"))

        // Et l'autre occurrence du même cours reste prévue, elle aussi.
        showNextWeek(vm)
        assertEquals("le second mercredi reste prévu", "Prévu", natureOf(second))
        assertFalse("aucune réalisation n'a été reportée sur le second mercredi", isInDay("2026-11-11", "done-${swim.id}"))
    }
}
