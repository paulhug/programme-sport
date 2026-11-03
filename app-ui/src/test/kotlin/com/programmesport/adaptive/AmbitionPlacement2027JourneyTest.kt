package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.experience.actions.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SYNTHETIC canonical heads; real PathPlacement prepares the review, while the host owns any write. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionPlacement2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private data class Fixture(val facts: PathFacts, val project: PathProject, val candidate: PathSessionCandidate)
    private fun fixture(at: Long = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli(), zone: String = "UTC"): Fixture {
        val p = pack.tests.single { it.id == "run_10k" }
        val test = TestResult("SYNTHETIC-test", p.id, 3600.0, at - 2 * 86_400_000L, true, true,
            context = "standardized", version = p.version, attempt = "SYNTHETIC-test",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1, course = BenchmarkCourse("road", true, true, 300, 390)),
            seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-easy", "run", at - 4 * 86_400_000L, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "synthetic", at = at - 4 * 86_400_000L)))
        val settings = Settings(easyPace = 390, timeZoneId = zone, weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))
        fun head(kind: String, id: String, payload: String) = Entry("head-$kind-$id", id, kind, at, at, "UTC", payload)
        val heads = listOf(head("settings", "preferences", Codec.json.encodeToString(settings)),
            head("test", test.id, Codec.json.encodeToString(test)), head("activity", easy.id, Codec.json.encodeToString(easy)))
        val facts = AmbitionAdoption.facts(pack, heads, at)
        val project = CheminProjector.project(AmbitionUnderstanding.understand("SYNTHÉTIQUE · Courir 10 km sur route en moins de 50 minutes."), facts)
        val candidate = project.sessions.first { it.plan.sport == "run" && it.plan.steps.none { s -> s.hard } }
        return Fixture(facts, project, candidate)
    }
    private var preparation by mutableStateOf<PathPlacement.Result?>(null)
    private var action by mutableStateOf<ActionView?>(null)
    private var current by mutableStateOf(false)
    private var dark by mutableStateOf(false)
    private var chosen: PathPlacement.Choice? = null
    private var confirms = 0
    private var closes = 0
    private var previews = 0
    private var holdWriting = false
    private var busy by mutableStateOf(false)
    private fun show(f: Fixture, reviewFromHost: (PathPlacement.Result.Ready) -> PathPlacement.Result.Ready = { it }) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(360.dp, 720.dp)) {
                    AmbitionPlacement2027(f.candidate, preparation, action, current,
                        onPrepare = { id, date, time, zone, offset ->
                            val choice = PathPlacement.Choice(date, time, zone, f.facts.at, offset)
                            chosen = choice
                            preparation = PathPlacement.prepare(f.project, f.facts, id, choice, f.facts.journal.entries.map { it.id }).let {
                                if (it is PathPlacement.Result.Ready) reviewFromHost(it) else it
                            }
                            val ready = preparation as? PathPlacement.Result.Ready
                            current = ready != null
                            action = ready?.let { result ->
                                val activity = result.review.adoption.activities.single()
                                ActionView(ActionPhase.PREPARED, "Placer une séance", f.candidate.plan.name,
                                    listOf(ActionChange("Activité prévue", "Aucune à ce créneau", "Une activité prévue à ${choice.localTime}"),
                                        ActionChange("Prescription", "Celle de l'aperçu", "Identique")), null,
                                    "SYNTHÉTIQUE · revue de ${activity.state}, aucune écriture.")
                            }
                        }, onConfirm = {
                            confirms++
                            if (holdWriting) { action = action?.let(ActionPresentation::writing); busy = true }
                        }, onDismissReview = { preparation = null; action = null; current = false },
                        onClose = { closes++ }, onUndo = {}, busy = busy, onPreview = { previews++ })
                }
            }
        }
    }
    private fun choose(time: String) {
        compose.onNodeWithTag("ambition-placement-confirm-date").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().performTextReplacement(time)
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().performClick()
    }
    /** Negative boundary fixture only; the production issuer and constructor remain private. */
    private fun hostAdoptionWithMass(original: WeekAdoption, mass: Double): WeekAdoption =
        WeekAdoption::class.java.declaredConstructors.single { it.parameterCount == 5 }
            .apply { isAccessible = true }.newInstance(original.activities.map { it.copy(carriedKg = mass) },
                original.journalRevisions, original.from, original.until, original.reasons) as WeekAdoption

    @Test fun exactOffGridTimeIsNotChosenByDefaultAndOnlyP4ConfirmCanRequestAWrite() {
        val f = fixture(); val original = f.facts.journal
        show(f)
        assertEquals("", compose.onNodeWithTag("ambition-placement-time").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().assertIsNotEnabled()
        choose("10:17")
        compose.onAllNodesWithTag("ambition-placement-guarantee").assertCountEquals(1)
        assertEquals(LocalTime.of(10, 17), chosen!!.localTime)
        assertEquals(LocalDate.parse(f.candidate.envelope!!.civilDay), chosen!!.civilDate)
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().assertTextContains("10:17")
        assertEquals(0, confirms)
        val ready = preparation as PathPlacement.Result.Ready
        val activity = ready.review.adoption.activities.single()
        assertEquals(ActivityState.PLANNED, activity.state)
        assertEquals(f.candidate.plan.steps, activity.targets)
        assertEquals(original, f.facts.journal)
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, confirms)
        compose.onAllNodesWithTag("action-card-done").assertCountEquals(0)
    }

    @Test fun aRevisionErrorOrAnEditedChoiceCannotConfirmAnOldReview() {
        val f = fixture(); show(f); choose("10:17")
        current = false
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsNotEnabled()
        current = true // Even a stale positive flag cannot override the typed rejection.
        preparation = PathPlacement.Result.Rejected(PathPlacement.Code.STALE_SNAPSHOT, listOf("Les faits ont changé. Relis ce créneau."))
        compose.onNodeWithTag("ambition-placement-rejection").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsNotEnabled()
        assertEquals(0, confirms)
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().performTextReplacement("10:18")
        compose.onAllNodesWithTag("action-card-prepared").assertCountEquals(0)
        assertEquals(0, confirms)
    }

    @Test fun writingKeepsTheReviewedChoiceStableAndReturnsControlsAfterRefusal() {
        val f = fixture()
        holdWriting = true
        show(f)
        choose("10:17")
        val reviewed = requireNotNull(chosen)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        assertEquals(1, confirms)
        assertEquals(ActionPhase.WRITING, requireNotNull(action).phase)
        compose.onNodeWithTag("ambition-placement-action").assertExists()
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().assertIsNotEnabled().assertTextContains("10:17")
        compose.onNodeWithTag("ambition-placement-confirm-date").performScrollTo().assertIsNotEnabled().assertIsOn()
        compose.onNodeWithTag("ambition-placement-preview").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-placement-close").performScrollTo().assertIsNotEnabled()
        assertEquals(reviewed, chosen)
        assertEquals(0, previews)
        assertEquals(0, closes)

        compose.runOnIdle {
            action = action?.let { ActionPresentation.refused(it, "Le créneau a changé : relis-le.") }
            busy = false
            current = false
        }
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().assertIsEnabled().performTextReplacement("10:23")
        compose.onNodeWithTag("ambition-placement-confirm-date").performScrollTo().assertIsEnabled().assertIsOn()
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().performClick()
        assertEquals(LocalTime.of(10, 23), requireNotNull(chosen).localTime)
        assertEquals(reviewed.civilDate, requireNotNull(chosen).civilDate)
        assertEquals(1, confirms) // Re-reading the new hour does not place it.
        compose.onNodeWithTag("ambition-placement-preview").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, previews)
        compose.onNodeWithTag("ambition-placement-close").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, closes)
    }

    @Test fun exactCarriedMassIsVisibleAndADifferentActivityMassCannotBeConfirmed() {
        val f = fixture()
        val original = f.facts.journal
        val carried = f.candidate.copy(carriedKg = 2.375)
        // Real C4/placement review, then a deliberately inconsistent host payload at the UI boundary.
        // Physical D38 admission is exercised separately by its canonical integration tests.
        show(f.copy(candidate = carried)) { ready ->
            ready.copy(review = ready.review.copy(candidate = carried,
                adoption = hostAdoptionWithMass(ready.review.adoption, 2.0)))
        }
        compose.onNodeWithTag("ambition-placement-carried").performScrollTo().assertTextEquals("Sac : 2,375 kg")
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag("ambition-placement-carried").fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val massLayout = layouts.single()
        assertFalse("360 dp, 200 %, exact mass: size=${massLayout.size}, width=${massLayout.didOverflowWidth}, " +
            "height=${massLayout.didOverflowHeight}, lines=${massLayout.lineCount}, " +
            "bottom=${massLayout.getLineBottom(massLayout.lineCount - 1)}", massLayout.hasVisualOverflow)
        choose("10:17")
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-placement-review-stale").performScrollTo().assertIsDisplayed()
        assertEquals(0, confirms)
        val mismatched = preparation as PathPlacement.Result.Ready
        assertEquals(2.0, mismatched.review.adoption.activities.single().carriedKg!!, 0.0)
        preparation = mismatched.copy(review = mismatched.review.copy(
            adoption = hostAdoptionWithMass(mismatched.review.adoption, carried.carriedKg!!)))
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, confirms)
        assertEquals(original, f.facts.journal)
        assertEquals(f.candidate.plan, carried.plan)
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().performTextReplacement("10:18")
        compose.onAllNodesWithTag("action-card-prepared").assertCountEquals(0)
        assertEquals(1, confirms)
    }

    @Test fun autumnOverlapRequiresThePersonsExplicitOffsetWithoutPickingTheFirstOccurrence() {
        val f = fixture(java.time.OffsetDateTime.parse("2026-10-25T00:00:00+02:00").toInstant().toEpochMilli(), "Europe/Paris")
        show(f); choose("02:30")
        val overlap = preparation as PathPlacement.Result.Rejected
        assertEquals(PathPlacement.Code.DST_OVERLAP, overlap.code)
        assertEquals(2, overlap.candidateInstants.size)
        assertTrue(overlap.reasonsFr.contains("Cette heure existe deux fois ; choisir explicitement son décalage UTC."))
        compose.onNode(hasText("Cette heure existe deux fois : choisis avant ou après le changement d'heure.") and
            hasAnyAncestor(hasTestTag("ambition-placement-rejection"))).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Cette heure existe deux fois ; choisir explicitement son décalage UTC.").assertDoesNotExist()
        compose.onAllNodesWithTag("action-confirm").assertCountEquals(0)
        compose.onNodeWithTag("ambition-placement-offset-3600").performScrollTo()
            .assertTextEquals("2 h 30 (après le passage à l'heure d'hiver)").assertIsNotSelected().performClick()
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().performClick()
        assertEquals(3600, chosen!!.offsetSeconds)
        val ready = preparation as PathPlacement.Result.Ready
        assertEquals(overlap.candidateInstants.last(), ready.review.startAt)
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().assertTextContains("02:30")
        assertEquals(0, confirms)
    }

    @Test fun narrowLargeTextKeepsBothThemesReadableAndClosingWritesNothing() {
        val f = fixture(); show(f)
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.onNodeWithTag("ambition-placement-session").performScrollTo().assertTextEquals(f.candidate.plan.name)
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("ambition-placement-session").fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            assertFalse("360 dp, 200 %, dark=$theme", layouts.first().hasVisualOverflow)
            compose.onNodeWithTag("ambition-placement-close").performScrollTo().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("ambition-placement-close").performClick()
        assertEquals(1, closes)
        assertEquals(0, confirms)
        assertNull(chosen)
    }

    @Test fun thePhoneZoneIsHiddenAndOneGuaranteeFollowsThePrimaryAction() {
        val f = fixture(zone = java.time.ZoneId.systemDefault().id)
        show(f)
        compose.onNodeWithTag("ambition-placement-zone").assertDoesNotExist()
        compose.onAllNodesWithTag("ambition-placement-guarantee").assertCountEquals(1)
        compose.onNodeWithTag("ambition-placement-guarantee").performScrollTo()
            .assertTextEquals("Rien n'est ajouté au planning avant ta validation.")
        compose.onNodeWithText("Une seule séance, avec sa prescription inchangée. Choisir une heure prépare la carte d'action ; rien n'est encore ajouté au planning.").assertDoesNotExist()
        assertEquals(0, confirms)
        assertNull(chosen)
    }
}
