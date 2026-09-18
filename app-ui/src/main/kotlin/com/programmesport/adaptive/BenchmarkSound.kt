package com.programmesport.adaptive

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.programmesport.*
import kotlinx.coroutines.delay

/** Short local cues only while the test screen is visible; no service or volume override. */
internal class BenchmarkTone(context: Context) : AutoCloseable {
    private val audio = context.applicationContext.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var tone: ToneGenerator? = null
    private var focused = false
    private var closed = false
    private val request =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(
                { change ->
                    if (change != AudioManager.AUDIOFOCUS_GAIN) stop()
                },
                handler,
            )
            .build()

    fun play(end: Boolean = false): Boolean {
        if (closed || audio == null) return false
        stop()
        return try {
            if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                return false
            focused = true
            val duration = if (end) 800 else 180
            tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
            val played =
                tone!!.startTone(
                    if (end) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP,
                    duration,
                )
            if (played) handler.postDelayed({ stop() }, duration + 100L) else stop()
            played
        } catch (_: RuntimeException) {
            stop()
            false
        }
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        tone?.stopTone()
        tone?.release()
        tone = null
        if (focused) {
            focused = false
            audio?.abandonAudioFocusRequest(request)
        }
    }

    override fun close() {
        stop()
        closed = true
    }
}

@Composable
private fun rememberBenchmarkTone(): BenchmarkTone {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val player = remember(context, owner) { BenchmarkTone(context) }
    DisposableEffect(owner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) player.stop()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.close()
        }
    }
    return player
}

@Composable
fun BenchmarkSoundOption(enabled: Boolean, change: (Boolean) -> Unit) {
    val player = rememberBenchmarkTone()
    var unavailable by remember { mutableStateOf(false) }
    FilterChip(
        enabled,
        {
            change(!enabled)
            player.stop()
            unavailable = false
        },
        label = { Text("Repères sonores pendant le test · facultatifs") },
        modifier = Modifier.testTag("benchmark-sound"),
    )
    if (enabled) {
        Text(
            "Volume multimédia du téléphone. Vérifiez l’écoute avant de partir ; les sons nécessitent cet écran ouvert et s’arrêtent en arrière-plan. Ce ne sont pas des signaux officiels de navette."
        )
        Secondary("Essayer le son") { unavailable = !player.play(end = true) }
        Text(
            "Cooper : chaque minute, puis signal final à 12 min. Courses de distance fixe : toutes les 5 min, sans distance déduite. Pompes 2 min : à 60 et 120 s. Maintien plafonné : au terme prévu."
        )
        if (unavailable)
            Empty(
                "Son indisponible : vérifiez le volume et les autres applications audio. Le chronomètre visuel reste utilisable."
            )
    }
}

@Composable
fun benchmarkSoundCues(vm: AppModel, run: BenchmarkRun): Boolean {
    val player = rememberBenchmarkTone()
    val owner = LocalLifecycleOwner.current
    var unavailable by remember(run.id) { mutableStateOf(false) }
    LaunchedEffect(run.id, run.stage, run.conditions.sound, owner) {
        if (
            !run.conditions.sound ||
                run.stage != BenchmarkStage.RUNNING ||
                run.protocol.guided!!.mode == BenchmarkMode.SHUTTLE
        )
            return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Resume from the current elapsed value: never replay past signals after recreation.
            var previous =
                run.effortClock?.let { BenchmarkReducer.elapsed(it, vm.benchmarkClock()) }
            try {
                while (true) {
                    delay(100)
                    val current =
                        run.effortClock?.let { BenchmarkReducer.elapsed(it, vm.benchmarkClock()) }
                    val marker = current?.let {
                        BenchmarkCues.due(run.protocol.guided!!, previous, it)
                    }
                    if (marker != null)
                        unavailable = !player.play(marker == run.protocol.guided!!.capSeconds)
                    previous = current
                }
            } finally {
                player.stop()
            }
        }
    }
    return unavailable
}
