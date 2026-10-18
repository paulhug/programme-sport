package com.programmesport.experience.outdoor

import kotlin.math.roundToLong

/** Miroir de `OutingFigures.Kind` (G49) : la nature d'une valeur de parcours. */
enum class FigureKind2027 { MEASURED, JUSTIFIED_ESTIMATE, UNCERTAIN, NOT_CALCULABLE }

/**
 * Pourquoi une valeur est incertaine ou absente, en énumération. Le moteur ne l'expose pas encore (CV-MOTEURS-1, Grok) :
 * l'adaptateur la déduit en attendant, et une cause inconnue retombe sur [UNKNOWN], qui ne promet rien.
 */
enum class FigureCause2027 { NONE, STRAIGHT_SEGMENT, CLIMB_NOT_COUNTED, PACE_MISSING, CLIMB_TOO_STEEP, RELIEF_UNKNOWN, DISCONTINUOUS, UNKNOWN }

/** Ce qui s'affiche d'une valeur : la valeur (« ≈ 3 h 10 », « non estimée ») et, s'il le faut, sa note courte. */
data class FigureFr(val valueFr: String, val noteFr: String?, val kind: FigureKind2027)

/**
 * Les valeurs d'un parcours, dites selon leur nature (décision CV-OUTDOOR-6, convergence du 18 octobre 2026) : faits du
 * parcours, « Avant de partir », tronçons des étapes et heures d'arrivée. Une estimation porte « ≈ » ; une incertitude
 * le dit ; une durée s'arrondit à 5 min, jamais à la seconde. Aucun mot de laboratoire (hystérésis, corde, levé).
 */
object RouteFigures {
    const val NOT_ESTIMATED_FR = "non estimée"
    const val STRAIGHT_NOTE_FR = "une portion est tracée en ligne droite : la distance réelle peut être plus longue"

    fun distanceFr(kind: FigureKind2027, metres: Double?, cause: FigureCause2027 = FigureCause2027.NONE): FigureFr = when {
        metres == null || kind == FigureKind2027.NOT_CALCULABLE -> FigureFr("distance inconnue", null, FigureKind2027.NOT_CALCULABLE)
        kind == FigureKind2027.MEASURED || kind == FigureKind2027.JUSTIFIED_ESTIMATE && cause == FigureCause2027.NONE ->
            FigureFr(OutdoorScenes.km(metres), null, kind)
        else -> FigureFr("≈ ${OutdoorScenes.km(metres)}", STRAIGHT_NOTE_FR.takeIf { cause == FigureCause2027.STRAIGHT_SEGMENT }, kind)
    }

    /**
     * Une durée de déplacement. [basisFr] : la base d'une durée justifiée, écrite par l'appelant à partir des nombres du
     * moteur (« marche : 4 km/h et 1 min par 10 m de montée, pauses non comprises ») ; jamais recomposée ici.
     */
    fun durationFr(kind: FigureKind2027, seconds: Double?, cause: FigureCause2027 = FigureCause2027.NONE, basisFr: String? = null): FigureFr = when {
        kind == FigureKind2027.NOT_CALCULABLE || seconds == null -> FigureFr(NOT_ESTIMATED_FR, missingFr(cause), FigureKind2027.NOT_CALCULABLE)
        kind == FigureKind2027.UNCERTAIN -> FigureFr("≈ ${clockFr(seconds)}", uncertainFr(cause), kind)
        kind == FigureKind2027.MEASURED -> FigureFr(clockFr(seconds), null, kind)
        else -> FigureFr("≈ ${clockFr(seconds)}", basisFr, kind)
    }

    /** Pourquoi une durée n'est pas estimée (CV-OUTDOOR-5) ; null : rien à ajouter. */
    fun missingFr(cause: FigureCause2027): String? = when (cause) {
        FigureCause2027.PACE_MISSING -> "aucune allure renseignée"
        FigureCause2027.CLIMB_TOO_STEEP -> "la montée compte trop pour une allure de plat"
        FigureCause2027.RELIEF_UNKNOWN, FigureCause2027.DISCONTINUOUS -> "relief inconnu sur ce tracé"
        else -> null
    }

    /** Ce qui rend une durée incertaine ; la cause inconnue reste « durée approximative », sans promesse. */
    fun uncertainFr(cause: FigureCause2027): String = when (cause) {
        FigureCause2027.CLIMB_NOT_COUNTED -> "d'après votre allure, sans la montée"
        FigureCause2027.STRAIGHT_SEGMENT -> "une portion est tracée en ligne droite"
        FigureCause2027.RELIEF_UNKNOWN, FigureCause2027.DISCONTINUOUS -> "relief inconnu sur une partie du tracé"
        else -> "durée approximative"
    }

    /** Une durée arrondie à 5 min (au moins 5 min) : « 45 min », « 1 h », « 3 h 10 ». */
    fun clockFr(seconds: Double): String {
        val minutes = (((seconds / 60.0) / 5.0).roundToLong() * 5).coerceAtLeast(5)
        val h = minutes / 60; val m = minutes % 60
        return when { h == 0L -> "$m min"; m == 0L -> "$h h"; else -> "$h h ${"%02d".format(m)}" }
    }

    /** Une heure d'arrivée ne se donne que si toutes les durées qui y mènent sont mesurées ou justifiées. */
    fun timeIsJustified(kinds: List<FigureKind2027>): Boolean =
        kinds.all { it == FigureKind2027.MEASURED || it == FigureKind2027.JUSTIFIED_ESTIMATE }
}
