package com.programmesport.adaptive

import androidx.compose.runtime.*
import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock

/** Independent of chat and optional app lock. Callback is held only by trusted UI code. */
internal class ProtectedActionAuthentication(private val activity: Activity?, private val failure: (String)->Unit) {
    private var cancellation: CancellationSignal?=null
    private var generation=0L
    private var visible=false
    private var proofAt: Long?=null
    private var pending: Triple<String,Long,()->Unit>?=null
    fun visible() {
        visible=true
        pending?.let { queued ->
            pending=null
            if(SystemClock.elapsedRealtime()-queued.second in 0..5000) request(queued.first,queued.third)
            else failure("Confirmation expirée. Relancez l’action.")
        }
        proofAt?.let {
            if(SystemClock.elapsedRealtime()-it in 0..5000) finish()
            else { cancel();failure("Confirmation expirée. Relancez l’action.") }
        }
    }
    fun hidden() {visible=false}
    private fun finish() {
        if(activity==null || !visible || activity.isFinishing || activity.isDestroyed) return
        val callback=action
        action=null;proofAt=null;cancellation=null;generation++
        callback?.invoke()
    }
    private var action: (() -> Unit)?=null
    fun request(label: String, confirmed: () -> Unit) {
        cancel()
        if(activity==null || activity.isFinishing || activity.isDestroyed) {
            failure("Revenez dans l’application pour confirmer cette action.");return
        }
        if(!visible) {pending=Triple(label,SystemClock.elapsedRealtime(),confirmed);return}
        if(!activity.getSystemService(KeyguardManager::class.java).isDeviceSecure) {
            failure("Configurez un verrouillage système Android pour autoriser cette action sensible.")
            return
        }
        val request=++generation
        val issued=SystemClock.elapsedRealtime()
        action=confirmed
        val signal=CancellationSignal();cancellation=signal
        try {
            BiometricPrompt.Builder(activity).setTitle("Confirmer l’action sensible")
                .setSubtitle(label).setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL).build()
                .authenticate(signal,activity.mainExecutor,object:BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult) {
                        if(request!=generation) return
                        if(SystemClock.elapsedRealtime()-issued in 0..60000) {
                            proofAt=SystemClock.elapsedRealtime()
                            if(visible) finish()
                        } else { cancel();failure("Confirmation expirée. Relancez l’action.") }
                    }
                    override fun onAuthenticationError(errorCode:Int,errString:CharSequence) {
                        if(request!=generation) return
                        action=null;proofAt=null;cancellation=null;generation++
                        failure("Action non effectuée : vérification système annulée ou indisponible.")
                    }
                })
        } catch(_:RuntimeException) {
            cancel();failure("Action non effectuée : vérification système indisponible.")
        }
    }
    fun cancel() {generation++;action=null;proofAt=null;pending=null;cancellation?.cancel();cancellation=null}
}

@Composable
internal fun rememberProtectedAction(failure:(String)->Unit):ProtectedActionAuthentication {
    val context=androidx.compose.ui.platform.LocalContext.current
    val activity=remember(context) {
        generateSequence(context) {(it as? android.content.ContextWrapper)?.baseContext}
            .filterIsInstance<Activity>().firstOrNull()
    }
    val latestFailure by rememberUpdatedState(failure)
    val authentication=remember(activity) {ProtectedActionAuthentication(activity) {latestFailure(it)}}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(authentication,lifecycle) {
        val observer=androidx.lifecycle.LifecycleEventObserver {_,event ->
            when(event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> authentication.visible()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> authentication.hidden()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) authentication.visible()
        onDispose {lifecycle.removeObserver(observer);authentication.cancel()}
    }
    return authentication
}
