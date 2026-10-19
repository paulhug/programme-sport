package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorProgressReason
import com.programmesport.OutdoorRouteProgress
import com.programmesport.RouteMath
import com.programmesport.RouteSegmentResult
import com.programmesport.RouteSegmentStatus
import com.programmesport.RouteShape
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Outdoor 2027 (contrat OUTDOOR-2027) : le parcours comme objet lisible et manipulable.
 *
 * Vérité : une distance est celle de la géométrie source, « ≈ » quand une portion est tracée en ligne
 * droite ; un dénivelé n'est donné que sur le relief réellement reçu, et dit sa couverture ; une durée
 * dit sa nature et sa cause ([RouteFigures]) ; un tronçon non calculé reste un trou (aucun raccord
 * inventé) ; un itinéraire modifié depuis son calcul est dit périmé ; un paquet hors ligne périmé ne
 * couvre plus le parcours ; la position sur le tracé n'est donnée que si la position le permet, sinon la
 * raison, et elle n'est jamais une distance faite. Aucun relief interpolé entre tronçons, aucune altitude
 * GPS synthétisée.
 */
enum class OfflineCoverage { NONE, CURRENT, OUTDATED, DOWNLOADING, FAILED }

data class OutdoorInputs(
    val route: RunningRoute?,
    val legs: List<RouteSegmentResult> = emptyList(),
    val computing: Boolean = false,
    /** Étapes, forme ou mode modifiés depuis le calcul affiché. */
    val stale: Boolean = false,
    val error: String? = null,
    val offline: OfflineCoverage = OfflineCoverage.NONE,
    val location: OutdoorLocationState = OutdoorLocationState(),
    val tracking: Boolean = false,
    val progress: OutdoorRouteProgress? = null,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** Lecture G49 du parcours affiché ([PlanReading2027], adaptateur dans sa KDoc) ; null : aucune durée n'est dite justifiée. */
    val planReading: PlanReading2027? = null,
)

enum class StatusTone { INFO, WARNING, DONE }
data class OutdoorStatus(val key: String, val textFr: String, val tone: StatusTone)
data class RouteFact(val labelFr: String, val valueFr: String, val noteFr: String? = null)
data class LegLine(val index: Int, val titleFr: String, val stateFr: String, val ready: Boolean, val failed: Boolean)

/** Un échantillon de relief à sa distance le long du parcours. */
data class ProfileSample(val distanceM: Double, val elevationM: Double, val point: GeoPoint, val leg: Int)
/** Une suite continue d'échantillons ; deux suites ne sont jamais reliées. */
data class ProfileRun(val samples: List<ProfileSample>)
data class ProfileGap(val fromM: Double, val toM: Double, val labelFr: String)

data class RouteProfileScene(
    val runs: List<ProfileRun>,
    val gaps: List<ProfileGap>,
    val totalM: Double,
    val minM: Double,
    val maxM: Double,
    val coverageFraction: Double,
    val descriptionFr: String,
) {
    val samples: List<ProfileSample> get() = runs.flatMap { it.samples }
}

data class LiveLine(val textFr: String, val detailFr: String?, val reliable: Boolean)

data class OutdoorRouteScene(
    val titleFr: String,
    val subtitleFr: String,
    val facts: List<RouteFact>,
    val statuses: List<OutdoorStatus>,
    val legs: List<LegLine>,
    val profile: RouteProfileScene?,
    val live: LiveLine?,
    val sourceFr: String?,
    val cautionFr: String,
    /** Les notes du parcours à montrer ; celles de la durée passent au diagnostic ([OutdoorScenes.notesFr]). */
    val notesFr: List<String> = emptyList(),
)

