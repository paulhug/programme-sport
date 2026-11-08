package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.mlkit.genai.common.FeatureStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class NanoPreparationJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun androidGateRequiresWifiAndValidationRatherThanMobileOrThePhoneName() = runBlocking {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
        val shadow = org.robolectric.Shadows.shadowOf(cm)
        @Suppress("DEPRECATION")
        fun network(wifi: Boolean, validated: Boolean) {
            shadow.setActiveNetworkInfo(org.robolectric.shadows.ShadowNetworkInfo.newInstance(
                android.net.NetworkInfo.DetailedState.CONNECTED,
                if (wifi) android.net.ConnectivityManager.TYPE_WIFI else android.net.ConnectivityManager.TYPE_MOBILE, 0, true, true))
            val caps = android.net.NetworkCapabilities()
            org.robolectric.Shadows.shadowOf(caps).addTransportType(if (wifi) android.net.NetworkCapabilities.TRANSPORT_WIFI else android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
            org.robolectric.Shadows.shadowOf(caps).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if (validated) org.robolectric.Shadows.shadowOf(caps).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            shadow.setNetworkCapabilities(cm.activeNetwork, caps)
        }
        network(false, true); assertFalse(nanoPreparationWifi(app).first())
        network(true, false); assertFalse(nanoPreparationWifi(app).first())
        network(true, true); assertTrue(nanoPreparationWifi(app).first())
    }

    @Test fun settingsRequireAUserActionAndWifiThenShowProgressAndRealAvailability() {
        var status = FeatureStatus.DOWNLOADABLE
        var downloads = 0
        var generateCalls = 0
        val finish = CompletableDeferred<Unit>()
        val backend = NanoAssistant { object : NanoEngine {
            override suspend fun status() = status
            override suspend fun name() = "synthetic"
            override suspend fun countTokens(prompt: String) = 1
            override suspend fun tokenLimit() = 4096
            override suspend fun generate(prompt: String, outputTokens: Int, chunk: (String) -> Unit) { generateCalls++ }
            override suspend fun download(progress: (Long, Long?) -> Unit) {
                downloads++; progress(2_000_000, 4_000_000); finish.await(); status = FeatureStatus.AVAILABLE
            }
            override fun close() {}
        } }
        val wifi = MutableStateFlow(false)
        compose.setContent { MaterialTheme { NanoSettingsPanel(backend, wifi) } }
        compose.onNodeWithTag("nano-prepare").assertDoesNotExist()
        compose.onNodeWithTag("nano-check").performClick()
        compose.onNodeWithTag("nano-prepare").assertIsEnabled().performClick()
        compose.onNodeWithTag("nano-preparation-error").assertExists()
        compose.runOnIdle { assertEquals(0, downloads); wifi.value = true }
        compose.onNodeWithTag("nano-prepare").performClick()
        compose.onNodeWithTag("nano-progress").assertExists()
        compose.onNodeWithTag("nano-availability").assertTextEquals("Installation en cours")
        compose.onNodeWithText("2 / 4 Mo reçus").assertExists()
        compose.runOnIdle { assertEquals(1, downloads); finish.complete(Unit) }
        compose.onNodeWithTag("nano-progress").assertDoesNotExist()
        compose.onNodeWithTag("nano-prepare").assertDoesNotExist()
        compose.onNodeWithTag("nano-availability").assertTextEquals("Disponible")
        compose.runOnIdle { assertEquals(0, generateCalls) }
    }
}
