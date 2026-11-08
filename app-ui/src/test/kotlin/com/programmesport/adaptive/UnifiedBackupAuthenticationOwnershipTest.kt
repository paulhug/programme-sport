package com.programmesport.adaptive

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.SystemClock
import android.os.Looper
import com.programmesport.EncryptedBackup
import java.io.File
import java.security.MessageDigest
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBiometricPrompt
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.util.ReflectionHelpers

/** Native challenge ownership, with real ciphertext; archive format/merge tests live in the service suite. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class UnifiedBackupAuthenticationOwnershipTest {
    private fun cipher():Pair<File,String> {
        val chars="SYNTHETIC ownership phrase".toCharArray()
        val bytes=try {EncryptedBackup.encrypt("SYNTHETIC".toByteArray(),chars)} finally {chars.fill('\u0000')}
        val file=File.createTempFile("synthetic-backup-ownership-",".enc").apply {writeBytes(bytes)}
        val digest=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
        bytes.fill(0)
        return file to digest
    }
    private fun withHost(block:(UnifiedBackupHandoff,AppLockController,UnifiedBackupAuthentication)->Unit) {
        val activity=Robolectric.buildActivity(Activity::class.java).setup()
        val handoff=UnifiedBackupHandoff()
        val lock=AppLockController(true,{true},SystemClock::elapsedRealtime)
        val host=UnifiedBackupAuthentication(activity.get(),lock,handoff,{})
        try {
            shadowOf(activity.get().getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
            lock.visible();lock.success(requireNotNull(lock.begin(LockAction.UNLOCK)));host.visible()
            block(handoff,lock,host)
        } finally {host.cancel();handoff.close();activity.pause().stop().destroy()}
    }
    private fun nativeSuccess() {
        ShadowBiometricPrompt.authenticateCurrentSessionSuccessfully()
        shadowOf(Looper.getMainLooper()).idle()
    }
    private fun captureNativeSuccess():()->Unit {
        val session=ReflectionHelpers.getStaticField<Any>(ShadowBiometricPrompt::class.java,"currentAuthenticateSession")
        val callback=ReflectionHelpers.getField<BiometricPrompt.AuthenticationCallback>(session,"callback")
        val result=ReflectionHelpers.callInstanceMethod<BiometricPrompt.AuthenticationResult>(session,"getAuthenticationResult")
        return {callback.onAuthenticationSucceeded(result)}
    }
    private fun export(handoff:UnifiedBackupHandoff) {
        val (file,digest)=cipher()
        handoff.prepared(UnifiedPreparedExport(file,digest,UnifiedBackupScope.JOURNAL))
        val operation=requireNotNull(handoff.state.value).operation
        assertTrue(handoff.exportChoosing(operation))
        assertTrue(handoff.exportDestination(operation,Uri.parse("content://synthetic.destination/$operation")))
    }
    @Test fun replacingTheCipherAndDestinationWhileNativeAuthenticationIsPendingRejectsItsOldCallback()=withHost {handoff,lock,host ->
        export(handoff);assertTrue(host.request())
        export(handoff)
        nativeSuccess()
        assertNull(handoff.state.value?.proof)
        assertNull(handoff.consumeProof(lock.authorizationGeneration))
        assertTrue("An unrelated preparation cannot unlock through the old challenge",lock.state.value.locked)
    }
    @Test fun cancellationRejectsTheOldNativeCallbackEvenWhenItsCipherStillExists()=withHost {handoff,lock,host ->
        export(handoff);assertTrue(host.request());val lateSuccess=captureNativeSuccess();host.cancel()
        lateSuccess()
        assertNull(handoff.state.value?.proof)
        assertNull(handoff.consumeProof(lock.authorizationGeneration))
    }
    @Test fun anotherMasterUnlockCannotMakeAnOldBackupChallengeOwnTheCurrentRequest()=withHost {handoff,lock,host ->
        export(handoff);assertTrue(host.request())
        lock.cancel()
        lock.success(requireNotNull(lock.begin(LockAction.UNLOCK)))
        assertFalse(lock.state.value.locked)
        nativeSuccess()
        assertNull(handoff.state.value?.proof)
        assertNull(handoff.consumeProof(lock.authorizationGeneration))
    }
    @Test fun aFreshNativeExportProofIsConsumedExactlyOnce()=withHost {handoff,lock,host ->
        export(handoff);assertTrue(host.request())
        nativeSuccess()
        assertFalse(lock.state.value.locked)
        assertNotNull(handoff.consumeProof(lock.authorizationGeneration))
        assertNull(handoff.consumeProof(lock.authorizationGeneration))
    }
    @Test fun restoreReentryCanTakeThirtySecondsButCannotUseAnExpiredOrBackgroundedProof()=withHost {handoff,lock,host ->
        val (file,digest)=cipher()
        val operation=handoff.beginRestorePicker()
        assertTrue(handoff.pickedRestore(operation,Uri.parse("content://synthetic.restore/source")))
        assertTrue(handoff.captured(operation,UnifiedBackupSource(file,UnifiedArchiveKind.JOURNAL,digest)))
        assertTrue(handoff.reviewed(operation));assertTrue(host.request())
        nativeSuccess()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(30))
        assertTrue(handoff.hasProof(lock.authorizationGeneration))
        ShadowSystemClock.advanceBy(Duration.ofSeconds(31))
        assertNull(handoff.consumeProof(lock.authorizationGeneration))
        assertTrue(host.request());nativeSuccess()
        assertTrue(handoff.hasProof(lock.authorizationGeneration))
        handoff.stopped()
        assertNull(handoff.consumeProof(lock.authorizationGeneration))
    }
}
