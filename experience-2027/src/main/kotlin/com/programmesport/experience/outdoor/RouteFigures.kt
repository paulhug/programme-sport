package com.programmesport.experience.outdoor

import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.util.Locale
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
 * Miroir de `OutingFigures.Figure` (G49) : une valeur du parcours et sa nature. [textFr] : les mots du moteur, lus pour
 * reconnaître une cause et gardés au diagnostic ; jamais affichés tels quels (« Hystérésis de 3 m… », « Somme des cordes… »).
 */
data class Figure2027(val kind: FigureKind2027, val value: Double?, val textFr: String)

/**
 * Miroir de `OutdoorUse.Plan` (G49) : distance, dénivelé et durée du parcours choisi, chacun avec sa nature.
 *
 * ## Adaptateur Work (CW-OUTDOOR-008)
 *
 * `RoutePlanner.kt` lit déjà `OutdoorUse.plan(route)` hors du fil principal (`planReading`, `c77c63b4`), et seulement pour
 * le tracé affiché. Champ à champ : `PlanReading2027(f(plan.distance), f(plan.ascent), f(plan.duration))`, avec
 * `f(x) = Figure2027(FigureKind2027.valueOf(x.kind.name), x.value, x.textFr)`. La même lecture va dans
 * `OutdoorInputs(planReading = …)` (faits du parcours) et dans `PrepInputs` (« Avant de partir ») ; sans lecture, aucune
 * durée n'est dite justifiée.
 */
data class PlanReading2027(val distance: Figure2027, val ascent: Figure2027, val duration: Figure2027,
    /** Port Android : causes canoniques disponibles, prioritaires sur les anciens textes. */
    val geographic: com.programmesport.GeoFidelity.RouteReading? = null)

/**
 * Une durée de parcours et ce qu'on en sait : valeur, nature et cause (CV-OUTDOOR-5). [basisFr] : la base d'une durée
 * justifiée ; [engineFr] : les mots du moteur quand la cause d'une durée absente n'est pas reconnue.
 */
data class PlanDuration2027(
    val seconds: Double?,
    val kind: FigureKind2027,
    val cause: FigureCause2027,
    val basisFr: String? = null,
    val engineFr: String? = null,
)

/**
 * Les valeurs d'un parcours, dites selon leur nature (décision CV-OUTDOOR-6, convergence du 18 octobre 2026) : faits du
 * parcours, « Avant de partir », tronçons des étapes et heures d'arrivée. Une estimation porte « ≈ » ; une incertitude
 * le dit ; une durée s'arrondit à 5 min, jamais à la seconde. Aucun mot de laboratoire (hystérésis, corde, levé).
 */
object RouteFigures {
    const val NOT_ESTIMATED_FR = "non estimée"
    const val STRAIGHT_NOTE_FR = "une portion est tracée en ligne droite : la distance réelle peut être plus longue"

    /** Mots du moteur qui ne s'affichent jamais, même cités (CV-OUTDOOR-6). */
    val LAB_WORDS = listOf("hystérésis", "corde", "levé", "bannit", "géométrie trop lâche")

    /** 1 min par 10 m de montée : le terme de montée du moteur (`OutingFigures.CLIMB_SECONDS_PER_METRE`). */
    private const val CLIMB_SECONDS_PER_METRE = 6.0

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

