package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.experience.actions.ActionPresentation
import com.programmesport.experience.outdoor.*
import com.programmesport.experience.timeline.*
import java.io.File
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * FIXTURES SYNTHÉTIQUES DE TEST. Ces écrans éprouvent la forme des actions P4, de la comparaison d'avenirs P6 et du
 * ruban Atlas P9 avant leur intégration par Codex ; aucune valeur n'est une donnée sportive réelle, et chaque capture
 * le dit en tête. Captures : `SURFACES_TOUR=1`, dossier `SURFACES_OUT`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h1600dp")
class SurfacesSyntheticTest {
    @get:Rule val compose = createComposeRule()
    private fun capture(name: String) {
        if (System.getenv("SURFACES_TOUR") != "1") return
        val out = File(System.getenv("SURFACES_OUT") ?: "build/screenshots/surfaces").apply { mkdirs() }
        compose.waitForIdle()
        val b = compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun host(content: @Composable () -> Unit) = compose.setContent {
        val dark = (LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("FIXTURE SYNTHÉTIQUE DE TEST — aucune donnée réelle", style = SportType.overline, color = MaterialTheme.colorScheme.error)
                    content()
                }
            }
        }
    }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private val prepared = ActionPresentation.prepared(ActionPresentation.fromDraftStrings("pause_goal", "Semi en 1 h 50 : actif", "État : en pause ; autres champs conservés."))

    private fun actions(prefix: String) {
        var view by mutableStateOf(prepared)
        val events = mutableListOf<String>()
        host {
            ActionCard2027(view, { events += "confirm"; view = ActionPresentation.done(ActionPresentation.writing(view), "Objectif mis en pause. Il ne pèse plus dans tes propositions.") },
                { events += "dismiss" }, { events += "undo"; view = ActionPresentation.undone(view) })
            ActionCard2027(ActionPresentation.writing(prepared), {}, {}, {})
            ActionCard2027(ActionPresentation.refused(prepared, "L'objectif a changé depuis l'aperçu : relis un nouvel aperçu. Rien n'a été écrit."), {}, {}, {})
        }
        assertTrue(has("action-card-prepared")); assertTrue(has("action-card-writing")); assertTrue(has("action-card-refused"))
        capture("$prefix-01-action-preparee")
        compose.onNodeWithTag("action-confirm").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle()
        assertTrue(has("action-card-done")); assertTrue(has("action-undo"))
        capture("$prefix-02-action-faite")
        compose.onNodeWithTag("action-undo").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle()
        assertTrue(has("action-card-undone"))
        assertEquals(listOf("confirm", "undo"), events)
    }

    private fun ev(id: String, day: Int, nature: Nature, minutes: Long, title: String) = TimelineEvent(id, nature, 0L, LocalDate.of(2026, 11, day), Lane.RUN, title, "",
        "fixture", if (nature == Nature.PLANNED) TimelineRef.PlannedRef(id) else TimelineRef.ProposalRef(null, false), minutes * 60)
    private val base = FutureArm("inchangee", "Tel qu'il est", "Engagements datés",
        listOf(ev("a", 3, Nature.PLANNED, 90, "Judo"), ev("b", 5, Nature.PROPOSED, 45, "Footing"), ev("c", 10, Nature.PLANNED, 90, "Judo"),
            ev("d", 12, Nature.PROPOSED, 60, "Sortie longue"), ev("e", 17, Nature.PLANNED, 90, "Judo")),
        listOf("Force" to 40), listOf("Semi" to "couvert"), null, "fixture synthétique")
    private val arms = listOf(base,
        base.copy(id = "suspendre", labelFr = "Suspendre le judo une semaine", dated = base.dated.filter { it.id != "c" } + ev("f", 11, Nature.PROPOSED, 60, "Fractionné"),
            goalsFr = listOf("Semi" to "non couvert aujourd'hui")),
        base.copy(id = "conflit", labelFr = "Échéance contradictoire", dated = emptyList(), conditional = emptyList(), goalsFr = emptyList(),
            refusedFr = "L'échéance ne peut pas être à la fois déplacée et fixée.", calendarFr = "Hypothèse refusée : aucun calendrier calculé."))

    private fun futures(prefix: String) {
        host { FuturesCompare2027(arms) }
        assertTrue(has("futures-river-base")); assertTrue(has("futures-river-alt")); assertTrue(has("futures-legend"))
        assertTrue(has("futures-divergence-removed")); assertTrue(has("futures-divergence-added")); assertTrue(has("futures-divergence-goal"))
        capture("$prefix-03-avenirs-compares")
        compose.onNodeWithTag("futures-arm-conflit").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle()
        assertTrue(has("futures-alt-not-computable")); assertTrue(has("futures-divergence-refused"))
        capture("$prefix-04-avenir-non-calculable")
    }

    private fun atlas(prefix: String) {
        val segs = listOf(RibbonSegment("s0", 0.0, 1200.0, 1200.0, 0.0, 380, 1.5, emptyList()), RibbonSegment("s1", 1200.0, 2600.0, 1350.0, 0.0, 520, 7.5, emptyList()),
            RibbonSegment("s2", 2600.0, 3400.0, 300.0, 0.0, 120, 4.0, emptyList()), RibbonSegment("s3", 3400.0, 4300.0, 0.0, 0.0, null, null, listOf("Trou de temps entre deux points acceptés")),
            RibbonSegment("s4", 4300.0, 5000.0, 0.0, 0.0, null, -6.0, emptyList()))
        host {
            TerrainRibbon2027(AtlasReading("Boucle synthétique", 5000.0, FollowVerdict.NOT_THE_SAME, 2850.0, 0.0, null, segs,
                listOf("Trou de temps entre deux points acceptés : l'intervalle n'est pas rempli."),
                GhostMark(GhostKind.TIME_DELTA, 2100.0, -14, "Écart entre deux heures enregistrées sur le même chemin.", "la sortie de référence")))
            TerrainRibbon2027(AtlasReading("Aller-retour synthétique", 3000.0, FollowVerdict.INSUFFICIENT, 0.0, 0.0, null,
                listOf(RibbonSegment("t0", 0.0, 3000.0, 0.0, 0.0, null, null, listOf("Moins de deux points précis sur le tracé"))),
                listOf("Moins de deux points précis sur le tracé : suivi indécidable."),
                GhostMark(GhostKind.GPS_INTERRUPT, null, null, "Interruption GPS enregistrée. Le fantôme s'arrête, il ne reconstruit pas la trace.", "la sortie de référence")))
        }
        assertTrue(has("terrain-ghost-time_delta")); assertTrue(has("terrain-ghost-gps_interrupt"))
        compose.onNodeWithTag("terrain-segment-s3").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); compose.waitForIdle()
        compose.onNodeWithText("○ Trou de temps entre deux points acceptés", useUnmergedTree = true).assertExists()
        capture("$prefix-05-atlas-ruban")
    }

    @Test fun actionsLight() = actions("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h1600dp-night") fun actionsDark() = actions("sombre")
    @Test @Config(fontScale = 2f) fun actionsLarge() = actions("grand")
    @Test fun futuresLight() = futures("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h1600dp-night") fun futuresDark() = futures("sombre")
    @Test @Config(fontScale = 2f) fun futuresLarge() = futures("grand")
    @Test fun atlasLight() = atlas("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h1600dp-night") fun atlasDark() = atlas("sombre")
    @Test @Config(fontScale = 2f) fun atlasLarge() = atlas("grand")
}
