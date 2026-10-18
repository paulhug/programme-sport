package com.programmesport.adaptive

import android.content.Context
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import android.view.View
import com.programmesport.nav.CourseCues
import java.lang.ref.WeakReference
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Annonces du guidage : synthèse vocale Android (aucune permission) et retour haptique par la vue visible
 * (`View.performHapticFeedback`, aucune permission `VIBRATE`). Écran éteint, seule la voix est rendue :
 * une vibration sans vue demanderait la permission `VIBRATE`, non ajoutée sans accord du propriétaire.
 */
class AndroidGuidanceOutput(context: Context) : GuidanceOutput {
    /** État de la voix, affiché tel quel : jamais « annonces actives » si aucune voix française n'est installée. */
    enum class Voice { NOT_STARTED, STARTING, READY, UNAVAILABLE }
    private val app = context.applicationContext
    private val voiceState = MutableStateFlow(Voice.NOT_STARTED)
    val voice: StateFlow<Voice> = voiceState.asStateFlow()
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private val pending = ArrayList<String>()
    private var view = WeakReference<View>(null)

    /** La vue visible de l'écran Outdoor ; null quand il n'est plus affiché. */
    fun attach(v: View?) { view = WeakReference(v) }

    @Synchronized override fun speak(cue: CourseCues.Cue) {
        val engine = tts ?: start()
        if (!ready) { pending += cue.textFr; return }
        val mode = if (cue.priority == CourseCues.Priority.CRITICAL) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        engine.speak(cue.textFr, mode, null, cue.key)
    }

    /** Prépare la voix au lancement du guidage, avant la première annonce. */
    @Synchronized fun warmUp() { if (tts == null) start() }

    private fun start(): TextToSpeech {
        voiceState.value = Voice.STARTING
        return TextToSpeech(app) { status -> onReady(status == TextToSpeech.SUCCESS) }.also { tts = it }
    }

    @Synchronized private fun onReady(ok: Boolean) {
        // Sans moteur installé, Android rappelle onInit(ERROR) DANS le constructeur, avant que `tts` soit affecté :
        // l'échec ne doit pas dépendre de `tts` (constaté sur l'émulateur AOSP sans moteur : état resté STARTING).
        if (!ok) { ready = false; voiceState.value = Voice.UNAVAILABLE; pending.clear(); return }
        val engine = tts ?: return
        ready = ok && engine.setLanguage(Locale.FRANCE) >= TextToSpeech.LANG_AVAILABLE
        voiceState.value = if (ready) Voice.READY else Voice.UNAVAILABLE
        if (ready) pending.forEach { engine.speak(it, TextToSpeech.QUEUE_ADD, null, null) }
        pending.clear()
    }

    override fun haptic(pattern: CourseCues.Haptic) {
        val v = view.get() ?: return
        val constant = when (pattern) {
            CourseCues.Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
            CourseCues.Haptic.CONFIRM -> HapticFeedbackConstants.CONFIRM
            CourseCues.Haptic.WARN -> HapticFeedbackConstants.REJECT
            CourseCues.Haptic.ARRIVE -> HapticFeedbackConstants.LONG_PRESS
        }
        v.post { v.performHapticFeedback(constant) }
    }

    @Synchronized override fun silence() { tts?.stop(); pending.clear() }
}
