package com.programmesport.adaptive

import android.app.NotificationManager
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.programmesport.nav.CourseCues
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Vibrations du guidage (décision du propriétaire, 18/10/2026) : poche/écran éteint → vibreur ; préférence, silencieux et NPD respectés. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AndroidGuidanceOutputTest {
    private val app get() = ApplicationProvider.getApplicationContext<TestSportApplication>()
    private fun recorder(): Pair<AndroidGuidanceOutput, ArrayList<CourseCues.Haptic>> { val c = ArrayList<CourseCues.Haptic>(); return AndroidGuidanceOutput(app) { c += it } to c }

    @Test fun withoutAVisibleViewTheVibratorIsUsedAndTheGuidancePreferenceSilencesItIndependentlyOfVoice() {
        val (out, calls) = recorder()
        out.haptic(CourseCues.Haptic.WARN)
        assertEquals(listOf(CourseCues.Haptic.WARN), calls)
        out.hapticsAllowed = false
        out.haptic(CourseCues.Haptic.TICK)
        assertEquals("le réglage haptique de l'interface ne coupe pas les vibrations de poche", 2, calls.size)
        out.vibrationAllowed = false
        out.haptic(CourseCues.Haptic.ARRIVE)
        assertEquals("préférence « Vibrations du guidage » coupée : rien", 2, calls.size)
    }

    @Test fun doNotDisturbAndSilentModeAreHonoured() {
        val (out, calls) = recorder()
        val nm = app.getSystemService(NotificationManager::class.java)
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        out.haptic(CourseCues.Haptic.WARN)
        assertTrue("Ne pas déranger : aucune vibration", calls.isEmpty())
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        val am = app.getSystemService(AudioManager::class.java)
        am.ringerMode = AudioManager.RINGER_MODE_SILENT
        out.haptic(CourseCues.Haptic.WARN)
        assertTrue("mode silencieux : aucune vibration", calls.isEmpty())
        am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        out.haptic(CourseCues.Haptic.WARN)
        assertEquals(listOf(CourseCues.Haptic.WARN), calls)
    }

    @Test fun aVisibleViewUsesViewHapticsNotTheVibrator() {
        val (out, calls) = recorder()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        out.attach(activity.window.decorView)
        out.haptic(CourseCues.Haptic.CONFIRM)
        assertTrue("vue visible, écran allumé : retour haptique de vue", calls.isEmpty())
        out.attach(null)
        out.haptic(CourseCues.Haptic.CONFIRM)
        assertEquals(listOf(CourseCues.Haptic.CONFIRM), calls)
    }

    @Test fun waveformsAreBriefDistinctAndNeverRepeat() {
        val forms = CourseCues.Haptic.entries.map { AndroidGuidanceOutput.timingsFor(it).toList() }
        assertEquals(forms.size, forms.distinct().size)
        forms.forEach { assertTrue("brève : $it", it.sum() <= 1_400) }
        CourseCues.Haptic.entries.forEach { AndroidGuidanceOutput.effectFor(it) } // index de répétition -1 : rejeté sinon par l'API si invalide
    }

    @Test fun theRealVibratorPathVibratesStopCancelsAndTheManifestDeclaresVibrate() {
        val vibrator: Vibrator = app.getSystemService(VibratorManager::class.java).defaultVibrator
        shadowOf(vibrator).setHasVibrator(true)
        val out = AndroidGuidanceOutput(app)
        out.haptic(CourseCues.Haptic.ARRIVE)
        assertTrue(shadowOf(vibrator).isVibrating)
        out.silence()
        assertFalse("arrêt du guidage : vibration annulée", shadowOf(vibrator).isVibrating)
        out.haptic(CourseCues.Haptic.WARN); out.pause()
        assertFalse("pause : vibration en cours interrompue", shadowOf(vibrator).isVibrating)
        val requested = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toList()
        assertTrue(requested.contains(android.Manifest.permission.VIBRATE))
    }
}
