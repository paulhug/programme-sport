package com.programmesport.adaptive

import android.app.Application
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class LockAction {
    UNLOCK,
    ENABLE,
    DISABLE,
}

internal data class LockState(
    val enabled: Boolean,
    val locked: Boolean = enabled,
    val busy: Boolean = false,
    val message: String? = null,
)

/**
 * Device-local preference, never imported from the training journal or saved as an unlocked state.
 */
internal class AppLockModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("device-lock", 0)
    val controller =
        AppLockController(
            runCatching { preferences.getBoolean("enabled", false) }.getOrDefault(true),
            { enabled -> preferences.edit().putBoolean("enabled", enabled).commit().also { HomeWidgets.privacyChanged(application) } },
            SystemClock::elapsedRealtime,
        )
}

internal class AppLockController(
    enabled: Boolean,
    private val save: (Boolean) -> Boolean,
    private val now: () -> Long,
) {
    private val mutable = MutableStateFlow(LockState(enabled))
    val state = mutable.asStateFlow()
    private var visible = false
    private var serial = 0L

    private data class Challenge(
        val id: Long,
        val action: LockAction,
        val at: Long,
        val proofAt: Long? = null,
    )

    private var challenge: Challenge? = null

    internal val authorizationGeneration: Long get() = serial
    internal fun ownsChallenge(id: Long): Boolean =
        challenge?.let { it.id == id && now() - it.at in 0..120_000 } == true

    fun visible() {
        visible = true
        val request = challenge
        if (request != null && now() - request.at > 120_000) cancel()
        else if (request?.proofAt != null) {
            if (now() - request.proofAt in 0..5000) finish(request) else cancel()
        } else if (request == null)
            mutable.value = mutable.value.copy(locked = mutable.value.enabled)
    }

    fun hidden() {
        visible = false
        // The native device-credential screen may stop our Activity. Keep its challenge, but
        // never reveal content in the background or accept an old result for another request.
        mutable.value = mutable.value.copy(locked = mutable.value.enabled || challenge != null)
        if (challenge == null) serial++
    }

    fun begin(action: LockAction): Long? {
        val s = state.value
        if (
            !visible ||
                challenge != null ||
                s.busy ||
                (action == LockAction.ENABLE && s.enabled) ||
                (action == LockAction.DISABLE && (!s.enabled || s.locked)) ||
                (action == LockAction.UNLOCK && !s.enabled)
        )
            return null
        val id = ++serial
        challenge = Challenge(id, action, now())
        mutable.value = s.copy(busy = true, message = null)
        return id
    }

    fun success(id: Long) {
        val request = challenge?.takeIf { it.id == id && now() - it.at in 0..120_000 } ?: return
        if (visible) finish(request)
        else {
            challenge = request.copy(proofAt = now())
            mutable.value = mutable.value.copy(locked = true)
        }
    }

    private fun finish(request: Challenge) {
        if (!visible || challenge?.id != request.id) return
        val enabled =
            when (request.action) {
                LockAction.ENABLE -> true
                LockAction.DISABLE -> false
                else -> state.value.enabled
            }
        if (request.action != LockAction.UNLOCK && !save(enabled)) {
            error(request.id, "Le réglage n’a pas été enregistré. Réessaie.")
            return
        }
        challenge = null
        mutable.value = LockState(enabled, locked = false)
    }

    fun error(id: Long, message: String) {
        if (challenge?.id != id) return
        challenge = null
        serial++
        mutable.value =
            mutable.value.copy(busy = false, locked = mutable.value.enabled, message = message)
    }

    fun cancel() {
        challenge = null
        serial++
        mutable.value =
            mutable.value.copy(busy = false, locked = mutable.value.enabled, message = null)
    }
}

internal data class LockControls(
    val state: LockState,
    val request: (LockAction) -> Unit,
    val cancel: () -> Unit,
)

internal val LocalAppLock = staticCompositionLocalOf<LockControls?> { null }

@Composable
internal fun AppLockSettingsPanel() {
    val controls = LocalAppLock.current ?: return
    SignatureSurface(SignatureTone.CALM) {
        Icon(SportIcons.Protection, null, Modifier.size(32.dp), MaterialTheme.colorScheme.primary)
        Text("Verrouillage de l’application", style = MaterialTheme.typography.titleLarge)
        Text(if (controls.state.enabled) "Activé sur cet appareil" else "Désactivé", style = MaterialTheme.typography.headlineSmall)
        Text("À chaque retour, utilise la biométrie ou le code de ton téléphone.", style = MaterialTheme.typography.bodyMedium)
        Secondary(
            if (controls.state.enabled) "Désactiver le verrouillage" else "Activer le verrouillage"
        ) {
            controls.request(if (controls.state.enabled) LockAction.DISABLE else LockAction.ENABLE)
        }
        controls.state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Disclosure("Comment c’est calculé", "app-lock-information") {
            Text("Programme Sport ne connaît ni ton code ni tes données biométriques. Ce réglage reste sur cet appareil.")
            Text("Tes saisies et tes minuteurs sont conservés. Quand le verrouillage est actif, les captures et les applications récentes masquent ton contenu.")
        }
    }
}

@Composable
internal fun LockedAppScreen(controls: LockControls) {
    Page("Programme Sport verrouillé", "Déverrouille avec la protection de ton téléphone.") {
        SignatureSurface(SignatureTone.AURORA) {
            Icon(SportIcons.Protection, null, Modifier.size(56.dp), MaterialTheme.colorScheme.primary)
            Text("Ton espace personnel", style = MaterialTheme.typography.headlineLarge)
            controls.state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            WideButton("Déverrouiller", !controls.state.busy) { controls.request(LockAction.UNLOCK) }
            if (controls.state.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Secondary("Annuler la vérification", controls.cancel)
            }
        }
        Disclosure("Comment c’est calculé", "locked-app-information") {
            Text("Ta séance et tes minuteurs sont conservés.")
            Text("Le verrou ne suspend pas les lectures Santé que tu as autorisées.")
        }
    }
}
