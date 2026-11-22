package com.programmesport

import com.programmesport.outing.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/** Android integration contract, not a second recorder or a prescription engine. */
data class OutdoorPublication(val raw: RawActivityObservation, val fingerprint: String, val qualified: Boolean) {
    val recordingId get() = raw.id.removePrefix("outdoor:")
}

data class OutdoorJournalReview(
    val publication: OutdoorPublication,
    val candidates: List<Activity>,
    val link: OutdoorActivityLink? = null,
    val activity: Activity? = null,
)

data class OutdoorJournalReceipt(val link: OutdoorActivityLink, val activity: Activity?) {
    val removed get() = activity == null
}

object OutdoorJournal {
    const val SOURCE = "Outdoor GPS"
    const val INCOMPLETE_SOURCE = "Outdoor GPS · trace incomplète ou non qualifiée"

    /** Only durable terminal journals can be published. Recovery owns elapsed time. */
    fun publication(store: OutingStore, id: String, incomplete: Boolean, receivedAt: Long): OutdoorPublication {
        val meta = requireNotNull(store.metadata(id))
        val saved = requireNotNull(store.loadRecording(id))
        require(saved.phase == RecorderPhase.STOPPED) { "Terminez la sortie avant de l’ajouter au journal." }
        val marks = store.readMarks(id)
        val report = requireNotNull(store.recover(id))
        val start = marks.firstOrNull { it.kind == OutingMarkKind.START }?.timeMs
            ?: error("Départ non établi : sortie conservée dans Outdoor.")
        val good = saved.samples.filter { it.use in setOf(SampleUse.ACCEPTED, SampleUse.STILL) }
        val measured = good.size >= 2 && report.movingMs > 0
        val distance = report.distanceM.takeIf { measured && it.isFinite() && it > 0 }
        val duration = report.elapsedMs?.let { it / 1000 }?.takeIf { it > 0 }
        var windowStart:Long?=null
        var uncovered=false
        for(mark in marks) when(mark.kind) {
            OutingMarkKind.START,OutingMarkKind.RESUME -> windowStart=mark.timeMs
            else -> {
                windowStart?.let {from ->
                    val window=good.filter {it.timeMs>=from && it.timeMs<=mark.timeMs}
                    if(window.isEmpty() || window.first().timeMs-from>30_000 || mark.timeMs-window.last().timeMs>30_000) uncovered=true
                }
                windowStart=null
            }
        }
        val complete = !uncovered && !incomplete && marks.none { it.kind == OutingMarkKind.INTERRUPT } &&
            saved.samples.none { it.use == SampleUse.GAP }
        // Le temps écoulé reste intact ; seuls les intervalles réellement mesurés portent le volume.
        // Une pause déclarée ne constitue jamais une preuve de course continue.
        val active = (report.movingMs / 1000).takeIf { measured && it > 0 }
        val continuity = when {
            !complete -> EffortContinuity.DATA_GAPS
            marks.any { it.kind == OutingMarkKind.PAUSE } -> EffortContinuity.PAUSES_DECLARED
            saved.samples.all { it.use == SampleUse.ACCEPTED } && active != null -> EffortContinuity.CONTINUOUS
            else -> EffortContinuity.PAR_DEFAULT
        }
        val qualified = complete && active != null &&
            good.all {it.accuracyM != null} && distance != null && duration != null
        val rawId = "outdoor:$id"
        val source = Source(Origin.MEASURED, if (qualified) SOURCE else INCOMPLETE_SOURCE, rawId, start)
        val sport = when(meta.kind) {
            OutdoorKind.RUN, OutdoorKind.TRAIL -> "run"
            OutdoorKind.WALK -> "walk"
            OutdoorKind.HIKE -> "hike"
            OutdoorKind.BIKE, OutdoorKind.MTB, OutdoorKind.LONG_DISTANCE -> "bike"
        }
        val activity = Activity("outdoor-$id", sport, start, meta.departureZone ?: "UTC", duration=duration,
            distanceM=distance, activeDuration=active, effortContinuity=continuity, sources=listOf(source),
            context=if(meta.kind==OutdoorKind.TRAIL) "trail" else "normal",
            notes=meta.title,
            state=if(complete) ActivityState.COMPLETED else ActivityState.PARTIAL,
            fieldSources=buildMap {
                if(meta.departureZone!=null) put("zone", Source(Origin.IMPORTED,"Fuseau déclaré par l’appareil au départ",rawId,start))
                if(distance!=null) put("distanceM",source); if(duration!=null) put("duration",source); if(active!=null) put("activeDuration",source); put("effortContinuity",source) },
            rawObservationIds=setOf(rawId), reviewState=if(qualified) ReviewState.VERIFIED else ReviewState.TO_REVIEW)
        return OutdoorPublication(RawActivityObservation(rawId,activity,application="Programme Sport Outdoor",receivedAt=receivedAt),
            sourceFingerprint(meta,saved.samples,marks),qualified)
    }

    /** Same normalized source identity for publication and authenticated portable restoration. */
    internal fun sourceFingerprint(meta:OutingMetadata,samples:List<GpsSample>,marks:List<OutingMark>):String {
        return OutdoorSourceIdentity.fingerprint(Codec.json.encodeToJsonElement(meta).jsonObject,
            Codec.json.encodeToString(samples),Codec.json.encodeToString(marks))
    }

    /** A validated correction may also deliberately clear a value. Null must not be refilled by a later source. */
    fun preserveCorrections(old:Activity,merged:Activity):Activity {
        val manual=old.fieldSources.filterValues {it.origin==Origin.MANUAL}
        return merged.copy(
            duration=if("duration" in manual) old.duration else merged.duration,
            activeDuration=if("activeDuration" in manual) old.activeDuration else merged.activeDuration,
            effortContinuity=if("effortContinuity" in manual) old.effortContinuity else merged.effortContinuity,
            distanceM=if("distanceM" in manual) old.distanceM else merged.distanceM,
            rpe=if("rpe" in manual) old.rpe else merged.rpe,
            carriedKg=if("carriedKg" in manual) old.carriedKg else merged.carriedKg,
            notes=if("notes" in manual) old.notes else merged.notes,
            course=if("course" in manual) old.course else merged.course,
            fieldSources=merged.fieldSources+manual,corrected=old.corrected || merged.corrected)
    }

    /** Temporal proximity is a review proposal, never proof that two activities are identical. */
    fun plausible(a: Activity, b: Activity): Boolean = a.sport == b.sport &&
        kotlin.math.abs(a.at-b.at) <= 10*60*1000L
}
