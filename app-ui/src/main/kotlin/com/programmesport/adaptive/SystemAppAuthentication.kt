package com.programmesport.adaptive

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

/** Android's native authentication only; no app PIN, web content, network or stored credential. */
internal class SystemAppAuthentication(
    private val activity: Activity,
    private val controller: AppLockController,
) {
    private var cancellation: CancellationSignal? = null

    fun request(action: LockAction) {
        val id = controller.begin(action) ?: return
        if (!activity.getSystemService(KeyguardManager::class.java).isDeviceSecure) {
            controller.error(
                id,
                "Configurez d’abord un code, schéma ou mot de passe de verrouillage dans les réglages du téléphone.",
            )
            return
        }
        val signal = CancellationSignal()
        cancellation = signal
        try {
            BiometricPrompt.Builder(activity)
                .setTitle("Programme Sport")
                .setSubtitle(
                    when (action) {
                        LockAction.ENABLE -> "Confirmer l’activation du verrouillage"
                        LockAction.DISABLE -> "Confirmer la désactivation du verrouillage"
                        LockAction.UNLOCK -> "Déverrouiller l’application"
                    }
                )
                .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                .build()
                .authenticate(
                    signal,
                    activity.mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(
                            result: BiometricPrompt.AuthenticationResult
                        ) {
                            controller.success(id)
                        }

                        override fun onAuthenticationError(
                            errorCode: Int,
                            errString: CharSequence,
                        ) {
                            controller.error(
                                id,
                                "Vérification interrompue ou indisponible. Vous pouvez réessayer avec le verrouillage du téléphone.",
                            )
                        }
                        // A non-matching fingerprint does not authenticate or terminate Android's
                        // prompt.
                    },
                )
        } catch (_: RuntimeException) {
            controller.error(
                id,
                "La vérification système est indisponible. Le verrou reste en place s’il était activé.",
            )
        }
    }

    fun cancel() {
        controller.cancel()
        cancellation?.cancel()
        cancellation = null
    }
}
