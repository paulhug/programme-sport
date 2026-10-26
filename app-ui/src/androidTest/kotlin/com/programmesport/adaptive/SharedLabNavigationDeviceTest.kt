package com.programmesport.adaptive

import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.EncryptedDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/**
 * Physical-device smoke test of the actual Experience navigation.
 *
 * Runs only on a freshly installed, disposable Debug application. It neither
 * resets an existing journal nor touches Health, GPS, accounts or user files.
 * The lab controller captures no global display image for this scenario.
 */
@RunWith(AndroidJUnit4::class)
class SharedLabNavigationDeviceTest {
    // Outer rule: reject wrong source or an existing journal before MainActivity launches.
    @get:Rule(order = 0)
    val sourceGate = object : ExternalResource() {
        override fun before() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val target = instrumentation.targetContext
            val expected = InstrumentationRegistry.getArguments().getString("labExpectedSource")
            check(target.packageName == "com.programmesport.adaptive.debug")
            check(BuildConfig.DEBUG && BuildConfig.APPLICATION_ID == target.packageName)
            check(expected != null && expected.matches(Regex("[0-9a-f]{40}")))
            check(BuildConfig.SOURCE_REVISION == expected) { "Lab source mismatch" }
            check(Build.VERSION.SDK_INT == 35) { "Only S21+ Android 15 is approved" }
            check(!target.getDatabasePath(EncryptedDatabase.NAME).exists()) {
                "Existing debug journal; a fresh disposable installation is required"
            }
            instrumentation.sendStatus(2, Bundle().apply {
                putString("lab_source", BuildConfig.SOURCE_REVISION)
                putString("lab_samsung", BuildConfig.SAMSUNG_HEALTH_SDK.toString())
            })
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun awaitTag(tag: String) {
        compose.waitUntil(45_000) {
            compose.onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun settingsSystemBack() {
        // Actual MainActivity and navigation graph, not an invented BackHandler fixture.
        awaitTag("today-2027")
        compose.onNodeWithTag("top-settings").performClick()
        awaitTag("settings-local-ai")
        compose.onNodeWithTag("today-2027", useUnmergedTree = true).assertDoesNotExist()

        // Real Android BACK input path on the connected device; no shell / ADB command.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)

        awaitTag("today-2027")
        compose.onNodeWithTag("settings-local-ai", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("top-settings").assertExists()
    }
}
