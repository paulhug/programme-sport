package com.programmesport.outing

import java.time.Instant
import java.util.Locale

/** G49 export adapted to preserve real journal boundaries. The secure Android reader is unchanged. */
object RecordedGpx {
    fun write(samples: List<GpsSample>, marks: List<OutingMark>): String {
        val segments = mutableListOf<MutableList<GpsSample>>()
        var current: MutableList<GpsSample>? = null
        var previousTime = Long.MIN_VALUE
        for ((index,s) in samples.withIndex()) {
            if (marks.any { it.kind in setOf(OutingMarkKind.PAUSE, OutingMarkKind.RESUME, OutingMarkKind.INTERRUPT) && (it.afterSamples?.let {count->count==index} ?: (it.timeMs >= previousTime && it.timeMs <= s.timeMs)) }) current = null
            previousTime = s.timeMs
            if (s.use !in setOf(SampleUse.ACCEPTED, SampleUse.STILL)) { current = null; continue }
            val leg = current ?: mutableListOf<GpsSample>().also { segments += it; current = it }
            leg += s
        }
        fun n(d: Double) = String.format(Locale.ROOT, "%.8f", d)
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\" creator=\"Programme Sport\"><trk>" +
            segments.joinToString("") { leg -> "<trkseg>" + leg.joinToString("") { s ->
                "<trkpt lat=\"${n(s.lat)}\" lon=\"${n(s.lon)}\">" + (s.elevationM?.takeIf { it.isFinite() }?.let { "<ele>${n(it)}</ele>" } ?: "") +
                    "<time>${Instant.ofEpochMilli(s.timeMs)}</time></trkpt>"
            } + "</trkseg>" } + "</trk></gpx>"
    }
}