object OutdoorScenes {
    private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE)
    /** Distance mesurée, au dixième de kilomètre ; « 6 km » plutôt que « 6,0 km », comme ailleurs dans l'application. */
    fun km(m: Double): String = if (m < 1000) "${m.roundToInt()} m" else "%.1f".format(Locale.FRANCE, m / 1000).removeSuffix(",0") + " km"
    private fun travelFr(t: TravelMode) = when (t) { TravelMode.RUN -> "Course"; TravelMode.WALK -> "Marche"; TravelMode.BIKE -> "Vélo" }
    private fun shapeFr(s: RouteShape, closed: Boolean) = when (s) {
        RouteShape.GENERATED_LOOP -> "Boucle proposée"
        RouteShape.ORDERED -> "Par étapes"
        RouteShape.CIRCUIT -> "Circuit par étapes"
        RouteShape.OUT_AND_BACK -> "Aller-retour"
        RouteShape.POINT_TO_POINT -> "D’un point à un autre"
    } + if (!closed && s in setOf(RouteShape.GENERATED_LOOP, RouteShape.CIRCUIT)) " · arrivée différente du départ" else ""

    /** [profile] peut être calculé à part, hors du fil principal (`profile` coûte O(points)). */
    fun route(i: OutdoorInputs, profile: RouteProfileScene? = i.route?.let(::profile)): OutdoorRouteScene {
        val r = i.route
        val statuses = statuses(i)
        val legs = i.legs.map { leg(it) }
        if (r == null) return OutdoorRouteScene("Choisissez votre horizon.", "Une boucle près de vous, une traversée ou un trek par étapes.",
            emptyList(), statuses, legs, null, live(i), null, CAUTION)
        val reading = i.planReading
        val facts = buildList {
            // CV-OUTDOOR-6 : chaque valeur dit sa nature ; les mots du moteur (G49) restent au diagnostic.
            val distance = RouteFigures.planDistanceFr(r, reading)
            val requested = r.requestedDistanceM?.takeIf { abs(it - r.distanceM) > it * 0.05 }?.let { "demandée : ${km(it)}" }
            add(RouteFact("Distance", distance.valueFr, listOfNotNull(distance.noteFr, requested).joinToString(" · ").ifEmpty { null }))
            add(ascentFact(r, profile, reading))
            val d = RouteFigures.planDuration(r, reading)
            val duration = RouteFigures.durationFr(d.kind, d.seconds, d.cause, d.basisFr)
            add(RouteFact("Durée", duration.valueFr, duration.noteFr ?: d.engineFr?.let(RouteFigures::engineSaysFr)))
            r.trailShare?.let { add(RouteFact("Chemins", "${(it * 100).roundToInt()} %", "part connue de la source")) }
            r.repeatedDistanceM?.takeIf { it > 0 }?.let { add(RouteFact("Parcouru deux fois", km(it), "aller et retour sur le même tracé")) }
        }
        return OutdoorRouteScene(r.name, "${travelFr(r.travel)} · ${shapeFr(r.shape, r.closed)}", facts, statuses, legs, profile, live(i),
            "${r.source}${r.sourceVersion?.let { " $it" } ?: ""} · calcul du ${DATE.format(Instant.ofEpochMilli(r.computedAt).atZone(i.zone))}", CAUTION,
            notesFr(r))
    }

    /** Les notes du parcours à montrer : « Durée indicative… » et « Repère… » passent au diagnostic (CV-OUTDOOR-6). */
    fun notesFr(r: RunningRoute): List<String> = r.notes.filterNot(RouteFigures::isDurationNote)

    const val CAUTION = "Vérifiez accès, traversées et conditions sur place : un tracé calculé ne garantit ni un passage libre ni un terrain praticable aujourd’hui."

    /** Dénivelé : avec profil, celui du relief reçu ; la valeur de G49 ne sert que sans profil (CV-OUTDOOR-6). */
    private fun ascentFact(r: RunningRoute, p: RouteProfileScene?, reading: PlanReading2027?): RouteFact {
        if (p == null || p.runs.isEmpty())
            return (reading?.ascent?.value ?: r.ascentM)?.let { RouteFact("Dénivelé +", "${it.roundToInt()} m", "estimé par la source, sans profil détaillé") }
                ?: RouteFact("Dénivelé +", "inconnu", "relief non reçu")
        val gain = p.runs.sumOf { run -> RouteMath.ascent(run.samples.map { it.point }) ?: 0.0 }.roundToInt()
        return if (p.coverageFraction >= 0.98) RouteFact("Dénivelé +", "$gain m", "sur le relief reçu")
        else RouteFact("Dénivelé +", "au moins $gain m", "relief connu sur ${(p.coverageFraction * 100).roundToInt()} % du parcours")
    }

    private fun leg(s: RouteSegmentResult) = LegLine(s.index, "${s.index + 1}. ${s.from} → ${s.to}", when (s.status) {
        RouteSegmentStatus.WAITING -> "En attente"
        RouteSegmentStatus.RUNNING -> "Calcul en cours…"
        RouteSegmentStatus.READY -> (s.route?.let { km(it.distanceM) } ?: "Calculé") + if (s.reused) " · conservé" else ""
        RouteSegmentStatus.FAILED -> (s.error ?: "Non calculé") + " · aucun raccord inventé"
    }, s.status == RouteSegmentStatus.READY, s.status == RouteSegmentStatus.FAILED)

    private fun statuses(i: OutdoorInputs) = buildList {
        if (i.computing) add(OutdoorStatus("computing", "Calcul de l’itinéraire en cours…", StatusTone.INFO))
        if (i.stale && i.route != null && !i.computing)
            add(OutdoorStatus("stale", "Les étapes ont changé depuis ce calcul : l’itinéraire affiché est à recalculer.", StatusTone.WARNING))
        i.error?.let { add(OutdoorStatus("error", it, StatusTone.WARNING)) }
        val failed = i.legs.count { it.status == RouteSegmentStatus.FAILED }
        if (failed > 0) add(OutdoorStatus("partial",
            "${i.legs.count { it.status == RouteSegmentStatus.READY }}/${i.legs.size} tronçons calculés : les manquants restent des trous, jamais des lignes droites.", StatusTone.WARNING))
        if (i.route?.imported == true) add(OutdoorStatus("imported", "Tracé importé (GPX) : la géométrie est celle du fichier.", StatusTone.INFO))
        if (i.route != null) when (i.offline) {
            OfflineCoverage.CURRENT -> add(OutdoorStatus("offline", "Disponible hors ligne pour ce tracé.", StatusTone.DONE))
            OfflineCoverage.OUTDATED -> add(OutdoorStatus("offline", "Paquet hors ligne périmé : il couvre l’ancien tracé.", StatusTone.WARNING))
            OfflineCoverage.DOWNLOADING -> add(OutdoorStatus("offline", "Téléchargement hors ligne en cours…", StatusTone.INFO))
            OfflineCoverage.FAILED -> add(OutdoorStatus("offline", "Téléchargement hors ligne interrompu : l’ancien paquet, s’il existe, est conservé.", StatusTone.WARNING))
            OfflineCoverage.NONE -> add(OutdoorStatus("offline", "Pas de paquet hors ligne pour ce tracé.", StatusTone.INFO))
        }
    }

    /** La ligne de suivi : une position sur le tracé seulement si elle est fiable, sinon pourquoi. */
    fun live(i: OutdoorInputs): LiveLine? {
        if (!i.tracking) return null
        when (i.location.status) {
            OutdoorLocationStatus.DENIED -> return LiveLine("Position refusée : le suivi ne peut pas commencer.", "Autorisez la position dans les réglages, ou consultez le tracé sans suivi.", false)
            OutdoorLocationStatus.DISABLED -> return LiveLine("Localisation désactivée sur le téléphone.", null, false)
            OutdoorLocationStatus.UNAVAILABLE -> return LiveLine("Position indisponible sur cet appareil.", null, false)
            else -> {}
        }
        val p = i.progress ?: return LiveLine("En attente d’une position…", null, false)
        return when (p.reason) {
            OutdoorProgressReason.RELIABLE -> LiveLine(positionFr(p),
                p.nextWaypoint?.let { w -> "Prochaine étape : ${w.label}" + (p.distanceToNextWaypointM?.let { " à ${km(it)}" } ?: "") }, true)
            OutdoorProgressReason.NO_ROUTE -> LiveLine("Aucun tracé à suivre.", null, false)
            OutdoorProgressReason.NO_FIX -> LiveLine("En attente d’une position…", null, false)
            OutdoorProgressReason.STALE -> LiveLine("Position trop ancienne : progression suspendue.", null, false)
            OutdoorProgressReason.APPROXIMATE -> LiveLine("Position approximative : la progression demande la position précise.",
                p.distanceToTraceM?.let { "Tracé à environ ${km(it)}" }, false)
            OutdoorProgressReason.LOW_ACCURACY -> LiveLine("Précision insuffisante : progression suspendue.",
                i.location.fix?.accuracyM?.let { "Précision actuelle : ±${it.roundToInt()} m" }, false)
            OutdoorProgressReason.OFF_ROUTE -> LiveLine("Hors du tracé" + (p.distanceToTraceM?.let { ", à environ ${km(it)}" } ?: "") + ".",
                "Aucun recalcul automatique.", false)
            OutdoorProgressReason.AMBIGUOUS -> LiveLine("Plusieurs passages du tracé ici : progression suspendue jusqu’à lever le doute.", null, false)
        }
    }

    /** Le moteur ne donne pas de reste quand le tracé est interrompu plus loin (`OutdoorProgress`, rupture de géométrie). */
    const val REMAINING_UNKNOWN_FR = "reste inconnu (tracé interrompu plus loin)"

    /**
     * Où l'on est sur le tracé (CV-OUTDOOR-4 ; correction Work WC-OUTDOOR-POSITION-001 adoptée) : « Au km 2,1 du tracé ·
     * reste 4,3 km ». Une position projetée sur le tracé n'est pas une distance faite (« Fait » est réservé à une
     * distance mesurée par un enregistrement) ; un reste inconnu n'est jamais zéro.
     */
    fun positionFr(p: OutdoorRouteProgress): String {
        val at = p.progressM?.let { "Au ${OutdoorRelief.at(it)} du tracé" } ?: "Sur le tracé"
        return "$at · " + (p.remainingM?.let { "reste ${km(it)}" } ?: REMAINING_UNKNOWN_FR)
    }

    /**
     * Profil : relief par tronçon s'il existe (jamais relié d'un tronçon à l'autre), sinon profil
     * global, sinon altitudes du fichier importé. Un tronçon sans relief est une lacune dite.
     */
    fun profile(r: RunningRoute): RouteProfileScene? {
        val geometry = RouteMath.segments(r)
        val perLeg = r.elevationSegments.isNotEmpty()
        val sources: List<List<GeoPoint>> = when {
            perLeg -> r.elevationSegments
            r.elevationProfile.size > 1 -> listOf(r.elevationProfile)
            else -> geometry.map { seg -> seg.takeIf { s -> s.size > 1 && s.all { it.elevation != null } }.orEmpty() }
        }
        if (sources.none { it.size > 1 }) return null
        fun length(points: List<GeoPoint>) = points.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
        // Longueur de chaque tronçon : géométrie source quand elle correspond, sinon les échantillons eux-mêmes.
        val raw = sources.mapIndexed { k, s -> if (geometry.size == sources.size) length(geometry[k]).takeIf { it > 0 } ?: length(s) else length(s) }
        // L'axe du profil dit la même distance que le parcours : longueurs géométriques recalées sur la distance source.
        val scaleToRoute = if (r.distanceM > 0 && raw.sum() > 0 && (sources.size == 1 || geometry.size == sources.size)) r.distanceM / raw.sum() else 1.0
        val legLengths = raw.map { it * scaleToRoute }
        val total = legLengths.sum()
        var offset = 0.0
        val runs = ArrayList<ProfileRun>()
        val gaps = ArrayList<ProfileGap>()
        sources.forEachIndexed { k, s ->
            val legLength = legLengths[k]
            if (s.size > 1 && s.all { it.elevation != null }) {
                val scale = if (sources.size == 1) total / length(s).coerceAtLeast(1.0) else legLength / length(s).coerceAtLeast(1.0)
                var d = 0.0
                runs += ProfileRun(s.mapIndexed { j, p ->
                    if (j > 0) d += RouteMath.distance(s[j - 1], p) * scale
                    ProfileSample(offset + d, p.elevation!!, p, k)
                })
            } else gaps += ProfileGap(offset, offset + legLength, "Relief indisponible · tronçon ${k + 1}")
            offset += legLength
        }
        if (runs.isEmpty()) return null
        val all = runs.flatMap { it.samples }
        val covered = runs.sumOf { run -> run.samples.last().distanceM - run.samples.first().distanceM }
        val coverage = (covered / total.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
        val lo = all.minOf { it.elevationM }; val hi = all.maxOf { it.elevationM }
        val description = "Profil sur ${km(total)} : de ${lo.roundToInt()} à ${hi.roundToInt()} m d’altitude" +
            (if (gaps.isNotEmpty()) ", ${gaps.size} tronçon${if (gaps.size > 1) "s" else ""} sans relief." else ".")
        return RouteProfileScene(runs, gaps, total, lo, hi, coverage, description)
    }

    /** Le point de profil le plus proche d'une distance le long du parcours (curseur partagé avec la carte). */
    fun nearest(p: RouteProfileScene, distanceM: Double): ProfileSample? = p.samples.minByOrNull { abs(it.distanceM - distanceM) }

    /** Le point de profil le plus proche d'un point touché sur la carte. */
    fun nearest(p: RouteProfileScene, point: GeoPoint): ProfileSample? = p.samples.minByOrNull { RouteMath.distance(it.point, point) }

    fun step(p: RouteProfileScene, current: ProfileSample?, delta: Int): ProfileSample? {
        val all = p.samples
        val i = current?.let { c -> all.indexOfFirst { it.distanceM == c.distanceM } } ?: -1
        return all.getOrNull(if (i < 0) (if (delta < 0) all.lastIndex else 0) else (i + delta).coerceIn(0, all.lastIndex))
    }

    fun readingFr(s: ProfileSample, multiLeg: Boolean): String =
        "${km(s.distanceM)} · ${s.elevationM.roundToInt()} m" + if (multiLeg) " · tronçon ${s.leg + 1}" else ""
}
