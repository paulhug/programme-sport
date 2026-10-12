package com.programmesport.adaptive

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.health.connect.client.HealthConnectClient
import androidx.test.core.app.ApplicationProvider
import com.programmesport.AndroidHealthGateway
import com.programmesport.HealthAvailability
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35, 36], application = TestSportApplication::class)
class DiagnosticsSurfaceTest {
    @Test
    @Suppress("DEPRECATION") // Robolectric does not shadow the ComponentInfoFlags overload.
    fun legacyCallbackIsRemovedAndOnlyProtectedPrivacyEntryRemains() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        assertThrows(PackageManager.NameNotFoundException::class.java) {
            pm.getServiceInfo(
                ComponentName(
                    context.packageName,
                    "androidx.health.platform.client.impl.sdkservice.HealthDataSdkService",
                ),
                0,
            )
        }
        val privacy =
            pm.getActivityInfo(
                ComponentName(context, HealthPrivacyActivity::class.java),
                0,
            )
        assertFalse(privacy.exported)
        val alias =
            pm.getActivityInfo(
                ComponentName(
                    context.packageName,
                    "com.programmesport.adaptive.ViewHealthPermissionsActivity",
                ),
                0,
            )
        assertTrue(alias.exported)
        assertEquals("android.permission.START_VIEW_PERMISSION_USAGE", alias.permission)
        assertEquals(privacy.name, alias.targetActivity)
    }

    @Test
    fun missingFrameworkModuleKeepsManualFallbackWithoutRequiringALegacyProvider() = runBlocking<Unit> {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val unavailable =
            object : ContextWrapper(base) {
                override fun getSystemService(name: String): Any? =
                    if (name == Context.HEALTHCONNECT_SERVICE) null
                    else super.getSystemService(name)
            }
        assertEquals(
            HealthConnectClient.SDK_UNAVAILABLE,
            HealthConnectClient.getSdkStatus(unavailable),
        )
        assertEquals(
            HealthAvailability.UNAVAILABLE,
            AndroidHealthGateway(unavailable).access().availability,
        )
        assertThrows(UnsupportedOperationException::class.java) {
            HealthConnectClient.getOrCreate(unavailable)
        }
    }

    @Test
    fun diagnosticsReportUnknownApkEvidenceWithoutInventingACertificateOrVerdict() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val details = appDiagnostics(context)
        assertEquals(context.packageName, details.rows.toMap()["Application"])
        assertEquals("Diagnostic labels must remain unique", details.rows.size, details.rows.map { it.first }.distinct().size)
        assertEquals(BuildConfig.SOURCE_REVISION, details.rows.toMap()["Révision source"])
        assertEquals(BuildConfig.RECIPE_RUN, details.rows.toMap()["Construction de recette"])
        assertEquals(com.programmesport.Versions.DB.toString(), details.rows.toMap()["Schéma journal attendu"])
        assertTrue(details.rows.toMap().getValue("Modèle appareil").isNotBlank())
        assertTrue(details.rows.toMap().getValue("MapView (processus local)").matches(Regex("créations=[0-9]+ ; destructions=[0-9]+")))
        assertTrue(details.rows.toMap().getValue("Health Connect sur cet appareil").isNotBlank())
        assertTrue(details.rows.toMap().getValue("Samsung Health direct").contains(
            if (BuildConfig.SAMSUNG_HEALTH_SDK) "permissions et lecture à vérifier" else "SDK absent"))
        assertTrue(details.rows.toMap().getValue("Strava").contains("Non configuré"))
        assertTrue(details.rows.toMap().getValue("Pack de contenu actif").contains("empreinte valide"))
        assertTrue(details.rows.toMap().getValue("Pack distant").contains("repli"))
        assertTrue(details.report().contains("Play Protect : résultat non accessible"))
        assertFalse(
            details
                .report()
                .contains("df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f")
        )
        assertFalse(details.report().contains("programme-sport-health-sync-v1"))
    }

    @Test
    @Config(sdk = [36])
    fun apkDigestUsesActualBytesAndRejectsAnOverLimitInput() {
        val abc = "abc".toByteArray()
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            abc.inputStream().use { boundedSha256(it, 3) },
        )
        assertThrows(IllegalArgumentException::class.java) {
            abc.inputStream().use { boundedSha256(it, 2) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            abc.inputStream().use { boundedSha256(it, 0) }
        }
    }
}
