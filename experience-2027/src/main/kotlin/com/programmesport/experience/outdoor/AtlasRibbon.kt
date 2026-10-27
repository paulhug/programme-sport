package com.programmesport.experience.outdoor

/**
 * P9 — l'Atlas lit un parcours comme un **ruban** : chaque tronçon dit s'il a été réellement parcouru, à l'envers,
 * en partie, pas du tout, ou si la trace ne prouve rien. Le fantôme d'une sortie passée ne montre un écart de temps
 * que sur le même chemin ; sinon il dit pourquoi il se tait. Ces types reprennent mot pour mot les sorties du moteur
 * de Grok (`AtlasFollow.Report`, `AtlasGhost.Frame`, PR #179) ; Codex les remplit (contrat C-12), l'écran dessine.
 */
enum class FollowVerdict(val headlineFr: String) {
    SAME_DIRECTION("Parcours suivi dans le bon sens"),
    REVERSED("Parcours suivi à l'envers"),
    NOT_THE_SAME("La trace et l'itinéraire divergent"),
    INSUFFICIENT("Trop peu de points précis pour juger"),
}

enum class GhostKind { TIME_DELTA, DIFFERENT_PATH, ELEVATION_MISMATCH, UNMEASURED, GPS_INTERRUPT, RECORDED_EVENT }

enum class SegmentState(val labelFr: String) {
    FOLLOWED("parcouru"), PARTIAL("en partie"), REVERSED("à l'envers"), NOT_FOLLOWED("non parcouru"), UNPROVEN("non prouvé"),
}

data class RibbonSegment(
    val id: String,
    val fromM: Double,
    val toM: Double,
    val followedM: Double,
    val reversedM: Double,
    val activeSeconds: Int?,
    val gradePercent: Double?,
    /** Causes du moteur, en mots (« trou de temps », « précision insuffisante »…). */
    val causesFr: List<String>,
) {
    val lengthM: Double get() = (toM - fromM).coerceAtLeast(0.0)
}

data class GhostMark(val kind: GhostKind, val atM: Double?, val deltaSeconds: Int?, val messageFr: String, val referenceFr: String)

data class AtlasReading(
    val routeNameFr: String,
    val routeM: Double,
    val verdict: FollowVerdict,
    val followedM: Double,
    val reversedM: Double,
    val activeSeconds: Int?,
    val segments: List<RibbonSegment>,
    val notesFr: List<String>,
    val ghost: GhostMark?,
)

object AtlasRibbon {
    fun state(s: RibbonSegment): SegmentState = when {
        s.causesFr.isNotEmpty() && s.followedM <= 1.0 && s.reversedM <= 1.0 -> SegmentState.UNPROVEN
        s.reversedM > s.followedM && s.reversedM > 1.0 -> SegmentState.REVERSED
        s.lengthM > 0 && s.followedM >= s.lengthM * .9 -> SegmentState.FOLLOWED
        s.followedM > 1.0 -> SegmentState.PARTIAL
        else -> SegmentState.NOT_FOLLOWED
    }

    fun summaryFr(r: AtlasReading): String {
        val pct = if (r.routeM > 0) (r.followedM / r.routeM * 100).toInt().coerceIn(0, 100) else 0
        val unproven = r.segments.count { state(it) == SegmentState.UNPROVEN }
        return "${r.verdict.headlineFr} · $pct % du tracé prouvé" + if (unproven > 0) " · $unproven tronçon${if (unproven > 1) "s" else ""} sans preuve" else ""
    }

    /** Le fantôme ne parle d'écart que s'il l'a mesuré ; sinon il dit pourquoi il se tait. */
    fun ghostFr(g: GhostMark): String = when {
        g.kind == GhostKind.TIME_DELTA && g.deltaSeconds != null -> {
            val d = g.deltaSeconds
            (if (d < 0) "${-d} s d'avance" else if (d > 0) "$d s de retard" else "à égalité") + " sur ${g.referenceFr}"
        }
        else -> "Pas d'écart annoncé : ${g.messageFr}"
    }

    fun activeFr(seconds: Int?): String = seconds?.let { s -> if (s >= 3600) "${s / 3600} h ${"%02d".format((s % 3600) / 60)}" else "${s / 60} min ${"%02d".format(s % 60)} s" } ?: "temps actif non prouvé"
}
