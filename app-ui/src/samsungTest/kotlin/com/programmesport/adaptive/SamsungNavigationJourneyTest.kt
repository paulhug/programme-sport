package com.programmesport.adaptive

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** UI regression from the Galaxy photos. Empty test repository and synthetic dates only.
 * Uses the real Activity/navigation and native rendering, not a standalone Samsung page.
 * Samsung Health is absent: this proves the UI journey, never a real Samsung data read. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class,
    shadows=[ShadowUpgradeHealthDataFiles::class, ShadowUpgradeArchiveFiles::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SamsungNavigationJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // The normal Samsung surface now opens its real archive index before the form.
    // Reuse the existing synthetic SQLite/archive seams; SQLCipher JNI is not a JVM service.
    @Before fun emptyHealthArchives() {SamsungUpgradeFixture.reset();SamsungUpgradeFixture.count=0}
    @After fun closeHealthArchives() {
        try {compose.activityRule.scenario.close()} finally {SamsungUpgradeFixture.reset()}
    }


    private fun ready() {
        compose.awaitTodayAfterOptionalWelcome()
        // Observe the Activity's rendered state. A separately requested ViewModel can be
        // unsubscribed under Robolectric while Compose's actual model is already loaded.
        // TestSportApplication provides a fresh in-memory database; no test writes to it.
        try {
            compose.waitUntil(20_000) {
                compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError(compose.onRoot().printToString(), e)
        }
        compose.onNodeWithTag("nav-today").performClick()
        compose.onNodeWithTag("today-2027").assertExists()
    }

    private fun openSync() {
        compose.openProductDestination("sync")
        compose.onNodeWithText("Ton historique, relié à ses origines.", substring = true).assertExists()
        val advanced=compose.onNodeWithTag("health-sync-advanced").performScrollTo()
        if(advanced.fetchSemanticsNode().config[SemanticsProperties.ToggleableState]==ToggleableState.Off) advanced.performClick()
        advanced.assertIsOn()
    }

    private fun openSamsung() {
        compose.onNodeWithText("Samsung Health").performScrollTo().performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasText("Importer / choisir la période") and isEnabled()).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Mettre en pause").fetchSemanticsNodes().isEmpty()
        }
        if(compose.onAllNodesWithText("Du (AAAA-MM-JJ)").fetchSemanticsNodes().isEmpty())
            compose.onNodeWithText("Importer / choisir la période").performScrollTo().performClick()
        compose.awaitOrDump("the real Samsung period and permission controls are ready",15_000) {
            compose.onAllNodes(hasText("Tout autoriser") and isEnabled()).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Arrêter la synchronisation").fetchSemanticsNodes().isEmpty()
        }
        compose.todaySurfaceNodes().assertCountEquals(0)
        compose.onAllNodesWithText("Voir la séance complète").assertCountEquals(0)
        compose.onAllNodesWithText("Ton historique, relié à ses origines.", substring = true).assertCountEquals(0)
        compose.onAllNodes(isRoot()).assertCountEquals(1)
        compose.onNodeWithTag("nav-today").assertIsNotSelected()
    }

    private fun reachable(label: String): SemanticsNodeInteraction {
        val node = compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val page = compose.onNodeWithTag("sync-page").fetchSemanticsNode().boundsInRoot
        val navigation = compose.onNodeWithTag("primary-navigation").fetchSemanticsNode().boundsInRoot
        assertTrue("$label clipped by the page: $bounds / $page", bounds.top >= page.top && bounds.bottom <= page.bottom)
        assertTrue("$label overlaps navigation", bounds.bottom <= navigation.top)
        assertTrue("$label clipped horizontally", bounds.left >= page.left && bounds.right <= page.right)
        return node
    }

    private fun screenshot(name: String) {
        val file = File("build/screenshots/samsung-ui-$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun journey(name: String) {
        ready()
        openSync()
        openSamsung()
        reachable("Données Samsung Health")
        screenshot("$name-top")
        val familyChoice=compose.onNodeWithText("Mesures à autoriser · 35 familles").performScrollTo()
        familyChoice.performClick()
        compose.onNodeWithTag("samsung-import-family-RECORD:ENERGY_SCORE").performScrollTo().assertIsOn().performClick().assertIsOff()
        compose.onNodeWithTag("samsung-import-family-RECORD:ENERGY_SCORE").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("Mesures à autoriser · 35 familles").performScrollTo().performClick()
        reachable("Du (AAAA-MM-JJ)").performTextReplacement("2026-09-20")
        reachable("Jusqu’au (exclu, AAAA-MM-JJ)").performTextReplacement("2026-09-27")
        compose.onNodeWithTag("samsung-import-gps").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithTag("samsung-import-gps").performClick().assertIsOff()
        reachable("Tout autoriser").assertIsEnabled()
        reachable("Lire toute la période").assertIsEnabled()
        screenshot("$name-actions")
        reachable("Mes données").performClick()
        reachable("0 épisodes sur la période · 0 activités · 0 sommeils")
        screenshot("$name-bottom")
        reachable("Sources et imports").performClick()
        reachable("Importer / choisir la période").performClick()
        // A real touch reaches the read action. Invalid fixture dates stop locally,
        // before constructing the SDK transport or requesting any health data.
        reachable("Du (AAAA-MM-JJ)").performTextReplacement("invalid-test-date")
        reachable("Lire toute la période").performTouchInput { click() }
        compose.onNodeWithText("Lecture indisponible. Vérifie les dates, les autorisations et Samsung Health.", substring = true).assertExists()
        reachable("Lire toute la période").assertIsEnabled()
        reachable("Retour").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Ton historique, relié à ses origines.",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ton historique, relié à ses origines.", substring = true).assertExists()
        compose.onAllNodesWithText("Tout autoriser").assertCountEquals(0)
        openSamsung()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Ton historique, relié à ses origines.", substring = true).assertExists()
        compose.onNodeWithText("Importer une activité").performScrollTo().performClick()
        compose.todaySurfaceNodes().assertCountEquals(0)
        reachable("Choisir un fichier TCX").assertIsEnabled()
        screenshot("$name-tcx")
        reachable("Retour").performClick()
        compose.onNodeWithText("Ton historique, relié à ses origines.", substring = true).assertExists()
        openSamsung()
        compose.onNodeWithTag("nav-today").performClick()
        compose.onNodeWithTag("today-2027").assertExists()
        compose.onAllNodesWithText("Tout autoriser").assertCountEquals(0)
        openSync()
        openSamsung()
    }

    @Test fun phoneJourney() = journey("411x891")

    @Test @Config(qualifiers = "fr-rFR-w360dp-h640dp")
    fun compactPhoneJourney() = journey("360x640")

    @Test @Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp")
    fun compactPhoneWithLargerText() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        try { journey("360x640-font130-api34") }
        finally { org.robolectric.RuntimeEnvironment.setFontScale(1f) }
    }

    @Test fun keyboardInsetsKeepDateAndReadControlsReachable() {
        ready()
        openSync()
        openSamsung()
        fun applyInsets(ime: Int) = compose.runOnIdle {
            val content = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 32))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, ime))
                .setVisible(WindowInsetsCompat.Type.ime(), ime > 0).build()
            ViewCompat.dispatchApplyWindowInsets(content.getChildAt(0), insets)
        }
        applyInsets(0)
        val before = compose.onNodeWithTag("sync-page").fetchSemanticsNode().boundsInRoot
        assertTrue("Page must be below the status bar and toolbar", before.top >= 72f)
        reachable("Du (AAAA-MM-JJ)").performClick()
        // Explicit synthetic IME inset: Robolectric has no physical keyboard/service UI.
        applyInsets(360)
        reachable("Du (AAAA-MM-JJ)").performTextReplacement("2026-09-20")
        reachable("Lire toute la période").assertIsEnabled()
        val after = compose.onNodeWithTag("sync-page").fetchSemanticsNode().boundsInRoot
        assertTrue("IME must reduce the usable page height", after.height < before.height)
        assertTrue("Page must stop above the IME", after.bottom <= compose.onRoot().fetchSemanticsNode().boundsInRoot.bottom - 360)
        screenshot("keyboard-insets")
    }
}
