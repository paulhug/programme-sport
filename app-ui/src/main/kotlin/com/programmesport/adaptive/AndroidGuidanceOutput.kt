package com.programmesport.adaptive

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.Display
import android.view.HapticFeedbackConstants
import android.view.View
import com.programmesport.nav.CourseCues
import com.programmesport.LocalSpeechArbiter
import java.lang.ref.WeakReference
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
    private val speech = LocalSpeechOutput.get(app)
    private val owner = "outdoor-${java.util.UUID.randomUUID()}"
    private class Lane(val owner: String, val priority: Int) {
        val generation = GuidanceOutputGeneration()
        val voiceGeneration = GuidanceOutputGeneration()
        var connected = false
        var connectionTicket: GuidanceOutputGeneration.Ticket? = null
        var connectionOutputTicket:GuidanceOutputGeneration.Ticket?=null
    }
    private val navigation = Lane("$owner-navigation", LocalSpeechArbiter.OUTDOOR)
    private val critical = Lane("$owner-critical", LocalSpeechArbiter.CRITICAL)
    private val programme = Lane("$owner-programme", LocalSpeechArbiter.TRAINING)
    private val lanes = listOf(navigation, critical, programme)
    private val hapticPreferences = GuidanceOutputGeneration()
    @Volatile private var voiceAllowed = true
    private var hapticLane: Lane? = null
    private var hapticUntil = 0L
    private val views = linkedMapOf<Any,WeakReference<View>>()
    private val legacyViewOwner=Any()

    /** Réglage « Retours haptiques » de l'application : retour haptique de la vue visible. */
    @Volatile var hapticsAllowed: Boolean = true
        set(value) {field=value;if(!value)retireHaptics()}
    /** Préférence « Vibrations du guidage » (`Settings.guidanceVibration`) : vibreur écran éteint ou vue absente. */
    @Volatile var vibrationAllowed: Boolean = true
        set(value) {
            field = value
            if (!value) retireHaptics()
        }

    private fun onMain(block: () -> Unit) { if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block) }

    /** La vue visible de l'écran Outdoor ; null quand il n'est plus affiché. */
    fun attach(v: View?) = attach(legacyViewOwner,v)
    /** A removed panel cannot detach a newer visible host and redirect its pulse to the pocket vibrator. */
    fun attach(owner:Any,v:View?) = onMain {
        views.remove(owner)
        if(v!=null)views[owner]=WeakReference(v)
    }

    private fun deliver(lane: Lane, block: (GuidanceOutputGeneration.Ticket) -> Unit) {
        val ticket = lane.generation.capture()
        onMain { lane.generation.deliver(ticket, { stopOnMain(lane, it) }) { block(ticket) } }
    }

    private fun deliverVoice(lane:Lane,block:(GuidanceOutputGeneration.Ticket,GuidanceOutputGeneration.Ticket)->Unit) {
        val voiceTicket=lane.voiceGeneration.capture()
        deliver(lane) {outputTicket ->
            lane.voiceGeneration.deliver(voiceTicket,{stopVoiceOnMain(lane,it)}) {
                if(voiceAllowed)block(voiceTicket,outputTicket)
            }
        }
    }
    override fun voicePreference(enabled:Boolean) {
        voiceAllowed=enabled
        if(enabled)return // Permission to speak is not permission to replay an old cue.
        val tickets=lanes.map {it to it.voiceGeneration.invalidate(true)}
        onMain {tickets.forEach {(lane,ticket)->lane.voiceGeneration.deliver(ticket,{stopVoiceOnMain(lane,it)})}}
    }
    override fun speak(cue: CourseCues.Cue) {
        val lane = if (cue.priority == CourseCues.Priority.CRITICAL) critical else navigation
        deliverVoice(lane) {voice,output -> speakOnMain(lane, cue, voice,output) }
    }
    override fun speakProgram(cue: CourseCues.Cue) = deliverVoice(programme) {voice,output -> speakOnMain(programme, cue, voice,output) }

    private fun connectVoice(lane: Lane, ticket: GuidanceOutputGeneration.Ticket,outputTicket:GuidanceOutputGeneration.Ticket) {
        if (lane.connected && lane.connectionTicket === ticket && lane.connectionOutputTicket===outputTicket) return
        lane.connected = true
        lane.connectionTicket = ticket
        lane.connectionOutputTicket=outputTicket
        speech.connect(lane.owner,admitted={voiceAllowed && lane.connected && lane.connectionTicket===ticket &&
            lane.connectionOutputTicket===outputTicket && lane.voiceGeneration.capture()===ticket &&
            lane.generation.capture()===outputTicket}) { value -> if (voiceAllowed && lane.connected && lane.connectionTicket === ticket &&
            lane.voiceGeneration.capture()===ticket) voiceState.value = when(value) {
            LocalSpeechOutput.State.OFF -> Voice.NOT_STARTED
            LocalSpeechOutput.State.STARTING -> Voice.STARTING
            LocalSpeechOutput.State.READY -> Voice.READY
            LocalSpeechOutput.State.UNAVAILABLE -> Voice.UNAVAILABLE
        } }
    }
    private fun speakOnMain(lane: Lane, cue: CourseCues.Cue, ticket: GuidanceOutputGeneration.Ticket,outputTicket:GuidanceOutputGeneration.Ticket) {
        connectVoice(lane, ticket,outputTicket)
        speech.speak(lane.owner, cue.textFr, lane.priority)
    }
    /** Warms only an admitted Outdoor owner; no engine is created when Outdoor voice is off. */
    fun warmUp() = deliverVoice(navigation) {voice,output -> connectVoice(navigation, voice,output) }

    private fun deliverHaptic(lane:Lane,pattern:CourseCues.Haptic) {
        val ticket=hapticPreferences.capture()
        deliver(lane) {hapticPreferences.deliver(ticket,{cancelVibration()}) {hapticOnMain(lane,pattern)}}
    }
    private fun retireHaptics() {
        val ticket=hapticPreferences.invalidate(false)
        onMain {hapticPreferences.deliver(ticket,{cancelVibration()})}
    }
    override fun haptic(pattern: CourseCues.Haptic) = deliverHaptic(navigation,pattern)
    override fun hapticCue(cue:CourseCues.Cue) {
        cue.haptic?.let {deliverHaptic(if(cue.priority==CourseCues.Priority.CRITICAL)critical else navigation,it)}
    }
    override fun hapticProgram(pattern: CourseCues.Haptic) = deliverHaptic(programme,pattern)

    private fun hapticOnMain(lane: Lane, pattern: CourseCues.Haptic) {
        if (quietBySystem()) return
        val now = SystemClock.elapsedRealtime()
        if (hapticLane?.let {it.priority>lane.priority}==true && now<hapticUntil) return
        views.entries.removeAll {it.value.get()==null}
        val v = views.values.toList().asReversed().firstNotNullOfOrNull {reference->reference.get()?.takeIf {
            it.isAttachedToWindow && it.isShown && it.display?.state == Display.STATE_ON
        }}
        if (v == null) {
            if (!vibrationAllowed) return
            hapticLane = lane; hapticUntil = now + timingsFor(pattern).sum()
            vibrateFor?.invoke(pattern) ?: vibrate(pattern)
            return
        }
        if (!hapticsAllowed) return
        hapticLane = lane; hapticUntil = now + timingsFor(pattern).sum()
        val constant = when (pattern) {
            CourseCues.Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
            CourseCues.Haptic.CONFIRM -> HapticFeedbackConstants.CONFIRM
            CourseCues.Haptic.WARN -> HapticFeedbackConstants.REJECT
            CourseCues.Haptic.ARRIVE -> HapticFeedbackConstants.LONG_PRESS
        }
        // Already on Main: a second View.post would let a stale pulse escape a pause/stop.
        v.performHapticFeedback(constant)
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
    fun cancelVibration() = onMain {
        hapticLane = null; hapticUntil = 0
        runCatching { app.getSystemService(VibratorManager::class.java)?.defaultVibrator?.cancel() }
        Unit
    }

    private fun stopOnMain(lane: Lane, disconnect: Boolean) {
        if (hapticLane === lane) cancelVibration()
        stopVoiceOnMain(lane,disconnect)
    }
    private fun stopVoiceOnMain(lane:Lane,disconnect:Boolean) {
        speech.stop(lane.owner)
        if (disconnect) {
            lane.connected = false; lane.connectionTicket = null;lane.connectionOutputTicket=null
            speech.disconnect(lane.owner)
            if (lanes.none { it.connected }) voiceState.value = Voice.NOT_STARTED
        }
    }

    private fun stop(selected: List<Lane>, disconnect: Boolean) {
        val tickets = selected.map { it to it.generation.invalidate(disconnect) }
        onMain { tickets.forEach { (lane, ticket) -> lane.generation.deliver(ticket, { stopOnMain(lane, it) }) } }
    }
    override fun pause() = stop(lanes, disconnect = false)
    override fun pauseProgram() = stop(listOf(programme), disconnect = false)
    override fun pauseRoute() = stop(listOf(navigation, critical), disconnect = false)

    override fun silence() = stop(lanes, disconnect = true)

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
