package com.programmesport.adaptive

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.*

/**
 * Test seam only. Production leaves both hooks null.
 * [beforeWave] suspends inside WAV generation; [playbackQueued] runs once
 * [MediaPlayer.prepareAsync] has been accepted and the caller is parked.
 */
internal object ShuttlePreparationSync {
    var beforeWave: (suspend () -> Unit)? = null
    var playbackQueued: (() -> Unit)? = null
}

internal class ShuttlePlayer(
    context: Context,
    private val failed: (String) -> Unit,
    private val completed: () -> Unit,
) : AutoCloseable {
    private val audio = context.applicationContext.getSystemService(AudioManager::class.java)
    private val attributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    private val player = MediaPlayer()
    private var prepared = false
    private var focused = false
    @Volatile private var closed = false
    private var preparation: CancellableContinuation<Unit>? = null
    private var generation: Job? = null
    private val onPreparedListener =
        MediaPlayer.OnPreparedListener {
            if (closed) return@OnPreparedListener
            prepared = true
            val waiting = preparation
            preparation = null
            waiting?.resumeWith(Result.success(Unit))
        }
    private val onErrorListener =
        MediaPlayer.OnErrorListener { _, _, _ ->
            if (!closed) fault("Lecture sonore interrompue.")
            true
        }
    private val onCompletionListener =
        MediaPlayer.OnCompletionListener {
            if (!closed) {
                close()
                completed()
            }
        }
    private val request =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(
                { change ->
                    if (change != AudioManager.AUDIOFOCUS_GAIN && !closed)
                        fault("Cadence interrompue par un autre son ou un appel.")
                },
                Handler(Looper.getMainLooper()),
            )
            .build()

    init {
        player.setAudioAttributes(attributes)
        player.isLooping = false
        player.setOnPreparedListener(onPreparedListener)
        player.setOnErrorListener(onErrorListener)
        player.setOnCompletionListener(onCompletionListener)
    }

    /** A queued callback after [close] must not resume, fault, or complete playback. */
    internal fun deliverLateCallbacksForTest() {
        onPreparedListener.onPrepared(player)
        onErrorListener.onError(player, 1, 0)
        onCompletionListener.onCompletion(player)
    }

    suspend fun prepare(context: Context, preview: Boolean = false) =
        withContext(Dispatchers.Main.immediate) {
            if (closed) throw CancellationException("Audio preparation closed")
            val file = File.createTempFile("leger-", ".wav", context.cacheDir)
            try {
                val wave =
                    async(Dispatchers.IO) {
                        ShuttlePreparationSync.beforeWave?.invoke()
                        ensureActive()
                        if (closed) throw CancellationException("Audio preparation closed")
                        // MediaPlayer is not thread safe. Only WAV generation uses the IO dispatcher;
                        // preparation, playback, callbacks and release share the Android main looper.
                        file.outputStream().buffered().use { raw ->
                            ShuttleWave.write(raw.closingWhenReleased(), preview)
                        }
                    }
                generation = wave
                try {
                    wave.await()
                } finally {
                    if (generation === wave) generation = null
                }
                if (closed) throw CancellationException("Audio preparation closed")
                withTimeout(10_000) {
                    suspendCancellableCoroutine<Unit> { waiting ->
                        if (closed) {
                            waiting.cancel(CancellationException("Audio preparation closed"))
                            return@suspendCancellableCoroutine
                        }
                        preparation = waiting
                        waiting.invokeOnCancellation {
                            Handler(Looper.getMainLooper()).post { close() }
                        }
                        try {
                            file.inputStream().use { player.setDataSource(it.fd) }
                            player.prepareAsync()
                            // Posted so the caller observes the parked player without nesting on this stack.
                            Handler(Looper.getMainLooper()).post {
                                ShuttlePreparationSync.playbackQueued?.invoke()
                            }
                        } catch (e: Exception) {
                            preparation = null
                            waiting.resumeWith(
                                Result.failure(
                                    if (closed || e is CancellationException)
                                        CancellationException("Audio preparation closed")
                                    else e,
                                ),
                            )
                            close()
                        }
                    }
                }
            } finally {
                file.delete()
            }
        }

    private fun OutputStream.closingWhenReleased(): OutputStream =
        object : OutputStream() {
            override fun write(byte: Int) {
                if (closed) throw CancellationException("Audio preparation closed")
                this@closingWhenReleased.write(byte)
            }

            override fun write(buffer: ByteArray, offset: Int, length: Int) {
                if (closed) throw CancellationException("Audio preparation closed")
                this@closingWhenReleased.write(buffer, offset, length)
            }

            override fun flush() = this@closingWhenReleased.flush()

            override fun close() = this@closingWhenReleased.close()
        }

    fun start(): Boolean {
        if (closed || !prepared || audio == null) return false
        return try {
            if (
                audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 ||
                    audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            )
                return false
            focused = true
            player.start()
            true
        } catch (_: RuntimeException) {
            close()
            false
        }
    }

    private fun fault(reason: String) {
        close()
        failed(reason)
    }

    override fun close() {
        if (closed) return
        closed = true
        prepared = false
        val waiting = preparation
        preparation = null
        val wave = generation
        generation = null
        // Drop listeners before release so a message already queued cannot resume or fault.
        player.setOnPreparedListener(null)
        player.setOnErrorListener(null)
        player.setOnCompletionListener(null)
        try {
            player.release()
        } catch (_: RuntimeException) {
            // Already released, or Robolectric rejected a second transition.
        }
        waiting?.cancel(CancellationException("Audio preparation closed"))
        wave?.cancel(CancellationException("Audio preparation closed"))
        if (focused) {
            focused = false
            try {
                audio?.abandonAudioFocusRequest(request)
            } catch (_: RuntimeException) {
                // Focus was already abandoned with the released player.
            }
        }
    }
}

