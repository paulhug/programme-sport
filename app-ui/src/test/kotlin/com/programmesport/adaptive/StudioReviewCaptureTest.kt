package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Captures SYNTHÉTIQUES de revue du Studio réel (journal vide) : elles servent les constats, pas une preuve Galaxy. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class StudioReviewCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/studio")
    private fun vm() = ViewModelProvider(compose.activity)[AppModel::class.java]

    private fun dialogCapture(name: String) {
        compose.waitForIdle(); out.mkdirs()
        val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnIdle { view.draw(android.graphics.Canvas(bitmap)) }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tour(prefix: String) {
        compose.awaitOrDump("chargé", 20_000) { vm().state.value.loaded }
        compose.onNodeWithTag("find-feature").performClick()
        compose.onNodeWithText("Que cherchez-vous ?").performTextInput("composer")
        compose.awaitOrDump("Studio", 20_000) { compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        compose.awaitOrDump("builder", 20_000) { compose.onAllNodesWithText("Choisir. Doser. Assembler.").fetchSemanticsNodes().isNotEmpty() }
        dialogCapture("$prefix-01-haut")
        listOf("Intention de la séance", "Ajouter un mouvement", "Dose et exécution", "Matériel et charge").forEachIndexed { i, t ->
            val n = compose.onAllNodesWithText(t)
            if (n.fetchSemanticsNodes().isNotEmpty()) { n.onFirst().performScrollTo(); dialogCapture("$prefix-0${i + 2}-$i") }
        }
    }

    @Test fun normal() = tour("normal")
    @Test @Config(fontScale = 2f) fun large() = tour("grand")
}