    /** La même cause, en incise après la valeur : « Durée approximative (≈ 8 h, sans la montée) » ; null : aucune incise. */
    fun uncertainShortFr(cause: FigureCause2027): String? = when (cause) {
        FigureCause2027.CLIMB_NOT_COUNTED -> "sans la montée"
        FigureCause2027.STRAIGHT_SEGMENT -> "avec une portion en ligne droite"
        FigureCause2027.RELIEF_UNKNOWN, FigureCause2027.DISCONTINUOUS -> "relief en partie inconnu"
        else -> null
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

    /**
     * « Le moteur indique : « … » » (ENGINES §2.5) : une phrase que l'Experience ne reconnaît pas, citée telle quelle ;
     * null si elle contient un mot de laboratoire ([LAB_WORDS]), qui reste au diagnostic.
     */
    fun engineSaysFr(textFr: String): String? =
        textFr.trim().takeIf { t -> t.isNotEmpty() && LAB_WORDS.none { t.contains(it, ignoreCase = true) } }?.let { "Le moteur indique : « $it »" }

    /** Une note de durée du parcours (`RouteDuration`) : elle passe au diagnostic, sa cause est lue par [missingCause]. */
    fun isDurationNote(note: String): Boolean = note.trim().replace('\'', '’').let {
        it.startsWith("Durée indicative") || it.startsWith("Repère d’allure") || it.startsWith("Repère de vitesse")
    }

    /**
     * Pourquoi une durée n'est pas calculée, lu sur la phrase du moteur (`RouteDuration`, reprise par
     * `OutingFigures.Figure.textFr`) en attendant une cause typée (CV-MOTEURS-1). Provisoire (convergence §6) : chaque
     * phrase reconnue a son test ; une phrase inconnue rend null, jamais une cause devinée.
     */
    fun missingCause(textFr: String?): FigureCause2027? {
        val t = textFr?.trim()?.replace('\'', '’') ?: return null
        return when {
            "trop discontinu" in t -> FigureCause2027.DISCONTINUOUS
            "ne suffit pas pour ce relief" in t || "ne suffit pas pour cette montée" in t -> FigureCause2027.CLIMB_TOO_STEEP
            "dénivelé reste inconnu" in t -> FigureCause2027.RELIEF_UNKNOWN
            // Course ou vélo sans durée : le repère « distance × allure » n'a pas d'allure.
            t.startsWith("Repère d’allure") || t.startsWith("Repère de vitesse") -> FigureCause2027.PACE_MISSING
            // Aucune note de durée : rien n'est dit de la cause, rien n'est cité.
            t == "Durée non calculée." -> FigureCause2027.UNKNOWN
            else -> null
        }
    }

    fun fromEngine(plan: com.programmesport.outing.OutdoorUse.Plan?,
        geographic: com.programmesport.GeoFidelity.RouteReading? = null): PlanReading2027? {
        if(plan==null) return null
        fun f(value:com.programmesport.OutingFigures.Figure)=Figure2027(FigureKind2027.valueOf(value.kind.name),value.value,value.textFr)
        return PlanReading2027(f(plan.distance),f(plan.ascent),f(plan.duration),geographic)
    }

    /** La distance du parcours, d'après la lecture G49 ; sans lecture, celle de la géométrie source. */
    fun planDistanceFr(r: RunningRoute, reading: PlanReading2027?): FigureFr {
        val d = reading?.distance ?: return distanceFr(FigureKind2027.MEASURED, r.distanceM)
        // G49 ne rend une distance incertaine que pour une portion tracée en ligne droite (« corde » trop longue).
        return distanceFr(d.kind, d.value, if (d.kind == FigureKind2027.UNCERTAIN) FigureCause2027.STRAIGHT_SEGMENT else FigureCause2027.NONE)
    }

    /**
     * La durée du parcours [r] (CV-OUTDOOR-5 et 6), d'après la lecture G49 [reading]. Une incertitude a sa cause : hors
     * marche, l'allure de plat ne compte pas la montée ; à pied, une portion en ligne droite ou un relief trop peu connu.
     * Sans lecture, la nature n'est pas connue : une durée est approximative, jamais justifiée ; une durée absente vient
     * d'une allure absente (le calcul historique `distance × allure`), sauf note de durée reconnue sur le parcours.
     */
    fun planDuration(r: RunningRoute, reading: PlanReading2027?): PlanDuration2027 {
        reading?.geographic?.let { g ->
            val d=g.duration
            val seconds=d.amount
            val cause=when {
                com.programmesport.GeoCause.SLOPE_TOO_STEEP in d.causes -> FigureCause2027.CLIMB_TOO_STEEP
                com.programmesport.GeoCause.GAP_OR_DISCONTINUITY in d.causes -> FigureCause2027.DISCONTINUOUS
                com.programmesport.GeoCause.GEOMETRY_INSUFFICIENT in d.causes -> FigureCause2027.STRAIGHT_SEGMENT
                d.causes.any { it in setOf(com.programmesport.GeoCause.ELEVATION_UNKNOWN,
                    com.programmesport.GeoCause.ELEVATION_INCOMPLETE,com.programmesport.GeoCause.RELIEF_NOT_COMPARABLE) } -> FigureCause2027.RELIEF_UNKNOWN
                com.programmesport.GeoCause.PACE_OR_SPEED_ABSENT in d.causes -> FigureCause2027.PACE_MISSING
                com.programmesport.GeoCause.RELIEF_EXCLUDED in d.causes -> FigureCause2027.CLIMB_NOT_COUNTED
                d.causes.isNotEmpty() -> FigureCause2027.UNKNOWN
                else -> FigureCause2027.NONE
            }
            val kind=when {
                !d.canDisplay -> FigureKind2027.NOT_CALCULABLE
                !g.deadlineAllowed -> FigureKind2027.UNCERTAIN
                d.display==com.programmesport.GeoFidelity.Display.MEASURED -> FigureKind2027.MEASURED
                else -> FigureKind2027.JUSTIFIED_ESTIMATE
            }
            return PlanDuration2027(seconds,kind,cause,
                if(d.source==com.programmesport.GeoSource.WALK_RULE && seconds!=null)
                    walkBasisFr(g.distance.amount ?: r.distanceM,g.ascent.amount,seconds) else null)
        }
        if (reading == null) {
            r.durationEstimateSeconds?.let { return PlanDuration2027(it.toDouble(), FigureKind2027.UNCERTAIN, FigureCause2027.UNKNOWN) }
            val note = r.notes.firstOrNull(::isDurationNote) ?: return PlanDuration2027(null, FigureKind2027.NOT_CALCULABLE, FigureCause2027.PACE_MISSING)
            return missing(note)
        }
        val f = reading.duration
        if (f.kind == FigureKind2027.NOT_CALCULABLE || f.value == null) return missing(f.textFr)
        return when (f.kind) {
            FigureKind2027.UNCERTAIN -> PlanDuration2027(f.value, FigureKind2027.UNCERTAIN, when {
                r.travel != TravelMode.WALK -> FigureCause2027.CLIMB_NOT_COUNTED
                reading.distance.kind == FigureKind2027.UNCERTAIN -> FigureCause2027.STRAIGHT_SEGMENT
                else -> FigureCause2027.RELIEF_UNKNOWN
            })
            FigureKind2027.JUSTIFIED_ESTIMATE -> PlanDuration2027(f.value, FigureKind2027.JUSTIFIED_ESTIMATE, FigureCause2027.NONE,
                if (r.travel == TravelMode.WALK) walkBasisFr(reading.distance.value ?: r.distanceM, reading.ascent.value, f.value) else null)
            else -> PlanDuration2027(f.value, f.kind, FigureCause2027.NONE)
        }
    }

    private fun missing(textFr: String): PlanDuration2027 {
        val cause = missingCause(textFr)
        return PlanDuration2027(null, FigureKind2027.NOT_CALCULABLE, cause ?: FigureCause2027.UNKNOWN, engineFr = textFr.takeIf { cause == null })
    }

    /**
     * La base d'une durée de marche justifiée, écrite à partir des nombres du moteur : la vitesse de plat est celle que le
     * calcul a prise (4 km/h, ou l'allure saisie), retrouvée par (durée − 1 min par 10 m montés) / distance.
     */
    internal fun walkBasisFr(distanceM: Double, ascentM: Double?, seconds: Double): String? {
        if (ascentM == null || distanceM <= 0) return null
        val flat = seconds - ascentM * CLIMB_SECONDS_PER_METRE
        val kmh = (distanceM / 1000) / (flat / 3600)
        if (flat <= 0 || kmh !in 1.0..10.0) return null
        val speed = "%.1f".format(Locale.FRANCE, kmh).removeSuffix(",0")
        return "marche : $speed km/h et 1 min par 10 m de montée, pauses non comprises"
    }
}
