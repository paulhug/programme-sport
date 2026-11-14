package com.programmesport.adaptive

import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34, 35, 36],
    qualifiers = "fr-rFR-w411dp-h891dp",
    application = TestSportApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiagnosticsJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** Voir UiJourneyTest.openFromMore : « Profil » n'est plus un onglet depuis la 0.34. */
    private fun openSurface(id: String) { compose.openProductDestination(id) }


    @Test
    fun reportIsOpenedFromProfileCopiedOnlyByChoiceAndNeverIncludesTheJournal() {
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
        compose.repositoryFixture { model.repo.reset() }
        clipboard.clearPrimaryClip()
        try {
            val now = System.currentTimeMillis()
            val privateFact =
                Observation(
                    id = "private-health-note",
                    metric = "weight",
                    value = 75.66,
                    unit = "kg",
                    at = now,
                    zone = "UTC",
                    source = Source(Origin.MANUAL, "private-source-name", at = now),
                )
            compose.repositoryFixture {
                model.repo.put(
                    "observation",
                    privateFact.id,
                    Codec.json.encodeToString(privateFact),
                )
            }
            compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
            compose.waitUntil(15000) {
                compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() &&
                    model.state.value.loaded
            }
            // Editorial lives outside the ordinary dashboard snapshot. Finish its two
            // automatic selections before measuring an otherwise read-only report.
            val context = compose.activity.applicationContext
            compose.repositoryFixture {
                TodayEditorial.load(context, model.repo, java.time.LocalDate.now())
            }
            val before = compose.repositoryFixture { model.repo.backup().entries }
            openSurface("profile")
            compose.onNodeWithText("Informations de diagnostic").performScrollTo().performClick()
            compose.onAllNodesWithText("Analyse impossible à terminer :",substring=true).assertCountEquals(0)
            compose.waitUntil(15000) {compose.onAllNodesWithTag("diagnostics-expand").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("diagnostics-expand").performScrollTo().performClick()
            compose.waitUntil(15000) {
                compose.onAllNodesWithTag("diagnostics-report").fetchSemanticsNodes().isNotEmpty()
            }
            val text =
                compose
                    .onNodeWithTag("diagnostics-report")
                    .fetchSemanticsNode()
                    .config[SemanticsProperties.Text]
                    .joinToString("") { it.text }
            assertTrue(text.contains("Play Protect : résultat non accessible"))
            assertTrue(text.contains("Révision source : ${BuildConfig.SOURCE_REVISION}"))
            assertTrue(text.contains("Construction de recette : ${BuildConfig.RECIPE_RUN}"))
            assertTrue(text.contains("MapView (processus local) : créations="))
            assertFalse(text.contains("75.66"))
            assertFalse(text.contains("private-health-note"))
            assertFalse(text.contains("private-source-name"))
            assertFalse(clipboard.hasPrimaryClip())
            val file =
                File("build/screenshots/38-diagnostic-api${android.os.Build.VERSION.SDK_INT}.png")
            file.parentFile!!.mkdirs()
            val bitmap = compose.runOnIdle {
                val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                    view.draw(android.graphics.Canvas(it))
                }
            }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            compose.onNodeWithTag("diagnostics-copy").performScrollTo().performClick()
            assertEquals(text, clipboard.primaryClip!!.getItemAt(0).text.toString())
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithText("Ton application, tes repères, tes données.").assertExists()
            assertEquals(before, compose.repositoryFixture { model.repo.backup().entries })
        } finally {
            clipboard.clearPrimaryClip()
            compose.repositoryFixture { model.repo.reset() }
        }
    }
}
