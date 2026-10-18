package com.programmesport.adaptive

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.view.Display
import android.view.HapticFeedbackConstants
import android.view.View
import com.programmesport.nav.CourseCues
import java.lang.ref.WeakReference
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Rendu des annonces du guidage Outdoor (aucun moteur d'annonce propre : les repères viennent de `CourseCues`,
 * déjà dédoublonnés, via [OutdoorGuidanceRuntime] pendant un guidage actif lancé volontairement).
 *
 * - Voix : TextToSpeech fr-FR (aucune permission), créé et piloté sur le fil principal.
 * - Écran allumé, vue visible : `View.performHapticFeedback` (réglage haptique du système), si [hapticsAllowed].
 * - Écran éteint ou vue absente (téléphone en poche) : vibreur, permission `VIBRATE` (décision du propriétaire,
 *   18/10/2026), si [vibrationAllowed] (préférence « Vibrations du guidage », indépendante de la voix).
 *   Formes brèves et distinctes, jamais répétées (index de répétition -1), attributs `USAGE_NOTIFICATION` (jamais d'alarme).
 *   Mode de sonnerie : appliqué par le service vibreur aux vibrations de notification ET vérifié ici.
 *   Ne pas déranger : non appliqué par le service vibreur aux appels directs, donc vérifié ici ([quietBySystem]).
 */
class AndroidGuidanceOutput(context: Context, private val vibrateFor: ((CourseCues.Haptic) -> Unit)? = null) : GuidanceOutput {
    /** État de la voix, affiché tel quel : jamais « annonces actives » si aucune voix française n'est installée. */
    enum class Voice { NOT_STARTED, STARTING, READY, UNAVAILABLE }
    private val app = context.applicationContext
    private val voiceState = MutableStateFlow(Voice.NOT_STARTED)
    val voice: StateFlow<Voice> = voiceState.asStateFlow()
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private val pending = ArrayList<String>()
    private var view = WeakReference<View>(null)

    /** Réglage « Retours haptiques » de l'application : retour haptique de la vue visible. */
    @Volatile var hapticsAllowed: Boolean = true
    /** Préférence « Vibrations du guidage » (`Settings.guidanceVibration`) : vibreur écran éteint ou vue absente. */
    @Volatile var vibrationAllowed: Boolean = true

    private fun onMain(block: () -> Unit) { if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block) }

    /** La vue visible de l'écran Outdoor ; null quand il n'est plus affiché. */
    fun attach(v: View?) { view = WeakReference(v) }

    override fun speak(cue: CourseCues.Cue) = onMain { speakOnMain(cue) }

    @Synchronized private fun speakOnMain(cue: CourseCues.Cue) {
        val engine = tts ?: start()
        if (!ready) { pending += cue.textFr; return }
        val mode = if (cue.priority == CourseCues.Priority.CRITICAL) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        engine.speak(cue.textFr, mode, null, cue.key)
    }

    /** Prépare la voix au lancement du guidage, avant la première annonce. */
    fun warmUp() = onMain { synchronized(this) { if (tts == null) start() } }

    private fun start(): TextToSpeech {
        voiceState.value = Voice.STARTING
        return TextToSpeech(app) { status -> onReady(status == TextToSpeech.SUCCESS) }.also { tts = it }
    }

    @Synchronized private fun onReady(ok: Boolean) {
        // Sans moteur installé, Android rappelle onInit(ERROR) DANS le constructeur, avant que `tts` soit affecté
        // (constaté sur l'émulateur AOSP sans moteur : état resté STARTING).
        if (!ok) { ready = false; voiceState.value = Voice.UNAVAILABLE; pending.clear(); return }
        val engine = tts ?: return
        ready = engine.setLanguage(Locale.FRANCE) >= TextToSpeech.LANG_AVAILABLE
        voiceState.value = if (ready) Voice.READY else Voice.UNAVAILABLE
        if (ready) pending.forEach { engine.speak(it, TextToSpeech.QUEUE_ADD, null, null) }
        pending.clear()
    }

    override fun haptic(pattern: CourseCues.Haptic) {
        val v = view.get()?.takeIf { it.isAttachedToWindow && it.isShown && it.display?.state == Display.STATE_ON }
        if (v == null) {
            if (!vibrationAllowed || quietBySystem()) return
            vibrateFor?.invoke(pattern) ?: vibrate(pattern)
            return
        }
        if (!hapticsAllowed) return
        val constant = when (pattern) {
            CourseCues.Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
            CourseCues.Haptic.CONFIRM -> HapticFeedbackConstants.CONFIRM
            CourseCues.Haptic.WARN -> HapticFeedbackConstants.REJECT
            CourseCues.Haptic.ARRIVE -> HapticFeedbackConstants.LONG_PRESS
        }
        v.post { v.performHapticFeedback(constant) }
    }

    /** Mode silencieux ou Ne pas déranger actif : aucune vibration du guidage. */
    internal fun quietBySystem(): Boolean {
        val filter = app.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
        val ringer = app.getSystemService(AudioManager::class.java)?.ringerMode
        val dnd = filter != null && filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        return dnd || ringer == AudioManager.RINGER_MODE_SILENT
    }

    private fun vibrate(pattern: CourseCues.Haptic) {
        val vibrator = app.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        if (!vibrator.hasVibrator()) return
        runCatching { vibrator.vibrate(effectFor(pattern), VibrationAttributes.createForUsage(VibrationAttributes.USAGE_NOTIFICATION)) }
    }

    /** Arrête une vibration en cours (pause de l'enregistrement, arrêt du guidage, fin de sortie). */
    fun cancelVibration() { runCatching { app.getSystemService(VibratorManager::class.java)?.defaultVibrator?.cancel() } }

    override fun pause() = cancelVibration()

    override fun silence() { cancelVibration(); onMain { synchronized(this) { tts?.stop(); pending.clear() } } }

    companion object {
        /** Formes brèves et distinctes ; aucune ne se répète (index -1), aucune ne dépasse 1,4 s. */
        internal fun timingsFor(pattern: CourseCues.Haptic): LongArray = when (pattern) {
            CourseCues.Haptic.TICK -> longArrayOf(0, 60)
            CourseCues.Haptic.CONFIRM -> longArrayOf(0, 120, 100, 120)
            CourseCues.Haptic.WARN -> longArrayOf(0, 300, 150, 300, 150, 300)
            CourseCues.Haptic.ARRIVE -> longArrayOf(0, 600, 200, 600)
        }
        internal fun effectFor(pattern: CourseCues.Haptic): VibrationEffect = VibrationEffect.createWaveform(timingsFor(pattern), -1)
    }
}