@Composable
fun ShuttleSoundOption(confirmed: Boolean, confirm: (Boolean) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<ShuttlePlayer?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player?.close()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player?.close()
        }
    }
    Text(
        "Audio : départ à 8,5 km/h, +0,5 km/h par palier. Un bip long indique le départ ; les bips plus aigus marquent les changements de palier. Version interne jusqu’au palier 21."
    )
    Text(
        "Le téléphone doit rester sur cet écran, avec les bips audibles depuis les deux lignes. Un appel, une sortie de l’écran ou un verrouillage interrompt la cadence. Le volume reste sous votre contrôle."
    )
    Secondary(if (loading) "Préparation du son…" else "Écouter le départ et une navette") {
        if (!loading)
            scope.launch {
                loading = true
                confirm(false)
                player?.close()
                val p = ShuttlePlayer(context, { message = it }, {})
                player = p
                try {
                    p.prepare(context, preview = true)
                    message =
                        if (p.start()) "Départ après 3 secondes ; vérifiez l’audibilité."
                        else
                            "Son indisponible : vérifiez le volume et les autres applications audio."
                } catch (e: Exception) {
                    p.close()
                    if (e is CancellationException) throw e
                    message = "Le son n’a pas pu être préparé."
                } finally {
                    loading = false
                }
            }
    }
    FilterChip(
        confirmed,
        {
            player?.close()
            confirm(!confirmed)
        },
        label = { Text("Bips audibles aux deux lignes, cadence vérifiée") },
        modifier = Modifier.testTag("shuttle-audio-confirmed"),
    )
    message?.let { Text(it) }
}

@Composable
fun ShuttleLifecycle(vm: AppModel, run: BenchmarkRun) {
    if (run.protocol.guided?.mode != BenchmarkMode.SHUTTLE) return
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    DisposableEffect(owner, run.id) {
        vm.shuttleScreenVisible(
            run.id,
            owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
        )
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.shuttleScreenVisible(run.id, true)
            if (event == Lifecycle.Event.ON_PAUSE) vm.shuttleScreenVisible(run.id, false)
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            vm.shuttleScreenVisible(run.id, false)
        }
    }
    DisposableEffect(view, run.stage) {
        val previous = view.keepScreenOn
        if (run.stage == BenchmarkStage.RUNNING) view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
    LaunchedEffect(run.id, run.stage) {
        if (run.stage == BenchmarkStage.RUNNING && !vm.hasShuttleAudio(run.id))
            vm.recordShuttleAudioFailure(
                run.id,
                "Cadence indisponible après une reprise. Le résultat restera libre.",
            )
    }
}
