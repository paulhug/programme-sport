package com.programmesport.adaptive

import android.content.Context
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import android.view.View
import com.programmesport.nav.CourseCues
import java.lang.ref.WeakReference
import java.util.Locale

/**
 * Annonces du guidage : synthèse vocale Android (aucune permission) et retour haptique par la vue visible
 * (`View.performHapticFeedback`, aucune permission `VIBRATE`). Écran éteint, seule la voix est rendue :
 * une vibration sans vue demanderait la permission `VIBRATE`, non ajoutée sans accord du propriétaire.
 */
class AndroidGuidanceOutput(context: Context) : GuidanceOutput {
    private val app = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private val pending = ArrayList<String>()
    private var view = WeakReference<View>(null)

    /** La vue visible de l'écran Outdoor ; null quand il n'est plus affiché. */
    fun attach(v: View?) { view = WeakReference(v) }

    @Synchronized override fun speak(cue: CourseCues.Cue) {
        val engine = tts ?: TextToSpeech(app) { status -> onReady(status == TextToSpeech.SUCCESS) }.also { tts = it }
        if (!ready) { pending += cue.textFr; return }
        val mode = if (cue.priority == CourseCues.Priority.CRITICAL) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        engine.speak(cue.textFr, mode, null, cue.key)
    }

    @Synchronized private fun onReady(ok: Boolean) {
        val engine = tts ?: return
        ready = ok && engine.setLanguage(Locale.FRANCE) >= TextToSpeech.LANG_AVAILABLE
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
