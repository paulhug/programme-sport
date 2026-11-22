package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34, 35, 36],
    application = TestSportApplication::class,
    qualifiers = "fr-rFR-w411dp-h891dp",
)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class HealthAutoJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun automaticAndBackgroundConsentAreSeparateAndHoursAreValidated() {
        val state = mutableStateOf(HealthAutoState())
        var saves = 0
        var permissionRequests = 0
        compose.setContent {
            MaterialTheme {
                HealthAutoContent(
                    state.value,
                    HealthAccess(
                        HealthAvailability.AVAILABLE,
                        setOf(HealthCategory.WEIGHT),
                        true,
                        false,
                    ),
                    null,
                    {},
                    save = {
                        saves++
                        state.value =
                            state.value.copy(
                                generation = "saved-$saves",
                                config = it,
                                status =
                                    if (it.enabled) HealthAutoStatus.READY
                                    else HealthAutoStatus.DISABLED,
                            )
                    },
                    authorizeBackground = { permissionRequests++ },
                    synchronize = {},
                )
            }
        }
        compose.onNodeWithTag("auto-enabled").assertIsOff()
        compose.onNodeWithTag("auto-advanced").performScrollTo().performClick()
        compose.onNodeWithTag("auto-background").performScrollTo().assertIsOff()
        assertEquals(0, permissionRequests)
        assertEquals(0, saves)
        compose.onNodeWithTag("auto-enabled").performScrollTo().performClick()
        assertEquals(1, saves)
        compose.onNodeWithTag("auto-category-WEIGHT").performScrollTo().performClick()
        compose.onNodeWithTag("auto-first").performScrollTo().performTextReplacement("25:99")
        compose.onNodeWithTag("auto-save").performScrollTo().performClick()
        assertEquals(1, saves)
        compose.onNodeWithTag("auto-first").performScrollTo().performTextReplacement("16:30")
        compose.onNodeWithTag("auto-save").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(state.value.config.enabled)
        assertFalse(state.value.config.background)
        assertEquals(listOf("16:30", "23:00"), state.value.config.windows)
        assertEquals(0, permissionRequests)
        compose.onNodeWithTag("auto-background").performScrollTo().performClick()
        compose.onNodeWithTag("auto-save").performScrollTo().performClick()
        compose
            .onNodeWithText("Autoriser la lecture en arrière-plan")
            .performScrollTo()
            .performClick()
        assertEquals(1, permissionRequests)
        compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
        compose.onNodeWithTag("health-auto-status").performScrollTo()
        capture("top")
        compose.onNodeWithTag("auto-save").performScrollTo()
        capture("hours")
        compose
            .onNodeWithText("Désactiver les lectures automatiques")
            .performScrollTo()
            .performClick()
        compose.waitForIdle()
        assertFalse(state.value.config.enabled)
        assertFalse(state.value.config.background)
    }

    private fun capture(part: String) {
        val file =
            java.io.File(
                "build/screenshots/39-health-auto-$part-api${android.os.Build.VERSION.SDK_INT}.png"
            )
        file.parentFile!!.mkdirs()
        val bitmap = compose.runOnIdle {
            val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
            android.graphics.Bitmap.createBitmap(
                    view.width,
                    view.height,
                    android.graphics.Bitmap.Config.ARGB_8888,
                )
                .also { view.draw(android.graphics.Canvas(it)) }
        }
        file.outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}
