package com.programmesport.adaptive

import com.programmesport.experience.outdoor.*
import com.programmesport.nav.LiveGuidance

/** Présentation seule : les valeurs viennent de l'unique LiveGuidance qui alimente déjà voix et vibrations. */
internal object OutdoorGuidanceBinding {
    private fun maneuver(m: LiveGuidance.Maneuver) = ManeuverInput2027(m.atM, ManeuverKind2027.valueOf(m.kind.name), m.label)
    fun input(view: OutdoorGuidanceView): GuidanceInput2027? {
        val u = view.update ?: return null
        val time = view.lastFixTimeMs ?: return null
        val length = view.lengthM ?: return null
        val cue = view.lastCue?.takeIf { view.cueAtMs == time }
        return GuidanceInput2027(time, length, GuidanceState2027.valueOf(u.state.name), u.alongM, u.remainingM,
            u.offsetM, u.next?.let(::maneuver), u.toNextM,
            following = u.next?.let { n -> view.maneuvers.firstOrNull { it.atM > n.atM } }?.let(::maneuver),
            eta = u.eta?.let { EtaInput2027(it.seconds, EtaSource2027.valueOf(it.source.name)) },
            etaWhyNotFr = if (u.eta == null) u.etaWhyNotFr ?: "Le moteur ne dispose pas encore d'une allure utilisable." else null,
            alerts = u.alerts.map { GuidanceAlert2027.valueOf(it.name) },
            returnToStart = u.returnToStart?.let { ReturnToStartInput2027(it.backAlongRouteM, it.forwardLoopM, it.straightLineM, it.recommendFr) },
            cue = cue?.let { CueInput2027(it.key, CueKind2027.valueOf(it.kind.name), CuePriority2027.valueOf(it.priority.name),
                it.textFr, it.distanceM, it.atM, it.maneuver?.let { m -> ManeuverKind2027.valueOf(m.name) },
                it.channels.map { c -> CueChannel2027.valueOf(c.name) }.toSet(), it.haptic?.let { h -> CueHaptic2027.valueOf(h.name) }) },
            quietFr = if (cue == null) view.quietFr else null)
    }
}
