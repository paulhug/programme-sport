package com.programmesport.adaptive

import android.os.Build
import android.os.Bundle
import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.ContentPack
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Local synthetic fixture only. No AppModel, Health/GPS request, external account or persisted user fixture. */
@RunWith(AndroidJUnit4::class)
class SharedLabDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Before fun verifySourceBeforeScenario() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        check(instrumentation.targetContext.packageName == "com.programmesport.adaptive.debug")
        val expected = InstrumentationRegistry.getArguments().getString("labExpectedSource")
        check(expected != null && expected.matches(Regex("[0-9a-f]{40}")))
        check(BuildConfig.SOURCE_REVISION == expected) { "Lab source mismatch" }
        check(Build.VERSION.SDK_INT == 35) { "This recipe targets Android 15" }
        instrumentation.sendStatus(2, Bundle().apply { putString("lab_source", BuildConfig.SOURCE_REVISION); putString("lab_samsung", BuildConfig.SAMSUNG_HEALTH_SDK.toString()) })
    }

    @Test fun sourceIdentity() {
        assertTrue(BuildConfig.DEBUG)
        assertEquals("com.programmesport.adaptive.debug", BuildConfig.APPLICATION_ID)
    }

    @Test fun rowGuide() = guide("bar_row", "row-guide")
    @Test fun rdlGuide() = guide("bar_rdl", "rdl-guide")

    private fun guide(id: String, receiptId: String) {
        val pack = ContentPack.load()
        val exercise = pack.exercises.first { it.id == id }
        // On Android a broken SHA-linked review chain can silently fall back to NONE.
        // Refuse that state immediately instead of waiting 20 seconds for a canvas absent by design.
        assertEquals("Expected admitted guide for $id", IllustrationKind.GUIDE, ExerciseIllustration2027.kind(id))
        var returned = false
        compose.setContent {
            MaterialTheme {
                ExerciseDetailScreen(exercise, "Laboratoire — données synthétiques", pack = pack, onBack = { returned = true })
            }
        }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().isNotEmpty() }
        val first = compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config.toString()
        compose.onNodeWithTag("exercise-explorer-next").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config.toString() != first }
        compose.onNodeWithTag("m3d-toggle").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("m3d-canvas").fetchSemanticsNodes().isNotEmpty() }
        val canvas = compose.onNodeWithTag("m3d-canvas").performScrollTo()
        // Capture this test-owned Compose canvas only, never the display, notification shade or another app.
        val image = canvas.captureToImage().asAndroidBitmap()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.cacheDir, "shared-lab-$receiptId.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.onNodeWithTag("m3d-reading-elbow").performScrollTo().assertExists()
        compose.onNodeWithTag("m3d-toggle").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("m3d-canvas").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("return-from-exercise").performClick()
        assertTrue(returned)
    }
}
