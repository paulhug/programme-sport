package com.programmesport.adaptive

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.programmesport.LocalSpeechArbiter
import java.lang.ref.WeakReference

/** One installed, offline French TTS engine and focus owner for every local guidance client. */
internal class LocalSpeechOutput private constructor(private val app: Context) {
    enum class State { OFF, STARTING, READY, UNAVAILABLE }
    private val main = Handler(Looper.getMainLooper())
    private val audio = app.getSystemService(AudioManager::class.java)
    private class Client(val admitted:()->Boolean,val changed:(State)->Unit)
    private val clients = linkedMapOf<String, Client>()
    private val turns = LocalSpeechArbiter()
    private var state = State.OFF
    private var engine: TextToSpeech? = null
    private var generation = 0L
    private var pending: LocalSpeechArbiter.Turn? = null
    private var focus: AudioFocusRequest? = null
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }
    private fun status(value: State) {
        state = value
        clients.values.toList().forEach {if(it.admitted())it.changed(value)}
    }
    fun connect(owner:String,changed:(State)->Unit)=connect(owner,{true},changed)
    /** The caller may retire consent/ownership before queued Main cleanup or engine callbacks run. */
    fun connect(owner: String, admitted:()->Boolean,changed: (State) -> Unit) = onMain {
        if(!admitted())return@onMain
        clients[owner] = Client(admitted,changed)
        changed(state)
        if (engine == null || state == State.UNAVAILABLE) start()
    }
    fun disconnect(owner: String) = onMain {
        stopOnMain(owner)
        clients.remove(owner)?.changed?.invoke(State.OFF)
        if (clients.isEmpty()) {
            generation++
            runCatching { engine?.shutdown() }
            engine = null
            status(State.OFF)
        }
    }
    private fun start() {
        generation++
        val token = generation
        halt()
        runCatching { engine?.shutdown() }
        status(State.STARTING)
        engine = runCatching { TextToSpeech(app) { result -> main.post {
            if (token != generation || state!=State.STARTING) return@post
            val tts = engine ?: return@post
            val voice = if (result == TextToSpeech.SUCCESS) runCatching {
                tts.voices?.filter { it.locale.language == "fr" && !it.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }?.minByOrNull { it.name }
            }.getOrNull() else null
            val ready = voice != null && runCatching {
                tts.setAudioAttributes(attributes)
                tts.setVoice(voice) == TextToSpeech.SUCCESS
            }.getOrDefault(false)
            val next = pending
            pending = null
            status(if (ready) State.READY else State.UNAVAILABLE)
            // A READY observer can synchronously submit a newer turn. Init owns only its old pending turn.
            // If that observer already replaced it, the old turn neither speaks nor releases the newer turn's focus.
            if (next != null && turns.current === next) {
                if (ready) deliver(next) else if (turns.finish(next)) releaseFocus()
            }
        } } }.getOrNull()
        if (engine == null) status(State.UNAVAILABLE)
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = main.post {
                val turn = turns.current
                if (token == generation && turn != null && id == "$token:${turn.sequence}" && turns.finish(turn)) releaseFocus()
            }.let { Unit }
            @Deprecated("Android compatibility callback")
            override fun onError(id: String?) = main.post {
                val turn = turns.current
                if (token == generation && turn != null && id == "$token:${turn.sequence}") {
                    val admitted=clients[turn.owner]?.admitted?.invoke()==true
                    halt();if(admitted)status(State.UNAVAILABLE)
                }
            }.let { Unit }
        })
    }
    fun speak(owner: String, text: String, priority: Int) = onMain {
        if (clients[owner]?.admitted?.invoke()!=true || state !in setOf(State.READY, State.STARTING) || text.isBlank()) return@onMain
        val previous=turns.current
        if(previous!=null && clients[previous.owner]?.admitted?.invoke()!=true)halt()
        val turn = turns.offer(owner, priority, text.take(1400), SystemClock.elapsedRealtime()) ?: return@onMain
        // Retire the previous engine queue before the newly accepted turn can speak.
        runCatching { engine?.stop() }
        releaseFocus()
        if (state == State.STARTING) pending = turn else deliver(turn)
    }
    private var lastDelivered: LocalSpeechArbiter.Turn? = null
    private fun deliver(turn: LocalSpeechArbiter.Turn) {
        if (!turns.fresh(turn, SystemClock.elapsedRealtime())) { turns.finish(turn); return }
        if(clients[turn.owner]?.admitted?.invoke()!=true) {turns.finish(turn);releaseFocus();return}
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes).setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener({ change ->
                // The newest delivered turn owns this listener even if the engine already reported it done:
                // a loss always silences it, while an older turn's listener can never stop a newer one.
                if (change != AudioManager.AUDIOFOCUS_GAIN && (turns.current == turn || lastDelivered === turn)) halt()
            }, main).build()
        focus = request
        lastDelivered = turn
        if (runCatching { audio?.requestAudioFocus(request) }.getOrNull() != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            turns.finish(turn); releaseFocus(request); return
        }
        if (turns.current != turn || clients[turn.owner]?.admitted?.invoke()!=true) {
            turns.finish(turn);releaseFocus(request);return
        }
        val result = runCatching { engine?.speak(turn.text, TextToSpeech.QUEUE_FLUSH, null, "$generation:${turn.sequence}") }.getOrNull()
        if (result != TextToSpeech.SUCCESS) { halt(); status(State.UNAVAILABLE) }
    }
    fun stop(owner: String) = onMain { stopOnMain(owner) }
    private fun stopOnMain(owner: String) {
        if (turns.stop(owner)) halt()
        if (pending?.owner == owner) pending = null
    }
    private fun halt() {
        turns.interrupt(); pending = null
        runCatching { engine?.stop() }
        releaseFocus()
    }
    private fun releaseFocus(expected:AudioFocusRequest?=null) {
        val old = focus
        if(expected!=null && old!==expected)return
        focus = null
        if (old != null) runCatching { audio?.abandonAudioFocusRequest(old) }
    }
    companion object {
        private var shared = WeakReference<LocalSpeechOutput>(null)
        @Synchronized fun get(context: Context): LocalSpeechOutput {
            val app = context.applicationContext
            return shared.get()?.takeIf { it.app === app }
                ?: LocalSpeechOutput(app).also { shared = WeakReference(it) }
        }
    }
}
