package com.programmesport

import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** One bounded PCM stream: timing comes from samples, not UI ticks or downloaded audio. */
object ShuttleWave {
    const val RATE = 16000

    data class Pulse(val ms: Long, val duration: Int, val hz: Int)

    val pulses: List<Pulse> =
        listOf(Pulse(ShuttleBenchmark.COUNTDOWN_MS, 500, 880)) +
            ShuttleBenchmark.legs.map { leg ->
                val boundary = leg.shuttle == ShuttleBenchmark.count(leg.stage)
                Pulse(leg.endMs, if (boundary) 450 else 140, if (boundary) 1320 else 880)
            }

    fun write(output: OutputStream, preview: Boolean = false) {
        val duration = if (preview) 12500L else ShuttleBenchmark.endMs + 1200
        val samples = duration * RATE / 1000
        val bytes = (samples * 2).toInt()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header
            .put("RIFF".toByteArray())
            .putInt(bytes + 36)
            .put("WAVEfmt ".toByteArray())
            .putInt(16)
            .putShort(1)
            .putShort(1)
            .putInt(RATE)
            .putInt(RATE * 2)
            .putShort(2)
            .putShort(16)
            .put("data".toByteArray())
            .putInt(bytes)
        output.write(header.array())
        val silent = ByteArray(16384)
        var cursor = 0L
        fun silence(until: Long) {
            var remaining = (until - cursor) * 2
            while (remaining > 0) {
                val n = minOf(remaining, silent.size.toLong()).toInt()
                output.write(silent, 0, n)
                remaining -= n
            }
            cursor = until
        }
        for (pulse in pulses.filter { it.ms + it.duration <= duration }) {
            val start = pulse.ms * RATE / 1000
            silence(start)
            val count = pulse.duration * RATE / 1000
            val data = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
            repeat(count) { i ->
                // Brief ramp prevents clicks. The leading edge stays at the specified sample.
                val envelope = minOf(1.0, i / 80.0, (count - 1 - i) / 80.0)
                data.putShort(
                    (sin(2 * PI * pulse.hz * i / RATE) * 14000 * envelope).roundToInt().toShort()
                )
            }
            output.write(data.array())
            cursor += count
        }
        silence(samples)
    }
}
